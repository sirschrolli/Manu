package io.github.sirschrolli.kingdomsatwar.worldgen.site;

import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import java.util.Optional;
import java.util.function.BiPredicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * Der Alchemistenturm (seit 2.0): Im Sumpf oder im dunklen Wald steht ein runder Turm aus Bruch- und Ziegelstein, der sich
 * Stockwerk für Stockwerk ein wenig zur Seite neigt; Ranken klettern an ihm hinauf. Unten das Labor mit Braustand, Kesseln über
 * Feuer und Glut, Zauberkreis und Fässern voller Zutaten; darüber die Bibliothek; ganz oben die Stube der Alchemistin mit ihrem
 * Fernrohr und ihrer Truhe. Draußen ein Kräutergarten. Sie selbst ist noch da.
 *
 * <p>Seit 1.0 Beta 18 ist das Dach ein Hexenhut mit breiter Krempe und umgeknickter Spitze, an der eine Laterne baumelt; das oberste Stockwerk ist
 * Fachwerk, über der Tür hängt ein Erker mit bunten Scheiben, an der Rückseite lehnt der Schlot, und der Garten liegt unter Glas.
 *
 * <p>Eigene Koordinaten: Mitte des Turmfußes bei (0, 0, 0), y = 0 ist der Fußboden; vorn (+z) die Tür. Jedes Stockwerk
 * (sechs Blöcke) steht einen Block weiter in +x.
 */
final class AlchemistTower {
    /** Halbmesser außen und innen. */
    static final double OUT = 4.6, IN = 3.5;
    /** Gehhöhen der drei Stockwerke. */
    static final int[] LEVELS = {0, 6, 12};
    static final int ROOF = 18;
    static final BlockPos HOARD = new BlockPos(2 + 1, 12, -2);

    private AlchemistTower() {}

    static void register() {
        Wonders.add(new Wonders.Wonder(SiteKind.ALCHEMIST_TOWER, "alchemistenturm", "Alchemist's Tower", "Alchemistenturm", 3,
                Wonders.Ground.LAND, false, AlchemistTower::plan, AlchemistTower::build, origin -> piece(origin, Rotation.NONE, 0xA1C3L),
                new double[][] {Wonders.view(-14, 10, 16, 1, 10, 0), Wonders.view(15, 18, -8, 2, 14, 0), Wonders.view(-2, 1.6, 2, 0, 1, -3),
                        Wonders.view(2, 7.6, 2, -1, 7, -2), Wonders.view(1, 13.6, 2.5, 4, 13, -2)}));
    }

    static Optional<Structure.GenerationStub> plan(Structure.GenerationContext context, SiteTerrain terrain, long seed) {
        BlockPos origin = Kit.land(context, terrain, 9, 4);
        return origin == null ? Optional.empty() : Kit.stub(piece(origin, Kit.rotation(seed), seed));
    }

    static SitePiece piece(BlockPos origin, Rotation rotation, long seed) {
        return new SitePiece(SiteKind.ALCHEMIST_TOWER, 0, origin, rotation, seed, new int[0],
                SitePiece.box(origin, rotation, -16, -8, -16, 16, ROOF + 14, 16));
    }

    static void build(VillageBuilder b, SitePiece piece) {
        new Tower(b).build();
    }

    /** Die Neigung: ab welchem Versatz in x die Mauer in Höhe y steht. */
    static int lean(int y) {
        return Math.max(0, y) / 6;
    }

    private static final class Tower {
        private final VillageBuilder b;
        private final Kit.Wood dark = Kit.darkOak();

        Tower(VillageBuilder b) {
            this.b = b;
        }

        void build() {
            Kit.pad(this.b, 9.5, Kit.s(Blocks.GRASS_BLOCK), Kit.s(Blocks.DIRT), 24);
            this.plinth();
            this.walls();
            this.floors();
            this.stairs();
            this.roof();
            this.lab();
            this.cellar();
            this.library();
            this.study();
            this.garden();
            this.vines();
            this.yard();
            Kit.mob(this.b, ModEntities.WITCH.get(), 1, 0, 1, Direction.SOUTH);
        }

