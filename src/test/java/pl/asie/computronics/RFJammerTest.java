package pl.asie.computronics;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import pl.asie.computronics.network.RFJammerManager;

public class RFJammerTest {

    @Test
    void restoredPowerUsesTheSameBoundsAsLiveSettings() {
        Assertions.assertEquals(10.0, RFJammerManager.clampPower(Double.NaN));
        Assertions.assertEquals(1.0, RFJammerManager.clampPower(-1.0));
        Assertions.assertEquals(100.0, RFJammerManager.clampPower(Double.POSITIVE_INFINITY));
        Assertions.assertEquals(32.75, RFJammerManager.clampPower(32.75));
    }

    @Test
    public void testJammerManagerInstance() {
        RFJammerManager manager = RFJammerManager.INSTANCE;
        Assertions.assertNotNull(manager);

        // Without active jammers, data passes uncorrupted
        Object[] original = new Object[]{"Ping 123", 42};
        Object[] result = manager.applyJamming(null, null, 100, original);
        Assertions.assertArrayEquals(original, result);
    }
}
