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

    // A dense OC network can take seconds to assemble in a single tick. All machines
    // have a server ticker, so retry there without retaining pending block entities.
    private static final java.util.Map<Level, JoinBudget> JOIN_BUDGETS =
            java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());

    static final class JoinBudget {
        private static final long LIMIT_NS = 12_000_000L;
        private int tick;
        private long elapsed;

        boolean available(int now) {
            if (tick != now) {
                tick = now;
                elapsed = 0;
            }
            return elapsed < LIMIT_NS;
        }

        void charge(long nanos) {
            elapsed += nanos;
        }
    }

    private void joinNetwork(Level world) {
        if (world.isClientSide || world.getServer() == null) return;
        JoinBudget budget = JOIN_BUDGETS.computeIfAbsent(world, ignored -> new JoinBudget());
        if (!budget.available(world.getServer().getTickCount())) return;
        long start = System.nanoTime();
        try {
            li.cil.oc.api.Network.joinOrCreateNetwork(this);
        } finally {
            budget.charge(System.nanoTime() - start);
        }
    }

    @Override
    public void onLoad() {
        if (machineEnabled && level != null && node != null) joinNetwork(level);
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
        if (machineEnabled && node != null && node.network() == null) {
            joinNetwork(level);
        }
    }

    protected Object[] result(Object... args) {
        if (args == null || args.length == 0) {
            return new Object[0];
        }
        return args;
    }
}
