package io.github.sirschrolli.kingdomsatwar.worldgen.site;

import io.github.sirschrolli.kingdomsatwar.loot.ModLootTables;
import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.FurnaceBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * Die Frostgrotte: Ein Einsiedler hat sich in einen verschneiten Felsen eine Höhle gegraben. Seit 1.0 Beta 18 ist das kein grauer Buckel mehr,
 * sondern eine kleine Felsburg mit Zinnen und Simsen, auf denen Schnee liegt; neben der Tür stürzt ein gefrorener Wasserfall in einen
 * zugefrorenen Teich, unter den Überhängen hängen Eiszapfen. Davor ein Vorbau mit verschneitem Giebeldach, Brennholz, ein Schlitten,
 * ein Schneemann und Fichten; aus dem gemauerten Schlot steigt Rauch.
 *
 * <p>Innen eine warme Stube unter einer Kuppel aus Packeis: Felle auf dem Boden, ein Feuer in der Mitte, Bett, Werkbank, Ofen, Vorräte. Unter
 * einem Fell liegt eine Falltür – darunter der versteckte Keller des Einsiedlers mit seinem Braustand und seinem Schatz.
 *
 * <p>Eigene Koordinaten: Mitte der Stube bei (0, 0, 0), y = 0 ist der Boden, der Eingang im Süden.
 */
final class FrostGrotto {
    private FrostGrotto() {}

    static Optional<Structure.GenerationStub> plan(Structure.GenerationContext context, SiteTerrain terrain, long seed) {
        ChunkPos chunk = context.chunkPos();
        int x = chunk.getMiddleBlockX();
        int z = chunk.getMiddleBlockZ();
        int[] span = terrain.span(x, z, 8, 4);
        if (terrain.water(x, z) || span[1] - span[0] > 4) {
            return Optional.empty();
        }
        int y = terrain.ground(x, z);
        Rotation rotation = Rotation.values()[Math.floorMod((int) (seed >>> 7), 4)];
        BlockPos origin = new BlockPos(x, y, z);
        BoundingBox box = box(origin, rotation);
        return Optional.of(new Structure.GenerationStub(origin,
                builder -> builder.addPiece(new SitePiece(SiteKind.FROST_GROTTO, 0, origin, rotation, seed, new int[0], box))));
    }

    static BoundingBox box(BlockPos origin, Rotation rotation) {
        return SitePiece.box(origin, rotation, -15, -7, -15, 15, 18, 17);
    }

    static void build(VillageBuilder b, SitePiece piece) {
        new Grotto(b).build();
    }

    private static final class Grotto {
        /** Der Fels: der Buckel über der Stube, dahinter zwei Zinnen, an den Seiten kleinere. */
        private static final Zier.Nase[] FELS = {new Zier.Nase(0, 0, 9.4, 8.6, 8.4), new Zier.Nase(-5.5, -7, 4.8, 4.4, 15.5),
                new Zier.Nase(3.5, -8.5, 4.4, 4.0, 12.0), new Zier.Nase(-10, -1.5, 3.6, 4.0, 9.0), new Zier.Nase(9, -4, 3.8, 3.8, 8.0),
                new Zier.Nase(9, 3.5, 2.8, 2.8, 5.0), new Zier.Nase(-8, 6, 2.8, 2.2, 4.4)};
        private static final int SALZ = 31;
        /** Der gefrorene Wasserfall: Spalten x 4..6 neben der Tür. */
        private static final int FALL_X0 = 4;
        private static final int FALL_X1 = 6;

        private final VillageBuilder b;
        private final Zier.Stoff stein = Zier.mischung(35, Blocks.STONE, Zier.teil(Blocks.ANDESITE, 0.34f), Zier.teil(Blocks.COBBLESTONE, 0.12f),
                Zier.teil(Blocks.PACKED_ICE, 0.06f), Zier.teil(Blocks.TUFF, 0.1f));
        private final Zier.Stoff eis = Zier.mischung(37, Blocks.PACKED_ICE, Zier.teil(Blocks.BLUE_ICE, 0.45f));

        Grotto(VillageBuilder b) {
            this.b = b;
        }

        private boolean fels(int x, int y, int z) {
            return Zier.imFels(this.b, x, y, z, SALZ, FELS) || y >= 1 && this.room(x, y, z) <= 1.35;
        }

        double room(int x, int y, int z) {
            double ax = x / 5.6;
            double az = z / 4.8;
            double ay = (y - 0.5) / 4.2;
            return ax * ax + az * az + ay * ay;
        }

