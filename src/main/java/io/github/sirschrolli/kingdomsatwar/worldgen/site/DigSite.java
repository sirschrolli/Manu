package io.github.sirschrolli.kingdomsatwar.worldgen.site;

import com.mojang.datafixers.util.Pair;
import io.github.sirschrolli.kingdomsatwar.loot.ModLootTables;
import io.github.sirschrolli.kingdomsatwar.registry.Archaeology;
import io.github.sirschrolli.kingdomsatwar.worldgen.lair.ModStructures;
import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DecoratedPotBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import org.jspecify.annotations.Nullable;

/**
 * Die Ausgrabung (seit 3.3.9): eine Grabung in den Resten der alten Königreiche, auf Wiesen, Ebenen, Savannen, in der Wüste und auf den
 * Tafelbergen. Ein Grabungsschnitt, drei Blöcke tief, mit einer Stufe an der Südseite; in seinen Wänden die Schichten der Erde – oben
 * Gras, darunter grobe Erde, ein Band aus Kies (in der Wüste Sand, Sandstein, orangefarbener Ton; auf den Tafelbergen roter Sand und
 * zweierlei Ton), der Grund aus festem Lehm. Unten kommt ein Mosaikboden zum Vorschein (eine Ecke ist noch
 * nicht freigelegt), die Grundmauer eines Hauses, ein Säulenfuß, zwei Krüge und ein Grab; im Boden, in der Erde über dem Mosaik und in
 * den Wänden steckt Verdächtiges – mit dem Pinsel freizulegen. Ringsum ein Geländer mit Laternen, das Zelt der Grabung, der Abraumhaufen
 * mit dem Sieb, ein Lagerfeuer und unter einem Sonnendach der Feldtisch des Archäologen.
 *
 * <p>Eigene Koordinaten: y = 0 ist der erste freie Block über dem Boden des Platzes (Boden y = -1).
 */
public final class DigSite {
    /** Grasland, Sand (Wüste) oder roter Sand (Tafelberge). */
    public static final int GRASS = 0;
    public static final int SAND = 1;
    public static final int RED_SAND = 2;

    /** Der Grabungsschnitt (eigene Koordinaten): x von −6 bis 4, z von −4 bis 3 (Süden die Stufe). */
    public static final int X0 = -6;
    public static final int X1 = 4;
    public static final int Z0 = -4;
    public static final int Z1 = 3;
    /** Der Boden des Schnitts (der Block, auf dem man steht, liegt bei y = FLOOR, man steht bei FLOOR + 1). */
    public static final int FLOOR = -4;
    /** Wo der Archäologe an seinem Feldtisch steht. */
    public static final BlockPos DESK = new BlockPos(-8, 0, 8);
    /**
     * Die Fundstellen (eigene Koordinaten): fünf im Boden, zwei in der Erde über der Ecke des Mosaiks, fünf in den Wänden (jede von
     * der Grube aus zu erreichen, nicht hinter der Grundmauer). Die Stellen {@link #RARE_A} (über dem Mosaik) und {@link #RARE_B} (in
     * der Wand am Grab) bergen die selteneren Funde.
     */
    public static final int[][] FINDS = {
            {-5, FLOOR, 0}, {1, FLOOR, -2}, {2, FLOOR, -3}, {-1, FLOOR, 2}, {4, FLOOR, 0},
            {0, FLOOR + 1, 1}, {-1, FLOOR + 1, 1},
            {X0, -3, Z0 - 1}, {X1, -2, Z0 - 1}, {X0 - 1, -3, -1}, {X1 + 1, -3, 1}, {X1 + 1, -2, -2}};
    public static final int RARE_A = 5;
    public static final int RARE_B = 10;
    static final double PAD = 13.5;
    /** Wie weit eine Karte nach anderen Grabungen sucht (Rasterfelder) und wie viele sie überspringt, die zu nah sind. */
    private static final int MAP_RINGS = 16;

    private DigSite() {}

