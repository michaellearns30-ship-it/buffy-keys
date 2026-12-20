# Buffy Keys

A personal Android keyboard for Mike's OnePlus 12 (Android 15). It is a real
`InputMethodService` keyboard written in Kotlin. Piece 1 is typing and looks.
The vault bar comes in a later piece.

**No internet permission. No analytics, no ads, no accounts. Nothing typed
leaves the phone.** The only manifest permission is `VIBRATE`.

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
- Not in piece 1: swipe typing, voice typing, autocorrect, suggestions,
  clipboard history, emoji picker, and the vault bar.

## Look and typing settings

All choices save at once and show in the live preview. Open the keyboard again
to see them on the real keyboard.

- **Background:** a picture from the phone, or one of 10 solid colours. The
  picture is copied into the app's private files and shrunk to at most 2000 px
  on its long side. Solid `Ink` is the dark default.
- **Picture opacity** 0 to 100: strength of the picture, or of the solid colour
  in solid mode. Lower lets the page behind show through.
- **Key opacity** 0 to 100: separate strength for the key backgrounds.
- **Key height:** Short (44 dp), Normal (52 dp), Tall (60 dp).
- **Key shape:** Round or Square.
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
`main`. It runs the unit tests, builds a signed release APK, checks with
`aapt2` that the APK does not ask for `android.permission.INTERNET`, and
attaches the APK and its SHA-256 to a GitHub release.

Local build:

```sh
export JAVA_HOME=/path/to/jdk17
export ANDROID_HOME=/path/to/android-sdk   # platform 35 and build-tools 35.0.0
./gradlew testDebugUnitTest assembleRelease
```

The APK is `app/build/outputs/apk/release/app-release.apk`.

## Signing key

`keystore/buffy-keys.p12` is a self-signed key for this personal, side-loaded
app. Its password (`buffyKeys2026`, alias `buffy-keys`) is written in
`app/build.gradle.kts` on purpose so the Action can sign each piece with the
same key and Mike can install updates over the old version. It is not a secret
and this app is not on Google Play. Keep the key file if the repo is ever
deleted: a new key would need the old app uninstalled first.

## Install on the phone

1. Open the APK link in Brave and download `buffy-keys-v0.1.0.apk`.
2. If Android asks, allow Brave to install unknown apps for this one install.
3. Open **Buffy Keys**.
4. Tap **Open keyboard settings**, then go to **Settings → System → Keyboards →
   Buffy Keys** and turn it on.
5. Tap **Choose keyboard** and pick **Buffy Keys**.
6. Tap the test box and type.

On some phones the settings page is called **On-screen keyboard** or
**Keyboard & input method**; the button opens the right page.

## Privacy

- Manifest permission: `android.permission.VIBRATE` only.
- No `INTERNET`, no network library, no ads, no analytics, no accounts.
- Settings live in the app's private `SharedPreferences`.
- The background picture lives in the app's private files folder.
- Typed text goes only to the current app through Android's `InputConnection`.
- `android:allowBackup="false"` keeps app data out of cloud backup.

## Code layout

```
app/src/main/java/com/buffy/keys/
  MainActivity.kt          launcher, steps, test box, about line
  SettingsActivity.kt      every look and typing setting, live preview, picture picker
  KeyboardPreviewView.kt   live preview drawn over a fake page
  BuffyImeService.kt       InputMethodService: typing, Shift, auto-cap, repeat, feedback
  KeyboardView.kt          Canvas keyboard: drawing, touch, long-press bubbles
  KeyboardPrefs.kt         SharedPreferences read/write
  BackgroundImage.kt       copy, shrink, load and delete the background picture
  Ui.kt                    colours, dp helpers, buttons, system bar insets
  core/
    KeyboardLayout.kt      pure Kotlin QWERTY / symbols layouts and long-press symbols
    Settings.kt            pure Kotlin settings model, defaults, clamps, colours
    ShiftLogic.kt          pure Kotlin Shift state machine and sentence-start check
app/src/test/java/com/buffy/keys/
  ManifestTest.kt          permission list, no INTERNET
  core/KeyboardLayoutTest.kt
  core/SettingsTest.kt
  core/ShiftLogicTest.kt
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

This is a simple personal keyboard, not a commercial one. It has no swipe or
voice typing, no autocorrect, no suggestions, no emoji picker, no clipboard
history, and no themes beyond the settings above. The canvas keys do not expose
each letter to TalkBack. How see-through the keyboard looks depends on what
the app behind it draws in the keyboard area.
