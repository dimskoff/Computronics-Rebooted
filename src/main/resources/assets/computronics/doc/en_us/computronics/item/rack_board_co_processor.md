# Rack Co-Processor

The `co_processor` component exposes the following functions to OpenComputers programs.

- `md5(data)` and `sha256(data)` return digests.
- `crc32(data)` returns a numeric checksum.
- `encrypt(data, key)` returns Base64 data for `decrypt(base64, key)`.
- `generateKey([bytes])` returns a hexadecimal string for 8–64 bytes, default 16.

```lua
print(require("component").co_processor.crc32("hello"))
```
