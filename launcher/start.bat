@echo off
setlocal enabledelayedexpansion
cd /d "%~dp0"

:: Debug Mode - true: run with a console window (java.exe) and pause on exit
::              false: run headless (javaw.exe) and close this window at once
set DEBUG=false

set MC_USERNAME=PhiClient User
set ACCESS_TOKEN=0
set UUID=0
set VERSION=1.8.9
set MEMORY=2

if not exist "game" mkdir "game"

if "%DEBUG%"=="true" (
    set JAVA_EXEC=java.exe
    @echo on
) else (
    set JAVA_EXEC=javaw.exe
    @echo off
)

:: 1) Prefer the bundled Java 8 runtime shipped next to this script (java\bin\javaw.exe).
:: 2) Otherwise look for a Java 8 install on this machine.
:: Minecraft 1.8.9 and LaunchWrapper 1.11 only run on Java 8: on Java 9+ the system
:: class loader is no longer a URLClassLoader, so launchwrapper dies with
:: "AppClassLoader cannot be cast to java.net.URLClassLoader".
set "JAVA_PATH=%CD%\java\bin\%JAVA_EXEC%"
if not exist "%JAVA_PATH%" call :findJava

if not defined JAVA_PATH (
    echo.
    echo [PhiClient] No Java 8 installation found.
    echo Minecraft 1.8.9 and LaunchWrapper 1.11 require Java 8.
    echo Install Java 8, or unzip a Java 8 runtime into the "java" folder.
    echo.
    pause
    exit /b 1
)

:: Mark the actual Java executable as high-performance before it is started. The GPU choice is
:: made when the process creates its OpenGL context, so this must happen before the launch below.
call :configureGpuPreference

:: Java launch parameters
set LAUNCH_ARGS=
set LAUNCH_ARGS=%LAUNCH_ARGS% -Xmx%MEMORY%G
set LAUNCH_ARGS=%LAUNCH_ARGS% -Xms%MEMORY%G
set LAUNCH_ARGS=%LAUNCH_ARGS% -XX:+DisableExplicitGC
set LAUNCH_ARGS=%LAUNCH_ARGS% -XX:+UseConcMarkSweepGC
set LAUNCH_ARGS=%LAUNCH_ARGS% -XX:+UseParNewGC
set LAUNCH_ARGS=%LAUNCH_ARGS% -XX:+UseNUMA
set LAUNCH_ARGS=%LAUNCH_ARGS% -XX:+CMSParallelRemarkEnabled
set LAUNCH_ARGS=%LAUNCH_ARGS% -XX:MaxTenuringThreshold=15
set LAUNCH_ARGS=%LAUNCH_ARGS% -XX:MaxGCPauseMillis=30
set LAUNCH_ARGS=%LAUNCH_ARGS% -XX:GCPauseIntervalMillis=150
set LAUNCH_ARGS=%LAUNCH_ARGS% -XX:-UseGCOverheadLimit
set LAUNCH_ARGS=%LAUNCH_ARGS% -XX:+UseBiasedLocking
set LAUNCH_ARGS=%LAUNCH_ARGS% -XX:SurvivorRatio=8
set LAUNCH_ARGS=%LAUNCH_ARGS% -XX:TargetSurvivorRatio=90
set LAUNCH_ARGS=%LAUNCH_ARGS% -XX:+UseFastAccessorMethods
set LAUNCH_ARGS=%LAUNCH_ARGS% -XX:+UseCompressedOops
set LAUNCH_ARGS=%LAUNCH_ARGS% -XX:+OptimizeStringConcat
set LAUNCH_ARGS=%LAUNCH_ARGS% -XX:+AggressiveOpts
set LAUNCH_ARGS=%LAUNCH_ARGS% -XX:ReservedCodeCacheSize=2048m
set LAUNCH_ARGS=%LAUNCH_ARGS% -XX:+UseCodeCacheFlushing
set LAUNCH_ARGS=%LAUNCH_ARGS% -XX:SoftRefLRUPolicyMSPerMB=10000
set LAUNCH_ARGS=%LAUNCH_ARGS% -Dfml.ignorePatchDiscrepancies=true
set LAUNCH_ARGS=%LAUNCH_ARGS% -Dfml.ignoreInvalidMinecraftCertificates=true
set LAUNCH_ARGS=%LAUNCH_ARGS% -Djava.library.path="%CD%\natives"

