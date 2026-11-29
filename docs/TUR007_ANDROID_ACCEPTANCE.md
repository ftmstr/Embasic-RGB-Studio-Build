# Android acceptance — NOT_RUN
- Compile exact source; lint, install debug APK; verify no new sensitive permissions and backup remains disabled.
- Static editor: Turkish/English, three themes, selected step, up/down, copy/delete, independent values, undo/redo, accessibility/large font/small width.
- Save draft and favorites, restart process, open/replace/remove favorite, corrupt preference payload fail-closed. Test concurrent lifecycle/navigation while write is pending; explicitly saved vs unsaved behavior.
- SAF: valid UTF-8 `.ers`, cancelled picker, oversize/malformed JSON, denied provider, invalid output stream, partial write; preserve old draft on failure; recreation while picker open. Verify no physical writes/playback under all paths.
- Hardware acceptance remains separate and NOT_RUN; no physical backend enabled.