    static Optional<Structure.GenerationStub> plan(Structure.GenerationContext context, SiteTerrain terrain, long seed) {
        BlockPos origin = Kit.land(context, terrain, 13, 3);
        if (origin == null) {
            return Optional.empty();
        }
        Holder<Biome> biome = terrain.biome(origin.getX(), origin.getY(), origin.getZ());
        int ground = biome.is(Biomes.DESERT) ? SAND : biome.is(BiomeTags.IS_BADLANDS) ? RED_SAND : GRASS;
        return Kit.stub(piece(origin, Kit.rotation(seed), seed, ground));
    }

    /** Eine Ausgrabung auf diesem Boden. */
    public static SitePiece piece(BlockPos origin, Rotation rotation, long seed, int ground) {
        return new SitePiece(SiteKind.DIG_SITE, 0, origin, rotation, seed, new int[] {Math.floorMod(ground, 3)},
                SitePiece.box(origin, rotation, -20, -10, -20, 20, 10, 20));
    }

    static void build(VillageBuilder b, SitePiece piece) {
        new Dig(b, piece.data(0)).build();
    }

    /**
     * Die nächste andere Ausgrabung von {@code from} aus (nicht die, an der man steht; jede Karte führt zu einer, zu der noch keine
     * führte) – oder {@code null}.
     */
    public static @Nullable BlockPos nearestOther(ServerLevel overworld, BlockPos from) {
        Holder<Structure> dig = overworld.registryAccess().lookupOrThrow(Registries.STRUCTURE).get(ModStructures.site(SiteKind.DIG_SITE))
                .map(holder -> (Holder<Structure>) holder).orElse(null);
        if (dig == null) {
            return null;
        }
        for (int k = 0; k < 4; k++) {
            Pair<BlockPos, Holder<Structure>> found = overworld.getChunkSource().getGenerator().findNearestMapStructure(overworld,
                    HolderSet.direct(dig), from, MAP_RINGS, true);
            if (found == null) {
                return null;
            }
            // (die eigene Grabung ist damit „bekannt“ und wird beim nächsten Versuch übersprungen)
            if (found.getFirst().distSqr(from) > 48 * 48) {
                return found.getFirst();
            }
        }
        return null;
    }

    // =====================================================================================
    // Bauen
    // =====================================================================================

    private static final class Dig {
        private final VillageBuilder b;
        private final int ground;
        /**
         * Die Schichten der Erde von oben (in den Wänden des Schnitts zu sehen): die Oberfläche, darunter eine helle oder dunkle Lage,
         * die Fundschicht in deutlich anderer Farbe, darunter der Grund.
         */
        private final BlockState[] strata;
        /** Woraus der Abraumhaufen besteht (meist, oft, selten). */
        private final BlockState[] heap;
        private final BlockState fill;
        private final BlockState soil;
        private final BlockState suspicious;
        private final BlockState brick;
        private final BlockState cracked;
        private final BlockState mossy;
        private final BlockState chiseled;
        private final BlockState column;
        private final Kit.Wood wood = Kit.spruce();

