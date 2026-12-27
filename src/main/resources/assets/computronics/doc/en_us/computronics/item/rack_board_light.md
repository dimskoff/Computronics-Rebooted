# Rack Light Board

The `light_board` component has five layouts with 4, 5, 10, 12 and 42 indicators respectively. Indices start at 1. Active lights use energy each tick. During a power loss, the display dims and remembers its settings.

- `setMode(mode)` selects a layout from 1 to 5. `getMode()` and `getLightCount()` report the mode and number of lights.
- `setColor(index, rgb)` and `getColor(index)` write and read a 24-bit RGB color.
- `setActive(index, state)` and `isActive(index)` control the requested on/off state.
- `setColors(colors)` sets colors and turns on the lights listed in the table. `clear()` turns off all lights and resets their colors.

```lua
local lights = require("component").light_board
lights.setColors({[1] = 0x00FF00, [2] = 0xFF0000})
```

The legacy read-only property `light_count` also returns the number of lights.
