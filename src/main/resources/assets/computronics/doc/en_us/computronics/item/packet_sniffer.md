# Packet Sniffer Card

The `packet_sniffer` component counts packets delivered to its OC network node. In a rack, connect it to a bus. No open modem port is required.

- `setFilter(port[, senderPrefix])` counts matching packets only. Port 0 matches all ports. `clearFilter()` removes the filter.
- `setPromiscuous(true)` temporarily ignores the filter. `isPromiscuous()` reports this mode.
- `getBandwidth()` and `getPacketsPerSecond()` report bytes and packets over the last complete 20-tick window.
- `getTotalBytes()` and `getTotalPackets()` report cumulative counts. `resetCounters()` clears both totals and starts a fresh window.

`packet_sniffed(cardAddress, source, destination, port, size, summary)` includes a short preview. The destination of a broadcast is `"broadcast"`. `packetSnifferMaxPacketsPerTick` limits events, while counters continue to advance.

```lua
local event = require("event")
local _, card, src, dst, port, size, summary = event.pull("packet_sniffed")
print(card, src, dst, port, size, summary)
```
