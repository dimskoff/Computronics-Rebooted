# Tape Drive

The **Tape Drive** is an industrial audio and binary storage device capable of interfacing with magnetic audio tapes. It connects to the OpenComputers network via cables or by placing it adjacent to a computer.

The component is called `tape_drive`. If both OpenComputers and Computronics drives are connected, use `tape --address=<address> play` or `component.proxy(address)` to select the correct one. Computronics uses its own [tapes](../item/tape.md) and DFPWM at 32,768 Hz.

When more than one drive is connected, select a drive with `--address=<address>` for write, wipe and label changes. On Computronics drives, `getMediaToken()` returns a token for the current insertion. Pass it as the optional second argument to `write(data, token)` or `seek(offset, token)`. Removing, reinserting or reloading the tape invalidates the token. A stale token returns `nil, "tape changed"` and leaves the new medium untouched.

## Operation

Right-click with a tape to insert it. Right-click with an empty hand to remove it. The drive emits `tape_inserted` and `tape_removed` with its address.

## Component methods

- `isReady()` checks whether a tape is inserted. `isEnd()` is true at the end or without a tape.
- `getSize()` and `getPosition()` return the capacity and head position in bytes.
- `seek(offset)` moves the head by a signed byte count and returns the actual movement.
- `read()` returns a byte from 0 to 255 or `nil` at the end. `read(count)` returns a binary string of up to 262,144 bytes, empty at the end.
- `write(data)` writes a byte or binary string and returns the number of bytes written. Check for a short write when the tape fills up.
- `getState()` returns `STOPPED`, `PLAYING`, `FORWARDING` or `REWINDING`.
- `play()` starts at the head. It returns `false` and a reason if playback cannot start.
- `stop()` keeps the head position. `rewind()` stops and returns to the start. `forward()` fast-forwards until stopped or the end is reached.
- `getSpeed()` and `getVolume()` return numbers. `setSpeed(speed)` accepts 0.25 to 2.0. `setVolume(volume)` clamps to 0.0 through 1.0. Both setters return a boolean.
- `getLabel()` returns the tape label. `setLabel(label)` returns the stored label, limited to 64 characters.
- `eject()` drops the tape in front of the drive.

## OpenOS Program

A built-in `tape` utility program is available on the Computronics loot disk:
```sh
tape play              # Start playback
tape pause             # Pause playback
tape stop              # Stop playback and rewind
tape rewind            # Rewind tape head to 0
tape speed 1.5         # Set playback speed
tape volume 0.8        # Set playback volume
tape label "Backup 1"  # Label the tape
tape write music.dfpwm # Write file to tape
tape wipe              # Erase tape contents
```

## Lua Example

```lua
local component = require("component")
local tape = component.tape_drive

if not tape.isReady() then
  error("Please insert a tape first!")
end

print("Tape Size: " .. tape.getSize() .. " bytes")
tape.rewind()
local data = "Hello Computronics!"
assert(tape.write(data) == #data)
tape.rewind()
print("Read back: " .. tape.read(#data))
```
