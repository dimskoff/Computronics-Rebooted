# Particle FX Card

Use `particle.spawn(name, x, y, z[, speed])` for a particle with random motion or `particle.spawn(name, x, y, z, vx, vy, vz)` for a velocity vector.

Offsets are relative to the host, up to 16 blocks away. Only simple particle types that need no additional data are supported. Each velocity component is limited to ±5.

```lua
local fx = require("component").particle
print(fx.spawn("minecraft:flame", 0, 1, 0, 0, 0.05, 0))
```
