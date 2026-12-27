# Rack Switch Board

The `switch_board` has four switches numbered 1–4 from left to right. Right-click a switch on the rack to flip it.

- `getSwitch(index)` and `isActive(index)` read the state.
- `setSwitch(index, state)` and `setActive(index, state)` return true when the state changes.
- `getSwitchCount()` returns 4.

Each switch emits `switch_flipped(address, index, state)` on change. During its signal cooldown (5 ticks by default), the state still changes but no further events are sent.

```lua
local _, address, index, state = require("event").pull("switch_flipped")
print(address, index, state)
```
