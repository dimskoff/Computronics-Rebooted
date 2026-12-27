# Tier 3 Network Card

The wired `modem` accepts up to 64 open ports. In a rack, connect the card to a network bus in the rack menu.

- `open(port)`, `close([port])` and `isOpen(port)` manage ports 1–65535. Calling `close()` closes all ports.
- `send(address, port, ...)` and `broadcast(port, ...)` use the card's own address. They return `false` and a reason if energy is insufficient.
- `maxOpenPorts()` returns 64. `isWired()` returns true and `isWireless()` returns false.
- `maxPacketSize()` returns the smaller of Computronics `jumboFramesMaxPacketSize` and OC `misc.maxNetworkPacketSize`. The defaults are 65536 and 8192 bytes respectively. OC counts packet overhead and also limits the number of parts.
- `setWakeMessage(message[, fuzzy])` returns the previous message and flag. Pass `nil` to disable. The first part must match exactly. Set `fuzzy` to true to permit extra parts. Wake works on closed ports too. Read the setting with `getWakeMessage()`.

An open port emits `modem_message(localAddress, remoteAddress, port, distance, ...)`. Wired distance is zero.

```lua
local modem = require("component").modem
modem.open(42)
print(modem.maxPacketSize())
modem.broadcast(42, "hello")
```
