# Entity Detector

The `entity_detector` scans a rectangular area in front of the block. The default limit is 16 blocks. Automatic detection checks every 10 ticks by default and reports new arrivals via `entity_detected(address, name, uuid, distance, isPlayer)`. Exact relative coordinates can be disabled.

- `getFacing()`, `getRange()`, `setRange(range)`
- `count([range])`, `getPlayerCount([range])`, `isPlayerInRange([range])`, `scan([range])`
- `isSignalEnabled()`, `setSignalEnabled(boolean)`
