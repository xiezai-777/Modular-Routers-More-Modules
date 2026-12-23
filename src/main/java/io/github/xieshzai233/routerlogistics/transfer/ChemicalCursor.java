package io.github.xieshzai233.routerlogistics.transfer;

/** Bounded source cursors in the module state. Keep the existing buffer key across upgrades. */
public final class ChemicalCursor {
    public static final int TARGETS = 8;
    private static final String BUFFER = "chemical_slot_cursor";
    private static final String INPUT = "chemical_input_cursor_";

    private ChemicalCursor() {}

    public static String key(int input) {
        if (input < 0) return BUFFER;
        if (input >= TARGETS) throw new IllegalArgumentException("Unknown distributor input");
        return INPUT + input;
    }

    static boolean isCursor(String key) {
        if (BUFFER.equals(key)) return true;
        if (!key.startsWith(INPUT) || key.length() != INPUT.length() + 1) return false;
        int index = key.charAt(INPUT.length()) - '0';
        return index >= 0 && index < TARGETS;
    }
}
