# Music Widget

## Build the APK with GitHub (no Android Studio needed)
1. Unzip. Create a new GitHub repository.
2. Upload the contents of the MusicWidget folder, including the hidden `.github` folder.
   If the browser upload skips it, use "Add file > Create new file", name it
   `.github/workflows/build.yml`, and paste in that file's text.
3. Open the Actions tab, open "Build APK" (use "Run workflow" if nothing has run).
4. When it succeeds, download the MusicWidget-apk artifact, unzip it, and open the
   .apk on your phone. Allow installing from that source when asked.

Android Studio also works: open the folder and press Run.

## Set up
Open the app, allow notification access, import your JSON (the first design is
built in), then add the widget from your home screen. If Android blocks notification
access: Settings > Apps > Music Widget > menu > Allow restricted settings.

## Editor
Tap "Edit widget". Tap a part to select it, drag to move, drag the pink dot to resize,
then press Save. Importing a new JSON file replaces your edits.

## Fonts
Add `heading.ttf` and `body.ttf` to `app/src/main/assets/fonts/`.