        Dig(VillageBuilder b, int ground) {
            this.b = b;
            this.ground = ground;
            if (ground == SAND) {
                this.strata = new BlockState[] {s(Blocks.SAND), s(Blocks.SMOOTH_SANDSTONE), s(Blocks.DYED_TERRACOTTA.pick(DyeColor.ORANGE)),
                        s(Blocks.SANDSTONE), s(Blocks.SANDSTONE)};
                this.heap = new BlockState[] {s(Blocks.SAND), s(Blocks.SAND), s(Blocks.DYED_TERRACOTTA.pick(DyeColor.ORANGE))};
                this.fill = s(Blocks.SANDSTONE);
                this.soil = s(Blocks.SAND);
                this.suspicious = s(Blocks.SUSPICIOUS_SAND);
                this.brick = s(Blocks.CUT_SANDSTONE);
                this.cracked = s(Blocks.SANDSTONE);
                this.mossy = s(Blocks.SMOOTH_SANDSTONE);
                this.chiseled = s(Blocks.CHISELED_SANDSTONE);
                this.column = s(Blocks.SANDSTONE_WALL);
            } else if (ground == RED_SAND) {
                this.strata = new BlockState[] {s(Blocks.RED_SAND), s(Blocks.DYED_TERRACOTTA.pick(DyeColor.ORANGE)), s(Blocks.TERRACOTTA),
                        s(Blocks.RED_SANDSTONE), s(Blocks.RED_SANDSTONE)};
                this.heap = new BlockState[] {s(Blocks.RED_SAND), s(Blocks.RED_SAND), s(Blocks.TERRACOTTA)};
                this.fill = s(Blocks.RED_SANDSTONE);
                this.soil = s(Blocks.RED_SAND);
                this.suspicious = s(Blocks.SUSPICIOUS_SAND);
                this.brick = s(Blocks.CUT_RED_SANDSTONE);
                this.cracked = s(Blocks.RED_SANDSTONE);
                this.mossy = s(Blocks.SMOOTH_RED_SANDSTONE);
                this.chiseled = s(Blocks.CHISELED_RED_SANDSTONE);
                this.column = s(Blocks.RED_SANDSTONE_WALL);
            } else {
                this.strata = new BlockState[] {s(Blocks.GRASS_BLOCK), s(Blocks.COARSE_DIRT), s(Blocks.GRAVEL), s(Blocks.PACKED_MUD), s(Blocks.PACKED_MUD)};
                this.heap = new BlockState[] {s(Blocks.COARSE_DIRT), s(Blocks.DIRT), s(Blocks.GRAVEL)};
                this.fill = s(Blocks.DIRT);
                this.soil = s(Blocks.PACKED_MUD);
                this.suspicious = s(Blocks.SUSPICIOUS_GRAVEL);
                this.brick = s(Blocks.STONE_BRICKS);
                this.cracked = s(Blocks.CRACKED_STONE_BRICKS);
                this.mossy = s(Blocks.MOSSY_STONE_BRICKS);
                this.chiseled = s(Blocks.CHISELED_STONE_BRICKS);
                this.column = s(Blocks.STONE_BRICK_WALL);
            }
        }

        private static BlockState s(net.minecraft.world.level.block.Block block) {
            return block.defaultBlockState();
        }

        void build() {
            Kit.pad(this.b, PAD, this.strata[0], this.fill, 10);
            this.trench();
            this.remains();
            this.finds();
            this.railing();
            this.spoil();
            this.tent();
            this.desk();
            this.colossus();
            this.campfire();
            Zier.weg(this.b, 1.8, this.ground == GRASS ? Zier.trampelpfad() : Zier.mischung(24, this.heap[0].getBlock(), Zier.teil(this.strata[1].getBlock(), 0.3f)),
                    -5, 6, -2, 11, 1, 13);
            Zier.weg(this.b, 1.6, this.ground == GRASS ? Zier.trampelpfad() : Zier.mischung(24, this.heap[0].getBlock(), Zier.teil(this.strata[1].getBlock(), 0.3f)),
                    -4, 5, 6, 5, 7, -5);
            if (this.ground == GRASS) {
                Zier.kraut(this.b, 8.0, 13.0, 0.3f, 26, (x, z) -> x >= -11 && x <= -5 && z >= 4 && z <= 10 || x >= 1 && x <= 9 && z >= 7 && z <= 12,
                        Blocks.SHORT_GRASS, Blocks.OXEYE_DAISY, Blocks.SHORT_GRASS, Blocks.CORNFLOWER, Blocks.BUSH);
            }
            Kit.mob(this.b, Archaeology.ARCHAEOLOGIST.get(), DESK.getX(), DESK.getY(), DESK.getZ(), Direction.SOUTH);
        }

        // ---------------------------------------------------------------- der Schnitt

        /** Die Schichten der Erde ab der Oberfläche (y = -1): eine Schicht je Block, darunter die letzte. */
        private BlockState stratum(int y) {
            return this.strata[Math.min(-1 - y, this.strata.length - 1)];
        }

