package local.computronics.qa;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.*;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import pl.asie.computronics.block.entity.*;
import pl.asie.computronics.client.audio.ClientAudioManager;
import pl.asie.computronics.client.gui.ControlPanelConfigScreen;
import pl.asie.computronics.client.gui.PanelGeometryScreen;
import pl.asie.computronics.init.ModBlocks;
import pl.asie.computronics.init.ModItems;
import pl.asie.computronics.item.ItemPocketTerminal;
import pl.asie.computronics.item.ItemTape;
import pl.asie.computronics.network.AudioStreamPayload;
import pl.asie.computronics.network.PanelGeometryPayload;
import pl.asie.computronics.panel.PanelComponentType;
import pl.asie.computronics.signal.ISignalNode.PortRef;
import pl.asie.computronics.signal.Signals;
import pl.asie.computronics.tape.TapeStorage;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

@Mod("computronics_test")
@EventBusSubscriber(modid = "computronics_test", value = Dist.CLIENT)
public class ClientCheck {
    private static final String WORLD = "Computronics-Release-Test";
    private static final BlockPos POS = new BlockPos(0, -60, 2);
    private static final Path MARK = Path.of("saves", WORLD, "fixture.txt");
    private static int stage, ticks, total;
    private static volatile boolean ready;
    private static volatile String failure;
    private static boolean reload;
    private static int targetTilt;

    private static void require(boolean passed, String message) {
        if (!passed) throw new IllegalStateException(message);
    }

