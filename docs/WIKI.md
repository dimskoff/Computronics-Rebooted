# Computronics: Rebooted for Minecraft 1.21.1

## Reference for 2.0.2

When many machines load together, OpenComputers components can appear over several
ticks. Each dimension allows about 12 ms of Computronics network joins per server
tick. A single join can take longer. Wait for the expected components before
starting automation. Events emitted before connection are not replayed.

* [English in-game manual](../src/main/resources/assets/computronics/doc/en_us/computronics/index.md)
* [Руководство на русском](../src/main/resources/assets/computronics/doc/ru_ru/computronics/index.md)
* [Callback index with source links](CALLBACKS.md)
* [Configuration](CONFIGURATION.md) and [example files](../default_configs/)
* [Changes by version](../changelog.md)

The [previous wiki](https://github.com/dimskoff/Computronics-Rebooted/blob/f942040f85b2157c80f5ea0d5713cf609ebfe744/docs/WIKI.md)
is archived for comparison. Several of its example methods and settings were never implemented.
Use the manual pages above for this build. Inspect a connected component from OpenOS with
`component.methods(address)` and `component.doc(address, method)`.

## Before upgrading a world

1. Stop the server and back up the entire save, including `computronics/tapes/`, OC disks and server settings.
2. Start a copy with one OpenComputers JAR and one Computronics JAR. Keep client and server versions aligned.
3. Check panel parts and wiring after a chunk reload, tape labels and head positions after ejection, and scripts that read signals.
4. To roll back, restore the original mods and the matching world backup together. Parts previously removed by a save in beta.2 or beta.3 require an older backup.

## Migration notes

### Panels and wires

[Panels](../src/main/resources/assets/computronics/doc/en_us/computronics/block/control_panel.md)
use stable part IDs. Map beta.1 zero-based coordinates to an ID with
`local id = panel.findComponent(x+1, y+1)`. Check for nil before calling
`panel.setState(id, state)`, `panel.setColor(id, rgb)` or `panel.press(id)`.
`getElements()` aliases `getComponents()`. The current `reset()` changes outputs and keeps parts installed.
The default software update limit is shared by the panel's writers and allows 20 updates in 20 server ticks.
On `nil, "panel update limit reached"`, wait before retrying and skip unchanged values.
Wire endpoints are reconciled when both chunks are loaded.

### Tape drives

The [Computronics drive](../src/main/resources/assets/computronics/doc/en_us/computronics/block/tape_drive.md)
uses raw DFPWM, 32,768 Hz at normal speed and 4,096 bytes/s. Its Lua method
`stop()` keeps the head position. In the yellow disk utility, `tape pause` keeps the position
and `tape stop` also rewinds. OpenComputers 1.9.5 has a different drive with the same component
name, 48,000 Hz and a different file format. Keep each mod's media with its own drive.
Use `tape --address=<address> play` to choose a drive. Check the address before any write or wipe.

```lua
local component = require("component")
for address in component.list("tape_drive", true) do
  local drive = component.proxy(address)
  print(address, drive.getState(), drive.getSpeed and "getSpeed available" or "no getSpeed")
end
```

### Recording and recovery

With multiple drives connected, select the target by address for writing, wiping or
changing labels. The updated utility uses `getMediaToken()` when available. It passes
the insertion token to `seek(offset, token)` and `write(data, token)`. Removing the
tape or reloading the drive invalidates that token. Older drives without this method
cannot detect a fast cassette swap.

A single background worker starts saving after 40 idle ticks or 600 ticks of continuous
changes. World save, ejection and shutdown still flush outstanding changes. A large
batch of recent writes can delay a save. The worker shares the tape's lock with readers.
A disk error before staging is complete can still lose the latest changes on shutdown.

Keep the entire `computronics/tapes` directory together. A completed write awaiting
replacement uses `.bin.pending`. The loader retries replacement on the next access.
A `.tmp` file may be incomplete and is never loaded automatically. If the server logs
a final write failure, stop editing the tape and check disk space and permissions.
Restore a consistent backup if necessary.

### Events and drivers

* `tape_inserted` and `tape_removed` contain the event name and local address.
* The T3 modem emits `modem_message, localAddress, remoteAddress, port, distance, ...`. Remove any workaround for a repeated local address. Query `maxPacketSize()` on the installed modem. The OC limit also applies.
* Radar blocks and upgrades expose `getItems`. A successful scan shares the radar's cooldown and energy budget.
* The camera upgrade supports `distanceUp` and `distanceDown` with optional x and z offsets from −1 to 1. Check the direction convention when porting legacy scripts.
* The rack light board exposes the `light_count` property alongside `getLightCount()`. The switch board limits signals per switch. State changes still apply during the cooldown.

### Configuration

Restart after changing device switches. Disabled devices keep their registry entries and recipes so existing worlds can still load. The co-processor speed multiplier is reserved. The client speech volume multiplier can mute the system narrator at zero. Positive settings use the system volume.
