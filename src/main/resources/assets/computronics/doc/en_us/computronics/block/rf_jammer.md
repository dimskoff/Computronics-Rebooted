# RF Jammer

The `rf_jammer` component blocks nearby Computronics chat boxes, chat upgrades and laser links. These devices check for interference on any frequency. Native OC wireless cards and tunnels are unaffected.

- `setEnabled(boolean)` turns the device on or off. `isEnabled()` returns two values, the switch state and whether it is actually transmitting. Transmission requires power each tick.
- `setFrequency(freq)` and `getFrequency()` control the frequency used in frequency-specific queries. Zero matches all frequencies.
- `setPower(power)` and `getPower()` adjust power from 1 to 100. `rfJammerMaxRange` caps the radius at 64 blocks by default.
- `getEffectiveRadius()` returns six times the square root of the power setting, up to the cap.
- `getEnergyUsage()` returns the cost per tick at the current power setting.

```lua
local jammer = require("component").rf_jammer
print(jammer.getEffectiveRadius(), jammer.getEnergyUsage())
```
