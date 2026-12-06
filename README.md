# ClipForge – Android video editor (Kotlin + Jetpack Compose + Media3)

UI/flow modelled on the supplied reference recording (CapCut-style).
Open this folder in **Android Studio (Koala or newer)**, let Gradle sync (it creates the wrapper), run on a device/emulator (API 26+).

## Structure
- `data/` – `EditorViewModel` (project state, undo/redo, all edit ops), models, MediaStore loader
- `nav/` – routes: home → picker → editor → export
- `ui/home` – hero, New video / Edit photo, drafts, tool grid, bottom tabs
- `ui/picker` – Recent/Generated/Stock, Videos/Photos grid, numbered multi-select, Add
- `ui/editor` – preview (ExoPlayer), play/undo/redo row, centre-playhead timeline, nested bottom toolbar, export screen
- `ui/components/Tools.kt` – **feature roadmap**: each tool has a `phase`; phase 1 = working, others open a "coming soon" sheet
- `export/ExportEngine.kt` – Media3 Transformer export (trim, concat, text overlays, resolution)

## Phase 3a (added)
Persistent drafts (JSON in app storage, autosave 1.5 s after each edit, long-press to delete) · Rotate 90° steps (preview + export) · photo+video export now keeps the videos' sound (separate audio sequence, silence for photos)

## Phase 2 (added) – Volume / Speed / Audio
Clip volume + mute · clip speed 0.25–4x (pitch kept) · audio lane: add device music (Sounds), record voice, extract audio from a video · audio split / volume / delete · audio plays in preview · export mixes video, per-clip speed/volume and audio lane (overlaps mixed, gaps filled with silence)

## Phase 1 (working)
Pick videos/photos · timeline with thumbnails · preview playback · scrub · split · trim start/end · delete · duplicate · add/edit/delete text · undo/redo · session drafts · export to Movies/ClipForge (480p–4K) · share

## Placeholders (UI ready)
Phase 3 (next): overlay, format, manual captions, Sound FX, fade, Library/Me tabs, effects, filters, animations, transitions, stickers, draw, crop, keyframes, templates, stock
Phase 4: AutoCut, auto captions, AI tools, text-to-audio, Pro/subscription

## Adding a feature
1. Add the operation to `EditorViewModel` (produce a new `Timeline` via `commit`)
2. Set the tool's `phase = 1` in `Tools.kt`
3. Handle its `id` in `EditorScreen.onTool()`
4. Extend `ExportEngine` if it affects the rendered output

## Automatic APK build (GitHub Actions)
`.github/workflows/build-apk.yml` runs on every push / PR / manual run.
Download the APK from **Actions → run → Artifacts**, or (main/master) from **Releases → latest-build**.
Requires Settings → Actions → General → *Workflow permissions: Read and write*.