        private final Zier.Stoff unten = Zier.altstein(139, 7);
        private final Zier.Stoff mitte = Zier.mischung(141, Blocks.STONE_BRICKS, Zier.teil(Blocks.BRICKS, 0.3f), Zier.teil(Blocks.CRACKED_STONE_BRICKS, 0.12f),
                Zier.teil(Blocks.ANDESITE, 0.12f));
        private final Zier.Stoff putz = Zier.mischung(143, ModBlocks.WHITE_PLASTER.base().get(), Zier.teil(ModBlocks.CLAY_PLASTER.base().get(), 0.24f));

        /** Die Mauer an der Stelle (dx, dz) um die Mitte: unten alter Stein, in der Mitte mit Ziegeln geflickt, oben (seit 1.0 Beta 18) Fachwerk. */
        private BlockState stone(int dx, int x, int y, int z) {
            if (y % 6 == 5) {
                return Kit.s(Blocks.DEEPSLATE_BRICKS);
            }
            if (y < 6) {
                return this.unten.at(this.b, x, y, z);
            }
            if (y < 12) {
                return this.mitte.at(this.b, x, y, z);
            }
            double achtel = Math.atan2(z, dx) / (Math.PI / 4.0);
            if (y == 12 || y == 16) {
                return this.dark.log(Math.abs(z) > Math.abs(dx) ? Direction.Axis.X : Direction.Axis.Z);
            }
            return Math.abs(achtel - Math.round(achtel)) > 0.36 ? this.dark.logY() : this.putz.at(this.b, x, y, z);
        }

        /** Der Sockel: ein Kranz aus Bruchstein, der den schiefen Turm trägt. */
        private void plinth() {
            for (int x = -6; x <= 7; x++) {
                for (int z = -6; z <= 6; z++) {
                    double d = Math.sqrt((x - 0.4) * (x - 0.4) + z * z);
                    if (d <= 5.6) {
                        Kit.column(this.b, x, z, d > 4.6 ? Kit.s(Blocks.MOSSY_COBBLESTONE) : Kit.s(Blocks.COBBLESTONE), Kit.s(Blocks.COBBLESTONE), 0);
                    }
                }
            }
        }

        /** Die runde Mauer, Stockwerk für Stockwerk versetzt; Fenster, manche zerbrochen; die Tür. */
        private void walls() {
            for (int y = 0; y < ROOF; y++) {
                int cx = lean(y);
                for (int dx = -5; dx <= 5; dx++) {
                    for (int dz = -5; dz <= 5; dz++) {
                        double d = Math.sqrt(dx * dx + dz * dz);
                        if (d <= OUT && d > IN) {
                            this.b.set(cx + dx, y, dz, this.stone(dx, cx + dx, y, dz));
                        } else if (d <= IN) {
                            this.b.set(cx + dx, y, dz, Kit.s(Blocks.AIR));
                        } else if (y % 6 == 5 && d <= OUT + 1.0) {
                            // Kragsteine unter jedem Stockwerk (das nächste steht einen Block weiter in +x)
                            this.b.set(cx + dx, y, dz, VillageBuilder.ringStair(Blocks.DEEPSLATE_BRICK_STAIRS, Half.TOP, dx, dz, OUT + 1.0));
                        }
                    }
                }
            }
            this.b.door(0, 0, 4, Blocks.DARK_OAK_DOOR, Direction.NORTH);
            this.b.set(0, 2, 4, VillageBuilder.stairs(Blocks.STONE_BRICK_STAIRS, Direction.NORTH, Half.TOP));
            for (int level : LEVELS) {
                int cx = lean(level);
                int y = level + 2;
                for (int[] w : new int[][] {{4, 0}, {-4, 0}, {0, -4}}) {
                    BlockState pane = this.b.chance(cx + w[0], y, w[1], 0.35f) ? Kit.s(Blocks.AIR) : Kit.s(Blocks.GLASS_PANE);
                    this.b.set(cx + w[0], y, w[1], pane);
                    this.b.set(cx + w[0], y + 1, w[1], Kit.s(Blocks.GLASS_PANE));
                    Direction aus = w[0] > 0 ? Direction.EAST : w[0] < 0 ? Direction.WEST : Direction.NORTH;
                    Direction entlang = w[0] != 0 ? Direction.SOUTH : Direction.EAST;
                    Zier.laeden(this.b, cx + w[0], y, w[1], 2, aus, entlang, 1, Blocks.DARK_OAK_TRAPDOOR);
                }
            }
            this.bay();
            // der Schlot des Labors an der Rückseite: Er lehnt sich mit dem Turm und raucht über der Hutkrempe
            for (int y = -1; y <= ROOF + 3; y++) {
                int cx = lean(Math.min(y, ROOF));
                for (int dx = -1; dx <= (y < 3 ? 1 : 0); dx++) {
                    this.b.set(cx + dx - 2, y, -5, this.mitte.at(this.b, cx + dx - 2, y, -5));
                }
                if (y < 4) {
                    this.b.set(cx - 2, y, -6, this.unten.at(this.b, cx - 2, y, -6));
                }
            }
            for (int x = -3; x <= -1; x++) {
                Zier.fuss(this.b, x, -2, -5, 8, this.unten);
            }
            Zier.fuss(this.b, -2, -2, -6, 8, this.unten);
            this.b.set(-2, 4, -6, VillageBuilder.stairs(Blocks.STONE_BRICK_STAIRS, Direction.SOUTH, Half.BOTTOM));
            Kit.campfire(this.b, lean(ROOF) - 3, ROOF + 4, -5, Blocks.CAMPFIRE, true);
            this.b.set(lean(ROOF) - 2, ROOF + 4, -5, Kit.s(Blocks.STONE_BRICK_SLAB));
        }

