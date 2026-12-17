#pragma once
#include <juce_audio_processors/juce_audio_processors.h>
#include "Names.h"

class Instrument : public juce::AudioProcessor, private juce::AudioProcessorParameter::Listener {
public:
    Instrument();
    ~Instrument() override;
    const juce::String getName() const override { return "Fart Piano"; }
    void prepareToPlay(double,int) override;
    void releaseResources() override;
    bool isBusesLayoutSupported(const BusesLayout& l) const override {
        return l.getMainOutputChannelSet()==juce::AudioChannelSet::stereo()
            || l.getMainOutputChannelSet()==juce::AudioChannelSet::mono();
    }
    void processBlock(juce::AudioBuffer<float>&,juce::MidiBuffer&) override;
    double getTailLengthSeconds() const override { return 2.0; }
    bool acceptsMidi() const override {return true;}
    bool producesMidi() const override {return false;}
    bool hasEditor() const override {return true;}
    juce::AudioProcessorEditor* createEditor() override;
    int getNumPrograms() override {return 1;}
    int getCurrentProgram() override {return 0;}
    void setCurrentProgram(int) override {}
    const juce::String getProgramName(int) override {return "Factory";}
    void changeProgramName(int,const juce::String&) override {}
    void getStateInformation(juce::MemoryBlock&) override;
    void setStateInformation(const void*,int) override;

    juce::AudioParameterChoice* preset;
    juce::AudioParameterFloat* dials[4];
    std::atomic<int> active{0}, preview{-1};
    std::atomic<float> meter{0}, head{-1};
    std::atomic<bool> playing[128]{};
    float shape[12][240]{};
    void select(int);

private:
    void parameterValueChanged(int,float v) override {active.store(juce::jlimit(0,11,juce::roundToInt(v*11)));}
    void parameterGestureChanged(int,bool) override {}
    struct Voice {
        int note=-1, channel=0, sound=0, octave=0;
        bool sustained=false;
        double pos=0, step=1;
        float gain=0, drop=0;
        uint64_t serial=0;
    };
    std::array<Voice,24> voices{};
    std::array<std::vector<float>,6> waves[12];
    uint64_t order=0;
    double sr=48000;
    float low=0;
    bool pedal[17]{};
    double bends[17]{};
    int lastPreview=-1;
    juce::SmoothedValue<float> level, filter;
    float coefficient() const;
    void event(const juce::MidiMessage&);
    void play(int,int,float);
    void stop(int,int);
    void release(Voice&,float);
    void drawAudio(float*,int,int);
};
