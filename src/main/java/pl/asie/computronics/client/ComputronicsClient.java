package pl.asie.computronics.client;

import li.cil.oc.api.Manual;
import li.cil.oc.api.manual.PathProvider;
import li.cil.oc.api.prefab.ItemStackTabIconRenderer;
import li.cil.oc.api.prefab.ResourceContentProvider;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import pl.asie.computronics.Computronics;
import pl.asie.computronics.block.BlockComputronics;
import pl.asie.computronics.init.ModItems;
import pl.asie.computronics.item.*;

public class ComputronicsClient {

    public static void onSoundReload(net.neoforged.neoforge.client.event.sound.SoundEngineLoadEvent event) {
        // Old OpenAL names may already be in use by the new sound engine.
        pl.asie.computronics.client.audio.ClientAudioManager.INSTANCE.contextReplaced();
        pl.asie.computronics.client.audio.BeepSynth.contextReplaced();
    }

    public static void onRegisterRenderers(net.neoforged.neoforge.client.event.EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(pl.asie.computronics.init.ModBlockEntities.CONTROL_PANEL.get(), ControlPanelRenderer::new);
        event.registerBlockEntityRenderer(pl.asie.computronics.init.ModBlockEntities.TAPE_DRIVE.get(), TapeDriveRenderer::new);
        event.registerBlockEntityRenderer(pl.asie.computronics.init.ModBlockEntities.CONNECTOR.get(), ConnectorRenderer::new);
        event.registerBlockEntityRenderer(pl.asie.computronics.init.ModBlockEntities.ANALOG_GAUGE.get(), pl.asie.computronics.client.peripheral.AnalogGaugeRenderer::new);
    }

    public static void onClientSetup(final FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            NeoForge.EVENT_BUS.register(PocketTerminalRenderer.INSTANCE);
            NeoForge.EVENT_BUS.register(RackMountableRenderer.INSTANCE);
            NeoForge.EVENT_BUS.register(ComputronicsClient.class);
            NeoForge.EVENT_BUS.register(pl.asie.computronics.client.audio.ClientAudioManager.INSTANCE);
            pl.asie.computronics.util.SidedHooks.setPanelConfigOpener(pl.asie.computronics.client.gui.ControlPanelConfigScreen::open);
            pl.asie.computronics.util.SidedHooks.setPanelGeometryOpener(pl.asie.computronics.client.gui.PanelGeometryScreen::open);
            NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.level.LevelEvent.Unload unload) -> {
                if (unload.getLevel().isClientSide()) {
                    pl.asie.computronics.client.peripheral.SpeechClientHandler.reset();
                    pl.asie.computronics.client.audio.BeepSynth.stopAll();
                }
            });
            try {
                Manual.addProvider(new ResourceContentProvider("computronics", "doc/"));
                Manual.addTab(
                        new ItemStackTabIconRenderer(new ItemStack(ModItems.TAPE_DRIVE.get())),
                        "tooltip.computronics.manual.tab",
                        "%LANGUAGE%/computronics/index.md"
                );
                Manual.addProvider(new PathProvider() {
                    @Override
                    public String pathFor(ItemStack stack) {
                        if (stack == null || stack.isEmpty()) return null;
                        var id = BuiltInRegistries.ITEM.getKey(stack.getItem());
                        if (!Computronics.MODID.equals(id.getNamespace())) return null;
                        String group = stack.getItem() instanceof BlockItem ? "block/" : "item/";
                        String name = stack.getItem() instanceof ItemTape ? "tape" : id.getPath();
                        return "%LANGUAGE%/computronics/" + group + name + ".md";
                    }

                    @Override
                    public String pathFor(Level world, BlockPos pos) {
                        if (world == null || pos == null) return null;
                        BlockState state = world.getBlockState(pos);
                        if (state.getBlock() instanceof BlockComputronics bc) {
                            String name = BuiltInRegistries.BLOCK.getKey(bc).getPath();
                            return "%LANGUAGE%/computronics/block/" + name + ".md";
                        }
                        return null;
                    }
                });
                Computronics.LOGGER.info("Computronics: OpenComputers Manual and Pocket Terminal Renderer initialized successfully.");
            } catch (RuntimeException | LinkageError t) {
                Computronics.LOGGER.warn("Computronics: Could not register OpenComputers manual pages", t);
            }
        });
    }


    /** HUD hints: screwdriver shows the component under the cursor, the wire shows the port and its value. */
    @net.neoforged.bus.api.SubscribeEvent
    public static void onClientTick(net.neoforged.neoforge.client.event.ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        if (!(mc.hitResult instanceof net.minecraft.world.phys.BlockHitResult bhr)) return;
        net.minecraft.world.item.Item held = mc.player.getMainHandItem().getItem();
        net.minecraft.world.level.block.entity.BlockEntity be = mc.level.getBlockEntity(bhr.getBlockPos());
        net.minecraft.network.chat.Component msg = null;

        if (held instanceof ItemScrewdriver && be instanceof pl.asie.computronics.block.entity.TileControlPanel panel) {
            int[] cell = pl.asie.computronics.block.BlockControlPanel.cellLookedAt(panel, mc.player);
            if (cell == null) return;
            pl.asie.computronics.panel.PanelComponent c = panel.layout().at(cell[0], cell[1]);
            msg = c == null
                    ? net.minecraft.network.chat.Component.translatable("message.computronics.panel.hud_empty", cell[0] + 1, cell[1] + 1)
                    : net.minecraft.network.chat.Component.translatable("message.computronics.panel.hud",
                            c.id(), net.minecraft.network.chat.Component.translatable(c.type.translationKey()), c.width, c.height);
        } else if (held instanceof pl.asie.computronics.item.ItemSignalWire && be instanceof pl.asie.computronics.signal.ISignalNode node) {
            pl.asie.computronics.signal.ISignalNode.PortRef ref = node.pickPort(mc.player, bhr.getLocation());
            if (ref == null) return;
            int value = ref.output() ? node.getOutput(ref.port())
                    : (be instanceof pl.asie.computronics.block.entity.TileConnector con ? con.input(ref.port())
                    : be instanceof pl.asie.computronics.block.entity.TileControlPanel p && p.layout().byId(ref.port()) != null
                    ? p.layout().byId(ref.port()).input : 0);
            msg = net.minecraft.network.chat.Component.translatable("message.computronics.wire.hud", node.describePort(ref), value)
                    .withStyle(ref.output() ? net.minecraft.ChatFormatting.RED : net.minecraft.ChatFormatting.GREEN);
        }
        if (msg != null) mc.player.displayClientMessage(msg, true);
    }
}