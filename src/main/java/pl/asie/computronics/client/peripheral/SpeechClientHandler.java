package pl.asie.computronics.client.peripheral;

import com.mojang.text2speech.Narrator;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import pl.asie.computronics.Computronics;
import pl.asie.computronics.config.ComputronicsClientConfig;
import pl.asie.computronics.network.SpeechBoxPayload;

public final class SpeechClientHandler {
    private static final SpeechVoices VOICES = new SpeechVoices(Narrator::getNarrator);
    private static boolean failed;

    private SpeechClientHandler() {}

    public static void reset() {
        VOICES.close();
        failed = false;
    }

    public static void handle(SpeechBoxPayload payload) {
        if (failed) return;
        try {
            if (payload.text() == null || payload.text().isEmpty()) {
                VOICES.stop(payload.pos());
                return;
            }

            var player = Minecraft.getInstance().player;
            if (player == null || payload.volume() <= 0.0f
                    || ComputronicsClientConfig.CLIENT.speechBoxVolumeMultiplier.get() <= 0) return;
            double range = payload.range();
            if (player.distanceToSqr(Vec3.atCenterOf(payload.pos())) > range * range) return;
            VOICES.say(payload.pos(), payload.text());
        } catch (RuntimeException | LinkageError error) {
            failed = true;
            Computronics.LOGGER.warn("SpeechBox unavailable until next world load", error);
        }
    }
}
