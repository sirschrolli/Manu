package io.github.sirschrolli.kingdomsatwar.worldgen.site;

import io.github.sirschrolli.kingdomsatwar.block.SoulBerryBushBlock;
import io.github.sirschrolli.kingdomsatwar.registry.Cuisine;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.ShadowBlocks;
import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BellAttachType;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * Das Inselkloster (seit 2.0): auf einer Felsinsel im Abgrundmeer ein Kloster der Umbrer um einen Kreuzgang. Im Norden die
 * Kirche mit hohen blauen Fenstern, Bänken, dem Altar mit der Mondsichel und dem Glockenturm an ihrer Westseite; im Osten
 * der Schlafsaal der Mönche, im Westen das Refektorium mit Küche und Kamin, im Süden das Torhaus mit Schreibstube und
 * Vorratskammer. Im Hof der Klostergarten: Dämmerkorn, Seelenbeeren, Schattenknollen und Sternblüten um einen Brunnen.
 * Vom Tor führt ein Steg hinaus aufs Wasser.
 *
 * <p>Eigene Koordinaten: y = 0 ist der Boden der Insel (Fußboden y = -1); das Wasser steht bis y = -4. Die Kirche liegt im
 * Norden (−z), das Tor im Süden (+z).
 */
final class IslandMonastery {
    /** So hoch liegt die Insel über dem Wasserspiegel. */
    static final int RISE = 3;
    static final BlockPos CHEST = new BlockPos(9, 1, -12);
    /** Hier steht der Abt (vor dem Altar). */
    static final BlockPos ABBOT = new BlockPos(7, 1, -10);
    static final int R = 26;

    private IslandMonastery() {}

    static void register() {
        Wonders.add(new Wonders.Wonder(SiteKind.ISLAND_MONASTERY, "inselkloster", "Island Monastery", "Inselkloster", 3, Wonders.Ground.WATER, false,
                IslandMonastery::plan, IslandMonastery::build, origin -> piece(origin.above(RISE), Rotation.NONE, 0x5A21L),
                new double[][] {Wonders.view(18, 13, 30, -2, 2, -2), Wonders.view(-30, 15, -22, -4, 4, -6), Wonders.view(-6.5, 1.7, -9.5, 8, 1.5, -9.5),
                        Wonders.view(-4.5, 1.7, 4.5, 2, 0.5, -2), Wonders.view(0.5, 1.6, 24, 0, 3, 8)}));
    }

    static Optional<Structure.GenerationStub> plan(Structure.GenerationContext context, SiteTerrain terrain, long seed) {
        BlockPos water = Kit.openWater(context, terrain, 18, 6);
        return water == null ? Optional.empty() : Kit.stub(piece(water.above(RISE), Kit.rotation(seed), seed));
    }

    static SitePiece piece(BlockPos origin, Rotation rotation, long seed) {
        return new SitePiece(SiteKind.ISLAND_MONASTERY, 0, origin, rotation, seed, new int[0], SitePiece.box(origin, rotation, -R, -48, -R, R, 22, R));
    }

    static void build(VillageBuilder b, SitePiece piece) {
        new Abbey(b).build();
    }

    private static final class Abbey {
        private final VillageBuilder b;
        private final Kit.Wood shadow = Kit.Wood.mod("shadow", Kit.darkOak());

        Abbey(VillageBuilder b) {
            this.b = b;
        }

        void build() {
            this.island();
            this.cloister();
            this.garden();
            this.church();
            this.tower();
            this.dormitory();
            this.refectory();
            this.gatehouse();
            this.pier();
            Kit.mob(this.b, ModEntities.UMBRER.get(), -4, 0, 2, Direction.EAST);
            Kit.mob(this.b, ModEntities.UMBRER.get(), 7, 0, 0, Direction.WEST);
        }

        // =====================================================================================
        // Baustoffe
        // =====================================================================================

