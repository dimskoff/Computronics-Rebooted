package pl.asie.computronics.panel;

import java.util.ArrayDeque;

/** Shared by all computers writing to one panel, including concurrent direct callbacks. */
public final class PanelUpdateLimit {
    private final ArrayDeque<Long> updates = new ArrayDeque<>();

    public synchronized boolean tryAcquire(long tick, int limit) {
        while (!updates.isEmpty() && tick - updates.getFirst() >= 20) updates.removeFirst();
        if (updates.size() >= limit) return false;
        updates.addLast(tick);
        return true;
    }
}
