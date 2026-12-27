# Beep Card

The `beep` component plays up to eight tones at once within 32 blocks.

- `beep(tones)` accepts a table with frequencies in Hz as keys (20–2000) and durations in seconds as values (0.05–5). It returns `true` on success, or `false` and a reason if no slots or energy are available.
- `getBeepCount()` returns the number of tones currently playing.

```lua
local card = require("component").beep
print(card.beep({[440] = 0.1}))
```
