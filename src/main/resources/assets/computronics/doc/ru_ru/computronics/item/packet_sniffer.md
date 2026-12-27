# Карта диагностики сети

Компонент `packet_sniffer` считает пакеты, пришедшие на его сетевой узел OC. В стойке подключите карту к шине. Открывать порт модема не требуется.

- `setFilter(port[, senderPrefix])` включает фильтр по порту и началу адреса отправителя. Порт 0 подходит для всех портов. `clearFilter()` снимает фильтр.
- `setPromiscuous(true)` временно отключает фильтр. `isPromiscuous()` показывает состояние режима.
- `getBandwidth()` и `getPacketsPerSecond()` возвращают число байтов и пакетов за последние полные 20 тиков.
- `getTotalBytes()` и `getTotalPackets()` возвращают суммарные значения. `resetCounters()` обнуляет счётчики и начинает новый интервал.

Событие `packet_sniffed(cardAddress, source, destination, port, size, summary)` содержит краткое описание пакета. Для широковещательного пакета адрес назначения равен `"broadcast"`. Параметр `packetSnifferMaxPacketsPerTick` ограничивает число событий. Счётчики продолжают работать.

```lua
local event = require("event")
local _, card, src, dst, port, size, summary = event.pull("packet_sniffed")
print(card, src, dst, port, size, summary)
```
