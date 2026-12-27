# Детектор сущностей

Компонент `entity_detector` проверяет прямоугольную область перед блоком. Стандартный предел 16 блоков. Автопроверка по умолчанию идёт каждые 10 тиков и сообщает о новых сущностях через `entity_detected(address, name, uuid, distance, isPlayer)`. Относительные координаты можно отключить.

- `getFacing()`, `getRange()`, `setRange(range)`
- `count([range])`, `getPlayerCount([range])`, `isPlayerInRange([range])`, `scan([range])`
- `isSignalEnabled()`, `setSignalEnabled(boolean)`
