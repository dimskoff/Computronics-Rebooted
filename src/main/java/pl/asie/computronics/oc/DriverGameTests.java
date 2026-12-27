package pl.asie.computronics.oc;

import li.cil.oc.api.Driver;
import li.cil.oc.api.Network;
import li.cil.oc.api.network.Component;
import li.cil.oc.api.network.EnvironmentHost;
import li.cil.oc.api.network.ManagedEnvironment;
import li.cil.oc.api.network.Message;
import li.cil.oc.api.network.Visibility;
import li.cil.oc.api.prefab.AbstractManagedEnvironment;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import pl.asie.computronics.block.entity.TileLaserTransceiver;
import pl.asie.computronics.init.ModBlocks;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import pl.asie.computronics.Computronics;
import pl.asie.computronics.init.ModItems;

import java.util.Arrays;

@GameTestHolder(Computronics.MODID)
@PrefixGameTestTemplate(false)
public class DriverGameTests {
    private static final class TestHost extends AbstractManagedEnvironment implements EnvironmentHost {
        private final Level level;
        Object[] signal;
        int starts;
        int received;

        TestHost(Level level) {
            this.level = level;
            setNode(Network.newNode(this, Visibility.Network).create());
            Network.joinNewNetwork(node());
        }

        public Level getEnvironmentLevel() { return level; }
        public double xPosition() { return 0.5; }
        public double yPosition() { return 0.5; }
        public double zPosition() { return 0.5; }
        public void markChanged() {}

        @Override
        public void onMessage(Message message) {
            if ("computer.signal".equals(message.name())) signal = message.data();
            if ("computer.start".equals(message.name())) starts++;
            if ("network.message".equals(message.name())) received++;
        }

        ManagedEnvironment install(ItemStack stack) {
            var environment = Driver.driverFor(stack).createEnvironment(stack, this);
            node().connect(environment.node());
            return environment;
        }
    }

    @GameTest(template = "empty")
    public static void laserForwardsDistinctEqualMessages(GameTestHelper h) {
        BlockPos a = new BlockPos(1, 1, 2), b = new BlockPos(3, 1, 2);
        var laser = ModBlocks.LASER_TRANSCEIVER.get().defaultBlockState();
        h.setBlock(a, laser.setValue(BlockStateProperties.FACING, Direction.EAST));
        h.setBlock(b, laser.setValue(BlockStateProperties.FACING, Direction.WEST));
        var left = (TileLaserTransceiver) h.getBlockEntity(a);
        var right = (TileLaserTransceiver) h.getBlockEntity(b);
        h.runAfterDelay(25, () -> {
            h.assertTrue(Boolean.TRUE.equals(left.isConnected(null, null)[0]), "lasers failed to link");
            TestHost sender = new TestHost(h.getLevel()), receiver = new TestHost(h.getLevel());
            try {
                sender.node().connect(left.node());
                receiver.node().connect(right.node());
                for (int i = 0; i < 2; i++) {
                    var packet = Network.newPacket(sender.node().address(), null, 42, new Object[]{"pulse"});
                    sender.node().sendToReachable("network.message", packet);
                }
                h.assertTrue(receiver.received == 2, "lost a distinct packet with identical payload");
                h.assertTrue(sender.received == 0, "packet bounced back");
                h.destroyBlock(b);
                h.assertTrue(left.getDistance(null, null)[0].equals(-1), "stale distance to removed peer");
            } finally {
                sender.node().remove();
                receiver.node().remove();
            }
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void lightCountPropertyTracksMode(GameTestHelper h) throws Exception {
        TestHost host = new TestHost(h.getLevel());
        var board = host.install(new ItemStack(ModItems.RACK_BOARD_LIGHT.get()));
        try {
            Component lights = (Component) board.node();
            lights.invoke("setMode", null, 5);
            h.assertTrue(Integer.valueOf(42).equals(lights.invoke("light_count", null)[0]), "legacy property not found");
        } finally {
            board.node().remove();
            host.node().remove();
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void modemDeliversPacketsAndHonorsWakeMode(GameTestHelper h) throws Exception {
        TestHost host = new TestHost(h.getLevel());
        var card = host.install(new ItemStack(ModItems.NETWORK_CARD_3.get()));
        try {
            Component modem = (Component) card.node();
            modem.invoke("open", null, 42);
            modem.invoke("setWakeMessage", null, "wake", false);
            var packet = Network.newPacket(host.node().address(), modem.address(), 42, new Object[]{"wake", 123});
            host.node().sendToReachable("network.message", packet);
            // The OC machine inserts the modem address between the name and the remote address.
            h.assertTrue(Arrays.equals(host.signal, new Object[]{"modem_message", host.node().address(), 42, 0.0, "wake", 123}),
                    "wrong modem signal " + Arrays.toString(host.signal));
            h.assertTrue(host.starts == 0, "exact wake accepted extra data");
            Object[] previous = modem.invoke("setWakeMessage", null, "wake", true);
            h.assertTrue(Boolean.FALSE.equals(previous[1]), "expected the previous fuzzy setting");
            modem.invoke("close", null);
            host.signal = null;
            host.node().sendToReachable("network.message", packet);
            h.assertTrue(host.starts == 1 && host.signal == null, "closed port must still accept fuzzy wake only");
        } finally {
            card.node().remove();
            host.node().remove();
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void switchCooldownIsPerSwitchAndDoesNotBlockStateUpdates(GameTestHelper h) throws Exception {
        TestHost host = new TestHost(h.getLevel());
        var board = host.install(new ItemStack(ModItems.RACK_BOARD_SWITCH.get()));
        try {
            Component switches = (Component) board.node();
            switches.invoke("setSwitch", null, 1, true);
            h.assertTrue(Arrays.equals(host.signal, new Object[]{"switch_flipped", 1, true}), "wrong switch signal");
            host.signal = null;
            switches.invoke("setSwitch", null, 1, false);
            if (pl.asie.computronics.config.ComputronicsServerConfig.SERVER.rackSwitchBoardSignalCooldown.get() > 0) {
                h.assertTrue(host.signal == null, "cooldown ignored");
            }
            h.assertTrue(Boolean.FALSE.equals(switches.invoke("getSwitch", null, 1)[0]), "switch state lost");
            switches.invoke("setSwitch", null, 2, true);
            h.assertTrue(Arrays.equals(host.signal, new Object[]{"switch_flipped", 2, true}), "wrong cooldown scope");
        } finally {
            board.node().remove();
            host.node().remove();
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void jammerRestoresSettingsWithoutPhantomPower(GameTestHelper h) throws Exception {
        TestHost host = new TestHost(h.getLevel());
        ItemStack stack = new ItemStack(ModItems.RF_JAMMER_CARD.get());
        var card = host.install(stack);
        try {
            Component component = (Component) card.node();
            component.invoke("setFrequency", null, 123);
            component.invoke("setPower", null, 40.0);
            component.invoke("setEnabled", null, true);
            card.saveData(stack);
            card.node().remove();
            var restored = Driver.driverFor(stack).createEnvironment(stack, host);
            restored.loadData(stack);
            component = (Component) restored.node();
            h.assertTrue(((Number) component.invoke("getFrequency", null)[0]).intValue() == 123, "frequency lost");
            h.assertTrue(((Number) component.invoke("getPower", null)[0]).doubleValue() == 40, "power setting lost");
            h.assertTrue(Arrays.equals(component.invoke("isEnabled", null), new Object[]{true, false}),
                    "restored card must await a new energy check");
        } finally {
            card.node().remove();
            host.node().remove();
        }
        h.succeed();
    }
}
