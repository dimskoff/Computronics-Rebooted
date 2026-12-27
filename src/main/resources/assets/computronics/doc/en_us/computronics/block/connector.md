# Signal Connector

Connect an OpenComputers cable to the block. Use [signal wire](../item/signal_wire.md) to link it to a [control panel](control_panel.md). The eight green ports on top are inputs. The eight red ports underneath are outputs. Each face has ports 1–4 from west to east on the north row, then 5–8 on the south row. Aim with a wire to see the port and its value.

## OpenComputers

The component is named `connector`. Port numbers start at 1.

* `getInput(n)` reads one input. `getInputs()` returns all eight values.
* `isWired(n)` checks whether input n has a wire.
* `setOutput(n, value)` sends an integer. The booleans true and false send 15 and 0.
* `getOutput(n)` reads the current output value.

A change to an input sends `connector_input(address, port, value)`. To copy input 3 to output 5 once, run this Lua code.

```lua
local c = require("component").connector
c.setOutput(5, c.getInput(3))
```
