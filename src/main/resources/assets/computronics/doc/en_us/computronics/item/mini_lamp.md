# Miniature Indicator Lamp

Right-click a [control panel](../block/control_panel.md) with the lamp to mount it. Left-click with a screwdriver to remove it.

The lamp lights up when switched on by Lua or when its green port receives a positive [wire](signal_wire.md) signal. Changing the color alone does not turn it on.

Mount a lamp in the upper-left cell and connect the panel to OpenComputers. Run this Lua code to light it in green.

```lua
local p = require("component").control_panel
local id = assert(p.findComponent(1, 1))
p.setColor(id, 0x00FF00)
p.setState(id, true)
```

Use `p.setState(id, false)` to turn it off. A positive wire signal keeps it lit.
