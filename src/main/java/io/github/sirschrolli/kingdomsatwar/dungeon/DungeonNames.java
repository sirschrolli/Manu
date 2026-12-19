package io.github.sirschrolli.kingdomsatwar.dungeon;

import net.minecraft.network.chat.Component;

/** Die Namen der Dungeons (seit 3.2.5): je Art acht, welcher es ist, entscheidet der Samen. */
public final class DungeonNames {
    /** So viele Namen hat jede Art. */
    public static final int COUNT = 8;

    private DungeonNames() {}

    public static Component name(DungeonTheme theme, long seed) {
        return Component.translatable(key(theme, (int) Math.floorMod(seed >>> 7, (long) COUNT)));
    }

    public static String key(DungeonTheme theme, int n) {
        return "dungeon.kingdomsatwar.name." + theme.id() + "." + n;
    }
}
