package io.github.sirschrolli.kingdomsatwar.world.ambience;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;

/** Unter Wasser klingt jedes Gewässer anders (seit 2.0): Welches ist es? */
public enum Waters {
    /** Offenes Meer: Wale antworten einander, Delfine ziehen vorbei. */
    SEA,
    /** Warmes, flaches Meer voller Korallen: Es knistert und wimmelt. */
    REEF,
    /** Unter dem Eis: Es knackt und singt über einem. */
    ICE,
    /** Fluss: Die Strömung rauscht, Kiesel rollen über den Grund. */
    RIVER,
    /** Sumpf: Der Schlamm gluckst, die Frösche hört man nur dumpf. */
    SWAMP,
    /** See, Teich, Brunnen: still, ein paar Blasen. */
    LAKE,
    /** Geflutete Höhle: hohl, von oben fallen Tropfen ins Wasser. */
    CAVE,
    /** Fremde Meere (Schattenwelt, Abgrund): Da singt nichts, was man kennt. */
    DARK,
    /** Die dunkle Hälfte des Urmeers (Tiefseegraben, Leuchtende Tiefe): Der Druck arbeitet, Riesen rufen. */
    TWILIGHT,
    /** Ganz unten: die Schlotfelder brodeln. */
    VENTS,
    /** Die Knochengründe: Gerippe, Flüstern, ein Herzschlag unter dem Sand. */
    BONES,
    /** Die Laternengärten: Es läutet leise. */
    LANTERNS,
    /** Die Kristallklüfte: Die Kristalle singen, der Fels springt. */
    CRYSTALS;

    /** In welchem Gewässer dieses Ohr steckt. */
    public static Waters of(Level level, BlockPos ear) {
        Holder<Biome> biome = level.getBiome(ear);
        String name = biome.unwrapKey().map(key -> key.identifier().getPath()).orElse("");
        Realm realm = Realm.of(level.dimension());
        if (AirField.roofed(level, ear.getX(), ear.getY(), ear.getZ()) && !frozenOver(level, ear)) {
            return CAVE;
        }
        if (realm == Realm.SHADOW || realm == Realm.ABYSS || realm == Realm.VOID) {
            return DARK;
        }
        if (realm == Realm.SEA) {
            switch (name) {
                case "urmeer_trench", "urmeer_glow_depths" -> {
                    return TWILIGHT;
                }
                case "urmeer_vent_fields" -> {
                    return VENTS;
                }
                case "urmeer_bone_fields" -> {
                    return BONES;
                }
                case "urmeer_lantern_gardens" -> {
                    return LANTERNS;
                }
                case "urmeer_crystal_chasm" -> {
                    return CRYSTALS;
                }
                default -> { }
            }
        }
        if (name.contains("frozen") || name.contains("snowy") || name.contains("ice") && !name.contains("spice")) {
            return ICE;
        }
        if (name.contains("coral") || name.contains("reef") || name.equals("warm_ocean") || name.contains("pearl") || name.contains("kelp")) {
            return REEF;
        }
        if (biome.is(BiomeTags.IS_RIVER)) {
            return RIVER;
        }
        if (name.contains("swamp") || name.contains("moor") || name.contains("marsh") || name.contains("bog")) {
            return SWAMP;
        }
        return biome.is(BiomeTags.IS_OCEAN) || biome.is(BiomeTags.IS_DEEP_OCEAN) || realm == Realm.SEA || name.contains("ocean") || name.contains("sea") ? SEA : LAKE;
    }

    /** Eine Eisdecke ist kein Höhlendach. */
    private static boolean frozenOver(Level level, BlockPos ear) {
        BlockPos.MutableBlockPos pos = ear.mutable();
        for (int up = 0; up < 40; up++) {
            pos.move(0, 1, 0);
            var state = level.getBlockState(pos);
            if (!state.getFluidState().is(FluidTags.WATER)) {
                return Matter.of(state) == Matter.ICE;
            }
        }
        return false;
    }

    /** Wie viele Blöcke Wasser über diesem Ohr stehen (höchstens 64; 0: gar keines). */
    public static int depth(Level level, BlockPos ear) {
        BlockPos.MutableBlockPos pos = ear.mutable();
        int depth = 0;
        while (depth < 64 && level.getFluidState(pos).is(FluidTags.WATER)) {
            depth++;
            pos.move(0, 1, 0);
        }
        return depth;
    }

    /** Wie unheimlich es in dieser Tiefe ist: im hellen Wasser gar nicht, ab gut dreißig Blöcken voll. */
    public static float gloom(float depth) {
        return Math.clamp((depth - 7.0f) / 26.0f, 0.0f, 1.0f);
    }
}
