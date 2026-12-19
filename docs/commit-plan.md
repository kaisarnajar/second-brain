# Second Brain: commit plan (for review)

Target device: Samsung Galaxy A56 (8 GB RAM, Exynos 1580, Android 17).
Models: **Gemma 4 E2B** (default), Gemma 4 E4B (optional), Gemma 3 1B (low-memory fallback), **EmbeddingGemma** for search.
Runtime: **LiteRT-LM** for the chat model, LiteRT / MediaPipe Text Embedder for embeddings.

Rules for every commit:
- One idea per commit, small enough to read in a few minutes.
- Pushed to `origin/feature/on-device-rag` right after it is made.
- The app builds and unit tests pass after every commit.
- No "Co-Authored-By" or AI lines in commit messages.
- "Test" says how I check it: unit tests, and/or install on the A56 and check by hand with screenshots.

---

## Phase 0 — Groundwork (5 commits)

**1. Remove unused HomeScreen and tidy the screens package**
- Delete `HomeScreen.kt` if nothing uses it (it is the old "Hello World" screen).
- Test: build, app opens to the notes list as before.

**2. Replace destructive Room migration with real migrations**
- Turn on `exportSchema`, keep schema JSON in `app/schemas/`.
- Remove `fallbackToDestructiveMigration()` so later schema changes never wipe your notes.
- Test: install over the existing app, existing notes survive.

**3. Add bottom navigation with Notes · Ask · Settings tabs**
- `Scaffold` with a `NavigationBar`; Ask and Settings show a placeholder for now.
- Test: on device, switch tabs, back button behaves correctly.

**4. Dynamic color and Light / Dark / System theme setting**
- Material You colors from the wallpaper (Android 12+), fallback palette otherwise.
- Theme choice stored with DataStore (new `SettingsRepository`).
- Test: switch theme in Settings placeholder, restart, choice kept.

**5. Split NotesViewModel: move import logic into `ImportRepository`**
- Pure refactor so the ViewModel stays small before new features land. No behaviour change.
- Test: existing unit tests, import a .txt and a PDF on device.

## Phase 1 — Better notes (7 commits)

**6. Add `pinned`, `tags`, `source`, `updatedAt` columns to notes (migration 1→2)**
- Data layer only: entity, DAO queries, migration, migration test.
- Test: migration unit test; old notes keep their data.

**7. Pin and unpin notes**
- Pin icon on each card; pinned notes stay at the top under a "Pinned" header.
- Test: on device.

**8. Tags: add/remove tags in the editor**
- Chip input in `NoteEditorScreen`; tags shown on cards.
- Test: on device.

**9. Tag filter chips on the notes list**
- Horizontal chip row above the list; combine with text search.
- Test: DAO unit test for filter query; on device.

**10. Render Markdown in read-only view**
- Headings, lists, bold/italic, code, links (small Compose Markdown renderer, no WebView).
- Test: unit tests for the parser; on device with a sample note.

**11. Undo delete with a Snackbar**
- Delete keeps the note for a few seconds; "Undo" restores it.
- Test: on device.

**12. Import several files at once and record the source**
- Multi-select in the document picker; each note gets `source` (file name + type) shown as a small label.
- Test: on device with 3 files.

**13. Share into Second Brain from other apps**
- `ACTION_SEND` / `ACTION_SEND_MULTIPLE` for text, PDF and images, reusing the import pipeline.
- Test: share a web page link text and a screenshot from Gallery on the A56.

## Phase 1.5 — UI redesign (7 commits, added after review)

The first screens worked but did not look good enough, so the whole app gets a new look
before more screens are built. Later phases (Ask, Settings, Models) use this design.

**UI-1. Design system**
- Own brand color palette for light and dark; wallpaper (dynamic) colors become an option in Settings.
- Bundled font, consistent shapes and spacing tokens.

**UI-2. Shared components**
- Top bar, search field, section header, empty state and note card, built once and reused everywhere.

**UI-3. Notes home redesign**
- Large title with greeting, 2-column card grid, tag chips; Import and Sample notes move into a menu; labeled "New note" button.
- Screenshots shared for review before continuing.

