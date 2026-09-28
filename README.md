# Kaiwa

A **keypad-first** AI chat app for the **KYOCERA NP902KC** - a Japanese Android 8.1 flip
phone with **no touchscreen**. It talks to any **OpenAI-compatible** API; the default is
**DeepSeek**.

The whole app is shaped by that handset: 320dp of width, a numeric keypad for input, no
touch, 917 MB of RAM, and every dp of height contested. It is written around those
constraints rather than squeezed into them afterwards.

## What it looks like

```
┌──────────────────────────────────────────────┐
│                         ╭───────────╮ │      │
│                         │ alice msg │ │      │
│                         ╰───────────╯ │      │
│ ╭─────────╮                           │      │
│ │ reply a │                           │      │
│ ╰─────────╯                           │      │
│                                       │      │
│                                       │      │
│                                       │  +   │
│                                       │  💬  │
│                                       │  ⚙   │
│                                       │  ▲   │
│                                       │  ▼   │
│                                       │  🎤  │
├───────────────────────────────────────┼──────┤
│ [ Type a message… ]                   │  ▶   │
└───────────────────────────────────────┴──────┘
```

The header's actions moved into the sidebar: what used to be action-bar items lives in that
column - **+** for a new chat, **💬** for the chat list, and **⚙** for the Settings menu, which
holds the config import, the API form and About. The transcript therefore gets the full height
of the screen, and the chrome is a band down the side rather than a band across the top.

The app name is not in that column. It used to run down the top of it, on its side, but the
launcher already says "Kaiwa" and a name repeated on every screen is not worth 56dp of rail -
so the three actions moved down to sit with the transcript controls at the foot of the column,
level with the message box and the newest messages. The rail above them is empty surface, which
is what a narrow fixed column looks like once nothing is pinned to its top.

Every control on that band is drawn identically: one surface, one chip, and blue when focused -
Send included, since blue means "the D-pad is here" and never "this is the important one".

That also fixes a real problem. Action-bar items cannot take focus on a screen the platform
considers touch-capable, so `UP` from the message box did nothing at all on the emulator.
Buttons in a sidebar have no such trouble, so these three behave identically everywhere.

There are no action bars anywhere: `Theme.Kaiwa` switches them off, and every screen that
needs a header draws one - a Back button and a title, as ordinary views. That is not fashion.
An action bar's items cannot take focus on a screen the platform considers touch-capable, and
a Back button the keypad cannot reach is no way out of a submenu at all. The chat screen
reached that conclusion first, which is why its actions live in the sidebar; the submenus
followed it.

Because every screen draws its own chrome, the edges of the screen are the app's business too.
On the NP902KC they always were, and there is nothing to do about them: the framework hands an
API 27 app a window that already stops short of the status and navigation bars, so the header
starts below the clock and the message box ends above the bottom of the screen by itself.
Android 15 stops doing that - edge-to-edge is enforced for anything targeting API 35, so the
app is drawn *behind* both bars, and on a modern phone that leaves the top of the transcript
under the clock and the Send button under the navigation handle.

`SystemBars` puts each bar's inset back as padding on the view that owns that edge. A header
pads itself rather than the column beneath it, so what shows behind the status bar is the
header's own colour rather than a band of window background; the chat screen's two columns each
pad their own foot, which is what lets the sidebar's surface still reach the edges. The padding
is added to whatever the layout already set, and adding an inset of zero is adding nothing -
which is why the same calls are correct on the handset and on a phone with no keys at all. The
bottom edge takes the keyboard's inset when that is the taller of the two, so a phone with a
soft keyboard keeps the message box above it.

The message box beneath the transcript is a filled rounded field rather than the platform's
underline: one 14sp line with `@dimen/control_height` (34dp) holding it open, 12dp of side
padding, and space around it instead of a divider across the screen. The `EditText`'s own
padding had been making it 45dp.

The palette is dark and the blue belongs to the user. Messages are bubbles: the user's pushed
right in steel blue, Kaiwa's left in grey, and the side is the only thing that says who is
talking - there are no speaker labels. Each bubble draws the corner nearest the edge it sits
against tighter than the rest, which reads as a tail without needing a custom path, and a
bubble is a `TextView` rather than a container because `maxWidth` - the thing that stops a
long reply filling the screen - is a `TextView` attribute.

Each bubble ends with a smaller, muted stamp: the time it was sent, and for a reply what the
turn cost as `586↑2↓` - tokens in, then out. It is a span on the end of the same string rather
than a line beneath the bubble, because a line of its own costs about 14dp on every message -
and on a two-word message that is nearly half the bubble again. Times and counts are written to
the chat file with everything else, so they survive a restart; a chat saved before they existed
simply shows none, rather than a wrong one.

Blue does two jobs and no more: the user's own bubbles, and showing where the D-pad is.
Nothing is blue at rest - no important button, no primary action - so a blue surface can
never mean anything but "you are here". The controls and the message box share one corner
radius and one focus style, declared once in `Kaiwa.Control` and driven by state lists in
`res/color`. Every colour is in `colors.xml`.

The one control the app does not draw is the dialog that confirms deleting a chat. `Kaiwa.Dialog`
pulls it into the same rule, because AppCompat otherwise colours its buttons with the accent -
blue with nothing focused, and uppercase, neither of which matches anything else on screen.

The launcher icon is the same blue with a white bubble on it, and takes both from the palette
rather than repeating the hex. It used to carry the light theme's own colours, which by then
were the only ones in the app that belonged to no palette at all.

The chat screen's own controls are symbols because words do not fit there. The sidebar is
deliberately narrow - `@dimen/side_bar_width`, 44dp - because everything in it is a single
glyph, and "Send" wrapped onto two lines at the width it used to be. The buttons also zero
`minWidth`, because the platform default is 88dp and would drag the column out to it.

The submenu headers follow the same rule: the way out is a square chip the height and the
width of a control - `@dimen/control_height`, 34dp - holding the arrow alone, with the title
beside it naming the screen. A word would have spent that chip's width restating what the
arrow already says.

