# Buffy Keys

A personal Android keyboard for Mike's OnePlus 12 (Android 15). It is a real
`InputMethodService` keyboard written in Kotlin. It does typing, looks, swipe
typing and voice typing. The vault bar comes in a later piece.

**No internet permission. No analytics, no ads, no accounts. Typed and swiped
text stays on the phone.** The manifest asks for two permissions: `VIBRATE`
(key press vibration) and `RECORD_AUDIO` (microphone, for voice typing; it is
asked for only when the mic button is tapped).

## What v0.5.2 changes

- **Targets Android 16.** `targetSdk` and `compileSdk` are now 36, up from 35.
  This clears the `targetSdk 35` warning from Safe Install Check and meets the
  Play API 36 requirement.
- **No feature, screen, permission or signing key changes.** Same two
  permissions (`VIBRATE` and `RECORD_AUDIO`, no `INTERNET`) and the same
  release certificate SHA-256 as v0.5.1:
  `738f39e7159ef05d89b6a9452c5847704a1215a678fda58015b499fb608996c5`.
- **Build tooling updated.** Android Gradle plugin 8.9.1 (the first version
  that supports `compileSdk 36`) and Gradle 8.11.1. The workflow installs
  Android platform 36 and checks that the built APK reports
  `targetSdkVersion 36`.
- **Android 16 edge-to-edge and predictive back.** Apps targeting Android 16
  always draw behind the status bar and navigation bar; the old edge-to-edge
  opt-out is gone. Predictive back is on by default. Buffy Keys already drew
  edge-to-edge and pads for the status bar, navigation bar and keyboard, so
  the code is unchanged, but v0.5.2 has not been tested on an Android 16
  phone yet (the test phone runs Android 15).
- **Install over v0.5.1.** v0.5.2 uses the same signing key as v0.5.1, so it
  installs over v0.5.1 and keeps your settings. If you still have v0.5.0 or
  older, uninstall it first (see v0.5.1 below).

## What v0.5.1 changes

- **Security fix: new release signing key.** The old signing key
  (`keystore/buffy-keys.p12`) was in this public repo together with its
  password in `app/build.gradle.kts`. Anyone could read it and sign a fake
  update. The old key is treated as leaked and is dead. It is no longer in the
  repo and no longer used. The release workflow now reads the new key from four
  GitHub Actions secrets, writes it to a temporary file outside the repo
  (`$RUNNER_TEMP/buffy-keys.p12`) for the build, checks the APK certificate
  SHA-256, then deletes the file.
- **No feature changes.** Taps, swipe typing, voice typing, settings and
  permissions are the same as v0.5.0 (`VIBRATE` and `RECORD_AUDIO`, no
  `INTERNET`).
- **New certificate SHA-256:**
  `738f39e7159ef05d89b6a9452c5847704a1215a678fda58015b499fb608996c5`.
- **Install fresh.** Android refuses to update an app when the signing key
  changed, so v0.5.1 will not install over v0.5.0 or older. Uninstall the old
  Buffy Keys first, then install v0.5.1. Uninstalling also removes the saved
  settings and background picture.
- The old release files (v0.5.0 and earlier) still exist, but they carry the
  leaked signature. Do not treat them as trusted. The old key also still
  appears in older git commits, because git history was not rewritten.

## What v0.5.0 changes

- **Voice typing.** A mic button sits on the keyboard toolbar, left of the
  gear. Tap it and speak. The phone's own speech service listens and the
  words go into the text box. While it listens, the mic button glows amber and
  the toolbar says "Listening…" and shows words as they come. Tap the mic
  again to stop. Recognition needs the phone's speech service (for example
  Google's). If the phone has no speech service, the toolbar shows the plain
  message "No speech service on this phone". Other short toolbar messages
  cover no speech heard, speech service errors and microphone errors.
- **One new permission: `RECORD_AUDIO`.** It is the only new permission in
  this pass and the only one besides `VIBRATE`. It is not asked at install or
  at start-up. It is asked the first time you tap the mic button. If you say
  no, the toolbar says "Mic is off. Turn it on in Android Settings." Swipe
  typing, tap typing and settings keep working as before.
- **Who hears the speech.** Buffy Keys has no internet permission and sends
  nothing. The microphone audio goes to the speech service app on the phone
  (for example Google), which turns it into words. That app does its own
  listening and may use its own internet connection. Buffy Keys only receives
  the finished words.
