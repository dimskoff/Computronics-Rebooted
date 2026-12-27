# Speech Upgrade

The `speech_box` component uses nearby players' system speech synthesis.

- `say(text[, pitch])` requests speech. `stop()` requests a stop. `isProcessing()` estimates whether speech is still playing.
- `setPitch(value)` and `getPitch()` control pitch from 0.5 to 2. Some engines ignore it.
- `setVolume(value)` and `getVolume()` control volume and audible range from 0 to 1.
