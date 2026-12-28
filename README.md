# NENA Android Offline Brain

Android project scaffold and a manual GitHub Actions APK workflow for the NENA offline-brain starter.

## Current repository status

The Android manifest, Kotlin WebView/model bridge starter, Gradle project files, model notes, and APK workflow are committed.

**This is not yet a complete or verified build.** The app's web asset `app/src/main/assets/index.html` still needs to be added from the updated NENA HTML file. The Android dependency list and LiteRT-LM API calls also need to be aligned with a specific compatible SDK release. No model weights are included. The bridge code is starter code and has not been compiled or tested on a phone.

## Next required step

Add the updated NENA HTML file at exactly:

`app/src/main/assets/index.html`

Use the updated file named `NENA_AI_Offline_Memory_Brain_v1.html` as the source. Then complete and verify the LiteRT-LM Android dependency/API integration before running the APK workflow.

## Build workflow

After the missing web asset and Android dependencies are added, open **Actions** → **Build NENA Android APK** → **Run workflow**. Download `NENA-debug-apk` from a successful run.

A compatible local `.litertlm` model must be supplied separately. Offline voice recognition is not yet guaranteed by this starter.
