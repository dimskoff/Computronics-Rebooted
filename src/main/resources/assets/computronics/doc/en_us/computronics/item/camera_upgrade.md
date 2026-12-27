# Camera Upgrade

The `camera` upgrade scans up to 32 blocks from the host. Angles are in degrees. Yaw 0 faces south and 90 faces west. Pitch −90 points up and 90 points down.

- `distance(yaw, pitch)` measures the first solid obstacle, or returns −1 on a miss.
- `scan(yaw, pitch)` returns a table with `block`, `distance` and `hardness`, or `nil` and a reason.

If the ray reaches an unloaded chunk first, both methods return `nil` and a reason.

```lua
local cam = require("component").camera
print(cam.distance(0, 0))
```

`distanceUp([x, z])` and `distanceDown([x, z])` use horizontal offsets between −1 and 1, defaulting to zero.
