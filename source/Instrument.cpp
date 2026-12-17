#include "Instrument.h"
#include <BinaryData.h>
using namespace juce;

Instrument::Instrument() : AudioProcessor(BusesProperties().withOutput("Out",AudioChannelSet::stereo(),true)) {
    StringArray list;
    for(auto* n:bankNames) list.add(n);
    addParameter(preset=new AudioParameterChoice({"preset",1},"Preset",list,0));
    preset->addListener(this);
    auto dial=[this](int i,const char* id,const char* name,float lo,float hi,float interval,float start,const char* unit){
        NormalisableRange<float> range(lo,hi,interval);
        if(i==2) range.setSkewForCentre(180);
        addParameter(dials[i]=new AudioParameterFloat({id,1},name,range,start,
            AudioParameterFloatAttributes().withLabel(unit)));
    };
    dial(0,"tune","Tune",-24,24,1,0,"st");
    dial(1,"tone","Tone",0,100,1,90,"%");
    dial(2,"tail","Release",5,2000,1,85,"ms");
    dial(3,"level","Level",-48,6,0.1f,-5,"dB");

    MemoryInputStream stream(BinaryData::bank_bin,BinaryData::bank_binSize,false);
    for(int p=0;p<12;++p){
        auto& raw=waves[p][0];
        const int count=stream.readInt();
        raw.resize(count);
        for(auto& s:raw) s=stream.readShort()/32768.f;
        for(int x=0;x<240;x++){
            for(int j=x*count/240;j<(x+1)*count/240;++j)
                shape[p][x]=jmax(shape[p][x],std::abs(raw[j]));
        }
        // Pre-filtered octaves keep high transpositions from folding into the audible band.
        for(int o=1;o<6;o++){
            auto &prev=waves[p][o-1],&next=waves[p][o];
            for(int j=0;j+4<(int)prev.size();j+=2)
                next.push_back((prev[j]+4*prev[j+1]+6*prev[j+2]+4*prev[j+3]+prev[j+4])/16.f);
        }
    }
}
Instrument::~Instrument(){preset->removeListener(this);}
void Instrument::select(int p){
    p=jlimit(0,11,p);
    preset->beginChangeGesture();
    preset->setValueNotifyingHost(float(p)/11.f);
    preset->endChangeGesture();
    active=p;
}
float Instrument::coefficient() const {
    return 1.f-std::exp(-MathConstants<double>::twoPi*std::min(280.*std::pow(75.,dials[1]->get()*.01),.48*sr)/sr);
}
void Instrument::prepareToPlay(double rate,int){
    sr=rate;
    releaseResources();
    level.reset(sr,.012); filter.reset(sr,.012);
    level.setCurrentAndTargetValue(Decibels::decibelsToGain(dials[3]->get()));
    filter.setCurrentAndTargetValue(coefficient());
}
void Instrument::releaseResources(){
    voices.fill({});
    for(auto& s:playing) s=false;
    std::fill_n(bends,17,1.);
    std::fill_n(pedal,17,false);
    low=0; meter=0; head=-1; lastPreview=-1;
}
void Instrument::release(Voice& v,float ms){
    v.sustained=false;
    v.drop=jmax(v.drop,(float)(v.gain/(ms*.001*sr)));
}
void Instrument::stop(int note,int channel){
    for(auto& v:voices) if(v.note==note && v.channel==channel && v.drop==0){
        if(pedal[channel]) v.sustained=true;
        else release(v,dials[2]->get());
    }
}
void Instrument::play(int note,int channel,float amount){
    if(note>=24 && note<36){active=note-24; return;}
    Voice* slot=&voices[0];
    for(auto& v:voices){
        if(v.note==note && v.channel==channel) release(v,4);
        if(v.note<0 || (slot->note>=0 && v.serial<slot->serial)) slot=&v;
    }
    auto& v=*slot;
    v=Voice{};
    v.note=note; v.channel=channel; v.sound=active.load(); v.serial=++order;
    v.gain=std::pow(amount,1.25f);
    v.step=48000./sr*std::exp2((note-60.+dials[0]->get())/12.);
    while(v.step>1.65 && v.octave<5) {v.step*=.5; ++v.octave;}
}
void Instrument::event(const MidiMessage& m){
    const int c=m.getChannel();
    if(m.isNoteOn()) play(m.getNoteNumber(),c,m.getFloatVelocity());
    else if(m.isNoteOff()) stop(m.getNoteNumber(),c);
    else if(m.isPitchWheel()) bends[c]=std::exp2((m.getPitchWheelValue()-8192.)/(8192.*6.));
    else if(m.isProgramChange()) {if(m.getProgramChangeNumber()<12) active=m.getProgramChangeNumber();}
    else if(m.isAllSoundOff()||m.isAllNotesOff()){
        for(auto& v:voices) if(v.channel==c && v.note>=0) release(v,4);
        pedal[c]=false;
    } else if(m.isSustainPedalOn()) pedal[c]=true;
    else if(m.isSustainPedalOff()){
        pedal[c]=false;
        for(auto& v:voices) if(v.channel==c && v.sustained) release(v,dials[2]->get());
    }
}
void Instrument::drawAudio(float* out,int start,int end){
    for(auto& v:voices) if(v.note>=0){
        const auto& samples=waves[v.sound][v.octave];
        const double step=v.step*bends[v.channel];
        for(int n=start;n<end;++n){
            const int k=(int)v.pos;
            if(k+1>=(int)samples.size() || v.gain<=0){v.note=-1; break;}
            out[n]+=v.gain*(samples[k]+(float)(v.pos-k)*(samples[k+1]-samples[k]));
            v.pos+=step;
            v.gain-=v.drop;
        }
    }
}
void Instrument::processBlock(AudioBuffer<float>& b,MidiBuffer& midi){
    ScopedNoDenormals safe;
    b.clear();
    int size=b.getNumSamples(), cursor=0;
    if (b.getNumChannels()==0 || size==0) {
        for(auto m:midi) if(m.numBytes>0 && m.numBytes<=3) event(m.getMessage());
        midi.clear();
        return;
    }
    auto* out=b.getWritePointer(0);
    const int ui=preview.load();
    if(ui!=lastPreview){
        if(lastPreview>=0) stop(lastPreview,0);
        if(ui>=0) play(ui,0,.86f);
        lastPreview=ui;
    }
    for(auto m:midi){
        int t=jlimit(cursor,size,m.samplePosition);
        drawAudio(out,cursor,t); cursor=t;
        if(m.numBytes<=3) event(m.getMessage());
    }
    midi.clear();
    drawAudio(out,cursor,size);
    level.setTargetValue(Decibels::decibelsToGain(dials[3]->get()));
    filter.setTargetValue(coefficient());
    float peak=0;
    for(int n=0;n<size;n++){
        low+=filter.getNextValue()*(out[n]-low);
        out[n]=std::tanh(level.getNextValue()*low);
        peak=jmax(peak,std::abs(out[n]));
    }
    if(b.getNumChannels()>1) b.copyFrom(1,0,b,0,0,size);
    meter=jmax(peak,meter.load()*(float)std::exp(-size/(sr*.12)));
    bool held[128]{}; float position=-1; uint64_t latest=0;
    for(auto& v:voices) if(v.note>=0){
        if(v.drop==0) held[v.note]=true;
        if(v.serial>latest && v.sound==active.load()){
            latest=v.serial;
            position=(float)(v.pos/waves[v.sound][v.octave].size());
        }
    }
    for(int n=0;n<128;++n) playing[n].store(held[n],std::memory_order_relaxed);
    head=position;
}
void Instrument::getStateInformation(MemoryBlock& block){
    MemoryOutputStream o(block,false);
    o.writeInt(0x46503031); o.writeInt(active.load());
    for(auto* p:dials)o.writeFloat(p->convertTo0to1(p->get()));
}
void Instrument::setStateInformation(const void* data,int size){
    if(size!=24)return;
    MemoryInputStream in(data,(size_t)size,false);
    if(in.readInt()!=0x46503031)return;
    const int p=jlimit(0,11,in.readInt());
    preset->setValueNotifyingHost(float(p)/11.f);
    active=p;
    for(auto* d:dials){
        float v=in.readFloat();
        if(std::isfinite(v)) d->setValueNotifyingHost(jlimit(0.f,1.f,v));
    }
}
AudioProcessor* JUCE_CALLTYPE createPluginFilter(){return new Instrument();}
