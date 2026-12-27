package pl.asie.computronics.client.peripheral;

import com.mojang.text2speech.Narrator;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;

import static org.junit.jupiter.api.Assertions.*;

class SpeechVoicesTest {
    private static final class Voice implements Narrator {
        int stops;
        int releases;
        String text;
        public void say(String words, boolean interrupt) { text = words; }
        public void clear() { stops++; }
        public void destroy() { releases++; }
        public boolean active() { return true; }
    }

    @Test
    void stopAndUnloadReleaseOnlyTheExpectedVoices() {
        var created = new ArrayList<Voice>();
        var pool = new SpeechVoices(() -> {
            Voice voice = new Voice();
            created.add(voice);
            return voice;
        });
        pool.stop(BlockPos.ZERO);
        assertTrue(created.isEmpty());
        pool.say(BlockPos.ZERO, "first");
        pool.say(BlockPos.ZERO.above(), "second");
        pool.stop(BlockPos.ZERO);
        assertEquals(1, created.get(0).stops);
        assertEquals(0, created.get(1).stops);
        for (int i = 2; i < 50; i++) pool.say(BlockPos.ZERO.above(i), "voice" + i);
        assertEquals(8, created.size());
        pool.close();
        pool.close();
        assertTrue(created.stream().allMatch(v -> v.releases == 1));
    }
}
