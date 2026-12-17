#include "Instrument.h"
#include <iostream>
#include <fstream>
using namespace juce;
// Headless stills and keyboard performance from the same processor/editor as the VST.
int main(int argc,char** argv){
    ScopedJuceInitialiser_GUI gui;
    Instrument instrument;
    instrument.setRateAndBufferSizeDetails(48000,800);
    instrument.prepareToPlay(48000,800);
    auto panel=std::unique_ptr<AudioProcessorEditor>(instrument.createEditor());
    MidiFile file;
    MidiMessageSequence score;
    std::ofstream raw;
    if(argc>1){
        FileInputStream f(File::getCurrentWorkingDirectory().getChildFile(argv[1]));
        if(!file.readFrom(f))return 2;
        file.convertTimestampTicksToSeconds();
        for(int i=0;i<file.getNumTracks();i++)score.addSequence(*file.getTrack(i),0);
        raw.open("build/panel.bgr",std::ios::binary);
        if(!raw)return 3;
    }
    Image im(Image::RGB,panel->getWidth(),panel->getHeight(),true,SoftwareImageType());
    AudioBuffer<float> block(2,800);
    MidiBuffer midi;
    int pos=0;
    for(int i=0;i<(argc>1?1200:1);i++){
        while(pos<score.getNumEvents()){
            auto& m=score.getEventPointer(pos)->message;
            int offset=roundToInt(m.getTimeStamp()*48000)-800*i;
            if(offset>=800) break;
            if(m.isNoteOnOrOff())midi.addEvent(m,jmax(0,offset));
            ++pos;
        }
        if(argc==1) midi.addEvent(MidiMessage::noteOn(1,60,.92f),0);
        instrument.processBlock(block,midi);
        if(i%2)continue;
        {Graphics g(im);panel->paintEntireComponent(g,false);}
        if(argc==1){
            FileOutputStream out(File::getCurrentWorkingDirectory().getChildFile("build/Panel.png"));
            out.setPosition(0);out.truncate();
            if(!PNGImageFormat().writeImageToStream(im,out))return 4;
        }else{
            Image::BitmapData map(im,Image::BitmapData::readOnly);
            if(map.pixelStride!=3) return 5;
            for(int y=0;y<im.getHeight();++y)raw.write((const char*)map.getLinePointer(y),im.getWidth()*3);
            if(!raw)return 6;
        }
    }
    return 0;
}