        void build() {
            this.rock();
            this.fall();
            this.floor();
            this.entrance();
            this.furnish();
            this.cellar();
            this.surroundings();
            this.settleSnow();
        }

        /** Der Fels mit der Stube darin: außen Stein mit Schnee auf jedem Sims, um die Stube eine Schale aus Eis, unter Überhängen Zapfen. */
        void rock() {
            for (int x = -15; x <= 15; x++) {
                for (int z = -15; z <= 12; z++) {
                    if (!this.b.here(x, 0, z)) {
                        continue;
                    }
                    boolean above = false;
                    int top = -1;
                    for (int y = 16; y >= 0; y--) {
                        double r = this.room(x, y, z);
                        if (y >= 1 && r <= 1.0) {
                            this.b.set(x, y, z, Blocks.AIR.defaultBlockState());
                            above = false;
                            continue;
                        }
                        boolean shell = y >= 1 && r <= 1.35;
                        if (!shell && !Zier.imFels(this.b, x, y, z, SALZ, FELS)) {
                            if (above && y >= 2 && this.b.noise(x, y + 211, z) < 0.3f) {
                                this.b.set(x, y, z, ModBlocks.ICICLE.get());
                            }
                            above = false;
                            continue;
                        }
                        top = Math.max(top, y);
                        if (shell) {
                            Zier.set(this.b, x, y, z, this.eis);
                        } else {
                            this.b.set(x, y, z, above ? this.stein.at(this.b, x, y, z) : Blocks.SNOW_BLOCK.defaultBlockState());
                        }
                        above = true;
                    }
                    if (above) {
                        this.b.set(x, -1, z, this.stein.at(this.b, x, -1, z));
                        Zier.fuss(this.b, x, -2, z, 8, this.stein);
                    }
                    if (top >= 0 && this.b.get(x, top, z).is(Blocks.SNOW_BLOCK) && this.b.get(x, top + 1, z).isAir() && this.b.chance(x, top, z, 0.7f)) {
                        this.b.set(x, top + 1, z, this.schnee(x, z));
                    }
                }
            }
        }

        private BlockState schnee(int x, int z) {
            return Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 1 + (int) (this.b.noise(x, 9, z) * 3));
        }

        /** Wie weit der Fels in der Spalte (x, y) nach vorn reicht. */
        private int front(int x, int y) {
            for (int z = 12; z > 0; z--) {
                if (this.fels(x, y, z)) {
                    return z;
                }
            }
            return 0;
        }

        /** Der gefrorene Wasserfall: Er folgt den Simsen, fällt in der Mitte tiefer blau, unten der Teich unter Eis. */
        void fall() {
            for (int x = FALL_X0; x <= FALL_X1; x++) {
                int oben = x == 5 ? 7 : 6;
                int vorher = this.front(x, oben + 1);
                for (int y = oben; y >= 1; y--) {
                    int hier = this.front(x, y);
                    int unten = Math.max(hier, this.front(x, y - 1));
                    if (hier > 0) {
                        for (int z = Math.min(vorher, hier) + 1; z <= unten + 1; z++) {
                            boolean blau = x == 5 || this.b.noise(x, y / 2 + 301, z) < 0.35f;
                            this.b.set(x, y, z, blau ? Blocks.BLUE_ICE : Blocks.PACKED_ICE);
                        }
                        // Zapfen am Rand des Falls
                        for (int s = -1; s <= 1; s += 2) {
                            int nx = x + s;
                            if ((nx < FALL_X0 || nx > FALL_X1) && y >= 3 && this.b.get(nx, y, hier + 1).isAir() && !this.b.get(nx, y + 1, hier + 1).isAir()) {
                                this.b.set(nx, y, hier + 1, ModBlocks.ICICLE.get());
                            }
                        }
                    }
                    vorher = hier;
                }
            }
            for (int x = 1; x <= 11; x++) {
                for (int z = 8; z <= 15; z++) {
                    double d = Math.sqrt((x - 6) * (x - 6) / 14.0 + (z - 11.4) * (z - 11.4) / 8.5) + (this.b.noise(x, 303, z) - 0.5) * 0.24;
                    int y = d > 1.35 ? Integer.MIN_VALUE : Kit.groundAt(this.b, x, z, 6);
                    if (y == Integer.MIN_VALUE || !Zier.erde(this.b.get(x, y - 1, z)) && !this.b.get(x, y - 1, z).is(BlockTags.SNOW)) {
                        continue;
                    }
                    if (d <= 1.0) {
                        this.b.set(x, y, z, Blocks.AIR.defaultBlockState());
                        this.b.set(x, y - 1, z, d < 0.55 ? Blocks.BLUE_ICE : this.b.noise(x, 305, z) < 0.7f ? Blocks.PACKED_ICE : Blocks.ICE);
                    } else if (this.b.noise(x, 307, z) < 0.35f && x > 2) {
                        this.b.set(x, y, z, this.b.noise(x, 309, z) < 0.5f ? VillageBuilder.slab(Blocks.COBBLESTONE_SLAB, SlabType.BOTTOM)
                                : Blocks.COBBLESTONE.defaultBlockState());
                    }
                }
            }
        }

