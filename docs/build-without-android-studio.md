# Build BondLink without Android Studio

Antigravity is the editor/agent environment. Android Studio is optional. The Android SDK command-line tools and build toolchain are still required.

## Windows prerequisites
Install:
- JDK 17 (set `JAVA_HOME`).
- Android SDK Command-line Tools.
- Android SDK Platform 35.
- Android SDK Build-Tools 35.0.0.
- Android Platform-Tools (ADB).
- Gradle compatible with the Android Gradle Plugin used by the project.

Set environment variables (adjust paths):
```powershell
[Environment]::SetEnvironmentVariable("ANDROID_HOME", "$env:LOCALAPPDATA\Android\Sdk", "User")
[Environment]::SetEnvironmentVariable("ANDROID_SDK_ROOT", "$env:LOCALAPPDATA\Android\Sdk", "User")
```
Add these to the user PATH:
```text
%ANDROID_HOME%\platform-tools
%ANDROID_HOME%\cmdline-tools\latest\bin
```
Restart the terminal after changing environment variables.

## Install SDK packages
Use `sdkmanager` from the command-line tools:
```powershell
sdkmanager --licenses
sdkmanager "platform-tools" "platforms;android-35" "build-tools;35.0.0"
```

## Gradle wrapper
The project should include the Gradle wrapper (`gradlew`, `gradlew.bat`, `gradle/wrapper/*`). If missing, generate it once using an installed compatible Gradle distribution:
```powershell
gradle wrapper --gradle-version 8.9
```
Check Android Gradle Plugin compatibility before changing the wrapper version. Commit wrapper files so Antigravity and CI use the same Gradle version.

## Build
From the Android project directory:
```powershell
.\gradlew.bat --version
.\gradlew.bat :app:assembleDebug
```
APK output:
```text
app\build\outputs\apk\debug\app-debug.apk
```

## Install to a physical Android phone
1. Enable Developer options and USB debugging on the phone.
2. Connect USB and accept the debugging authorization prompt.
3. Check:
```powershell
adb devices
```
4. Install:
```powershell
adb install -r app\build\outputs\apk\debug\app-debug.apk
```
5. Launch the app from the phone or:
```powershell
adb shell monkey -p com.bondlink 1
```

## Useful debugging commands
```powershell
adb logcat
adb logcat -s BondLink
adb shell dumpsys connectivity
adb shell dumpsys vpn
adb shell dumpsys activity services
```

## No-phone emulator alternative
An emulator can be created using command-line SDK tools and run with the Android Emulator package, but a physical phone is strongly recommended for Wi-Fi/cellular coexistence tests. Emulator network simulation is not proof that real cellular multipath works.

## Common problems
- `sdkmanager` not found: check command-line tools are under `cmdline-tools\latest\bin`.
- `adb` not found: add platform-tools to PATH.
- SDK license errors: run `sdkmanager --licenses`.
- Gradle/JDK mismatch: verify `java -version`, `JAVA_HOME`, AGP and Gradle compatibility.
- Device not listed: check USB mode, driver, USB debugging authorization.
- Build fails due to missing wrapper: generate and commit wrapper files.
