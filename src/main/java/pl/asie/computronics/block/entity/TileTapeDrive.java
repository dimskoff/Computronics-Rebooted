package pl.asie.computronics.block.entity;

import li.cil.oc.api.Network;
import li.cil.oc.api.machine.Arguments;
import li.cil.oc.api.machine.Callback;
import li.cil.oc.api.machine.Context;
import li.cil.oc.api.network.Visibility;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.network.PacketDistributor;
import pl.asie.computronics.config.ComputronicsServerConfig;
import pl.asie.computronics.init.ModBlockEntities;
import pl.asie.computronics.init.ModSounds;
import pl.asie.computronics.item.ItemTape;
import pl.asie.computronics.network.AudioStreamPayload;
import pl.asie.computronics.tape.TapePlayback;
import pl.asie.computronics.tape.TapeStorage;

import java.nio.charset.StandardCharsets;

/**
 * Cassette tape drive. Lua API is compatible with the original Computronics {@code tape_drive}.
 * <p>
 * While PLAYING, the drive reads DFPWM data from the tape at 32768 samples/s * speed (4096 bytes/s)
 * and streams it to nearby clients, which decode and play it through OpenAL.
 */
public class TileTapeDrive extends TileEntityComputronics {
    public enum State { STOPPED, PLAYING, FORWARDING, REWINDING }

    /** DFPWM base sample rate: 32768 Hz = 4096 bytes per second at speed 1.0. */
    public static final int BASE_SAMPLE_RATE = 32768;
    private static final int SEEK_BYTES_PER_TICK = 2048; // fast-forward/rewind at ~10x real time

    private static final String TAG_POSITION = "tapePosition";

    private volatile ItemStack tapeStack = ItemStack.EMPTY;
    private long insertTime;
    private String mediaToken;
    private volatile State state = State.STOPPED;
    private volatile int position;
    private volatile float speed = 1.0f;
    private volatile float volume = 1.0f;

    // transient playback state
    private int streamId;
    private TapePlayback playback;

    public TileTapeDrive(BlockPos pos, BlockState state) {
        super(ModBlockEntities.TAPE_DRIVE.get(), pos, state);
        node = Network.newNode(this, Visibility.Network)
                .withComponent("tape_drive", Visibility.Network)
                .create();
    }

    // ------------------------------------------------------------------ accessors

    public ItemStack getTape() {
        return tapeStack;
    }

    public long getInsertTime() {
        return insertTime;
    }

    public State getState() {
        return state;
    }

    private TapeStorage storage() {
        if (tapeStack.isEmpty() || !(tapeStack.getItem() instanceof ItemTape itemTape)) return null;
        if (level == null || level.isClientSide) return null;
        return TapeStorage.get(ItemTape.getOrCreateStorageId(tapeStack), itemTape.getCapacity());
    }

    private int capacity() {
        return tapeStack.getItem() instanceof ItemTape item ? item.getCapacity() : 0;
    }

    private void flushTape(boolean unload) {
        if (level != null && !level.isClientSide && !tapeStack.isEmpty()) {
            TapeStorage.flush(ItemTape.getStorageId(tapeStack), unload);
        }
    }

    // ------------------------------------------------------------------ insertion / removal

