package pl.asie.computronics.signal;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.Iterator;
import java.util.Map;

/**
 * Wiring rules and signal propagation shared by every {@link ISignalNode}.
 * Signals are integers (buttons/switches send 15 when active, 0 otherwise).
 */
public final class Signals {
    public static final int ON = 15;
    public static final double MAX_WIRE_LENGTH = 16.0;

    private Signals() {
    }

    public static ISignalNode node(Level level, BlockPos pos) {
        if (!level.isLoaded(pos)) return null;
        BlockEntity be = level.getBlockEntity(pos);
        return be instanceof ISignalNode n ? n : null;
    }

    public enum Result { OK, REUSED, SAME_DIRECTION, TOO_FAR, NO_PORT, SAME_PORT }

    /**
     * Connects two ports (in any order). Reuse an occupied input's wire without a false zero pulse.
     */
    public static Result connect(Level level, BlockPos aPos, ISignalNode.PortRef a, BlockPos bPos, ISignalNode.PortRef b) {
        if (a.output() == b.output()) return Result.SAME_DIRECTION;
        BlockPos outPos = a.output() ? aPos : bPos, inPos = a.output() ? bPos : aPos;
        int outPort = a.output() ? a.port() : b.port(), inPort = a.output() ? b.port() : a.port();
        if (outPos.equals(inPos) && outPort == inPort) return Result.SAME_PORT;
        ISignalNode out = node(level, outPos), in = node(level, inPos);
        if (out == null || in == null || !out.hasPort(outPort, true) || !in.hasPort(inPort, false)) return Result.NO_PORT;
        if (!out.isMachineEnabled() || !in.isMachineEnabled()) return Result.NO_PORT;
        if (out.portPosition(outPort, true).distanceTo(in.portPosition(inPort, false)) > MAX_WIRE_LENGTH) return Result.TOO_FAR;

        SignalSource previous = in.sourceOf(inPort);
        boolean reused = previous != null && unlinkSource(level, previous, inPos, inPort);
        SignalLink link = new SignalLink(outPort, inPos.immutable(), inPort);
        if (!out.links().contains(link)) out.links().add(link);
        in.setSource(inPort, new SignalSource(outPos.immutable(), outPort));
        in.setInput(inPort, out.getOutput(outPort));
        out.markSignalDirty();
        in.markSignalDirty();
        return reused ? Result.REUSED : Result.OK;
    }

    private static boolean unlinkSource(Level level, SignalSource src, BlockPos inPos, int inPort) {
        // A missing chunk is not a missing wire. Its reverse link will be pruned on reload.
        if (!level.isLoaded(src.pos())) return true;
        ISignalNode out = node(level, src.pos());
        if (out == null || !out.links().remove(new SignalLink(src.outPort(), inPos, inPort))) return false;
        out.markSignalDirty();
        return true;
    }

    public static boolean matchesSource(ISignalNode in, SignalLink link, BlockPos origin) {
        SignalSource src = in.sourceOf(link.inPort());
        return src != null && src.outPort() == link.outPort() && src.pos().equals(origin);
    }

    /** Removes the wire feeding an input. Returns true if there was one. */
    public static boolean disconnectInput(Level level, BlockPos inPos, int inPort) {
        ISignalNode in = node(level, inPos);
        if (in == null) return false;
        SignalSource src = in.sourceOf(inPort);
        if (src == null) return false;
        boolean removed = unlinkSource(level, src, inPos, inPort);
        in.setSource(inPort, null);
        in.setInput(inPort, 0);
        in.markSignalDirty();
        return removed;
    }

    /** Removes every wire leaving an output. Returns how many were removed. */
    public static int disconnectOutput(Level level, BlockPos outPos, int outPort) {
        ISignalNode out = node(level, outPos);
        if (out == null) return 0;
        int removed = 0;
        boolean changed = false;
        for (Iterator<SignalLink> it = out.links().iterator(); it.hasNext(); ) {
            SignalLink l = it.next();
            if (l.outPort() != outPort) continue;
            it.remove();
            changed = true;
            if (!level.isLoaded(l.target())) {
                removed++;
                continue;
            }
            ISignalNode in = node(level, l.target());
            if (in != null && matchesSource(in, l, outPos)) {
                removed++;
                in.setSource(l.inPort(), null);
                in.setInput(l.inPort(), 0);
                in.markSignalDirty();
            }
        }
        if (changed) out.markSignalDirty();
        return removed;
    }

    /** Pushes the current value of one output (or all outputs if port &lt;= 0) along its wires. */
    public static void propagate(Level level, BlockPos origin, ISignalNode out, int port) {
        for (SignalLink l : out.links()) {
            if (port > 0 && l.outPort() != port) continue;
            ISignalNode in = node(level, l.target());
            if (in != null && in.isMachineEnabled() && in.hasPort(l.inPort(), false) && matchesSource(in, l, origin)) {
                in.setInput(l.inPort(), out.getOutput(l.outPort()));
            }
        }
    }

    /** Called when a node is broken: unplug everything on both ends. Returns the number of wires removed. */
    public static int disconnectAll(Level level, BlockPos pos, ISignalNode node) {
        int removed = 0;
        for (SignalLink l : node.links().toArray(SignalLink[]::new)) {
            removed += disconnectOutput(level, pos, l.outPort());
        }
        node.links().clear();
        return removed;
    }

    /** Reconcile both halves after chunk reloads. Never load a chunk to look for a wire. */
    public static boolean pruneDeadLinks(Level level, BlockPos pos, ISignalNode owner, Map<Integer, SignalSource> sources) {
        boolean changed = owner.links().removeIf(link -> {
            if (!owner.hasPort(link.outPort(), true)) return true;
            if (!level.isLoaded(link.target())) return false;
            ISignalNode in = node(level, link.target());
            return in == null || !in.hasPort(link.inPort(), false) || !matchesSource(in, link, pos);
        });
        return sources.entrySet().removeIf(entry -> {
            SignalSource src = entry.getValue();
            int port = entry.getKey();
            if (!owner.hasPort(port, false)) return true;
            if (!level.isLoaded(src.pos())) return false;
            ISignalNode out = node(level, src.pos());
            if (out != null && out.hasPort(src.outPort(), true)
                    && out.links().contains(new SignalLink(src.outPort(), pos, port))) return false;
            owner.setInput(port, 0);
            return true;
        }) || changed;
    }
}