    private static void setup(ServerPlayer player) throws Exception {
        var world = player.serverLevel();
        player.teleportTo(0.5, -60, 0.5);
        if (!reload) {
            world.setBlockAndUpdate(POS, ModBlocks.CONTROL_PANEL.get().defaultBlockState());
            world.setBlockAndUpdate(POS.east(), ModBlocks.CONNECTOR.get().defaultBlockState());
            world.setBlockAndUpdate(POS.west(), ModBlocks.TAPE_DRIVE.get().defaultBlockState());
        }
        world.setBlockAndUpdate(POS.east(2), ModBlocks.WEATHER_STATION.get().defaultBlockState());
        var weather = (TileWeatherStation) world.getBlockEntity(POS.east(2));
        require(Double.isFinite((double) weather.getTemperature(null, null)[0]), "weather access transformer failed");
        var panel = (TileControlPanel) world.getBlockEntity(POS);
        var connector = (TileConnector) world.getBlockEntity(POS.east());
        var drive = (TileTapeDrive) world.getBlockEntity(POS.west());
        if (!reload) {
            var button = panel.mount(PanelComponentType.BUTTON, 0, 0, 2);
            var toggle = panel.mount(PanelComponentType.SWITCH, 4, 0, 2);
            panel.configure(button, 0xCC2222, "А", 2, 2);
            panel.configure(toggle, 0x22CCCC, "ON", 2, 2);
            panel.mount(PanelComponentType.LAMP, 0, 4, 2);
            panel.activate(toggle, "test");
            Signals.connect(world, POS, new PortRef(toggle.id(), true), POS.east(), new PortRef(2, false));
            var tape = new ItemStack(ModItems.TAPE_IRON.get());
            var storage = TapeStorage.get(ItemTape.getOrCreateStorageId(tape), ItemTape.CAPACITY_IRON);
            storage.write(1023, new byte[]{63, 91});
            player.setItemInHand(InteractionHand.MAIN_HAND, tape);
            drive.onInteract(player, InteractionHand.MAIN_HAND);
            ((li.cil.oc.api.network.Component) drive.node()).invoke("read", null);
        } else {
            require(panel.tilt() == Integer.parseInt(Files.readString(MARK)), "tilt lost after reload");
        }
        require(panel.layout().snapshot().size() == 3 && panel.layout().byId(5).state, "panel parts lost");
        require(connector.input(2) == Signals.ON && connector.isWired(2), "wire lost");
        String id = ItemTape.getStorageId(drive.getTape());
        require(id != null && TapeStorage.get(id, ItemTape.CAPACITY_IRON).readByte(1024) == 91, "tape lost");
        require(drive.getPosition(null, null)[0].equals(1), "tape cursor lost");
        targetTilt = panel.tilt() == 1 ? 2 : 1;
        var terminal = new ItemStack(ModItems.POCKET_TERMINAL.get());
        ItemPocketTerminal.setCharge(terminal, 500);
        ItemPocketTerminal.setActive(terminal, true);
        player.setItemInHand(InteractionHand.OFF_HAND, terminal);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.SCREWDRIVER.get()));
        System.out.println("QA server fixture " + (reload ? "restored" : "created"));
        ready = true;
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) throws IOException {
        if (!Boolean.getBoolean("computronics.test")) return;
        var mc = Minecraft.getInstance();
        if (failure != null || ++total > 2400) {
            System.err.println("QA FAILED " + failure + " stage=" + stage + " screen=" + mc.screen);
            mc.stop();
            return;
        }
        if (stage == 0 && mc.screen instanceof TitleScreen && mc.getOverlay() == null) {
            stage = 1;
            reload = Files.isRegularFile(MARK);
            if (reload) {
                mc.createWorldOpenFlows().openWorld(WORLD, mc::stop);
            } else {
                require(!Files.exists(MARK.getParent().resolve("level.dat")), "unmarked test world already exists");
                mc.createWorldOpenFlows().createFreshLevel(WORLD, new LevelSettings(WORLD, GameType.CREATIVE, false,
                        Difficulty.PEACEFUL, true, new GameRules(), WorldDataConfiguration.DEFAULT), new WorldOptions(7L, false, false),
                        r -> r.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(), mc.screen);
            }
            return;
        }
        var server = mc.getSingleplayerServer();
        if (mc.level == null || mc.player == null || server == null) return;
        var id = mc.player.getUUID();
        if (stage == 1 && mc.screen == null && ++ticks > 20) {
            stage = 2;
            server.execute(() -> {
                try { setup(server.getPlayerList().getPlayer(id)); }
                catch (Exception ex) { ex.printStackTrace(); failure = ex.toString(); }
            });
        }
        if (stage == 2 && ready && mc.level.getBlockEntity(POS) instanceof TileControlPanel panel
                && panel.layout().snapshot().size() == 3 && mc.player.getMainHandItem().is(ModItems.SCREWDRIVER.get())
                && mc.player.getOffhandItem().is(ModItems.POCKET_TERMINAL.get())) {
            mc.player.setYRot(0);
            mc.player.setXRot(30);
            stage = 3;
            ticks = 0;
            ClientAudioManager.INSTANCE.accept(new AudioStreamPayload(POS, 1, 32768, 0f, 20, new byte[2048]));
        }
        if (stage != 3) return;
        switch (++ticks) {
            case 25 -> ControlPanelConfigScreen.open(POS, 1);
            case 35 -> {
                require(mc.screen instanceof ControlPanelConfigScreen, "component editor did not open");
                mc.setScreen(null);
                PanelGeometryScreen.open(POS);
            }
            case 45 -> {
                require(mc.screen instanceof PanelGeometryScreen, "geometry editor did not open");
                mc.setScreen(null);
                PacketDistributor.sendToServer(new PanelGeometryPayload(POS, 2, targetTilt));
                ClientAudioManager.INSTANCE.accept(new AudioStreamPayload(POS, 2, 65536, 0f, 20, new byte[2048]));
            }
            case 60 -> {
                var panel = (TileControlPanel) mc.level.getBlockEntity(POS);
                require(panel.tilt() == targetTilt && panel.offset() == 2, "geometry packet failed");
                server.execute(() -> {
                    var p = server.getPlayerList().getPlayer(id);
                    var item = p.getOffhandItem();
                    p.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
                    p.setItemInHand(InteractionHand.MAIN_HAND, item);
                });
            }
            case 90 -> {
                require(mc.player.getMainHandItem().is(ModItems.POCKET_TERMINAL.get()), "terminal did not change hands");
                ClientAudioManager.INSTANCE.accept(AudioStreamPayload.stop(POS));
                Files.writeString(MARK, Integer.toString(targetTilt));
                Files.writeString(Path.of("client-pass.txt"), reload ? "restored" : "created");
                System.out.println("QA CLIENT PASS");
                mc.stop();
            }
        }
    }
}