- **Swipe typing is faster.** Four small changes for the lag Mike felt on the
  OnePlus 12: the keys are drawn once into a bitmap when a swipe begins and
  every move event only draws the amber trail; the word search looks only at
  words with the same first and last letter; the offline word list is read on
  a background thread when the keyboard opens instead of on the first swipe;
  fonts are created once instead of on every redraw. The swipe scoring and
  word list are unchanged.
- Swipe typing still does not learn words. It uses the same fixed 9,866-word
  list inside the APK.
- Everything else is the same as v0.4.0: taps, swipe typing, sharp square
  keys, key-height slider 28 to 64 dp, picture fit editor, fixed preview width
  and no white border. No voice recording, no clipboard and no vault bar.

## What v0.4.0 changes

- **Swipe typing.** Slide a finger from letter to letter to spell a word, then
  lift. The keyboard picks the word from a word list inside the APK (9,866
  common English words). It works fully offline: no network, no new
  permissions, no voice recording. While you slide, an amber line follows
  your finger. Tap typing works exactly as before: a touch that stays on one
  key still types that key; only a slide across two or more letter keys is
  read as a swipe word. Shift gives a capital first letter and caps lock
  gives all capitals. A swipe word is inserted as one word; it does not add
  a space by itself.
- Everything else is the same as v0.3.0: sharp square keys, key-height slider
  28 to 64 dp, picture fit editor, fixed preview width and no white border.

## What v0.3.0 changes

- **The Key height slider now changes only the key height.** The live preview
  used to shrink the keyboard's width as the keys got taller, so the slider
  looked like it changed the width instead of the height. The preview now
  keeps the keyboard at the full preview width and grows or shrinks only in
  height, like the real keyboard. The real keyboard already changed the key
  height and kept the key width.
- **The pale edge around the preview keyboard is gone.** The cream mock page
  behind the preview showed as a thin white line above the keyboard and down
  both sides once the panel got narrower. With the full-width panel it shows
  only above the keyboard, as the page behind it.
- Everything else is the same as v0.2.0.

## What v0.2.0 changes

- **Square keys are true squares.** Square now uses a corner radius of 0, so
  the edges are straight and the corners are sharp. Round is unchanged.
- **Lower key height.** The Short/Normal/Tall buttons are replaced by a Key
  height slider from 28 dp (about 4.4 mm) to 64 dp (about 10.2 mm), with a
  default of 40 dp (about 6.4 mm). The preview grows and shrinks as you drag.
  Total keyboard height without the gesture bar: 175 dp (about 27.8 mm) at the
  smallest, 223 dp (about 35.4 mm) at the default, 319 dp (about 50.6 mm) at
  the largest, with 4 rows.
- **Picture fit editor.** After a picture is picked, a small editor opens with
  a keyboard preview. Drag the preview to move the picture, or use sliders for
  zoom (100 to 300%), turn (-90° to 90°), move left/right (-50% to +50%) and
  move up/down (-50% to +50%). Apply saves the picture and its fit; Cancel
  keeps the old picture and fit. "Adjust fit and position" reopens the editor
  later. The fit values are saved with the picture and come back.
- The two opacity sliders are unchanged. Voice typing was added later, in v0.5.0.

## What piece 1 does

- QWERTY letters with Shift. Tap Shift once for one capital. Tap twice quickly
  for caps lock. Tap again to turn it off.
- Backspace deletes one character. Hold it to repeat.
- Enter runs the field's editor action (Go, Search, Send, Done) or adds a new
  line when the field is multiline.
- Space, comma and period on the bottom row.
- `?123` opens a numbers and symbols page; `ABC` returns to the letters.
- Long-press symbols on every letter and number key (for example `q` → `1`,
  `a` → `@`, `m` → `?`). Hold, see the symbol bubble, lift to type it.
- Optional number row above the letters. Off by default.
- Launcher screen with turn-on steps, a button that opens Android's keyboard
  settings, a button that opens the keyboard picker, and a test text box.
- Gear on the keyboard bar opens the app's look settings.
- Swipe typing: slide from letter to letter and lift to type a word from the
  offline word list inside the app.
- Mic button on the toolbar: tap it to start the phone's speech service and
  put the spoken words into the text box.
- Not yet: voice recording, autocorrect, suggestions, clipboard history, emoji
  picker, and the vault bar.

## Look and typing settings

All choices save at once and show in the live preview. Open the keyboard again
to see them on the real keyboard.

- **Background:** a picture from the phone, or one of 10 solid colours. The
  picture is copied into the app's private files and shrunk to at most 2000 px
  on its long side. Solid `Ink` is the dark default.