        /** Der Schnitt: drei tief (Stufe im Süden einen tief), in den Wänden die Schichten, eine Treppe hinab. */
        private void trench() {
            // die Wände und der Grund ringsum zeigen die Schichten (auch, wo das Gelände sie nicht hatte)
            for (int x = X0 - 1; x <= X1 + 1; x++) {
                for (int z = Z0 - 1; z <= Z1 + 1; z++) {
                    for (int y = -1; y >= FLOOR - 1; y--) {
                        this.b.set(x, y, z, this.stratum(y));
                    }
                }
            }
            for (int x = X0; x <= X1; x++) {
                for (int z = Z0; z <= Z1; z++) {
                    int bottom = z == Z1 ? -1 : FLOOR + 1;
                    for (int y = -1; y >= bottom; y--) {
                        this.b.set(x, y, z, Blocks.AIR.defaultBlockState());
                    }
                    // der Grund: noch nicht ausgegrabene Erde (der Mosaikboden kommt darüber)
                    this.b.set(x, z == Z1 ? -2 : FLOOR, z, z == Z1 ? this.stratum(-2) : this.soil);
                }
            }
            // die Treppe hinab von der Stufe (zwei breit, im Westen)
            for (int x = X0; x <= X0 + 1; x++) {
                this.b.set(x, FLOOR + 1, Z1 - 1, this.wood.stair(Direction.SOUTH, Half.BOTTOM));
            }
        }

        // ---------------------------------------------------------------- die alten Reste

        /** Mosaikboden, Grundmauer, Säulenfuß, Krüge, ein Grab. */
        private void remains() {
            // der Mosaikboden (5 × 5): ein Rand, in der Mitte ein Stern aus glasierter Keramik; die Südostecke ist noch nicht freigelegt
            int mx = -2;
            int mz = -1;
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    boolean edge = Math.abs(dx) == 2 || Math.abs(dz) == 2;
                    BlockState tile;
                    if (edge) {
                        tile = (dx + dz) % 2 == 0 ? this.mossy : this.brick;
                    } else if (dx == 0 && dz == 0) {
                        tile = Blocks.GLAZED_TERRACOTTA.pick(DyeColor.YELLOW).defaultBlockState();
                    } else {
                        // vier Kacheln, je eine Vierteldrehung weiter: so schließt sich das Muster zum Stern
                        Direction facing = dx <= 0 && dz < 0 ? Direction.NORTH : dx > 0 && dz <= 0 ? Direction.EAST
                                : dx >= 0 ? Direction.SOUTH : Direction.WEST;
                        tile = Blocks.GLAZED_TERRACOTTA.pick(DyeColor.LIGHT_BLUE).defaultBlockState()
                                .setValue(net.minecraft.world.level.block.GlazedTerracottaBlock.FACING, facing);
                    }
                    this.b.set(mx + dx, FLOOR, mz + dz, tile);
                    if (dx + dz >= 2) {
                        // noch nicht freigelegt: Erde darüber
                        this.b.set(mx + dx, FLOOR + 1, mz + dz, this.soil);
                    }
                }
            }
            // die Grundmauer eines Hauses an der Nordwand (ein bis zwei hoch, rissig, bemoost)
            for (int x = X0 + 1; x <= X1 - 1; x++) {
                this.b.set(x, FLOOR + 1, Z0, this.wall(x, 0));
                if (this.b.noise(x, 3, Z0) < 0.55f) {
                    this.b.set(x, FLOOR + 2, Z0, this.wall(x, 1));
                }
            }
            this.b.set(X0, FLOOR + 1, Z0 + 1, this.wall(X0, 2));
            this.b.set(X0, FLOOR + 1, Z0 + 2, this.wall(X0, 3));
            // ein Säulenfuß mit dem Stumpf der Säule
            this.b.set(3, FLOOR + 1, -1, this.chiseled);
            this.b.set(3, FLOOR + 2, -1, this.column);
            this.b.set(2, FLOOR + 1, 0, VillageBuilder.slab(Blocks.SMOOTH_STONE_SLAB, SlabType.BOTTOM));
            // zwei Krüge, halb in der Erde
            this.pot(X0 + 1, FLOOR + 1, Z0 + 2);
            this.pot(1, FLOOR + 1, Z0);
            // ein Grab: Gebeine im Boden, der Schädel daneben
            this.b.set(2, FLOOR, 2, Blocks.BONE_BLOCK.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
            this.b.set(3, FLOOR, 2, Blocks.BONE_BLOCK.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
            this.b.set(4, FLOOR + 1, 2, Blocks.SKELETON_SKULL.defaultBlockState().setValue(SkullBlock.ROTATION, 4));
        }

        private BlockState wall(int x, int salt) {
            float n = this.b.noise(x, 17 + salt, 5);
            return n < 0.3f ? this.cracked : n < 0.5f ? this.mossy : this.brick;
        }

        private void pot(int x, int y, int z) {
            Direction facing = Direction.from2DDataValue((int) (this.b.noise(x, y + 11, z) * 4.0f));
            this.b.chest(x, y, z, Blocks.DECORATED_POT.defaultBlockState().setValue(DecoratedPotBlock.HORIZONTAL_FACING, facing),
                    ModLootTables.SITE_DUNE_RUIN_POT);
        }

        // ---------------------------------------------------------------- Verdächtiges

        /** Verdächtiger Kies (bzw. Sand): im Boden, in der Erde über dem Mosaik und in den Wänden – zwei davon mit den seltenen Funden. */
        private void finds() {
            int[][] spots = FINDS;
            for (int i = 0; i < spots.length; i++) {
                int[] p = spots[i];
                boolean rare = i == RARE_A || i == RARE_B;
                Kit.brushable(this.b, p[0], p[1], p[2], this.suspicious, rare ? ModLootTables.DIG_SITE_RARE : ModLootTables.DIG_SITE);
            }
        }

        // ---------------------------------------------------------------- ringsum

        /** Ein Geländer um den Schnitt (offen an der Treppe), Laternen an den Ecken. */
        private void railing() {
            for (int x = X0 - 1; x <= X1 + 1; x++) {
                for (int z = Z0 - 1; z <= Z1 + 1; z++) {
                    boolean ring = x == X0 - 1 || x == X1 + 1 || z == Z0 - 1 || z == Z1 + 1;
                    if (!ring || z == Z1 + 1 && x >= X0 && x <= X0 + 2) {
                        continue;
                    }
                    this.b.set(x, 0, z, this.wood.fence().defaultBlockState());
                }
            }
            for (int[] c : new int[][] {{X0 - 1, Z0 - 1}, {X1 + 1, Z0 - 1}, {X1 + 1, Z1 + 1}}) {
                this.b.set(c[0], 1, c[1], Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false));
            }
        }