        private BlockState bricks(int x, int y, int z) {
            return this.b.chance(x, y, z, 0.12f) ? Kit.s(ShadowBlocks.CRACKED_SHADOW_STONE_BRICKS.get()) : Kit.s(ShadowBlocks.SHADOW_STONE_BRICKS.base().get());
        }

        private BlockState polished() {
            return Kit.s(ShadowBlocks.POLISHED_SHADOW_STONE.base().get());
        }

        private BlockState pillar() {
            return ShadowBlocks.DEEP_SHADOW_STONE.get().defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y);
        }

        private BlockState lantern(boolean hanging) {
            return ShadowBlocks.MOON_LANTERN.get().defaultBlockState().setValue(LanternBlock.HANGING, hanging);
        }

        /** Ein Haus: Mauern aus Ziegeln (an den Ecken Säulen aus Tiefschattenstein) von y = 0 bis {@code top}, innen frei, ein Boden. */
        private void house(int x0, int z0, int x1, int z1, int top, BlockState floor) {
            for (int x = x0; x <= x1; x++) {
                for (int z = z0; z <= z1; z++) {
                    boolean edgeX = x == x0 || x == x1;
                    boolean edgeZ = z == z0 || z == z1;
                    this.b.set(x, -1, z, edgeX || edgeZ ? this.polished() : floor);
                    for (int y = 0; y <= top; y++) {
                        BlockState state = Kit.s(Blocks.AIR);
                        if (edgeX && edgeZ) {
                            state = this.pillar();
                        } else if (edgeX || edgeZ) {
                            state = y == 0 ? this.polished() : this.bricks(x, y, z);
                        }
                        this.b.set(x, y, z, state);
                    }
                }
            }
        }

        // =====================================================================================
        // Die Insel
        // =====================================================================================

        /** Die Insel: eine ebene Kuppe aus Schattenstein mit Gras, zum Rand hin ein felsiges Ufer, das ins Wasser abfällt. */
        private void island() {
            BlockState grass = Kit.s(ShadowBlocks.SHADOW_GRASS.get());
            BlockState soil = Kit.s(ShadowBlocks.SHADOW_SOIL.get());
            BlockState sand = Kit.s(ShadowBlocks.SHADOW_SAND.get());
            BlockState stone = Kit.s(ShadowBlocks.SHADOW_STONE.base().get());
            for (int x = -R; x <= R; x++) {
                for (int z = -R; z <= R; z++) {
                    double dx = (x + 3.0) / 17.5;
                    double dz = (z + 1.5) / 16.5;
                    double d = Math.sqrt(dx * dx + dz * dz) + (this.b.noise(x, 5, z) - 0.5) * 0.16;
                    if (d > 1.5) {
                        continue;
                    }
                    int top = d <= 1.0 ? -1 : -1 - (int) Math.round((d - 1.0) / 0.5 * 7);
                    boolean cliff = d > 1.0 && this.b.noise(x * 2, 6, z * 2) > 0.62f;
                    for (int y = top; y >= -46; y--) {
                        if (y < top - 1 && VillageBuilder.isSolidGround(this.b.get(x, y, z))) {
                            break;
                        }
                        BlockState state;
                        if (y == top) {
                            state = d <= 1.0 ? grass : cliff ? stone : sand;
                        } else if (y > top - 3 && d <= 1.0) {
                            state = soil;
                        } else {
                            state = stone;
                        }
                        this.b.set(x, y, z, state);
                    }
                    for (int y = top + 1; y <= 20; y++) {
                        this.b.set(x, y, z, y <= -1 - RISE ? Kit.s(Blocks.WATER) : Kit.s(Blocks.AIR));
                    }
                    // Felsen am Ufer
                    if (d > 1.05 && top >= -2 - RISE && this.b.chance(x, 7, z, 0.05f)) {
                        this.b.set(x, top + 1, z, stone);
                    }
                }
            }
        }

