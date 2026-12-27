# Конденсаторная плата

Компонент `rack_capacitor` добавляет накопитель энергии в подключённую сеть OC. `energy()` показывает заряд самой платы. `maxEnergy()` возвращает ёмкость, которую задаёт параметр `rackCapacitorCapacity` (по умолчанию 50000).

```lua
local cap = require("component").rack_capacitor
print(cap.energy(), cap.maxEnergy())
```