        /** Der Abraumhaufen im Osten, daneben das Sieb (ein Rahmen auf zwei Beinen) und ein Häufchen Gesiebtes. */
        private void spoil() {
            int cx = 9;
            int cz = 2;
            for (int x = cx - 3; x <= cx + 3; x++) {
                for (int z = cz - 3; z <= cz + 3; z++) {
                    double d = Math.sqrt((x - cx) * (x - cx) * 1.3 + (z - cz) * (z - cz)) + (this.b.noise(x, 41, z) - 0.5) * 0.9;
                    int h = (int) Math.round(2.6 - d * 0.9);
                    for (int y = 0; y < h; y++) {
                        float n = this.b.noise(x, 42 + y, z);
                        this.b.set(x, y, z, n < 0.15f ? this.heap[2] : n < 0.45f ? this.heap[1] : this.heap[0]);
                    }
                }
            }
            // das Sieb: zwei Beine, darauf der Rahmen; davor das Gesiebte
            this.b.set(7, 0, -3, this.wood.fence().defaultBlockState());
            this.b.set(8, 0, -3, this.wood.fence().defaultBlockState());
            this.b.set(7, 1, -3, this.wood.trapdoor().defaultBlockState().setValue(net.minecraft.world.level.block.TrapDoorBlock.HALF, Half.BOTTOM));
            this.b.set(8, 1, -3, this.wood.trapdoor().defaultBlockState().setValue(net.minecraft.world.level.block.TrapDoorBlock.HALF, Half.BOTTOM));
            this.b.set(7, 0, -2, this.heap[2]);
            this.b.set(8, 0, -2, VillageBuilder.slab(Blocks.SPRUCE_SLAB, SlabType.BOTTOM));
            Kit.barrel(this.b, 9, 0, -3, Direction.UP);
            // ein Eimer für das Gesiebte (ein Komposter sieht aus wie ein Holzeimer)
            this.b.set(6, 0, -3, Blocks.COMPOSTER.defaultBlockState());
        }

