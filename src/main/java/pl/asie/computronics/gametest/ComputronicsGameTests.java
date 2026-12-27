package pl.asie.computronics.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import pl.asie.computronics.Computronics;
import pl.asie.computronics.block.entity.TileConnector;
import pl.asie.computronics.block.entity.TileControlPanel;
import pl.asie.computronics.block.entity.TileTapeDrive;
import pl.asie.computronics.init.ModBlocks;
import pl.asie.computronics.init.ModItems;
import pl.asie.computronics.item.ItemTape;
import pl.asie.computronics.panel.PanelComponent;
import pl.asie.computronics.panel.PanelComponentType;
import pl.asie.computronics.signal.ISignalNode;
import pl.asie.computronics.signal.Signals;
import pl.asie.computronics.tape.TapeStorage;

/**
 * In-world tests. Run with {@code gradlew runGameTestServer}.
 */
@GameTestHolder(Computronics.MODID)
@PrefixGameTestTemplate(false)
public class ComputronicsGameTests {
    private static final String EMPTY = "empty";

    @GameTest(template = EMPTY)
    public static void laserDetectsBriefCrossingBetweenLinkScans(GameTestHelper h) {
        BlockPos a = new BlockPos(1, 1, 2), b = new BlockPos(3, 1, 2);
        var laser = ModBlocks.LASER_TRANSCEIVER.get().defaultBlockState();
        h.setBlock(a, laser.setValue(BlockStateProperties.FACING, Direction.EAST));
        h.setBlock(b, laser.setValue(BlockStateProperties.FACING, Direction.WEST));
        var left = (pl.asie.computronics.block.entity.TileLaserTransceiver) h.getBlockEntity(a);
        h.runAfterDelay(25, () -> {
            h.assertTrue(Boolean.TRUE.equals(left.isConnected(null, null)[0]), "link not established");
            var crossing = h.spawn(net.minecraft.world.entity.EntityType.ARMOR_STAND, a.east());
            h.runAfterDelay(2, () -> {
                h.assertTrue(Boolean.TRUE.equals(left.isBeamBroken(null, null)[0]), "missed a short crossing");
                h.assertTrue(Boolean.FALSE.equals(left.isConnected(null, null)[0]), "traffic during crossing");
                crossing.discard();
                h.runAfterDelay(2, () -> {
                    h.assertTrue(Boolean.TRUE.equals(left.isConnected(null, null)[0]), "beam did not recover");
                    h.succeed();
                });
            });
        });
    }

