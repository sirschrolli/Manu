package io.github.sirschrolli.kingdomsatwar.worldgen.site;

import io.github.sirschrolli.kingdomsatwar.block.dungeon.DungeonGateBlock;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonTheme;
import io.github.sirschrolli.kingdomsatwar.nest.CocoonBlock;
import io.github.sirschrolli.kingdomsatwar.nest.SpiderEggsBlock;
import io.github.sirschrolli.kingdomsatwar.registry.ClockTower;
import io.github.sirschrolli.kingdomsatwar.registry.Dungeons;
import io.github.sirschrolli.kingdomsatwar.registry.FungalGear;
import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.NestGear;
import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SeaPickleBlock;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * Der Eingang eines Dungeons (seit 3.2.5): ein steinernes Tor in der Stirn eines runden Hügels, links und rechts Flügelmauern, die mit
 * dem Hang absteigen, und darin der Schlund – wer hineintritt, wird in den Dungeon dahinter gezogen
 * ({@link io.github.sirschrolli.kingdomsatwar.dungeon.DungeonWorlds}). Welcher Art der Dungeon ist, entscheidet die Gegend:
 *
 * <ul>
 *   <li>im Schnee das <b>Frosttor</b> – Packeis und Blaueis, Eiszapfen, Eisstacheln ringsum, ein verschneiter Hügel;</li>
 *   <li>in Wüste, Steppe und Tafelland das <b>Glutportal</b> – Schwarzstein und Basalt, Magma in Rinnen, Ketten, Feuerschalen;</li>
 *   <li>am Strand und im Sumpf das <b>Flutentor</b> – Prismarin im Sand, Meeresleuchten, Pfützen mit Seegras;</li>
 *   <li>auf Gipfeln, windigen Hügeln und Bergwiesen (seit 3.3.6) das <b>Zahnradtor</b> – Pfeiler aus Uhrwerk, ein Sturz aus Bronze mit
 *   einem Zifferblatt, zwei große Zahnräder neben dem Weg, Schlote aus Kupfer, aus denen Dampf steigt;</li>
 *   <li>sonst das <b>Gruftportal</b> – verwitterte Steinziegel, Grabsteine mit Kerzen, Wächterstatuen, ein grüner Hügel mit Büschen.</li>
 * </ul>
 *
 * Über jedem Schlund erhebt sich seit 1.0 Beta 17 ein eigenes Wahrzeichen ({@link DungeonGates}), und der Hügel bricht an den Seiten in
 * Felsstufen ab, statt wie ein Treppenberg dazuliegen.
 *
 * <p>Eigene Koordinaten: der Fuß des Schlunds bei (0, 0, 0), y = 0 ist der erste freie Block über dem Boden; der Schlund blickt nach
 * Süden (+z), dahinter (−z) der Hügel.
 */
public final class DungeonSite {
    private DungeonSite() {}

    /** Wie weit der Hügel zu den Seiten reicht (|x|). */
    private static final int SIDE = 15;
    /** Die hinterste Reihe des Hügels (z). */
    private static final int BACK = -22;
    /** Bis wohin die Flügelmauern neben dem Tor reichen (|x|). */
    private static final int WING = 7;

    static Optional<Structure.GenerationStub> plan(Structure.GenerationContext context, SiteTerrain terrain, long seed) {
        BlockPos origin = Kit.land(context, terrain, 6, 3);
        if (origin == null) {
            return Optional.empty();
        }
        DungeonTheme theme = theme(terrain.biome(origin.getX(), origin.getY(), origin.getZ()));
        return Kit.stub(piece(origin, Kit.rotation(seed), seed, theme));
    }

    static SitePiece piece(BlockPos origin, Rotation rotation, long seed, DungeonTheme theme) {
        return new SitePiece(SiteKind.DUNGEON, 0, origin, rotation, seed, new int[] {theme.ordinal()}, box(origin, rotation));
    }

    static BoundingBox box(BlockPos origin, Rotation rotation) {
        return SitePiece.box(origin, rotation, -SIDE, -12, BACK, SIDE, 26, 13);
    }

    /**
     * Welche Art von Dungeon in dieser Gegend: Kälte, Strand und Sumpf, Wüste und Tafelberge (seit 3.3.3), dunkle Wälder und Dschungel
     * (seit 3.3.4), Pilzinseln und alte Taigas (seit 3.3.5), Gipfel, windige Hügel und Bergwiesen (seit 3.3.6), Hitze – sonst eine Gruft.
     * (Öffentlich, seit 3.4.2: {@code /kaw structure dungeon_<art>} sucht damit die Eingänge einer Art.)
     */
    public static DungeonTheme theme(Holder<Biome> biome) {
        float t = biome.value().getBaseTemperature();
        if (t < 0.2f) {
            return DungeonTheme.ICE;
        }
        if (biome.is(BiomeTags.IS_BEACH) || biome.is(Biomes.SWAMP) || biome.is(Biomes.MANGROVE_SWAMP)) {
            return DungeonTheme.SUNKEN;
        }
        if (biome.is(Biomes.DESERT) || biome.is(BiomeTags.IS_BADLANDS)) {
            return DungeonTheme.TOMB;
        }
        if (biome.is(Biomes.DARK_FOREST) || biome.is(Biomes.PALE_GARDEN) || biome.is(BiomeTags.IS_JUNGLE)) {
            return DungeonTheme.NEST;
        }
        if (biome.is(Biomes.MUSHROOM_FIELDS) || biome.is(Biomes.OLD_GROWTH_PINE_TAIGA) || biome.is(Biomes.OLD_GROWTH_SPRUCE_TAIGA)) {
            return DungeonTheme.FUNGAL;
        }
        if (biome.is(Biomes.STONY_PEAKS) || biome.is(Biomes.MEADOW) || biome.is(Biomes.WINDSWEPT_HILLS) || biome.is(Biomes.WINDSWEPT_GRAVELLY_HILLS)
                || biome.is(Biomes.WINDSWEPT_FOREST)) {
            return DungeonTheme.CLOCKWORK;
        }
        if (t >= 1.5f) {
            return DungeonTheme.FORGE;
        }
        return DungeonTheme.CRYPT;
    }

