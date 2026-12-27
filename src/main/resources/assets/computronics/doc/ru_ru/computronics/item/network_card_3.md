# Сетевая карта третьего уровня

Проводной `modem` поддерживает до 64 открытых портов. В серверной стойке подключите карту к шине через меню стойки.

- `open(port)`, `close([port])` и `isOpen(port)` управляют портами 1–65535. Вызов `close()` закрывает все порты.
- `send(address, port, ...)` и `broadcast(port, ...)` передают собственный адрес карты. Если энергии не хватает, возвращают `false` и причину.
- `maxOpenPorts()` возвращает 64. `isWired()` возвращает true, `isWireless()` возвращает false.
- `maxPacketSize()` возвращает меньший из лимитов `jumboFramesMaxPacketSize` в Computronics и `misc.maxNetworkPacketSize` в OC. По умолчанию это 65536 и 8192 байта соответственно. OC учитывает служебные байты и ограничивает количество частей пакета.
- `setWakeMessage(message[, fuzzy])` возвращает прежнее сообщение и флаг. Передайте `nil` для отключения. Первая часть пакета должна совпадать целиком. При `fuzzy` равном true разрешены дополнительные части. Пробуждение работает и на закрытых портах. Текущие параметры читает `getWakeMessage()`.

Приём на открытом порту вызывает `modem_message(localAddress, remoteAddress, port, distance, ...)`. Для проводной связи расстояние равно нулю.

```lua
local modem = require("component").modem
modem.open(42)
print(modem.maxPacketSize())
modem.broadcast(42, "hello")
```
