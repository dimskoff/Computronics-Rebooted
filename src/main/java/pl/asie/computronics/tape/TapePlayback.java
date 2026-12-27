package pl.asie.computronics.tape;

/** Separate the moving tape head from the audio already queued on clients. */
public final class TapePlayback {
    private static final int PACKET_TICKS = 5;
    private static final int PREBUFFER_TICKS = 2 * PACKET_TICKS;
    private static final int SAMPLES_PER_BYTE_TICK = 8 * 20;

    public record Step(int position, int packetOffset, int packetLength) {}

    private final int sampleRate;
    private int position;
    private int sentThrough;
    private int remainder;
    private int ticksUntilPacket;

    public TapePlayback(int position, int sampleRate) {
        this.position = position;
        this.sentThrough = position;
        this.sampleRate = sampleRate;
    }

    public int sampleRate() {
        return sampleRate;
    }

    /** One server tick. The last packet may finish before the head reaches the end. */
    public Step advance(int capacity) {
        int offset = sentThrough;
        if (ticksUntilPacket == 0) {
            int ahead = (remainder + sampleRate * PREBUFFER_TICKS) / SAMPLES_PER_BYTE_TICK;
            sentThrough = position + Math.min(ahead, capacity - position);
            ticksUntilPacket = PACKET_TICKS;
        }
        ticksUntilPacket--;
        remainder += sampleRate;
        position += Math.min(remainder / SAMPLES_PER_BYTE_TICK, capacity - position);
        remainder %= SAMPLES_PER_BYTE_TICK;
        return new Step(position, offset, sentThrough - offset);
    }
}