    /** Die Baustoffe einer Art: Hügel (Oberfläche, Füllung, Gestein), Weg (zwei Sorten, Rand), Tor und Flügelmauern. */
    private record Look(BlockState top, BlockState fill, BlockState rock, BlockState path, BlockState path2, BlockState edge,
            BlockState pillar, BlockState lintel, BlockState key, BlockState sill, BlockState wall, BlockState wall2, Block stairs,
            Block slab) {}

    private static Look look(DungeonTheme theme) {
        return switch (theme) {
            case ICE -> {
                BlockState rime = ModBlocks.RIME_STONE.base().get().defaultBlockState();
                yield new Look(Kit.s(Blocks.SNOW_BLOCK), Kit.s(Blocks.PACKED_ICE), Kit.s(Blocks.BLUE_ICE),
                        Kit.s(Blocks.PACKED_ICE), rime, Kit.s(Blocks.SNOW_BLOCK),
                        Kit.s(Blocks.PACKED_ICE), Kit.s(Blocks.PACKED_ICE), Kit.s(Blocks.BLUE_ICE), Kit.s(Blocks.POLISHED_DIORITE),
                        Kit.s(Blocks.PACKED_ICE), rime, ModBlocks.RIME_STONE.stairs().get(), ModBlocks.RIME_STONE.slab().get());
            }
            case FORGE -> new Look(Kit.s(Blocks.BLACKSTONE), Kit.s(Blocks.BASALT), Kit.s(Blocks.MAGMA_BLOCK),
                    Kit.s(Blocks.POLISHED_BLACKSTONE), Kit.s(Blocks.SMOOTH_BASALT), Kit.s(Blocks.BLACKSTONE),
                    Kit.s(Blocks.POLISHED_BLACKSTONE_BRICKS), Kit.s(Blocks.POLISHED_BLACKSTONE), Kit.s(Blocks.GILDED_BLACKSTONE),
                    Kit.s(Blocks.CHISELED_POLISHED_BLACKSTONE), Kit.s(Blocks.POLISHED_BLACKSTONE_BRICKS),
                    Kit.s(Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS), Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS,
                    Blocks.POLISHED_BLACKSTONE_BRICK_SLAB);
            case SUNKEN -> new Look(Kit.s(Blocks.SAND), Kit.s(Blocks.SANDSTONE), Kit.s(Blocks.PRISMARINE),
                    Kit.s(Blocks.PRISMARINE_BRICKS), Kit.s(Blocks.DARK_PRISMARINE), Kit.s(Blocks.SAND),
                    Kit.s(Blocks.PRISMARINE_BRICKS), Kit.s(Blocks.DARK_PRISMARINE), Kit.s(Blocks.SEA_LANTERN), Kit.s(Blocks.DARK_PRISMARINE),
                    Kit.s(Blocks.PRISMARINE_BRICKS), Kit.s(Blocks.PRISMARINE), Blocks.PRISMARINE_BRICK_STAIRS, Blocks.PRISMARINE_BRICK_SLAB);
            case TOMB -> new Look(Kit.s(Blocks.SAND), Kit.s(Blocks.SANDSTONE), Kit.s(Blocks.SMOOTH_SANDSTONE),
                    Kit.s(Blocks.CUT_SANDSTONE), Kit.s(Blocks.SMOOTH_SANDSTONE), Kit.s(Blocks.SANDSTONE),
                    Kit.s(Blocks.CUT_SANDSTONE), Kit.s(Blocks.SMOOTH_SANDSTONE), Kit.s(Blocks.CHISELED_RED_SANDSTONE),
                    Kit.s(Blocks.SMOOTH_SANDSTONE), Kit.s(Blocks.CUT_SANDSTONE), Kit.s(Blocks.SANDSTONE),
                    Blocks.SMOOTH_SANDSTONE_STAIRS, Blocks.SMOOTH_SANDSTONE_SLAB);
            case CRYPT -> new Look(Kit.s(Blocks.GRASS_BLOCK), Kit.s(Blocks.DIRT), Kit.s(Blocks.MOSSY_COBBLESTONE),
                    Kit.s(Blocks.STONE_BRICKS), Kit.s(Blocks.MOSSY_STONE_BRICKS), Kit.s(Blocks.CRACKED_STONE_BRICKS),
                    Kit.s(Blocks.STONE_BRICKS), Kit.s(Blocks.STONE_BRICKS), Kit.s(Blocks.CHISELED_STONE_BRICKS),
                    Kit.s(Blocks.CHISELED_STONE_BRICKS), Kit.s(Blocks.STONE_BRICKS), Kit.s(Blocks.MOSSY_STONE_BRICKS),
                    Blocks.STONE_BRICK_STAIRS, Blocks.STONE_BRICK_SLAB);
            // seit 3.3.4: das Nest – ein Erdhügel im Waldboden, Torpfosten aus dunkler Eiche, Mauern aus Schlamm, ein Knoten aus Seide
            case NEST -> new Look(Kit.s(Blocks.PODZOL), Kit.s(Blocks.DIRT), Kit.s(Blocks.MOSSY_COBBLESTONE),
                    Kit.s(Blocks.COARSE_DIRT), Kit.s(Blocks.ROOTED_DIRT), Kit.s(Blocks.MOSS_BLOCK),
                    Kit.s(Blocks.DARK_OAK_LOG), Kit.s(Blocks.DARK_OAK_WOOD), Kit.s(NestGear.SILK_BLOCK.get()),
                    Kit.s(Blocks.MUD_BRICKS), Kit.s(Blocks.MUD_BRICKS), Kit.s(Blocks.PACKED_MUD),
                    Blocks.MUD_BRICK_STAIRS, Blocks.MUD_BRICK_SLAB);
            // seit 3.3.5: die Pilzhöhle – ein Myzelhügel, Torpfosten aus Pilzstielen, ein Sturz aus rotem Hut, in der Mitte Pilzlicht
            case FUNGAL -> new Look(Kit.s(Blocks.MYCELIUM), Kit.s(Blocks.DIRT), Kit.s(Blocks.MOSSY_COBBLESTONE),
                    Kit.s(Blocks.COARSE_DIRT), Kit.s(Blocks.PODZOL), Kit.s(Blocks.MOSS_BLOCK),
                    Kit.s(Blocks.MUSHROOM_STEM), Kit.s(Blocks.RED_MUSHROOM_BLOCK), Kit.s(Blocks.SHROOMLIGHT),
                    Kit.s(Blocks.MOSSY_STONE_BRICKS), Kit.s(Blocks.MOSSY_STONE_BRICKS), Kit.s(Blocks.MOSSY_COBBLESTONE),
                    Blocks.MOSSY_STONE_BRICK_STAIRS, Blocks.MOSSY_STONE_BRICK_SLAB);
            // seit 3.3.6: das Uhrwerk – ein grüner Bergbuckel, Torpfeiler aus Uhrwerk, ein Sturz aus Bronze, im Schlussstein ein Zifferblatt
            case CLOCKWORK -> new Look(Kit.s(Blocks.GRASS_BLOCK), Kit.s(Blocks.DIRT), Kit.s(Blocks.ANDESITE),
                    Kit.s(Blocks.POLISHED_ANDESITE), Kit.s(Blocks.STONE_BRICKS), Kit.s(Blocks.COBBLESTONE),
                    Kit.s(ClockTower.CLOCKWORK.get()), Kit.s(ClockTower.CLOCK_BRONZE.base().get()), Kit.s(ClockTower.CLOCK_FACE.get()),
                    Kit.s(Blocks.POLISHED_DEEPSLATE), Kit.s(Blocks.CUT_COPPER.waxed().weathered()), Kit.s(Blocks.STONE_BRICKS),
                    ClockTower.CLOCK_BRONZE.stairs().get(), ClockTower.CLOCK_BRONZE.slab().get());
        };
    }

