# Magnetic Tapes

**Magnetic Tapes** are high-density removable storage media designed for the [Tape Drive](../block/tape_drive.md). They provide durable sequential binary and audio storage.

## Tiers & Capacities

At 32,768 Hz, DFPWM uses 4,096 bytes per second.

- **Iron Tape** holds 1,048,576 bytes (4:16).
- **Gold Tape** holds 2,097,152 bytes (8:32).
- **Diamond Tape** holds 4,194,304 bytes (17:04).
- **Nether Star Tape** holds 16,777,216 bytes (68:16).

## Usage
1. Insert the tape into a Tape Drive by right-clicking the drive with the tape in hand.
2. Access the tape in OpenOS using the `tape` command or the `tape_drive` Lua component.
3. Label the tape using `tape.setLabel("Backup #1")` or the command `tape label "Backup #1"`.