The **microphone** records a voice note, has it transcribed, and sends the words to the chat
API as if they had been typed. It is one button with two jobs - it starts a recording and it
stops one - because the column is narrow and there is nowhere for a second control. See
[Voice input](#voice-input).

## What it does

- **Any number of chats.** Switch and delete them from the list - each row has its own
  Delete - and start a new one from the sidebar's **+**. Every chat takes its name from the
  first message sent, so a title never has to be typed on a numeric keypad.
- **The SEND key sends.** `ENTER` sends too, while the input has focus. Everywhere else SEND
  does nothing, rather than falling through to the phone and opening its dialer.
- **Voice input.** The 🎤 button records, a speech-to-text endpoint transcribes it, and the
  words go straight out as a message - no typing at all. See [Voice input](#voice-input).
- **Answers it has to look up.** With `"tools": [...]` the model can ask the app for the
  weather, the air quality and pollen, or a Wikipedia summary, so it answers with numbers and
  facts rather than an apology. See [Tools the app runs itself](#tools-the-app-runs-itself).
- **Times, and what each reply cost.** Every bubble ends with the time it was sent, and a reply
  also carries the tokens that turn used - summed over its tool rounds, since one question can
  be three requests.
- **The transcript is never a focus target.** The keypad cannot select it and it never draws
  a highlight; scrolling belongs to the ▲/▼ buttons, and an arriving message pulls the list
  back to the end.
- **A first-run welcome screen** offers the config import rather than dropping the user onto
  Settings, which would ask for a 35-character key on a numeric keypad.
- **Everything configurable from a JSON file** - API key, base URL, model, system prompt,
  auth header and scheme, extra headers/query/body, request paths, temperature, max tokens,
  timeout, cleartext. See [Configuring by file](#configuring-by-file).
- **Not just DeepSeek.** OpenAI, Azure OpenAI, OpenRouter, a local Ollama or LM Studio all
  work; the fields above exist for the ones that are not plain OpenAI.
- **It waits for the whole reply** instead of streaming. A partial repaint on a Snapdragon
  210 is worse than a pause.
- **No networking or JSON libraries.** `HttpURLConnection` and `org.json` are already on the
  device, so the APK stays small and memory use stays low on a 1 GB phone.
- **No storage permission at all.** The config import goes through the Storage Access
  Framework, which grants read access to the one document that was picked.

## Contents

- [Requirements](#requirements)
- [Build and install](#build-and-install)
- [First run](#first-run)
- [Configuring by file](#configuring-by-file)
- [Chats](#chats)
- [Tools the app runs itself](#tools-the-app-runs-itself)
- [Voice input](#voice-input)
- [The handset](#the-handset)
- [Two device quirks that will bite you](#two-device-quirks-that-will-bite-you)
- [Why keypad handling uses dispatchKeyEvent, not onKeyDown](#why-keypad-handling-uses-dispatchkeyevent-not-onkeydown)
- [The Settings menu](#the-settings-menu)
- [The API settings screen](#the-api-settings-screen)
- [The About screen](#the-about-screen)
- [Entering the API key without typing it](#entering-the-api-key-without-typing-it)
- [Toolchain](#toolchain)
- [The signing key is in this repository](#the-signing-key-is-in-this-repository)
- [Repository layout](#repository-layout)

## Requirements

| | |
| --- | --- |
| JDK | 17 or newer. The build has only been exercised against Android Studio's bundled JBR. |
| Android SDK | `compileSdk 37`, `build-tools 37.0.0` |
| Gradle | none needed separately - `gradlew` pins 9.7.1 |
| Target | the NP902KC, or an x86_64 emulator (see [Build and install](#build-and-install)) |
| An API key | from any OpenAI-compatible provider, or a local server |
| Voice input | optional - a speech-to-text endpoint, if you want the microphone to work |

## Build and install

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"

.\gradlew.bat :app:assembleDebug
adb install -r app\build\outputs\apk\debug\app-debug.apk
adb shell am start -n com.kaiwa.chat.debug/com.kaiwa.chat.MainActivity
```

Watch for the **Kyocera data dialog** on install and answer **Yes** - see
[Two device quirks](#two-device-quirks-that-will-bite-you) for why this matters. On a fresh
install the app lands on the welcome screen, not on Settings.

With more than one machine attached, plain `adb` fails with "more than one device", so the
target has to be named with `-s`.

### Development against the emulator

The APK contains **no native libraries** - it is pure Java/Kotlin - so an x86_64 emulator
runs it natively, with no ARM translation and no rebuild. The AVD is set up to match the
handset exactly:

| Setting | Value |
| --- | --- |
| Image | `system-images;android-27;default;x86_64` (Android 8.1, the device's own API level) |
| Screen | `480x854` at `240dpi` - the same 320dp x 569dp |
| Name | `kaiwa` |
| Acceleration | WHPX on Windows |

Two `config.ini` entries were needed beyond the stock Nexus One profile:

- `hw.keyboard=yes` - the profile ships with `no`, and without it the host keyboard never
  reaches the guest. With it, the emulator's own `qwerty.kl` already maps the arrow
  scancodes to the D-pad (`103/105/106/108`), `232` to `DPAD_CENTER` and `231` to `CALL`,
  which is the SEND key.
- `show_ime_with_hard_keyboard=0` - otherwise the emulator shows an on-screen IME covering
  half the screen, which the real device never does.

So the arrow keys drive the D-pad, `ENTER` is the centre key (and sends from the message
box), and `Esc` is Back:

```powershell
& "$env:LOCALAPPDATA\Android\Sdk\emulator\emulator.exe" -avd kaiwa -gpu auto
```

`dev.ps1` is the loop - build, install, launch - and because both machines can be attached
at once it always names its target:

```powershell
.\dev.ps1                        # the emulator, emulator-5554
.\dev.ps1 -Serial <phone-serial> # the NP902KC, as shown by `adb devices`
```

The emulator cannot reproduce the Kyocera data restriction, TT9, or the absence of a
touchscreen, so those still have to be checked on the handset.

A second AVD exists for the opposite reason. The one above **cannot** show how the app behaves
on a modern Android, because API 27 hands the app a window that stops short of the system bars -
which is exactly what makes it the right check for the handset and the wrong one for this:

| Setting | Value |
| --- | --- |
| Image | `system-images;android-35;default;x86_64` (Android 15, where edge-to-edge is enforced) |
| Screen | `1080x2400` at `420dpi` - a phone with a status bar, a navigation bar and a keyboard |
| Name | `kaiwa35` |
| `hw.mainKeys` | `no` - with a navigation bar in the window, both edges can be checked at once |

```powershell
& "$env:LOCALAPPDATA\Android\Sdk\emulator\emulator.exe" -avd kaiwa35 -gpu auto
```

`SystemBars` is the code that needs it: on 8.1 its insets are zero and nothing moves, so only
15 can show whether the padding is right.

The last of those used to bite during development rather than merely capping fidelity:
action-bar items cannot take focus on a screen the platform considers touch-capable, so the
chat screen's `+` and `💬` were unreachable there and `UP` from the message box did nothing.
That is now fixed at the root rather than worked around - those actions are ordinary buttons
in the sidebar, and a sidebar is a plain focusable column - so the emulator reaches them like
any other control.

`KEYCODE_MENU` opens the same Settings menu as the sidebar's gear, and a debug build can still
jump straight to the other activities, which is quicker than driving the list:

```powershell
adb shell input keyevent KEYCODE_MENU
adb shell run-as com.kaiwa.chat.debug am start --user 0 -n com.kaiwa.chat.debug/com.kaiwa.chat.ChatListActivity
```

### Release builds

```powershell
.\gradlew.bat :app:assembleRelease
adb install -r app\build\outputs\apk\release\app-release.apk
```

The release variant is signed with `kaiwa-release.jks`, whose password comes from
`keystore.properties`. Both are committed to this repository on purpose - see
[The signing key is in this repository](#the-signing-key-is-in-this-repository). A clone
without `keystore.properties` still builds; the APK simply comes out unsigned.

The release package is `com.kaiwa.chat`, **not** `com.kaiwa.chat.debug`, so a release
install sits beside a debug one rather than upgrading it: two **Kaiwa** icons, and no shared
chats and no shared API key. Uninstall whichever you do not want.

Nothing is minified. `isMinifyEnabled` stays off so the dex remains readable and stack
traces need no mapping file - at 2.7 MB the APK was not worth the shrinker's keep-rule risk
in an app whose whole point is being predictable.

## First run

A new install opens on neither the chat screen nor Settings. `MainActivity.onCreate` checks
`Prefs.isConfigured` and, while that is false, starts `WelcomeActivity` and finishes, so the
user is never dropped onto a form that wants a 35-character key typed on a numeric keypad:

```
┌────────────────────────────────────────┐
│ Hello.                                 │
│                                        │
│ Kaiwa needs to know which AI service   │
│ to talk to. Import your config file    │
│ to set that up: the file carries the   │
│ API key, the server and the model, so  │
│ nothing has to be typed on the keypad. │
│                                        │
│ ┌────────────────────────────────────┐ │
│ │        Import config file…         │ │  ← the point of the screen
│ └────────────────────────────────────┘ │
│ ┌────────────────────────────────────┐ │
│ │      Enter settings manually       │ │  for a key typed by hand
│ └────────────────────────────────────┘ │
└────────────────────────────────────────┘
```

Importing here goes through exactly the same picker and the same `ConfigImporter` as
**⚙ -> Import config…** on the chat screen, and shows the same report.

The screen leaves as soon as `isConfigured` becomes true - after a successful import whose
report is closed, with OK or Back, or on returning from the API settings form with a key typed
in. It also leaves when it is recreated with setup already done - after the process was killed,
or the configuration changed - since neither the report nor the return from the form survives
that. It
is not a launcher activity and is not exported; `MainActivity` remains the entry point.

An import can succeed and still leave no key (a file that only names a model, or one that
unsets the key with `null`). Rather than reopening the same screen with no explanation, that
case says so in the status line under the buttons.

## Configuring by file

Every setting can be set from a JSON file instead of the keypad. The file is read only
when you choose **⚙ -> Import config…**; nothing happens automatically.

### How to import

1. Edit `config.json` on the PC.
2. Copy it anywhere onto the phone - `Download` is the obvious place:

   ```powershell
   adb push config.json /sdcard/Download/config.json
   ```

3. In Kaiwa choose **⚙ -> Import config…**, then pick the file in the system picker.
   On a brand-new install that import is instead the first button on the welcome screen,
   which is the same picker and the same import.

The file is read only when you ask; nothing is imported on startup.

There is no "import again" shortcut. Importing a second time means going back through the
picker, which remembers the folder rather than the file.

The picker is the stock one (`com.android.documentsui`); it is D-pad focusable on this
handset, and `Download` is four presses down from the top level.

### Rules

- **Partial files are fine.** Only the fields present are applied; everything else keeps
  its current value. `{"model": "deepseek-v4-pro"}` is a valid config.
- **`null` unsets a field**, e.g. `"temperature": null`.
- **Nothing is written until the whole file validates.** A bad file changes nothing.
- **Unknown fields are ignored**, so a config may name settings a later build adds.
- `version` must be `1`; it may be omitted.

### Fields

| Field | Default | Notes |
| --- | --- | --- |
| `version` | `1` | Rejected if it names a newer version |
| `baseUrl` | `https://api.deepseek.com` | Must start with `http://` or `https://` |
| `model` | `deepseek-flash` | Cannot be blank |
| `apiKey` | `""` | Blank is tolerated only for cleartext endpoints |
| `systemPrompt` | built-in short-reply prompt | The date and time is appended to it on every request; blank sends no system message, and the date goes with the question instead |
| `auth.header` | `Authorization` | Azure wants `api-key`; `null` restores `Authorization` |
| `auth.scheme` | `Bearer` | `""` or `null` sends a bare key, as Azure wants |
| `headers` | `{}` | Extra request headers, e.g. OpenRouter's `HTTP-Referer` |
| `query` | `{}` | Extra URL parameters, e.g. Azure's `api-version` |
| `body` | `{}` | Extra request fields; merged last, so it wins |
| `chatPath` | `/chat/completions` | |
| `modelsPath` | `/models` | Used by Test connection |
| `temperature` | unset | 0-2; left out of the request entirely when unset |
| `maxTokens` | unset | Sent as `max_tokens` |
| `timeoutSeconds` | `90` | 5-600; raise it for a slow local model |
| `allowCleartext` | `false` | Required for any `http://` endpoint |
| `tools` | `[]` | Which of the app's tools the chat request advertises |

Voice input is configured separately, in the nested `transcribe` and `transcribeCloud`
objects with `transcribeUse` choosing between them, because it is a different service from
the chat provider - see [Voice input](#voice-input).

### Examples

`config.example.json` holds the DeepSeek default with **every** field spelled out, voice
input included, so it doubles as the schema reference: every key the importer understands
appears in it.

The variants below are what changes for other providers. Each is a partial file, which is
allowed - anything absent keeps its current value.

**Local Ollama or LM Studio** - plain `http://` on the LAN, no key, and a longer timeout
because a local model is slow to start:

```json
{
  "version": 1,
  "baseUrl": "http://192.168.1.50:11434/v1",
  "model": "llama3.2",
  "apiKey": "",
  "allowCleartext": true,
  "timeoutSeconds": 180
}
```

**OpenAI**

```json
{ "version": 1, "baseUrl": "https://api.openai.com/v1", "model": "gpt-4.1-mini", "apiKey": "sk-..." }
```

**Azure OpenAI** - the key travels in its own header with no scheme, and the API version
rides in the query string:

```json
{
  "version": 1,
  "baseUrl": "https://myres.openai.azure.com/openai/deployments/gpt-4o",
  "model": "gpt-4o",
  "apiKey": "...",
  "auth": { "header": "api-key", "scheme": "" },
  "query": { "api-version": "2024-10-21" }
}
```

**OpenRouter** - wants attribution headers:

```json
{
  "version": 1,
  "baseUrl": "https://openrouter.ai/api/v1",
  "model": "anthropic/claude-sonnet-4",
  "apiKey": "sk-or-...",
  "headers": { "HTTP-Referer": "https://example.com", "X-Title": "Kaiwa" }
}
```

### Why allowCleartext exists

Endpoint policy is decided when a config is imported, but Android's
network-security-config is compiled into the APK and cannot change while the app runs.
The manifest therefore permits cleartext app-wide and `ApiClient` is the real gate: it
refuses any `http://` URL unless the config opted in. An `http://` baseUrl without
`"allowCleartext": true` is rejected at import time rather than failing later.

### Redirects are reported, not followed

A `3xx` answer from the chat, models or transcription endpoint ends as an error that names
where it pointed, and nothing is sent there. Following one used to turn a POST into a GET with
no body, and to send a key in `api-key` or `X-API-Key` on to the new host, since only
`Authorization` is stripped on the way. The address in the error is the one to put in the config.

### No storage permission, and no hidden folder

Import goes through the Storage Access Framework, so Android grants read access to the
single document that was picked. Kaiwa declares no storage permission at all, and the
config can live in `Download`, in `Documents`, or on an SD card.

Two consequences are deliberate:

- The picker accepts **every** MIME type rather than only `application/json`. A config
  named `.txt`, or saved with no extension, stays selectable - a greyed-out file cannot be
  clicked with a keypad, so filtering for exact types would be a dead end.
- Anything over 256 KB is refused before parsing. A config is a few hundred bytes, so a
  file that size is the wrong one.

Importing never touches the conversation. Imported settings and the API settings form write
to the same preferences, so whichever was changed last wins.

If the config carries an API key, that key now sits wherever you chose to put the file.
Pick a location you are happy with, and remove the file from the phone once you are done
with it in that form.

## Chats

| Action | Where |
| --- | --- |
| Switch | 💬 in the sidebar, then pick a row |
| Create | + in the sidebar, which opens the new chat directly |
| Delete | the Delete on the chat's own row |
| Leave | the Back button in this screen's own header |
| Name | automatic, from the first message sent |

A chat takes its name from the first user message, trimmed to 38 characters, so a title
never has to be typed on a numeric keypad. It stays "New chat" until it has one.

The list has no bottom bar and nothing to select: every row carries its own Delete, and the
row itself is what opens the chat. That costs the usual `ListView` behaviour - a row holding
a focusable button stops delivering item clicks, and the list stops drawing its selector -
so the row takes the highlight instead. The list is told that its rows take focus
(`itemsCanFocus`), which lets it move focus from row to row with Up and Down itself - scrolling
the next one into view and keeping its own selection on the focused row - and
`ChatListActivity.dispatchKeyEvent` only adds the step right into that row's Delete and left
back out, which the list cannot do because the Delete sits inside its row.

Storage is an index plus one file per chat, not a single document:

```
filesDir/chats/
  index.json     [ {"id":"…","title":"…","updated":…}, … ]
  <id>.json      [ {"role":"user","content":"…"}, … ]
```

One file per chat means sending a message rewrites only that conversation, which keeps
every save small and bounded on a Snapdragon 210, and a chat that gets corrupted cannot
take the others down with it. Deleting a chat removes its file, and a reply or a transcript
still on its way to it is dropped rather than writing it back; deleting the last one creates
a fresh empty chat, so there is always somewhere to type.

Every file is replaced in one step through `AtomicFile`, so a kill or a full disk in the middle
of a save leaves the previous version behind rather than an empty file. The index is the one
file every chat depends on, so it gets a second line of defence: an index that is missing or
unreadable anyway is rebuilt from the chat files, rather than read as "no chats" and then
overwritten with a single new one.

Upgrading from the single-conversation version folds the old `conversation.json` into the
first chat and renames it to `conversation.json.migrated` rather than deleting it.

## Tools the app runs itself

A chat completion is text in, text out. The model has no way to look anything up, which is
why asking about the weather used to get an apology - and no amount of prompt engineering
fixes that, because there is nothing to draw on.

**It has no clock either**, and that costs nothing to fix: the current date and time is
appended to the system message on every request. Without it, "heute", "morgen" and "diese
Woche" are guesses, and the weather tool's own answer would be the only dated thing in the
conversation. One line of prompt, no round trip - see below for the one price it pays.

What the model *can* do is ask. With `"tools": [...]` naming them, the request carries their
declarations, and a reply of `tool_calls` instead of text means "run this, then ask me
again". `ApiClient` runs it, hands back the result, and asks again.

| Tool | Asks | Answers with |
| --- | --- | --- |
| `weather` | Open-Meteo | conditions now, three days ahead, sunrise and sunset, UV |
| `air_quality` | Open-Meteo's air API | European AQI, PM2.5, PM10, pollen counts |
| `wikipedia` | the phone's-language Wikipedia | the opening section of the best match |

```
question  ->  POST /chat/completions        tools: [weather]
          ->  tool_calls: weather("München")
          ->  geocoding-api.open-meteo.com  48.14, 11.58
          ->  api.open-meteo.com            13.5C, 83%, code 2, three days
          ->  POST /chat/completions        question + tool result
          ->  the answer
```

**None of them needs a key**, which is the point of the choice: no account to create, no
second secret in every config file, nothing to expire. Open-Meteo is free for
non-commercial use and Wikipedia's API is public. A keyed weather service would have bought
nothing but another credential.

What the model receives is facts, not prose:

```
Weather for Munich, Bavaria, Germany
Now: 13.5°C (feels like 13.0°C), humidity 83%, wind 4.8 km/h, partly cloudy
Today: 13.3 to 24.0°C, rain showers, 23% chance of precipitation, sun 06:57-19:16, UV 4.7
2026-09-21: 11.6 to 17.0°C, rain, 43% chance of precipitation, UV 3.8
2026-09-22: 8.2 to 17.8°C, overcast, 0% chance of precipitation, UV 4.6
```

It phrases that itself, in whatever language the question was asked in - ask in German and
the reply comes back in German.

`tools` is **empty by default**, and that is not timidity. A provider that does not do tool
calling may reject a request carrying `tools` rather than ignore it, and this app promises to
work with any OpenAI-compatible API. Tools are opt-in per config file, and a name this build
does not have is rejected at import time with the list of the ones it does. The opt-in holds at
run time too: a call to a tool the config did not enable - a guess, or a name planted in a page
the model was shown - is answered as though no such tool existed, and nothing runs.

DeepSeek's current models think before they answer, and with tools on they want that thinking
back: a request carrying `tools` has to repeat the `reasoning_content` of every earlier reply,
tool rounds included, or DeepSeek answers HTTP 400. So each reply's reasoning is kept in the
chat file - never shown - and goes back only in requests that carry tools; replies saved by an
older build have none to send. Thinking can be switched off per config with
`"body": {"thinking": {"type": "disabled"}}`, and `config.example.json` does exactly that: it
keeps replies as quick and as cheap as they were with `deepseek-chat`, the non-thinking model
the app used to default to.

Everything that can go wrong comes back as text rather than as a failure. A place that does
not exist, or a service that cannot be reached, is reported to the model, which says so in
its reply: `Kein Ort namens "Flurbleberg" gefunden` reads better in the transcript than an
error bubble, and a typo is an ordinary thing to type.

Four decisions worth recording, because each is a rule rather than a preference:

- **Every tool is read-only.** A result is untrusted text dropped into the model's context,
  and the model is what chooses to call a tool. Anything that writes, sends or deletes would
  put that text in charge of the action, so there are none - however convenient "new chat"
  would look. The keypad does those safely already.
- **Answers are capped at 2000 characters**, in `Tools` rather than in each tool, so a new one
  cannot forget. A Wikipedia article is tens of kilobytes and the user pays for every token.
- **The exchange is never saved.** Only the question and the final answer - with the reasoning
  behind it, where the model sent any - reach `ChatStore`, so a chat file never grows a
  transcript of plumbing the user never saw.
- **Three tool rounds, then it must answer.** Generous for a couple of lookups, and it stops a
  model that loops from spending an API quota on its own initiative. The last request still
  declares the tools but sets `"tool_choice": "none"`, so the model answers with what it has
  rather than the whole turn failing; only a server that ignores that is cut off, with an
  error that still carries the tokens spent.

The date line has one price worth knowing about. It changes the system message, which is the
first thing in every request, and providers cache on a prefix: a prompt whose opening line
differs every minute never hits that cache, so its input tokens are billed at the full rate
rather than the cached one. Keeping the date and dropping the time would make it stable for a
day. The time is there because "heute Abend" is a real question.

The geocoder is the weak link worth knowing about: it matches names, not intentions.
`Muenchen` resolves to a village in Austria, while `München` and `Munich` both find the city.
That is the service's behaviour rather than the app's - the app passes along whatever the
model pulled out of the question.

## Voice input

The 🎤 button records a voice note, has it transcribed, and sends the resulting words to the
chat API as if they had been typed:

```
press 🎤  ->  record  ->  press ■  ->  POST /v2/transcribe  ->  POST /chat/completions
```

Auto-send is deliberate. On a numeric keypad, saying a sentence again is far less work than
editing one, so there is no review step between the transcript and the message.

One button does both jobs, because the right-hand column is narrow and there is nowhere
for a separate stop control. While recording, the button becomes **■** and the input box
reads `Recording… press ■ to stop.` The SEND key stops it as well, since that is the
one key that always reaches the app. A recording stops itself after **five minutes**.

The first press asks for `RECORD_AUDIO`. That dialog is touch-shaped but the D-pad drives it.

While the transcription is in flight a row appears in the transcript reading **You /
Transcribing…**, rather than only the button changing: a CPU transcription has a fixed cost
of roughly twenty seconds before it has read a single frame, which is long enough that a
silent screen would look like a hang. Silence, or speech the model can make nothing of,
reports `No speech was recognised` and sends nothing instead of an empty message.

If the user opens another chat while that is in flight, the words are filed under the chat
that recorded them, rather than being sent into whichever transcript happens to be open. If a
reply is still on its way when they arrive, they wait for it and go out the moment it lands.
Either way they go straight to the chat, not through the message box, so nothing typed there
in the meantime is lost and a long transcript is not cut to the box's 4000 characters.

### The endpoints

Two endpoints can be configured side by side, each in a block of its own, and
`transcribeUse` names the one the mic sends to:

| `transcribeUse` | Block | For |
| --- | --- | --- |
| `selfhosted` (default) | `transcribe` | the self-hosted box below |
| `cloud` | `transcribeCloud` | a hosted service in OpenAI's shape - OpenAI, Groq, Mistral |

Both blocks stay stored whichever one is in use, each with its own key, so switching is a
single line: `{"transcribeUse": "cloud"}` is a complete config file, and importing it changes
nothing else. With `cloud`, recordings leave your own server and go to that provider.

#### Self-hosted: `transcribe`

The shape this was built against is
[faster-whisper-fastapi](https://github.com/mogeldev/faster-whisper-setup): a
`multipart/form-data` POST with the audio in an `audio` field, the key in `X-API-Key` with
**no scheme in front of it**, and `{"status":"ok","response":"…"}` coming back.

| Field | Default | Notes |
| --- | --- | --- |
| `transcribe.baseUrl` | unset | Blank switches this endpoint off, and the mic says so |
| `transcribe.apiKey` | `""` | Optional - a box on the LAN usually has none |
| `transcribe.path` | `/v2/transcribe` | May be an absolute URL |
| `transcribe.header` | `X-API-Key` | Not OpenAI's `Authorization` |
| `transcribe.scheme` | `""` | Blank sends the bare key, which this API wants |
| `transcribe.field` | `audio` | The multipart form field the file is sent as |
| `transcribe.form` | `{}` | Extra form fields sent ahead of the file; this box needs none |
| `transcribe.timeoutSeconds` | `300` | 5-1800. Deliberately not `timeoutSeconds` |

#### Hosted: `transcribeCloud`

The same fields, with defaults in OpenAI's shape: the file in `file`, the key as
`Authorization: Bearer`, and `{"text":"…"}` coming back. These services also refuse a request
without a `model` field beside the file, which is what `form` is for.

| Field | Default |
| --- | --- |
| `transcribeCloud.baseUrl` | unset |
| `transcribeCloud.apiKey` | `""` |
| `transcribeCloud.path` | `/audio/transcriptions` |
| `transcribeCloud.header` | `Authorization` |
| `transcribeCloud.scheme` | `Bearer` |
| `transcribeCloud.field` | `file` |
| `transcribeCloud.form` | `{}` - the `model` goes here |
| `transcribeCloud.timeoutSeconds` | `120` |

Between providers only the base URL, the key and the model change:

| Provider | `baseUrl` | `form` |
| --- | --- | --- |
| OpenAI | `https://api.openai.com/v1` | `{"model": "gpt-4o-mini-transcribe"}` - or `gpt-4o-transcribe`, `whisper-1` |
| Groq | `https://api.groq.com/openai/v1` | `{"model": "whisper-large-v3-turbo"}` |
| Mistral | `https://api.mistral.ai/v1` | `{"model": "voxtral-mini-latest"}` |

`form` takes the other plain fields these APIs share as well, such as `"language": "de"`,
which improves accuracy and latency. Leave `response_format` alone: the default JSON reply is
the one the app reads. Services with a protocol of their own - Deepgram, Google, AssemblyAI -
are not supported.

#### Rules and timeouts

Both blocks take the same rules as the rest of the config: partial is fine, an explicit
`null` clears one field, and `"transcribe": null` or `"transcribeCloud": null` switches that
endpoint off altogether. `config.example.json` spells out every field of both.

`transcribe.timeoutSeconds` is separate from `timeoutSeconds` on purpose. Transcription on a
CPU box costs about **23 seconds of fixed overhead** before it looks at the audio, then
roughly **0.4 seconds per second of speech**, so the chat timeout would cut off every
recording. Expect a minute or more for a long one, and note that the box serialises
requests: a second waits for the first.

A hosted service answers in seconds, hence the shorter default for
`transcribeCloud.timeoutSeconds`.

`allowCleartext` covers both endpoints as well as the chat API, and a speech-to-text box on the
LAN is usually the one that needs it.

### Why the audio is AAC and not Opus

Opus would be the better format, and it is what the transcription box's own examples use.
This handset cannot produce it. Android ships an Opus **decoder** and no Opus **encoder**:
the device lists `OMX.google.opus.decoder` and nothing else for `audio/opus`, and the encoder
did not reach the platform until API 29 in any case. Bundling one would mean native libraries
and an ABI constraint, which this app avoids on purpose.

What the hardware can actually produce is AAC-LC, AMR and FLAC. AAC in an MPEG-4 container
wins: FLAC is lossless and far too large for speech, and AMR-WB is audibly poor. At
**16 kHz mono, 32 kbps** - ample for speech - five minutes is under 1.5 MB, comfortably
inside the 25 MB the reverse proxy accepts, and PyAV decodes m4a on the far side, so nothing
has to be converted. OpenAI and Groq take m4a as well, and 25 MB is their limit too.

Recordings are written to the app's cache directory: private to the app, no storage
permission, and deleted as soon as the upload finishes.

## The handset

Discovered over `adb` - this is not a normal phone, so don't assume modern defaults.

| Property | Value |
| --- | --- |
| Model | KYOCERA NP902KC (`902KC`) |
| Android | 8.1 Oreo, **API 27** |
| CPU | Quad Cortex-A7 (Qualcomm msm8909 / Snapdragon 210) |
| ABI | **armeabi-v7a only** (32-bit) |
| RAM | **917 MB total** |
| Screen | 480x854 @ 240dpi = **320dp x 569dp** |
| Touchscreen | **None** - `android.hardware.touchscreen` is absent |
| Pointer | `keyptr`: absolute pointer + `BTN_TOUCH` (`INPUT_PROP_POINTER`) |
| Keypad | 0-9, `*`, D-pad (up/down/left/right), ENTER, SEND, CLEAR, F1-F7 |
| Launcher | `jp.kyocera.afphome` |
| Free /data | ~2.8 GB |

Because there is no touchscreen, the manifest declares:

```xml
<uses-feature android:name="android.hardware.touchscreen" android:required="false" />
```

Without that the APK can be refused installation on touch-less hardware.

## Two device quirks that will bite you

### 1. Kyocera per-app mobile data restriction (`jp.kyocera.restrictdata`)

This device **blocks network access per app** until you approve it. On every install
(or reinstall) `NfpAppInstallReceiver` shows a dialog:

> **Alert**
> Data communication of this app is restricted.
> Do you want to remove the restriction?
> Yes / **No**

If it is dismissed or answered **No**, the app's traffic is refused - instantly and
completely. Symptoms look exactly like a broken app or dead network:

- TCP connections fail immediately ("Connection refused")
- DNS fails (`UnknownHostException`)
- The system still reports the network as `VALIDATED`, because that flag is stale

Answer **Yes**. The restriction is keyed to the package, so it survives a `pm clear`,
but every fresh install asks again.

Note this is *not* the same thing as `jp.co.bbss.android.security.sagiwall_softbank_nfp`
(SoftBank's Sagi Wall), which is also present on the device.

### 2. The virtual cursor steals the D-pad, and EditText steals it back

An enabled **virtual cursor** makes the D-pad drive an on-screen pointer instead of
moving focus, which looks exactly like a frozen UI. Disabling it restored ordinary D-pad
navigation. An earlier version of this README blamed the TT9 IME for eating arrow keys;
that was wrong, and TT9 is not the cause.

The remaining problem is real, and it is not device-specific: a focused `EditText`
consumes the arrow keys for caret movement, so `UP`/`DOWN` never reach focus search. On a
screen whose controls sit to the right of the input, that leaves every button unreachable
the moment you start typing. `MainActivity.dispatchKeyEvent` therefore moves focus itself:

| When focus is | Key | Result |
| --- | --- | --- |
| the input | `UP` | the sidebar's first control, **+** |
| the input | `DOWN` | Send - or ■ while recording, and ▼ while a reply or a transcript is on its way |
| the sidebar | a typing key: `0`-`9`, `*`, `#` | back to the input |

`LEFT`/`RIGHT` are deliberately left alone, so they still move the caret while editing.

Send is disabled in both of those cases, and a disabled button cannot take focus, so `DOWN`
used to be swallowed there. It goes to the lowest control that can take focus instead - during
a recording that is ■, the button that stops it.

A typing key pressed in the sidebar - after reading back with ▲/▼, say - used to be lost, and
every one after it, until `LEFT` returned to the input. It now brings focus back to the input
itself. That press is not typed: the IME only takes keys for a focused text field, and handing
the key to the box directly would go around the IME and whatever mode it is in.

The transcript is **never a focus target**. It is read rather than navigated, so the keypad
cannot land on it and it never draws a highlight; scrolling belongs to the ▲/▼ buttons
alone. That also means the sidebar's actions are a single press up from the input.

## Why keypad handling uses dispatchKeyEvent, not onKeyDown

Both activities handle keys in `dispatchKeyEvent`. This was a real bug found by testing
on the device: `onKeyDown` never fired for the keys that matter.

- `Button` **consumes** `ENTER`/`DPAD_CENTER` to perform its click.
- The view hierarchy **consumes** D-pad presses while moving focus.

Those events therefore never reach `Activity.onKeyDown`. `dispatchKeyEvent` runs before
view dispatch and sees every key. Keep this in mind for anything keypad-related.

## The Settings menu

The gear in the sidebar opens this, and so does the `MENU` key where the hardware has one - once
per press, since a held key repeats and each repeat used to stack another copy of the screen. It
is three rows: **Import config…**, **API settings** and **About**.

It used to be a `PopupMenu` anchored to the gear. A popup is the conventional answer and was
the wrong one here twice over: a popup cannot be driven by focus the way everything else in
this app is, and it put the config import - the whole point of the app on a keypad - second in
an overflow. As a screen the rows are ordinary focusable views, so the framework's focus search
walks them with no key handling at all, and Up from the first row reaches the header's Back.

## The API settings screen

| Field | Default |
| --- | --- |
| API key | empty - the config import is the usual way to set it |
| Base URL | `https://api.deepseek.com` |
| Model | `deepseek-flash` |
| System prompt | short-reply prompt tuned for a 320dp screen |

`Test connection` calls `GET /models` - it validates the key, lists the models the key
can use, and is the quickest way to confirm networking. It is triggered by the SEND key.
The button stays enabled while a test runs, and a second press is ignored: disabling the
focused button would hand focus to the header's Back, and the next Center would leave the
screen.

The whole form fits without scrolling, which on this device is not a preference: once
something is below the fold there is no finger to scroll it with, and nothing on a form is
reachable by focus alone. It did not fit at first - the form came to about 557dp against the
511dp under the header, and Save hung off the bottom. The paragraph that used to open the
screen went first: it said the SEND key tests the connection and that changes are saved on
leaving, which told the user nothing they could not find out by pressing that key, and it cost
37dp of a form that did not fit. The captions sit at 12dp and 5dp, and all four fields are
still 44dp tall.

The test result is the one thing that cannot be made to fit, since its length is whatever the
server sends. It scrolls itself into view when it appears - by the smallest amount that
uncovers it, or to its own first line if the list of models is taller than the screen, since
the answer is at the top of it. It stays a plain `TextView` rather than something focusable:
a result line you can focus is a form field in everything but intent.

Leaving is the Back button in the header, and there is nothing to lose by pressing it:
`onPause` saves the fields, so Back, Save and the system Back all do the same thing.

The arrows had to be claimed for the screen as well, and `ApiSettingsActivity.dispatchKeyEvent`
is where. An `EditText` holds the arrow keys for as long as it can, and these fields swallow
Up *and* Down even at the end of a single line - so Down never left the first field, and
nothing below it could be reached with the keypad at all. Both keys now go to the focus
search instead, but only when the caret is on the first or last line of the field, so the
arrows still move the caret around inside the wrapped system prompt and holding one walks out
of it. The buttons are left to the framework, which handles them correctly by itself.

This screen is the manual route; anything it can set can also be set by
[importing a file](#configuring-by-file), which is usually the kinder way on this keypad.

## The About screen

Reached from the Settings menu, and shaped like the other submenus:
the same header with a Back button and a title, then the app's name, its version, and two
short paragraphs about what it is. It is not in the sidebar because it is not something you
reach for while chatting, and the sidebar has no room for another glyph.

The version comes from `BuildConfig.VERSION_NAME` - which is why `buildConfig` is switched on
in `build.gradle.kts` - rather than from a string, so the one line on that screen that could
go stale will not. Nothing there can be configured, which is also why Back is the only thing
on it that takes focus: the button asks for it on the way in, and Center leaves.

## Entering the API key without typing it

A DeepSeek key is long and mixed-case, which is miserable on a numeric keypad. The
simplest route is the config import above. The alternative writes straight into the
app's private storage, which keeps the key out of the shared `/sdcard` area (debug
builds are debuggable, so `run-as` works):

```powershell
adb shell am force-stop com.kaiwa.chat.debug
$key = (Get-Content .\key.txt -Raw).Trim()
$xml = "<?xml version='1.0' encoding='utf-8' standalone='yes' ?>" + "`n" +
       "<map>" + "`n" + "    <string name=`"api_key`">$key</string>" + "`n" + "</map>" + "`n"
$xml | adb shell "run-as com.kaiwa.chat.debug sh -c 'mkdir -p shared_prefs; cat > shared_prefs/kaiwa.xml'"
adb shell am start -n com.kaiwa.chat.debug/com.kaiwa.chat.MainActivity
```

Force-stop first, or the running app overwrites the file with its in-memory copy.

## Toolchain

| Tool | Version | Why |
| --- | --- | --- |
| Gradle | 9.7.1 | Gradle 8.x cannot parse the bundled JDK 25 |
| AGP | 9.4.0 | Matches Android Studio 2026.1.4.7 |
| Kotlin | via AGP | AGP 9 built-in Kotlin; do **not** apply `org.jetbrains.kotlin.android` |
| compileSdk | 37 | Current AndroidX requires 37+ |
| minSdk | 27 | The device's API level |
| build-tools | 37.0.0 | |

## The signing key is in this repository

Two files here are secrets, and they are committed deliberately:

| File | What it is |
| --- | --- |
| `kaiwa-release.jks` | The release signing key. PKCS12, RSA 2048, valid until 2056. |
| `keystore.properties` | Its password, plus the alias `kaiwa`. |

The reason is that this key **cannot be regenerated**. Losing it does not mean making a new
one - it means the Kaiwa already installed on the phone can never be updated again, because
Android refuses an update signed with a different key. The alternative was a single file
sitting on one machine, which is exactly the kind of thing that gets lost. So the repository
doubles as the backup.

That has consequences worth being blunt about:

- **This repository is a secret.** If it is ever made public, or forked somewhere public,
  the key goes with it.
- **Anyone holding these two files can sign an APK that Android will accept as an update to
  the installed Kaiwa.** That is what a signing key is for; there is no trick to it.
- **The key cannot be revoked.** Rotating it means a new package name and a reinstall, and
  the old key remains valid for anyone who has it.
- **Deleting the files later does not undo this.** They stay in the history, and the history
  is already on the remote.

`.gitattributes` marks both `binary`, so git never diffs, merges or normalises a keystore,
and `export-ignore`, so they are left out of `git archive` and GitHub's source downloads -
the key travels with the repository, but not with a zip of it.

If the key ever does leak, the only honest fix is a new package name. Nothing here pretends
otherwise.

## Repository layout

```
Kaiwa/
├── build.gradle.kts               # AGP 9.4.0 only
├── gradle/wrapper/                # Gradle 9.7.1
├── dev.ps1                        # build + install + launch, on emulator or phone
├── config.example.json            # every setting, chat and voice
├── kaiwa-release.jks              # the release signing key, committed on purpose
├── keystore.properties            # its password; see the signing-key section above
└── app/src/main/
    ├── AndroidManifest.xml        # INTERNET + RECORD_AUDIO; no required hardware
    ├── java/com/kaiwa/chat/
    │   ├── MainActivity.kt        # chat screen; SEND key, focus handling, voice
    │   ├── WelcomeActivity.kt     # first run only; import a config, or open the API form
    │   ├── ChatListActivity.kt    # switch, create, delete chats
    │   ├── SettingsActivity.kt    # the ⚙ menu: import config, API settings, about
    │   ├── ApiSettingsActivity.kt # key, base URL, model, system prompt; SEND key = Test
    │   ├── AboutActivity.kt       # what this is and which build
    │   ├── SystemBars.kt          # keeps every screen clear of the status and nav bars
    │   ├── KeypadActivity.kt      # every screen's base: the SEND key never reaches the dialer
    │   ├── ConfigImporter.kt      # validates and applies the imported config
    │   ├── ApiClient.kt           # chat + transcription; HttpURLConnection + org.json
    │   ├── VoiceRecorder.kt       # MediaRecorder -> AAC in MPEG-4, for voice input
    │   ├── Tool.kt                # what a tool is, and the list of the ones that exist
    │   ├── OpenMeteo.kt           # weather and air quality, both against Open-Meteo
    │   ├── Wikipedia.kt           # article summaries, keyless like the rest
    │   ├── ChatStore.kt           # chats/index.json plus one file per chat
    │   ├── ChatAdapter.kt         # BaseAdapter over the transcript
    │   ├── ChatListAdapter.kt     # BaseAdapter over the chat list
    │   ├── Message.kt
    │   └── Prefs.kt
    └── res/
        ├── layout/{activity_main,activity_welcome,activity_chat_list,
        │           activity_settings,activity_api_settings,activity_about,
        │           item_message,item_chat}.xml
        ├── drawable/              # chips, the message box, rows and bubbles, and the
        │                          # launcher icon: the same blue, with a white bubble
        ├── color/                 # glyph state lists, so blue focus flips the ink
        └── values/{strings,colors,themes,dimens}.xml
```
