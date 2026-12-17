package com.slagpile.fartpiano;

import android.app.*;
import android.content.*;
import android.media.*;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.concurrent.atomic.AtomicBoolean;

public final class PianoActivity extends Activity {
    private Sampler synth;
    private PianoView view;
    private Output output;
    private short[] pending;
    private static final int SAVE=75;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        setVolumeControlStream(AudioManager.STREAM_MUSIC);
        try {
            synth=new Sampler(getAssets().open("bank.bin"),getAssets().open("score.csv"));
        } catch(IOException error) {
            problem("Could not load the sample bank.");
            return;
        }
        view=new PianoView(this,synth);
        FrameLayout holder=new FrameLayout(this);
        holder.setBackgroundColor(0xff102c2d);
        holder.addView(view);
        if(Build.VERSION.SDK_INT>=30) {
            getWindow().setDecorFitsSystemWindows(false);
            holder.setOnApplyWindowInsetsListener((v,win)->{
                android.graphics.Insets b=win.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
                v.setPadding(b.left,b.top,b.right,b.bottom);
                return win;
            });
        }
        setContentView(holder);
    }
    private void problem(String message) {
        if(!isFinishing() && !isDestroyed())
            new AlertDialog.Builder(this).setTitle("Fart Piano").setMessage(message)
                .setPositiveButton("Close",(d,w)->finish()).show();
    }
    void notifyUser(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}

    @Override protected void onResume() {
        super.onResume();
        if(view!=null) {
            output=new Output();
            output.start();
            view.invalidate();
        }
    }
    @Override protected void onPause(){
        if(view!=null) {
            view.resetTouches();
            synth.stop();
            if(output!=null)output.shutdown();
            output=null;
        }
        super.onPause();
    }
    void exportTake(){
        if(pending!=null) return;
        pending=synth.copyTake();
        if(pending.length==0){pending=null;notifyUser("Record a take first.");return;}
        Intent pick=new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
            .setType("audio/wav").putExtra(Intent.EXTRA_TITLE,"Fart Piano.wav");
        try {startActivityForResult(pick,SAVE);}
        catch(ActivityNotFoundException e){pending=null; notifyUser("No document picker available.");}
    }
    @Override protected void onActivityResult(int request,int result,Intent data) {
        super.onActivityResult(request,result,data);
        if(request!=SAVE)return;
        short[] take=pending;
        pending=null;
        if(result!=RESULT_OK || data==null || data.getData()==null || take==null)return;
        Uri path=data.getData();
        if(!"content".equals(path.getScheme())){notifyUser("Choose a document location."); return;}
        new Thread(()->{
            String outcome;
            try(OutputStream stream=getContentResolver().openOutputStream(path,"wt")){
                if(stream==null) throw new IOException("No output stream");
                Sampler.writeWav(stream,take);
                outcome="WAV saved.";
            } catch(Exception e){outcome="Could not save. Try a different location.";}
            final String message=outcome;
            runOnUiThread(()->notifyUser(message));
        },"WAV export").start();
    }

    private final class Output extends Thread {
        private final AtomicBoolean running=new AtomicBoolean(true);
        Output(){super("Piano output");}
        void shutdown(){
            running.set(false);
            interrupt();
        }
        @Override public void run() {
            android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_AUDIO);
            AudioTrack sink=null;
            try {
                final int mono=AudioFormat.CHANNEL_OUT_MONO, pcm=AudioFormat.ENCODING_PCM_FLOAT;
                int minimum=AudioTrack.getMinBufferSize(Sampler.RATE,mono,pcm);
                int frames=192;
                AudioManager manager=(AudioManager)getSystemService(AUDIO_SERVICE);
                String prop=manager.getProperty(AudioManager.PROPERTY_OUTPUT_FRAMES_PER_BUFFER);
                if(prop!=null) {
                    try {frames=Math.max(96,Math.min(512,Integer.parseInt(prop)));}catch(NumberFormatException ignored){}
                }
                sink=new AudioTrack.Builder()
                    .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                       .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                    .setAudioFormat(new AudioFormat.Builder().setEncoding(pcm).setSampleRate(Sampler.RATE)
                       .setChannelMask(mono).build())
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
                    .setBufferSizeInBytes(Math.max(minimum,frames*16)).build();
                sink.setBufferSizeInFrames(frames*3);
                float[] block=new float[frames];
                boolean playing=false;
                int quiet=0;
                while(running.get()) {
                    if(!playing){
                        synth.awaitInput();
                        if(!running.get())break;
                        sink.play();playing=true;
                    }
                    synth.render(block);
                    int n=0;
                    while(n<block.length && running.get()){
                        int written=sink.write(block,n,block.length-n,AudioTrack.WRITE_BLOCKING);
                        if(written<0)throw new IllegalStateException("Output stopped");
                        n+=written;
                    }
                    // Keep short gaps between notes responsive, then release the output path.
                    quiet=synth.active()?0:quiet+block.length;
                    if(quiet>=Sampler.RATE) {
                        sink.pause();sink.flush();playing=false;quiet=0;
                    }
                }
            }catch(InterruptedException done) {
                interrupt();
            }catch(RuntimeException ex) {
                runOnUiThread(()->{if(running.get()) problem("Audio output unavailable. Reopen the app to try again.");});
            }finally{
                if(sink!=null)sink.release();
            }
        }
    }
}
