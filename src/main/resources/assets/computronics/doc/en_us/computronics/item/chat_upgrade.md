# Chat Upgrade

The `chat_box` component sends and receives chat from the robot or drone's current position.

- `say(message[, distance])` broadcasts nearby. `tell(player, message)` addresses one player in range.
- `setDistance(blocks)` and `getDistance()` control range within the server limit (40 blocks by default).
- `setName(name)` and `getName()` control the prefix.

Nearby player messages trigger `chat_message(address, player, text)`. See the [Chat Box](../block/chat_box.md) for server settings.
