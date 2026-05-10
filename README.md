# Call Recorder

Native Android call recorder prototype.

## What it does

- Monitors phone call state when auto recording is enabled.
- Starts a foreground service and records microphone audio during calls.
- Saves recordings as `.m4a` files in the app's external music directory.
- Lists saved recordings in the app with playback and delete actions.

## Android limitation

Modern Android does not let normal third-party apps capture cellular call uplink and downlink directly. The app records from `MediaRecorder.AudioSource.MIC`, so speakerphone calls are the most likely to include both voices. Earpiece and headphone calls may only capture the local microphone side, depending on the device.

## Build

```powershell
gradle assembleDebug
```

The debug APK is generated at:

```text
app/build/outputs/apk/debug/app-debug.apk
```

Test on a real phone. The Android Emulator cannot reliably test phone-call audio recording.