    static void build(VillageBuilder b, SitePiece piece) {
        DungeonTheme theme = DungeonTheme.values()[Math.floorMod(piece.data(0), DungeonTheme.values().length)];
        Look look = look(theme);
        int[][] hill = hill(b);
        Kit.pad(b, 8.0, look.top(), look.fill(), 10);
        mound(b, theme, look, hill);
        path(b, look);
        gate(b, theme, look);
        wings(b, look, hill);
        dress(b, theme, hill);
        switch (theme) {
            case ICE -> ice(b);
            case FORGE -> forge(b);
            case SUNKEN -> sunken(b);
            case CRYPT -> crypt(b);
            case TOMB -> tomb(b);
            case NEST -> nest(b);
            case FUNGAL -> fungal(b);
            case CLOCKWORK -> clockwork(b);
        }
        DungeonGates.build(b, theme, hill);
        manuel(b);
    }

    /** Seit 3.2.8: Vor dem Tor steht Manuel der Dungeon Master – bis jemand hindurchgeht (rechts vor dem Tor, den Blick auf den Weg). */
    private static void manuel(VillageBuilder b) {
        BlockPos at = b.world(3, 0, 3);
        if (!b.inside(at)) {
            return;
        }
        var manuel = io.github.sirschrolli.kingdomsatwar.registry.ModEntities.DUNGEON_MASTER.get().create(b.level.getLevel(),
                net.minecraft.world.entity.EntitySpawnReason.STRUCTURE);
        if (manuel == null) {
            return;
        }
        BlockPos gate = b.world(0, 0, 0);
        io.github.sirschrolli.kingdomsatwar.entity.dungeon.DungeonMasterTable.place(manuel, net.minecraft.world.phys.Vec3.atBottomCenterOf(at), gate);
        manuel.guard(b.level.getLevel().dimension(), gate);
        b.spawn(manuel);
    }

    // =====================================================================================
    // Der Hügel
    // =====================================================================================

    /**
     * Wie hoch der Hügel in jeder Spalte ist (x −15..15, z −22..−1): eine runde Kuppe hinter dem Tor, sanft gewellt, nach allen Seiten
     * in Stufen von höchstens einem Block – so zeigt jede Stufe ihr Gras (ihren Schnee, Sand, Schwarzstein) und nirgends steht eine
     * nackte Wand aus Erde. Vorne ist er über dem Tor so hoch wie dessen Sturz und steigt dahinter Stufe um Stufe an; neben dem Tor
     * fällt er mit den Flügelmauern ab, weiter draußen bis auf den Boden.
     */
    static int[][] hill(VillageBuilder b) {
        int[][] h = new int[2 * SIDE + 1][-BACK];
        for (int i = 0; i < h.length; i++) {
            for (int k = 0; k < h[i].length; k++) {
                int x = i - SIDE;
                int z = BACK + k;
                double dx = x * 0.95;
                double dz = z + 6.5;
                double d = Math.sqrt(dx * dx + dz * dz);
                double rise = d < 4.0 ? 11.2 - 0.9 * d * d / 8.0 : 13.0 - 0.9 * d;
                int height = Math.max(0, (int) Math.floor(rise + 2.0 * (smooth(b, x, z) - 0.5)));
                if (z == -1) {
                    height = Math.min(height, Math.abs(x) <= WING ? 7 : 1);
                }
                h[i][k] = height;
            }
        }
        // höchstens ein Block je Schritt: von links hinten nach rechts vorne, dann zurück (ringsum liegt der Boden, vorne die Mauer)
        for (int i = 0; i < h.length; i++) {
            for (int k = 0; k < h[i].length; k++) {
                int left = i > 0 ? h[i - 1][k] : 0;
                int back = k > 0 ? h[i][k - 1] : 0;
                h[i][k] = Math.min(h[i][k], Math.min(left, back) + 1);
            }
        }
        for (int i = h.length - 1; i >= 0; i--) {
            for (int k = h[i].length - 1; k >= 0; k--) {
                int right = i < h.length - 1 ? h[i + 1][k] : 0;
                int front = k < h[i].length - 1 ? h[i][k + 1] : h[i][k];
                h[i][k] = Math.min(h[i][k], Math.min(right, front) + 1);
            }
        }
        // seit 1.0 Beta 17: In Teilen des Hangs wird aus je drei Stufen eine Felskante mit einem Absatz – zwischen den Kanten bleibt der
        // Hang sanft, dort steigt man hinauf (gleich hinter dem Tor und den Flügelmauern bleibt alles, wie es war)
        for (int i = 0; i < h.length; i++) {
            for (int k = 0; k < h[i].length - 3; k++) {
                int v = h[i][k];
                double n = lerp(smooth(b, i - SIDE + 70, BACK + k), smooth(b, i - SIDE, BACK + k - 90), 0.3);
                if (v > 1 && n > 0.47) {
                    h[i][k] = v - v % 3 + (v % 3 == 2 ? 2 : 0) + (v < 3 ? 1 : 0);
                }
            }
        }
        return h;
    }