    @GameTest(template = EMPTY)
    public static void wirelessRegistrationFollowsTerminalToNewOwnerAndDimension(GameTestHelper h) {
        var world = h.getLevel();
        var nether = world.getServer().getLevel(net.minecraft.world.level.Level.NETHER);
        h.assertTrue(nether != null, "missing second dimension");
        var first = net.neoforged.neoforge.common.util.FakePlayerFactory.get(world,
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "TerminalFirst"));
        var next = net.neoforged.neoforge.common.util.FakePlayerFactory.get(nether,
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "TerminalNext"));
        var stack = new ItemStack(ModItems.POCKET_TERMINAL.get());
        String id = pl.asie.computronics.item.ItemPocketTerminal.getOrCreateTerminalId(stack);
        pl.asie.computronics.item.ItemPocketTerminal.setCharge(stack, 100);
        pl.asie.computronics.item.ItemPocketTerminal.setActive(stack, true);
        int port = pl.asie.computronics.item.ItemPocketTerminal.getListeningPort(stack);
        var source = new pl.asie.computronics.terminal.PocketTerminalManager.TerminalEndpoint(first, "source", stack);
        var dest = new pl.asie.computronics.terminal.PocketTerminalManager.TerminalEndpoint(next, "dest", stack);
        var packet = li.cil.oc.api.Network.newPacket("source", null, port, new Object[]{id, "title", "test"});
        var custom = net.minecraft.core.component.DataComponents.CUSTOM_DATA;
        try {
            pl.asie.computronics.terminal.PocketTerminalManager.updateTerminal(first, id, stack);
            li.cil.oc.api.Network.sendWirelessPacket(source, 8, packet);
            h.assertTrue("test".equals(stack.get(custom).copyTag().getString("title")), "initial delivery failed");
            pl.asie.computronics.terminal.PocketTerminalManager.updateTerminal(next, id, stack);
            pl.asie.computronics.terminal.PocketTerminalManager.removeAllOf(first.getUUID());
            var second = li.cil.oc.api.Network.newPacket("source", null, port, new Object[]{id, "title", "second"});
            li.cil.oc.api.Network.sendWirelessPacket(dest, 8, second);
            h.assertTrue("second".equals(stack.get(custom).copyTag().getString("title")), "lost receiver after transfer");
            li.cil.oc.api.Network.sendWirelessPacket(source, 8, packet);
            h.assertTrue("second".equals(stack.get(custom).copyTag().getString("title")), "old dimension still receives");
            pl.asie.computronics.terminal.PocketTerminalManager.removeAllOf(next.getUUID());
            li.cil.oc.api.Network.sendWirelessPacket(dest, 8, packet);
            h.assertTrue("second".equals(stack.get(custom).copyTag().getString("title")), "logged-out receiver still registered");
        } finally {
            pl.asie.computronics.terminal.PocketTerminalManager.removeTerminal(id);
        }
        h.succeed();
    }

    @GameTest(template = EMPTY)
    public static void terminalRetainsPresetPortOnFirstActivation(GameTestHelper h) {
        var stack = new ItemStack(ModItems.POCKET_TERMINAL.get());
        pl.asie.computronics.item.ItemPocketTerminal.setListeningPort(stack, 65535);
        pl.asie.computronics.item.ItemPocketTerminal.getOrCreateTerminalId(stack);
        h.assertTrue(pl.asie.computronics.item.ItemPocketTerminal.getListeningPort(stack) == 65535, "port reset on initialization");
        h.succeed();
    }

    @GameTest(template = EMPTY)
    public static void chatAndSpeechPreserveSupplementaryCharacters(GameTestHelper h) {
        String name = "Я".repeat(31) + "📻";
        h.assertTrue(pl.asie.computronics.service.ChatService.sanitizeName(name + "B").equals(name), "name split a code point");
        String text = "А".repeat(255) + "📻";
        h.assertTrue(pl.asie.computronics.service.ChatService.sanitizeMessage(text + "B").equals(text), "message split a code point");
        var speech = new pl.asie.computronics.service.SpeechService.SpeechState();
        var pos = net.minecraft.world.phys.Vec3.atCenterOf(h.absolutePos(new BlockPos(1, 1, 1)));
        int max = pl.asie.computronics.config.ComputronicsServerConfig.SERVER.speechBoxMaxTextLength.get();
        var reply = pl.asie.computronics.service.SpeechService.say(speech, h.getLevel(), pos, "📻".repeat(max));
        h.assertTrue(Boolean.TRUE.equals(reply[0]) && reply.length == 1, "premature speech truncation");
        pl.asie.computronics.service.SpeechService.stop(speech, h.getLevel(), pos);
        h.assertTrue(!speech.isProcessing(), "stop left speech busy");
        h.succeed();
    }

    @GameTest(template = EMPTY)
    public static void acousticSensorReceivesWorldVibration(GameTestHelper h) {
        var pos = new BlockPos(1, 1, 1);
        h.setBlock(pos, ModBlocks.ACOUSTIC_SENSOR.get());
        var sensor = (pl.asie.computronics.block.entity.TileAcousticSensor) h.getBlockEntity(pos);
        // Other GameTests produce vibrations in adjacent structures.
        sensor.setSensitivity(null, new FakeArgs(2));
        var origin = h.absolutePos(pos.east());
        h.runAfterDelay(5, () -> h.getLevel().gameEvent(null,
                net.minecraft.world.level.gameevent.GameEvent.STEP, origin));
        h.succeedWhen(() -> {
            var data = sensor.getLastVibration(null, null);
            h.assertTrue(data.length == 1 && data[0] instanceof java.util.Map<?, ?> vib
                    && "minecraft:step".equals(vib.get("event")) && Integer.valueOf(origin.getX()).equals(vib.get("x")),
                    "step vibration missing at " + origin + ", received " + java.util.Arrays.toString(data));
        });
    }

    @GameTest(template = EMPTY)
    public static void weatherAndGaugeStateRoundTrip(GameTestHelper h) {
        var pos = new BlockPos(2, 1, 2);
        h.setBlock(pos, ModBlocks.WEATHER_STATION.get());
        var weather = (pl.asie.computronics.block.entity.TileWeatherStation) h.getBlockEntity(pos);
        h.assertTrue(Double.isFinite((double) weather.getTemperature(null, null)[0]), "invalid temperature");
        h.assertTrue(weather.predictStorm(null, null)[0] instanceof java.util.Map<?, ?> map
                && map.containsKey("isRaining"), "no forecast");
        h.setBlock(pos, ModBlocks.ANALOG_GAUGE.get());
        var gauge = (pl.asie.computronics.block.entity.TileAnalogGauge) h.getBlockEntity(pos);
        gauge.setValue(null, new FakeArgs(0.75));
        gauge.setLabel(null, new FakeArgs("🧭".repeat(33)));
        gauge.setColor(null, new FakeArgs(0xAA123456));
        var registry = h.getLevel().registryAccess();
        var data = gauge.getUpdateTag(registry);
        var other = new pl.asie.computronics.block.entity.TileAnalogGauge(gauge.getBlockPos(), gauge.getBlockState());
        other.handleUpdateTag(data, registry);
        h.assertTrue(other.getValue(null, null)[0].equals(0.75) && other.getGaugeColor() == 0x123456
                && other.getGaugeLabel().equals("🧭".repeat(32)), "gauge state mismatch");
        h.succeed();
    }

    @GameTest(template = EMPTY)
    public static void swappingMediaCancelsOngoingWrite(GameTestHelper h) {
        var pos = new BlockPos(2, 1, 2);
        h.setBlock(pos, ModBlocks.TAPE_DRIVE.get());
        var drive = (TileTapeDrive) h.getBlockEntity(pos);
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        var hand = InteractionHand.MAIN_HAND;
        player.setItemInHand(hand, new ItemStack(ModItems.TAPE_IRON.get()));
        drive.onInteract(player, hand);
        String old = (String) drive.getMediaToken(null, null)[0];
        h.assertTrue(drive.write(null, new FakeArgs(7, old))[0].equals(1), "initial write failed");
        drive.removeTape();
        player.setItemInHand(hand, new ItemStack(ModItems.TAPE_GOLD.get()));
        drive.onInteract(player, hand);
        h.assertTrue(drive.write(null, new FakeArgs(8, old))[0] == null, "overwrote a replacement tape");
        h.assertTrue(drive.seek(null, new FakeArgs(16, old))[0] == null, "moved a replacement tape");
        h.assertTrue(drive.getPosition(null, null)[0].equals(0), "moved head");
        h.assertTrue(drive.read(null, new FakeArgs())[0].equals(0), "replacement is not blank");
        h.succeed();
    }

    @GameTest(template = EMPTY)
    public static void tapeHeadAndLastByteSurvivePlaybackAndEjection(GameTestHelper h) {
        BlockPos rel = new BlockPos(2, 1, 2);
        h.setBlock(rel, ModBlocks.TAPE_DRIVE.get());
        TileTapeDrive drive = (TileTapeDrive) h.getBlockEntity(rel);
        Player player = h.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.TAPE_IRON.get()));
        drive.onInteract(player, InteractionHand.MAIN_HAND);
        h.assertTrue(Boolean.FALSE.equals(drive.setSpeed(null, new FakeArgs(Double.NaN))[0]), "accepted NaN speed");
        h.assertTrue(Boolean.FALSE.equals(drive.setVolume(null, new FakeArgs(Double.NaN))[0]), "accepted NaN volume");
        drive.play(null, null);
        drive.tickServer(h.getLevel(), drive.getBlockPos(), drive.getBlockState());
        drive.stop(null, null);
        h.assertTrue(drive.getPosition(null, null)[0].equals(204), "prebuffer moved the tape head");
        drive.play(null, null);
        drive.setSpeed(null, new FakeArgs(2.0));
        drive.tickServer(h.getLevel(), drive.getBlockPos(), drive.getBlockState());
        h.assertTrue(drive.getPosition(null, null)[0].equals(613), "resume skipped queued data");
        drive.seek(null, new FakeArgs(Integer.MAX_VALUE));
        h.assertTrue(drive.getState() == TileTapeDrive.State.STOPPED, "seek to end kept playing");
        h.assertTrue(Boolean.FALSE.equals(drive.play(null, null)[0]), "started playback at end of tape");
        drive.seek(null, new FakeArgs(-1));
        Object written = drive.write(null, new FakeArgs(new byte[]{(byte) 255, 17}))[0];
        h.assertTrue(written.equals(1), "last byte did not fit");
        player.setItemInHand(InteractionHand.MAIN_HAND, drive.removeTape());
        drive.onInteract(player, InteractionHand.MAIN_HAND);
        h.assertTrue(drive.getPosition(null, null)[0].equals(ItemTape.CAPACITY_IRON), "lost head position");
        drive.seek(null, new FakeArgs(-1));
        h.assertTrue(drive.read(null, new FakeArgs())[0].equals(255), "lost last byte");
        h.assertTrue(drive.read(null, new FakeArgs())[0] == null, "expected EOF");
        h.succeed();
    }

    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void tapeDrivePlaysAndAdvances(GameTestHelper h) {
        BlockPos rel = new BlockPos(2, 1, 2);
        h.setBlock(rel, ModBlocks.TAPE_DRIVE.get());
        TileTapeDrive drive = (TileTapeDrive) h.getBlockEntity(rel);

        ItemStack tape = new ItemStack(ModItems.TAPE_IRON.get());
        String id = ItemTape.getOrCreateStorageId(tape);
        TapeStorage storage = TapeStorage.get(id, ItemTape.CAPACITY_IRON);
        h.assertTrue(storage != null, "tape storage unavailable (world dir not set?)");
        storage.write(0, new byte[]{0x55, 0x55, 0x55, 0x55});

        Player player = h.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, tape);
        drive.onInteract(player, InteractionHand.MAIN_HAND);
        h.assertTrue(!drive.getTape().isEmpty(), "tape was not inserted");

        drive.play(null, null);
        h.assertTrue(drive.getState() == TileTapeDrive.State.PLAYING, "drive not playing");

        h.runAfterDelay(40, () -> {
            int pos = (Integer) drive.getPosition(null, null)[0];
            h.assertTrue(pos >= 7000 && pos <= 12500, "unexpected head position after 2s: " + pos);
            drive.stop(null, null);
            int stopped = pos;
            h.runAfterDelay(10, () -> {
                int after = (Integer) drive.getPosition(null, null)[0];
                h.assertTrue(after <= stopped + 1100, "head kept moving after stop");
                h.assertTrue(!drive.removeTape().isEmpty(), "eject returned nothing");
                h.succeed();
            });
        });
    }

    @GameTest(template = EMPTY)
    public static void cameraSeesTargetBeyondLens(GameTestHelper h) {
        BlockPos pos = new BlockPos(2, 1, 2);
        h.setBlock(pos, ModBlocks.CAMERA.get().defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP));
        h.setBlock(pos.above(2), net.minecraft.world.level.block.Blocks.GOLD_BLOCK);
        var camera = (pl.asie.computronics.block.entity.TileCamera) h.getBlockEntity(pos);
        var args = new FakeArgs(0.0, 0.0);
        Object[] scan = camera.scan(null, args);
        h.assertTrue(scan[0] instanceof java.util.Map<?, ?> data && "minecraft:gold_block".equals(data.get("block")),
                "expected gold, got " + java.util.Arrays.toString(scan));
        Object distance = camera.distance(null, args)[0];
        h.assertTrue(distance instanceof Double d && Math.abs(d - 1.0) < 0.001, "distance from lens: " + distance);
        h.setBlock(pos.above(), net.minecraft.world.level.block.Blocks.STONE);
        Object[] adjacent = camera.scan(null, args);
        h.assertTrue(adjacent[0] instanceof java.util.Map<?, ?> data && "minecraft:stone".equals(data.get("block")),
                "missed the adjacent block");
        h.succeed();
    }

    @GameTest(template = EMPTY)
    public static void terminalReceivesOpenComputersStrings(GameTestHelper h) {
        var player = net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(h.getLevel());
        ItemStack stack = new ItemStack(ModItems.POCKET_TERMINAL.get());
        String id = pl.asie.computronics.item.ItemPocketTerminal.getOrCreateTerminalId(stack);
        pl.asie.computronics.item.ItemPocketTerminal.setCharge(stack, 100);
        pl.asie.computronics.item.ItemPocketTerminal.setActive(stack, true);
        var terminal = (pl.asie.computronics.item.ItemPocketTerminal) stack.getItem();
        h.assertTrue(terminal.charge(stack, -200, true) == -100 && pl.asie.computronics.item.ItemPocketTerminal.getCharge(stack) == 100, "discharge simulation");
        h.assertTrue(terminal.charge(stack, -10, false) == 0 && pl.asie.computronics.item.ItemPocketTerminal.getCharge(stack) == 90, "discharge amount");
        var endpoint = new pl.asie.computronics.terminal.PocketTerminalManager.TerminalEndpoint(player, id, stack);
        var utf8 = java.nio.charset.StandardCharsets.UTF_8;
        int port = pl.asie.computronics.item.ItemPocketTerminal.getListeningPort(stack);
        endpoint.receivePacket(li.cil.oc.api.Network.newPacket("sender", null, port, new Object[]{
                "pt".getBytes(utf8), id.substring(0, 8).getBytes(utf8), "set".getBytes(utf8),
                1.0, 12.0, "Привет".getBytes(utf8)}), null);
        var custom = net.minecraft.core.component.DataComponents.CUSTOM_DATA;
        h.assertTrue(stack.get(custom).copyTag().getString("line_11").startsWith("Привет"), "Lua byte strings ignored");
        endpoint.receivePacket(li.cil.oc.api.Network.newPacket("sender", null, port,
                new Object[]{"all", "fill", 0, 0, 3, 2, "X"}), null);
        h.assertTrue(stack.get(custom).copyTag().getString("line_0").trim().equals("XX"), "fill must clip to screen");
        endpoint.receivePacket(li.cil.oc.api.Network.newPacket("sender", null, port,
                new Object[]{"all", "print", "red", 0xFF0000}), null);
        endpoint.receivePacket(li.cil.oc.api.Network.newPacket("sender", null, port,
                new Object[]{"all", "print", "default"}), null);
        var tag = stack.get(custom).copyTag();
        h.assertTrue(tag.getInt("fg_line_10") == 0xFF0000 && !tag.contains("fg_line_11"), "inherited last line color");
        h.succeed();
    }

    @GameTest(template = EMPTY)
    public static void chargerRejectsInvalidRates(GameTestHelper h) {
        BlockPos pos = new BlockPos(2, 1, 2);
        h.setBlock(pos, ModBlocks.INDUCTIVE_CHARGER.get());
        var charger = (pl.asie.computronics.block.entity.TileInductiveCharger) h.getBlockEntity(pos);
        charger.setChargeRate(null, new FakeArgs(42.0));
        charger.setChargeRate(null, new FakeArgs(Double.NaN));
        h.assertTrue(charger.getChargeRate(null, null)[0].equals(42.0), "invalid rate poisoned the charger");
        h.succeed();
    }

    @GameTest(template = EMPTY)
    public static void radarReportsOnlyNearbyDroppedItems(GameTestHelper h) {
        BlockPos pos = new BlockPos(2, 1, 2);
        h.setBlock(pos, ModBlocks.RADAR.get());
        var radar = (pl.asie.computronics.block.entity.TileRadar) h.getBlockEntity(pos);
        var center = net.minecraft.world.phys.Vec3.atCenterOf(h.absolutePos(pos));
        var drop = new net.minecraft.world.entity.item.ItemEntity(h.getLevel(), center.x, center.y + 1, center.z,
                new ItemStack(net.minecraft.world.item.Items.GOLD_INGOT, 3));
        h.getLevel().addFreshEntity(drop);
        h.runAfterDelay(2, () -> {
            ((li.cil.oc.api.network.Connector) radar.node()).changeBuffer(100);
            Object[] result = radar.getItems(null, new FakeArgs(2));
            h.assertTrue(result[0] instanceof java.util.List<?> items && items.stream().anyMatch(value ->
                    value instanceof java.util.Map<?, ?> row && "minecraft:gold_ingot".equals(row.get("name"))
                            && Integer.valueOf(3).equals(row.get("size"))), "missing item: " + java.util.Arrays.toString(result));
            Object[] again = radar.getPlayers(null, new FakeArgs(2));
            h.assertTrue(again.length == 2 && "cooldown".equals(again[1]), "scan did not consume cooldown");
            h.succeed();
        });
    }

    @GameTest(template = EMPTY)
    public static void disabledMachineKeepsBlockButDisconnects(GameTestHelper h) {
        var flag = pl.asie.computronics.config.ComputronicsServerConfig.SERVER.enableWeatherStation;
        boolean old = flag.get();
        BlockPos pos = new BlockPos(2, 1, 2);
        try {
            flag.set(false);
            h.setBlock(pos, ModBlocks.WEATHER_STATION.get());
            var station = (pl.asie.computronics.block.entity.TileWeatherStation) h.getBlockEntity(pos);
            h.assertTrue(!station.isMachineEnabled() && station.node() == null && !station.canConnect(Direction.NORTH),
                    "disabled station still exposes its OC node");
        } finally {
            flag.set(old);
        }
        h.succeed();
    }

    @GameTest(template = EMPTY)
    public static void resourcesMatchRegisteredItemsAndOpenOsDisks(GameTestHelper h) throws Exception {
        for (var entry : ModItems.ITEMS.getEntries()) {
            var id = entry.getId();
            h.assertTrue(h.getLevel().getRecipeManager().byKey(id).isPresent(), "missing loaded recipe " + id);
        }
        for (String name : java.util.List.of("tape", "computronics", "explode")) {
            var id = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(Computronics.MODID, "loot/" + name);
            var fs = li.cil.oc.api.FileSystem.fromResource(id);
            h.assertTrue(fs != null, "unmounted filesystem " + id);
            try {
                h.assertTrue(fs.exists("usr/bin/" + name + ".lua"), "missing OpenOS program " + name);
                if (name.equals("computronics")) {
                    h.assertTrue(fs.exists("usr/lib/pocket.lua") && fs.exists("usr/bin/relay_node.lua"), "incomplete disk");
                }
            } finally {
                fs.close();
            }
        }
        h.succeed();
    }

    @GameTest(template = EMPTY)
    public static void cameraUpgradeMeasuresAboveAndBelow(GameTestHelper h) {
        BlockPos pos = new BlockPos(2, 2, 2);
        BlockPos origin = h.absolutePos(pos);
        h.setBlock(pos.above(), net.minecraft.world.level.block.Blocks.STONE);
        h.setBlock(pos.below(), net.minecraft.world.level.block.Blocks.GOLD_BLOCK);
        var host = new li.cil.oc.api.network.EnvironmentHost() {
            public net.minecraft.world.level.Level getEnvironmentLevel() { return h.getLevel(); }
            public double xPosition() { return origin.getX() + 0.5; }
            public double yPosition() { return origin.getY() + 0.5; }
            public double zPosition() { return origin.getZ() + 0.5; }
            public void markChanged() {}
        };
        var camera = new pl.asie.computronics.oc.environment.EnvironmentCameraUpgrade(host);
        try {
            h.assertTrue(camera.distanceUp(null, new FakeArgs())[0].equals(0.5), "missed block above");
            h.assertTrue(camera.distanceDown(null, new FakeArgs())[0].equals(0.5), "missed block below");
            h.assertTrue(camera.distanceDown(null, new FakeArgs(3.0, 0.0))[0] == null, "invalid offset");
        } finally {
            camera.node().remove();
        }
        h.succeed();
    }

    private static TileControlPanel panel(GameTestHelper h, BlockPos rel) {
        BlockState state = ModBlocks.CONTROL_PANEL.get().defaultBlockState()
                .setValue(BlockStateProperties.ATTACH_FACE, AttachFace.FLOOR)
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH);
        h.setBlock(rel, state);
        return (TileControlPanel) h.getBlockEntity(rel);
    }

    @GameTest(template = EMPTY)
    public static void controlPanelComponentsWork(GameTestHelper h) {
        BlockPos rel = new BlockPos(2, 1, 2);
        TileControlPanel panel = panel(h, rel);
        panel.setGeometry(3, 1);
        h.assertTrue(panel.offset() == 3 && panel.tilt() == 1, "geometry not applied");

        PanelComponent button = panel.mount(PanelComponentType.BUTTON, 1, 1, 2);
        h.assertTrue(button != null && button.width == 2, "button was not mounted");
        h.assertTrue(panel.mount(PanelComponentType.LAMP, 2, 2, 1) == null, "overlap allowed");

        panel.activate(button, "tester");
        h.assertTrue(h.getLevel().getGameTime() < button.pressedUntil, "button did not press");

        PanelComponent sw = panel.mount(PanelComponentType.SWITCH, 5, 5, 1);
        panel.activate(sw, "tester");
        h.assertTrue(sw.state, "switch did not toggle on");

        PanelComponent hold = panel.mount(PanelComponentType.HOLD_BUTTON, 5, 0, 1);
        panel.hold(hold, "tester");
        h.assertTrue(panel.getOutput(hold.id()) == Signals.ON, "hold button not active while held");
        h.runAfterDelay(TileControlPanel.HOLD_GRACE_TICKS + 2, () -> {
            h.assertTrue(panel.getOutput(hold.id()) == 0, "hold button stuck after release");
            h.destroyBlock(rel);
            h.assertItemEntityPresent(ModItems.MINI_BUTTON.get(), rel, 2.0);
            h.assertItemEntityPresent(ModItems.TOGGLE_SWITCH.get(), rel, 2.0);
            h.assertItemEntityPresent(ModItems.HOLD_BUTTON.get(), rel, 2.0);
            h.succeed();
        });
    }

    @GameTest(template = EMPTY, timeoutTicks = 100)
    public static void wiresCarrySignalsThroughConnector(GameTestHelper h) {
        BlockPos panelRel = new BlockPos(1, 1, 1), conRel = new BlockPos(3, 1, 1);
        TileControlPanel panel = panel(h, panelRel);
        h.setBlock(conRel, ModBlocks.CONNECTOR.get());
        TileConnector con = (TileConnector) h.getBlockEntity(conRel);
        BlockPos pAbs = h.absolutePos(panelRel), cAbs = h.absolutePos(conRel);

        PanelComponent sw = panel.mount(PanelComponentType.SWITCH, 0, 0, 1);
        PanelComponent lamp = panel.mount(PanelComponentType.LAMP, 4, 4, 1);

        // switch output -> connector input 3 (given in reverse order on purpose)
        Signals.Result r1 = Signals.connect(h.getLevel(), cAbs, new ISignalNode.PortRef(3, false), pAbs, new ISignalNode.PortRef(sw.id(), true));
        h.assertTrue(r1 == Signals.Result.OK, "connect switch->connector: " + r1);
        // connector output 5 -> lamp input
        Signals.Result r2 = Signals.connect(h.getLevel(), cAbs, new ISignalNode.PortRef(5, true), pAbs, new ISignalNode.PortRef(lamp.id(), false));
        h.assertTrue(r2 == Signals.Result.OK, "connect connector->lamp: " + r2);
        // input to input must fail
        h.assertTrue(Signals.connect(h.getLevel(), cAbs, new ISignalNode.PortRef(1, false), pAbs,
                new ISignalNode.PortRef(lamp.id(), false)) == Signals.Result.SAME_DIRECTION, "input-input allowed");

        panel.activate(sw, "tester");
        con.setOutput(null, new FakeArgs(5, 15));
        h.runAfterDelay(3, () -> {
            h.assertTrue(con.input(3) == Signals.ON, "connector input 3 = " + con.input(3));
            h.assertTrue(lamp.input == 15 && lamp.lit(), "lamp not lit by connector output, input=" + lamp.input);

            // unplug the lamp wire from the lamp side: lamp goes dark, link removed at the source
            h.assertTrue(Signals.disconnectInput(h.getLevel(), pAbs, lamp.id()), "nothing to unplug");
            h.assertTrue(lamp.input == 0 && !lamp.lit(), "lamp still lit after unplug");
            h.assertTrue(con.links().isEmpty(), "link left on connector");

            // breaking the panel unplugs the remaining wire and drops it
            h.destroyBlock(panelRel);
            h.assertTrue(con.input(3) == 0 && !con.isWired(3), "connector still wired after panel broke");
            h.assertItemEntityPresent(ModItems.SIGNAL_WIRE.get(), panelRel, 2.0);
            h.succeed();
        });
    }

    /** Minimal OpenComputers Arguments for calling a callback from a test. */
    private record FakeArgs(Object... values) implements li.cil.oc.api.machine.Arguments {
        public int count() { return values.length; }
        public Object checkAny(int i) { return values[i]; }
        public boolean checkBoolean(int i) { return (Boolean) values[i]; }
        public int checkInteger(int i) { return ((Number) values[i]).intValue(); }
        public long checkLong(int i) { return ((Number) values[i]).longValue(); }
        public double checkDouble(int i) { return ((Number) values[i]).doubleValue(); }
        public String checkString(int i) { return (String) values[i]; }
        public byte[] checkByteArray(int i) { return (byte[]) values[i]; }
        public java.util.Map checkTable(int i) { return (java.util.Map) values[i]; }
        public ItemStack checkItemStack(int i) { return (ItemStack) values[i]; }
        public Object optAny(int i, Object d) { return i < values.length ? values[i] : d; }
        public boolean optBoolean(int i, boolean d) { return i < values.length ? checkBoolean(i) : d; }
        public int optInteger(int i, int d) { return i < values.length ? checkInteger(i) : d; }
        public long optLong(int i, long d) { return i < values.length ? checkLong(i) : d; }
        public double optDouble(int i, double d) { return i < values.length ? checkDouble(i) : d; }
        public String optString(int i, String d) { return i < values.length ? checkString(i) : d; }
        public byte[] optByteArray(int i, byte[] d) { return i < values.length ? checkByteArray(i) : d; }
        public java.util.Map optTable(int i, java.util.Map d) { return i < values.length ? checkTable(i) : d; }
        public ItemStack optItemStack(int i, ItemStack d) { return i < values.length ? checkItemStack(i) : d; }
        public boolean isBoolean(int i) { return i < values.length && values[i] instanceof Boolean; }
        public boolean isInteger(int i) { return i < values.length && values[i] instanceof Integer; }
        public boolean isLong(int i) { return i < values.length && values[i] instanceof Long; }
        public boolean isDouble(int i) { return i < values.length && values[i] instanceof Double; }
        public boolean isString(int i) { return i < values.length && values[i] instanceof String; }
        public boolean isByteArray(int i) { return i < values.length && values[i] instanceof byte[]; }
        public boolean isTable(int i) { return i < values.length && values[i] instanceof java.util.Map; }
        public boolean isItemStack(int i) { return i < values.length && values[i] instanceof ItemStack; }
        public Object[] toArray() { return values; }
        public java.util.Iterator<Object> iterator() { return java.util.Arrays.asList(values).iterator(); }
    }
}