:: Build classpath
set CP=
for %%f in ("%CD%\libraries\*.jar") do set CP=!CP!%%f;
set CP=%CP%%CD%\minecraft\1.8.9.jar;%CD%\minecraft\PhiClient.jar

:: Launch Minecraft
if "%DEBUG%"=="true" (
    echo Debug Mode: ON
    echo Java Path: %JAVA_PATH%
    echo Launch Arguments: %LAUNCH_ARGS%
    echo.

    "%JAVA_PATH%" %LAUNCH_ARGS% -cp "%CP%" net.minecraft.launchwrapper.Launch ^
        --accessToken %ACCESS_TOKEN% ^
        --version %VERSION% ^
        --username "%MC_USERNAME%" ^
        --uuid %UUID% ^
        --gameDir "%CD%\game" ^
        --assetsDir "%CD%\assets" ^
        --assetIndex 1.8 ^
        --tweakClass org.dpdns.syscrashed.phiclient.injection.mixin.PhiTweaker
    pause
) else (
    start "" /B "%JAVA_PATH%" %LAUNCH_ARGS% -cp "%CP%" net.minecraft.launchwrapper.Launch ^
        --accessToken %ACCESS_TOKEN% ^
        --version %VERSION% ^
        --username "%MC_USERNAME%" ^
        --uuid %UUID% ^
        --gameDir "%CD%\game" ^
        --assetsDir "%CD%\assets" ^
        --assetIndex 1.8 ^
        --tweakClass org.dpdns.syscrashed.phiclient.injection.mixin.PhiTweaker
    exit /b 0
)

exit /b 0

:: Look for a Java 8 install: JAVA_HOME, PATH, registry, then common install dirs.
:: Candidate is accepted only when its version string contains 1.8
:findJava
set "JAVA_PATH="
set "PC_JV=%TEMP%\phiclient_java_version.txt"

if defined JAVA_HOME if exist "%JAVA_HOME%\bin\java.exe" call :checkDir "%JAVA_HOME%\bin"

:: java.exe on PATH (javaw.exe prints nothing, so always probe with java.exe)
if not defined JAVA_PATH (
    java.exe -version >"%PC_JV%" 2>&1
    findstr /c:"1.8" "%PC_JV%" >nul
    if not errorlevel 1 set "JAVA_PATH=%JAVA_EXEC%"
)

if not defined JAVA_PATH (
    for %%k in ("HKLM\SOFTWARE\JavaSoft\JRE\1.8" "HKLM\SOFTWARE\JavaSoft\JDK\1.8" "HKLM\SOFTWARE\WOW6432Node\JavaSoft\JRE\1.8" "HKLM\SOFTWARE\WOW6432Node\JavaSoft\JDK\1.8") do (
        if not defined JAVA_PATH (
            for /f "tokens=2,*" %%a in ('reg query %%~k /v JavaHome 2^>nul') do (
                if exist "%%b\bin\java.exe" call :checkDir "%%b\bin"
            )
        )
    )
)

if not defined JAVA_PATH (
    for /d %%d in ("%ProgramFiles%\Java\*" "%ProgramFiles%\Eclipse Adoptium\*" "%ProgramFiles%\Amazon Corretto\*" "%ProgramFiles%\Zulu\*" "%ProgramFiles%\BellSoft\*" "%USERPROFILE%\.jdks\*" "%USERPROFILE%\.gradle\jdks\*") do (
        if not defined JAVA_PATH (
            if exist "%%~d\bin\java.exe" call :checkDir "%%~d\bin"
        )
    )
)

if defined JAVA_PATH echo [PhiClient] Java: %JAVA_PATH%
goto :eof

:: Accept a bin directory only when its java.exe reports 1.8
:checkDir
set "CAND=%~1\java.exe"
"%CAND%" -version >"%PC_JV%" 2>&1
findstr /c:"1.8" "%PC_JV%" >nul
if not errorlevel 1 set "JAVA_PATH=%~1\%JAVA_EXEC%"
goto :eof

:: Configure the Windows per-application GPU preference before the JVM starts.
:: The preference is keyed by the full path of the actual Java executable, so it
:: covers both the bundled runtime and a fallback Java 8 installation.
:configureGpuPreference
set "GPU_KEY=HKCU\Software\Microsoft\DirectX\UserGpuPreferences"
set "GPU_MARKER=%CD%\game\PhiClient\gpu-preference.choice"