**UI-4. Cleaner note cards**
- Pin/Edit/Delete icons leave the card; long-press menu; swipe to delete (with Undo).

**UI-5. Note screen redesign**
- Reading layout with date/source/tags line, bottom bar (Edit, Pin, Share, Delete), formatting toolbar in the editor (bold, heading, list).

**UI-6. Settings redesign**
- Grouped sections with icons and descriptions.

**UI-7. Motion**
- Screen transitions and list animations that respect "reduce motion".

## Phase 2 — Model setup (6 commits)

**13b. Update the build toolchain** *(added: LiteRT-LM is built with Kotlin 2.4)*
- Kotlin 2.0 → 2.3, AGP 8.7 → 8.13, Gradle 8.9 → 8.14, KSP2, Hilt 2.57, Room 2.8, coroutines 1.11.
- Kotlin 2.3 rather than 2.4 because the last Hilt that runs on AGP 8 can't read Kotlin 2.4 classes.
- Test: build, unit tests, instrumented tests (migration + DAO), app smoke test on the phone.

**14. Add LiteRT-LM and MediaPipe dependencies**
- Version catalog entries only, plus `ModelInfo` list (name, file, size, min RAM, URL).
- Test: build, APK size check.

**15. `ModelManager`: where models live and which are installed**
- Stores models in app-private storage; reports installed / missing / size; checks free space and device RAM.
- Test: unit tests with a fake file system.

**16. Model downloader with progress, pause and resume**
- `WorkManager` job, resumable HTTP range requests, checksum check at the end.
- Test: unit test for resume logic; on device, download, kill app, resume.

**17. First-launch welcome screen**
- Explains "private, offline, nothing leaves your phone"; shows which model fits this phone (E2B on 8 GB).
- Test: on device after clearing app data.

**18. Model download screen**
- Progress bar, size, pause/resume, "not enough space" message.
- Test: on device.

**19. Models section in Settings**
- Switch model (E2B / E4B / 1B), see storage used, delete or re-download.
- Test: on device.

## Phase 3 — Smart search (6 commits)

**20. `Chunker`: split notes into overlapping sections**
- Splits on headings/paragraphs, ~300 tokens with overlap. Pure Kotlin.
- Test: unit tests (short note, long note, Markdown headings, empty note).

**21. `chunks` table with embedding vectors (migration 2→3)**
- `ChunkEntity(noteId, index, text, vector BLOB)` with cascade delete.
- Test: DAO + migration unit tests.

**21b. Switch search to EmbeddingGemma 2** *(added)*
- EmbeddingGemma 2 Text 270M is open (Apache 2.0, 165 MB, one `.litertlm` file) and runs on LiteRT-LM, so it downloads inside the app like the chat model and the separate RAG library is removed. No manual download is needed for search.

**22. `Embedder` wrapper around EmbeddingGemma 2**
- Loads the embedding model, turns text into a vector, behind an interface so tests can use a fake.
- Test: on device, log vector size and time per chunk.

**23. Background indexing when notes are saved or imported**
- `IndexingWorker` re-indexes changed notes; small status indicator on the Notes tab; "Rebuild index" in Settings.
- Test: unit test with fake embedder; on device, index the mock notes.

**24. `Retriever`: find the most relevant chunks for a question**
- Cosine similarity over stored vectors (fast enough for thousands of notes, no extra database), returns top-k with scores.
- Test: unit tests with hand-made vectors.

**25. Search by meaning in the notes list**
- Toggle "Exact / Smart" in the search bar; smart mode uses the retriever.
- Test: on device ("garage bill" finds "car repair costs").

**26. "Related notes" at the bottom of each note**
- Top 3 similar notes, tap to open.
- Test: on device.

## Phase 4 — Ask your notes (8 commits)

**27. `LlmEngine` wrapper around LiteRT-LM**
- Load model on GPU (CPU fallback), stream tokens as a `Flow`, cancel support, unload when idle.
- Test: on device, generate a reply to "Hello" and log speed (tokens/sec).

**28. `PromptBuilder`: grounded prompt with numbered sources**
- Puts retrieved chunks as [1], [2]…, tells the model to answer only from them and say "I don't know" otherwise.
- Test: unit tests for prompt shape and length limits.

