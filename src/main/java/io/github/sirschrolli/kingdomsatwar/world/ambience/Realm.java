package io.github.sirschrolli.kingdomsatwar.world.ambience;

import io.github.sirschrolli.kingdomsatwar.abyss.AbyssGate;
import io.github.sirschrolli.kingdomsatwar.arena.ArcaneSphere;
import io.github.sirschrolli.kingdomsatwar.arena.BossArenaKind;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonRealm;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonTheme;
import io.github.sirschrolli.kingdomsatwar.fae.FaeGate;
import io.github.sirschrolli.kingdomsatwar.mirror.MirrorRealm;
import io.github.sirschrolli.kingdomsatwar.urmeer.UrmeerDimension;
import io.github.sirschrolli.kingdomsatwar.voidrealm.VoidGate;
import io.github.sirschrolli.kingdomsatwar.world.ShadowGate;
import java.util.Map;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;

/** Welche Welt es ist, soweit es den Klang angeht (seit 2.0): wie unheimlich es dort zugeht und was dort Seltenes geschieht ({@link Happening}, je Minute). */
public enum Realm {
    OVERWORLD(Map.of(Happening.DEEP_GIANT, 0.14f)),
    NETHER(Map.of(Happening.QUAKE, 0.3f)),
    END(Map.of(Happening.BOULDER, 0.45f, Happening.ENDERMEN, 0.45f)),
    SHADOW(Map.of(Happening.STALKER, 0.3f, Happening.GIANT, 0.2f, Happening.BREAK, 0.12f, Happening.CALLING, 0.25f)),
    VOID(Map.of(Happening.STALKER, 0.15f, Happening.GIANT, 0.2f, Happening.BREAK, 0.16f, Happening.CALLING, 0.2f, Happening.BOULDER, 0.3f)),
    FAE(Map.of(Happening.FAE_CHOIR, 0.7f)),
    ABYSS(Map.of(Happening.STALKER, 0.28f, Happening.GIANT, 0.22f, Happening.BREAK, 0.24f, Happening.CALLING, 0.28f)),
    /** Das Urmeer. */
    SEA(Map.of(Happening.DEEP_GIANT, 0.35f)),
    DUNGEON(Map.of()),
    /** Kampfdimensionen: Da hat die Musik Vorrang. */
    ARENA(Map.of()),
    /** Welten anderer Mods. */
    OTHER(Map.of());

    private final Map<Happening, Float> happenings;

    Realm(Map<Happening, Float> happenings) {
        this.happenings = happenings;
    }

    public static Realm of(ResourceKey<Level> world) {
        if (world == Level.OVERWORLD) {
            return OVERWORLD;
        }
        if (world == Level.NETHER) {
            return NETHER;
        }
        if (world == Level.END) {
            return END;
        }
        if (world == ShadowGate.SHADOW_WORLD) {
            return SHADOW;
        }
        if (world == VoidGate.THE_VOID) {
            return VOID;
        }
        if (world == FaeGate.FAE_REALM) {
            return FAE;
        }
        if (world == AbyssGate.THE_ABYSS) {
            return ABYSS;
        }
        if (world == UrmeerDimension.LEVEL) {
            return SEA;
        }
        if (DungeonTheme.of(world) != null) {
            return DUNGEON;
        }
        return BossArenaKind.isArena(world) || world == ArcaneSphere.LEVEL || world == MirrorRealm.LEVEL ? ARENA : OTHER;
    }

    /** Was hier alle paar Minuten geschieht: wie oft je Minute im Schnitt. */
    public Map<Happening, Float> happenings() {
        return this.happenings;
    }

    /**
     * Wie unheimlich es hier ist (0 bis 1).
     *
     * @param y     Höhe des Ohrs
     * @param top   Höhe der Oberfläche darüber
     * @param light Fackellicht am Ohr (0 bis 15)
     */
    public float scare(double y, double top, int light) {
        float dark = Mth.clamp(1.08f - light / 15.0f * 0.3f, 0.78f, 1.08f);
        return switch (this) {
            // unten am Lavameer ist es schlimmer als oben unter der Decke
            case NETHER -> Mth.clamp((0.6f - (float) (y - 30.0) * 0.002f) * dark, 0.35f, 0.7f);
            case SHADOW -> Math.max(0.58f * dark, CaveFlavor.scare(y, top, light));
            case VOID, END -> 0.55f * dark;
            case ABYSS -> 0.8f * dark;
            case FAE -> CaveFlavor.scare(y, top, light) * 0.35f;
            // jede Ebene unheimlicher als die darüber
            case DUNGEON -> floorScare(DungeonRealm.floorOf(y)) * dark;
            case ARENA -> 0.0f;
            default -> CaveFlavor.scare(y, top, light);
        };
    }

    /** Die oberste Ebene eines Dungeons ist noch fast harmlos, ab der fünften ist es so schlimm wie ganz unten in der Welt. */
    public static float floorScare(int floor) {
        return Mth.clamp(0.34f + Math.max(0, floor) * 0.15f, 0.0f, 0.95f);
    }
}
