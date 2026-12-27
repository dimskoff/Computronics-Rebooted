package pl.asie.computronics.client.peripheral;

import com.mojang.text2speech.Narrator;
import net.minecraft.core.BlockPos;
import pl.asie.computronics.Computronics;

import java.util.LinkedHashMap;
import java.util.function.Supplier;

/** A stop packet belongs to one source. Never clear a shared system narrator. */
final class SpeechVoices {
    private static final int LIMIT = 8;
    private final LinkedHashMap<BlockPos, Narrator> voices = new LinkedHashMap<>(LIMIT, 0.75f, true);
    private final Supplier<Narrator> factory;

    SpeechVoices(Supplier<Narrator> factory) {
        this.factory = factory;
    }

    void say(BlockPos pos, String text) {
        Narrator voice = voices.get(pos);
        if (voice == null) {
            if (voices.size() == LIMIT) {
                voice = voices.pollFirstEntry().getValue();
                voice.clear();
            } else {
                voice = factory.get();
            }
            voices.put(pos.immutable(), voice);
        }
        if (voice.active()) voice.say(text, false);
    }

    void stop(BlockPos pos) {
        Narrator voice = voices.get(pos);
        if (voice != null) voice.clear();
    }

    void close() {
        while (!voices.isEmpty()) {
            Narrator voice = voices.pollFirstEntry().getValue();
            try {
                try {
                    voice.clear();
                } finally {
                    voice.destroy();
                }
            } catch (RuntimeException | LinkageError error) {
                Computronics.LOGGER.warn("Could not release speech voice", error);
            }
        }
    }
}
