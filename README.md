# CLI Dictionary

An offline Japanese and English dictionary for Android 13 and later that looks like a terminal. It has no permissions, so it can't use the internet.

- **Search** by kanji, kana, romaji or English. The commonest words come first.
- **Changed words** lead to their plain form: `食べなかった` finds 食べる, and says "not, past".
- **A whole sentence** is cut into its words.
- **Each word** shows its reading, its meanings, other ways to write it, and its kanji. Tap a kanji for its readings, strokes and common words.
- **From any app:** select text and choose `CLI dictionary` in its menu. Other apps can also open a word with `android.intent.action.SEARCH` and the text in `query`.
- **Recent words** are kept on the phone only, and can be forgotten.

## Code
In `app/src/main/java/local/clidictionary/`:
- `Dict.kt` reads the word list, `Search.kt` finds words in it, `Verbs.kt` undoes endings such as past and not, and `Romaji.kt` makes kana. These don't need Android.
- `Main.kt` is the app, `Pop.kt` the box over other apps, `Pages.kt` draws words and kanji, and `Store.kt` keeps the recent words.
- `Tags.kt` has JMdict's short codes in plain words.

`tools/make_words.py` makes the word list. `phone/test.py` uses the app on a virtual phone, on GitHub.

## Building
Needs the Android SDK and Java 17 or newer.

    ./gradlew :app:testDebugUnitTest :app:assembleDebug

## Releasing
Change `VERSION`, add one to `BUILD`, add a heading to `CHANGELOG.md`, then run the Release workflow. It needs the `SIGNING_KEY` secret, which is `tar cz release.jks signing.properties | base64 -w0`. Keep a copy of that key safe, and never commit it: updates only install if they are signed with it.

## Licences
The code of this app is under the [MIT licence](LICENSE.md). These parts are other people's and keep their own:

- **The word list,** `app/src/main/assets/words.dict`, is under [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/). The words are from JMdict and the kanji from KANJIDIC2, both the property of the Electronic Dictionary Research and Development Group and used in conformance with its [licence](https://www.edrdg.org/edrdg/licence.html). Its other sources, such as the JLPT levels and how common each word is, are in `app/src/main/assets/about.txt`, which the app shows too.
- **The Hack font,** in `app/src/main/res/font`, is under the licences in `licences/Hack.md`.
- **The Gradle wrapper,** `gradlew`, `gradlew.bat` and `gradle/wrapper`, is under the [Apache licence 2.0](https://www.apache.org/licenses/LICENSE-2.0).
