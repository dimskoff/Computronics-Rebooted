package pl.asie.computronics.oc.environment;

import com.typesafe.config.ConfigFactory;
import li.cil.oc.api.component.RackBusConnectable;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class NetworkCardTest {
    @Test
    void modemSignalLeavesRoomForTheAddressInsertedByOC() {
        byte[] binary = {0, 1, -1};
        assertArrayEquals(new Object[]{"modem_message", "remote", 42, 0.0, binary, null, 123},
                EnvironmentNetworkCardTier3.modemSignal("remote", 42, new Object[]{binary, null, 123}));
        assertArrayEquals(new Object[]{"modem_message", "remote", 42, 0.0},
                EnvironmentNetworkCardTier3.modemSignal("remote", 42, null));
    }

    @Test
    void wakeMessageRequiresExactFirstPartAndFuzzyAllowsExtraParts() {
        byte[] wake = "старт".getBytes(StandardCharsets.UTF_8);
        assertTrue(EnvironmentNetworkCardTier3.matchesWake("старт", false, new Object[]{wake}));
        assertTrue(EnvironmentNetworkCardTier3.matchesWake("старт", true, new Object[]{wake, 1}));
        assertFalse(EnvironmentNetworkCardTier3.matchesWake("старт", false, new Object[]{"старт", 1}));
        assertFalse(EnvironmentNetworkCardTier3.matchesWake("старт", true, new Object[]{"рестарт"}));
        assertFalse(EnvironmentNetworkCardTier3.matchesWake(null, true, new Object[]{wake}));
        assertFalse(EnvironmentNetworkCardTier3.matchesWake("старт", true, new Object[0]));
    }

    @Test
    void advertisedSizeRespectsBothPacketLimits() {
        var oc = ConfigFactory.parseString("misc.maxNetworkPacketSize = 8192");
        assertEquals(8192, EnvironmentNetworkCardTier3.packetLimit(65536, oc));
        assertEquals(4096, EnvironmentNetworkCardTier3.packetLimit(4096, oc));
        assertEquals(65536, EnvironmentNetworkCardTier3.packetLimit(65536, ConfigFactory.empty()));
    }

    @Test
    void rackCanDiscoverBothNetworkCards() {
        assertTrue(RackBusConnectable.class.isAssignableFrom(EnvironmentNetworkCardTier3.class));
        assertTrue(RackBusConnectable.class.isAssignableFrom(EnvironmentPacketSniffer.class));
    }
}
