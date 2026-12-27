package pl.asie.computronics.block;

import pl.asie.computronics.block.entity.TileIronNote;

public class BlockIronNote extends BlockComputronicsHorizontal {
    public BlockIronNote(Properties properties) {
        super(properties, TileIronNote::new);
    }

    @Override
    protected boolean triggerEvent(net.minecraft.world.level.block.state.BlockState state,
                                   net.minecraft.world.level.Level level, net.minecraft.core.BlockPos pos,
                                   int id, int note) {
        if (id != 0) return super.triggerEvent(state, level, pos, id, note);
        if (level.isClientSide && pl.asie.computronics.config.ComputronicsClientConfig.CLIENT.ironNoteblockParticles.get()) {
            level.addParticle(net.minecraft.core.particles.ParticleTypes.NOTE,
                    pos.getX() + 0.5, pos.getY() + 1.2, pos.getZ() + 0.5, note / 24.0, 0, 0);
        }
        return true;
    }
}
