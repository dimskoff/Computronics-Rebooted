# Акустический скалк-сенсор

Компонент `acoustic_sensor` принимает вибрации Minecraft. Радиус по умолчанию 16, стандартный предел 32. В конфигурации сервера можно включить фильтр игроков.

`getSensitivity()` · `setSensitivity(radius)` · `getLastVibration()`

```lua
local _, address, name, distance, frequency, x, y, z = require("event").pull("vibration")
print(address, name, distance, frequency, x, y, z)
```
