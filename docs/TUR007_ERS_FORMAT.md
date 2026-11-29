# ERS version 1 — static storyboard
UTF-8 only, at most 16,384 bytes, no BOM, no executable content, no URL/path field, no command, no physical transport. Strict canonical key order (not a general JSON importer); ASCII JSON whitespace accepted outside tokens. String escapes and unknown/duplicate/reordered keys rejected. Names 1–40 UTF-16 code units, trimmed, letters/digits/spaces/underscore/hyphen only, at least one letter/digit. No extension-based trust. Hex #RRGGBB. 1–64 steps, 500–10,000 ms per step, total <=60,000 ms; both preview brightness values 0–20. Durations are metadata only and no playback adapter is present. Example:

```json
{"version":1,"name":"Example","steps":[{"left":"#3366AA","right":"#22AA88","leftBrightness":12,"rightBrightness":8,"durationMs":1000}]}
```

Undo/redo is bounded to 32 edits, in-memory only. Favorite limit 8; exact name replacement explicit. Private app preference storage, single transaction for draft and favorites; save explicit. Corrupt local payload locks overwriting; no automatic deletion. Storage Access Framework opens user-selected file and reads bounded bytes, export uses user-selected destination; no broad storage permission. Android file picker, output, storage durability, cancellation and lifecycle acceptance NOT_RUN. UI warns unsaved draft may be lost on tab switch; pending file picker/activity recreation and layout need device verification. No claim of physical safety based on data limits.
