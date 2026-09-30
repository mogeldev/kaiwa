# Kaiwa

A **keypad-first** AI chat app for the **KYOCERA NP902KC**, a Japanese Android 8.1 flip phone
with **no touchscreen**. It talks to any **OpenAI-compatible** API - the default is
**DeepSeek** - and is built around that handset: 320dp of width, a numeric keypad, no touch,
917 MB of RAM. It runs on current Android as well.

## Features

- **Chats** - as many as you like, each named after its first message, deleted from its own
  row in the list, and started with one press on **+**.
- **The SEND key sends**, as does `ENTER` in the message box. Everywhere else SEND does
  nothing, rather than falling through to the phone's dialer.
- **Voice input** - 🎤 records, a speech-to-text service transcribes, and the words are sent
  at once: self-hosted ([faster-whisper-setup](https://github.com/mogeldev/faster-whisper-setup))
  or a hosted OpenAI-style service. See [Voice input](#voice-input).
- **Tools** - the model can ask the app for the weather, air quality and pollen, or a
  Wikipedia summary; keyless and opt-in. See [Tools](#tools).
- **Date and time** go with every request, so "today" and "tonight" mean something.
- **Time on every bubble, cost on every reply** - `07:52 · 586↑2↓`: tokens in and out,
  summed over tool rounds.
- **Set up by file** - a JSON config imported through the system file picker, so a
  35-character key never has to be typed. A first-run screen offers exactly that.
- **Any OpenAI-compatible API** - DeepSeek, OpenAI, Azure OpenAI, OpenRouter, a local Ollama
  or LM Studio.
- **Whole replies, no streaming** - a partial repaint on a Snapdragon 210 is worse than a
  pause.
- **Small and plain** - `HttpURLConnection` and `org.json` instead of libraries, no native
  code, no storage permission, an APK under 3 MB.

## The screen

```
┌────────────────────────────────┬────┐
│               ╭──────────────╮ │    │
│               │ your message │ │    │
│               ╰──────────────╯ │ +  │
│ ╭───────────╮                  │ 💬 │
│ │ the reply │                  │ ⚙  │
│ ╰───────────╯                  │ ▲  │
│                                │ ▼  │
│                                │ 🎤 │
├────────────────────────────────┤    │
│ [ Type a message… ]            │ ▶  │
└────────────────────────────────┴────┘
```

The sidebar holds every action: **+** new chat, **💬** chat list, **⚙** Settings (config
import, API form, About), **▲/▼** scroll, **🎤** record (**■** while recording), **▶** send.

- Your messages sit on the right in blue, replies on the left in grey; no speaker labels.
- Blue means only two things: your own messages, and where the D-pad is. Every control is a
  grey chip that turns blue when focused, and dialog buttons follow the same rule.
- The transcript never takes focus. ▲/▼ scroll it, and a new message pulls it to the end.
- There are no action bars: their items cannot take focus on a screen the platform considers
  touch-capable, so every screen draws its own header - ◀ Back and a title - from plain views.
- On Android 15, which enforces edge-to-edge, `SystemBars` pads each screen by the status bar,
  navigation bar and keyboard insets. On the handset those insets are zero.

## Keypad

| Where | Key | Does |
| --- | --- | --- |
| chat screen | SEND | sends; while recording, stops and transcribes |
| message box | `ENTER`, centre | sends |
| message box | `UP` | goes to **+** |
| message box | `DOWN` | goes to ▶ - or ■ while recording, ▼ while a reply or transcript is on its way |
| message box | `LEFT`, `RIGHT` | move the caret |
| sidebar | `0`-`9`, `*`, `#` | back to the message box; that press itself is not typed |
| chat screen | `MENU`, where the handset has one | opens Settings, once per press |
| chat list | `UP`, `DOWN` | row to row |
| chat list | `RIGHT`, `LEFT` | into and out of the row's Delete |
| API form | `UP`, `DOWN` | leave a field from its first or last line |
| API form | SEND | Test connection |
| any other screen or dialog | SEND | nothing |

Why it works this way:

- Keys are handled in `dispatchKeyEvent`, not `onKeyDown`: a `Button` consumes `ENTER`/centre
  for its click and focus movement consumes the D-pad, so `onKeyDown` never sees either.
- A focused `EditText` keeps `UP`/`DOWN` for its caret, so the moves out of the message box and
  out of the API form's fields are made explicitly.
- `DOWN` falls back from ▶ because Send is disabled while busy, and a disabled button cannot
  take focus.
- A typing key in the sidebar only brings focus back: the IME (TT9 on the handset) takes keys
  only for a focused text field, and handing the key to the box directly would bypass the IME
  and its input mode.
- SEND is `KEYCODE_CALL`, which opens the dialer when nothing consumes it. `KeypadActivity`,
  the base of every screen, and the app's own dialogs therefore swallow it.

## Requirements

| | |
| --- | --- |
| JDK | 17 or newer; only exercised with Android Studio's bundled JBR |
| Android SDK | `compileSdk 37`, `build-tools 37.0.0` |
| Gradle | nothing to install - `gradlew` pins 9.7.1 |
| Target | the NP902KC, or an x86_64 emulator |
| API key | from any OpenAI-compatible provider, or none for a local server |
| Voice input | optional - a speech-to-text endpoint |

## Build and install

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"

.\gradlew.bat :app:assembleDebug
adb install -r app\build\outputs\apk\debug\app-debug.apk
adb shell am start -n com.kaiwa.chat.debug/com.kaiwa.chat.MainActivity
```

- On install the handset asks whether to lift its data restriction for the app: answer
  **Yes** - see [Handset quirks](#handset-quirks).
- With several devices attached, plain `adb` fails with "more than one device"; name one with
  `-s`. `dev.ps1` builds, installs and launches, always with a named target:
  `.\dev.ps1` for `emulator-5554`, `.\dev.ps1 -Serial <serial>` for the phone.

### Release builds

```powershell
.\gradlew.bat :app:assembleRelease
adb install -r app\build\outputs\apk\release\app-release.apk
```

- Signed with the committed `kaiwa-release.jks` - see
  [The signing key](#the-signing-key-is-in-this-repository). Without `keystore.properties`
  the APK simply comes out unsigned.
- The release package is `com.kaiwa.chat`, the debug one `com.kaiwa.chat.debug`: they install
  side by side, with separate chats and settings.
- Nothing is minified, so the dex stays readable and stack traces need no mapping file.

### Emulators

The APK has no native code, so an x86_64 emulator runs it directly.

| AVD | Image | Screen | Checks |
| --- | --- | --- | --- |
| `kaiwa` | `system-images;android-27;default;x86_64` | `480x854` at `240dpi` - the handset's 320x569dp | behaviour on the handset |
| `kaiwa35` | `system-images;android-35;default;x86_64` | `1080x2400` at `420dpi`, `hw.mainKeys=no` | edge-to-edge on Android 15 |

`kaiwa` needs two `config.ini` entries on top of the Nexus One profile: `hw.keyboard=yes`, or
the host keyboard never reaches the guest, and `show_ime_with_hard_keyboard=0`, or an on-screen
keyboard covers half the screen. The emulator's `qwerty.kl` then maps the arrows to the D-pad,
scancode 232 to the centre key and 231 to `CALL`, the SEND key; `ENTER` is the centre key and
`Esc` is Back.

```powershell
& "$env:LOCALAPPDATA\Android\Sdk\emulator\emulator.exe" -avd kaiwa -gpu auto
adb shell input keyevent KEYCODE_MENU    # opens Settings
adb shell run-as com.kaiwa.chat.debug am start --user 0 -n com.kaiwa.chat.debug/com.kaiwa.chat.ChatListActivity
```

No emulator reproduces the Kyocera data restriction, TT9 or the missing touchscreen - check
those on the handset.

## First run

While nothing is configured, `MainActivity` hands over to `WelcomeActivity`: a greeting and two
buttons, **Import config file…** and **Enter settings manually**. The first is the same import
as **⚙ → Import config…**; the second goes straight to the API form.

- Configured means a key is set, or the chat endpoint is a local `http://` server that
  `allowCleartext` permits.
- The screen moves on to the chat once that holds: when the import report is closed, with OK
  or Back; on returning from the API form with a key; or when it is recreated after setup was
  finished (process death, a configuration change).
- An import that works but leaves no key - one that only names a model - says so under the
  buttons.
- It is not a launcher activity and not exported; `MainActivity` stays the entry point.

## Configuration file

Every setting, chat and voice, can come from one JSON file. `config.example.json` spells out
every field and doubles as the schema reference.

### Importing

1. Edit the file on the PC and copy it to the phone:
   `adb push config.json /sdcard/Download/config.json`
2. Choose **⚙ → Import config…** (or the welcome screen's first button) and pick the file in
   the system picker; `Download` is four presses down.
3. A report shows the model, server, key (set or not), voice endpoint, tools and every field
   that was applied.

- Nothing is imported automatically, and there is no re-import shortcut: the picker remembers
  the folder, not the file.
- The picker (Storage Access Framework) grants access to the one file picked; the app has no
  storage permission. Every MIME type is accepted, so a `.txt` or extension-less file stays
  selectable. Files over 256 KB are refused.
- The file is read off the main thread, so a cloud drive that first has to fetch it cannot
  freeze the screen; the report appears once it is done.
- The file's API key now sits wherever you put it - delete the file from the phone afterwards.
- Import and the API form write the same settings, and the later change wins. Importing never
  touches the chats.
- A request already on its way is not affected: each one works from a copy of the settings
  taken when it started, so an import halfway through cannot pair a new key with the old
  server.

### Rules

- **Partial files are fine.** Absent fields keep their current value, so
  `{"model": "deepseek-v4-pro"}` is a complete config.
- **`null` restores the default**: `"temperature": null` clears it, `"model": null` gives back
  `deepseek-flash`. The exception is a scheme - `auth.scheme` and a voice block's `scheme` -
  where `null` means no scheme, a bare key.
- **Whole numbers are whole.** `version` and the timeouts take `90` or `"90"`, and reject
  `1.9`, `true` or `"v2"`.
- **All or nothing.** A file with one invalid value changes nothing.
- **Unknown fields are ignored**, so a config written for a later build still imports.
- **`http://` needs `"allowCleartext": true`**, in any spelling - `HTTP://` included.

### Fields

| Field | Default | Notes |
| --- | --- | --- |
| `version` | `1` | Anything else is rejected |
| `baseUrl` | `https://api.deepseek.com` | Must start with `http://` or `https://` |
| `model` | `deepseek-flash` | Cannot be blank; retired DeepSeek names are replaced - see [Configs from 1.1](#configs-from-11) |
| `apiKey` | `""` | Blank only for an `http://` endpoint with `allowCleartext` |
| `systemPrompt` | a short-reply prompt | Date and time are appended; `""` sends no system message and the date goes with the question; `null` restores the built-in prompt |
| `auth.header` | `Authorization` | Azure wants `api-key`; `null` restores the default |
| `auth.scheme` | `Bearer` | `""` or `null` sends a bare key, as Azure wants |
| `headers` | `{}` | Extra request headers, e.g. OpenRouter's `HTTP-Referer`; a `null` value is left out |
| `query` | `{}` | Extra URL parameters, e.g. Azure's `api-version`; a `null` value is left out |
| `body` | `{}` | Extra request fields, merged last so they win |
| `chatPath` | `/chat/completions` | May be an absolute URL |
| `modelsPath` | `/models` | Used by Test connection |
| `temperature` | unset | 0-2; left out of the request while unset; ignored by DeepSeek while thinking |
| `maxTokens` | unset | 1-200000, sent as `max_tokens`; with DeepSeek's thinking keep it generous - see [Tools](#tools) |
| `timeoutSeconds` | `90` | 5-600; raise it for a slow local model |
| `allowCleartext` | `false` | Required for any `http://` endpoint |
| `tools` | `[]` | Tool names - see [Tools](#tools) |
| `transcribeUse`, `transcribe`, `transcribeCloud` | | Voice input - see [Voice input](#voice-input) |

### Configs from 1.1

A config file or the stored settings from Kaiwa 1.1 need nothing done to them: the format is
still version 1, and every field added since is optional. The one 1.1 value that no longer
works is the model - DeepSeek retired `deepseek-chat` and `deepseek-reasoner` on 2026-07-24.
With `api.deepseek.com` as the server, Kaiwa replaces both itself: the model becomes
`deepseek-flash` with thinking on - `"thinking": {"type": "enabled"}` goes into `body` - and
`maxTokens` becomes `65536`, since 1.1's `1024` leaves no room to think. A `thinking` already
in `body` is the config's own choice; then only the model name changes.

That happens on import, where the report names the model it replaced, and to the settings a
1.1 install stored, the first time the updated app reads them.

### Examples

Partial files for other providers; anything absent keeps its current value.

**Local Ollama or LM Studio** - plain `http://`, no key, a longer timeout:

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

**Azure OpenAI** - the key in its own header without a scheme, the API version in the query:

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

**OpenRouter** - attribution headers:

```json
{
  "version": 1,
  "baseUrl": "https://openrouter.ai/api/v1",
  "model": "anthropic/claude-sonnet-4",
  "apiKey": "sk-or-...",
  "headers": { "HTTP-Referer": "https://example.com", "X-Title": "Kaiwa" }
}
```

### Cleartext, redirects and errors

- **`allowCleartext`** - the network security config is compiled into the APK, but which
  endpoints are allowed is decided by the imported file. So the manifest permits cleartext and
  `ApiClient` is the real gate: an `http://` URL without the flag is refused at request time.
  The import checks it too, once, on every endpoint a request would actually use - chat,
  models and both voice endpoints, stored values and absolute paths included - so a file cannot
  switch the flag off and leave a plain `http://` endpoint behind.
- **Redirects are reported, not followed.** A `3xx` ends as an error naming its target
  (without the query string, which can carry a token); put that address in the config.
  Following one turned a POST into a GET and sent a key in `api-key` or `X-API-Key` on to the
  new host - only `Authorization` is stripped.
- **Errors show the server's reason**, wherever it puts it - `error.message`, `error` as plain
  text, `message`, `detail` or `response` - plus a hint for 401, 402, 403, 404, 413, 429 and
  5xx. A 2xx that is not a chat reply becomes an error row too, never an "answer" saved to the
  chat.

## Chats

- **Switch** with 💬 and a row, **create** with +, **delete** with the row's own Delete and a
  confirmation. Deleting the last chat leaves a fresh empty one.
- **Names** come from the first user message, cut to 38 characters (never inside an emoji);
  until then a chat is "New chat".
- **40 messages per chat** (`ChatStore.MAX_MESSAGES`), questions and answers together. Older
  ones are dropped when the chat is saved, and only those 40 go to the model - a long topic
  belongs in a new chat.
- **What is sent**: the system prompt with the date and time, and the history without error
  rows. For strict chat templates (Gemma or Mistral on LM Studio, llama.cpp, vLLM),
  consecutive turns of one role are joined and a leading reply is dropped.
- **Replies find their chat.** A reply or transcript that arrives after you switched chats
  lands in the chat that asked; an error for a chat that is not on screen shows as a toast. One
  for a deleted chat is dropped.
- **One question at a time per chat.** While a chat's reply is on its way - however it was
  asked, a transcript for a chat that was not open included - the chat takes nothing new, and
  reopening it shows **Thinking…** (or **Transcribing…**) again. Other chats stay free to use.
- **Storage**: `filesDir/chats/index.json` (id, title, last update) plus one `<id>.json` per
  chat (role, content, time, tokens, reasoning). Every file is replaced in one step through
  `AtomicFile`, and a missing or unreadable index is rebuilt from the chat files. The index is
  read once and then kept in memory, and each save writes it once. The single-chat
  `conversation.json` of old builds is folded into the first chat and kept as
  `conversation.json.migrated`.
- Settings live in `shared_prefs/kaiwa.xml`. Both are private to the app; `allowBackup` is on,
  so a device backup can include them, API keys and all.

## Tools

With `"tools": [...]`, the chat request declares those tools. A reply of `tool_calls` makes
`ApiClient` run them and ask again with the results.

| Tool | Source | Answers with |
| --- | --- | --- |
| `weather` | Open-Meteo | now, three days ahead, sunrise and sunset, UV |
| `air_quality` | Open-Meteo air quality | European AQI, PM2.5, PM10, pollen |
| `wikipedia` | Wikipedia in the phone's language | the opening section of the best match |

```
question  ->  POST /chat/completions       tools: [weather]
          ->  tool_calls: weather("München")
          ->  Open-Meteo geocoding + forecast
          ->  POST /chat/completions       question + result
          ->  the answer, in the question's language
```

- **No keys**: Open-Meteo (free for non-commercial use) and Wikipedia are public.
- **Opt-in**: `tools` is empty by default, because a provider without tool calling may reject
  a request that carries them. Unknown names are rejected at import, and a call to a tool the
  config did not enable is answered "no such tool" - nothing runs.
- **Read-only**: a tool result is untrusted text and the model chooses what to call, so no tool
  writes, sends or deletes.
- **Capped**: every tool answer is cut to 2000 characters.
- **Three rounds**: after that the request sets `"tool_choice": "none"`, so the model answers
  with what it has. A server that ignores it ends the turn with an error that still shows the
  tokens spent.
- **Not saved**: only the question and the final answer, with its reasoning, reach the chat.
- **Failures are text**: an unknown place or an unreachable service is reported to the model,
  which says so in its reply.
- **The geocoder matches names**: `München` and `Munich` find the city, `Muenchen` a village in
  Austria.

**Date and time** are appended to the system message on every request, or to the question when
the system prompt is blank. The first line of every request therefore changes each minute, so
providers' prompt caching never applies - the price of "heute Abend" being answerable.

**DeepSeek thinking**: `deepseek-flash` thinks before it answers, and `config.example.json`
says so outright with `"body": {"thinking": {"type": "enabled"}}`; `"disabled"` switches it off
for faster, cheaper replies. Three things come with it:

- The reasoning is generated tokens too - DeepSeek's own `max_tokens` default is 64K with
  thinking against 8K without - so the example sets `"maxTokens": 65536`. A small limit cuts
  the answer off, or leaves it empty.
- `temperature` has no effect while thinking; DeepSeek ignores it without an error.
- With tools, DeepSeek requires every earlier reply's `reasoning_content` back, or answers
  HTTP 400. Kaiwa stores it with each reply (never shown) and sends it only in requests that
  carry tools.

Thinking also takes time: raise `timeoutSeconds` if hard questions run out of it.

## Voice input

```
🎤  ->  record  ->  ■ or SEND  ->  transcribe  ->  sent as your message
```

- One button starts and stops (**■**); the box reads `Recording… press ■ to stop.` A recording
  stops itself after five minutes, and leaving the screen discards it.
- The first press asks for `RECORD_AUDIO`; the D-pad drives that dialog.
- A **Transcribing…** row shows while the service works. Silence gives
  `No speech was recognised` and sends nothing.
- There is no review step: on a keypad, saying a sentence again beats editing it.
- The words go to the chat that recorded them, wait for a reply still on its way, and bypass
  the message box - a draft there is kept, and nothing is cut to its 4000 characters.

### Endpoints

Two endpoints can be stored side by side; `transcribeUse` picks the one the mic sends to.

| `transcribeUse` | Block | For |
| --- | --- | --- |
| `selfhosted` (default) | `transcribe` | [faster-whisper-setup](https://github.com/mogeldev/faster-whisper-setup) |
| `cloud` | `transcribeCloud` | a hosted service in OpenAI's shape: OpenAI, Groq, Mistral |

Both blocks keep their own settings and key, so `{"transcribeUse": "cloud"}` alone is a
complete config that switches. With `cloud`, recordings go to that provider instead of your own
server.

| Field | `transcribe` | `transcribeCloud` | Notes |
| --- | --- | --- | --- |
| `baseUrl` | unset | unset | Blank switches the endpoint off, and the mic says so |
| `apiKey` | `""` | `""` | Optional - a box on the LAN usually has none |
| `path` | `/v2/transcribe` | `/audio/transcriptions` | May be an absolute URL |
| `header` | `X-API-Key` | `Authorization` | `""` sends no key header |
| `scheme` | `""` | `Bearer` | `""` or `null` sends a bare key |
| `field` | `audio` | `file` | The multipart field the recording is sent in |
| `form` | `{}` | `{}` | Extra form fields sent ahead of the file |
| `timeoutSeconds` | `300` | `120` | 5-1800 |

The self-hosted shape is a `multipart/form-data` POST with the key in `X-API-Key`, answered by
`{"status":"ok","response":"…"}`. Hosted services answer `{"text":"…"}` and refuse a request
without a `model`, which goes into `form`:

| Provider | `baseUrl` | `form` |
| --- | --- | --- |
| OpenAI | `https://api.openai.com/v1` | `{"model": "gpt-4o-mini-transcribe"}` - or `gpt-4o-transcribe`, `whisper-1` |
| Groq | `https://api.groq.com/openai/v1` | `{"model": "whisper-large-v3-turbo"}` |
| Mistral | `https://api.mistral.ai/v1` | `{"model": "voxtral-mini-latest"}` |

- `form` takes plain values only - text, numbers, true/false - and leaves out a `null` one.
  `"language": "de"` helps accuracy and speed. Leave `response_format` alone: the app reads the
  default JSON reply.
- Services with a protocol of their own - Deepgram, Google, AssemblyAI - are not supported.
- The same rules as the rest of the file apply: a field's `null` restores its default, and
  `"transcribe": null` or `"transcribeCloud": null` resets the whole block, which switches it
  off.
- The chat's `headers` and `query` are never sent to a transcription endpoint.
- The timeouts are not the chat's on purpose. A CPU box spends about 23 seconds before it looks
  at the audio, then about 0.4 seconds per second of speech, and it serialises requests;
  a hosted service answers in seconds.

### Audio format

AAC-LC in MPEG-4 (`.m4a`), 16 kHz mono, 32 kbps: five minutes stay under 1.5 MB, well inside
the 25 MB that the faster-whisper-setup proxy, OpenAI and Groq accept, and all of them decode
m4a. Opus would be better, but API 27 has an Opus decoder and no encoder (that arrived in
API 29), and bundling one would mean native code; FLAC is far too large for speech, and AMR-WB
sounds poor. Recordings go to the app's cache and are deleted once uploaded.

## Settings, API form, About

**Settings** (⚙, or `MENU`) has three rows: **Import config…**, **API settings** and
**About**. It is a screen rather than a popup menu, because a popup cannot be driven by focus.

**API settings** - the manual route; the config import is usually kinder on a keypad:

| Field | Default |
| --- | --- |
| API key | empty |
| Base URL | `https://api.deepseek.com` |
| Model | `deepseek-flash` |
| System prompt | a short-reply prompt for a 320dp screen |

- **Test connection**, or SEND, calls `GET /models`: it checks the key, lists the models, and
  on the handset triggers the network consent dialog. It needs a key only where chatting does.
  The button stays enabled during a test - disabling it would throw focus to Back.
- Nothing is saved automatically: only **Save** stores the form, and Back or the system Back
  leave the settings as they were. Test connection tries what is typed without saving it. With
  a Base URL that is not an `http://` or `https://` address, Save stores nothing and the status
  line says so.
- The form fits the screen without scrolling, since there is no finger to scroll with; only
  the test result scrolls itself into view.

**About** shows the name, the version - read from `BuildConfig.VERSION_NAME`, so it cannot go
stale - and a short description. Back is its only control.

## The handset

| Property | Value |
| --- | --- |
| Model | KYOCERA NP902KC (`902KC`) |
| Android | 8.1 Oreo, **API 27** |
| CPU | Quad Cortex-A7 (Qualcomm msm8909 / Snapdragon 210) |
| ABI | **armeabi-v7a only** (32-bit) |
| RAM | **917 MB** |
| Screen | 480x854 @ 240dpi = **320dp x 569dp** |
| Touchscreen | **none** - `android.hardware.touchscreen` is absent |
| Pointer | `keyptr`: absolute pointer + `BTN_TOUCH` (`INPUT_PROP_POINTER`) |
| Keypad | 0-9, `*`, D-pad, ENTER, SEND, CLEAR, F1-F7 |
| Launcher | `jp.kyocera.afphome` |
| Free /data | about 2.8 GB |

The manifest marks the touchscreen and the microphone as not required: without the first, the
APK can be refused on touch-less hardware, and without a microphone the app still installs and
the mic says what is missing.

### Handset quirks

- **Per-app data restriction** (`jp.kyocera.restrictdata`). On every install
  `NfpAppInstallReceiver` asks "Data communication of this app is restricted. Do you want to
  remove the restriction?" Answer **Yes**. Otherwise every connection fails instantly
  ("Connection refused", `UnknownHostException`) while the system still reports the network as
  `VALIDATED`. The answer survives `pm clear`; a fresh install asks again. It is unrelated to
  SoftBank's Sagi Wall (`jp.co.bbss.android.security.sagiwall_softbank_nfp`), which is also
  installed.
- **Virtual cursor.** When it is on, the D-pad moves an on-screen pointer instead of focus,
  which looks like a frozen app. Switch it off.
- **TT9.** Text is typed through the TT9 IME, which receives keys only while a text field has
  focus - see [Keypad](#keypad).

## Entering the API key without typing it

The config import is the easy way. A debug build can also have the key written straight into
its private settings, keeping it off the shared storage:

```powershell
adb shell am force-stop com.kaiwa.chat.debug
$key = (Get-Content .\key.txt -Raw).Trim()
$xml = "<?xml version='1.0' encoding='utf-8' standalone='yes' ?>" + "`n" +
       "<map>" + "`n" + "    <string name=`"api_key`">$key</string>" + "`n" + "</map>" + "`n"
$xml | adb shell "run-as com.kaiwa.chat.debug sh -c 'mkdir -p shared_prefs; cat > shared_prefs/kaiwa.xml'"
adb shell am start -n com.kaiwa.chat.debug/com.kaiwa.chat.MainActivity
```

Force-stop first, or the running app overwrites the file from memory. The file replaces all
stored settings, so do this before anything else is configured.

## Toolchain

| Tool | Version | Why |
| --- | --- | --- |
| Gradle | 9.7.1 | Gradle 8.x cannot parse the bundled JDK 25 |
| AGP | 9.4.0 | Matches Android Studio 2026.1.4.7 |
| Kotlin | via AGP | AGP 9's built-in Kotlin; do **not** apply `org.jetbrains.kotlin.android` |
| compileSdk | 37 | Current AndroidX requires 37+ |
| targetSdk | 36 | |
| minSdk | 27 | The handset's API level |
| build-tools | 37.0.0 | |

## The signing key is in this repository

`kaiwa-release.jks` (PKCS12, RSA 2048, valid until 2056) and `keystore.properties` (its
password and the alias `kaiwa`) are committed **on purpose**. The key cannot be regenerated,
and Android refuses an update signed with a different one - losing it would mean the installed
app can never be updated again. The repository is its backup. That has consequences:

- **This repository is a secret.** Made public, or forked somewhere public, the key goes with
  it.
- **Whoever holds both files can sign an update the phone accepts.**
- **The key cannot be revoked**, and deleting the files does not remove them from the history
  already on the remote. A leak can only be answered with a new package name.

`.gitattributes` marks both files `binary`, so git never diffs, merges or normalises them, and
`export-ignore`, so they stay out of `git archive` and GitHub's source downloads.

## Repository layout

```
Kaiwa/
├── build.gradle.kts               # AGP 9.4.0 only
├── gradle/wrapper/                # Gradle 9.7.1
├── dev.ps1                        # build + install + launch, on emulator or phone
├── config.example.json            # every setting, chat and voice
├── CLAUDE.md                      # context and working rules for Claude Code sessions
├── kaiwa-release.jks              # the release signing key, committed on purpose
├── keystore.properties            # its password
└── app/src/main/
    ├── AndroidManifest.xml        # INTERNET + RECORD_AUDIO; no required hardware
    ├── java/com/kaiwa/chat/
    │   ├── MainActivity.kt        # chat screen: SEND key, focus, voice, replies
    │   ├── WelcomeActivity.kt     # first run: import a config, or open the API form
    │   ├── ChatListActivity.kt    # switch, create, delete chats
    │   ├── SettingsActivity.kt    # the ⚙ menu: import config, API settings, About
    │   ├── ApiSettingsActivity.kt # key, base URL, model, system prompt; SEND = Test
    │   ├── AboutActivity.kt       # what this is, and which build
    │   ├── KeypadActivity.kt      # every screen's base: SEND never reaches the dialer
    │   ├── SystemBars.kt          # keeps every screen clear of the system bars
    │   ├── ConfigPicker.kt        # the file picker, the import off the main thread, the report
    │   ├── ConfigImporter.kt      # validates and applies an imported config
    │   ├── Prefs.kt               # every setting, both voice endpoints included
    │   ├── ApiClient.kt           # chat, models, transcription; HttpURLConnection + org.json
    │   ├── Http.kt                # the tools' GET, the User-Agent, a failed lookup in words
    │   ├── Urls.kt                # http:// or https://, blind to case
    │   ├── VoiceRecorder.kt       # MediaRecorder -> AAC in MPEG-4
    │   ├── Tool.kt                # what a tool is, and the ones that exist
    │   ├── OpenMeteo.kt           # weather and air quality
    │   ├── Wikipedia.kt           # article summaries
    │   ├── ChatStore.kt           # chats/index.json plus one file per chat
    │   ├── ChatAdapter.kt         # the transcript
    │   ├── ChatListAdapter.kt     # the chat list
    │   └── Message.kt
    └── res/
        ├── layout/                # one per screen, plus item_message and item_chat
        ├── drawable/              # chips, dialog buttons, message box, rows, bubbles, icon
        ├── color/                 # state lists: blue focus flips the ink to white
        └── values/                # strings, colors, themes, dimens
```
