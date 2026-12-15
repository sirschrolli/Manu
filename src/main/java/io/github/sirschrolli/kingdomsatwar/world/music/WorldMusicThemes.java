package io.github.sirschrolli.kingdomsatwar.world.music;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.abyss.AbyssGate;
import io.github.sirschrolli.kingdomsatwar.fae.FaeGate;
import io.github.sirschrolli.kingdomsatwar.urmeer.UrmeerDimension;
import io.github.sirschrolli.kingdomsatwar.voidrealm.VoidGate;
import io.github.sirschrolli.kingdomsatwar.world.ShadowGate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/**
 * Die Musik der Welten (seit 4.0.10): Welche Welt welches eigene Stück hat. Die Stücke entstehen mit
 * {@code tools/audio/world_music.py}; der Client ({@code client.music.WorldMusic}) spielt sie im Wechsel mit der Musik von
 * Minecraft – in den Welten der Mod jedes zweite Stück, in Oberwelt, Nether und End jedes dritte. Das erste Stück nach dem
 * Betreten einer Welt ist ihr eigenes.
 */
public final class WorldMusicThemes {
    /**
     * Das Stück einer Welt.
     *
     * @param day            Klangereignis (ohne Namensraum), etwa {@code music.nether}
     * @param night          ein eigenes Stück für die Nacht (nur die Oberwelt), sonst {@code null}
     * @param every          jedes wievielte Stück ist ein eigenes
     * @param keepUnderwater unter Wasser bleibt die Unterwassermusik von Minecraft (in der Oberwelt)
     */
    public record Theme(String day, @Nullable String night, int every, boolean keepUnderwater) {
        /** Das Stück für jetzt: nachts (oder wenn der Himmel dunkel ist) das Nachtstück, wenn es eines gibt. */
        public String pick(boolean dark) {
            return dark && this.night != null ? this.night : this.day;
        }
    }

    /** Die Welten mit eigener Musik. */
    public static final Map<ResourceKey<Level>, Theme> THEMES;

    static {
        Map<ResourceKey<Level>, Theme> themes = new LinkedHashMap<>();
        themes.put(Level.OVERWORLD, new Theme("music.overworld_day", "music.overworld_night", 3, true));
        themes.put(Level.NETHER, new Theme("music.nether", null, 3, false));
        themes.put(Level.END, new Theme("music.end", null, 3, false));
        themes.put(ShadowGate.SHADOW_WORLD, new Theme("music.shadow_world", null, 2, false));
        themes.put(VoidGate.THE_VOID, new Theme("music.void", null, 2, false));
        themes.put(FaeGate.FAE_REALM, new Theme("music.fae_realm", null, 2, false));
        themes.put(UrmeerDimension.LEVEL, new Theme("music.urmeer", null, 2, false));
        themes.put(AbyssGate.THE_ABYSS, new Theme("music.abyss", null, 2, false));
        THEMES = Map.copyOf(themes);
    }

    private WorldMusicThemes() {}

    /** Alle eigenen Stücke der Welten (Namen der Klangereignisse ohne Namensraum). */
    public static List<String> pieces() {
        List<String> out = new ArrayList<>();
        for (Theme theme : THEMES.values()) {
            out.add(theme.day());
            if (theme.night() != null) {
                out.add(theme.night());
            }
        }
        return out;
    }

    /** Ist dieses Klangereignis eines der Stücke der Welten? */
    public static boolean isPiece(@Nullable Identifier sound) {
        return sound != null && KingdomsAtWar.MODID.equals(sound.getNamespace()) && pieces().contains(sound.getPath());
    }

    /**
     * Der Wechsel mit der Musik von Minecraft: merkt sich je Welt, wie viele Stücke von Minecraft seit dem letzten eigenen
     * liefen.
     */
    public static final class Rotation {
        private final Map<ResourceKey<Level>, Integer> since = new HashMap<>();

        /** Ist in dieser Welt das nächste Stück ein eigenes? Das erste Stück in einer Welt ist es immer. */
        public boolean ownTurn(ResourceKey<Level> level, Theme theme) {
            return this.since.getOrDefault(level, theme.every()) >= theme.every() - 1;
        }

        /** In dieser Welt hat ein Stück begonnen – ein eigenes oder eines von Minecraft. */
        public void started(ResourceKey<Level> level, boolean own) {
            this.since.put(level, own ? 0 : this.since.getOrDefault(level, 0) + 1);
        }
    }
}
