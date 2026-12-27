# Radar Upgrade

The `radar` component scans around the robot or drone. `getEntities([radius])`, `getPlayers([radius])` and `getMobs([radius])` share a cooldown. They return a list of results or `nil` and a reason.

The default radius is 16 blocks. The server caps it at 32 by default. See the [Radar](../block/radar.md) for result fields.

`getItems([radius])` returns nearby dropped stacks and shares the same cooldown.
