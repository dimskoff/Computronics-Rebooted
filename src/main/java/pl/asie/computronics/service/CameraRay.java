package pl.asie.computronics.service;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.Optional;

/** Like Level.clip with COLLIDER and no fluids, stopping at the first unloaded cell. */
public final class CameraRay {
    private CameraRay() {}

    /** Returns null if the visible ray crosses an unloaded chunk before hitting anything. */
    @Nullable
    public static BlockHitResult clip(Level level, BlockPos host, Vec3 start, Vec3 end) {
        Optional<BlockHitResult> result = BlockGetter.traverseBlocks(start, end, level, (world, pos) -> {
            if (pos.equals(host)) return null;
            if (!world.isLoaded(pos)) return Optional.empty();
            var state = world.getBlockState(pos);
            var hit = world.clipWithInteractionOverride(start, end, pos, state.getCollisionShape(world, pos), state);
            return hit == null ? null : Optional.of(hit);
        }, world -> Optional.of(BlockHitResult.miss(end, Direction.UP, BlockPos.containing(end))));
        return result.orElse(null);
    }
}
