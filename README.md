# Second Brain

**Your notes, searchable by meaning and answerable by AI, without leaving your phone.**

Kotlin · Jetpack Compose · Room · SQLCipher · LiteRT-LM · Gemma 4 · EmbeddingGemma 2 · ML Kit

<img src="docs/screenshots/hero.png" alt="A folder of notes, an answer cited to a note, and a note with a table and the note that links to it" width="900" />

## What is Second Brain?

Second Brain is an Android notes app with an AI that runs on the phone itself. Write notes,
speak them, or bring them in from PDFs, Word files, e-books, photos and other apps. Then
search them by what they mean as well as by their words, and ask questions in plain
language. Every answer comes from your own notes and points to the notes it used. The AI
models are downloaded once. After that, nothing you write leaves the phone: there is no
account and no server, and everything stored is encrypted.

## Highlights

<table>
  <tr>
    <td width="50%"><b>Ask your notes</b><br>Answers stream in from your notes, with tappable citations, or "I couldn't find that". Ask about everything, one folder, one tag or one note.</td>
    <td width="50%"><b>Search by meaning and words</b><br>"When is the next car checkup" finds your service note; exact names and numbers are found by their words.</td>
  </tr>
  <tr>
    <td width="50%"><b>Private by design</b><br>Gemma runs on the phone. Notes, chats and originals are encrypted, with an optional fingerprint lock.</td>
    <td width="50%"><b>Works offline</b><br>After a one-time model download, everything works in airplane mode.</td>
  </tr>
  <tr>
    <td width="50%"><b>Notes that connect</b><br>Folders, <code>[[links]]</code> between notes, "Linked from", related notes and one-tap summaries.</td>
    <td width="50%"><b>Bring anything in</b><br>PDF, Word, OpenDocument, web pages, RTF, e-books, photos, voice notes, and things shared from other apps.</td>
  </tr>
</table>

## Screenshots

<table>
  <tr>
    <td width="33%"><img src="docs/screenshots/ask.png" alt="An answer about a seed order, asked of one folder, citing the note it came from" /></td>
    <td width="33%"><img src="docs/screenshots/search.png" alt="A search by meaning finding the car service note first" /></td>
    <td width="33%"><img src="docs/screenshots/note.png" alt="A note with a list and a link to another note" /></td>
  </tr>
  <tr>
    <td><em>Answers cite the notes they came from.</em></td>
    <td><em>Meaning and words, ranked together.</em></td>
    <td><em>Markdown, with links between notes.</em></td>
  </tr>
  <tr>
    <td><img src="docs/screenshots/folders.png" alt="The folder chooser with note counts" /></td>
    <td><img src="docs/screenshots/privacy.png" alt="Privacy settings: app lock and encryption" /></td>
    <td><img src="docs/screenshots/models.png" alt="The AI models section in Settings" /></td>
  </tr>
  <tr>
    <td><em>Folders, chosen from the home screen.</em></td>
    <td><em>App lock, and encrypted on the phone.</em></td>
    <td><em>Pick, download and manage models.</em></td>
  </tr>
</table>

<img src="docs/screenshots/widget.png" alt="The home-screen widget: Write a note, a microphone and Ask" width="420" />

*The home-screen widget shows no note text, so nothing private sits on your home screen.*

<img src="docs/screenshots/dark.png" alt="A folder of notes and Ask in dark theme" width="600" />

## All features

<details>
<summary><b>Notes</b></summary>

- Write in Markdown with a formatting toolbar; notes are shown formatted, tables included
- Folders: make, rename and delete them, move notes between them, and choose one to show
- Pin notes, tag them, and filter by tag
- Link notes with `[[Title]]`: type `[[` for suggestions, tap a link to open the note, or make it if it's missing
- "Linked from" at the end of each note; links follow a note when it's renamed
- Long-press a note for Pin, Edit, Move to folder, Share and Delete, with Undo
</details>

<details>
<summary><b>Capture</b></summary>

- Import several files at once: text, Markdown, PDF, Word (.docx), OpenDocument (.odt), web pages, RTF, e-books (.epub) and images
- Word tables, headings and lists come in as Markdown
- Text in photos and scanned PDFs is read on the phone with ML Kit; very long PDFs ask first
- The original file is kept with its note, with a preview and **Open original**
- Share text, files or images from any app to save them as notes
- Voice notes: see the words as you speak, and keep the recording with the note
- A home-screen widget and long-press shortcuts for New note, Voice note and Ask
</details>

<details>
<summary><b>Search</b></summary>

- Search by meaning with EmbeddingGemma 2 and by words with a full-text index, ranked together
- Keyword results are ranked by BM25, so rare words and title words count most
- A chip to switch to exact words only
- Notes are indexed in the background as you write, with progress and a Rebuild button
- Related notes, found by meaning, at the end of each note
</details>

<details>
<summary><b>Ask</b></summary>