        /** Der Erker der Bibliothek über der Tür: ein hölzerner Kasten auf Bügen, bunte Scheiben, ein kleines Schieferdach. */
        private void bay() {
            int cx = lean(6);
            BlockState[] glas = {Kit.s(Blocks.STAINED_GLASS_PANE.pick(DyeColor.PURPLE)), Kit.s(Blocks.STAINED_GLASS_PANE.pick(DyeColor.MAGENTA)),
                    Kit.s(Blocks.STAINED_GLASS_PANE.pick(DyeColor.LIME))};
            for (int x = cx - 1; x <= cx + 1; x++) {
                this.b.set(x, 5, 5, this.dark.log(Direction.Axis.Z));
                this.b.set(x, 6, 5, Kit.s(this.dark.planks()));
                this.b.set(x, 5, 6, VillageBuilder.stairs(this.dark.stairs(), Direction.NORTH, Half.TOP));
                this.b.set(x, 6, 6, Kit.s(this.dark.planks()));
                for (int y = 7; y <= 8; y++) {
                    this.b.set(x, y, 5, x == cx ? Kit.s(Blocks.AIR) : glas[2]);
                    this.b.set(x, y, 6, x == cx ? glas[y == 7 ? 0 : 1] : this.dark.logY());
                }
                this.b.set(x, 9, 5, Kit.s(this.dark.planks()));
                this.b.set(x, 9, 6, Kit.s(this.dark.planks()));
                this.b.set(x, 9, 7, VillageBuilder.stairs(ModBlocks.DARK_SLATE_SHINGLES.stairs().get(), Direction.NORTH, Half.BOTTOM));
                this.b.set(x, 10, 6, VillageBuilder.stairs(ModBlocks.DARK_SLATE_SHINGLES.stairs().get(), Direction.NORTH, Half.BOTTOM));
                this.b.set(x, 10, 5, Kit.s(ModBlocks.DARK_SLATE_SHINGLES.base().get()));
            }
            this.b.set(cx, 7, 5, Blocks.LANTERN.defaultBlockState().setValue(net.minecraft.world.level.block.LanternBlock.HANGING, false));
            for (int s = -1; s <= 1; s += 2) {
                for (int z = 5; z <= 6; z++) {
                    this.b.set(cx + 2 * s, 9, z, VillageBuilder.stairs(ModBlocks.DARK_SLATE_SHINGLES.stairs().get(), s < 0 ? Direction.EAST : Direction.WEST, Half.BOTTOM));
                }
            }
        }

        /** Die Böden zwischen den Stockwerken (decken beide versetzten Grundrisse), mit Öffnung für die Treppe. */
        private void floors() {
            for (int level : LEVELS) {
                int y = level - 1;
                for (int cx : new int[] {lean(level - 1), lean(level)}) {
                    for (int dx = -4; dx <= 4; dx++) {
                        for (int dz = -4; dz <= 4; dz++) {
                            if (dx * dx + dz * dz <= IN * IN + 0.5) {
                                this.b.set(cx + dx, y, dz, level == 0 ? Kit.s(Blocks.STONE_BRICKS) : Kit.s(Blocks.DARK_OAK_PLANKS));
                            }
                        }
                    }
                }
            }
        }

