package pl.asie.computronics.tape;

import pl.asie.computronics.Computronics;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.Arrays;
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
    private static final int MAX_BYTES = 16 * 1024 * 1024;
    private byte[] data;
    private boolean staged;
    private boolean dirty;

    public static synchronized void setStorageDirectory(Path path) {
        if (storageDirectory != null && !storageDirectory.equals(path)) shutdown();
        storageDirectory = path;
    }

    public static synchronized TapeStorage get(String id, int capacity) {
        if (id == null || id.isEmpty() || storageDirectory == null) return null;
        if (capacity <= 0 || capacity > MAX_BYTES) return null;
        TapeStorage tape = CACHE.computeIfAbsent(file(id), target -> {
            try {
                recover(target);
            } catch (IOException e) {
                Computronics.LOGGER.error("Pending tape write could not be restored for {}", target, e);
                return null;
            }
            try {
                validate(target);
                byte[] loaded = Files.readAllBytes(target);
                // Never truncate an existing tape if the configured capacity shrank.
                return new TapeStorage(target, loaded);
            } catch (NoSuchFileException e) {
                return new TapeStorage(target, new byte[capacity]);
            } catch (IOException e) {
                // A failed read must never turn an existing tape into writable blank media.
                Computronics.LOGGER.error("Failed to load tape {}", target, e);
                return null;
            }
        });
        if (tape != null) tape.ensureCapacity(capacity);
        return tape;
    }

    private synchronized void ensureCapacity(int capacity) {
        if (capacity > data.length) data = Arrays.copyOf(data, capacity);
    }

    private static void validate(Path path) throws IOException {
        var attrs = Files.readAttributes(path, BasicFileAttributes.class, java.nio.file.LinkOption.NOFOLLOW_LINKS);
        if (!attrs.isRegularFile() || attrs.size() > MAX_BYTES) throw new IOException("Invalid tape file: " + path);
    }

    private static Path pending(Path path) {
        return path.resolveSibling(path.getFileName() + ".pending");
    }

    private static void recover(Path target) throws IOException {
        Path pending = pending(target);
        try {
            validate(pending);
        } catch (NoSuchFileException absent) {
            return;
        }
        // Only a fully written file is renamed to .pending. A .tmp may be incomplete.
        if (Files.size(pending) == 0) throw new IOException("Empty pending tape: " + pending);
        replace(pending, target);
        Computronics.LOGGER.info("Recovered interrupted tape write for {}", target);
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
        for (TapeStorage tape : CACHE.values()) {
            tape.finish();
        }
        CACHE.clear();
        storageDirectory = null;
    }

    private TapeStorage(Path target, byte[] data) {
        this.target = target;
        this.data = data;
    }

    public synchronized int getCapacity() {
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
    public synchronized int write(int position, byte[] bytes) {
        return write(position, bytes, data.length);
    }

    /** Respect the inserted item's capacity even if an older backing file was larger. */
    public synchronized int write(int position, byte[] bytes, int limit) {
        if (bytes == null || position < 0 || position >= data.length || limit <= 0) return 0;
        int n = Math.min(limit, Math.min(bytes.length, data.length - position));
        System.arraycopy(bytes, 0, data, position, n);
        if (n > 0) {
            dirty = true;
            staged = false;
        }
        return n;
    }

    private static void replace(Path from, Path to) throws IOException {
        try {
            Files.move(from, to, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException unsupported) {
            Files.move(from, to, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private void commit(boolean freshTemp) throws IOException {
        Path pending = pending(target);
        if (!staged) {
            Files.createDirectories(target.getParent());
            Path tmp = freshTemp ? Files.createTempFile(target.getParent(), target.getFileName() + "-", ".tmp")
                    : target.resolveSibling(target.getFileName() + ".tmp");
            try (FileChannel out = FileChannel.open(tmp, StandardOpenOption.CREATE, StandardOpenOption.WRITE,
                    StandardOpenOption.TRUNCATE_EXISTING, java.nio.file.LinkOption.NOFOLLOW_LINKS)) {
                ByteBuffer buffer = ByteBuffer.wrap(data);
                while (buffer.hasRemaining()) out.write(buffer);
                out.force(true);
            }
            replace(tmp, pending);
            staged = true;
        }
        try {
            replace(pending, target);
        } catch (NoSuchFileException e) {
            staged = false;
            throw e;
        }
        staged = false;
        dirty = false;
    }

    public synchronized void save() {
        if (!dirty) return;
        try {
            commit(false);
        } catch (IOException e) {
            Computronics.LOGGER.error("Failed to save tape {}. Will retry.", target, e);
        }
    }

    private synchronized void finish() {
        if (!dirty) return;
        try {
            // A stale or locked .tmp must not prevent the final write.
            commit(true);
        } catch (IOException e) {
            if (staged) {
                Computronics.LOGGER.warn("Tape {} will be recovered from {} on next access", target, pending(target), e);
            } else {
                Computronics.LOGGER.error("Cannot persist final changes to {}. Check free space and permissions.", target, e);
            }
        }
    }

    private static Path file(String id) {
        // ids are UUIDs we generate; sanitize anyway so a crafted item can't escape the folder
        String safe = id.replaceAll("[^A-Za-z0-9-]", "_");
        return storageDirectory.resolve("tape_" + safe + ".bin");
    }
}
