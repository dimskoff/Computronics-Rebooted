package pl.asie.computronics;

import org.junit.jupiter.api.Test;
import pl.asie.computronics.tape.TapePlayback;

import static org.junit.jupiter.api.Assertions.*;

class TapePlaybackTest {
    @Test
    void prebufferDoesNotMoveTheHeadOrSkipBytesOnResume() {
        TapePlayback playback = new TapePlayback(0, 32768);
        TapePlayback.Step first = playback.advance(8192);
        assertEquals(2048, first.packetLength());
        assertEquals(204, first.position());
        TapePlayback.Step resumed = new TapePlayback(first.position(), 32768).advance(8192);
        assertEquals(204, resumed.packetOffset());
        assertEquals(408, resumed.position());
    }

    @Test
    void packetBoundariesAreContinuousAndHeadFollowsSampleRate() {
        for (int rate : new int[]{8192, 32768, 41287, 65536}) {
            TapePlayback playback = new TapePlayback(0, rate);
            int sent = 0;
            for (int tick = 1; tick <= 2000; tick++) {
                TapePlayback.Step next = playback.advance(1_048_576);
                assertEquals(tick * rate / 160, next.position());
                assertEquals(sent, next.packetOffset());
                assertEquals(tick % 5 == 1, next.packetLength() > 0);
                sent += next.packetLength();
                assertTrue(sent >= next.position());
            }
        }
    }

    @Test
    void finalPacketDoesNotCausePrematureEndOrDuplicateData() {
        TapePlayback playback = new TapePlayback(100, 32768);
        TapePlayback.Step first = playback.advance(600);
        assertEquals(500, first.packetLength());
        assertEquals(304, first.position());
        assertEquals(0, playback.advance(600).packetLength());
        TapePlayback.Step last = playback.advance(600);
        assertEquals(600, last.position());
        assertEquals(0, last.packetLength());
    }
}