- **Picture fit editor:** drag or use sliders to zoom, turn and move the
  picture before Apply. Cancel keeps the old picture. Values are saved.
- **Picture opacity** 0 to 100: strength of the picture, or of the solid colour
  in solid mode. Lower lets the page behind show through.
- **Key opacity** 0 to 100: separate strength for the key backgrounds.
- **Key height:** slider from 28 dp to 64 dp, default 40 dp. Short in v0.1.0
  was 44 dp, so both the old lowest and the default are now lower.
- **Key shape:** Round (15 dp corner radius) or Square (0 corner radius).
- **Key border:** on or off.
- **Key sound:** on or off, using the phone's key click sound.
- **Vibration:** on or off, with Weak, Normal or Strong strength.
- **Auto-capitalise first letter:** on or off. On means a capital at the start
  of a text field and after `.`, `!`, `?` or a new line. Password, email and
  web address fields are left alone.
- **Number row:** shows 1 to 0 above the letters. Off by default.

The keyboard window is transparent and draws its background picture or colour
at the chosen opacity. How much of the page behind is visible depends on the
app you are typing in; apps that resize their content above the keyboard may
show little or nothing behind it.

## Build

The GitHub Action in `.github/workflows/release.yml` runs on every push to
`main`. It checks that no keystore is committed, writes the release keystore
from the `BUFFY_KEYS_KEYSTORE_BASE64` secret to `$RUNNER_TEMP/buffy-keys.p12`
(outside the repo), runs the unit tests, builds a signed release APK with the
passwords from the other three secrets, and checks with `apksigner` that the
APK certificate SHA-256 is
`738f39e7159ef05d89b6a9452c5847704a1215a678fda58015b499fb608996c5`. It then
deletes the temporary keystore file and checks with `aapt2` that the APK asks
for exactly two permissions (`VIBRATE` and `RECORD_AUDIO`) and never for
`android.permission.INTERNET`. Next, the reusable Safe Install Check workflow
(`michaellearns30-ship-it/safe-install-check/.github/workflows/safe-install-check.yml@main`)
scans the APK. Only if that check passes does the Action attach the APK and its
SHA-256 to a GitHub release.

Local unit tests (no signing values needed):

```sh
export JAVA_HOME=/path/to/jdk17
export ANDROID_HOME=/path/to/android-sdk   # platform 36 and build-tools 35.0.0
./gradlew testDebugUnitTest
```

Local release build (needs the signing values in environment variables; no
values are stored in the repo):

```sh
export BUFFY_KEYS_KEYSTORE_FILE=/path/outside/repo/buffy-keys.p12
export BUFFY_KEYS_STORE_PASSWORD=...   # from the GitHub secret
export BUFFY_KEYS_KEY_ALIAS=buffy-keys
export BUFFY_KEYS_KEY_PASSWORD=...     # from the GitHub secret
./gradlew testDebugUnitTest assembleRelease
```

The APK is `app/build/outputs/apk/release/app-release.apk`.

## Signing key

Releases are signed with a key that is not in this repository. The GitHub
Action reads it from four repository secrets: `BUFFY_KEYS_KEYSTORE_BASE64`
(base64 of the PKCS12 `.p12` file), `BUFFY_KEYS_STORE_PASSWORD`,
`BUFFY_KEYS_KEY_ALIAS` (`buffy-keys`) and `BUFFY_KEYS_KEY_PASSWORD`. It writes
the keystore to `$RUNNER_TEMP/buffy-keys.p12`, outside the repo, for the build.
`app/build.gradle.kts` reads the file path and the passwords from environment
variables only and has no fallback values. The Action checks that the APK
certificate SHA-256 is
`738f39e7159ef05d89b6a9452c5847704a1215a678fda58015b499fb608996c5`, then
deletes the temporary keystore file.

The old key `keystore/buffy-keys.p12` (v0.5.0 and earlier) was committed to this
public repo with its password in `app/build.gradle.kts`. Anyone could read it
and build a fake update, so the old key is treated as leaked and dead. It was
deleted from the current tree, no keystore is committed now, and older commits
still contain it because git history was not rewritten. Never commit a
keystore to this repo. Because the key changed, Android will not install a newer
version over an old install; uninstall the old app first.

Check a downloaded APK with:

```sh
apksigner verify --print-certs buffy-keys-v0.5.2.apk
```

## Install on the phone

