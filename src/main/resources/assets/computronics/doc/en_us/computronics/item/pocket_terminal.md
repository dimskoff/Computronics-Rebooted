# Wireless Monitor

Hold the terminal and right-click to switch it on. Recharge on an inductive charger. The screen has 32 columns and 12 rows, numbered from 1. The default port is 404. Sneak and right-click with an EEPROM in the other hand to copy its display name. No code runs from the EEPROM.

```lua
local m = require("component").modem
assert(m.isWireless())
m.broadcast(404, "pt", "all", "set", 1, 1, "ONLINE")
m.broadcast(404, "pt", "all", "print", "OK")
```
