# Speech Box

The `speech_box` uses each client’s system narrator. Volume sets audible range, up to 32 blocks by default. The system controls loudness and may ignore pitch. Processing time is estimated. The defaults are 120 characters and 40 ticks between phrases.

`say(text[, pitch])` · `stop()` · `isProcessing()` · `getPitch()` · `setPitch(pitch)` · `getVolume()` · `setVolume(volume)`

Up to eight source positions have independent voices. A ninth replaces the least recently used voice. Devices sharing one block also share a voice.