    /** Die Höhe des Hügels in der Spalte (x, z) – 0 außerhalb. */
    static int height(int[][] hill, int x, int z) {
        int i = x + SIDE;
        int k = z - BACK;
        return i < 0 || i >= hill.length || k < 0 || k >= hill[i].length ? 0 : hill[i][k];
    }

    /** Sanftes Auf und Ab (0..1): ein grobes Netz aus festem Zufall (alle fünf Blöcke), dazwischen gleitend. */
    private static double smooth(VillageBuilder b, int x, int z) {
        int gx = Math.floorDiv(x, 5);
        int gz = Math.floorDiv(z, 5);
        double fx = (x - gx * 5) / 5.0;
        double fz = (z - gz * 5) / 5.0;
        double near = lerp(b.noise(gx, 77, gz), b.noise(gx + 1, 77, gz), fx);
        double far = lerp(b.noise(gx, 77, gz + 1), b.noise(gx + 1, 77, gz + 1), fx);
        return lerp(near, far, fz);
    }

    private static double lerp(double a, double b, double t) {
        return a + (b - a) * t;
    }

    /** Tritt an dieser Stelle der Hügeloberfläche das Gestein hervor? */
    private static boolean rocky(VillageBuilder b, int x, int h, int z) {
        return b.chance(x, h + 40, z, 0.07f);
    }

    /** Der Fels, der an den Kanten des Hügels hervortritt. */
    private static Zier.Stoff cliff(DungeonTheme theme) {
        return switch (theme) {
            case ICE -> Zier.mischung(41, Blocks.PACKED_ICE, Zier.teil(ModBlocks.RIME_STONE.base().get(), 0.4f), Zier.teil(Blocks.BLUE_ICE, 0.2f));
            case FORGE -> Zier.mischung(42, Blocks.BASALT, Zier.teil(Blocks.BLACKSTONE, 0.4f), Zier.teil(Blocks.MAGMA_BLOCK, 0.12f));
            case SUNKEN -> Zier.mischung(43, Blocks.SANDSTONE, Zier.teil(Blocks.PRISMARINE, 0.4f), Zier.teil(Blocks.SMOOTH_SANDSTONE, 0.2f));
            case TOMB -> Zier.mischung(44, Blocks.SANDSTONE, Zier.teil(Blocks.SMOOTH_SANDSTONE, 0.3f), Zier.teil(Blocks.CUT_SANDSTONE, 0.12f));
            case NEST, FUNGAL -> Zier.mischung(45, Blocks.MOSSY_COBBLESTONE, Zier.teil(Blocks.STONE, 0.3f), Zier.teil(Blocks.ROOTED_DIRT, 0.3f));
            case CLOCKWORK -> Zier.mischung(46, Blocks.ANDESITE, Zier.teil(Blocks.STONE, 0.4f), Zier.teil(Blocks.COBBLESTONE, 0.14f));
            case CRYPT -> Zier.mischung(47, Blocks.STONE, Zier.teil(Blocks.MOSSY_COBBLESTONE, 0.3f), Zier.teil(Blocks.ANDESITE, 0.3f));
        };
    }

    /**
     * Der Hügel: oben die Oberfläche der Art, hier und da Gestein, darunter die Füllung; nach unten bis zum festen Grund aufgefüllt
     * (nichts schwebt), darüber frei von Bäumen und Gestrüpp.
     */
    private static void mound(VillageBuilder b, DungeonTheme theme, Look look, int[][] hill) {
        Zier.Stoff cliff = cliff(theme);
        for (int x = -SIDE; x <= SIDE; x++) {
            for (int z = BACK; z <= -1; z++) {
                int h = height(hill, x, z);
                if (h <= 0) {
                    continue;
                }
                for (int y = -1; y > -12 && !VillageBuilder.isSolidGround(b.get(x, y, z)); y--) {
                    b.set(x, y, z, look.fill());
                }
                // wie tief der niedrigste Nachbar liegt: Was über ihn hinausragt, sieht man – dort steht Fels statt Erde
                int low = Math.min(Math.min(height(hill, x - 1, z), height(hill, x + 1, z)), Math.min(height(hill, x, z - 1), z == -1 ? h : height(hill, x, z + 1)));
                for (int y = 0; y < h; y++) {
                    BlockState state;
                    if (y == h - 1) {
                        state = rocky(b, x, h, z) ? look.rock() : look.top();
                    } else if (y >= low) {
                        state = cliff.at(b, x, y, z);
                    } else {
                        state = b.chance(x, y, z, 0.12f) ? look.rock() : look.fill();
                    }
                    b.set(x, y, z, state);
                }
                for (int y = h; y < h + 14; y++) {
                    BlockState old = b.get(x, y, z);
                    if (old.is(BlockTags.LOGS) || old.is(BlockTags.LEAVES) || old.is(BlockTags.REPLACEABLE) || old.is(BlockTags.FLOWERS)) {
                        b.set(x, y, z, Blocks.AIR.defaultBlockState());
                    }
                }
            }
        }
    }

