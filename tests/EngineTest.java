package com.slagpile.fartpiano;

import java.io.*;
import java.util.Arrays;

/** Run on a desktop JVM with assertions enabled. No Android classes or network needed. */
public final class EngineTest {
    static float peak(float[] samples) {
        float p=0;
        for(float s:samples) {assert Float.isFinite(s) && Math.abs(s)<=1; p=Math.max(p,Math.abs(s));}
        return p;
    }
    public static void main(String[] args) throws Exception {
        Sampler s=new Sampler(new FileInputStream("assets/bank.bin"),new FileInputStream("demo/score.csv"));
        Sampler.Display ui=new Sampler.Display();
        float[] block=new float[240];
        for(int p=0;p<12;p++) {
            s.select(p);
            s.down(0,60,-1,115);
            float top=0;
            for(int i=0;i<20;i++){s.render(block);top=Math.max(top,peak(block));}
            assert top>.04 : p;
            s.up(0);
            for(int i=0;i<40;i++)s.render(block);
            assert peak(block)<.0001f;
            s.stop();
        }
        s.select(0);
        s.down(1,60,-1,115);s.down(2,64,-1,110);s.down(3,67,-1,111);
        s.render(block);s.snapshot(ui);
        assert ui.keys[60] && ui.keys[64] && ui.keys[67];
        s.up(2);s.snapshot(ui);
        assert ui.keys[60] && !ui.keys[64] && ui.keys[67];
        s.stop();s.render(block);assert peak(block)==0;
        s.toggleRecord();
        s.down(1,60,8,117);s.up(1);
        for(int i=0;i<80;i++)s.render(block);
        s.toggleRecord();
        short[] take=s.copyTake();
        assert take.length==19200;
        s.toggleReplay();s.render(block);
        for(int i=0;i<block.length;i++) assert block[i]==take[i]/32768f;
        ByteArrayOutputStream wav=new ByteArrayOutputStream();
        Sampler.writeWav(wav,take);
        assert wav.size()==44+take.length*2;
        s.stop();s.toggleDemo();
        short[] song=new short[20*Sampler.RATE];
        boolean[] used=new boolean[12];
        for(int t=0;t<song.length;t+=block.length) {
            s.render(block);peak(block);s.snapshot(ui);used[ui.preset]=true;
            for(int i=0;i<block.length;i++)song[t+i]=(short)Math.round(block[i]*32767);
        }
        for(boolean preset:used)assert preset;
        s.render(block);s.snapshot(ui);
        assert !ui.demo && peak(block)==0;
        assert Arrays.equals(s.copyTake(),take);
        try(FileOutputStream file=new FileOutputStream("build/android-demo.wav")) {Sampler.writeWav(file,song);}
        for(int i=0;i<4;i++){
            s.adjust(i,1);s.snapshot(ui);int upper=ui.knobs[i];
            s.adjust(i,0);s.snapshot(ui);assert ui.knobs[i]<upper;
            s.adjust(i,Sampler.normalized(i,Sampler.DEFAULT[i]));s.snapshot(ui);
            assert ui.knobs[i]==Sampler.DEFAULT[i];
        }
        System.out.println("12 sounds, chords, key release, Flush, tape, WAV, demo and controls passed");
    }
}