**29. `AskRepository`: retrieve → prompt → stream answer**
- Ties retriever, prompt builder and engine together; returns answer text plus the sources used.
- Test: unit test with fake engine and fake retriever.

**30. `conversations` and `messages` tables (migration 3→4)**
- Saves chats and the cited note ids for each answer.
- Test: DAO + migration unit tests.

**31. Ask screen: chat UI with streaming answers**
- Message bubbles, input bar, answer appears word by word, Stop button.
- Test: on device with real model.

**32. Citations under each answer**
- Chips like "[1] Car repair notes"; tap opens the note.
- Test: on device.

**33. Chat history: list, rename, delete conversations**
- History sheet on the Ask tab.
- Test: on device.

**34. Suggested questions on an empty chat**
- 3 starter questions built from your recent note titles and tags (no model call needed).
- Test: on device.

## Phase 5 — AI actions on notes (2 commits)

**35. Summarize a note**
- "Summarize" in the note's menu; shows the summary in a sheet with "Add to note".
- Test: on device on a long imported PDF.

**36. Suggest a title and tags**
- Buttons in the editor that fill in title/tag suggestions you can accept or ignore.
- Test: on device.

## Phase 6 — Privacy and data (3 commits)

**37. Privacy section in Settings**
- Shows what is stored and where, "no internet used after model download", model and index sizes.
- Test: on device.

**38. Export and import a backup (ZIP)**
- Notes + tags + chats as JSON in a ZIP via the system file picker; models are not included.
- Test: unit test for round trip; on device export → wipe → import.

**39. Wipe all data**
- Two-step confirm; deletes notes, chats and index (keeps models unless ticked).
- Test: on device.

## Phase 7 — Polish (3 commits)

**40. Final visual check of every screen** (most styling now happens in Phase 1.5)
- Empty and loading states on screens added after Phase 1.5; fix anything that drifted from the design system.
- Test: on device.

**41. Accessibility pass**
- Content descriptions, TalkBack order, large font check, touch target sizes.
- Test: on device with TalkBack and largest font size.

**42. README rewrite in the forgeline style with real screenshots**
- Tagline, stack line, hero screenshot, "What is it?", Highlights table, screenshot grid, collapsible "All features", Quick start, privacy notes.
- Screenshots taken from the A56 into `docs/screenshots/`.
- Test: preview the README rendering.

---

## Open points to confirm

- **Model download source (decided: option A):** Gemma 4 E2B and EmbeddingGemma 2 are not gated and download inside the app. The optional Gemma 3 1B is license-gated: you accept the license, download it, and add it with "Import model files" in Settings.
- **Vector search:** plain cosine similarity in Kotlin (no extra database). Fine for thousands of notes; can switch to ObjectBox later if needed.
- **Branch:** Phases 0–2 were built on `feature/on-device-rag` (merged as PR #1). Phases 3–7 were built on `feature/on-device-rag-2`. The default branch is now `master`. Every commit was pushed right away.

---

## How the build differed from the plan

- **Search model:** EmbeddingGemma 2 (Apache-2.0, not gated) replaced the gated EmbeddingGemma. It downloads in the app, and setting up a chat model fetches it too.
- **No RAG library:** chat and embeddings both run on LiteRT-LM, and retrieval is plain Kotlin. Dropping the AI Edge RAG library cut the debug APK from about 131 MB to 60 MB.
- **Tuned thresholds:** the scores that count as a match were measured on the A56. Question to note is 0.66; note to note (related notes) is 0.735.
- **Smart search falls back:** smart search shows exact-word matches after the matches by meaning, and a chip switches to exact words only. Ask uses keyword search if the search model isn't installed.
- **Added items:**
  - a Privacy section in Settings, with notes kept out of Android cloud backups;
  - fetching the search model together with the chat model;
  - cleaner word breaks in note cards;
  - a small gap between a number and its citation mark.
- **Accessibility:**
  - Tested on the phone: headings, labels and how screen readers read the cards, sections, questions and citations.
  - Not tested on the phone: a run with TalkBack itself turned on, and the largest system font size. Both change phone-wide settings, so they were left for a manual check.
