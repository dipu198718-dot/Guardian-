# Guardian

**Guardian** is a 100% offline-first Android AI Companion, 24/7 Voice Assistant, Local Device Music Player, Smart Call/Notification Assistant, and Cyber Security Guardian built with Kotlin and Jetpack Compose.

## Key Capabilities
- **Custom AI Naming**: Name your AI companion yourself via the app header, Settings, or voice command (`"Apna naam [Name] rakh lo"`).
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
2. Restore the shared debug signing keystore (required for `debugConfig` in `app/build.gradle.kts`):
   ```bash
   base64 -d debug.keystore.base64 > debug.keystore
   ```
3. Build & run unit tests:
   ```bash
   ./gradlew :app:testDebugUnitTest :app:assembleDebug
   ```
4. Open the root folder in Android Studio (JDK 17+ / AGP 9.1.1) and run the `app` configuration on a device or emulator.
