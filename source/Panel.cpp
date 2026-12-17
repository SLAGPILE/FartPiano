#include "Instrument.h"
#include <BinaryData.h>
using namespace juce;
namespace {
using R=Rectangle<float>;
using P=Point<float>;
using G=Graphics;
constexpr int W=1000,H=650;
constexpr float pi=MathConstants<float>::pi;
Colour c(unsigned col){return Colour(0xff000000|col);}
const Colour ink=c(0x242925), cream=c(0xf6e8cb), gold=c(0xf7c378), orange=c(0xca461d);
void line(G& g,Colour color,float x,float y,float x2,float y2,float w=1){
    g.setColour(color);g.drawLine(x,y,x2,y2,w);
}
void box(G& g,R r,Colour color,float arc=0){
    g.setColour(color);g.fillRoundedRectangle(r,arc);
}
void grad(G& g,R r,unsigned top,unsigned bot,float arc=0,bool horiz=false){
    g.setGradientFill(ColourGradient(c(top),r.getX(),r.getY(),c(bot),horiz?r.getRight():r.getX(),horiz?r.getY():r.getBottom(),false));
    g.fillRoundedRectangle(r,arc);
}
void disc(G& g,float x,float y,float radius,unsigned a,unsigned b){
    g.setGradientFill(ColourGradient(c(a),x-radius*.4f,y-radius,c(b),x+radius*.4f,y+radius,false));
    g.fillEllipse(x-radius,y-radius,2*radius,2*radius);
}
void label(G& g,String s,R r,float h,Colour col,String family="Arial",int style=Font::bold,
           int align=Justification::centred,float track=0){
    g.setColour(col);g.setFont(Font(FontOptions(family,h,style)).withExtraKerningFactor(track));
    g.drawText(s,r,align,false);
}
void grain(G& g){
    Image im(Image::ARGB,W,345,true,SoftwareImageType());
    Random rng(56);
    for(int y=0;y<345;++y){
        int streak=rng.nextInt(8);
        for(int x=31;x<W-31;++x)
            im.setPixelAt(x,y,(rng.nextBool()?Colours::white:Colours::black).withAlpha((uint8)(rng.nextInt(10)+streak)));
    }
    g.drawImageAt(im,0,0);
}
void wood(G& g,int offset){
    g.saveState();g.setOrigin(offset,0);
    grad(g,{0,0,36,H},0xb15e31,0x38190e,6,true);
    Image timber(Image::RGB,30,H,false,SoftwareImageType());
    Random rng(42+offset);
    for(int y=0;y<H;++y)for(int x=0;x<30;++x){
        double t=x+1.8*std::sin(.021*y+.13*x)+2.9*std::sin(.01*y)+std::sin(y*.048+x*.07)*.39;
        double value=.51+.12*std::sin(t*.94)+.13*std::sin(t*4.8)+.09*std::sin(t*9.9)+.09*rng.nextFloat()
            +.16*std::cos(.28*x)-.26*std::pow((double)y/H,2.);
        timber.setPixelAt(x,y,c(0x361406).interpolatedWith(c(0xdf8d52),(float)value));
    }
    g.drawImageAt(timber,3,0);
    for(int k=0;k<6;k++){
        const float a=1.f/(k+2.f);
        line(g,Colours::black.withAlpha(a),35-k,0,35-k,H,1);
        line(g,cream.withAlpha(a*.8f),1+k,0,1+k,H,1);
    }
    line(g,cream.withAlpha(.6f),3,2,33,2,2);
    line(g,Colours::black.withAlpha(.55f),3,H-3,33,H-3,5);
    g.restoreState();
}
void screw(G& g,float x,float y,float a){
    disc(g,x,y+1,7,0x5e4933,0xfffbe2);disc(g,x,y,6,0x171619,0x645849);
    disc(g,x,y,5,0xfff4cc,0x887960);
    line(g,ink,x-4*std::cos(a),y-4*std::sin(a),x+4*std::cos(a),y+4*std::sin(a),1.65);
}
P radial(float x,float y,float r,float a){return {x+r*std::sin(a),y-r*std::cos(a)};}
constexpr float dialX(int i){return 448.f+i*137.f;}
constexpr float dy=253;
void knob(G& g,float x,int i){
    const float y=dy;
    for(int k=0;k<=30;k++){
        float a=(k-15)*pi/18;
        g.setColour(k==15?orange:ink);
        g.drawLine({radial(x,y,44,a),radial(x,y,k%5==0?52:48,a)},k%5==0?2.2f:1.f);
    }
    for(int j=15;j>=0;--j){
        g.setColour(Colours::black.withAlpha(.067f));
        g.fillEllipse(x-38-j*.48f,y-30-j*.46f,78+j,78+j);
    }
    disc(g,x,y+3,41,0x37322d,0x17120c);
    disc(g,x,y,40,0x0b1010,0x776750);
    disc(g,x,y,38,0xada898,0x07090b);
    for(int k=0;k<72;++k){
        float a=k*pi/36;
        g.setColour(c(0x090b0b).withAlpha(.8f));
        g.drawLine({radial(x,y,29,a),radial(x,y,38,a)},1.8);
    }
    disc(g,x,y-2,34,0x0a1011,0x151719);
    disc(g,x,y-3,33,0x65665e,0x090d0e);
    disc(g,x,y-3,30,0x303234,0x161a1b);
    disc(g,x,y-3,25,0x121517,0x78766b);
    disc(g,x,y-3,23.8,0xf9dda4,0x7f694a);
    for(int j=0;j<240;++j){
        float a=j*pi/120;
        g.setColour(cream.withAlpha(.07f+.29f*std::pow(std::cos(a*2+.65f),4.f)));
        g.drawLine({P(x,y-3),radial(x,y-3,22,a)},.65f);
    }
    for(int k=5;k<23;k+=2){
        g.setColour(ink.withAlpha(.095f));g.drawEllipse(x-k,y-3-k,k*2,k*2,.65);
    }
    const char* names[]={"TUNE","TONE","RELEASE","LEVEL"};
    label(g,names[i],{x-60,302,120,23},18,ink,"Arial",Font::bold,Justification::centred,.09f);
}
void plate(G& g){
    g.fillAll(c(0x181514));
    grad(g,{35,4,930,345},0xf2e4c7,0xbea985);
    grad(g,{35,5,930,329},0xf6ebd6,0xd5c4a4);
    grain(g);
    line(g,cream,36,5,964,5,3);line(g,c(0x422f20),36,342,964,342,3);
    grad(g,{35,345,930,88},0x284344,0x112121);
    line(g,c(0x5b7570),36,347,964,347);
    line(g,c(0x030704),36,430,964,430,4);
    wood(g,0);wood(g,964);
    for(float x:{48.f,952.f}){
        screw(g,x,19,x*.8f);screw(g,x,327,x*.63f);
        screw(g,x,389,x*.55f);
    }
    // Recessed brass frame and printed enamel artwork
    grad(g,{65,22,307,307},0x89745c,0xfff8dd,10);
    grad(g,{67,23,303,303},0x191716,0x403322,9);
    grad(g,{70,26,297,297},0xfce7ad,0x986f3d,8);
    g.saveState();
    Path clip;clip.addRoundedRectangle(73,29,291,291,6);
    g.reduceClipRegion(clip);
    g.setImageResamplingQuality(G::highResamplingQuality);
    auto img=ImageCache::getFromMemory(BinaryData::Porcelain_png,BinaryData::Porcelain_pngSize);
    g.drawImage(img,R(73,29,291,291));
    for(int k=0;k<7;k++){
        g.setColour(Colours::black.withAlpha(.3f/(k+1)));g.drawRoundedRectangle(R(73,29,291,291).reduced(k),6,2);
    }
    g.restoreState();
    auto title=[&](float y,Colour colour){
        label(g,"Fart Piano",{391,y,360,77},77,colour,"Georgia",Font::bold|Font::italic,Justification::centredLeft,-.045f);
    };
    title(16,cream);title(14,c(0x762810));title(11,orange);
    for(int i=0;i<3;i++){
        const float y=34+i*7;
        line(g,i==0?orange:i==1?c(0xd89c3e):c(0x266561),750,y,930,y,5);
    }
    label(g,"PORCELAIN AUDIO",{743,52,194,26},16,ink,"Arial",Font::bold,Justification::centred,.105f);
    grad(g,{391,91,542,100},0x87745c,0xffefcf,10);
    grad(g,{393,92,538,96},0x131513,0x46443a,9);
    grad(g,{398,97,528,85},0x010909,0x132d2b,6);
    for(int i=0;i<2;i++){
        float x=798+61*i;
        grad(g,{x,109,55,61},0x060a09,0x564e40,5);
        grad(g,{x+2,111,51,54},0xe6d1a9,0x7a6c54,4);
        grad(g,{x+3,112,49,48},0xfff5d7,0xd8c6a4,4);
        float sign=i?1.f:-1.f;
        line(g,ink,x+27-5*sign,126,x+27+5*sign,136,3.6);
        line(g,ink,x+27-5*sign,146,x+27+5*sign,135,3.6);
    }
    for(int i=0;i<4;++i) knob(g,dialX(i),i);
    for(int i=0;i<12;i++){
        float x=73+i*71.5f;
        box(g,{x-2,365,72,51},c(0x080b0a),6);
        grad(g,{x,367,68,47},0x5b5952,0x25231d,4);
        grad(g,{x+1,368,66,41},0xfff3d6,0xbba98a,4);
        line(g,cream,x+5,370,x+63,370);
        label(g,String(i+1).paddedLeft('0',2),{x,367,68,39},21,ink);
    }
    grad(g,{36,431,928,211},0x151b19,0x352c23);
    line(g,c(0x98836a),36,642,964,642,1);
    line(g,c(0x1b1914),36,645,964,645,4);
}
constexpr float white=32.f,kx=52.f,ky=435.f;
int noteAt(int i){constexpr int tones[]={0,2,4,5,7,9,11};return 36+i/7*12+tones[i%7];}
bool hasBlack(int i){return i%7!=2 && i%7!=6;}
int lookup(float x,float y){
    if(y<ky||y>630||x<kx||x>=kx+28*white) return -1;
    int i=int((x-kx)/white);
    if(y<ky+118)for(int j=0;j<28;++j)
        if(hasBlack(j)&&std::abs(x-(kx+(j+1)*white))<10) return noteAt(j)+1;
    return noteAt(i);
}
void keys(G& g,const Instrument& a){
    for(int i=0;i<28;i++){
        float x=kx+i*white;
        bool on=a.playing[noteAt(i)];
        float y=ky+(on?6:0);
        grad(g,{x,y,white-1,195},0xece4cf,on?0x9e3d14:0x93836f,3);
        grad(g,{x,y,white-1,184},on?0xf96523:0xaaa699,on?0xffb953:0xfffdf0,3);
        line(g,Colours::white.withAlpha(.65f),x+1,y,x+1,y+182);
        line(g,Colours::black.withAlpha(.15f),x+30,y,x+30,y+182);
        line(g,cream,x+2,y+183,x+29,y+183);
        if(i%7==0) label(g,"C"+String(i/7+1),{x,ky+153,31,24},13,on?ink:c(0x8c826f));
        if(on)disc(g,x+15,ky+145,4,0xfff5ab,0xfeec89);
    }
    for(int i=0;i<28;++i) if(hasBlack(i)){
        float x=kx+(i+1)*white-10;
        bool on=a.playing[noteAt(i)+1];
        float y=ky+(on?6:0);
        for(int q=7;q>0;q--)box(g,{x-q*.6f,y+3,20+q*1.6f,118+q*.75f},Colours::black.withAlpha(.082f),4);
        grad(g,{x,y,20,118},0x050708,on?0xaf360f:0x111112,3);
        grad(g,{x+1,y,18,114},on?0xffae39:0x151616,on?0xef5925:0x373330,2);
        grad(g,{x+2,y,16,104},on?0xf96929:0x282729,on?0xffc652:0x080909,2);
        line(g,c(0x75716b),x+2,y,x+2,y+103);
        line(g,c(0x787672),x+3,y+104,x+17,y+104);
        line(g,c(0x050505),x+18,y,x+18,y+108,2);
    }
    g.setGradientFill(ColourGradient(Colours::black.withAlpha(.7f),0,ky,Colours::transparentBlack,0,ky+32,false));
    g.fillRect(R(kx,ky,896,32));
    line(g,c(0x832212),kx,ky,kx+896,ky,4);
}
float normalized(AudioParameterFloat* p){return p->convertTo0to1(p->get());}
class Panel final : public AudioProcessorEditor,private Timer {
    Instrument& a;
    Image base;
    int drag=-1, held=-1;
    float value=0;
public:
    Panel(Instrument& inst):AudioProcessorEditor(inst),a(inst),base(Image::RGB,W*2,H*2,false,SoftwareImageType()){
        setOpaque(true);
        G g(base);
        g.addTransform(AffineTransform::scale(2));
        plate(g);
        setSize(W,H);
        startTimerHz(40);
    }
    ~Panel() override {stopTimer();a.preview=-1;if(drag>=0)a.dials[drag]->endChangeGesture();}
    void timerCallback() override {
        const int p=a.active.load();
        bool change=p!=lastPreset || a.meter.load()>.002f || lastMeter>.002f || a.head.load()!=lastHead;
        for(int i=0;i<4;i++) if(lastDial[i]!=a.dials[i]->get()) change=true;
        if(change)repaint();
    }
    int lastPreset=-1;
    float lastDial[4]{}, lastMeter=0,lastHead=0;
    void paint(G& g) override {
        const int p=lastPreset=a.active.load();
        lastHead=a.head.load();lastMeter=a.meter.load();
        g.drawImage(base,R(0,0,W,H));
        const auto mint=c(0x88fbd2);
        label(g,"PRESET  "+String(p+1).paddedLeft('0',2),{414,107,144,19},16,gold,"Consolas",Font::bold,Justification::centredLeft,.08f);
        label(g,bankNames[p],{412,125,221,46},39,cream,"Arial",Font::bold,Justification::centredLeft,-.025f);
        for(int j=0;j<240;++j){
            float x=641+j*.59f;
            float r=jmax(.7f,a.shape[p][j]*27.f);
            line(g,j/240.f<lastHead?gold:mint.withAlpha(.8f),x,140-r,x,140+r,.85f);
        }
        if(lastHead>=0)line(g,cream,641+142*lastHead,109,641+142*lastHead,170,2);
        for(int i=0;i<4;i++){
            auto* d=a.dials[i]; lastDial[i]=d->get();
            float angle=(normalized(d)-.5f)*pi*5/3;
            float x=dialX(i);
            g.setColour(cream);g.drawLine({radial(x,dy-3,24,angle),radial(x,dy-3,34,angle)},3.5);
            if(i==drag){
                box(g,{x-59,301,118,26},ink,4);
                label(g,String(d->get(),i==3?1:0)+" "+d->getLabel(),{x-59,301,118,26},18,cream);
            }
        }
        for(int i=0;i<12;i++){
            float x=73+i*71.5f;
            if(i==p){
                grad(g,{x+1,371,66,40},0xf57833,0xbe350d,4);
                label(g,String(i+1).paddedLeft('0',2),{x,370,68,40},21,cream);
            }
            disc(g,x+34,356,4,0x020505,0x5d756d);
            if(i==p){
                g.setGradientFill(ColourGradient(c(0xffb536),x+34,356,Colours::transparentBlack,x+53,356,true));
                g.fillEllipse(x+15,337,38,38);
                disc(g,x+34,356,3,0xfffcd2,0xff7316);
            }
        }
        for(int i=0;i<10;++i) {
            bool on=lastMeter>.012*std::pow(1.55,i);
            box(g,{575.f+i*5.6f,111,4,8},on?(i>7?orange:mint):c(0x29403a),.6);
        }
        keys(g,a);
    }
    int dialAt(float x,float y) const{
        for(int i=0;i<4;++i) if(std::hypot(x-dialX(i),y-dy)<54) return i;
        return -1;
    }
    void mouseDown(const MouseEvent& e) override {
        auto x=e.position.x,y=e.position.y;
        if(y>=ky && lookup(x,y)>=0){held=lookup(x,y);a.preview=held;return;}
        if(y>=357&&y<423&&x>=72&&x<930){a.select((int)((x-72)/71.5f));return;}
        if(y>=93 && y<187 && x>=398&&x<925){
            if(x>=795) a.select((a.active.load()+(x<856?11:1))%12);
            else {
                PopupMenu menu;
                for(int k=0;k<12;++k) menu.addItem(k+1,String(k+1).paddedLeft('0',2)+"   "+bankNames[k],true,k==a.active.load());
                menu.showMenuAsync(PopupMenu::Options().withTargetScreenArea(localAreaToGlobal(Rectangle<int>{398,99,396,80})),
                    [weak=Component::SafePointer<Panel>(this)](int result){if(weak && result>0) weak->a.select(result-1);});
            }
            return;
        }
        drag=dialAt(x,y);
        if(drag>=0){
            auto* d=a.dials[drag]; value=normalized(d);
            d->beginChangeGesture();
            if(e.getNumberOfClicks()>1) {
                value=static_cast<AudioProcessorParameter*>(d)->getDefaultValue();
                d->setValueNotifyingHost(value);
            }
            repaint();
        }
    }
    void mouseDrag(const MouseEvent& e) override {
        if(drag>=0) a.dials[drag]->setValueNotifyingHost(jlimit(0.f,1.f,value-e.getDistanceFromDragStartY()/(e.mods.isShiftDown()?1050.f:180.f)));
        else if(held>=0) a.preview=lookup(e.position.x,e.position.y);
    }
    void mouseUp(const MouseEvent&) override {
        if(drag>=0)a.dials[drag]->endChangeGesture();
        drag=held=-1;a.preview=-1;repaint();
    }
    void mouseWheelMove(const MouseEvent& e,const MouseWheelDetails& wheel) override {
        auto i=dialAt(e.position.x,e.position.y);
        if(i<0)return;
        auto* d=a.dials[i];
        d->beginChangeGesture();
        d->setValueNotifyingHost(jlimit(0.f,1.f,normalized(d)+(wheel.deltaY>0?1.f:-1.f)*(i==0?1.f/48:.02f)));
        d->endChangeGesture();
    }
};
}
AudioProcessorEditor* Instrument::createEditor(){return new Panel(*this);}