        // =====================================================================================
        // Kreuzgang und Garten
        // =====================================================================================

        /** Der Kreuzgang: ein Säulengang rings um den Hof, Bögen zum Garten hin, ein flaches Dach. */
        private void cloister() {
            for (int x = -5; x <= 5; x++) {
                for (int z = -5; z <= 5; z++) {
                    int m = Math.max(Math.abs(x), Math.abs(z));
                    if (m < 4) {
                        continue;
                    }
                    this.b.set(x, -1, z, (x + z) % 2 == 0 ? this.polished() : this.bricks(x, -1, z));
                    for (int y = 0; y <= 3; y++) {
                        this.b.set(x, y, z, Kit.s(Blocks.AIR));
                    }
                    this.b.set(x, 4, z, m == 5 ? this.polished() : VillageBuilder.slab(ShadowBlocks.POLISHED_SHADOW_STONE.slab().get(), SlabType.BOTTOM));
                    if (m != 4) {
                        continue;
                    }
                    // zum Hof hin: Säulen an den Ecken und bei ±1, dazwischen Bögen aus umgedrehten Treppen
                    int along = Math.abs(x) == 4 ? z : x;
                    int a = Math.abs(along);
                    if (a == 4 || a == 1) {
                        for (int y = 0; y <= 3; y++) {
                            this.b.set(x, y, z, this.pillar());
                        }
                    } else if (a == 0) {
                        this.b.set(x, 3, z, VillageBuilder.slab(ShadowBlocks.SHADOW_STONE_BRICKS.slab().get(), SlabType.TOP));
                    } else {
                        // a == 2: zur Säule bei ±1 hin, a == 3: zur Ecke hin
                        Direction toward = along > 0 == (a == 3) ? (Math.abs(x) == 4 ? Direction.SOUTH : Direction.EAST)
                                : (Math.abs(x) == 4 ? Direction.NORTH : Direction.WEST);
                        this.b.set(x, 3, z, VillageBuilder.stairs(ShadowBlocks.SHADOW_STONE_BRICKS.stairs().get(), toward, Half.TOP));
                    }
                }
            }
            for (int[] l : new int[][] {{5, 0}, {-5, 0}, {0, 5}, {0, -5}, {5, 5}, {-5, -5}, {5, -5}, {-5, 5}}) {
                this.b.set(l[0], 3, l[1], this.lantern(true));
            }
        }

