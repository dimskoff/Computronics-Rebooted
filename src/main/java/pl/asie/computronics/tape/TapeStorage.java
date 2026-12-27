package pl.asie.computronics.tape;

import pl.asie.computronics.Computronics;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.Map;

/**
 * Raw byte storage of one tape, backed by {@code <world>/computronics/tapes/tape_<id>.bin}.
 * <p>
 * The head position is NOT stored here (it belongs to the tape item / drive). Writes only mark the
 * tape dirty; data is flushed by {@link #saveAll()} on world save and server stop, instead of
 * rewriting up to 16 MB of file on every {@code write()} call.
 */
public final class TapeStorage {
    private static final Map<Path, TapeStorage> CACHE = new HashMap<>();
    private static Path storageDirectory;

    private final Path target;
    private final byte[] data;
    private boolean dirty;

    public static synchronized void setStorageDirectory(Path path) {
        if (storageDirectory != null && !storageDirectory.equals(path)) shutdown();
        storageDirectory = path;
    }

    public static synchronized TapeStorage get(String id, int capacity) {
        if (id == null || id.isEmpty() || storageDirectory == null) return null;
        return CACHE.computeIfAbsent(file(id), target -> {
            try {
                byte[] loaded = Files.readAllBytes(target);
                // Never truncate an existing tape if the configured capacity shrank.
                return new TapeStorage(target, loaded.length >= capacity ? loaded : java.util.Arrays.copyOf(loaded, capacity));
            } catch (NoSuchFileException e) {
                return new TapeStorage(target, new byte[capacity]);
            } catch (IOException e) {
                // A failed read must never turn an existing tape into writable blank media.
                Computronics.LOGGER.error("Failed to load tape {}", target, e);
                return null;
            }
        });
    }

    /** Save only an already opened tape. An ejected or unloaded drive need not pin its data. */
    public static synchronized void flush(String id, boolean unload) {
        if (id == null || id.isEmpty() || storageDirectory == null) return;
        Path target = file(id);
        TapeStorage tape = CACHE.get(target);
        if (tape == null) return;
        synchronized (tape) {
            tape.save();
            if (unload && !tape.dirty) CACHE.remove(target);
        }
    }

    /** Flushes every dirty tape to disk. */
    public static synchronized void saveAll() {
        CACHE.values().forEach(TapeStorage::save);
    }

    /** Flushes and forgets everything (server stopped / world switched). */
    public static synchronized void shutdown() {
        saveAll();
        CACHE.clear();
        storageDirectory = null;
    }

    private TapeStorage(Path target, byte[] data) {
        this.target = target;
        this.data = data;
    }

    public int getCapacity() {
        return data.length;
    }

    /** Reads up to {@code length} bytes at {@code position}. */
    public synchronized byte[] read(int position, int length) {
        if (position < 0 || position >= data.length || length <= 0) return new byte[0];
        int n = Math.min(length, data.length - position);
        byte[] out = new byte[n];
        System.arraycopy(data, position, out, 0, n);
        return out;
    }

    public synchronized int readByte(int position) {
        if (position < 0 || position >= data.length) return -1;
        return data[position] & 0xFF;
    }

    /** Writes bytes at {@code position}, returns how many fit. */
    public int write(int position, byte[] bytes) {
        return write(position, bytes, data.length);
    }

    /** Respect the inserted item's capacity even if an older backing file was larger. */
    public synchronized int write(int position, byte[] bytes, int limit) {
        if (bytes == null || position < 0 || position >= data.length || limit <= 0) return 0;
        int n = Math.min(limit, Math.min(bytes.length, data.length - position));
        System.arraycopy(bytes, 0, data, position, n);
        if (n > 0) dirty = true;
        return n;
    }

    public synchronized void save() {
        if (!dirty) return;
        try {
            Files.createDirectories(target.getParent());
            Path tmp = target.resolveSibling(target.getFileName() + ".tmp");
            Files.write(tmp, data);
            try {
                Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
            }
            dirty = false;
        } catch (IOException e) {
            Computronics.LOGGER.error("Failed to save tape {}", target, e);
        }
    }

    private static Path file(String id) {
        // ids are UUIDs we generate; sanitize anyway so a crafted item can't escape the folder
        String safe = id.replaceAll("[^A-Za-z0-9-]", "_");
        return storageDirectory.resolve("tape_" + safe + ".bin");
    }
}