    /**
     * Die Flügelmauern links und rechts des Tors (z = 0): so hoch wie der Hang dahinter, oben eine Treppe, die nach außen absteigt
     * (oder eine Stufe, wo der Hang eben bleibt); unten bis zum festen Grund gemauert.
     */
    private static void wings(VillageBuilder b, Look look, int[][] hill) {
        for (int side : new int[] {-1, 1}) {
            Direction toGate = side > 0 ? Direction.WEST : Direction.EAST;
            for (int ax = 4; ax <= WING; ax++) {
                int x = side * ax;
                int h = height(hill, x, -1);
                if (h <= 0) {
                    break;
                }
                for (int y = -1; y > -12 && (y == -1 || !VillageBuilder.isSolidGround(b.get(x, y, 0))); y--) {
                    b.set(x, y, 0, look.wall());
                }
                for (int y = 0; y < h; y++) {
                    b.set(x, y, 0, b.chance(x, y, 0, 0.3f) ? look.wall2() : look.wall());
                }
                boolean down = height(hill, x + side, -1) < h;
                b.set(x, h, 0, down ? VillageBuilder.stairs(look.stairs(), toGate, Half.BOTTOM) : look.slab().defaultBlockState());
            }
        }
    }

    /** Was auf dem Hügel wächst und liegt: Gras, Farn und Büsche; Schneewehen und Eisbrocken; trockenes Gras; Basaltzacken. */
    private static void dress(VillageBuilder b, DungeonTheme theme, int[][] hill) {
        BlockState leaves = Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        for (int x = -SIDE; x <= SIDE; x++) {
            for (int z = BACK; z <= -1; z++) {
                int h = height(hill, x, z);
                if (h <= 0 || z == -1 && Math.abs(x) <= 3 || rocky(b, x, h, z)) {
                    continue;
                }
                float r = b.noise(x, 55, z);
                switch (theme) {
                    case ICE -> {
                        if (r < 0.03f) {
                            b.set(x, h, z, Blocks.PACKED_ICE.defaultBlockState());
                        } else if (r < 0.6f) {
                            b.set(x, h, z, Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 1 + Math.floorMod(x * 5 + z * 3, 3)));
                        }
                    }
                    case FORGE -> {
                        if (r < 0.04f) {
                            int tall = 1 + Math.floorMod(x + z, 2);
                            for (int y = h; y < h + tall; y++) {
                                b.set(x, y, z, Blocks.BASALT.defaultBlockState());
                            }
                        }
                    }
                    case SUNKEN -> {
                        if (r < 0.035f) {
                            b.set(x, h, z, Blocks.DEAD_BUSH.defaultBlockState());
                        } else if (r < 0.10f) {
                            b.set(x, h, z, Blocks.SHORT_DRY_GRASS.defaultBlockState());
                        }
                    }
                    case TOMB -> {
                        if (r < 0.03f) {
                            b.set(x, h, z, Blocks.DEAD_BUSH.defaultBlockState());
                        } else if (r < 0.07f) {
                            b.set(x, h, z, Blocks.SHORT_DRY_GRASS.defaultBlockState());
                        }
                    }
                    case CRYPT -> {
                        if (r < 0.02f && h >= 3) {
                            bush(b, hill, x, z, leaves);
                        } else if (r < 0.045f) {
                            b.set(x, h, z, Blocks.BUSH.defaultBlockState());
                        } else if (r < 0.10f) {
                            b.set(x, h, z, Blocks.FERN.defaultBlockState());
                        } else if (r < 0.36f) {
                            b.set(x, h, z, Blocks.SHORT_GRASS.defaultBlockState());
                        }
                    }
                    // seit 3.3.5: auf dem Myzelhügel Pilze, hier und da ein Leuchtpilz
                    case FUNGAL -> {
                        if (r < 0.04f) {
                            b.set(x, h, z, Blocks.RED_MUSHROOM.defaultBlockState());
                        } else if (r < 0.09f) {
                            b.set(x, h, z, Blocks.BROWN_MUSHROOM.defaultBlockState());
                        } else if (r < 0.11f) {
                            b.set(x, h, z, ModBlocks.GLOWCAP.get().defaultBlockState());
                        }
                    }
                    // seit 3.3.6: auf dem Bergbuckel Gras, hier und da ein Brocken Andesit und ein Kupferstab, der aus dem Hang ragt
                    case CLOCKWORK -> {
                        if (r < 0.025f) {
                            b.set(x, h, z, Blocks.ANDESITE.defaultBlockState());
                        } else if (r < 0.045f) {
                            b.set(x, h, z, Blocks.LIGHTNING_ROD.waxed().weathered().defaultBlockState());
                        } else if (r < 0.32f) {
                            b.set(x, h, z, Blocks.SHORT_GRASS.defaultBlockState());
                        }
                    }
                    default -> {
                    }
                }
            }
        }
    }

    /** Ein Laubbusch: zwei Blöcke hoch, ringsum ein paar Blätter auf den Nachbarn (nur dort, wo der Hang nicht höher ist). */
    private static void bush(VillageBuilder b, int[][] hill, int x, int z, BlockState leaves) {
        int h = height(hill, x, z);
        b.set(x, h, z, leaves);
        b.set(x, h + 1, z, leaves);
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            int nx = x + dir.getStepX();
            int nz = z + dir.getStepZ();
            int nh = height(hill, nx, nz);
            if (nh > 0 && nh <= h && (nz < -1 || Math.abs(nx) > 3) && b.chance(nx, 58, nz, 0.6f)) {
                b.set(nx, nh, nz, leaves);
            }
        }
    }

    // =====================================================================================
    // Weg und Tor
    // =====================================================================================

    /** Der Weg zum Tor: drei breit, an den Rändern ausgefranst, aus zwei Sorten Stein. */
    private static void path(VillageBuilder b, Look look) {
        for (int z = 1; z <= 9; z++) {
            for (int x = -2; x <= 2; x++) {
                boolean rim = Math.abs(x) == 2;
                if (rim && b.chance(x, -1, z, 0.45f) || z > 6 && b.chance(x, -2, z, 0.35f)) {
                    continue;
                }
                b.set(x, -1, z, rim ? look.edge() : b.chance(x, -3, z, 0.3f) ? look.path2() : look.path());
                for (int y = 0; y <= 4; y++) {
                    b.set(x, y, z, Blocks.AIR.defaultBlockState());
                }
            }
        }
    }

    /**
     * Das Tor: zwei Pfeiler (fünf hoch), darüber der Sturz mit überkragenden Stufen und einem Schlussstein, unten eine Schwelle, hinten
     * eine Wand; dazwischen der Schlund der Art (drei breit, fünf hoch).
     */
    private static void gate(VillageBuilder b, DungeonTheme theme, Look look) {
        BlockState portal = Dungeons.DUNGEON_GATE.get().defaultBlockState().setValue(DungeonGateBlock.AXIS, Direction.Axis.X)
                .setValue(DungeonGateBlock.THEME, theme);
        for (int y = -1; y <= 6; y++) {
            for (int x = -3; x <= 3; x++) {
                b.set(x, y, -1, look.lintel());
            }
        }
        for (int x = -2; x <= 2; x++) {
            b.set(x, -1, 0, look.sill());
        }
        for (int y = 0; y <= 4; y++) {
            b.set(-2, y, 0, look.pillar());
            b.set(2, y, 0, look.pillar());
            for (int x = -1; x <= 1; x++) {
                b.set(x, y, 0, portal);
            }
        }
        for (int x = -2; x <= 2; x++) {
            b.set(x, 5, 0, look.lintel());
        }
        b.set(-3, 5, 0, VillageBuilder.stairs(look.stairs(), Direction.EAST, Half.TOP));
        b.set(3, 5, 0, VillageBuilder.stairs(look.stairs(), Direction.WEST, Half.TOP));
        b.set(0, 6, 0, look.key());
        b.set(-1, 6, 0, VillageBuilder.stairs(look.stairs(), Direction.EAST, Half.BOTTOM));
        b.set(1, 6, 0, VillageBuilder.stairs(look.stairs(), Direction.WEST, Half.BOTTOM));
        // Sockel vor den Pfeilern
        for (int x : new int[] {-2, 2}) {
            b.set(x, 0, 1, VillageBuilder.stairs(look.stairs(), Direction.NORTH, Half.BOTTOM));
        }
    }

    // =====================================================================================
    // Was vor dem Tor steht
    // =====================================================================================

    /** Die Gruft: Wächterstatuen mit Schädeln, Grabsteine mit Kerzen, Seelenlaternen unter dem Sturz, Spinnweben. */
    private static void crypt(VillageBuilder b) {
        for (int x : new int[] {-4, 4}) {
            b.set(x, -1, 2, Blocks.STONE_BRICKS.defaultBlockState());
            b.set(x, 0, 2, Blocks.CHISELED_STONE_BRICKS.defaultBlockState());
            b.set(x, 1, 2, Blocks.STONE_BRICKS.defaultBlockState());
            b.set(x, 2, 2, Blocks.SKELETON_SKULL.defaultBlockState().setValue(SkullBlock.ROTATION, 0));
        }
        int[][] graves = {{-5, 5}, {-4, 8}, {5, 6}, {4, 9}, {-6, 9}};
        for (int[] g : graves) {
            b.set(g[0], 0, g[1], Blocks.STONE_BRICK_WALL.defaultBlockState());
            if (b.chance(g[0], 1, g[1], 0.6f)) {
                b.set(g[0], 1, g[1], Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.CANDLES, 1 + Math.floorMod(g[0] + g[1], 3))
                        .setValue(CandleBlock.LIT, true));
            }
        }
        b.set(-1, 4, 1, Blocks.COBWEB.defaultBlockState());
        b.set(1, 4, 1, Blocks.COBWEB.defaultBlockState());
    }

    /** Die Schmiede: Magma in Rinnen links und rechts des Wegs, Feuerschalen, Ketten vom Sturz, ein Amboss. */
    private static void forge(VillageBuilder b) {
        for (int x : new int[] {-4, 4}) {
            for (int z = 1; z <= 6; z++) {
                b.set(x, -1, z, Blocks.MAGMA_BLOCK.defaultBlockState());
                b.set(x - Integer.signum(x), -1, z, Blocks.POLISHED_BLACKSTONE.defaultBlockState());
                b.set(x + Integer.signum(x), -1, z, Blocks.POLISHED_BLACKSTONE.defaultBlockState());
            }
            b.set(x, 0, 2, Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState());
            b.set(x, 1, 2, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.SIGNAL_FIRE, false));
            for (int y = 3; y <= 4; y++) {
                b.set(x - Integer.signum(x), y, 0, Blocks.IRON_CHAIN.defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.Y));
            }
        }
        b.set(5, 0, 5, Blocks.ANVIL.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST));
        b.set(-5, 0, 6, Blocks.BLAST_FURNACE.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST));
    }

    /** Das Eis: Eisstacheln ringsum, Eiszapfen unter dem Sturz, Schneewehen. */
    private static void ice(VillageBuilder b) {
        int[][] spikes = {{-6, 2, 5}, {-5, 4, 3}, {6, 2, 4}, {5, 5, 2}, {-8, 6, 2}, {8, 7, 3}, {-4, 9, 2}};
        for (int[] s : spikes) {
            int h = s[2];
            for (int y = 0; y < h; y++) {
                b.set(s[0], y, s[1], y < h - 1 ? Blocks.PACKED_ICE.defaultBlockState() : Blocks.BLUE_ICE.defaultBlockState());
            }
            if (h >= 4) {
                b.set(s[0] + 1, 0, s[1], Blocks.PACKED_ICE.defaultBlockState());
                b.set(s[0], 0, s[1] + 1, Blocks.PACKED_ICE.defaultBlockState());
            }
        }
        for (int x : new int[] {-3, 3}) {
            b.set(x, 4, 0, ModBlocks.ICICLE.get().defaultBlockState());
        }
        for (int x = -6; x <= 6; x++) {
            for (int z = 1; z <= 9; z++) {
                if (Math.abs(x) > 2 && b.chance(x, 0, z, 0.5f) && b.get(x, 0, z).isAir() && !b.get(x, -1, z).isAir()) {
                    b.set(x, 0, z, Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 1 + Math.floorMod(x * 7 + z, 3)));
                }
            }
        }
    }

    /**
     * Das Sandgrab (seit 3.3.3): zwei Obelisken mit Hieroglyphen links und rechts des Wegs, Laternen unter dem Sturz, Urnen am Tor, zwei
     * halb versunkene Säulenstümpfe und ein Band aus tiefem Blau über dem Schlund.
     */
    private static void tomb(VillageBuilder b) {
        for (int x : new int[] {-4, 4}) {
            // die Obelisken stehen vorn am Weg (unmittelbar vor dem Tor sitzen seit 1.0 Beta 17 die Kolosse)
            Zier.fuss(b, x, -1, 8, 8, Zier.rein(Blocks.CUT_SANDSTONE));
            for (Direction d : Direction.Plane.HORIZONTAL) {
                b.set(x + d.getStepX(), 0, 8 + d.getStepZ(), VillageBuilder.stairs(Blocks.SANDSTONE_STAIRS, d.getOpposite(), Half.BOTTOM));
            }
            for (int y = 0; y <= 6; y++) {
                b.set(x, y, 8, y == 2 || y == 5 ? Altreich.SCHRIFT : y == 4 ? Altreich.TUERKIS : Altreich.GESCHNITTEN);
            }
            b.set(x, 7, 8, Altreich.GELB);
            b.set(x - Integer.signum(x), 4, 1, Blocks.WALL_TORCH.defaultBlockState()
                    .setValue(net.minecraft.world.level.block.WallTorchBlock.FACING, Direction.SOUTH));
            b.set(x, 0, 1, Blocks.DECORATED_POT.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH));
        }
        int[][] stumps = {{6, 7, 2}, {-7, 6, 1}};
        for (int[] s : stumps) {
            for (int y = 0; y < s[2]; y++) {
                b.set(s[0], y, s[1], y == s[2] - 1 ? Blocks.SMOOTH_SANDSTONE_SLAB.defaultBlockState() : Blocks.CUT_SANDSTONE.defaultBlockState());
            }
        }
    }

    /**
     * Das Nest (seit 3.3.4): Wurzeln greifen links und rechts am Tor empor und schließen sich als Bogen über dem Knoten aus Seide; Netze
     * in den Ecken, zwei Kokons hängen an Fäden, vor dem Eingang leere Gelege, ein liegender Kokon und Gebeine.
     */
    private static void nest(VillageBuilder b) {
        BlockState roots = Blocks.MANGROVE_ROOTS.defaultBlockState();
        BlockState web = Blocks.COBWEB.defaultBlockState();
        for (int x : new int[] {-3, 3}) {
            int s = Integer.signum(x);
            for (int y = 0; y <= 5; y++) {
                b.set(x, y, 1, roots);
            }
            b.set(x + s, 0, 2, roots);
            b.set(x + s, 0, 1, roots);
            b.set(x - s, 6, 1, roots);
            // ein Kokon an einem Faden neben dem Tor
            b.set(x + 2 * s, 4, 1, web);
            b.set(x + 2 * s, 3, 1, NestGear.SILK_COCOON.get().defaultBlockState().setValue(CocoonBlock.HANGING, true));
            b.set(x + s, 5, 1, web);
        }
        for (int x = -1; x <= 1; x++) {
            b.set(x, 7, 0, roots);
        }
        b.set(-1, 4, 1, web);
        b.set(1, 4, 1, web);
        BlockState empty = NestGear.SPIDER_EGGS.get().defaultBlockState().setValue(SpiderEggsBlock.HATCHED, true);
        b.set(-4, 0, 3, empty);
        b.set(-5, 0, 4, empty);
        b.set(5, 0, 4, empty);
        b.set(4, 0, 6, NestGear.SILK_COCOON.get().defaultBlockState().setValue(CocoonBlock.HANGING, false).setValue(CocoonBlock.AXIS, Direction.Axis.Z));
        b.set(-6, 0, 7, Blocks.BONE_BLOCK.defaultBlockState());
        b.set(-6, 1, 7, Blocks.SKELETON_SKULL.defaultBlockState().setValue(SkullBlock.ROTATION, 2));
        b.set(6, 0, 9, web);
    }

    /**
     * Die Pilzhöhle (seit 3.3.5): links ein Riesenpilz mit rotem Hut, rechts einer mit flachem braunem, am Tor Leuchtpilze, davor Boviste,
     * Moos und ein Ring aus Pilzen.
     */
    private static void fungal(VillageBuilder b) {
        BlockState stem = Blocks.MUSHROOM_STEM.defaultBlockState();
        BlockState red = Blocks.RED_MUSHROOM_BLOCK.defaultBlockState();
        BlockState brown = Blocks.BROWN_MUSHROOM_BLOCK.defaultBlockState();
        // der rote: Stiel vier hoch, darüber eine Kuppel
        int rx = -7;
        int rz = 4;
        for (int y = 0; y < 4; y++) {
            b.set(rx, y, rz, stem);
        }
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                if (Math.abs(dx) == 2 && Math.abs(dz) == 2) {
                    continue;
                }
                if (Math.abs(dx) == 2 || Math.abs(dz) == 2) {
                    b.set(rx + dx, 3, rz + dz, red);
                }
                b.set(rx + dx, 4, rz + dz, red);
                if (Math.abs(dx) <= 1 && Math.abs(dz) <= 1) {
                    b.set(rx + dx, 5, rz + dz, red);
                }
            }
        }
        // der braune: Stiel fünf hoch, darüber ein flacher, breiter Hut
        int bx = 7;
        int bz = 5;
        for (int y = 0; y < 5; y++) {
            b.set(bx, y, bz, stem);
        }
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                if (Math.abs(dx) == 3 && Math.abs(dz) == 3) {
                    continue;
                }
                b.set(bx + dx, 5, bz + dz, brown);
            }
        }
        // Leuchtpilze am Tor, Boviste, Moos und ein Hexenring aus Pilzen vor dem Eingang
        BlockState glowcap = ModBlocks.GLOWCAP.get().defaultBlockState();
        b.set(-3, 0, 2, glowcap);
        b.set(3, 0, 2, glowcap);
        b.set(-4, 0, 1, glowcap);
        b.set(4, 0, 1, glowcap);
        b.set(-5, 0, 8, FungalGear.PUFFBALL.get().defaultBlockState());
        b.set(5, 0, 10, FungalGear.PUFFBALL.get().defaultBlockState());
        b.set(-3, 0, 6, Blocks.MOSS_CARPET.defaultBlockState());
        b.set(3, 0, 7, Blocks.MOSS_CARPET.defaultBlockState());
        for (int k = 0; k < 10; k++) {
            double a = k * Math.PI * 2.0 / 10.0;
            int x = (int) Math.round(4.0 + Math.cos(a) * 2.2);
            int z = (int) Math.round(12.0 + Math.sin(a) * 2.2);
            b.set(x, 0, z, (k % 2 == 0 ? Blocks.RED_MUSHROOM : Blocks.BROWN_MUSHROOM).defaultBlockState());
        }
    }

    /**
     * Das Uhrwerk (seit 3.3.6): links und rechts des Tors je ein großes Zahnrad, elf Blöcke hoch und hochkant vor den Flügelmauern (die
     * Nabe aus Uhrwerk in einer Scheibe aus Bronze mit sechs Löchern – seit 1.0 Beta 17 statt der vier Speichen, die wie ein Kreuz
     * aussahen –, ein runder Kranz aus Kupfer mit zwölf Zähnen), daneben zwei Schlote aus Kupfer, aus denen Dampf steigt, und am Weg
     * Laternen auf Bronzepfosten.
     */
    private static void clockwork(VillageBuilder b) {
        BlockState rim = Blocks.CUT_COPPER.waxed().exposed().defaultBlockState();
        BlockState tooth = Blocks.COPPER_BLOCK.waxed().exposed().defaultBlockState();
        BlockState bronze = ClockTower.CLOCK_BRONZE.base().get().defaultBlockState();
        BlockState hub = ClockTower.CLOCKWORK.get().defaultBlockState();
        for (int side : new int[] {-1, 1}) {
            int cx = 9 * side;
            int cy = 5;
            int cz = 1;
            for (int dx = -5; dx <= 5; dx++) {
                for (int dy = -5; dy <= 5; dy++) {
                    double r = Math.sqrt(dx * dx + dy * dy);
                    double a = Math.atan2(dy, dx);
                    // (wie weit bis zur Mitte des nächsten Zahns – alle 30°)
                    double t = a / (Math.PI / 6.0);
                    double offTooth = Math.abs(t - Math.round(t)) * 30.0;
                    // die sechs Löcher der Scheibe (rechts um eine Vierteldrehung versetzt)
                    int u = Math.abs(side < 0 ? dx : dy);
                    int v = Math.abs(side < 0 ? dy : dx);
                    boolean loch = u == 2 && v == 1 || u == 0 && v == 2;
                    BlockState state = null;
                    if (r < 0.5) {
                        state = hub;
                    } else if (r < 3.4) {
                        if (!loch) {
                            state = bronze;
                        }
                    } else if (r < 4.5) {
                        state = rim;
                    } else if (r < 5.6 && offTooth < 9.0) {
                        state = tooth;
                    }
                    if (state != null) {
                        b.set(cx + dx, cy + dy, cz, state);
                    }
                }
            }
        }
        // die Schlote neben den Zahnrädern: drei Kupferblöcke, obenauf ein Feuer, dessen Rauch wie Dampf aufsteigt
        for (int x : new int[] {-14, 14}) {
            for (int y = 0; y < 3; y++) {
                b.set(x, y, 3, Blocks.COPPER_BLOCK.waxed().exposed().defaultBlockState());
            }
            b.set(x, 3, 3, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.SIGNAL_FIRE, true));
        }
        // Laternen auf Bronzepfosten am Weg
        for (int z : new int[] {4, 8}) {
            for (int x : new int[] {-3, 3}) {
                b.set(x, 0, z, ClockTower.CLOCK_BRONZE.wall().get().defaultBlockState());
                b.set(x, 1, z, Blocks.COPPER_LANTERN.waxed().unaffected().defaultBlockState());
            }
        }
    }

    /** Das Versunkene: zerbrochene Säulen aus Prismarin, Meeresleuchten am Tor, Pfützen mit Seegras und Seegurken. */
    private static void sunken(VillageBuilder b) {
        int[][] pillars = {{-5, 3, 3}, {5, 2, 2}, {6, 6, 1}, {-6, 7, 2}};
        for (int[] p : pillars) {
            for (int y = 0; y < p[2]; y++) {
                b.set(p[0], y, p[1], Blocks.PRISMARINE_BRICKS.defaultBlockState());
            }
        }
        for (int x : new int[] {-3, 3}) {
            b.set(x, 0, 0, Blocks.SEA_LANTERN.defaultBlockState());
        }
        int[][] pools = {{3, 5}, {-5, 5}};
        for (int[] p : pools) {
            for (int dx = 0; dx < 2; dx++) {
                for (int dz = 0; dz < 2; dz++) {
                    int x = p[0] + dx;
                    int z = p[1] + dz;
                    b.set(x, -2, z, Blocks.SANDSTONE.defaultBlockState());
                    b.set(x, -1, z, (dx + dz) % 2 == 0 ? Blocks.SEAGRASS.defaultBlockState()
                            : Blocks.SEA_PICKLE.defaultBlockState().setValue(SeaPickleBlock.PICKLES, 2).setValue(SeaPickleBlock.WATERLOGGED, true));
                }
            }
        }
    }
}
