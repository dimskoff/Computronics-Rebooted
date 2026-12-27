package pl.asie.computronics.oc;

import li.cil.oc.api.network.EnvironmentHost;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SelfDestructFuseTest {
    private int changes;
    private final EnvironmentHost host = new EnvironmentHost() {
        public Level getEnvironmentLevel() { return null; }
        public double xPosition() { return 0; }
        public double yPosition() { return 0; }
        public double zPosition() { return 0; }
        public void markChanged() { changes++; }
    };

    @Test
    void expiresExactlyOnceOnRequestedTickAndSavesDisarmedState() {
        var fuse = new SelfDestructFuse(host);
        assertEquals(1.0, fuse.start(1, 0)[0]);
        for (int tick = 1; tick < 20; tick++) assertFalse(fuse.tick());
        assertEquals(0.05, fuse.time()[0]);
        assertTrue(fuse.tick());
        assertFalse(fuse.isRunning());
        assertFalse(fuse.tick());
        assertEquals(2, changes);
        var saved = new CompoundTag();
        fuse.save(saved);
        var restored = new SelfDestructFuse(host);
        restored.load(saved);
        assertFalse(restored.tick());
    }

    @Test
    void minimumDelayAndPendingStateSurviveReload() {
        var fuse = new SelfDestructFuse(host);
        assertEquals(0.1, fuse.start(0, 2)[0]);
        assertEquals(-1, fuse.start(1, 0)[0]);
        assertFalse(fuse.tick());
        var saved = new CompoundTag();
        fuse.save(saved);
        var restored = new SelfDestructFuse(host);
        restored.load(saved);
        assertTrue(restored.tick());
        assertFalse(restored.tick());
    }
}