        /**
         * Schnee bleibt nur, wo er auch liegen kann: nicht auf Eis oder Packeis (dort schmilzt er im Spiel beim nächsten
         * Anstoß weg) und nicht über Luft, wo der Eingang den Hügel aufgeschnitten hat.
         */
        void settleSnow() {
            for (int x = -15; x <= 15; x++) {
                for (int z = -15; z <= 17; z++) {
                    for (int y = 0; y <= 18; y++) {
                        if (this.b.get(x, y, z).is(Blocks.SNOW)) {
                            BlockState below = this.b.get(x, y - 1, z);
                            if (below.isAir() || below.is(BlockTags.CANNOT_SUPPORT_SNOW_LAYER) || !below.isSolidRender()
                                    && !below.is(BlockTags.SUPPORT_OVERRIDE_SNOW_LAYER)) {
                                this.b.set(x, y, z, Blocks.AIR.defaultBlockState());
                            }
                        }
                    }
                }
            }
        }

        void floor() {
            for (int x = -5; x <= 5; x++) {
                for (int z = -4; z <= 4; z++) {
                    if (this.room(x, 1, z) <= 1.0) {
                        this.b.set(x, 0, z, Math.floorMod(x, 2) == 0 ? Blocks.SPRUCE_PLANKS.defaultBlockState() : Blocks.STRIPPED_SPRUCE_LOG
                                .defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z));
                    }
                }
            }
        }

        /**
         * Der Eingang: ein kurzer Stollen in den Fels, davor (seit 1.0 Beta 18) ein Vorbau mit verschneitem Giebeldach auf Pfosten aus Fichte, an
         * dem eine Laterne hängt; daneben Brennholz und ein Fass.
         */
        void entrance() {
            Kit.Wood holz = Kit.spruce();
            for (int z = 4; z <= 9; z++) {
                for (int x = -1; x <= 1; x++) {
                    for (int y = 1; y <= 3; y++) {
                        this.b.set(x, y, z, y == 3 && Math.abs(x) == 1 ? Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState()
                                .setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z) : Blocks.AIR.defaultBlockState());
                    }
                    this.b.set(x, 0, z, Blocks.SPRUCE_PLANKS.defaultBlockState());
                }
            }
            // der Platz unter dem Vorbau ist frei von Fels, der Boden aus Bohlen steht auf Pfosten
            for (int x = -2; x <= 2; x++) {
                for (int z = 8; z <= 11; z++) {
                    this.b.set(x, 0, z, Math.abs(x) == 2 ? holz.log(Direction.Axis.Z) : holz.planks().defaultBlockState());
                    Zier.fuss(this.b, x, -1, z, 8, Math.abs(x) == 2 || z == 11 ? Zier.rein(Blocks.COBBLESTONE) : Zier.rein(Blocks.DIRT));
                    for (int y = 1; y <= 4; y++) {
                        this.b.set(x, y, z, Blocks.AIR.defaultBlockState());
                    }
                }
            }
            // Türrahmen
            for (int y = 1; y <= 3; y++) {
                this.b.set(-1, y, 7, Blocks.SPRUCE_LOG.defaultBlockState());
                this.b.set(1, y, 7, Blocks.SPRUCE_LOG.defaultBlockState());
            }
            this.b.set(0, 3, 7, Blocks.SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
            this.b.door(0, 1, 7, Blocks.SPRUCE_DOOR, Direction.NORTH);
            for (int x : new int[] {-2, 2}) {
                for (int y = 1; y <= 4; y++) {
                    this.b.set(x, y, 7, y <= 2 ? Blocks.COBBLESTONE.defaultBlockState() : holz.planks().defaultBlockState());
                    this.b.set(x, y, 11, holz.logY());
                }
                this.b.set(x, 1, 10, holz.fence());
                this.b.set(x, 1, 9, holz.fence());
                this.b.set(x - Integer.signum(x), 4, 11, holz.stair(x < 0 ? Direction.WEST : Direction.EAST, Half.TOP));
            }
            this.b.set(0, 4, 7, holz.log(Direction.Axis.X));
            this.b.set(-1, 4, 7, holz.log(Direction.Axis.X));
            this.b.set(1, 4, 7, holz.log(Direction.Axis.X));
            // das Dach: Fichte unter Schneeflecken
            Zier.Dach dach = Zier.Dach.holz(holz, Kit.darkOak(), 0.18f, Kit.darkOak())
                    .dazu(Blocks.WOOL_STAIRS.pick(DyeColor.WHITE), Blocks.WOOL_SLAB.pick(DyeColor.WHITE), Blocks.SNOW_BLOCK, 0.5f);
            int first = Zier.sattel(this.b, true, -2, 2, 7, 11, 5, dach, 1, Zier.rein(holz.planks()));
            this.b.set(0, first - 2, 11, holz.log(Direction.Axis.Z));
            for (int x = -1; x <= 1; x++) {
                this.b.set(x, 5, 11, holz.log(Direction.Axis.X));
                this.b.set(x, 5, 10, holz.log(Direction.Axis.X));
            }
            this.b.set(0, 4, 10, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
            Zier.zugang(this.b.shifted(0, 1, 0), 0, 12, Direction.SOUTH, 1, 6, Zier.mischung(39, Blocks.GRAVEL, Zier.teil(Blocks.COBBLESTONE, 0.4f),
                    Zier.teil(Blocks.SNOW_BLOCK, 0.25f)), holz, Blocks.COBBLESTONE_STAIRS);
            this.b.set(-2, 1, 8, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
            Lager.holzstoss(this.b, -6, 1, 9, Direction.EAST, 3, holz, true);
        }

        void furnish() {
            // Feuer in der Mitte, darüber ein Rauchloch
            this.b.set(0, 0, 0, Blocks.COBBLESTONE);
            this.b.set(0, 1, 0, Blocks.CAMPFIRE);
            for (int y = 2; y <= 12; y++) {
                if (this.room(0, y, 0) > 1.0) {
                    this.b.set(0, y, 0, Blocks.AIR.defaultBlockState());
                    // der gemauerte Schlot, oben ein Kranz mit Lücken
                    for (Direction d : Direction.Plane.HORIZONTAL) {
                        if (y <= 10) {
                            this.b.set(d.getStepX(), y, d.getStepZ(), this.b.noise(d.getStepX(), y, d.getStepZ()) < 0.3f ? Blocks.STONE_BRICKS : Blocks.COBBLESTONE);
                        } else if (y == 11) {
                            this.b.set(d.getStepX(), y, d.getStepZ(), Blocks.COBBLESTONE_WALL);
                        }
                    }
                }
            }
            // Felle
            for (int[] c : new int[][] {{-2, 1}, {-2, 2}, {2, 1}, {1, 2}, {-1, -2}, {2, -1}, {-3, -2}}) {
                this.b.set(c[0], 1, c[1], Blocks.CARPET.pick(this.b.chance(c[0], 1, c[1], 0.5f) ? DyeColor.WHITE : DyeColor.LIGHT_GRAY));
            }
            this.b.bed(4, 1, -1, Blocks.BED.pick(DyeColor.BROWN), Direction.SOUTH);
            this.b.set(-4, 1, 1, Blocks.CRAFTING_TABLE);
            this.b.set(-4, 1, 0, Blocks.FURNACE.defaultBlockState().setValue(FurnaceBlock.FACING, Direction.EAST));
            this.b.set(-4, 1, -1, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
            this.b.chest(4, 1, 2, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.WEST), ModLootTables.SITE_FROST_GROTTO);
            this.b.set(2, 4, -2, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
            this.b.set(-2, 4, 2, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
            // Hocker am Feuer, hinten Tisch, Bücher und ein Krug (seit 1.0 Beta 18)
            this.b.set(2, 1, 0, Kit.spruce().stair(Direction.EAST, Half.BOTTOM));
            this.b.set(-2, 1, 0, Kit.spruce().stair(Direction.WEST, Half.BOTTOM));
            this.b.set(0, 1, -4, Kit.spruce().slab(SlabType.TOP));
            this.b.set(1, 1, -4, Kit.spruce().slab(SlabType.TOP));
            this.b.set(1, 2, -4, Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.CANDLES, 2).setValue(CandleBlock.LIT, true));
            this.b.set(0, 1, -3, Kit.spruce().stair(Direction.SOUTH, Half.BOTTOM));
            this.b.set(-1, 1, -4, Blocks.BOOKSHELF);
            this.b.set(2, 1, -4, Blocks.DECORATED_POT.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH));
        }

        /** Der versteckte Keller unter dem Fell im Westen: Falltür, Leiter, Braustand, Kessel und der Schatz. */
        void cellar() {
            this.b.set(-3, 0, -2, Blocks.SPRUCE_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.HALF, Half.TOP)
                    .setValue(TrapDoorBlock.FACING, Direction.SOUTH));
            for (int y = -1; y >= -4; y--) {
                this.b.set(-3, y, -2, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.SOUTH));
                this.b.set(-3, y, -3, Blocks.STONE_BRICKS);
            }
            for (int x = -6; x <= 0; x++) {
                for (int z = -2; z <= 3; z++) {
                    for (int y = -6; y <= -2; y++) {
                        boolean shell = x == -6 || x == 0 || z == 3 || y == -6 || y == -2;
                        if (z == -2 && x == -3 && y > -6) {
                            continue;
                        }
                        this.b.set(x, y, z, shell ? (this.b.chance(x, y, z, 0.3f) ? Blocks.PACKED_ICE.defaultBlockState()
                                : Blocks.STONE_BRICKS.defaultBlockState()) : Blocks.AIR.defaultBlockState());
                    }
                }
            }
            for (int x = -5; x <= -1; x++) {
                for (int y = -5; y <= -3; y++) {
                    if (x != -3) {
                        this.b.set(x, y, -2, Blocks.STONE_BRICKS);
                    }
                }
            }
            // die Leiter reicht bis auf den Boden des Kellers (sonst hinge sie einen Block darüber)
            this.b.set(-3, -5, -3, Blocks.STONE_BRICKS);
            this.b.set(-3, -5, -2, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.SOUTH));
            this.b.set(-5, -5, 2, Blocks.BREWING_STAND);
            this.b.set(-4, -5, 2, Blocks.CAULDRON);
            this.b.set(-1, -5, 2, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
            this.b.chest(-1, -5, 0, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.WEST), ModLootTables.SITE_FROST_GROTTO_CELLAR);
            this.b.set(-5, -5, 0, Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.CANDLES, 3).setValue(CandleBlock.LIT, true));
            this.b.set(-3, -3, 1, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        }

        /** Ringsum (seit 1.0 Beta 18): Fichten, ein Schneemann, der Schlitten, ein Wegpfosten mit Laterne und verschneites Kraut. */
        void surroundings() {
            Zier.tanne(this.b, -12, 1, 10, 8, Blocks.SPRUCE_LOG, Blocks.SPRUCE_LEAVES);
            Zier.tanne(this.b, 12, 1, 9, 6, Blocks.SPRUCE_LOG, Blocks.SPRUCE_LEAVES);
            Zier.tanne(this.b, 13, 1, 0, 9, Blocks.SPRUCE_LOG, Blocks.SPRUCE_LEAVES);
            Zier.tanne(this.b, -14, 1, 5, 5, Blocks.SPRUCE_LOG, Blocks.SPRUCE_LEAVES);
            Zier.tanne(this.b, -12, 1, -9, 7, Blocks.SPRUCE_LOG, Blocks.SPRUCE_LEAVES);
            Zier.tanne(this.b, 11, 1, -10, 6, Blocks.SPRUCE_LOG, Blocks.SPRUCE_LEAVES);
            int y = Kit.groundAt(this.b, -5, 13, 6);
            if (y != Integer.MIN_VALUE) {
                this.b.set(-5, y, 13, Blocks.SNOW_BLOCK);
                this.b.set(-5, y + 1, 13, Blocks.SNOW_BLOCK);
                this.b.set(-5, y + 2, 13, Blocks.CARVED_PUMPKIN.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH));
            }
            Zier.laternenpfahl(this.b, 3, 16, Kit.spruce(), Direction.WEST, Blocks.LANTERN);
            Zier.kraut(this.b, 8.0, 17.0, 0.14f, 41, (x, z) -> Math.abs(x) <= 2 && z > 0, Blocks.SHORT_DRY_GRASS, Blocks.FERN, Blocks.SHORT_GRASS, Blocks.DEAD_BUSH);
        }
    }
}