        /** Der Klostergarten im Hof: ein Weg hindurch, der Brunnen in der Mitte, vier Beete (seit 1.0 Beta 17 kein Wegkreuz mehr). */
        private void garden() {
            for (int x = -3; x <= 3; x++) {
                for (int z = -3; z <= 3; z++) {
                    boolean path = x == 0 || z == 0 && Math.abs(x) == 1;
                    this.b.set(x, -1, z, path ? Kit.s(ShadowBlocks.SHADOW_PATH.get()) : Kit.s(ShadowBlocks.SHADOW_GRASS.get()));
                    for (int y = 0; y <= 6; y++) {
                        this.b.set(x, y, z, Kit.s(Blocks.AIR));
                    }
                    if (path) {
                        continue;
                    }
                    int qx = Integer.signum(x);
                    int qz = Integer.signum(z);
                    if (qx < 0 && qz < 0) {
                        // Dämmerkorn auf Schattenacker
                        this.b.set(x, -1, z, Kit.s(ShadowBlocks.SHADOW_FARMLAND.get()));
                        this.b.set(x, 0, z, ((CropBlock) ShadowBlocks.DUSKGRAIN.get()).getStateForAge(7));
                    } else if (qx > 0 && qz < 0) {
                        if ((x + z) % 2 == 0) {
                            this.b.set(x, 0, z, ShadowBlocks.SOUL_BERRY_BUSH.get().defaultBlockState().setValue(SoulBerryBushBlock.AGE, 3));
                        }
                    } else if (qx < 0) {
                        this.b.set(x, -1, z, Kit.s(ShadowBlocks.SHADOW_SOIL.get()));
                        this.b.set(x, 0, z, Cuisine.SHADOW_TUBERS.get().getStateForAge(7));
                    } else {
                        this.b.set(x, 0, z, this.b.chance(x, 9, z, 0.5f) ? Kit.s(ShadowBlocks.STAR_BLOSSOM.get()) : Kit.s(ShadowBlocks.GHOSTCAP.get()));
                    }
                }
            }
            // der Brunnen: Wasser in der Mitte, vier Pfosten, ein kleines Dach mit Laterne
            this.b.set(0, -1, 0, Kit.s(Blocks.WATER));
            this.b.set(0, -2, 0, Kit.s(Blocks.WATER));
            this.b.set(0, -3, 0, this.polished());
            for (int[] d : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                this.b.set(d[0], 0, d[1], VillageBuilder.slab(ShadowBlocks.POLISHED_SHADOW_STONE.slab().get(), SlabType.BOTTOM));
            }
            for (int[] p : new int[][] {{1, 1}, {-1, 1}, {1, -1}, {-1, -1}}) {
                this.b.set(p[0], -1, p[1], this.polished());
                this.b.set(p[0], 0, p[1], this.shadow.fence().defaultBlockState());
                this.b.set(p[0], 1, p[1], this.shadow.fence().defaultBlockState());
            }
            for (int x = -1; x <= 1; x++) {
                for (int z = -1; z <= 1; z++) {
                    this.b.set(x, 2, z, Math.abs(x) + Math.abs(z) == 2 ? VillageBuilder.slab(ShadowBlocks.SHADOW_STONE_BRICKS.slab().get(), SlabType.BOTTOM)
                            : this.polished());
                }
            }
            this.b.set(0, 1, 0, this.lantern(true));
        }

        // =====================================================================================
        // Die Kirche und der Glockenturm
        // =====================================================================================

