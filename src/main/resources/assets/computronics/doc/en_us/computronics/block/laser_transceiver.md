# Laser Transceiver

Point two transceivers at each other across empty space. The default range is 64 blocks. The link is checked every 20 ticks. Unloaded chunks stop the beam. A detected entity interrupts transmission and triggers `tripwire_triggered(address, name, distance)`. Short crossings between scans can go unnoticed.

`laser_transceiver` · `isConnected()` · `getDistance()` · `isBeamBroken()` · `isJammed()`
