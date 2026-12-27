package pl.asie.computronics.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import pl.asie.computronics.Computronics;
import pl.asie.computronics.block.entity.TileConnector;
import pl.asie.computronics.block.entity.TileControlPanel;
import pl.asie.computronics.init.ModBlocks;
import pl.asie.computronics.panel.PanelComponent;
import pl.asie.computronics.panel.PanelComponentType;
import pl.asie.computronics.signal.ISignalNode.PortRef;
import pl.asie.computronics.signal.SignalLink;
import pl.asie.computronics.signal.Signals;

@GameTestHolder(Computronics.MODID)
@PrefixGameTestTemplate(false)
public class PanelGameTests {
    @GameTest(template = "empty")
    public static void rewiredInputRejectsStaleLinks(GameTestHelper h) {
        BlockPos a = new BlockPos(1, 1, 1), b = new BlockPos(2, 1, 1), target = new BlockPos(3, 1, 1);
        h.setBlock(a, ModBlocks.CONTROL_PANEL.get());
        h.setBlock(b, ModBlocks.CONTROL_PANEL.get());
        h.setBlock(target, ModBlocks.CONNECTOR.get());
        TileControlPanel first = (TileControlPanel) h.getBlockEntity(a);
        TileControlPanel second = (TileControlPanel) h.getBlockEntity(b);
        TileConnector in = (TileConnector) h.getBlockEntity(target);
        PanelComponent sw = first.mount(PanelComponentType.SWITCH, 0, 0, 1);
        first.activate(sw, "tester");
        second.mount(PanelComponentType.SWITCH, 0, 0, 1);
        PortRef outPort = new PortRef(1, true), inPort = new PortRef(2, false);
        BlockPos inPos = h.absolutePos(target);
        h.assertTrue(Signals.connect(h.getLevel(), h.absolutePos(a), outPort, inPos, inPort) == Signals.Result.OK,
                "first connection must use a wire");
        h.assertTrue(in.input(2) == Signals.ON, "first switch not received");
        CompoundTag snapshot = in.getUpdateTag(h.getLevel().registryAccess());
        SignalLink stale = first.links().getFirst();
        h.assertTrue(Signals.connect(h.getLevel(), h.absolutePos(b), outPort, inPos, inPort) == Signals.Result.REUSED,
                "reconnecting should reuse the wire");
        h.assertTrue(first.links().isEmpty() && in.input(2) == 0, "old output still connected");
        h.assertTrue(snapshot.getIntArray("in")[1] == Signals.ON, "live array leaked into earlier update");

        // Model the stale output half reappearing after the old source chunk loads.
        first.links().add(stale);
        Signals.propagate(h.getLevel(), h.absolutePos(a), first, 1);
        h.assertTrue(in.input(2) == 0, "stale output overrode a new connection");
        h.assertTrue(Signals.disconnectOutput(h.getLevel(), h.absolutePos(a), 1) == 0, "stale wire refunded twice");
        h.assertTrue(in.isWired(2) && in.sourceOf(2).pos().equals(h.absolutePos(b)), "valid source unplugged");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void missingSourceReleasesLamp(GameTestHelper h) {
        BlockPos rel = new BlockPos(2, 1, 2);
        h.setBlock(rel, ModBlocks.CONTROL_PANEL.get());
        TileControlPanel panel = (TileControlPanel) h.getBlockEntity(rel);
        PanelComponent sw = panel.mount(PanelComponentType.SWITCH, 0, 0, 1);
        PanelComponent lamp = panel.mount(PanelComponentType.LAMP, 1, 0, 1);
        panel.activate(sw, "tester");
        BlockPos pos = h.absolutePos(rel);
        Signals.connect(h.getLevel(), pos, new PortRef(sw.id(), true), pos, new PortRef(lamp.id(), false));
        h.assertTrue(lamp.lit(), "lamp did not receive switch output");
        panel.links().clear(); // The input was unloaded while the output was unplugged.
        h.runAfterDelay(22, () -> {
            h.assertTrue(!lamp.lit() && !panel.isWired(lamp.id()), "orphaned input stayed powered");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void panelCollisionFollowsBlockEntity(GameTestHelper h) {
        BlockPos rel = new BlockPos(2, 1, 2);
        h.setBlock(rel, ModBlocks.CONTROL_PANEL.get());
        TileControlPanel panel = (TileControlPanel) h.getBlockEntity(rel);
        BlockPos pos = h.absolutePos(rel);
        panel.setGeometry(0, 0);
        VoxelShape low = panel.getBlockState().getCollisionShape(h.getLevel(), pos);
        panel.setGeometry(3, 0);
        VoxelShape high = panel.getBlockState().getCollisionShape(h.getLevel(), pos);
        h.assertTrue(low.bounds().maxY < high.bounds().minY, "collision was cached for the block state");
        h.succeed();
    }
}