        /**
         * Das Zelt der Grabung: ein Satteldach aus Leinwand (Wollstufen, der First aus Wolle, ein graues Band in der Mitte), hinten
         * geschlossen, vorn offen zum Schnitt; darin ein Feldbett, ein Fass mit Vorräten und eine Laterne unter dem First.
         */
        private void tent() {
            Lager.zelt(this.b, -1, 0, -11, -7, 2, DyeColor.WHITE, DyeColor.ORANGE, this.wood, 0.0f);
            this.b.bed(-2, 0, -9, Blocks.BED.pick(DyeColor.GREEN), Direction.SOUTH);
            Kit.lootBarrel(this.b, 0, 0, -10, ModLootTables.DIG_SITE_CAMP);
            this.b.hangingLantern(-1, 1, -9, Blocks.LANTERN);
            // daneben Kisten und Krüge für die Funde
            Kit.barrel(this.b, 3, 0, -9, Direction.UP);
            Kit.barrel(this.b, 3, 0, -10, Direction.SOUTH);
            Kit.barrel(this.b, 3, 1, -10, Direction.UP);
            this.b.set(4, 0, -9, Blocks.DECORATED_POT.defaultBlockState());
        }

        /**
         * Der große Fund (seit 1.0 Beta 17): der Kopf eines Kolosses der alten Könige, halb aus der Erde gehoben – mit Stirnband, tiefen
         * Augen und breiter Nase, drei breit und fünf hoch; ein Balkengestell mit Ketten soll ihn auf den Schlitten ziehen.
         */
        private void colossus() {
            int cx = 5;
            int cz = 9;
            BlockState band = this.ground == GRASS ? s(Blocks.CUT_COPPER.waxed().oxidized()) : Altreich.TUERKIS;
            net.minecraft.world.level.block.Block steps = this.ground == SAND ? Blocks.SANDSTONE_STAIRS : this.ground == RED_SAND ? Blocks.RED_SANDSTONE_STAIRS
                    : Blocks.STONE_BRICK_STAIRS;
            for (int x = cx - 2; x <= cx + 2; x++) {
                for (int z = cz - 1; z <= cz + 2; z++) {
                    int ax = Math.abs(x - cx);
                    // die Grube ringsum: aufgewühlte Erde
                    this.b.set(x, -1, z, this.heap[Math.floorMod(x * 3 + z, 2)]);
                    if (ax == 2) {
                        continue;
                    }
                    for (int y = 0; y <= 4; y++) {
                        boolean back = z == cz + 2;
                        if (z == cz - 1 || back && y == 4) {
                            continue;
                        }
                        this.b.set(x, y, z, y == 3 ? band : this.wall(x + z * 2, y));
                    }
                    this.b.set(x, 5, cz, VillageBuilder.stairs(steps, Direction.SOUTH, Half.BOTTOM));
                    this.b.set(x, 5, cz + 1, VillageBuilder.stairs(steps, Direction.NORTH, Half.BOTTOM));
                    this.b.set(x, 4, cz + 2, VillageBuilder.stairs(steps, Direction.NORTH, Half.BOTTOM));
                }
            }
            // das Gesicht (Blick nach Norden, zum Schnitt): Augen, Nase, Lippen, Kinn
            for (int s = -1; s <= 1; s += 2) {
                this.b.set(cx + s, 2, cz, Kit.s(Blocks.CONCRETE.pick(DyeColor.BLACK)));
                this.b.set(cx + s, 3, cz - 1, VillageBuilder.stairs(steps, Direction.SOUTH, Half.TOP));
                this.b.set(cx + s * 2, 2, cz + 1, VillageBuilder.stairs(steps, s < 0 ? Direction.EAST : Direction.WEST, Half.TOP));
                this.b.set(cx + s * 2, 1, cz + 1, VillageBuilder.stairs(steps, s < 0 ? Direction.EAST : Direction.WEST, Half.BOTTOM));
            }
            this.b.set(cx, 2, cz - 1, this.chiseled);
            this.b.set(cx, 3, cz - 1, this.chiseled);
            this.b.set(cx, 1, cz - 1, VillageBuilder.stairs(steps, Direction.SOUTH, Half.TOP));
            for (int x = cx - 1; x <= cx + 1; x++) {
                this.b.set(x, 0, cz - 1, VillageBuilder.stairs(steps, Direction.SOUTH, Half.BOTTOM));
            }
            // das Gestell: zwei Pfosten, ein Balken, Ketten
            for (int s = -3; s <= 3; s += 6) {
                for (int y = 0; y <= 6; y++) {
                    this.b.set(cx + s, y, cz + 1, y == 0 ? this.wood.logY() : this.wood.fence().defaultBlockState());
                }
                this.b.set(cx + s, 0, cz, this.wood.stair(Direction.SOUTH, Half.BOTTOM));
                this.b.set(cx + s, 0, cz + 2, this.wood.stair(Direction.NORTH, Half.BOTTOM));
            }
            for (int x = cx - 3; x <= cx + 3; x++) {
                this.b.set(x, 7, cz + 1, this.wood.log(Direction.Axis.X));
            }
            for (int s = -1; s <= 1; s += 2) {
                this.b.set(cx + s, 6, cz + 1, Kit.s(Blocks.IRON_CHAIN));
            }
        }

