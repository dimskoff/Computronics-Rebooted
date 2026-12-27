# Chat Box

The `chat_box` receives `chat_message(address, player, text)`. The default range is 40 blocks. Set the range to 0 for the server maximum. Unlimited range and cross-dimension chat have separate server settings. Calls to `say` and `tell` share a 20-tick cooldown by default. They return false and a reason on failure.

- `say(text[, distance])`, `tell(player, text)`
- `getDistance()`, `setDistance(distance)`, `getName()`, `setName(name)`

```lua
local _, address, name, text = require("event").pull("chat_message")
print(address, name, text)
```
