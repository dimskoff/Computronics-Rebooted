package pl.asie.computronics.panel;

import net.minecraft.nbt.CompoundTag;

import java.util.HashMap;
import java.util.Map;

/**
 * One mounted component. {@link #id} is the 1-based index of its top-left cell
 * ({@code y * GRID + x + 1}), which is stable for the component's lifetime and is what Lua uses.
 */
public final class PanelComponent {
    public static final int MAX_LABEL = 64;
    public static final int MAX_VALUE = 16;

    public final PanelComponentType type;
    public final int x;
    public final int y;
    // Components are shared with direct OpenComputers callbacks after the layout lock is released.
    public volatile int width;
    public volatile int height;
    public volatile int color;
    public volatile String label = "";
    /** A beta.1 display that could not expand into the new two-cell-per-digit footprint. */
    volatile int compactDigits;
    /** lamp lit / switch on */
    public volatile boolean state;
    /** seven-segment text */
    public volatile String value = "";
    /** value arriving on the input port (lamps, displays) from a wire */
    public volatile int input;
    /** game time until which a button is drawn pressed */
    public volatile long pressedUntil;

    public PanelComponent(PanelComponentType type, int x, int y, int width, int height) {
        this.type = type;
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
        this.color = type.defaultColor;
        if (type == PanelComponentType.SEGMENT) value = "0";
    }

    public int id() {
        return y * PanelLayout.GRID + x + 1;
    }

    public boolean contains(int cx, int cy) {
        return cx >= x && cy >= y && cx < x + width && cy < y + height;
    }

    /** Lamp lit by Lua or by its wire. */
    public boolean lit() {
        return state || input > 0;
    }

    /** What a display shows: its wire input if one is plugged in, else the Lua value. */
    public String shownValue(boolean wired) {
        return wired ? Integer.toString(input) : value;
    }

    public int digits() {
        int compact = compactDigits;
        return compact > 0 ? compact : Math.max(1, width / 2);
    }

    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putString("type", type.id());
        t.putByte("x", (byte) x);
        t.putByte("y", (byte) y);
        t.putByte("w", (byte) width);
        t.putByte("h", (byte) height);
        if (compactDigits > 0) t.putByte("compactDigits", (byte) compactDigits);
        t.putInt("color", color);
        if (!label.isEmpty()) t.putString("label", label);
        if (state) t.putBoolean("state", true);
        if (!value.isEmpty()) t.putString("value", value);
        if (pressedUntil != 0) t.putLong("pressed", pressedUntil);
        if (input != 0) t.putInt("in", input);
        return t;
    }

    public static PanelComponent load(CompoundTag t) {
        PanelComponentType type = PanelComponentType.byName(t.getString("type"));
        if (type == null) return null;
        PanelComponent c = new PanelComponent(type, t.getByte("x"), t.getByte("y"),
                Math.max(1, t.getByte("w")), Math.max(1, t.getByte("h")));
        c.color = t.getInt("color") & 0xFFFFFF;
        if (type == PanelComponentType.SEGMENT) c.compactDigits = Math.clamp(t.getByte("compactDigits"), 0, 4);
        c.label = clip(t.getString("label"), MAX_LABEL);
        c.state = t.getBoolean("state");
        c.value = clip(t.getString("value"), MAX_VALUE);
        c.pressedUntil = t.getLong("pressed");
        c.input = t.getInt("in");
        return c;
    }

    /** Lua view of this component. */
    public Map<String, Object> describe(long gameTime) {
        Map<String, Object> m = new HashMap<>();
        m.put("id", id());
        m.put("type", type.id());
        m.put("x", x + 1);
        m.put("y", y + 1);
        m.put("width", width);
        m.put("height", height);
        m.put("color", color);
        if (type.hasLabel()) m.put("label", label);
        if (type.hasState()) m.put("state", state);
        if (type.isButton()) m.put("pressed", gameTime < pressedUntil);
        if (type.hasInputPort()) m.put("input", input);
        if (type == PanelComponentType.SEGMENT) {
            m.put("value", value);
            m.put("digits", digits());
        }
        return m;
    }

    public static String clip(String s, int max) {
        if (s == null) return "";
        // strip formatting codes so labels can't fake colored chat-like text
        s = s.replace("§", "");
        if (s.length() <= max) return s;
        if (max > 0 && Character.isHighSurrogate(s.charAt(max - 1))) max--;
        return s.substring(0, max);
    }

    /** Apply identical line and total limits to labels entered in the GUI or via OpenComputers. */
    public static String limitLabel(String label, int maxLines, int maxColumns) {
        String[] lines = label.replace("\r\n", "\n").replace('\r', '\n').split("\n", maxLines + 1);
        StringBuilder result = new StringBuilder();
        for (int i = 0; i < Math.min(lines.length, maxLines); i++) {
            if (i > 0) result.append('\n');
            result.append(clip(lines[i], maxColumns));
        }
        return clip(result.toString(), MAX_LABEL);
    }
}