    public ItemInteractionResult onInteract(Player player, InteractionHand hand) {
        if (level == null) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        ItemStack held = player.getItemInHand(hand);
        if (tapeStack.isEmpty() && held.getItem() instanceof ItemTape) {
            if (!level.isClientSide && !isMachineEnabled()) return ItemInteractionResult.FAIL;
            if (!level.isClientSide) insertTape(held.split(1));
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        if (!tapeStack.isEmpty() && held.isEmpty()) {
            if (!level.isClientSide) player.setItemInHand(hand, removeTape());
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    private void insertTape(ItemStack stack) {
        tapeStack = stack;
        mediaToken = java.util.UUID.randomUUID().toString();
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        position = data != null ? Math.clamp(data.copyTag().getInt(TAG_POSITION), 0, capacity()) : 0;
        insertTime = level.getGameTime();
        setState(State.STOPPED);
        playSound(ModSounds.TAPE_INSERT.get());
        markUpdated();
        if (node != null) node.sendToReachable("computer.signal", "tape_inserted");
    }

    /** Removes the tape, remembering the head position on the item. */
    public ItemStack removeTape() {
        if (tapeStack.isEmpty()) return ItemStack.EMPTY;
        setState(State.STOPPED);
        ItemStack out = tapeStack;
        final int pos = position;
        CustomData.update(DataComponents.CUSTOM_DATA, out, tag -> tag.putInt(TAG_POSITION, pos));
        flushTape(true);
        tapeStack = ItemStack.EMPTY;
        mediaToken = null;
        position = 0;
        insertTime = 0;
        if (level != null) playSound(ModSounds.TAPE_EJECT.get());
        markUpdated();
        if (node != null) node.sendToReachable("computer.signal", "tape_removed");
        return out;
    }

    private void setState(State newState) {
        if (state == newState) return;
        State old = state;
        state = newState;
        if (old == State.PLAYING) sendStop();
        if (newState == State.PLAYING) restartPlayback();
        markUpdated();
    }

    private void restartPlayback() {
        if (state != State.PLAYING) return;
        if (position >= capacity()) {
            setState(State.STOPPED);
            return;
        }
        streamId++;
        playback = new TapePlayback(position, Math.round(BASE_SAMPLE_RATE * speed));
    }

    // ------------------------------------------------------------------ ticking

    @Override
    public void tickServer(Level level, BlockPos pos, BlockState blockState) {
        super.tickServer(level, pos, blockState);
        switch (state) {
            case PLAYING -> tickPlayback((ServerLevel) level);
            case FORWARDING, REWINDING -> tickSeek();
            default -> { }
        }
    }

    private void tickPlayback(ServerLevel level) {
        TapePlayback.Step step = playback.advance(capacity());
        if (step.packetLength() > 0) {
            TapeStorage s = storage();
            if (s == null) {
                setState(State.STOPPED);
                return;
            }
            byte[] chunk = s.read(step.packetOffset(), step.packetLength());
            int range = ComputronicsServerConfig.SERVER.tapeDriveAudioRadius.get();
            BlockPos p = getBlockPos();
            PacketDistributor.sendToPlayersNear(level, null, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5,
                    range + 16,
                    new AudioStreamPayload(p, streamId, playback.sampleRate(), volume, range, chunk));
        }
        position = step.position();
        if (position >= capacity()) {
            // Let the client drain the last packet.
            state = State.STOPPED;
            markUpdated();
        }
        setChanged();
    }

    private void tickSeek() {
        int delta = state == State.FORWARDING ? SEEK_BYTES_PER_TICK : -SEEK_BYTES_PER_TICK;
        int target = Math.clamp(position + delta, 0, capacity());
        position = target;
        if (target == 0 || target == capacity()) setState(State.STOPPED);
        setChanged();
    }

    private void sendStop() {
        if (level instanceof ServerLevel sl) {
            BlockPos p = getBlockPos();
            int range = ComputronicsServerConfig.SERVER.tapeDriveAudioRadius.get();
            PacketDistributor.sendToPlayersNear(sl, null, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5,
                    range + 32, AudioStreamPayload.stop(p));
        }
    }

    @Override
    public void setRemoved() {
        if (state == State.PLAYING) sendStop();
        flushTape(true);
        super.setRemoved();
    }

    @Override
    public void onChunkUnloaded() {
        flushTape(true);
        super.onChunkUnloaded();
    }

    // ------------------------------------------------------------------ Lua API

    @Callback(direct = true, doc = "function():boolean -- Returns true if a tape is inserted.")
    public Object[] isReady(Context context, Arguments args) {
        return new Object[]{!tapeStack.isEmpty()};
    }

    @Callback(doc = "function():string -- Token valid only for this insertion. Pass it to seek/write to detect replacement.")
    public Object[] getMediaToken(Context context, Arguments args) {
        return new Object[]{mediaToken};
    }

    private boolean sameMedia(Arguments args) {
        return args.count() < 2 || args.checkString(1).equals(mediaToken);
    }

    @Callback(direct = true, doc = "function():boolean -- Returns true if the head is at the end of the tape.")
    public Object[] isEnd(Context context, Arguments args) {
        return new Object[]{position >= capacity()};
    }

    @Callback(direct = true, doc = "function():number -- Returns the size of the tape in bytes.")
    public Object[] getSize(Context context, Arguments args) {
        return new Object[]{capacity()};
    }

    @Callback(direct = true, doc = "function():number -- Returns the current position of the tape head.")
    public Object[] getPosition(Context context, Arguments args) {
        return new Object[]{position};
    }

    @Callback(doc = "function(offset:number[, token:string]):number -- Seeks by the given amount of bytes (negative = backwards). Returns the amount actually moved.")
    public Object[] seek(Context context, Arguments args) {
        if (!sameMedia(args)) return new Object[]{null, "tape changed"};
        if (tapeStack.isEmpty()) return new Object[]{null, "no tape"};
        int offset = args.checkInteger(0);
        int target = Math.clamp((long) position + offset, 0, capacity());
        int moved = target - position;
        position = target;
        if (moved != 0) restartPlayback();
        setChanged();
        return new Object[]{moved};
    }

    @Callback(doc = "function([length:number]):number or string -- Reads one byte (as a number) or up to length bytes (as a string).")
    public Object[] read(Context context, Arguments args) {
        TapeStorage s = storage();
        if (s == null) return new Object[]{null, tapeStack.isEmpty() ? "no tape" : "tape unavailable"};
        if (args.count() == 0) {
            if (position >= capacity()) return new Object[]{null};
            int b = s.readByte(position);
            if (b < 0) return new Object[]{null};
            position++;
            restartPlayback();
            setChanged();
            return new Object[]{b};
        }
        int length = Math.max(0, Math.min(args.checkInteger(0), 256 * 1024));
        byte[] data = s.read(position, Math.min(length, capacity() - position));
        position += data.length;
        if (data.length > 0) restartPlayback();
        setChanged();
        return new Object[]{data};
    }

    @Callback(doc = "function(data:number or string[, token:string]):number -- Writes a byte (number) or a string at the head position. Returns bytes written.")
    public Object[] write(Context context, Arguments args) {
        if (!sameMedia(args)) return new Object[]{null, "tape changed"};
        TapeStorage s = storage();
        if (s == null) return new Object[]{null, tapeStack.isEmpty() ? "no tape" : "tape unavailable"};
        byte[] bytes;
        if (args.isInteger(0) || args.isDouble(0)) {
            bytes = new byte[]{(byte) args.checkInteger(0)};
        } else if (args.isByteArray(0)) {
            bytes = args.checkByteArray(0);
        } else {
            bytes = args.checkString(0).getBytes(StandardCharsets.ISO_8859_1);
        }
        int written = s.write(position, bytes, capacity() - position);
        position += written;
        if (written > 0) restartPlayback();
        setChanged();
        return new Object[]{written};
    }

    @Callback(direct = true, doc = "function():string -- Returns STOPPED, PLAYING, FORWARDING or REWINDING.")
    public Object[] getState(Context context, Arguments args) {
        return new Object[]{state.name()};
    }

    @Callback(doc = "function():boolean -- Starts playback.")
    public Object[] play(Context context, Arguments args) {
        if (tapeStack.isEmpty()) return new Object[]{false, "no tape"};
        if (position >= capacity()) return new Object[]{false, "end of tape"};
        if (storage() == null) return new Object[]{false, "tape unavailable"};
        setState(State.PLAYING);
        return new Object[]{true};
    }

    @Callback(doc = "function():boolean -- Stops playback / seeking.")
    public Object[] stop(Context context, Arguments args) {
        setState(State.STOPPED);
        return new Object[]{true};
    }

    @Callback(doc = "function():boolean -- Fast-forwards until stopped or the end is reached.")
    public Object[] forward(Context context, Arguments args) {
        if (tapeStack.isEmpty()) return new Object[]{false, "no tape"};
        setState(State.FORWARDING);
        return new Object[]{true};
    }

    @Callback(doc = "function():boolean -- Stops and rewinds the tape to the beginning.")
    public Object[] rewind(Context context, Arguments args) {
        if (tapeStack.isEmpty()) return new Object[]{false, "no tape"};
        setState(State.STOPPED);
        position = 0;
        playSound(ModSounds.TAPE_REWIND.get());
        setChanged();
        return new Object[]{true};
    }

    @Callback(direct = true, doc = "function():string -- Returns the tape label.")
    public Object[] getLabel(Context context, Arguments args) {
        if (tapeStack.isEmpty()) return new Object[]{""};
        String label = ItemTape.getLabel(tapeStack);
        return new Object[]{label != null ? label : ""};
    }

    @Callback(doc = "function(label:string):string -- Sets the tape label.")
    public Object[] setLabel(Context context, Arguments args) {
        if (tapeStack.isEmpty()) return new Object[]{null, "no tape"};
        String label = args.checkString(0);
        if (label.codePointCount(0, label.length()) > 64) label = label.substring(0, label.offsetByCodePoints(0, 64));
        ItemTape.setLabel(tapeStack, label);
        markUpdated();
        return new Object[]{label};
    }

    @Callback(doc = "function():boolean -- Ejects the tape in front of the drive.")
    public Object[] eject(Context context, Arguments args) {
        if (tapeStack.isEmpty() || level == null) return new Object[]{false};
        ItemStack out = removeTape();
        BlockPos p = getBlockPos().relative(getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING));
        Containers.dropItemStack(level, p.getX(), p.getY(), p.getZ(), out);
        return new Object[]{true};
    }

    @Callback(direct = true, doc = "function():number -- Returns the playback speed.")
    public Object[] getSpeed(Context context, Arguments args) {
        return new Object[]{(double) speed};
    }

    @Callback(doc = "function(speed:number):boolean -- Sets the playback speed (0.25 - 2.0).")
    public Object[] setSpeed(Context context, Arguments args) {
        double v = args.checkDouble(0);
        if (!Double.isFinite(v) || v < 0.25 || v > 2.0) return new Object[]{false, "speed must be between 0.25 and 2.0"};
        if (speed != (float) v) {
            speed = (float) v;
            restartPlayback();
        }
        setChanged();
        return new Object[]{true};
    }

    @Callback(direct = true, doc = "function():number -- Returns the playback volume.")
    public Object[] getVolume(Context context, Arguments args) {
        return new Object[]{(double) volume};
    }

    @Callback(doc = "function(volume:number):boolean -- Sets the playback volume (0.0 - 1.0).")
    public Object[] setVolume(Context context, Arguments args) {
        double v = args.checkDouble(0);
        if (!Double.isFinite(v)) return new Object[]{false, "volume must be finite"};
        volume = (float) Math.clamp(v, 0.0, 1.0);
        setChanged();
        return new Object[]{true};
    }

    // ------------------------------------------------------------------ helpers

    private void playSound(SoundEvent sound) {
        if (level != null && !level.isClientSide) {
            level.playSound(null, getBlockPos(), sound, SoundSource.BLOCKS, 0.6f, 1.0f);
        }
    }

    private void markUpdated() {
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(getBlockPos(), getBlockState(), getBlockState(), 3);
        }
    }

    // ------------------------------------------------------------------ persistence & sync

    @Override
    public void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (!tapeStack.isEmpty()) tag.put("tape", tapeStack.save(registries));
        tag.putString("state", state == State.PLAYING ? State.PLAYING.name() : State.STOPPED.name());
        tag.putInt("position", position);
        tag.putFloat("speed", speed);
        tag.putFloat("volume", volume);
        flushTape(false);
    }

