# CLAUDE.md

Context for Claude Code when working on this repository. The README is the full
documentation of the app; this file holds what a session needs on top of it: how the
owner wants to work, how to build and check, where things stand, and what was decided.

## Working agreements

- **Ask before changing anything** that was not asked for - proposals first, code after a
  yes. Keep answers short and in German; code, comments, commits and release notes are in
  English.
- **Work on `main`.** No branches or pull requests: when the owner says "commit, push zu
  main und release", commit, push and release as below. Never commit, push or release
  without that go-ahead.
- **No git identity is configured** on the dev machine. Commits and tags pass the author
  per command - `git -c user.name="mogeldev" -c user.email="<the account's GitHub noreply
  address, as in git log>"` - and git config is never changed.
- **Clean history.** Split work into `fix:` / `feat:` / `refactor:` / `docs:` / `config:`
  commits, each of which compiles on its own; the version bump is a commit of its own,
  `release: X.Y, versionCode N`. Commit messages end with the `Co-Authored-By` line.
- **Never open or print `kaiwa-release.jks` or `keystore.properties`.** They are committed
  on purpose (see the README), and their contents stay unread.
- No personal data in code, docs or commits, and credentials only ever in config files, never
  in code.

## Two repositories

- **`mogeldev/kaiwa-dev`** (this one) is the development environment and **stays private**:
  the signing keystore and `keystore.properties` are committed in it, and its history keeps
  them for good. Never make it public, fork it publicly or push its history anywhere else.
- **`mogeldev/kaiwa`** is public: the plain source code, the released APKs and a user-facing
  README, under the MIT licence. It has its own history, never this one's, and leaves out
  `kaiwa-release.jks`, `keystore.properties`, `CLAUDE.md` and `dev.ps1`; its `.gitignore`
  keeps the signing files out, and its README is written for users, not for this machine.
- A release is copied over by hand, only when the owner asks: the source at the release tag
  as one commit, the same tag, and the same signed APK as a release.

## Build and check

On the dev machine (a Windows VM):

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
$env:ANDROID_HOME = "C:\Users\admin\AppData\Local\Android\Sdk"
& "$HOME\.gradle\wrapper\dists\gradle-9.6.0-bin\<hash>\gradle-9.6.0\bin\gradle.bat" --offline :app:assembleDebug :app:lintDebug
```

- The wrapper's Gradle 9.7.1 is not downloaded there; the cached 9.6.0 with `--offline`
  builds the project.
- **No emulator** can run on that VM (no nested virtualization), so nothing is tested beyond
  build, lint and APK checks until the owner tries it on the handset.
- **Line endings are CRLF** (`core.autocrlf=true`). Git Bash `sed -i` silently turns a file
  into LF: prefer the Edit tool, restore with `sed -i 's/\r*$/\r/'`, check with
  `tr -cd '\r' < file | wc -c` against `wc -l`.
- Lint reports only long-standing layout, manifest and build warnings (47 as of 1.8); a
  change should not add any.

## Releasing

1. Bump `versionCode` and `versionName` in `app/build.gradle.kts` and commit it.
2. `clean :app:assembleRelease`, then check the APK with build-tools 37.0.0: `aapt2 dump
   badging` for package and version, `apksigner verify --verbose` for a v2 signature and one
   signer, the certificate digest compared with the previous release's APK (compare hashes
   only, never print the certificate), and `git diff --name-only vPREV HEAD --
   kaiwa-release.jks keystore.properties` empty.
3. Push `main`, create the annotated tag `vX.Y` ("Kaiwa X.Y") with the same `-c` identity,
   push it.
4. `gh release create vX.Y kaiwa-X.Y.apk --title "Kaiwa X.Y" --notes-file ... --verify-tag
   --latest`. Notes follow the earlier releases: a one-line summary, "What changed" as bold
   lead-ins, "Install" with the full commit hash, and the line that it is built,
   lint-checked and signature-verified but not yet tried on the handset or an emulator.

## Where things stand

- **1.9 is tested on the NP902KC and works** (2026-09-30), and with it everything from 1.2
  on. Later releases are untested again until the owner reports back.
- The code review of 2026-09-28 is worked through as of **1.8**: every finding is fixed except
  two cleanup items the owner has put off for later - **D**, the header copied into four
  layouts and activities, and **F**, keypad focus solved two different ways (MainActivity by
  fixed targets, ApiSettingsActivity by caret line). Do not start either unasked; both touch
  keypad navigation and need a handset test afterwards.
- `android:allowBackup="true"` is intended and stays.

## Decisions worth knowing

- **Voice** has two endpoints kept side by side: `transcribe` (self-hosted,
  [faster-whisper-setup](https://github.com/mogeldev/faster-whisper-setup)) and
  `transcribeCloud` (OpenAI-style: OpenAI, Groq, Mistral), chosen by `transcribeUse`.
- **DeepSeek**: `deepseek-chat` and `deepseek-reasoner` were retired on 2026-07-24;
  `Prefs.upgradeRetiredModel` swaps them for `deepseek-flash` with thinking on and
  `maxTokens` 65536 - on import and in stored settings. Thinking is on by default in
  `config.example.json`, which also waits `timeoutSeconds` 180.
- **Config rules**: `null` restores a field's default (a scheme is the exception: no
  scheme); whole numbers are checked strictly; cleartext is checked once on the endpoints
  requests actually use (`Urls.resolve`); redirects are reported, never followed.
- **API settings** are saved only by Save, all fields or none; Back drops edits, and Test
  connection tries the typed values on a snapshot without saving them.
- **Requests** read a frozen copy of the settings (`Prefs.snapshot()`), and a chat takes one
  question at a time (`MainActivity.awaitingReply`).
- **No libraries**: `HttpURLConnection` and `org.json` only; the tools share `Http.kt`.
