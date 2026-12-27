# Computronics: Rebooted

An [OpenComputers: Rebooted](https://github.com/PC-Logix/OpenComputers) addon for **Minecraft 1.21.1 / NeoForge**,
continuing the original Computronics by asie and Vexatos.

[Download on CurseForge](https://www.curseforge.com/minecraft/mc-mods/computronics-rebooted) · [GitHub Releases](https://github.com/dimskoff/Computronics-Rebooted/releases) · [Changelog](changelog.md) · [OC callbacks](docs/CALLBACKS.md)

## Install or upgrade to 2.0.2

1. Install Java 21, NeoForge and OpenComputers: Rebooted. See the tested versions below.
2. Stop the game and server. When upgrading, back up the **entire world**, including
   `computronics/tapes`, and keep a copy of your configuration.
3. Put `computronics-2.0.2.jar` in the `mods` folder on the server and each client.
   Remove older Computronics JARs. The sources archive is for developers only.
4. After upgrading, check tape playback, panel wiring and OC addresses on a copy
   of your world before switching your server over.

### Changes since beta.3

- Tape drives recover interrupted saves and support media tokens to detect cassette swaps.
- Panels retain legacy layouts and validate signal links. The default update limit is
  20 writes per panel per 20 ticks. See [configuration](docs/CONFIGURATION.md).
- Large networks connect in stages to reduce server stalls. Wait for the expected
  components before starting automation. Events before connection are not replayed.
- Laser transceivers check crossings every tick. Pocket terminals preserve the configured port.

## Requirements

| | Version |
|---|---|
| Minecraft | 1.21.1 |
| NeoForge | 21.1.x |
| OpenComputers: Rebooted | 1.9.4 or newer |

Tested with NeoForge 21.1.248 and OpenComputers 1.9.4-5 and 1.9.5. A two-client
local multiplayer test covered reconnects and 768 devices on one OC network.
Both runs verified all 256 panel switch states on the guest after the load test.

See the [migration guide](docs/WIKI.md), [English manual](src/main/resources/assets/computronics/doc/en_us/computronics/index.md)
and [руководство на русском](src/main/resources/assets/computronics/doc/ru_ru/computronics/index.md).

## Features

**Blocks (OC components):** Tape Drive, Chat Box, Speech Box, Iron Note Block, Camera, Radar, Entity Detector,
Acoustic Sensor, Weather Station, Laser Transceiver, RF Jammer, Inductive Charger, Analog Gauge, Control Panel, Signal Connector.

**Cards:** Beep Card, Particle (FX) Card, Self-Destructing Card, RF Jammer Card, Tier 3 Network Card, Packet Sniffer.

**Robot / drone upgrades:** Camera, Chat, Radar, Speech and Winch upgrades.

**Server rack mountables:** Light Board, Switch Board, Capacitor Board, Boom Board, Crypto Co-Processor.

**Other:** Pocket Terminal, Control Panel elements (buttons, switches, lamps, 7-segment displays, text) with a Screwdriver,
cassette tapes in four tiers. Recipes use OpenComputers parts (microchips, printed circuit boards, card bases).
Every block and item has a page in the in-game OpenComputers manual (English and Russian).

## Tapes

| Tape | Size | Length (DFPWM, 32,768 Hz) |
|---|---|---|
| Iron | 1 MiB | 4:16 |
| Gold | 2 MiB | 8:32 |
| Diamond | 4 MiB | 17:04 |
| Nether Star | 16 MiB | 68:16 |

Audio is stored as DFPWM at 32768 Hz (4096 bytes per second). Convert any audio file with ffmpeg:

```
ffmpeg -i in.mp3 -ac 1 -ar 32768 -f dfpwm out.dfpwm
```

Copy the file to the computer (e.g. via `wget` with an Internet Card or by placing it in the save's OC disk folder),
then use the `tape` program from the yellow Computronics tape floppy.

```
tape write out.dfpwm
tape label "My Song"
tape play
tape stop
tape rewind
```

OpenComputers 1.9.5 also registers a `tape_drive`. Check the address before writing.
Use `tape --address=<address> play` or `component.proxy(address)`. In the tested versions
the Computronics drive exposes `getSpeed()` and uses 32,768 Hz. The native OC drive uses
48,000 Hz and a different tape format.

## Building

Use JDK 21, the Gradle wrapper and Python 3.11+ for the resource check.

```sh
python scripts/check_resources.py
./gradlew clean build runGameTestServer
./gradlew test runGameTestServer -PocRuntimeJar=/path/to/opencomputers-1.9.5.jar
```

The last command is an optional compatibility run. Compilation uses the bundled
`libs/opencomputers-1.9.4-5.jar`. Gradle adds one OC runtime automatically.
Keep the development mods directory free of extra OC copies. The default and
alternate GameTest runs use separate directories.

## Testing the packaged JAR

After building, run these commands from the repository root with a working graphics driver.
The client test mod uses an isolated flat world in `scripts/client-test/run`. Its first run
creates a panel, wire and tape. The second run reopens the world and checks their state
after changing OC versions. Both clients exit automatically.

```sh
python scripts/check_jar.py
./gradlew -p scripts/client-test runClient
./gradlew -p scripts/client-test runClient -PocRuntimeJar=../opencomputers-1.9.5.jar
```

The client project resolves relative OC paths from the mod root. Back up the entire
world before upgrading a server. See [storage and migration](docs/WIKI.md).

## License

MIT, see [LICENSE](LICENSE).

## Credits

Signal wire and connector textures are based on [Redstone Control](https://github.com/CD4017BE/RedstoneControl) by CD4017BE, MIT License.
