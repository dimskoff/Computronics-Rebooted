# Радар

Компонент `radar` сканирует сферу. Радиус по умолчанию 16, стандартный предел 32. При максимальном радиусе по умолчанию расходуется 15 единиц энергии, расход пропорционален радиусу. Общая задержка между вызовами 20 тиков. При ошибке возвращается `nil, причина`.

- `getEntities([radius])`, `getMobs([radius])`, `getPlayers([radius])` → `name, type, isPlayer, x, y, z, distance`
- `getItems([radius])` → `name, label, size, damage, hasTag, x, y, z, distance`
- `getMaxRadius()`