if not exist "%CD%\game\PhiClient" mkdir "%CD%\game\PhiClient" >nul 2>&1

set "WIN_MAJOR="
for /f "tokens=4 delims=. " %%v in ('ver') do set "WIN_MAJOR=%%v"
if not defined WIN_MAJOR goto :eof
if %WIN_MAJOR% LSS 10 (
    echo [PhiClient] Windows 10 or newer is required for GPU preference; skipping.
    goto :eof
)

set "GPU_CHOICE="
if exist "%GPU_MARKER%" set /p GPU_CHOICE=<"%GPU_MARKER%"
if /i "%GPU_CHOICE%"=="accept" goto :gpuApply
if /i "%GPU_CHOICE%"=="decline" goto :gpuSkip

choice /C YN /N /M "[PhiClient] Use high-performance GPU preference for this Java executable? [Y/N]: "
if "%ERRORLEVEL%"=="1" goto :gpuAccept
if "%ERRORLEVEL%"=="2" goto :gpuDecline
goto :gpuSkip

:gpuAccept
>"%GPU_MARKER%" echo accept
goto :gpuApply

:gpuDecline
>"%GPU_MARKER%" echo decline
echo [PhiClient] GPU preference declined. Delete "%GPU_MARKER%" to ask again.
goto :eof

:gpuApply
set "JAVA_FULL="
if exist "%JAVA_PATH%" set "JAVA_FULL=%JAVA_PATH%"
if not defined JAVA_FULL for /f "delims=" %%J in ('where "%JAVA_EXEC%" 2^>nul') do if not defined JAVA_FULL set "JAVA_FULL=%%J"
if not defined JAVA_FULL (
    echo [PhiClient] WARNING: Could not resolve the Java executable; GPU preference skipped.
    goto :eof
)
for %%J in ("%JAVA_FULL%") do set "JAVA_FULL=%%~fJ"

set "GPU_LINE="
reg query "%GPU_KEY%" /v "%JAVA_FULL%" >nul 2>&1
if not errorlevel 1 (
    for /f "delims=" %%L in ('reg query "%GPU_KEY%" /v "%JAVA_FULL%" 2^>nul ^| findstr /i "REG_SZ"') do set "GPU_LINE=%%L"
    if not defined GPU_LINE (
        echo [PhiClient] WARNING: Existing GPU preference for "%JAVA_FULL%" has an unsupported format; skipping.
        goto :eof
    )
)

set "GPU_DATA="
if defined GPU_LINE set "GPU_DATA=!GPU_LINE:*REG_SZ=!"
if defined GPU_DATA for /f "tokens=* delims= " %%D in ("!GPU_DATA!") do set "GPU_DATA=%%D"
if defined GPU_DATA set "GPU_DATA=!GPU_DATA: =!"

:: Rebuild the semicolon-separated preference list, dropping any old GpuPreference field
:: and preserving the remaining fields (for example AutoHDREnable=1).
set "GPU_NEW="
set "GPU_REST=!GPU_DATA!"
:gpuFieldLoop
if not defined GPU_REST goto :gpuFieldsDone
set "GPU_FIELD="
for /f "tokens=1,* delims=;" %%A in ("!GPU_REST!") do (
    set "GPU_FIELD=%%A"
    set "GPU_REST=%%B"
)
if not defined GPU_FIELD goto :gpuFieldsDone
for /f "tokens=1,* delims==" %%K in ("!GPU_FIELD!") do (
    if not "%%K"=="" if /i not "%%K"=="GpuPreference" set "GPU_NEW=!GPU_NEW!%%K=%%L;"
)
goto :gpuFieldLoop

:gpuFieldsDone
set "GPU_DATA=!GPU_NEW!GpuPreference=2;"

reg add "%GPU_KEY%" /v "%JAVA_FULL%" /t REG_SZ /d "!GPU_DATA!" /f >nul 2>&1
if errorlevel 1 (
    echo [PhiClient] WARNING: Failed to write the high-performance GPU preference; continuing.
) else (
    echo [PhiClient] High-performance GPU preference enabled for "%JAVA_FULL%".
)
goto :eof

:gpuSkip
goto :eof
