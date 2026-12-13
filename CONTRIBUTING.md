# Contributing to Stagebook

**English** · [Português (Brasil)](CONTRIBUTING.pt-BR.md)

Kotlin, Jetpack Compose and an audio engine in C. `./gradlew assembleDebug` builds and `./gradlew testDebugUnitTest`
runs the tests (Java 21 and the Android NDK). Releases are published by GitHub Actions. Everyone here follows the
[Code of Conduct](CODE_OF_CONDUCT.md). Found a security problem? See the [security policy](SECURITY.md).

## Pull requests
Pull requests go to `main`. They pass these checks:
- **Check:** build, unit tests and lint, and the release notes (`tools/release_notes.py`).
- **Help:** a change people notice comes with the help in both languages, a changed screen with new screenshots
  (`tools/help_check.py`).
- **Privacy:** no session links, credentials or personal data (`tools/privacy-check.sh`).
- **Engine simulator** (only when the audio engine changes) and **MCP check** (only when `mcp/` changes).

Each commit that changes something people notice ends with `Release-Note: English sentence · Frase em português`,
short and in the musician's words; one nobody notices ends with `Release-Note: none`. When the help or the screenshots
don't need to change, say so on a line of its own: `Help: none` or `Screens: none`. When a later commit changes again
something an earlier one already described in the same pull request, it carries `Release-Note-Replaces: <commit>`, and
only its own sentence goes into the version. The Check lists every sentence of the pull request, to read them against
what it finally does.

## Hotfix
A bug in a published version that people can't wait for (an update that doesn't install, a crash on stage) doesn't wait
for the work on `dev`:
1. Branch `hotfix/<name>` from `main` (the last release) with only the fix and its test. Its commit carries a
   `Release-Note` that tells people what to do, if anything (it shows in the update window).
2. Open a pull request into `main`. The required check is **Check** (about 7 minutes); the simulator isn't required.
3. Merge it and run **Actions → Release** on `main` with "publish" ticked. The fix is out in about 10 minutes.
4. Bring `main` back into `dev`, where the same fix is committed too.

A published version with a bug that blocks people (for example, updating from the app) is deleted from Releases, tag
included, so nobody new downloads it, and a pinned issue in both languages explains who is affected and how to get out
of it. The next release counts its notes from the version before, so nobody misses a change.

## Engine simulator
`tools/engine-sim/run.sh` runs the audio engine on a Mac with a fake USB interface and compares its sound with the
version validated on a real mixer. It also tests drops, the clock plans, load and the edges of the sound (no click on
pause, play or after a seek; the end of the track). With no tracks given it makes its own out of noise (needs numpy and
soundfile). In Actions it runs on synthetic
tracks (real ones never go to the repository) and isn't a required check. When even the fourth open is judged noisy,
the runner is marked as too noisy and the four plan A tests show as skipped; the plan B tests run anywhere. It doesn't
replace the test on a real mixer.

## Notices on Telegram
The maintainer can get a Telegram message when a release or the MCP server is published or fails, when a check
fails on a pull request or on `main`, when the help site is down, on a security alert, and when someone else opens or comments on an issue, pull
request or discussion (plus a daily summary, only when there is news). GitHub doesn't start workflows on security
alerts, so those and the help site are checked by the scheduled runs, three times a day, not the moment they happen.
To set it up on a fork:
1. In Telegram, talk to `@BotFather`, send `/newbot` and copy the token. Send any message to the new bot.
2. Get your chat id (for example from `https://api.telegram.org/bot<token>/getUpdates`, in `message.chat.id`).
3. In the repository, Settings → Secrets and variables → Actions, add the secrets `TELEGRAM_BOT_TOKEN` and
   `TELEGRAM_CHAT_ID`. Optional: the secret `SECURITY_ALERTS_TOKEN` (a token that can read Dependabot alerts) and the
   variable `SITE_URL` (the help site to watch).

Without the secrets the workflow runs and skips. It never checks out or runs code from a pull request; titles and
texts are only data, sent as plain text.

## USB engine pacing
- **Plan A:** follow the interface's input clock (implicit feedback), so output and interface never drift apart.
- **Plan B:** pace the output from the monotonic clock when the input is missing or can't be trusted.
- **The choice is made at open, before any sound:** the output stays silent while the input is read for 8 windows of
  0.25 s (at most 3 s). A clock off by more than 0.3% on average, or readings so noisy that one second can be off by
  more than 0.6%, means plan B for as long as the stream stays open. A clock that is right but noisy keeps plan A,
  with a tolerance fitted to the device's noise.
- **Plan A is left only for a real failure:** 3 one-second windows more than 1% off, no answer from the input for
  0.3 s, or the input count and what was sent 100 ms apart. A stream that left plan A this way reads the input again
  every 60 s and goes back after 5 s of good time; a stream judged off at open stays on plan B.
- Output URBs carry 8 packets (1 ms), up to 32 in the queue. Input URBs start with 16 packets; if the check at open
  loses more than 3% of the packets, they go to 128 and the clock is checked again.