        /** Die Kirche im Norden: ein langes Schiff mit hohem Dach, blauen Fenstern, Bänken und dem Altar im Osten. */
        private void church() {
            int x0 = -10, x1 = 10, z0 = -13, z1 = -6;
            this.house(x0, z0, x1, z1, 7, this.polished());
            // Strebepfeiler an der Nordseite
            for (int x = -8; x <= 8; x += 4) {
                for (int y = 0; y <= 4; y++) {
                    this.b.set(x, y, z0 - 1, y == 4 ? VillageBuilder.stairs(ShadowBlocks.SHADOW_STONE_BRICKS.stairs().get(), Direction.SOUTH, Half.BOTTOM)
                            : this.bricks(x, y, z0 - 1));
                }
            }
            this.b.gableAlongX(x0, x1, z0, z1, 7, Blocks.DEEPSLATE_TILE_STAIRS, Kit.s(Blocks.DEEPSLATE_TILES), Kit.s(Blocks.DEEPSLATE_TILE_SLAB),
                    this.bricks(0, 9, 0));
            // hohe Fenster nach Norden, Obergaden nach Süden (über dem Dach des Kreuzgangs)
            BlockState blue = Kit.s(Blocks.STAINED_GLASS_PANE.pick(DyeColor.BLUE));
            for (int x = -6; x <= 6; x += 4) {
                Kit.window(this.b, x, 2, z0, 4, blue);
                Kit.window(this.b, x, 5, z1, 2, blue);
            }
            // die Rosette im Osten über dem Altar
            BlockState purple = Kit.s(Blocks.STAINED_GLASS_PANE.pick(DyeColor.PURPLE));
            for (int[] r : new int[][] {{-10, 5}, {-9, 4}, {-9, 6}, {-11, 4}, {-11, 6}, {-10, 3}, {-10, 7}, {-8, 5}, {-12, 5}}) {
                this.b.set(x1, r[1], r[0], r[0] == -10 && r[1] == 5 ? Kit.s(Blocks.STAINED_GLASS_PANE.pick(DyeColor.LIGHT_BLUE)) : purple);
            }
            // Türen: zum Kreuzgang und zum Turm
            this.b.door(0, 0, z1, this.shadow.door(), Direction.NORTH);
            this.b.door(x0, 0, -10, this.shadow.door(), Direction.EAST);
            // die Bänke: zwei Reihen mit einem Gang in der Mitte, Blick nach Osten
            for (int x = -7; x <= 3; x += 2) {
                for (int z : new int[] {-12, -11, -8, -7}) {
                    this.b.set(x, 0, z, VillageBuilder.stairs(this.shadow.stairs(), Direction.WEST, Half.BOTTOM));
                }
            }
            // der Altarraum: eine Stufe höher, der Altar, Kerzen, die Mondsichel an der Ostwand, ein Lesepult
            for (int x = 6; x <= 9; x++) {
                for (int z = -12; z <= -7; z++) {
                    this.b.set(x, 0, z, x == 6 ? VillageBuilder.stairs(ShadowBlocks.POLISHED_SHADOW_STONE.stairs().get(), Direction.EAST, Half.BOTTOM)
                            : this.polished());
                }
            }
            this.b.set(8, 1, -10, Kit.s(ShadowBlocks.CHISELED_SHADOW_STONE.get()));
            this.b.set(8, 1, -9, Kit.s(ShadowBlocks.CHISELED_SHADOW_STONE.get()));
            Kit.candles(this.b, 8, 2, -10, Blocks.DYED_CANDLE.pick(DyeColor.WHITE), 3, true);
            Kit.candles(this.b, 8, 2, -9, Blocks.DYED_CANDLE.pick(DyeColor.WHITE), 2, true);
            // hinter dem Altar Mondsilber, darauf Nachtkristall
            for (int z = -11; z <= -8; z++) {
                this.b.set(9, 1, z, Kit.s(ShadowBlocks.MOONSILVER_BLOCK.get()));
            }
            this.b.set(9, 2, -10, Kit.s(ShadowBlocks.NIGHT_CRYSTAL_CLUSTER.get()));
            this.b.set(9, 2, -9, Kit.s(ShadowBlocks.NIGHT_CRYSTAL_CLUSTER.get()));
            Kit.facing(this.b, 7, 1, -12, Blocks.LECTERN, Direction.SOUTH);
            Kit.chest(this.b, CHEST.getX(), CHEST.getY(), CHEST.getZ(), Direction.SOUTH, Kit.loot("island_monastery"));
            // Kronleuchter im Schiff
            for (int x = -6; x <= 4; x += 5) {
                this.b.hangingLantern(x, 6, -10, ShadowBlocks.MOON_LANTERN.get());
            }
        }