        /**
         * Gerade Treppen an der Nordseite (z = -1) von Stockwerk zu Stockwerk; darüber eine Öffnung im Boden. Sie beginnen an
         * der Westwand: Die unterste Stufe ist nach Süden gedreht, dort betritt man sie vom Raum aus (geradeaus stünde man vor
         * der Mauer).
         */
        private void stairs() {
            for (int level : new int[] {0, 6}) {
                int cx = lean(level);
                for (int k = 0; k < 6; k++) {
                    int x = cx - 3 + k;
                    int y = level + k;
                    this.b.set(x, y, -1, VillageBuilder.stairs(this.dark.stairs(), k == 0 ? Direction.NORTH : Direction.EAST, Half.BOTTOM));
                    if (k >= 1 && k <= 4) {
                        this.b.set(x, level + 5, -1, Kit.s(Blocks.AIR));
                    }
                }
                // ein Geländer an der Öffnung oben
                for (int k = 1; k <= 3; k++) {
                    this.b.set(cx - 3 + k, level + 6, -2, this.dark.fence());
                }
            }
        }

        /**
         * Das Kegeldach: seit 1.0 Beta 12 ein steiler Hexenhut aus Schieferschindeln (vorher ein Kegel aus Klötzen, zur Hälfte
         * fort); an einer Stelle ist er eingebrochen, dort liegen die Sparren frei.
         */
        private void roof() {
            int cx = lean(ROOF);
            int peak = this.b.cone(cx, 0, ROOF, 5.5, Kit.s(ModBlocks.DARK_SLATE_SHINGLES.base().get()), ModBlocks.DARK_SLATE_SHINGLES.stairs().get());
            // das Loch: oben an der Ostseite, die Sparren darüber
            for (int y = ROOF + 2; y <= ROOF + 5; y++) {
                for (int dx = 2; dx <= 4; dx++) {
                    for (int dz = -2; dz <= -1; dz++) {
                        if (Math.sqrt(dx * dx + dz * dz) <= 5.5 - (y - ROOF) / 2.0 + 0.3) {
                            this.b.set(cx + dx, y, dz, Kit.s(Blocks.AIR));
                        }
                    }
                }
            }
            for (int i = 0; i <= 3; i++) {
                this.b.set(cx + 4 - i, ROOF + 2 + i, -1, this.dark.log(Direction.Axis.X));
            }
            this.b.set(cx + 3, ROOF + 3, -2, this.dark.fence());
            // seit 1.0 Beta 18 ein richtiger Hexenhut: eine breite Krempe, und die Spitze ist umgeknickt – an ihr baumelt eine Laterne
            Zier.Stoff schiefer = Zier.rein(ModBlocks.DARK_SLATE_SHINGLES.base().get());
            for (int dx = -8; dx <= 8; dx++) {
                for (int dz = -8; dz <= 8; dz++) {
                    double d = Math.sqrt(dx * dx + dz * dz);
                    if (d > 5.5 && d <= 7.4 && this.b.get(cx + dx, ROOF, dz).isAir()) {
                        this.b.set(cx + dx, ROOF, dz, VillageBuilder.slab(ModBlocks.DARK_SLATE_SHINGLES.slab().get(), d > 6.5 ? SlabType.BOTTOM : SlabType.TOP));
                    }
                }
            }
            Zier.ast(this.b, cx, peak - 2, 0, cx - 1.6, peak + 2.2, 0.6, 1.2, 0.8, schiefer);
            Zier.ast(this.b, cx - 1.6, peak + 2.2, 0.6, cx - 4.2, peak + 3.0, 1.2, 0.8, 0.5, schiefer);
            this.b.set(cx - 4, peak + 2, 1, Blocks.IRON_CHAIN.defaultBlockState());
            this.b.set(cx - 4, peak + 1, 1, Blocks.SOUL_LANTERN.defaultBlockState().setValue(net.minecraft.world.level.block.LanternBlock.HANGING, true));
            // der Boden unter dem Dach
            for (int dx = -4; dx <= 4; dx++) {
                for (int dz = -4; dz <= 4; dz++) {
                    if (dx * dx + dz * dz <= IN * IN + 0.5 && !(dx > 1 && dz < 0 && this.b.chance(cx + dx, ROOF - 1, dz, 0.5f))) {
                        this.b.set(cx + dx, ROOF - 1, dz, Kit.s(Blocks.DARK_OAK_PLANKS));
                    }
                }
            }
        }

