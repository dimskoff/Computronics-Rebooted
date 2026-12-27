package pl.asie.computronics;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import pl.asie.computronics.audio.DFPWM;
import pl.asie.computronics.tape.TapeStorage;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

public class TapeStorageTest {
    @TempDir
    Path dir;

    @BeforeEach
    void setup() {
        TapeStorage.setStorageDirectory(dir);
    }

    @AfterEach
    void teardown() {
        TapeStorage.shutdown();
    }

    @Test
    public void readWriteAtPosition() {
        TapeStorage storage = TapeStorage.get("rw", 1024);
        Assertions.assertNotNull(storage);
        Assertions.assertEquals(1024, storage.getCapacity());

        byte[] hello = "Hello Computronics!".getBytes(StandardCharsets.UTF_8);
        Assertions.assertEquals(hello.length, storage.write(10, hello));
        Assertions.assertArrayEquals(hello, storage.read(10, hello.length));
        Assertions.assertEquals('H', storage.readByte(10));
    }

    @Test
    public void boundsAreRespected() {
        TapeStorage storage = TapeStorage.get("bounds", 100);
        Assertions.assertEquals(5, storage.write(95, new byte[10]));
        Assertions.assertEquals(0, storage.write(100, new byte[10]));
        Assertions.assertEquals(0, storage.read(100, 10).length);
        Assertions.assertEquals(-1, storage.readByte(-1));
    }

    @Test
    public void persistsOnSaveAndNeverTruncates() throws IOException {
        TapeStorage storage = TapeStorage.get("persist", 64);
        storage.write(0, new byte[]{1, 2, 3});
        TapeStorage.saveAll();
        Path file = dir.resolve("tape_persist.bin");
        Assertions.assertTrue(Files.exists(file));
        Assertions.assertEquals(64, Files.size(file));

        TapeStorage.shutdown();
        TapeStorage.setStorageDirectory(dir);
        TapeStorage reloaded = TapeStorage.get("persist", 16); // capacity shrank in config
        Assertions.assertEquals(64, reloaded.getCapacity());
        Assertions.assertArrayEquals(new byte[]{1, 2, 3}, reloaded.read(0, 3));
    }

    @Test
    public void changingWorldFlushesThePreviousCacheOnly() throws IOException {
        TapeStorage.get("shared", 8).write(0, new byte[]{27});
        TapeStorage.setStorageDirectory(dir.resolve("other"));
        Assertions.assertEquals(27, Files.readAllBytes(dir.resolve("tape_shared.bin"))[0]);
        Assertions.assertEquals(0, TapeStorage.get("shared", 8).readByte(0));
    }

    @Test
    public void unreadableTapeIsNotCachedAsBlankMedia() throws IOException {
        Path target = dir.resolve("tape_bad.bin");
        Files.createDirectory(target);
        Assertions.assertNull(TapeStorage.get("bad", 8));
        Files.delete(target);
        Files.write(target, new byte[]{42});
        Assertions.assertEquals(42, TapeStorage.get("bad", 8).readByte(0));
    }

    @Test
    public void failedFlushKeepsDataForRetryAndSuccessfulEjectionReleasesIt() throws IOException {
        TapeStorage tape = TapeStorage.get("retry", 16);
        tape.write(0, new byte[]{15});
        Path tmp = Files.createDirectory(dir.resolve("tape_retry.bin.tmp"));
        TapeStorage.flush("retry", true);
        Assertions.assertSame(tape, TapeStorage.get("retry", 16));
        Files.delete(tmp);
        TapeStorage.flush("retry", true);
        TapeStorage reloaded = TapeStorage.get("retry", 16);
        Assertions.assertNotSame(tape, reloaded);
        Assertions.assertEquals(15, reloaded.readByte(0));
    }

    @Test
    public void shorterMediaPreserveBackingDataPastTheItemCapacity() throws IOException {
        Path target = dir.resolve("tape_large.bin");
        Files.write(target, new byte[]{1, 2, 3, 4});
        TapeStorage tape = TapeStorage.get("large", 2);
        Assertions.assertEquals(1, tape.write(1, new byte[]{5, 6}, 1));
        TapeStorage.flush("large", true);
        Assertions.assertArrayEquals(new byte[]{1, 5, 3, 4}, Files.readAllBytes(target));
    }

    @Test
    void interruptedReplacementRecoversOnlyCompletePendingBytes() throws IOException {
        Path target = dir.resolve("tape_resume.bin");
        Path pending = dir.resolve("tape_resume.bin.pending");
        Files.write(target, new byte[]{1, 2, 3});
        Files.write(pending, new byte[]{4, 5, 6});
        Files.write(dir.resolve("tape_resume.bin.tmp"), new byte[]{7});
        Assertions.assertArrayEquals(new byte[]{4, 5, 6}, TapeStorage.get("resume", 3).read(0, 3));
        Assertions.assertArrayEquals(new byte[]{4, 5, 6}, Files.readAllBytes(target));
        Assertions.assertFalse(Files.exists(pending));
    }

    @Test
    void failedReplacementSurvivesShutdownAndWorldChange() throws IOException {
        TapeStorage tape = TapeStorage.get("locked", 8);
        tape.write(0, new byte[]{30});
        Path target = Files.createDirectory(dir.resolve("tape_locked.bin"));
        TapeStorage.saveAll();
        tape.write(0, new byte[]{71});
        TapeStorage.shutdown();
        TapeStorage.setStorageDirectory(dir.resolve("other"));
        Assertions.assertEquals(0, TapeStorage.get("locked", 8).readByte(0));
        Files.delete(target);
        TapeStorage.setStorageDirectory(dir);
        Assertions.assertEquals(71, TapeStorage.get("locked", 8).readByte(0));
    }