        /** Der Glockenturm an der Westseite der Kirche: Leiter hinauf zur Glockenstube, ein Zeltdach. */
        private void tower() {
            int x0 = -15, x1 = -11, z0 = -12, z1 = -8;
            this.house(x0, z0, x1, z1, 15, this.polished());
            this.b.door(x0, 0, -10, this.shadow.door(), Direction.EAST);
            // zur Kirche hin nur ein Durchgang: Gleich dahinter liegt die Kirchentür (zwei Türen hintereinander sperrten sich)
            this.b.set(x1, 0, -10, Kit.s(Blocks.AIR));
            this.b.set(x1, 1, -10, Kit.s(Blocks.AIR));
            this.b.ladder(-12, 0, 13, z0 + 1, Direction.SOUTH);
            // Zwischenböden aus Brettern (mit Loch für die Leiter)
            for (int y : new int[] {5, 10}) {
                for (int x = x0 + 1; x <= x1 - 1; x++) {
                    for (int z = z0 + 1; z <= z1 - 1; z++) {
                        if (x != -12 || z != z0 + 1) {
                            this.b.set(x, y, z, VillageBuilder.slab(ShadowBlocks.SHADOW_PLANKS.slab().get(), SlabType.TOP));
                        }
                    }
                }
            }
            // die Glockenstube: Schallöffnungen auf allen Seiten
            for (int y = 11; y <= 13; y++) {
                for (int d = -1; d <= 1; d++) {
                    this.b.set(-13 + d, y, z0, y == 11 ? VillageBuilder.slab(ShadowBlocks.SHADOW_STONE_BRICKS.slab().get(), SlabType.BOTTOM) : Kit.s(Blocks.AIR));
                    this.b.set(-13 + d, y, z1, y == 11 ? VillageBuilder.slab(ShadowBlocks.SHADOW_STONE_BRICKS.slab().get(), SlabType.BOTTOM) : Kit.s(Blocks.AIR));
                    this.b.set(x0, y, -10 + d, y == 11 ? VillageBuilder.slab(ShadowBlocks.SHADOW_STONE_BRICKS.slab().get(), SlabType.BOTTOM) : Kit.s(Blocks.AIR));
                    this.b.set(x1, y, -10 + d, y == 11 ? VillageBuilder.slab(ShadowBlocks.SHADOW_STONE_BRICKS.slab().get(), SlabType.BOTTOM) : Kit.s(Blocks.AIR));
                }
            }
            for (int x = x0; x <= x1; x++) {
                for (int z = z0; z <= z1; z++) {
                    this.b.set(x, 15, z, x == x0 || x == x1 || z == z0 || z == z1 ? this.polished() : this.bricks(x, 15, z));
                }
            }
            this.b.set(-13, 14, -10, Blocks.BELL.defaultBlockState().setValue(BellBlock.ATTACHMENT, BellAttachType.CEILING));
            int top = this.b.hipRoof(x0 - 1, z0 - 1, x1 + 1, z1 + 1, 16, Blocks.DEEPSLATE_TILE_STAIRS, Kit.s(Blocks.DEEPSLATE_TILES));
            this.b.set(-13, top + 1, -10, Kit.s(ShadowBlocks.MOONSILVER_BLOCK.get()));
            this.b.set(-13, top + 2, -10, this.lantern(false));
        }

        // =====================================================================================
        // Die Flügel
        // =====================================================================================

        /** Der Schlafsaal im Osten: Betten der Mönche, Truhen, Kerzen. */
        private void dormitory() {
            int x0 = 6, x1 = 10, z0 = -5, z1 = 5;
            this.house(x0, z0, x1, z1, 5, Kit.s(ShadowBlocks.SHADOW_PLANKS.base().get()));
            this.b.gableAlongZ(x0, x1, z0, z1, 5, Blocks.DEEPSLATE_TILE_STAIRS, Kit.s(Blocks.DEEPSLATE_TILES), Kit.s(Blocks.DEEPSLATE_TILE_SLAB),
                    this.bricks(8, 6, 0));
            this.b.door(x0, 0, 0, this.shadow.door(), Direction.EAST);
            for (int z = -3; z <= 3; z += 3) {
                Kit.window(this.b, x1, 1, z, 2, Kit.s(Blocks.STAINED_GLASS_PANE.pick(DyeColor.LIGHT_GRAY)));
            }
            for (int z : new int[] {-4, -2, 2, 4}) {
                this.b.bed(8, 0, z, Blocks.BED.pick(DyeColor.GRAY), Direction.EAST);
                Kit.candles(this.b, 7, 0, z, Blocks.CANDLE, 1, true);
            }
            Kit.chest(this.b, 9, 0, 0, Direction.WEST, Kit.loot("island_monastery_cellar"));
            this.b.hangingLantern(8, 5, 0, ShadowBlocks.MOON_LANTERN.get());
        }

