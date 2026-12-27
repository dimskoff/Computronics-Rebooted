# Rack Detonator Board

The `server_destruct` component triggers an in-game explosion at the rack. The server controls blast strength and block damage separately from the self-destruct card.

- `start([seconds])` arms the timer and returns its delay in seconds. The default is 5. If already armed, it returns −1 and a reason.
- `time()` returns seconds remaining, or −1 when idle.

A neighbouring computer's start or stop signal resets the countdown.

```lua
print(require("component").server_destruct.time())
```