        /** Das Labor: Braustände, Kessel über Feuer und Glut, ein Zauberkreis im Boden, Fässer mit Zutaten. */
        private void lab() {
            // ein Brautisch an der Wand (daneben, bei z = 0, betritt man die Treppe), ein zweiter Braustand auf einem Fass
            this.b.set(-3, 0, 1, VillageBuilder.stairs(Blocks.POLISHED_ANDESITE_STAIRS, Direction.EAST, Half.TOP));
            this.b.set(-3, 1, 1, Kit.s(Blocks.BREWING_STAND));
            this.b.set(-1, 1, 3, Kit.s(Blocks.BREWING_STAND));
            Kit.candles(this.b, -2, 0, -2, Blocks.DYED_CANDLE.pick(DyeColor.PURPLE), 3, true);
            this.b.set(2, 0, 2, Kit.s(Blocks.CAMPFIRE));
            this.b.set(2, 1, 2, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 2));
            this.b.set(3, 0, 1, Kit.s(Blocks.LAVA_CAULDRON));
            Kit.barrel(this.b, -1, 0, 3, Direction.UP);
            Kit.lootBarrel(this.b, -2, 0, 2, Kit.loot("alchemist_tower"));
            this.b.set(3, 0, -1, Kit.s(Blocks.CRAFTING_TABLE));
            // der Zauberkreis in der Mitte des Bodens: ein voller Ring aus acht Steinen (die fünf Steine von früher sahen wie ein Kreuz aus)
            for (int x = -1; x <= 1; x++) {
                for (int z = -1; z <= 1; z++) {
                    this.b.set(x, -1, z, x == 0 && z == 0 ? Kit.s(Blocks.AMETHYST_BLOCK) : Kit.s(Blocks.CHISELED_STONE_BRICKS));
                }
            }
            this.b.set(1, 0, -1, Kit.s(Blocks.SMALL_AMETHYST_BUD));
            this.b.set(-1, 0, 1, Kit.s(Blocks.POTTED_RED_MUSHROOM));
            this.b.hangingLantern(0, 4, 0, Blocks.SOUL_LANTERN);
        }