- Ask questions in plain language, typed or spoken; answers stream in and can be stopped
- Ask about all notes, one folder, one tag, or one note ("Ask about this note" on any note)
- Answers use only your notes, with numbered citations and source rows that open the note
- Says "I couldn't find that in your notes" instead of making things up
- Follow-up questions keep the context; past chats can be reopened, continued or deleted
- Suggested starter questions made from your own notes
- Voice questions use Android's on-device speech recognition, in the language you choose, and can send themselves when you stop speaking
</details>

<details>
<summary><b>Writing help</b></summary>

- Summarize a note, then copy the summary or add it to the top of the note
- Suggest a title and tags while editing; pick which to use
</details>

<details>
<summary><b>On-device AI</b></summary>

- Gemma 4 E2B by default, Gemma 4 E4B for phones with 12 GB of RAM, and Gemma 3 1B to import
- Runs on the GPU when it can and falls back to the CPU; models unload when idle to free memory
- Checks free memory before loading Gemma, and explains instead of crashing
- A welcome screen that checks which model fits the phone
- Downloads in the background with pause, resume, a checksum check and a Wi-Fi-only option
- Import model files you downloaded yourself; delete models to free space
</details>

<details>
<summary><b>Privacy and your data</b></summary>

- The notes database is encrypted with SQLCipher; originals and voice notes are encrypted too
- Encryption keys are sealed by the Android Keystore and never leave the phone
- App lock with fingerprint, face or screen lock, a lock-again delay, and notes hidden in recent apps
- The internet is used only to download models when you ask
- Notes are kept out of Android cloud backups and device-to-device copies
- Back up notes to a ZIP of Markdown files, with their folders and originals, and restore them
- Erase everything, optionally including the AI models
</details>

<details>
<summary><b>Design</b></summary>

- "Paper and ink": warm paper, ink text, a forest-green accent, and Newsreader, Inter and JetBrains Mono
- A floating dock for the tabs, quiet ruled lists, and small mono labels for AI facts and scores
- Light, dark or system theme, and optional wallpaper colours
- Shared motion and press feedback across the app
- TalkBack support: headings, labels for every button and readable citations
- Release builds are shrunk with R8
</details>

## Quick start

Needs Android Studio (or JDK 21 and the Android SDK) and an arm64 Android phone with
Android 8.0 or later. Gemma 4 E2B wants 6 GB of RAM and about 3 GB of free space; phones
with 4 GB can import Gemma 3 1B instead.

```bash
git clone https://github.com/kaisarnajar/second-brain.git
cd second-brain
./gradlew installDebug
```

Open the app, tap **Set up AI**, and download Gemma 4 E2B on Wi-Fi. The small search
model comes with it. Then tap **Try with sample notes**, or import your own.

<details>
<summary><b>Tests</b></summary>

```bash
./gradlew testDebugUnitTest            # unit tests
./gradlew connectedDebugAndroidTest    # on a connected phone
```

The phone tests include database migrations and encryption, search quality on real notes,
and full question-to-answer runs. Tests that need a model skip themselves if it isn't installed.
</details>

<details>
<summary><b>How it fits together</b></summary>

Notes live in Room, in a database encrypted with SQLCipher. When a note changes, a
WorkManager job splits it into overlapping sections and turns each into a vector with
EmbeddingGemma 2, and SQLite's full-text index picks up its words. A question is searched
both ways: the closest sections by cosine similarity, and the best word matches by BM25.
The two rankings are merged by reciprocal rank fusion. For Ask, the top sections are
numbered and given to Gemma through LiteRT-LM with instructions to answer only from them and
to cite them. The answer streams back and is saved with its sources.

```text
app/src/main/java/com/kaisarnajar/secondbrain/
  ai/          Model catalog, downloads, import, and the Gemma chat engine
  search/      Chunker, embedder, keyword index, combined search and background indexing
  ask/         Prompt builder, answering, scope, chat history and suggested questions
  data/        Room database, encryption, attachments, repositories, backup and erase
  security/    Keystore-sealed keys and file encryption
  voice/       Speech recognition and voice notes
  widget/      The home-screen widget
  ui/          Compose screens, components, theme and navigation
  viewmodel/   One ViewModel per screen
```
</details>

## Let's talk

I'm **Kaisar Ahmad Najar**, and I built Second Brain end to end: the notes app, on-device
search, answering with Gemma, and the design. If you're building a mobile or AI product and
want someone who can take it from idea to a working, private, well-tested app, I'd love to
hear from you.

**[Open an issue](https://github.com/kaisarnajar/second-brain/issues)** or find me on
**[GitHub](https://github.com/kaisarnajar)**.

## License

Released under the [MIT License](LICENSE). Copyright © 2026 Kaisar Ahmad Najar.

The bundled fonts (Inter, JetBrains Mono and Newsreader) stay under the [SIL Open Font License](app/src/main/assets/licenses).
