package io.github.sirschrolli.kingdomsatwar.worldgen.village;

import io.github.sirschrolli.kingdomsatwar.registry.BuildingSet;
import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import net.minecraft.util.RandomSource;

/**
 * Der Farbklang eines Dorfs (seit 1.0 Beta 17): die Farbe der meisten Dächer, die der übrigen und woraus die Wände sind. Jedes Dorf würfelt
 * einen – so gehören seine Häuser zusammen, gleichen sich aber nicht, und ein Dorf unter roten Ziegeln sieht anders aus als eins unter
 * Schiefer. {@code wall} ist die Wandart eines einzelnen Hauses; welche in einem Dorf vorkommen, bestimmt {@link #wall(RandomSource)}.
 *
 * <pre>
 *            Wandart 0            1                      2                         3
 * Fachwerk   weißes Fachwerk      ockerfarbener Putz     dunkles Fachwerk          Ziegel zwischen Balken
 * Nordisch   Fichte               rot gestrichen         geteert (dunkle Eiche)    hell gestrichen (Birke)
 * Lehm       Lehmputz             Kalkputz               Schlammziegel             Sandstein
 * Pfahlbau   Fichte               rot (Mangrove)         dunkle Eiche              Bambus
 * </pre>
 */
public record VillageTone(VillageStyle style, boolean night, int roofs, int walls, int wall) {
    private static final int ROOFS = 6;
    private static final int WALLS = 4;

    /** Welche Wandarten in einem Dorf vorkommen, je Zeile eine Mischung (öfter genannt heißt öfter gebaut). */
    private static final int[][] MIXES = {{0, 0, 0, 1}, {0, 0, 1, 1, 3}, {0, 0, 2, 2}, {0, 3, 3, 1}};

    /** Der Farbklang eines neuen Dorfs. */
    static VillageTone pick(VillageStyle style, boolean night, RandomSource random) {
        return new VillageTone(style, night, random.nextInt(ROOFS), random.nextInt(WALLS), 0);
    }

    /** Aus dem Spielstand ({@link #pack()}). */
    static VillageTone unpack(VillageStyle style, boolean night, int packed) {
        return new VillageTone(style, night, Math.floorMod(packed & 15, ROOFS), Math.floorMod(packed >> 4 & 15, WALLS), packed >> 8 & 3);
    }

    int pack() {
        return this.roofs | this.walls << 4 | this.wall << 8;
    }

    /** Derselbe Farbklang für ein einzelnes Haus: mit einer der Wandarten, die in diesem Dorf üblich sind. */
    VillageTone wall(RandomSource random) {
        int[] mix = MIXES[this.walls];
        return new VillageTone(this.style, this.night, this.roofs, this.walls, this.night ? 2 : mix[random.nextInt(mix.length)]);
    }

    /** Der Farbklang, den ein geplantes Haus trägt (samt seiner Wandart). */
    VillageTone with(KingdomVillagePiece.Look look) {
        return look.tone() != null ? look.tone() : this;
    }

    /** Womit die meisten Häuser gedeckt sind. */
    public BuildingSet main() {
        if (this.night) {
            return ModBlocks.DARK_SLATE_SHINGLES;
        }
        return switch (this.style) {
            case TIMBER -> switch (this.roofs) {
                case 0, 1, 2 -> ModBlocks.RED_ROOF_TILES;
                case 3, 4 -> ModBlocks.BROWN_ROOF_TILES;
                default -> ModBlocks.DARK_SLATE_SHINGLES;
            };
            case NORDIC -> this.roofs < 4 ? ModBlocks.DARK_SLATE_SHINGLES : ModBlocks.WOODEN_SHINGLES;
            case CLAY -> this.roofs % 3 == 2 ? ModBlocks.BROWN_ROOF_TILES : ModBlocks.LIGHT_ROOF_TILES;
            case STILT -> this.roofs % 3 == 2 ? ModBlocks.DARK_SLATE_SHINGLES : ModBlocks.WOODEN_SHINGLES;
        };
    }

    /** Die zweite Dachfarbe, für etwa jedes dritte Haus. */
    public BuildingSet accent() {
        if (this.night) {
            return this.roofs % 2 == 0 ? ModBlocks.DARK_SLATE_SHINGLES : ModBlocks.WOODEN_SHINGLES;
        }
        return switch (this.style) {
            case TIMBER -> switch (this.roofs) {
                case 0, 5 -> ModBlocks.BROWN_ROOF_TILES;
                case 1, 4 -> ModBlocks.DARK_SLATE_SHINGLES;
                case 2 -> ModBlocks.WOODEN_SHINGLES;
                default -> ModBlocks.RED_ROOF_TILES;
            };
            case NORDIC -> this.roofs < 4 ? ModBlocks.WOODEN_SHINGLES : ModBlocks.DARK_SLATE_SHINGLES;
            case CLAY -> this.roofs % 3 == 1 ? ModBlocks.LIGHT_ROOF_TILES : ModBlocks.BROWN_ROOF_TILES;
            case STILT -> this.roofs % 3 == 0 ? ModBlocks.DARK_SLATE_SHINGLES : ModBlocks.WOODEN_SHINGLES;
        };
    }
}
