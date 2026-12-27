--[[ tape program, provides basic tape modification and access tools
Authors: Bizzycola and Vexatos
]]
local component = require("component")
local fs = require("filesystem")
local shell = require("shell")
local term = require("term")

local args, options = shell.parse(...)

if not component.isAvailable("tape_drive") then
  io.stderr:write("This program requires a tape drive to run.")
  return
end

local function printUsage()
  print("Usage:")
  print(" - 'tape play' to start playing a tape")
  print(" - 'tape pause' to pause playing the tape")
  print(" - 'tape stop' to stop playing and rewind the tape")
  print(" - 'tape rewind' to rewind the tape")
  print(" - 'tape wipe' to wipe any data on the tape and erase it completely")
  print(" - 'tape label [name]' to label the tape, leave 'name' empty to get current label")
  print(" - 'tape speed <speed>' to set the playback speed. Needs to be between 0.25 and 2.0")
  print(" - 'tape volume <volume>' to set the volume of the tape. Needs to be between 0.0 and 1.0")
  print(" - 'tape write <path/of/audio/file>' to write to the tape from a file")
  print(" - 'tape write <URL>' to write from a URL")
  print("Other options:")
  print(" '--address=<address>' to use a specific tape drive")
  print(" '--b=<bytes>' to specify the size of the chunks the program will write to a tape")
  print(" '--t=<timeout>' to specify a custom maximum timeout in seconds when writing from a URL")
  print(" '-y' to not ask for confirmation before starting to write")
  return
end

local function getTapeDrive()
  --Credits to gamax92 for this
  local tape
  if options.address then
    if type(options.address) ~= "string" then
      io.stderr:write("'address' may only be a string.")
      return
    end
    local fulladdr = component.get(options.address)
    if fulladdr == nil then
      io.stderr:write("No component at this address.")
      return
    end
    if component.type(fulladdr) ~= "tape_drive" then
      io.stderr:write("No tape drive at this address.")
      return
    end
    tape = component.proxy(fulladdr)
  else
    tape = component.tape_drive
  end
  return tape
  --End of gamax92's part
end

local writing = args[1] == "write" or args[1] == "wipe" or (args[1] == "label" and args[2])
if writing and not options.address then
  local first
  for address in component.list("tape_drive", true) do
    if first then
      io.stderr:write("Multiple tape drives. Select a drive with --address=<address>.\n")
      return
    end
    first = address
  end
end

local tape = getTapeDrive()
if not tape then return end

if not tape.isReady() then
  io.stderr:write("The tape drive does not contain a tape. Select another with --address=<address>.\n")
  return
end

-- Newer OpenComputers versions also provide a tape_drive. The two drives
-- use different media and sample rates, but share the basic callbacks.
if not options.address and tape.address then
  print("Using drive " .. tape.address .. " (select another with --address=<address>)")
end

local function label(name)
  if not name then
    local current = tape.getLabel() or ""
    print(current == "" and "Tape is currently not labeled." or "Tape is currently labeled: " .. current)
    return
  end
  local ok, reason = tape.setLabel(name)
  if not ok then
    io.stderr:write((reason or "Could not set tape label") .. "\n")
    return
  end
  print("Tape label set to " .. (tape.getLabel() or ""))
end

local function rewind()
  local moved, reason = tape.seek(-tape.getSize())
  if not moved then
    io.stderr:write((reason or "Could not rewind tape") .. "\n")
    return
  end
  print("Rewound tape")
end

local function play()
  if tape.getState():upper() == "PLAYING" then
    print("Tape is already playing")
    return
  end
  local ok, reason = tape.play()
  if ok then
    print("Tape started")
  else
    io.stderr:write((reason or "Could not start tape playback") .. "\n")
  end
end

local function stop()
  tape.stop()
  rewind()
end

local function pause()
  tape.stop()
  print("Tape paused")
end

local function speed(sp)
  local s = tonumber(sp)
  if not s or not (s >= 0.25 and s <= 2) then
    io.stderr:write("Speed needs to be a number between 0.25 and 2.0\n")
    return
  end
  tape.setSpeed(s)
  print("Playback speed set to " .. sp)
end

local function volume(vol)
  local v = tonumber(vol)
  if not v or not (v >= 0 and v <= 1) then
    io.stderr:write("Volume needs to be a number between 0.0 and 1.0\n")
    return
  end
  tape.setVolume(v)
  print("Volume set to " .. vol)
end

local function confirm(msg)
  if options.y then return true end
  print(msg)
  print("Type `y` to confirm, `n` to cancel.")
  while true do
    local response = io.read()
    if not response or response:lower():sub(1, 1) == "n" then
      print("Canceled.")
      return false
    end
    if response:lower():sub(1, 1) == "y" then return true end
  end
end

-- Only Computronics provides an insertion token. Older and native OC drives
-- keep their original one-argument callbacks.
local token
if writing and tape.getMediaToken then
  token = tape.getMediaToken()
  if not token then
    io.stderr:write("Tape is no longer present.\n")
    return
  end