        /** Das Refektorium im Westen: die lange Tafel, Bänke, die Küche mit Herd und Kamin. */
        private void refectory() {
            int x0 = -10, x1 = -6, z0 = -5, z1 = 5;
            this.house(x0, z0, x1, z1, 5, Kit.s(ShadowBlocks.SHADOW_PLANKS.base().get()));
            this.b.gableAlongZ(x0, x1, z0, z1, 5, Blocks.DEEPSLATE_TILE_STAIRS, Kit.s(Blocks.DEEPSLATE_TILES), Kit.s(Blocks.DEEPSLATE_TILE_SLAB),
                    this.bricks(-8, 6, 0));
            this.b.door(x1, 0, 0, this.shadow.door(), Direction.WEST);
            for (int z = -3; z <= 3; z += 3) {
                Kit.window(this.b, x0, 1, z, 2, Kit.s(Blocks.STAINED_GLASS_PANE.pick(DyeColor.LIGHT_GRAY)));
            }
            // die Tafel
            for (int z = -4; z <= 1; z++) {
                Kit.table(this.b, -8, 0, z, this.shadow);
                Kit.chair(this.b, -9, 0, z, this.shadow, Direction.EAST);
                if (z != 0) {
                    Kit.chair(this.b, -7, 0, z, this.shadow, Direction.WEST);     // vor der Tür bleibt frei
                }
            }
            // die Küche am Südende: Räucherofen, Herd, ein Kessel, der Kamin hinaus
            Kit.facing(this.b, -9, 0, 4, Blocks.SMOKER, Direction.NORTH);
            Kit.facing(this.b, -8, 0, 4, Blocks.FURNACE, Direction.NORTH);
            this.b.set(-7, 0, 4, Kit.s(Blocks.CAULDRON));
            Kit.barrel(this.b, -7, 0, 3, Direction.UP);     // neben dem Kessel (vor Räucherofen und Herd bleibt frei)
            for (int y = 0; y <= 10; y++) {
                this.b.set(-11, y, 4, this.bricks(-11, y, 4));
            }
            Kit.campfire(this.b, -11, 11, 4, Blocks.CAMPFIRE, true);
            this.b.hangingLantern(-8, 5, -1, ShadowBlocks.MOON_LANTERN.get());
        }

