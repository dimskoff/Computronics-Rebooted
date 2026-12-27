package pl.asie.computronics.block.entity;

import li.cil.oc.api.network.Node;
import li.cil.oc.api.network.SidedEnvironment;
import li.cil.oc.api.prefab.BlockEntityEnvironment;
import net.minecraft.core.BlockPos;
import pl.asie.computronics.config.ComputronicsServerConfig;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

public abstract class TileEntityComputronics extends BlockEntityEnvironment implements SidedEnvironment {

    public TileEntityComputronics(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    // A block keeps its saved node and inventory when disabled. Its OC capabilities
    // and server ticker remain unavailable until the world is reloaded with it enabled.
    private boolean machineEnabled = true;

    public final boolean isMachineEnabled() {
        return machineEnabled;
    }

    @Override
    public void setLevel(Level level) {
        super.setLevel(level);
        machineEnabled = level.isClientSide || ComputronicsServerConfig.machineEnabled(getBlockState().getBlock());
    }

    @Override
    public void onLoad() {
        if (machineEnabled) super.onLoad();
    }

    @Override
    public Node node() {
        return machineEnabled ? super.node() : null;
    }

    @Override
    public Node sidedNode(Direction side) {
        return node();
    }

    @Override
    public boolean canConnect(Direction side) {
        return machineEnabled;
    }

    public void tickServer(Level level, BlockPos pos, BlockState state) {
        if (node != null && node.network() == null) {
            li.cil.oc.api.Network.joinOrCreateNetwork(this);
        }
    }

    protected Object[] result(Object... args) {
        if (args == null || args.length == 0) {
            return new Object[0];
        }
        return args;
    }
}
