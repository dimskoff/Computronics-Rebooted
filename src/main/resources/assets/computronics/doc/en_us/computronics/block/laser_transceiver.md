# Laser Transceiver

Point two transceivers at each other across empty space. The default range is 64 blocks. The block path is scanned every 20 ticks. Entities on that path are checked every tick. Unloaded chunks stop the beam. A detected entity interrupts transmission and triggers `tripwire_triggered(address, name, distance)`.

`laser_transceiver` · `isConnected()` · `getDistance()` · `isBeamBroken()` · `isJammed()`