        /** Das Torhaus im Süden: die Durchfahrt, links die Vorratskammer, rechts die Schreibstube. */
        private void gatehouse() {
            int x0 = -10, x1 = 10, z0 = 6, z1 = 10;
            this.house(x0, z0, x1, z1, 5, this.polished());
            this.b.gableAlongX(x0, x1, z0, z1, 5, Blocks.DEEPSLATE_TILE_STAIRS, Kit.s(Blocks.DEEPSLATE_TILES), Kit.s(Blocks.DEEPSLATE_TILE_SLAB),
                    this.bricks(0, 6, 8));
            // die Durchfahrt: ein Gewölbe von Hof bis Steg
            for (int x = -1; x <= 1; x++) {
                for (int z = z0; z <= z1; z++) {
                    for (int y = 0; y <= 3; y++) {
                        this.b.set(x, y, z, Kit.s(Blocks.AIR));
                    }
                    this.b.set(x, -1, z, this.polished());
                }
            }
            for (int z = z0 + 1; z <= z1 - 1; z++) {
                this.b.set(-2, 0, z, this.bricks(-2, 0, z));
                this.b.set(2, 0, z, this.bricks(2, 0, z));
                for (int y = 1; y <= 3; y++) {
                    this.b.set(-2, y, z, this.bricks(-2, y, z));
                    this.b.set(2, y, z, this.bricks(2, y, z));
                }
            }
            for (int z = z0; z <= z1; z++) {
                this.b.set(-1, 3, z, VillageBuilder.stairs(ShadowBlocks.SHADOW_STONE_BRICKS.stairs().get(), Direction.WEST, Half.TOP));
                this.b.set(1, 3, z, VillageBuilder.stairs(ShadowBlocks.SHADOW_STONE_BRICKS.stairs().get(), Direction.EAST, Half.TOP));
            }
            this.b.set(0, 3, z1, this.lantern(true));
            for (int z = z0; z <= z1; z++) {
                this.b.set(0, 4, z, this.polished());
            }
            // links die Vorratskammer
            this.b.door(-2, 0, 8, this.shadow.door(), Direction.WEST);
            Kit.lootBarrel(this.b, -9, 0, 9, Kit.loot("island_monastery_cellar"));
            for (int[] c : new int[][] {{-9, 7}, {-8, 9}, {-7, 9}, {-9, 8}}) {
                Kit.barrel(this.b, c[0], 0, c[1], Direction.UP);
            }
            this.b.set(-8, 1, 9, Kit.s(Blocks.HAY_BLOCK));
            // rechts die Schreibstube: Pulte, Bücherregale, Kerzen
            this.b.door(2, 0, 8, this.shadow.door(), Direction.EAST);
            for (int x = 4; x <= 9; x++) {
                this.b.set(x, 0, 9, x % 2 == 0 ? Kit.s(Blocks.BOOKSHELF) : Kit.s(Blocks.CHISELED_BOOKSHELF));
                this.b.set(x, 1, 9, Kit.s(Blocks.BOOKSHELF));
            }
            Kit.facing(this.b, 5, 0, 7, Blocks.LECTERN, Direction.SOUTH);
            Kit.facing(this.b, 8, 0, 7, Blocks.LECTERN, Direction.SOUTH);
            Kit.candles(this.b, 6, 2, 9, Blocks.CANDLE, 3, true);
            Kit.lootBarrel(this.b, 9, 0, 7, Kit.loot("island_monastery_scriptorium"));
            this.b.hangingLantern(6, 4, 8, ShadowBlocks.MOON_LANTERN.get());
            for (int x : new int[] {-6, 6}) {
                Kit.window(this.b, x, 1, z1, 2, Kit.s(Blocks.STAINED_GLASS_PANE.pick(DyeColor.LIGHT_GRAY)));
            }
            // Laternen am Tor
            for (int x : new int[] {-2, 2}) {
                this.b.set(x, 0, z1 + 1, this.shadow.fence().defaultBlockState());
                this.b.set(x, 1, z1 + 1, this.lantern(false));
            }
        }

        /** Der Steg vom Tor hinaus aufs Wasser, auf Pfählen, am Ende eine Leiter hinab. */
        private void pier() {
            int start = 11;
            int end = 27;
            for (int z = start; z <= end; z++) {
                for (int x = -1; x <= 1; x++) {
                    this.b.set(x, -1, z, Kit.s(ShadowBlocks.SHADOW_PLANKS.base().get()));
                    for (int y = 0; y <= 4; y++) {
                        this.b.set(x, y, z, Kit.s(Blocks.AIR));
                    }
                }
                if (z % 4 == 0) {
                    for (int x : new int[] {-2, 2}) {
                        for (int y = -1; y >= -14; y--) {
                            if (y < -2 && VillageBuilder.isSolidGround(this.b.get(x, y, z)) && !this.b.get(x, y, z).is(ShadowBlocks.SHADOW_LOG.get())) {
                                break;
                            }
                            this.b.set(x, y, z, this.shadow.logY());
                        }
                        this.b.set(x, 0, z, this.shadow.fence().defaultBlockState());
                        this.b.set(x, 1, z, this.lantern(false));
                    }
                } else {
                    this.b.set(-2, 0, z, this.shadow.fence().defaultBlockState());
                    this.b.set(2, 0, z, this.shadow.fence().defaultBlockState());
                }
            }
            for (int y = -2; y >= -2 - RISE; y--) {
                this.b.set(0, y, end, this.shadow.logY());
            }
            this.b.ladder(0, -1 - RISE, -1, end + 1, Direction.SOUTH);
        }
    }
}
