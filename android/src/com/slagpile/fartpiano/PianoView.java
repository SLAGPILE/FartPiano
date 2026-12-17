package com.slagpile.fartpiano;

import android.app.AlertDialog;
import android.graphics.*;
import android.os.SystemClock;
import android.view.*;
import java.util.Arrays;
import java.util.Locale;
import java.util.Random;

final class PianoView extends View {
    private static final int INK=0xff212522, IVORY=0xfffff1ce, GOLD=0xffffc260, MINT=0xff87f0c9,
        TEAL=0xff132c2c, RED=0xffc94a1d, BLACK=0xff080d0c;
    private static final String[] LABELS={"TUNE","TONE","RELEASE","LEVEL"};
    private static final String[] UNITS={" st","%"," ms"," dB"};
    private static final int[] WHITE={0,2,4,5,7,9,11};
    private static final String[] NOTES={"C","C#","D","D#","E","F","F#","G","G#","A","A#","B"};
    private static final Typeface BOLD=Typeface.create("sans-serif-medium",Typeface.BOLD);
    private static final Typeface MONO=Typeface.create("monospace",Typeface.BOLD);
    private static final Typeface LOGO=Typeface.create("serif",Typeface.BOLD_ITALIC);
    private final PianoActivity host;
    private final Sampler synth;
    private final Sampler.Display state=new Sampler.Display();
    private final Bitmap art;
    private Bitmap body;
    private final Paint brush=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final RectF display=new RectF();
    private final RectF[] presets=rects(12), buttons=rects(8), pads=rects(12);
    private final float[] knobs=new float[4];
    private final int[] fingers=new int[32];
    private final String[] values=new String[4];
    private final int[] shown={-999,-999,-999,-999};
    private static final String[] numbers=new String[12];
    static {for(int i=0;i<12;i++) numbers[i]=(i<9?"0":"")+(i+1);}
    private static RectF[] rects(int n){
        RectF[] result=new RectF[n];
        for(int i=0;i<n;i++) result[i]=new RectF();
        return result;
    }
    private final RectF counter=new RectF();
    private float scale,w,h,edge,face,ky,kh,keyW,knobY,radius,startY,startValue;
    private int octaves,whites,base,drag=-1,dragPointer=-1,priorDial=-1,seconds=-1;
    private String time="00:00";
    private long priorTap;
    private boolean land,padMode;