        /**
         * Der Feldtisch des Archäologen unter einem Sonnendach: hinten der Arbeitstisch (Kartentisch mit einem Schädel darauf, ein
         * Brettertisch mit Laterne, davor ein Stuhl), links das Lesepult, daneben die Fundkiste (zwei Krüge); er selbst steht vorn.
         */
        private void desk() {
            int x0 = -10;
            int x1 = -6;
            int z0 = 5;
            int z1 = 9;
            // das Sonnendach: gestreiftes Tuch auf vier Pfosten (seit 1.0 Beta 17 einen Block höher und nicht mehr wie ein Tisch)
            Lager.segel(this.b, x0, z0, x1, z1, 0, 3, DyeColor.ORANGE, DyeColor.WHITE, this.wood);
            this.b.set(-9, 0, 6, Blocks.CARTOGRAPHY_TABLE.defaultBlockState());
            this.b.set(-9, 1, 6, Blocks.SKELETON_SKULL.defaultBlockState().setValue(SkullBlock.ROTATION, 0));
            this.b.set(-8, 0, 6, this.wood.planks().defaultBlockState());
            this.b.set(-8, 1, 6, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false));
            Kit.chair(this.b, -9, 0, 7, this.wood, Direction.NORTH);
            Kit.facing(this.b, -10, 0, 8, Blocks.LECTERN, Direction.EAST);
            // die Fundkiste: zwei Krüge an der Seite
            this.pot(-7, 0, 6);
            this.pot(-10, 0, 6);
        }

        /** Ein Lagerfeuer zwischen Zelt und Abraumhaufen, mit zwei Stämmen zum Sitzen. */
        private void campfire() {
            Kit.campfire(this.b, 7, 0, -8, Blocks.CAMPFIRE, true);
            this.b.set(7, 0, -10, this.wood.log(Direction.Axis.X));
            this.b.set(9, 0, -8, this.wood.log(Direction.Axis.Z));
        }
    }

    /** Was eine so gebaute Grabung einnimmt (Weltkoordinaten). */
    public static BoundingBox area(SitePiece piece) {
        return SitePiece.box(piece.origin(), piece.rotation(), -14, FLOOR - 1, -13, 13, 3, 13);
    }
}
