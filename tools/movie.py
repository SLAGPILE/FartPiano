"""Compose the vertical short or --wide Twitter cut using the same PrintPanel frames."""
from PIL import Image, ImageDraw, ImageFont, ImageFilter
import math, csv, pathlib, functools, subprocess, sys
import numpy as np
from scipy.io import wavfile
from math import sin,cos,pi,exp
root=pathlib.Path('build')
wide='--wide' in sys.argv[1:]
W,H=(1920,1080) if wide else (1080,1920)
FPS=30
panel_xy=(56,289) if wide else (40,392)
roll=(1090,287,1864,950) if wide else (39,1084,1041,1602)
rx,ry,rx2,ry2=roll
px,py=panel_xy
cream='#fff1ce'; ink='#061f22'; amber='#ffc75e'; verm='#ff6d36'; jade='#8cf5cd'
palette=['#ff894d','#ffb750','#83e9be','#ef9567','#5fdfc5','#ffbd52','#ffa557','#f98062','#ffc34e','#fb7747','#81e9cd','#e2f282']
with open("demo/score.csv",newline="") as song:
    notes=[list(map(int,row)) for row in csv.reader(song)]
names=[row.split(chr(34))[1] for row in pathlib.Path('source/Names.h').read_text().splitlines() if chr(34) in row]
pitches=sorted(set(n for t,p,n,d,v in notes),reverse=True)
panel=np.memmap("build/panel.bgr",dtype=np.uint8,shape=(600,650,1000,3),mode='r')
sr,sound=wavfile.read(root/'Fart Piano.wav')
audio=sound[:,0]
@functools.lru_cache(200)
def font(sz,face='consolab'):
    return ImageFont.truetype('C:/Windows/Fonts/'+face+'.ttf',sz)
def text(d,pt,s,sz,col,face='consolab',anchor='mm'):
    d.text(pt,s,font=font(sz,face),fill=col,anchor=anchor)
def fourstar(d,x,y,r,col):
    pts=[]
    for k in range(4):
        a=k*pi*.5
        for j in range(13):
            t=j/12
            u,v=(1-t)**3,t**3
            pts.append((x+r*(u*cos(a)-v*sin(a)),y+r*1.2*(u*sin(a)+v*cos(a))))
    d.polygon(pts,fill=col)
def environment():
    y,x=np.mgrid[0:H,0:W].astype(np.float32)
    rg=np.random.default_rng(67)
    if wide:
        v=1-((x-920)/1320)**2-((y-250)/980)**2
    else:
        v=1-((x-480)/880)**2-((y-340)/1430)**2
    v=np.clip(v,0,1)
    a=np.array([5,32,34])+v[:,:,None]*np.array([10,52,49])
    a+=rg.normal(0,3,(H,W,1))
    paper=Image.fromarray(np.clip(a,0,255).astype('uint8'))
    d=ImageDraw.Draw(paper)
    # Screenprint stars, thin orbital paths and broad striped pinlines
    for _ in range(420):
        x,y=rg.integers(0,W),rg.integers(0,H)
        r=float(rg.uniform(.2,1.9))
        d.ellipse((x-r,y-r,x+r,y+r),fill=rg.choice(['#57786a','#2b685c','#9e906a']))
    for k in [0,14,20]:
        if wide:
            d.ellipse((-235-k,-418,2110+k,437),outline='#316661',width=2)
            d.ellipse((-310-k,712,2248+k,1340),outline='#35655e',width=2)
        else:
            d.ellipse((-290+k,-670,1480+k,489),outline='#357068',width=2)
            d.ellipse((-390-k,1470+k,1498,2410),outline='#35655e',width=2)
    for k,col in enumerate(['#f3602c','#ecad4d','#f3dfb1','#48aa91']):
        if wide:
            # Opposite corners frame the new composition without touching the playing area.
            pts=[(x,round(173-243*math.sin(x/540)-k*26)) for x in range(-6,620,2)]
            band=pts+[(x,y-22) for x,y in reversed(pts)]
            d.polygon(band,fill=col)
            d.polygon([(W-x,H-round(y*.61)) for x,y in band],fill=col)
        else:
            pts=[(x,round(90-240*math.sin(x/650)-k*21)) for x in range(-5,600,3)]
            d.polygon(pts+[(x,y-16) for x,y in reversed(pts)],fill=col)
            pts=[(x,round(1825-162*math.sin((x-570)/393)+k*27)) for x in range(-6,1090,2)]
            d.polygon(pts+[(x,y+22) for x,y in reversed(pts)],fill=col)
    shadow=Image.new('L',(W,H),0); sd=ImageDraw.Draw(shadow)
    for rect in [(px-3,py+15,px+1003,py+676),(rx,ry+31,rx2+4,ry2+16)]:
        sd.rounded_rectangle(rect,radius=26,fill=186)
    paper.paste((0,7,8),(0,0,W,H),shadow.filter(ImageFilter.GaussianBlur(22)))
    d=ImageDraw.Draw(paper)
    d.rounded_rectangle((px-3,py-2,px+1003,py+661),radius=13,fill='#28190e',outline='#442819',width=3)
    d.rounded_rectangle(roll,radius=23,fill='#031416',outline='#526657',width=3)
    d.rounded_rectangle((rx+7,ry+7,rx2-7,ry2-10),radius=16,fill='#0e2527',outline='#233936',width=2)
    return paper
