# Acoustic Sensor

The `acoustic_sensor` listens for Minecraft vibrations. Default radius 16, server limit 32 by default. A player-only filter is available in the server configuration.

`getSensitivity()` · `setSensitivity(radius)` · `getLastVibration()`

```lua
local _, address, name, distance, frequency, x, y, z = require("event").pull("vibration")
print(address, name, distance, frequency, x, y, z)
```
