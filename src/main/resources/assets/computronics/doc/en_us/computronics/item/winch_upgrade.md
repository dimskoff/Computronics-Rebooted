# Drone Winch Upgrade

The `winch` upgrade fits drones only.

- `deploy(blocks)` and `retract(blocks)` move the hook by the specified amount. Both return the new length, between 0 and 16 blocks. `getLength()` reads the length.
- `grab()` selects the nearest dropped item or living entity within two blocks of the hook. Creative and spectator players are excluded.
- `isHolding()` reports whether cargo is attached. `release()` drops it. The hook lets go if power runs out or the target moves over 24 blocks away from the drone.

```lua
local winch = require("component").winch
print(winch.getLength(), winch.isHolding())
```