bg=environment()
title_path=pathlib.Path('demo/Introducing the Fart Piano.srt')
movie_path=root/'Introducing the Fart Piano - Twitter.mp4' if wide else root/'Introducing the Fart Piano.mp4'
def read_titles(path):
    def seconds(timestamp):
        h,m,s=timestamp.replace(',','.').split(':')
        return int(h)*3600+int(m)*60+float(s)
    rows=[]
    previous_end=0
    for cue in path.read_text(encoding='utf-8-sig').strip().split('\n\n'):
        index,span,first,second=cue.splitlines()
        start,end=map(seconds,span.split(' --> '))
        if start!=previous_end or end<=start:
            raise ValueError(f'Check caption timing at cue {index}')
        rows.append((start,first,second))
        previous_end=end
    if previous_end!=20:raise ValueError('Captions must cover 20 seconds')
    return rows
captions=read_titles(title_path)
@functools.lru_cache(None)
def headline(s,primary):
    size=(142 if primary else 78) if wide else (128 if primary else 73)
    face='COOPBL' if primary else 'FRAHV'
    while font(size,face).getlength(s)>(1240 if wide else 852):size-=1
    f=font(size,face)
    x0,y0,x1,y1=f.getbbox(s)
    w=x1-x0+38;h=y1-y0+38
    im=Image.new("RGBA",(w,h))
    d=ImageDraw.Draw(im)
    for dy,col,width in ([(9,'#081a1b',6),(6,'#8b331d',4),(3,'#bc4928',4),(0,amber,1)] if primary else [(5,ink,3),(0,cream,0)]):
        d.text((19-x0,19-y0+dy),s,font=f,fill=col,stroke_width=width,stroke_fill=col)
    return im
def put_title(im,sec):
    start,line1,line2=next(c for c in reversed(captions) if c[0]<=sec)
    t=sec-start
    for primary,line,cy in [(False,line1,73 if wide else 167),(True,line2,181 if wide else 279)]:
        layer=headline(line,primary)
        v=max(0,t-(.04 if primary else 0))
        amt=1-.13*exp(-v*14)*cos(v*26)
        if v<.35:
            layer=layer.resize((round(layer.width*amt),round(layer.height*amt)),Image.Resampling.LANCZOS)
        y=int(cy-layer.height/2+12*exp(-v*20))
        im.paste(layer,(int((W-layer.width)/2)-8,y),layer)
