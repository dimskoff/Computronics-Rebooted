# Чат-бокс

Компонент `chat_box` получает `chat_message(address, player, text)`. Стандартный радиус 40 блоков. Значение 0 выбирает серверный максимум. Бесконечная дальность и связь между измерениями задаются отдельно. По умолчанию между вызовами `say` и `tell` нужно ждать 20 тиков. При ошибке возвращаются false и причина.

- `say(text[, distance])`, `tell(player, text)`
- `getDistance()`, `setDistance(distance)`, `getName()`, `setName(name)`

```lua
local _, address, name, text = require("event").pull("chat_message")
print(address, name, text)
```
