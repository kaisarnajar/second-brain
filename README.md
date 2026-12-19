# Second Brain

**Your notes, searchable by meaning and answerable by AI, without leaving your phone.**

Kotlin · Jetpack Compose · Room · LiteRT-LM · Gemma 4 · EmbeddingGemma 2 · ML Kit

<img src="docs/screenshots/hero.png" alt="The notes home, an answer cited to a note, and a search by meaning" width="900" />

## What is Second Brain?

Second Brain is an Android notes app with an AI that runs on the phone itself. Write notes,
or import them from PDFs, photos and other apps. Then search them by what they mean, not
only by the words in them, and ask questions in plain language. Every answer comes from your
own notes and points to the notes it used. The AI models are downloaded once. After that,
nothing you write leaves the phone: there is no account, no server and no cloud backup.

## Highlights

<table>
  <tr>
    <td width="50%"><b>Ask your notes</b><br>Answers stream in from your notes, with tappable citations, or "I couldn't find that".</td>
    <td width="50%"><b>Search by meaning</b><br>"How to concentrate better" finds your Deep Work notes, even with no word in common.</td>
  </tr>
  <tr>
    <td width="50%"><b>Private by design</b><br>Gemma runs on the phone. Notes, search index and chats never leave it.</td>
    <td width="50%"><b>Works offline</b><br>After a one-time model download, everything works in airplane mode.</td>
  </tr>
  <tr>
    <td width="50%"><b>Notes that connect</b><br>Related notes, one-tap summaries, and suggested titles and tags.</td>
    <td width="50%"><b>Bring anything in</b><br>PDFs, photos of pages, text files, and things shared from other apps.</td>
  </tr>
</table>

## Screenshots

<table>
  <tr>
    <td width="33%"><img src="docs/screenshots/ask.png" alt="An answer about bills, with a citation and the note it came from" /></td>
    <td width="33%"><img src="docs/screenshots/search.png" alt="Search by meaning with the best matches first" /></td>
    <td width="33%"><img src="docs/screenshots/related.png" alt="A note with related notes found by meaning" /></td>
  </tr>
  <tr>
    <td><em>Answers cite the notes they came from.</em></td>
    <td><em>Search by meaning, then exact words.</em></td>
    <td><em>Related notes at the end of each note.</em></td>
  </tr>
  <tr>
    <td><img src="docs/screenshots/summary.png" alt="A summary of a note written on the phone" /></td>
    <td><img src="docs/screenshots/models.png" alt="The AI models section in Settings" /></td>
    <td><img src="docs/screenshots/setup.png" alt="The model download screen" /></td>
  </tr>
  <tr>
    <td><em>Summaries you can add to the note.</em></td>
    <td><em>Pick, download and manage models.</em></td>
    <td><em>Downloads pause, resume and wait for Wi-Fi.</em></td>
  </tr>
</table>

<img src="docs/screenshots/dark.png" alt="The notes home and Ask in dark theme" width="600" />

## All features

<details>
<summary><b>Notes</b></summary>

- Write in Markdown with a formatting toolbar; notes are shown formatted when you read them
- Pin notes, tag them, and filter by tag
- A two-column card grid with a greeting, pinned notes first, and Undo after deleting
- Long-press a note for Pin, Edit, Share and Delete
</details>

<details>
<summary><b>Import</b></summary>

- Import several files at once: text, Markdown, PDF and images
- Text in photos and scanned PDFs is read on the phone with ML Kit
- Share text, PDFs or images from any app to save them as notes
- Each note remembers the file it came from
</details>

<details>
<summary><b>Search</b></summary>

- Search by meaning with EmbeddingGemma 2, with exact-word matches after
- A chip to switch to exact words only
- Notes are indexed in the background as you write, with progress and a Rebuild button
- Related notes, found by meaning, at the end of each note
</details>

<details>
<summary><b>Ask</b></summary>

- Ask questions in plain language, typed or spoken; answers stream in and can be stopped
- Voice questions use Android's on-device speech recognition, so your voice stays on the phone
- Answers use only your notes, with numbered citations and source chips that open the note
- Says "I couldn't find that in your notes" instead of making things up
- Follow-up questions keep the context; past chats can be reopened, continued or deleted
- Suggested starter questions made from your own notes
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
- A welcome screen that checks which model fits the phone
- Downloads in the background with pause, resume, a checksum check and a Wi-Fi-only option
- Import model files you downloaded yourself; delete models to free space
</details>

<details>
<summary><b>Privacy and your data</b></summary>

- Notes, the search index, chats and AI answers are made and kept on the phone
- The internet is used only to download models when you ask
- Notes are kept out of Android cloud backups
- Back up notes to a ZIP of Markdown files and restore them, skipping duplicates
- Erase everything, optionally including the AI models
</details>

<details>
<summary><b>A polished app</b></summary>

- Material 3 design with its own palette and the Plus Jakarta Sans font
- Light, dark or system theme, and optional wallpaper colours
- Screen transitions and animated cards
- TalkBack support: headings, labels for every button and readable citations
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

The phone tests include database migrations, search quality on real notes, and full
question-to-answer runs. Tests that need a model skip themselves if it isn't installed.
</details>

<details>
<summary><b>How it fits together</b></summary>

Notes live in Room. When a note changes, a WorkManager job splits it into overlapping
sections and turns each into a vector with EmbeddingGemma 2. A question is turned into a
vector the same way, and the closest sections are found by cosine similarity. For Ask, those
sections are numbered and given to Gemma through LiteRT-LM with instructions to answer only
from them and to cite them. The answer streams back and is saved with its sources.

```text
app/src/main/java/com/kaisarnajar/secondbrain/
  ai/          Model catalog, downloads, import, and the Gemma chat engine
  search/      Chunker, embedder, background indexing and retrieval
  ask/         Prompt builder, answering, chat history and suggested questions
  data/        Room database, repositories, backup and erase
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

Copyright © 2026 Kaisar Ahmad Najar. All rights reserved.
