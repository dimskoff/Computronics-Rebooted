# Rack Capacitor Board

The `rack_capacitor` component adds energy storage to the connected OC network. `energy()` reports the board's own charge. `maxEnergy()` reports its capacity, set by `rackCapacitorCapacity` (50000 by default).

```lua
local cap = require("component").rack_capacitor
print(cap.energy(), cap.maxEnergy())
```
