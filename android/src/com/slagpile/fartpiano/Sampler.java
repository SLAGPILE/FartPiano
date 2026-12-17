package com.slagpile.fartpiano;

import java.io.*;
import java.nio.*;
import java.util.*;

/** Fixed-rate mono engine. State changes are serialized between short audio blocks. */
final class Sampler {
    static final int RATE = 48000, LIMIT = 60 * RATE;
    static final String[] NAMES = {"Grand Fart","Brass Blast","Tiny Toot","Subwoofer",
        "Wet Wipe","Falsetto","Brown Note","Air Biscuit","Butt Kick","Snare Spray","Hi-Splat","Rim Shart"};
    static final int[] DEFAULT = {0,90,85,-5};
    private static final int[] MIN = {-24,0,5,-48}, MAX = {24,100,2000,6};
    private static final class Voice {
        int owner, note, preset, left;
        long order;
        double cursor, step;
        float gain, drop;
        float[] samples;
        void release(int ms) {
            left = -1;
            drop = Math.max(drop, gain / (ms * 48f));
        }
    }
    private final float[][][] data = new float[12][6][];
    final float[][] shape = new float[12][196];
    private final Voice[] pool = new Voice[24];
    private final ArrayList<int[]> score = new ArrayList<>();
    private final int[] dial = DEFAULT.clone();
    private final short[] tape = new short[LIMIT];
    private int preset, clock, next, recorded, readPos, original;
    private boolean demo, replay, recording;
    private float low, output, filter, targetOutput, targetFilter, peak;
    private long serial;
    static final class Display {
        int preset, frames;
        final int[] knobs = new int[4];
        final boolean[] keys = new boolean[128], pads = new boolean[12];
        boolean demo, replay, recording, hasTake;
        float cursor, peak;
    }

