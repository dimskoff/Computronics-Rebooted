# Miniature Push Button

Right-click the front of a [control panel](../block/control_panel.md) with the button to mount it. Left-click it with a screwdriver to remove it.

Right-click with an empty hand to send a six-tick pulse of 15 to the red port on the back. The panel sends `panel_button(address, id, player, x, y)` to OpenComputers. This program waits for the next press.

```lua
local event = require("event")
local _, addr, id, name = event.pull("panel_button")
print(addr, id, name)
```

Use a [hold button](hold_button.md) for a sustained signal.
