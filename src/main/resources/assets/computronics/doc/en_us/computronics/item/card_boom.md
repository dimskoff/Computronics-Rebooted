# Self-Destruct Card

The `self_destruct` component triggers an in-game explosion at the host. The server controls blast strength, block damage and minimum delay.

- `start([seconds])` arms the timer and returns the actual delay in seconds. The default is 5. If already armed, it returns −1 and a reason.
- `time()` returns the remaining seconds or −1 when idle.

A neighbouring computer's start or stop signal resets the countdown.

```lua
print(require("component").self_destruct.time())
```