    @Test
    void failedStagingOnShutdownRetriesWithUniqueTempFile() throws IOException {
        TapeStorage.get("busy", 8).write(0, new byte[]{9});
        Files.createDirectory(dir.resolve("tape_busy.bin.tmp"));
        TapeStorage.shutdown();
        TapeStorage.setStorageDirectory(dir);
        Assertions.assertEquals(9, TapeStorage.get("busy", 8).readByte(0));
    }

    @Test
    void cachedTapeCanGrowWithoutDiscardingUnflushedBytes() {
        var small = TapeStorage.get("grow", 4);
        small.write(0, new byte[]{25});
        var large = TapeStorage.get("grow", 8);
        Assertions.assertSame(small, large);
        Assertions.assertEquals(25, large.readByte(0));
        Assertions.assertEquals(1, large.write(7, new byte[]{60}));
        Assertions.assertEquals(60, small.readByte(7));
    }

    @Test
    void idleWritebackSavesWithoutWorldSaveAndDoesNotLoseLaterEdits() throws Exception {
        TapeStorage tape = TapeStorage.get("background", 64);
        tape.write(0, new byte[]{11});
        Path file = dir.resolve("tape_background.bin");
        for (int i = 0; i < 39; i++) TapeStorage.tick();
        Assertions.assertFalse(Files.exists(file));
        TapeStorage.tick();
        for (int n = 0; n < 500 && !Files.exists(file); n++) Thread.sleep(10);
        Assertions.assertEquals(11, Files.readAllBytes(file)[0]);
        tape.write(0, new byte[]{22});
        for (int i = 0; i < 40; i++) TapeStorage.tick();
        tape.write(0, new byte[]{33});
        TapeStorage.shutdown();
        Assertions.assertEquals(33, Files.readAllBytes(file)[0]);
    }

    @Test
    void queuedWriterCannotOverwriteNewWorldOrReopenedTape() throws Exception {
        for (int i = 1; i <= 16; i++) {
            var tape = TapeStorage.get("reopen", 64 * 1024);
            tape.write(0, new byte[]{(byte) i});
            for (int n = 0; n < 40; n++) TapeStorage.tick();
            TapeStorage.flush("reopen", true);
        }
        TapeStorage.setStorageDirectory(dir.resolve("other"));
        TapeStorage.get("reopen", 32).write(0, new byte[]{42});
        TapeStorage.shutdown();
        Assertions.assertEquals(16, Files.readAllBytes(dir.resolve("tape_reopen.bin"))[0]);
        Assertions.assertEquals(42, Files.readAllBytes(dir.resolve("other/tape_reopen.bin"))[0]);
    }

    @Test
    public void maliciousIdCannotEscapeFolder() {
        TapeStorage storage = TapeStorage.get("../../evil", 8);
        storage.write(0, new byte[]{1});
        TapeStorage.saveAll();
        Assertions.assertTrue(Files.exists(dir.resolve("tape_______evil.bin")));
    }

    @Test
    public void dfpwmRoundTripTracksSignal() {
        // 1 second of a 440 Hz sine at 32768 Hz
        byte[] pcm = new byte[32768];
        for (int i = 0; i < pcm.length; i++) {
            pcm[i] = (byte) Math.round(Math.sin(2 * Math.PI * 440 * i / 32768.0) * 100);
        }
        byte[] encoded = new DFPWM().encode(pcm);
        Assertions.assertEquals(4096, encoded.length);
        byte[] decoded = new DFPWM().decode(encoded);
        Assertions.assertEquals(pcm.length, decoded.length);

        // decoded signal must correlate strongly with the source (allowing for filter delay)
        double best = 0;
        for (int lag = 0; lag < 32; lag++) {
            double dot = 0, a = 0, b = 0;
            for (int i = 1000; i < pcm.length - 64; i++) {
                dot += pcm[i] * decoded[i + lag];
                a += pcm[i] * pcm[i];
                b += decoded[i + lag] * decoded[i + lag];
            }
            best = Math.max(best, dot / Math.sqrt(a * b));
        }
        Assertions.assertTrue(best > 0.9, "correlation too low: " + best);
    }

    @Test
    public void dfpwmSilenceIsQuiet() {
        byte[] alternating = new byte[512];
        java.util.Arrays.fill(alternating, (byte) 0x55); // 0101... = silence in DFPWM
        byte[] out = new DFPWM().decode(alternating);
        int max = 0;
        for (int i = 256; i < out.length; i++) max = Math.max(max, Math.abs(out[i]));
        Assertions.assertTrue(max < 20, "silence too loud: " + max);
    }

    @Test
    public void streamedDfpwmMatchesOpenComputersReference() throws Exception {
        // Same deterministic input and legacy decoder checksum as OC DfpwmCompatibilityTest.
        DFPWM decoder = new DFPWM();
        var digest = java.security.MessageDigest.getInstance("SHA-256");
        for (int offset = 0; offset < 4096; offset += 1024) {
            byte[] packet = new byte[1024];
            for (int i = offset; i < offset + packet.length; i++) {
                packet[i - offset] = (byte) (i * 73 + (i >>> 3) * 19);
            }
            digest.update(decoder.decode(packet));
        }
        Assertions.assertEquals("5de3198bde8b415ec9831a1e9ec11842b5e9f4011870cd27f3c196c1989a32c3",
                java.util.HexFormat.of().formatHex(digest.digest()));
    }
}
