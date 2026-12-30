package io.github.sirschrolli.kingdomsatwar.world.ambience;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/**
 * Orte, die ihren eigenen Klang mitbringen, egal in welchem Biom sie stehen (seit 2.0): erkannt an dem, woraus sie gebaut oder gewachsen sind.
 * Wer sucht, ist {@link Landmarks}.
 */
public enum Landmark {
    /** Netherfestung: Ketten klirren, irgendwo wird geschmiedet. */
    FORTRESS(0.7f, 13, false),
    /** Bastion: Trommeln und Grunzen der Piglins. */
    BASTION(0.6f, 14, false),
    /** Endstadt: Purpur summt, Glöckchen, etwas klappert in seiner Schale. */
    END_CITY(0.6f, 13, false),
    /** Versunkene Tempel und Häuser: leiser Gesang (nur unter Wasser). */
    RUIN(0.06f, 24, true),
    /** Lebende Korallen: Es knistert (nur unter Wasser). */
    REEF(0.25f, 16, true);

    private static final Map<Block, Optional<Landmark>> KNOWN = new ConcurrentHashMap<>();

    private final float plenty;
    private final int reach;
    private final boolean sunken;

    Landmark(float plenty, int reach, boolean sunken) {
        this.plenty = plenty;
        this.reach = reach;
        this.sunken = sunken;
    }

    /** So viele Treffer je Tick heißen: mittendrin. */
    public float plenty() {
        return this.plenty;
    }

    /** So weit (Blöcke) wird gesucht. */
    public int reach() {
        return this.reach;
    }

    /** Zählt nur unter Wasser. */
    public boolean sunken() {
        return this.sunken;
    }

    /** Wozu dieser Block gehört ({@code null}: zu nichts Besonderem). */
    public static @Nullable Landmark of(BlockState state) {
        return state.isAir() ? null : KNOWN.computeIfAbsent(state.getBlock(), block -> Optional.ofNullable(judge(BuiltInRegistries.BLOCK.getKey(block).getPath()))).orElse(null);
    }

    private static @Nullable Landmark judge(String name) {
        if (name.contains("nether_brick")) {
            return FORTRESS;
        }
        if (name.contains("blackstone") && (name.contains("brick") || name.contains("polished") || name.contains("gilded") || name.contains("chiseled"))) {
            return BASTION;
        }
        if (name.contains("purpur") || name.startsWith("end_stone_brick")) {
            return END_CITY;
        }
        if (name.contains("coral")) {
            return name.contains("dead") ? null : REEF;
        }
        if (name.contains("prismarine") || name.equals("sea_lantern") || name.contains("stone_brick") || name.contains("sandstone") && (name.startsWith("cut_")
                || name.startsWith("chiseled_") || name.startsWith("smooth_"))) {
            return RUIN;
        }
        return null;
    }
}
