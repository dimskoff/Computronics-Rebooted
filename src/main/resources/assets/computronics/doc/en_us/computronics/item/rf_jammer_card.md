# RF Jammer Card

The `rf_jammer` component blocks nearby Computronics chat boxes, chat upgrades and laser links. These devices check for interference on any frequency. Native OC wireless cards and tunnels are unaffected.

- `setEnabled(boolean)` turns the device on or off. `isEnabled()` returns two values, the switch state and whether it is actually transmitting. Transmission requires power each tick.
- `setFrequency(freq)` and `getFrequency()` control the frequency used in frequency-specific queries. Zero matches all frequencies.
- `setPower(power)` and `getPower()` adjust power from 1 to 100. `rfJammerMaxRange` caps the radius at 64 blocks by default.
- `getRadius()` returns the radius in blocks, calculated as 0.75 times power up to the cap.
- `isAreaJammed([freq])` checks the host position. Omit the argument to test for any active jammer.

```lua
local jammer = require("component").rf_jammer
print(jammer.getRadius(), jammer.isEnabled())
```
