# BlueCat Companion (Android Floating Animated Pet)

Ultra-lightweight 60fps Android floating companion designed for zero lag on Google Pixel 8a.

## Features Included
1. **Sleep on Bed -> Wake Up**: Automatically resets to `SLEEPING_ON_BED` on `ACTION_SCREEN_OFF`, then wakes up on the bed with a stretch/wave animation every time you turn your screen ON.
2. **Smooth Corner Watch**: Sits quietly on the edge, blinks, tilts its head, looks around, and snaps cleanly to edges when dragged.
3. **Battery Lounging Mini-Pet**: Tiny lounging companion right beneath the top-right battery icon corner. Automatically turns **RED** with a pulsing alert at `<= 20%` battery (and green when charging).
4. **Video Bye-Bye Walk**: Detects active video playback (YouTube, Netflix, VLC, Instagram, Hotstar, Chrome, etc.), waves **Bye-Bye!**, walks smoothly across to the opposite edge, and disappears off-screen instead of abruptly popping out. Walks back in when playback stops.
5. **Gestures & Quick Settings Tile**:
   - Single tap: Wave `Hiii!` / snack time
   - Double tap: Toggle sleep on bed / wake up
   - Drag & drop: Smooth snap to nearest screen edge
   - Quick Settings tile: 1-tap Start/Stop

## How to Build APK (100% Free, Phone-Only)
1. Create a free repository on GitHub (e.g., `bluecat-companion`).
2. Upload the contents of this project folder to the repository.
3. Open the **Actions** tab on GitHub -> select **Build Android APK** -> tap **Run workflow** (or push to `main`).
4. Wait ~3-5 minutes for the green checkmark.
5. Tap the finished run -> download **BlueCat-Companion-APK** artifact -> unzip & install `app-debug.apk` on your Pixel 8a!