    @Override
    public void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        tapeStack = tag.contains("tape") ? ItemStack.parse(registries, tag.getCompound("tape")).orElse(ItemStack.EMPTY) : ItemStack.EMPTY;
        mediaToken = tapeStack.isEmpty() ? null : java.util.UUID.randomUUID().toString();
        state = parseState(tag.getString("state"));
        if (capacity() == 0) state = State.STOPPED;
        position = Math.clamp(tag.getInt("position"), 0, capacity());
        speed = tag.contains("speed") ? tag.getFloat("speed") : 1.0f;
        volume = tag.contains("volume") ? tag.getFloat("volume") : 1.0f;
        if (!(speed >= 0.25f && speed <= 2.0f)) speed = 1.0f;
        if (!(volume >= 0.0f && volume <= 1.0f)) volume = 1.0f;
        if (state == State.PLAYING && position >= capacity()) state = State.STOPPED;
        restartPlayback();
    }

    private static State parseState(String s) {
        try {
            return State.valueOf(s);
        } catch (IllegalArgumentException e) {
            return State.STOPPED;
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        if (!tapeStack.isEmpty()) tag.put("tape", tapeStack.save(registries));
        tag.putLong("insertTime", insertTime);
        tag.putString("state", state.name());
        return tag;
    }

    @Override
    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        tapeStack = tag.contains("tape") ? ItemStack.parse(registries, tag.getCompound("tape")).orElse(ItemStack.EMPTY) : ItemStack.EMPTY;
        insertTime = tag.getLong("insertTime");
        state = parseState(tag.getString("state"));
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void onDataPacket(net.minecraft.network.Connection net, ClientboundBlockEntityDataPacket pkt, HolderLookup.Provider registries) {
        handleUpdateTag(pkt.getTag(), registries);
    }
}
