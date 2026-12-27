# Сопроцессор для стойки

Компонент `co_processor` предоставляет программам OpenComputers следующие функции.

- `md5(data)` и `sha256(data)` вычисляют хеши.
- `crc32(data)` возвращает числовую контрольную сумму.
- `encrypt(data, key)` возвращает данные в формате Base64 для передачи в `decrypt(base64, key)`.
- `generateKey([bytes])` возвращает шестнадцатеричную строку для 8–64 байтов, по умолчанию 16.

```lua
print(require("component").co_processor.crc32("hello"))
```