    PianoView(PianoActivity host,Sampler synth){
        super(host);
        this.host=host; this.synth=synth;
        art=BitmapFactory.decodeResource(getResources(),R.drawable.porcelain);
        setFocusable(true);
        setContentDescription("Fart Piano by SLAGPILE. Tap the display to choose a sound. Drag a knob vertically to adjust. Double tap to reset.");
        Arrays.fill(fingers,-1);
    }
    void resetTouches(){
        for(int i=0;i<fingers.length;i++) if(fingers[i]>=0)synth.up(i);
        Arrays.fill(fingers,-1);drag=dragPointer=-1;
        invalidate();
    }
    private static void row(RectF[] areas,int first,int count,float x,float y,float width,float height,float gap) {
        float step=(width+gap)/count;
        for(int j=0;j<count;j++)areas[first+j].set(x+j*step,y,x+(j+1)*step-gap,y+height);
    }
    private void range(){
        base=(land?48:60)+octaves*12;
        whites=land?17:10;
        keyW=(w-2*edge)/whites;
    }
    @Override protected void onSizeChanged(int width,int height,int oldW,int oldH) {
        if(width<1 || height<1)return;
        resetTouches();
        land=width>1.35f*height;
        scale=land?Math.min(width/760f,height/355f):Math.min(width/400f,height/595f);
        w=width/scale; h=height/scale; edge=land?17:14;
        face=land?Math.min(205,h*.393f):Math.min(378,h*.444f);
        float p=face+7, usable=w-2*edge;
        if(land) {
            float square=face-22;
            display.set(edge+square+18,face*.43f,w*.54f,face-12);
            knobY=face*.46f;
            float step=(w*.46f-edge-10)/4;
            radius=Math.min(step*.326f,face*.226f);
            for(int i=0;i<4;i++)knobs[i]=w*.54f+10+step*(i+.5f);
            row(presets,0,12,edge,p,usable,35,4);
            float sy=p+45, cell=usable/10;
            row(buttons,0,5,edge,sy,5.2f*cell,37,4);
            row(buttons,5,3,edge+5.2f*cell+6,sy,3.35f*cell,37,4);
            counter.set(edge+8.6f*cell+5,sy,w-edge,sy+37);
            ky=sy+44;
        } else {
            float square=face*.49f-14;
            display.set(edge+square+14,face*.272f,w-edge-7,face*.49f+4);
            knobY=face*.718f;
            radius=Math.min(usable*.078f,face*.092f);
            for(int i=0;i<4;i++)knobs[i]=edge+usable*(i+.5f)/4;
            float ph=Math.min(45,h*.057f);
            row(presets,0,6,edge,p,usable,ph,5);
            row(presets,6,6,edge,p+ph+5,usable,ph,5);
            float sy=p+2*ph+15;
            row(buttons,0,5,edge,sy,usable,ph,4);
            row(buttons,5,3,edge,sy+ph+5,usable*.73f,ph,4);
            counter.set(edge+usable*.73f+5,sy+ph+5,w-edge,sy+2*ph+5);
            ky=sy+2*ph+14;
        }
        kh=h-ky-10;
        int cols=land?6:4, rows=12/cols;
        for(int i=0;i<rows;i++)row(pads,i*cols,cols,edge,ky+i*kh/rows,usable,kh/rows-5,6);
        range();
        body=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888);
        Canvas bg=new Canvas(body);
        bg.scale(scale,scale);
        chassis(bg);
    }
    private void color(int rgb){
        brush.setShader(null);brush.setColor(rgb);
    }
    private void box(Canvas c,float l,float t,float r,float b,float curve,int col){
        color(col);c.drawRoundRect(l,t,r,b,curve,curve,brush);
    }
    private void gradient(Canvas c,float l,float t,float r,float b,float arc,int a,int z){
        brush.setColor(Color.WHITE);
        brush.setShader(new LinearGradient(0,t,0,b,a,z,Shader.TileMode.CLAMP));
        c.drawRoundRect(l,t,r,b,arc,arc,brush);
    }
    private void circle(Canvas c,float x,float y,float rad,int a,int z) {
        brush.setColor(Color.WHITE);
        brush.setShader(new LinearGradient(x-rad*.45f,y-rad,x+rad*.5f,y+rad,a,z,Shader.TileMode.CLAMP));
        c.drawCircle(x,y,rad,brush);
    }
    private void text(Canvas c,String name,float x,float y,float max,float size,Typeface font,int col) {
        color(col);brush.setTypeface(font);brush.setTextSize(size);brush.setTextAlign(Paint.Align.CENTER);
        float width=brush.measureText(name);
        if(width>max)brush.setTextSize(size*max/width);
        c.drawText(name,x,y-(brush.ascent()+brush.descent())*.5f,brush);
    }
    private void chassis(Canvas c) {
        c.drawColor(TEAL);
        gradient(c,0,0,w,face,0,0xfffff1d4,0xffcfb991);
        box(c,0,face-3,w,face+1,0,0xff7d603d);
        gradient(c,0,ky-5,w,h,0,BLACK,0xff442f21);
        Random wood=new Random(73);
        for(int j=0;j<2;j++){
            float x=j==0?0:w-edge+4;
            gradient(c,x,0,x+edge-4,h,0,0xffbb7441,0xff50250f);
            for(int k=0;k<60;k++) {
                color(wood.nextBoolean()?0x28ffcd82:0x330e0a02);
                float u=x+wood.nextFloat()*(edge-4);
                brush.setStrokeWidth(.65f); c.drawLine(u,0,u+wood.nextFloat()*3-1.5f,h,brush);
            }
            box(c,x,0,x+1,h,0,0x90ffe5c4);
            box(c,x+edge-5.4f,0,x+edge-3,h,0,0xaa100803);
        }
        float square=land?face-22:face*.49f-14;
        RectF picture=new RectF(edge+4,11,edge+4+square,11+square);
        box(c,picture.left-3,8,picture.right+3,picture.bottom+3,5,INK);
        box(c,picture.left-1.5f,9.5f,picture.right+1.5f,picture.bottom+1.5f,4,GOLD);
        color(Color.WHITE);c.drawBitmap(art,null,picture,brush);
        float tx=display.centerX(), tw=display.width(), titleH=display.top;
        float size=Math.min(titleH*.57f,tw*.192f);
        text(c,"Fart Piano",tx,titleH*.435f+1.6f,tw,size,LOGO,0xff732916);
        text(c,"Fart Piano",tx,titleH*.435f,tw,size,LOGO,RED);
        float by=titleH*.827f;
        brush.setLetterSpacing(.09f);
        text(c,"PORCELAIN AUDIO",tx,by,tw*.61f,Math.min(14,titleH*.185f),BOLD,INK);
        brush.setLetterSpacing(0f);
        for(int i=0;i<3;i++){
            int col=i==0?RED:i==1?0xffc3852d:0xff296c63;
            float y=by+(i-1)*3;
            box(c,display.left,y,tx-tw*.33f,y+2,0,col);
            box(c,tx+tw*.33f,y,display.right,y+2,0,col);
        }
        box(c,display.left-2,display.top-2,display.right+2,display.bottom+2,6,0xff80684f);
        gradient(c,display.left,display.top,display.right,display.bottom,5,0xff031311,0xff163431);
        for(int i=0;i<4;i++) {
            float x=knobs[i],y=knobY,r=radius;
            for(int n=-10;n<=10;n++){
                double a=n*Math.PI/12;
                float sn=(float)Math.sin(a),cs=(float)Math.cos(a),s=n%5==0?1.32f:1.23f;
                color(n==0?RED:INK); brush.setStrokeWidth(n%5==0?1.8f:.9f);
                c.drawLine(x+sn*r*1.11f,y-cs*r*1.11f,x+sn*r*s,y-cs*r*s,brush);
            }
            circle(c,x+1,y+4,r+2,0x55000000,0x30000000);
            circle(c,x,y+2,r,0xff443e37,0xff120f0c);
            circle(c,x,y,r*.98f,0xff948c7b,BLACK);
            for(int k=0;k<52;k++){
                double a=k*Math.PI/26;
                float sn=(float)Math.sin(a)*r,cs=(float)Math.cos(a)*r;
                color(0xc7191918);brush.setStrokeWidth(1.4f);
                c.drawLine(x+.8f*sn,y-.8f*cs,x+sn,y-cs,brush);
            }
            circle(c,x,y-1,r*.85f,0xff454647,0xff111411);
            circle(c,x,y-1,r*.63f,0xff191819,0xff8a8172);
            circle(c,x,y-1,r*.58f,0xffffeaba,0xff937246);
            float labelY=land?face*.83f:face*.9f;
            text(c,LABELS[i],x,labelY,r*2.85f,land?14:13,BOLD,INK);
        }
        for(RectF b:presets)button(c,b,0xfffff1d6,0xffb4a07e);
        for(int i=0;i<buttons.length;i++) {
            RectF b=buttons[i];
            if(i==4)button(c,b,0xfff58443,0xffc84921);
            else button(c,b,0xff41635e,0xff243c3b);
        }
        box(c,counter.left,counter.top,counter.right,counter.bottom,5,0xff091b1b);
        color(INK);brush.setStrokeWidth(1);
    }
    private void button(Canvas c,RectF b,int col,int shadow) {
        box(c,b.left-1,b.top-1,b.right+1,b.bottom+1,5,BLACK);
        gradient(c,b.left,b.top,b.right,b.bottom-2,4,col,shadow);
        box(c,b.left+3,b.top+1,b.right-3,b.top+2,1,0x60ffffff);
    }

    private void screen(Canvas c){
        int p=state.preset;
        float x=display.centerX(),y=display.centerY(),width=display.width()-14,ht=display.height();
        boolean moving=state.demo || state.recording || state.replay;
        text(c,(state.demo?"DEMO  ":state.recording?"REC  ":state.replay?"PLAY  ":"PRESET  ")+numbers[p],
             x,display.top+ht*.20f,width,Math.min(13,ht*.18f),MONO,GOLD);
        text(c,Sampler.NAMES[p],x,y,width,Math.min(26,ht*.36f),BOLD,IVORY);
        float[] wave=synth.shape[p];
        float dx=width/wave.length;
        y+=ht*.29f;
        brush.setStrokeWidth(Math.max(.75f,dx));
        for(int i=0;i<wave.length;i++){
            float u=display.left+7+i*dx, a=.4f+wave[i]*ht*.147f;
            color(i<=wave.length*state.cursor?GOLD:0xff59b597);c.drawLine(u,y-a,u,y+a,brush);
        }
        for(int i=0;i<4;i++){
            float angle=(Sampler.normalized(i,state.knobs[i])-.5f)*5*(float)Math.PI/3;
            float sn=(float)Math.sin(angle)*radius,cs=(float)Math.cos(angle)*radius;
            float k=knobs[i];
            color(IVORY);brush.setStrokeWidth(3);c.drawLine(k+sn*.61f,knobY-cs*.61f,k+sn*.94f,knobY-cs*.94f,brush);
            if(drag==i){
                float center=land?face*.83f:face*.9f;
                if(shown[i]!=state.knobs[i]){
                    shown[i]=state.knobs[i];values[i]=shown[i]+UNITS[i];
                }
                box(c,k-radius*1.44f,center-11,k+radius*1.44f,center+11,4,INK);
                text(c,values[i],k,center,radius*2.69f,14,MONO,IVORY);
            }
        }
        for(int i=0;i<12;i++) {
            RectF b=presets[i];
            if(i==p)button(c,b,0xffff9245,RED);
            text(c,numbers[i],b.centerX(),b.centerY()-1,b.width()-4,17,MONO,i==p?IVORY:INK);
        }
        for(int i=0;i<8;i++){
            String label;
            switch(i) {
                case 0:label=padMode?"KEYS":"PADS";break;
                case 1:label="OCT −";break;
                case 2:label="OCT +";break;
                case 3:label=state.demo?"STOP":"DEMO";break;
                case 4:label="FLUSH";break;
                case 5:label=state.recording?"STOP":"REC";break;
                case 6:label=state.replay?"STOP":"PLAY";break;
                default:label="SAVE WAV";
            }
            RectF b=buttons[i];
            boolean lit=i==3&&state.demo || i==5&&state.recording || i==6&&state.replay;
            boolean dim=(i==1||i==2)&&padMode || i==1&&octaves==-2 || i==2&&octaves==2
                || i>=6&&(!state.hasTake||state.recording);
            if(lit)button(c,b,0xfffc7547,0xffb93218);
            text(c,label,b.centerX(),b.centerY()-1,b.width()-9,Math.min(15,b.height()*.37f),BOLD,dim?0xff96aaa4:IVORY);
        }
        int now=state.frames/Sampler.RATE;
        if(seconds!=now){ seconds=now; time=String.format(Locale.ROOT,"%02d:%02d",now/60,now%60); }
        text(c,time,counter.centerX(),counter.centerY()-2,counter.width()-8,17,MONO,state.recording?GOLD:MINT);
        float fraction=state.frames/(float)(state.demo?20*Sampler.RATE:Sampler.LIMIT);
        if(moving || state.hasTake)box(c,counter.left+3,counter.bottom-6,counter.left+3+(counter.width()-6)*fraction,counter.bottom-3,1,GOLD);
        if(moving || state.peak>.0001f || state.cursor>=0 || wasMoving)postInvalidateDelayed(24);
        wasMoving=moving || state.peak>.0001f || state.cursor>=0;
    }
    private boolean wasMoving;
    private int whiteNote(int i){return base+12*(i/7)+WHITE[i%7];}
    private boolean sharp(int i){return i%7!=2 && i%7!=6 && i<whites-1;}
    private void keyboard(Canvas c){
        if(padMode){
            for(int i=0;i<12;i++){
                RectF b=pads[i];boolean on=state.pads[i];
                button(c,b,on?0xffffa861:i>=8?0xffdeb370:0xffffefd0,on?RED:i>=8?0xffad703e:0xffbda888);
                text(c,numbers[i],b.centerX(),b.top+b.height()*.30f,b.width()-10,14,MONO,on?IVORY:0xff853719);
                text(c,Sampler.NAMES[i],b.centerX(),b.top+b.height()*.65f,b.width()-9,16,BOLD,on?IVORY:INK);
            }
            return;
        }
        for(int i=0;i<whites;i++){
            float x=edge+i*keyW;
            int note=whiteNote(i); boolean on=state.keys[note];
            float y=ky+(on?4:0);
            gradient(c,x,y,x+keyW-1,ky+kh,3,0xff938675,on?0xff9b3e20:0xffb19e86);
            gradient(c,x,y,x+keyW-1,ky+kh-(on?3:8),3,on?0xffe75119:0xffbcb19f,on?0xffffbc51:0xfffff8e7);
            box(c,x+1,y,x+2,ky+kh-9,0,0x70ffffff);
            if(note%12==0 || on)text(c,NOTES[note%12]+(note/12-2),x+keyW*.5f,ky+kh-25,keyW-4,14,MONO,on?INK:0xff887961);
        }
        float r=keyW*.304f;
        for(int i=0;i<whites;i++) if(sharp(i)) {
            float x=edge+(i+1)*keyW;
            boolean on=state.keys[whiteNote(i)+1];float end=ky+kh*.60f+(on?4:0);
            box(c,x-r-2,ky,x+r+3,end+4,4,0x51000000);
            gradient(c,x-r,ky,x+r,end,3,BLACK,on?0xff983d20:0xff292322);
            gradient(c,x-r+2,ky,x+r-2,end-8,2,on?RED:0xff414342,on?GOLD:0xff090909);
            box(c,x-r+2,ky,x-r+3,end-8,0,0x50ffffff);
            box(c,x-r+2,end-9,x+r-2,end-8,0,0x80ffffff);
        }
        gradient(c,edge,ky,w-edge,ky+19,0,0x98000000,0x00000000);
        box(c,edge,ky,w-edge,ky+2,0,0xff982e17);
    }
    @Override protected void onDraw(Canvas c){
        if(body==null)return;
        synth.snapshot(state);
        color(Color.WHITE);c.drawBitmap(body,0,0,brush);
        c.save(); c.scale(scale,scale);
        screen(c);keyboard(c);c.restore();
    }
    private int keyAt(float x,float y) {
        if(x<edge || x>=w-edge || y<ky || y>ky+kh)return -1;
        if(padMode){for(int i=0;i<12;i++)if(pads[i].contains(x,y))return 128+i;return -1;}
        if(y<ky+kh*.6f)for(int i=0;i<whites;i++)if(sharp(i) && Math.abs(x-edge-(i+1)*keyW)<keyW*.304f)
            return whiteNote(i)+1;
        return whiteNote(Math.min(whites-1,(int)((x-edge)/keyW)));
    }
    private void finger(int id,float x,float y){
        int note=keyAt(x,y);
        if(note==fingers[id])return;
        if(fingers[id]>=0)synth.up(id);
        fingers[id]=note;
        if(note>=128) synth.down(id,60,note-128,116);
        else if(note>=0) synth.down(id,note,-1,Math.min(127,95+Math.round(32*(y-ky)/kh)));
        postInvalidateDelayed(16);
    }
    private void control(int i){
        switch(i) {
            case 0:resetTouches();padMode=!padMode;break;
            case 1:case 2:
                if(!padMode){resetTouches();octaves=Math.max(-2,Math.min(2,octaves+(i==1?-1:1)));range();}
                break;
            case 3:resetTouches();synth.toggleDemo();break;
            case 4:resetTouches();synth.stop();break;
            case 5:
                if(state.hasTake && !state.recording) {
                    new AlertDialog.Builder(host).setTitle("Replace this take?")
                        .setMessage("Save a WAV first if you want to keep this recording.")
                        .setPositiveButton("Record",(dialog,which)->{synth.toggleRecord();invalidate();})
                        .setNegativeButton("Cancel",null).show();
                } else synth.toggleRecord();
                break;
            case 6:case 7:
                if(state.recording){host.notifyUser("Stop recording first.");return;}
                if(!state.hasTake){host.notifyUser("Tap REC to capture up to a minute of piano audio.");return;}
                if(i==6)synth.toggleReplay();else host.exportTake();
                break;
        }
        invalidate();
    }
    private void pressed(int id,float x,float y){
        if(y>=ky){finger(id,x,y);return;}
        if(x>=edge && x<display.left-6 && y>=10 && y<=display.bottom){
            new AlertDialog.Builder(host).setTitle("Fart Piano  ·  SLAGPILE")
                .setMessage("Play chords with multiple fingers. Tap PADS for one-shot percussion or the display for a preset list. Drag knobs vertically, or double-tap to reset. FLUSH stops playback.\n\nREC captures up to 60 seconds of the instrument. Use SAVE WAV before closing the app. No microphone, network or account required.\n\nVersion 1.0.3  ·  GNU AGPLv3\nCC0 recordings from Freesound. Credits and license texts are included in the app assets.")
                .setPositiveButton("Close",null).show();
            return;
        }
        if(display.contains(x,y)){
            new AlertDialog.Builder(host).setTitle("Select a preset").setItems(Sampler.NAMES,(d,n)->{
                synth.select(n);invalidate();}).show();
            return;
        }
        for(int i=0;i<12;i++)if(presets[i].contains(x,y)){synth.select(i);return;}
        for(int i=0;i<8;i++)if(buttons[i].contains(x,y)){control(i);return;}
        for(int i=0;i<4;i++) if(Math.hypot(x-knobs[i],y-knobY)<radius*1.49f && drag<0) {
            long now=SystemClock.uptimeMillis();drag=i;dragPointer=id;startY=y;
            if(priorDial==i && now-priorTap<320) synth.adjust(i,Sampler.normalized(i,Sampler.DEFAULT[i]));
            priorDial=i;priorTap=now;
            synth.snapshot(state);
            startValue=Sampler.normalized(i,state.knobs[i]);
            return;
        }
    }
    @Override public boolean onTouchEvent(MotionEvent e){
        int a=e.getActionMasked(),idx=e.getActionIndex(),id=e.getPointerId(idx);
        synth.snapshot(state);
        if(a==MotionEvent.ACTION_DOWN || a==MotionEvent.ACTION_POINTER_DOWN) pressed(id,e.getX(idx)/scale,e.getY(idx)/scale);
        else if(a==MotionEvent.ACTION_MOVE) {
            for(int j=0;j<e.getPointerCount();j++){
                int ptr=e.getPointerId(j);
                float x=e.getX(j)/scale,y=e.getY(j)/scale;
                if(ptr==dragPointer && drag>=0)synth.adjust(drag,startValue+(startY-y)/155f);
                else if(fingers[ptr]>=0) finger(ptr,x,y);
            }
        } else if(a==MotionEvent.ACTION_CANCEL){resetTouches();}
        else if(a==MotionEvent.ACTION_UP || a==MotionEvent.ACTION_POINTER_UP) {
            if(id==dragPointer)dragPointer=drag=-1;
            if(fingers[id]>=0)synth.up(id);
            fingers[id]=-1;
        }
        invalidate();
        return true;
    }
}
