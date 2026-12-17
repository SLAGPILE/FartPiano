cmake_minimum_required(VERSION 3.22)
project(FartPianoRelease VERSION 1.0.2 LANGUAGES C CXX)
set(CMAKE_CXX_STANDARD 20)
set(CMAKE_MSVC_RUNTIME_LIBRARY "MultiThreaded$<$<CONFIG:Debug>:Debug>")
set(JUCE_DIR "${CMAKE_CURRENT_SOURCE_DIR}/deps/JUCE" CACHE PATH "JUCE 8.0.10 checkout")
add_subdirectory("${JUCE_DIR}" juce EXCLUDE_FROM_ALL)
juce_add_binary_data(FactoryData SOURCES assets/Porcelain.png assets/bank.bin)
juce_add_plugin(FartPiano
    COMPANY_NAME "SLAGPILE"
    BUNDLE_ID "com.slagpile.fartpiano"
    # Preserve the original class ID so existing DAW sessions load correctly.
    PLUGIN_MANUFACTURER_CODE Prcl
    PLUGIN_CODE FrtP
    IS_SYNTH TRUE
    NEEDS_MIDI_INPUT TRUE
    NEEDS_MIDI_OUTPUT FALSE
    IS_MIDI_EFFECT FALSE
    EDITOR_WANTS_KEYBOARD_FOCUS FALSE
    COPY_PLUGIN_AFTER_BUILD FALSE
    FORMATS VST3
    VST3_CATEGORIES Instrument Sampler
    PRODUCT_NAME "Fart Piano")
target_sources(FartPiano PRIVATE source/Instrument.cpp source/Panel.cpp)
target_compile_definitions(FartPiano PUBLIC JUCE_WEB_BROWSER=0 JUCE_USE_CURL=0
    JUCE_VST3_CAN_REPLACE_VST2=0 JUCE_MODAL_LOOPS_PERMITTED=0)
target_link_libraries(FartPiano PRIVATE FactoryData juce::juce_audio_processors
    PUBLIC juce::juce_recommended_config_flags)
add_executable(PrintPanel source/PrintPanel.cpp)
target_link_libraries(PrintPanel PRIVATE FartPiano)
target_include_directories(PrintPanel PRIVATE "${JUCE_DIR}/modules")
target_compile_definitions(PrintPanel PRIVATE JUCE_GLOBAL_MODULE_SETTINGS_INCLUDED=1)
