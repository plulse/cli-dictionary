# CLI Dictionary

An offline Japanese and English dictionary in Kotlin, for the owner's Galaxy Z Flip7 (Android 17, One UI 9). The README says what it does. CLI Launcher (`plulse/cli-launcher`), CLI Desktop (`plulse/cli-desktop`), CLI Keyboard (`plulse/cli-keyboard`), CLI GIFs (`plulse/cli-gifs`) and CLI Touch (`plulse/cli-touch`) are its siblings, all built in one project, with separate threads for each app.

## The same in all six apps

CLI Launcher, CLI Desktop, CLI Keyboard, CLI Dictionary, CLI GIFs and CLI Touch carry this part word for word. Change it in `plulse/cli-launcher` first, then start a thread for each of the other five apps to copy it.

- **Pushing:** finished, tested commits go to `main` without asking. Push once per finished update, not after each step, and to one branch at a time, so that GitHub doesn't test the same code twice. Try things out on a separate branch. No pull requests unless asked, and never rewrite history or move a tag without asking.
- **Versions:** up 0.1 for features, 0.0.1 for fixes. Nothing else.
- **Testing:** GitHub tests every push that changes more than text. Each change is tested once: a release uses the pass that same code already has, on any branch, and only runs what is missing. Run the tests a change needs here before pushing, a new test alone before the rest, and look at pictures of any screen that changed. Slow tests that only matter to a release run before a release.
- **When a test fails on GitHub:** read the full log and any crash log before changing anything, and have the test print them if it doesn't. If the cause is still not clear, try several fixes at once on a separate branch, instead of one after another.
- **Virtual phone:** Android's emulator 37.3 crashes when an app is left, as Android saves a picture of it. It isn't the app's fault. So a phone test first makes a small helper app the phone's owner (`dpm set-device-owner`), which forbids those pictures with `setScreenCaptureDisabled`. `phone/pebble` and `install` in `phone/test.py` in `plulse/cli-launcher` show how. A phone test without that leaves the app last, after everything else is checked.
- **Releasing:** only when the owner says so, such as "release 1.15.0". Yes to a feature or a plan is not yes to a release. GitHub builds, signs, checks and publishes. Then download the published file, check its version, key and permissions, and only then say it can be installed.
- **After each release:** once it is checked, review it in the same reply: what was done, how it was done, how long each part took, what went wrong or was done twice, and what would make the next one quicker or better. Measure from the run times, commits and the thread's record, and say what is an estimate. Keep it to about a page, with at most three improvements, best first, and what each would save. Say so if there are none. Don't make them until the owner picks. If one would help the other apps, start a thread for each of them once it is picked.
- **Waiting:** wait to be told when a run is finished instead of checking again and again, because each check rereads the whole conversation. If nothing will tell you, set one check-in for just after the run should end. The usual times are under Building and testing, Tests or Releasing below.
- **Replies:** tag important claims 🟢 **[Certain]** with hard evidence, 🟡 **[Likely]** for a strong inference, 🔴 **[Guessing]** when filling a gap. Use APA references for outside sources. Point out better options. Any length is fine, but don't repeat things at the end. Say plainly what was not tested, and what the owner has to try.
- **Public repository:** never commit signing keys, real names, email addresses or real notes. Test data is made up.
- **Keys:** the signing key stays the same for good, or installed copies can't update.
- **Threads:** work happens in threads of the **CLI apps** project. Start a new thread for each app and batch of work, named after it, such as "Launcher 1.16: checklists on PC".
- **New app:** at the start, ask the owner for all of its setup in one list: the repository, the Claude app's access to it as a step of its own, the signing key as a secret, and any website the building needs. As soon as the repository exists, check that it can be pushed to, and say so straight away if it can't. Build what doesn't need them meanwhile.
- **Shared tables:** when numbers in `answers/` in `plulse/cli-launcher` are new or change, the owner checks them before the other apps start to copy them.
- **Shared notes file:** its rules are in `notes-format/` in `plulse/cli-launcher`. Change them there first.

## Always

- **Privacy:** no permissions, so no internet. The words that were looked at stay on the phone, and are left out of Android's backups.
- **Nothing to do with Anki.** The owner turned that down.
- Never commit `release.jks`, `signing.properties` or the `SIGNING_KEY` text.
- `BUILD` goes up by one for every version, and never down.
- **Look:** the same colours, font and boxes as CLI Launcher, with the prompt at the bottom.
- **Credit:** `about.txt` names every source of the words. The licences ask for it, so change it when a source changes.

## Building and testing

Needs JDK 17 or newer and Android SDK 36, with `ANDROID_HOME` set.

- All tests: `./gradlew :app:testDebugUnitTest` (about half a minute). One: add `--tests '*SearchTest'`. If the Robolectric download is blocked, add `-ProbolectricRepo=https://maven-central.storage-download.googleapis.com/maven2`.
- `SearchTest` looks things up in the real word list. `ScreenTest` uses the real screens and saves pictures to `app/build/shots`, so look at them after changing a screen.
- Every push that changes more than text is tested on GitHub (`test.yml`), also on a virtual phone with Android 17 (`phone/test.py`). That takes 3 to 4 minutes, so check in after 5. Its pictures are kept with the run as `phone-pictures`, with small copies in the log: save the log and run `python3 phone/pictures.py read <log> <folder>`.
- What only the real phone shows: the fold, the front screen, and Samsung's own menu of selected text.

## Releasing

1. Set `VERSION` and `BUILD`, and add a heading at the top of `CHANGELOG.md`. The text under it becomes the release notes.
2. Push `main`, then run the Release workflow on it. It can start while the Test is still running: it builds meanwhile, waits for the Test, and publishes only if it passes. `tools/tested.sh` says whether the code has passed.
3. It signs with the `SIGNING_KEY` secret and checks the version, the key and that there are no permissions. Then check the published file.

## The word list

`app/src/main/assets/words.dict` is made by `python3 tools/make_words.py` (about 20 seconds). JMdict's own site and jmdict-simplified's downloads are blocked in the cloud threads, so it comes from npm and PyPI packages with fixed checksums. To update the words, change the address and checksum there, run it, run the tests, and commit the new file. The same input always makes the same file.
