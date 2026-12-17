@echo off
setlocal
cd /d "%~dp0"
for /f "usebackq tokens=*" %%i in (`"%ProgramFiles(x86)%\Microsoft Visual Studio\Installer\vswhere.exe" -latest -products * -requires Microsoft.VisualStudio.Component.VC.Tools.x86.x64 -property installationPath`) do set "VSROOT=%%i"
if not defined VSROOT exit /b 1
call "%VSROOT%\VC\Auxiliary\Build\vcvars64.bat" || exit /b 1
set "PATH=%VSROOT%\Common7\IDE\CommonExtensions\Microsoft\CMake\CMake\bin;%VSROOT%\Common7\IDE\CommonExtensions\Microsoft\CMake\Ninja;%PATH%"
set "CMAKE_BUILD_PARALLEL_LEVEL=6"
set "TEMP=%CD%\build\temp"
set "TMP=%TEMP%"
if not exist "%TEMP%" mkdir "%TEMP%"
if not defined JUCE_DIR set "JUCE_DIR=%CD%\deps\JUCE"
cmake -G Ninja -S . -B build/release -DCMAKE_BUILD_TYPE=Release "-DJUCE_DIR=%JUCE_DIR%" || exit /b 1
cmake --build build/release --target FartPiano_VST3 PrintPanel
