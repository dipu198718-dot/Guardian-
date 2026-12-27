# Guardian

**Guardian** is a 100% offline-first Android AI Companion, 24/7 Voice Assistant, Local Device Music Player, Smart Call/Notification Assistant, and Cyber Security Guardian built with Kotlin and Jetpack Compose.

## Key Capabilities
- **Custom AI Naming**: Name your AI companion yourself via the Home screen header, Settings, or voice command (`"Apna naam [Name] rakh lo"`).
- **Minimal Conversation-Free Home Screen**: Clean Guardian emblem and dynamic branding on Home without displaying chat transcripts.
- **100% Offline-First AI**: Conversations, offline speech recognition preference, voice commands, music playback, security audits, calling, and Room memory all work offline; internet is used only for optional live weather updates.
- **24/7 Standby & Call/Video Sleep Mode**: Runs in foreground standby and automatically pauses during phone calls or external video/media playback, resuming when finished.
- **Night Mode**: Low-glare warm dark theme and calm soft voice with manual toggle, voice command (`"Night mode on/off"`), and 10 PM – 6 AM auto schedule.
- **Owner Recognition**: Activate via enrolled voice match or Android Biometric / Device PIN.

## Building from GitHub (Android Studio / CLI)

1. Clone the repository:
   ```bash
   git clone <your-repo-url>
   cd <repo-folder>
   ```
2. Ensure `debug.keystore` exists at the repository root (if `debug.keystore.base64` is not present, generate a standard Android debug keystore):
   ```bash
   if [ -f debug.keystore.base64 ]; then
     base64 -d debug.keystore.base64 > debug.keystore
   else
     keytool -genkeypair -v -keystore debug.keystore -storepass android -alias androiddebugkey -keypass android -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Android Debug,O=Android,C=US"
   fi
   ```
3. Build & run unit tests:
   ```bash
   ./gradlew :app:testDebugUnitTest :app:assembleDebug
   ```
4. Open the root folder in Android Studio (JDK 17+ / AGP 9.1.1) and run the `app` configuration on a device or emulator.