    Sampler(InputStream bank, InputStream song) throws IOException {
        for (int i=0;i<pool.length;i++) pool[i]=new Voice();
        try (DataInputStream f=new DataInputStream(new BufferedInputStream(bank))) {
            for(int p=0;p<12;p++) {
                int count=Integer.reverseBytes(f.readInt());
                if(count<256 || count>RATE*10) throw new IOException("Invalid sample length");
                byte[] bytes=new byte[2*count];
                f.readFully(bytes);
                ShortBuffer samples=ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer();
                float[] raw=data[p][0]=new float[count];
                for(int i=0;i<count;i++) {
                    raw[i]=samples.get()/32768f;
                    int bin=i*shape[p].length/count;
                    shape[p][bin]=Math.max(shape[p][bin], Math.abs(raw[i]));
                }
                for(int j=1;j<6;j++) {
                    float[] in=data[p][j-1], out=data[p][j]=new float[(in.length-3)/2];
                    for(int i=0,k=0;i<out.length;i++,k+=2)
                        out[i]=(in[k]+4*in[k+1]+6*in[k+2]+4*in[k+3]+in[k+4])/16f;
                }
            }
        }
        try(BufferedReader f=new BufferedReader(new InputStreamReader(song,"UTF-8"))) {
            for(String line;(line=f.readLine())!=null;) {
                String[] cols=line.split(",");
                int[] row=new int[5];
                for(int i=0;i<5;i++) row[i]=Integer.parseInt(cols[i]);
                // 960 PPQ at 120 BPM gives 25 samples per tick.
                row[0]*=25; row[1]--; row[3]*=25;
                score.add(row);
            }
        }
        update();
        output=targetOutput; filter=targetFilter;
    }
    synchronized void snapshot(Display d) {
        d.preset=preset;
        System.arraycopy(dial,0,d.knobs,0,4);
        d.demo=demo; d.replay=replay; d.recording=recording; d.hasTake=recorded>0;
        d.frames=demo?clock:replay?readPos:recorded;
        d.cursor=-1; d.peak=peak;
        Arrays.fill(d.keys,false); Arrays.fill(d.pads,false);
        long newest=-1;
        for(Voice v:pool) if(v.samples!=null) {
            if(v.drop==0) { d.keys[v.note]=true; d.pads[v.preset]=true; }
            if(v.preset==preset && v.order>newest) {
                d.cursor=(float)(v.cursor/v.samples.length);
                newest=v.order;
            }
        }
    }
    static float normalized(int i,int n) {
        float t=(n-MIN[i])/(float)(MAX[i]-MIN[i]);
        return i==2?(float)Math.pow(t,.28485):t;
    }
    synchronized void adjust(int i,float t) {
        t=Math.max(0,Math.min(1,t));
        dial[i]=MIN[i]+Math.round((MAX[i]-MIN[i])*(i==2?(float)Math.pow(t,1/.28485):t));
        update();
    }
    private void update() {
        targetOutput=(float)Math.pow(10,dial[3]/20.);
        targetFilter=(float)(1-Math.exp(-2*Math.PI*280*Math.pow(75,dial[1]*.01)/RATE));
    }
    private void trigger(int owner,int note,int bank,int velocity,int length) {
        Voice v=pool[0];
        for(Voice u:pool) {
            if(u.samples!=null && u.owner==owner && owner>=0)u.release(4);
            if(u.samples==null || (v.samples!=null && u.order<v.order)) v=u;
        }
        v.owner=owner; v.note=note; v.preset=bank; v.left=length;
        v.order=++serial; v.cursor=0; v.drop=0;
        v.gain=(float)Math.pow(velocity/127.,1.25);
        v.step=Math.pow(2,(note-60+dial[0])/12.);
        int octave=0;
        while (v.step>1.65 && octave<5) {v.step*=.5; octave++;}
        v.samples=data[bank][octave];
    }
    synchronized void select(int index) {
        if(demo || replay) stop();
        preset=Math.floorMod(index,12);
    }
    synchronized void down(int pointer,int note,int pad,int vel) {
        if(demo || replay) stop();
        if(pad>=0) preset=pad;
        trigger(pad>=0?-2:pointer,note,preset,vel,-1);
        notifyAll();
    }
    synchronized void up(int pointer) {
        for(Voice v:pool) if(v.samples!=null && v.owner==pointer) v.release(dial[2]);
    }
    synchronized void stop() {
        if(demo)preset=original;
        demo=replay=recording=false;
        for(Voice v:pool)v.samples=null;
        low=peak=0;
    }
    synchronized void toggleDemo() {
        boolean start=!demo;
        stop();
        if(start){demo=true; clock=next=0; original=preset;notifyAll();}
    }
    synchronized void toggleRecord() {
        if(recording) {recording=false;return;}
        stop();
        recorded=0;
        recording=true;
        notifyAll();
    }
    synchronized void toggleReplay() {
        boolean start=!replay && recorded>0;
        stop();
        if(start) {replay=true; readPos=0;notifyAll();}
    }
    synchronized boolean active() {
        if(demo || recording || replay || peak>0 || low!=0) return true;
        for(Voice v:pool) if(v.samples!=null)return true;
        return false;
    }
    synchronized void awaitInput() throws InterruptedException {
        while(!active()) wait();
    }
    synchronized short[] copyTake() {return Arrays.copyOf(tape,recorded);}
    // The output thread calls render on preallocated blocks. No UI or file I/O here.
    synchronized void render(float[] mix) {
        float max=0;
        for(int i=0;i<mix.length;i++) {
            if(demo) {
                while(next<score.size() && score.get(next)[0]<=clock) {
                    int[] row=score.get(next++);
                    preset=row[1];
                    trigger(-1,row[2],preset,row[4],row[3]);
                }
                if(++clock>20*RATE) stop();
            }
            float sum=0;
            for(Voice v:pool) if(v.samples!=null) {
                int k=(int)v.cursor;
                if(k+1>=v.samples.length || v.gain<=0) {v.samples=null; continue;}
                float a=v.samples[k];
                sum+=v.gain*(a+(float)(v.cursor-k)*(v.samples[k+1]-a));
                v.gain-=v.drop; v.cursor+=v.step;
                if(v.left>0 && --v.left==0)v.release(dial[2]);
            }
            output+=(targetOutput-output)*.008f;
            filter+=(targetFilter-filter)*.008f;
            low+=filter*(sum-low);
            if(Math.abs(low)<1e-15f) low=0;
            float s=low==0?0:(float)Math.tanh(low*output);
            if(replay) {
                s=tape[readPos++]/32768f;
                if(readPos>=recorded)replay=false;
            } else if(recording) {
                tape[recorded++]=(short)Math.round(s*32767);
                if(recorded==LIMIT)recording=false;
            }
            mix[i]=s; max=Math.max(max,Math.abs(s));
        }
        peak=Math.max(max,peak*(float)Math.exp(-mix.length/5760.));
        if(peak<.0001f) peak=0;
    }
    static void writeWav(OutputStream stream,short[] take) throws IOException {
        DataOutputStream out=new DataOutputStream(new BufferedOutputStream(stream));
        out.writeBytes("RIFF"); out.writeInt(Integer.reverseBytes(36+take.length*2));
        out.writeBytes("WAVEfmt ");out.writeInt(Integer.reverseBytes(16));
        out.writeShort(256);out.writeShort(256);
        out.writeInt(Integer.reverseBytes(RATE));out.writeInt(Integer.reverseBytes(RATE*2));
        out.writeShort(512);out.writeShort(4096);out.writeBytes("data");
        out.writeInt(Integer.reverseBytes(take.length*2));
        for(short v:take)out.writeShort(Short.reverseBytes(v));
        out.flush();
    }
}
