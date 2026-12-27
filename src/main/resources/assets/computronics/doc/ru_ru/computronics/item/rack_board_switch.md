# Плата переключателей

Компонент `switch_board` управляет четырьмя тумблерами. Они пронумерованы слева направо от 1 до 4. Для переключения щёлкните по тумблеру на стойке правой кнопкой мыши.

- `getSwitch(index)` и `isActive(index)` читают состояние.
- `setSwitch(index, state)` и `setActive(index, state)` возвращают true при изменении состояния.
- `getSwitchCount()` возвращает 4.

При переключении возникает событие `switch_flipped(address, index, state)`. Затем у этого тумблера наступает пауза между сигналами (по умолчанию 5 тиков). Состояние меняется и во время паузы.

```lua
local _, address, index, state = require("event").pull("switch_flipped")
print(address, index, state)
```