def pitch_name(n):
    return ['C','C#','D','D#','E','F','F#','G','G#','A','A#','B'][n%12]+str(n//12-2)
left=rx+107;right=rx2-32
top=ry+(138 if wide else 106)
step=38 if wide else 29
bot=top+step*len(pitches)+1
header_y=ry+(54 if wide else 44)
def piano_label(d,n,lit=None):
    y=ypos(n)
    dark='#' in pitch_name(n)
    d.rectangle((rx+25,y,left-5,y+step-2),fill=lit or ('#294242' if dark else '#e4d8bd'))
    text(d,(rx+63,y+(step+1)//2),pitch_name(n),23 if wide else 20,cream if dark and not lit else ink)
def xpos(t):
    return round(left+t/7680*(right-left))
def ypos(n):return top+pitches.index(n)*step
def noteRect(t,n,d):
    x=xpos(t%7680);y=ypos(n)
    return (x,y+3,max(x+15,xpos(t%7680+d)-2),y+step-3)
def drawpage(page):
    im=bg.copy()
    d=ImageDraw.Draw(im)
    for i,n in enumerate(pitches):
        y=ypos(n);dark='#' in pitch_name(n)
        d.rectangle((left,y,right,y+step-1),fill='#122f31' if not dark else '#0b2428')
        piano_label(d,n)
        d.line((left,y,right,y),fill='#324848')
    for b in range(33):
        x=xpos(b*240)
        d.line((x,top,x,top+step*len(pitches)),fill=('#60827a' if b%16==0 else '#48665e' if b%4==0 else '#213f3e'),width=2 if b%4==0 else 1)
        if b%4==0 and b<32:
            text(d,(x+5,top-(24 if wide else 20)),str(1+page*2+b//16)+'.'+str(1+(b//4)%4),21,'#99b7ac','consolab','lm')
    for t,p,n,dur,v in notes:
        if t//7680==page:
            box=noteRect(t,n,dur)
            x,y,r,b=box
            d.rounded_rectangle(box,radius=5,fill=palette[p-1])
            d.line((x+4,y+2,r-4,y+2),fill=cream,width=1)
            if r-x>42:text(d,((x+r)//2,(b+y)//2+1),pitch_name(n),17,ink)
    return im
pages=[drawpage(i) for i in range(5)]
panelmask=Image.new("L",(1000,650));ImageDraw.Draw(panelmask).rounded_rectangle((0,0,999,649),radius=8,fill=255)
def frame(i):
    s=i/FPS
    tick=i*64+31
    page=i//120
    im=pages[page].copy()
    d=ImageDraw.Draw(im)
    played=[evt for evt in notes if evt[0]<=tick]
    t,p,_,_,_=played[-1]
    accent=palette[p-1]
    beat=exp(-max((tick-t)/190,0))
    stars=([(103,213,22),(380,78,19),(242,182,39),(548,64,13),(1484,78,25),(1677,177,42),(1819,79,15),
            (173,1007,25),(529,1031,14),(890,1003,27),(1419,1019,17),(1598,986,12)]
           if wide else [(72,212,25),(980,125,30),(1006,319,20),(98,1650,25),(380,1750,41),(635,1804,18),(960,1842,45),(901,1754,10),(187,107,11)])
    for k,(x,y,r) in enumerate(stars):
        fourstar(d,x,y,r*(.9+.2*sin(s*4+k)+beat*.3),[amber,cream,jade][k%3])
    put_title(im,s)
    # Exact VST editor raster with its real note state, playback cursor, and meter.
    inst=Image.frombytes('RGB',(1000,650),panel[i].tobytes(),'raw','BGR')
    im.paste(inst,panel_xy,panelmask)
    d=ImageDraw.Draw(im)
    d.rounded_rectangle((rx+25,header_y-23,rx+93,header_y+23),8,fill=accent)
    text(d,(rx+59,header_y+1),f'{p:02}',33,ink)
    text(d,(rx+109,header_y-1),names[p-1],39,cream,'FRAHV','lm')
    text(d,(rx2-(29 if wide else 78),header_y),'120 BPM',30,cream,'consolab','rm')
    # Output spectrum of the actual master
    samp=i*1600
    segment=audio[samp:samp+1600]
    f=np.abs(np.fft.rfft(segment*np.hanning(len(segment))))
    for j,chunk in enumerate(np.array_split(f[:183],19 if wide else 30)):
        h=int(min(22,max(2,4.9*math.log1p(chunk.max()))))
        x=rx+(397 if wide else 458)+10*j
        d.rounded_rectangle((x,header_y-h,x+6,header_y+h),3,fill=accent if h>3 else '#37635e')
    for t,p,n,dur,v in played:
        age=tick-t
        if t//7680!=page or age>dur+110: continue
        x,y,r,b=noteRect(t,n,dur)
        color=palette[p-1]
        if age<=dur:
            piano_label(d,n,color)
        glow=Image.new('L',(r-x+90,b-y+82))
        ImageDraw.Draw(glow).rounded_rectangle((45,41,45+r-x,41+b-y),6,fill=int(190*max(0,1-max(0,age-dur)/110)))
        im.paste(color,(x-45,y-41,r+45,b+41),glow.filter(ImageFilter.GaussianBlur(10)))
        d.rounded_rectangle((x,y-2,r,b+2),radius=5,fill='#fffadd',outline=color,width=2)
        if r-x>42:text(d,((x+r)//2,(b+y)//2+1),pitch_name(n),17,ink)
    x=xpos(i%120*64)
    for k in range(15,2,-1):
        d2=ImageDraw.Draw(im,'RGBA')
        d2.line((x,top,x,bot),fill=(255,219,113,10),width=k*2)
    d.line((x,top-2,x,bot),fill='#fff3b0',width=4)
    d.polygon([(x-11,top-7),(x+11,top-7),(x,top+7)],fill=amber)
    d.ellipse((x-5,bot-5,x+5,bot+5),fill=cream)
    return im
if __name__=='__main__':
    stills=[int(arg) for arg in sys.argv[1:] if arg!='--wide']
    if stills:
        prefix='wide' if wide else 'frame'
        for i in stills:frame(i).save(f'build/{prefix}{i}.png')
    else:
        cmd=['ffmpeg','-hide_banner','-loglevel','error','-y','-f','rawvideo','-pix_fmt','rgb24','-s',f'{W}x{H}','-r',str(FPS),'-i','-','-i',str(root/'Fart Piano.wav'),'-c:v','libx264','-threads','6','-preset','fast','-crf','16','-pix_fmt','yuv420p','-vf','scale=in_range=full:out_range=tv:out_color_matrix=bt709','-colorspace','bt709','-color_primaries','bt709','-color_trc','bt709','-c:a','aac','-b:a','256k','-ar','48000','-movflags','+faststart',str(movie_path)]
        with subprocess.Popen(cmd,stdin=subprocess.PIPE) as encoder:
            for i in range(600):encoder.stdin.write(frame(i).tobytes())
            encoder.stdin.close()
            assert encoder.wait()==0