end

local function seekForWrite(offset)
  if token then return tape.seek(offset, token) end
  return tape.seek(offset)
end

local function writeChunk(bytes)
  if not tape.isReady() then return nil, "Tape was removed during writing." end
  local written, reason
  if token then written, reason = tape.write(bytes, token)
  else written, reason = tape.write(bytes) end
  if written ~= #bytes then
    return nil, reason or ("Only %s of %d bytes written."):format(tostring(written), #bytes)
  end
  return written
end

local function wipe()
  if not confirm("Are you sure you want to wipe this tape?") then return end
  local capacity = tape.getSize()
  tape.stop()
  local moved, reason = seekForWrite(-capacity)
  if not moved then
    io.stderr:write((reason or "Could not rewind tape") .. "\n")
    return
  end
  local silence = string.rep(string.char(170), 8192)
  for offset = 0, capacity - 1, #silence do
    local written, message = writeChunk(silence:sub(1, capacity - offset))
    if not written then
      io.stderr:write(message .. "\n")
      return
    end
  end
  local rewound, err = seekForWrite(-capacity)
  if not rewound then io.stderr:write((err or "Could not rewind tape") .. "\n") return end
  print("Done.")
end

local function connect(request, timeout, uptime)
  local deadline = uptime() + timeout
  while true do
    local connected, reason = request.finishConnect()
    if connected then break end
    if connected == nil then error(reason or "Connection failed", 0) end
    if uptime() >= deadline then error("Connection timed out", 0) end
    os.sleep(0.1)
  end
  local status, message, headers = request.response()
  if not status or status < 200 or status >= 300 then
    error(("HTTP %s %s"):format(tostring(status), message or "No response"), 0)
  end
  for key, values in pairs(headers or {}) do
    if key:lower() == "content-length" then
      return tonumber(type(values) == "table" and values[1] or values)
    end
  end
end

local function writeTape(path)
  if not path or path == "" then
    io.stderr:write("Usage: tape write <path or URL>\n")
    return
  end
  local block = tonumber(options.b or 2048)
  if not block or block < 1 or block % 1 ~= 0 then
    io.stderr:write("Option --b must be a positive integer.\n")
    return
  end
  local remote = path:match("^https?://") ~= nil
  local timeout = tonumber(options.t or 5)
  if remote and (not timeout or not (timeout > 0 and timeout < math.huge)) then
    io.stderr:write("Option --t must be a positive number of seconds.\n")
    return
  end
  if remote and not component.isAvailable("internet") then
    io.stderr:write("This command requires an internet card.\n")
    return
  end
  if not confirm("Are you sure you want to write to this tape?") then return end

  local file
  local ok, reason = pcall(function()
    local size, read, uptime
    if remote then
      uptime = require("computer").uptime
      file = assert(component.internet.request(path))
      size = connect(file, timeout, uptime)
      read = function(n) return file.read(n) end
    else
      path = shell.resolve(path)
      file = assert(io.open(path, "rb"))
      size = fs.size(path)
      read = function(n) return file:read(n) end
    end

    local capacity = tape.getSize()
    if size and size > capacity then
      io.stderr:write("Warning: File is too large for tape, shortening file\n")
    end
    local limit = math.min(capacity, size or capacity)
    tape.stop()
    assert(seekForWrite(-capacity))
    local _, y = term.getCursor()
    local total = 0
    local deadline = remote and uptime() + timeout
    while total < limit do
      local bytes, message = read(math.min(block, limit - total))
      if not bytes then
        if message then error(message, 0) end
        if size then error("Unexpected end of input", 0) end
        break
      elseif #bytes == 0 then
        -- The Internet Card returns an empty string while waiting for more data.
        if not remote or uptime() >= deadline then error("Read timed out", 0) end
        os.sleep(0.1)
      else
        total = total + assert(writeChunk(bytes))
        if remote then deadline = uptime() + timeout end
        term.setCursor(1, y)
        term.write(("Written %d of %d bytes... (%.2f %%)"):format(total, limit, 100 * total / limit))
      end
    end
    assert(seekForWrite(-capacity))
  end)
  if file then
    if remote then file.close() else file:close() end
  end
  if ok then
    print("\nDone.")
  else
    io.stderr:write("\nError: " .. tostring(reason) .. "\n")
  end
end

if args[1] == "play" then
  play()
elseif args[1] == "stop" then
  stop()
elseif args[1] == "pause" then
  pause()
elseif args[1] == "rewind" then
  rewind()
elseif args[1] == "label" then
  label(args[2])
elseif args[1] == "speed" then
  speed(args[2])
elseif args[1] == "volume" then
  volume(args[2])
elseif args[1] == "write" then
  writeTape(args[2])
elseif args[1] == "wipe" then
  wipe()
else
  printUsage()
end
