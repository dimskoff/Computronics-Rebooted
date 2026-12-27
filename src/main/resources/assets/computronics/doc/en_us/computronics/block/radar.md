# Radar

The `radar` scans a sphere. Radius defaults to 16, capped at 32 by default. A full-radius scan costs 15 energy units by default and scales with radius. Scans share a cooldown of 20 ticks. Failure returns `nil, reason`.

- `getEntities([radius])`, `getMobs([radius])`, `getPlayers([radius])` → `name, type, isPlayer, x, y, z, distance`
- `getItems([radius])` → `name, label, size, damage, hasTag, x, y, z, distance`
- `getMaxRadius()`