v0.5.2 uses the same signing key as v0.5.1, so you can install it over v0.5.1
and keep your settings. If Buffy Keys on the phone is v0.5.0 or older (the old
leaked key), uninstall it first. Android will not install a newer version over
it. Uninstalling also removes the saved settings and background picture.

1. Open the APK link in Brave and download `buffy-keys-v0.5.2.apk`.
2. If Android asks, allow Brave to install unknown apps for this one install.
3. Open **Buffy Keys**.
4. Tap **Open keyboard settings**, then go to **Settings → System → Keyboards →
   Buffy Keys** and turn it on.
5. Tap **Choose keyboard** and pick **Buffy Keys**.
6. Tap the test box and type.

On some phones the settings page is called **On-screen keyboard** or
**Keyboard & input method**; the button opens the right page.

## Privacy

- Manifest permissions: `android.permission.VIBRATE` (key vibration) and
  `android.permission.RECORD_AUDIO` (microphone, for voice typing; asked for
  only when the mic button is tapped). These are the only two.
- No `INTERNET`, no network library, no ads, no analytics, no accounts.
- Settings live in the app's private `SharedPreferences`.
- The background picture lives in the app's private files folder.
- Typed and swiped text goes only to the current app through Android's
  `InputConnection`. Swipe typing uses the word list inside the APK.
- Voice typing: Buffy Keys starts the phone's speech service with the system
  speech API and receives the finished words. The microphone audio goes to the
  phone's speech service app (for example Google), which may use its own
  internet connection. Buffy Keys itself has no internet permission and sends
  nothing.
- `android:allowBackup="false"` keeps app data out of cloud backup.

## Code layout

```
app/src/main/java/com/buffy/keys/
  MainActivity.kt          launcher, steps, test box, about line
  SettingsActivity.kt      every look and typing setting, live preview, picture picker
  PictureEditorActivity.kt picture fit editor: drag, zoom, turn, position, Apply/Cancel
  KeyboardPreviewView.kt   live preview drawn over a fake page, with the picture fit
  BuffyImeService.kt       InputMethodService: typing, Shift, auto-cap, repeat, feedback, voice typing
  VoicePermissionActivity.kt  invisible window that asks for the mic permission when the mic key is tapped
  KeyboardView.kt          Canvas keyboard: drawing, touch, long-press bubbles, swipe trail, mic key
  SwipeDictionary.kt       loads the offline word list from the APK assets
  PictureLayer.kt          draws the background picture with zoom, turn and position
  KeyboardPrefs.kt         SharedPreferences read/write
  BackgroundImage.kt       copy, shrink, load, pending file and delete the picture
  Ui.kt                    colours, dp helpers, buttons, system bar insets
  core/
    KeyboardLayout.kt      pure Kotlin QWERTY / symbols layouts and long-press symbols
    Settings.kt            pure Kotlin settings model, defaults, clamps, colours
    ShiftLogic.kt          pure Kotlin Shift state machine and sentence-start check
    SwipeDecoder.kt        pure Kotlin swipe word picker and word-list parser
app/src/main/assets/
  dictionary.txt           offline word list, one word per line, most common first
app/src/test/java/com/buffy/keys/
  ManifestTest.kt          permission list, no INTERNET
  core/KeyboardLayoutTest.kt
  core/SettingsTest.kt
  core/ShiftLogicTest.kt
  core/SwipeDecoderTest.kt swipe words, odd paths and word-list checks
```

## Vault bar hook

The future vault bar has a reserved place above the keyboard toolbar and keys:

- `BuffyImeService.onCreateInputView()` adds `vaultBarSlot`, a `FrameLayout`
  at the top of the keyboard root. It is `GONE` and takes no space in piece 1.
- Call `BuffyImeService.attachVaultBar(view)` from the later vault code to put a
  view in that slot. `detachVaultBar()` removes it.
- `BuffyImeService` is already the place that holds typing state and the
  `InputConnection`; piece 2 can add vault lookup and insertion there.
- No vault, network, or storage of typed text is built in piece 1.

## Limits

This is a simple personal keyboard, not a commercial one. Swipe typing picks
one word from the 9,866-word list in the APK; names, rare words and words not
in the list are not found. It does not learn new words. Voice typing needs the
phone's speech service; it adds no punctuation of its own and stops when you
leave the text box. It has no voice recording, no autocorrect, no
suggestions, no emoji picker, no clipboard history, and no themes beyond the
settings above. The canvas keys do not expose
each letter to TalkBack. How see-through the keyboard looks depends on what
the app behind it draws in the keyboard area.