        /**
         * Das geheime Labor (seit 3.2.3): An der Nordwand des Labors steht ein kleines Regal; eines seiner Bücher ist locker. Zieht man
         * daran, gleiten zwei Platten des Bodens fort, und aus der Westwand des Schachts darunter fahren Stufe für Stufe die Treppe
         * hinab – unter der Turmmauer hindurch in ein Gewölbe aus Tiefenschiefer: Braustand, Kessel, Regale, Spinnweben und die Truhe
         * der Alchemistin.
         */
        private void cellar() {
            // das Regal mit dem lockeren Buch
            this.b.set(-1, 0, -3, Kit.s(Blocks.BOOKSHELF));
            this.b.set(0, 0, -3, Kit.s(Blocks.BOOKSHELF));
            this.b.set(0, 1, -3, Blocks.CHISELED_BOOKSHELF.defaultBlockState()
                    .setValue(net.minecraft.world.level.block.ChiseledBookShelfBlock.FACING, Direction.SOUTH));
            this.b.set(-1, 1, -3, io.github.sirschrolli.kingdomsatwar.registry.Secrets.LOOSE_BOOK.get().defaultBlockState()
                    .setValue(io.github.sirschrolli.kingdomsatwar.block.secret.LooseBookBlock.FACING, Direction.SOUTH));
            Kit.candles(this.b, 0, 2, -3, Blocks.CANDLE, 1, true);
            // das Gewölbe: innen x −1–3, z −10 – −7, y −5 – −3; Boden, Wände und Decke aus Tiefenschiefer
            for (int x = -2; x <= 4; x++) {
                for (int z = -11; z <= -6; z++) {
                    boolean wall = x == -2 || x == 4 || z == -11 || z == -6;
                    this.b.set(x, -6, z, Kit.s(Blocks.POLISHED_DEEPSLATE));
                    this.b.set(x, -2, z, Kit.s(Blocks.DEEPSLATE_TILES));
                    for (int y = -5; y <= -3; y++) {
                        this.b.set(x, y, z, wall ? Kit.s(y == -5 ? Blocks.DEEPSLATE_BRICKS : Blocks.CRACKED_DEEPSLATE_BRICKS) : Kit.s(Blocks.AIR));
                    }
                }
            }
            // die Bodenplatten über dem Schacht
            this.b.set(1, -1, -2, Kit.s(io.github.sirschrolli.kingdomsatwar.registry.Secrets.SECRET_STONE_BRICKS.get()));
            this.b.set(1, -1, -3, Kit.s(io.github.sirschrolli.kingdomsatwar.registry.Secrets.SECRET_STONE_BRICKS.get()));
            // der Schacht: je Stufe eine Säule Luft (die Stufe und darüber Platz für den Kopf), links die Stufensteine, rechts Mauer,
            // darunter ein Tragstein; die Decke ist der Boden des Turms bzw. das Erdreich davor (dort bleibt die Wiese, wie sie ist).
            // Seit 1.0 Beta 11 beginnt die Treppe gleich unter der ersten Platte (vorher einen Block weiter nördlich hinter einem Absatz):
            // So ist man schon tief genug, wenn man unter der Turmmauer hindurchgeht – vorher stieß man sich dort den Kopf und kam nicht
            // weiter (die Begehbarkeitsprüfung der Bauwerke hat es gefunden). Vor jeder Stufe ist Platz bis über den Kopf dessen, der
            // auf der Stufe davor steht.
            BlockState stepStone = io.github.sirschrolli.kingdomsatwar.registry.Secrets.STEP_STONE.get().defaultBlockState()
                    .setValue(io.github.sirschrolli.kingdomsatwar.block.secret.StepStoneBlock.FACING, Direction.EAST);
            for (int i = 0; i < 4; i++) {
                int y = -2 - i;
                int z = -2 - i;
                int top = i <= 1 ? -2 : y + 3;
                for (int h = y; h <= top; h++) {
                    this.b.set(1, h, z, Kit.s(Blocks.AIR));
                    this.b.set(0, h, z, h == y ? stepStone : Kit.s(Blocks.STONE_BRICKS));
                    this.b.set(2, h, z, Kit.s(Blocks.STONE_BRICKS));
                }
                this.b.set(1, y - 1, z, Kit.s(Blocks.STONE_BRICKS));
            }
            // der Durchgang in der Südwand des Gewölbes
            for (int h = -5; h <= -3; h++) {
                this.b.set(1, h, -6, Kit.s(Blocks.AIR));
            }
            // die Einrichtung
            Kit.chest(this.b, 3, -5, -10, Direction.WEST, io.github.sirschrolli.kingdomsatwar.loot.ModLootTables.SECRET_CACHE);
            this.b.set(3, -5, -9, Kit.s(Blocks.BARREL));
            Kit.candles(this.b, 3, -4, -9, Blocks.DYED_CANDLE.pick(DyeColor.PURPLE), 2, true);
            this.b.set(-1, -5, -10, Kit.s(Blocks.BREWING_STAND));
            this.b.set(0, -5, -10, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
            for (int y = -5; y <= -4; y++) {
                this.b.set(-1, y, -8, Kit.s(Blocks.BOOKSHELF));
                this.b.set(-1, y, -7, y == -4 ? Blocks.CHISELED_BOOKSHELF.defaultBlockState()
                        .setValue(net.minecraft.world.level.block.ChiseledBookShelfBlock.FACING, Direction.EAST) : Kit.s(Blocks.BOOKSHELF));
            }
            this.b.set(-1, -3, -10, Kit.s(Blocks.COBWEB));
            this.b.set(3, -3, -7, Kit.s(Blocks.COBWEB));
            this.b.hangingLantern(1, -3, -9, Blocks.SOUL_LANTERN);
        }

        /** Die Bibliothek: Regale ringsum, ein Lesepult, Kerzen. */
        private void library() {
            int cx = lean(6);
            for (int dx = -3; dx <= 3; dx++) {
                for (int dz = -3; dz <= 3; dz++) {
                    double d = Math.sqrt(dx * dx + dz * dz);
                    // (nicht neben der untersten Stufe der Treppe nach oben: dort betritt man sie)
                    if (d > 2.6 && d <= IN && dz >= 0 && !(dx == -3 && dz == 0)) {
                        for (int y = 6; y <= 8; y++) {
                            if (this.b.get(cx + dx, y, dz).isAir()) {
                                this.b.set(cx + dx, y, dz, Kit.s(y == 7 && (dx + dz) % 3 == 0 ? Blocks.CHISELED_BOOKSHELF : Blocks.BOOKSHELF));
                            }
                        }
                    }
                }
            }
            this.b.set(cx, 6, 0, Kit.s(Blocks.LECTERN));
            Kit.chair(this.b, cx, 6, 1, this.dark, Direction.NORTH);
            Kit.candles(this.b, cx + 1, 6, 0, Blocks.CANDLE, 2, true);
            this.b.hangingLantern(cx, 10, 0, Blocks.LANTERN);
        }

        /** Die Stube oben: Bett, Schreibtisch mit Sternkarten, das Fernrohr am Fenster, die Truhe. */
        private void study() {
            int cx = lean(12);
            this.b.bed(cx - 2, 12, 1, Blocks.BED.pick(DyeColor.PURPLE), Direction.EAST);
            this.b.set(cx + 2, 12, 1, Kit.s(Blocks.CARTOGRAPHY_TABLE));
            Kit.chair(this.b, cx + 1, 12, 1, this.dark, Direction.EAST);
            Kit.chest(this.b, HOARD.getX(), HOARD.getY(), HOARD.getZ(), Direction.WEST, Kit.loot("alchemist_hoard"));
            // das Fernrohr: drei Beine, ein Rohr aus Kupfer
            this.b.set(cx + 2, 12, -1, this.dark.fence());
            this.b.set(cx + 2, 13, -1, Kit.s(Blocks.LIGHTNING_ROD.waxed().exposed()));
            this.b.set(cx - 1, 12, -2, Kit.s(Blocks.POTTED_FERN));
        }

        /**
         * Der Kräutergarten im Osten: Pilze auf Podsol, Beeren, Netherwarzen auf Seelensand. Seit 1.0 Beta 18 steht ein gläsernes Gewächshaus
         * darüber (vorher nur ein Zaun): Mauersockel, Rahmen aus Schwarzeiche, ein Satteldach aus Glas, eine Scheibe fehlt.
         */
        private void garden() {
            int x0 = 6;
            int x1 = 11;
            int z0 = -2;
            int z1 = 6;
            for (int z = z0; z <= z1; z++) {
                for (int i = 0; i <= 2; i++) {
                    boolean rahmen = z == z0 || z == z1 || z == 2;
                    BlockState dach = rahmen ? this.dark.log(Direction.Axis.X) : this.b.chance(x0 + i, 46, z, 0.08f) ? Kit.s(Blocks.AIR)
                            : Kit.s(this.b.chance(x0 + i, 47, z, 0.2f) ? Blocks.STAINED_GLASS.pick(DyeColor.LIME) : Blocks.GLASS);
                    this.b.set(x0 + i, 3 + i, z, dach);
                    this.b.set(x1 - i, 3 + i, z, dach);
                }
                this.b.set(x0 + 2, 6, z, this.dark.slab(SlabType.BOTTOM));
                this.b.set(x1 - 2, 6, z, this.dark.slab(SlabType.BOTTOM));
            }
            for (int x = x0; x <= x1; x++) {
                for (int z = z0; z <= z1; z++) {
                    boolean edge = x == x0 || x == x1 || z == z0 || z == z1;
                    if (edge) {
                        boolean pfosten = (x == x0 || x == x1) && (z == z0 || z == z1 || z == 2);
                        Zier.fuss(this.b, x, -1, z, 6, this.unten);
                        if (x == x0 && Math.abs(z - 2) <= 0) {
                            // die Tür zum Turm hin: offen, darüber der Rahmen
                            this.b.set(x, 2, z, this.dark.log(Direction.Axis.Z));
                            continue;
                        }
                        this.b.set(x, 0, z, pfosten ? this.dark.logY() : this.unten.at(this.b, x, 0, z));
                        for (int y = 1; y <= 2; y++) {
                            this.b.set(x, y, z, pfosten ? this.dark.logY() : Kit.s(Blocks.GLASS_PANE));
                        }
                        if (z == z0 || z == z1) {
                            // die gläsernen Giebel
                            for (int y = 3; y < 3 + Math.min(x - x0, x1 - x); y++) {
                                this.b.set(x, y, z, Kit.s(Blocks.GLASS_PANE));
                            }
                        }
                        continue;
                    }
                    int kind = Math.floorMod(x + z * 2, 4);
                    switch (kind) {
                        case 0 -> {
                            this.b.set(x, -1, z, Kit.s(Blocks.PODZOL));
                            this.b.set(x, 0, z, Kit.s(this.b.chance(x, 0, z, 0.5f) ? Blocks.RED_MUSHROOM : Blocks.BROWN_MUSHROOM));
                        }
                        case 1 -> {
                            this.b.set(x, -1, z, Kit.s(Blocks.SOUL_SAND));
                            this.b.set(x, 0, z, Blocks.NETHER_WART.defaultBlockState().setValue(net.minecraft.world.level.block.NetherWartBlock.AGE, 3));
                        }
                        case 2 -> this.b.set(x, 0, z, Blocks.SWEET_BERRY_BUSH.defaultBlockState()
                                .setValue(net.minecraft.world.level.block.SweetBerryBushBlock.AGE, 2));
                        default -> this.b.set(x, -1, z, Kit.s(Blocks.COARSE_DIRT));
                    }
                }
            }
        }

        /** Ranken an der Mauer, unten dicht, nach oben dünner. */
        private void vines() {
            Zier.efeu(this.b, -6, 1, -6, 8, 4, 6, 0.3f, 145);
            Zier.efeu(this.b, -6, 6, -6, 8, 10, 6, 0.16f, 145);
        }

        /** Vor dem Turm (seit 1.0 Beta 18): der gepflasterte Weg, der große Kessel über dem Feuer, Laternen, Kürbisse, ein kahler Baum, Pilze im Gras. */
        private void yard() {
            BiPredicate<Integer, Integer> frei = (x, z) -> Math.abs(x) <= 1 && z > 0 || x >= 5 && x <= 12 && z >= -3 && z <= 7;
            Zier.weg(this.b, 2.4, Zier.steinweg(), 0, 5, 0, 9, 1, 15);
            Zier.weg(this.b, 1.6, Zier.steinweg(), 1, 8, 5, 5, 5, 2);
            Kit.campfire(this.b, -6, 0, 5, Blocks.SOUL_CAMPFIRE, true);
            Lager.kochstelle(this.b, -6, 0, 5, Direction.EAST, this.dark, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
            Zier.laternenpfahl(this.b, -3, 9, this.dark, Direction.EAST, Blocks.SOUL_LANTERN);
            Zier.laternenpfahl(this.b, 3, 12, this.dark, Direction.WEST, Blocks.SOUL_LANTERN);
            Zier.totbaum(this.b, -11, 0, -3, 7, Zier.rein(Blocks.DARK_OAK_WOOD), 147);
            Zier.findling(this.b, 7, -9, 1.9, 1.8, Zier.bruchstein(149));
            this.b.set(-3, 0, 6, Kit.s(Blocks.PUMPKIN));
            this.b.set(-4, 0, 7, Blocks.JACK_O_LANTERN.defaultBlockState().setValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING, Direction.SOUTH));
            this.b.set(3, 0, 6, Kit.s(Blocks.PUMPKIN));
            Zier.flecken(this.b, 6.5, 15.5, 0.36f, 151, frei, Zier.mischung(153, Blocks.PODZOL, Zier.teil(Blocks.MOSS_BLOCK, 0.4f)));
            Zier.kraut(this.b, 6.0, 15.5, 0.26f, 155, frei, Blocks.FERN, Blocks.SHORT_GRASS, Blocks.BROWN_MUSHROOM, Blocks.SHORT_GRASS, Blocks.RED_MUSHROOM);
        }
    }
}
