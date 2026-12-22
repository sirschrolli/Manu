package io.github.sirschrolli.kingdomsatwar.worldgen.site;

import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BellAttachType;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * Die Zerbrochene Brücke (seit 2.0): Über das Lavameer spannt sich eine gewaltige Bogenbrücke aus Netherziegeln – Pfeiler
 * mit Bögen dazwischen, Brüstungen mit Seelenlaternen, an ihrem einen Ende der Zollturm mit Durchgang, Zinnen und roten
 * Bannern, am anderen ein verfallenes Torhaus. In der Mitte aber ist sie eingestürzt: Die Fahrbahn bricht ausgefranst ab,
 * Trümmer ragen aus der Lava, und über der Lücke kreisen Glutgeister. Wer hinüber will, muss springen – oder bauen.
 *
 * <p>Seit 1.0 Beta 18 ist sie eine Kettenbrücke: Zu beiden Seiten der Lücke stehen hohe Pylone mit spitzen Hauben, von ihnen schwingen Ketten
 * mit mannshohen Gliedern zum Zollturm und zum Torhaus; an der Lücke hängen die gerissenen Enden herab. Über den Toren des Zollturms prangt
 * eine kupferne Münze, so groß wie ein Wagen, unter seinem Dach hängt die Glocke. Unten ist das Mauerwerk von der Lava verbrannt.
 *
 * <p>Eigene Koordinaten: y = 0 ist die Höhe über der Lava (die Lava steht bis y = -1); die Fahrbahn liegt auf y = 6 (man
 * geht auf y = 7) und läuft entlang z; der Zollturm steht im Süden (-z), das Torhaus im Norden (+z).
 */
final class BrokenBridge {
    static final int DECK = 6;
    static final int END = 21;
    static final int[] PIERS = {-15, -5, 5, 15};
    static final BlockPos CHEST = new BlockPos(0, 11, -24);

    private BrokenBridge() {}

    static void register() {
        Wonders.add(new Wonders.Wonder(SiteKind.BROKEN_BRIDGE, "zerbrochene_bruecke", "Broken Bridge", "Zerbrochene Brücke", 2, Wonders.Ground.LAVA,
                false, BrokenBridge::plan, BrokenBridge::build, origin -> piece(origin, Rotation.NONE, 0x8B1DL),
                new double[][] {Wonders.view(-34, 20, 4, 0, 8, -2), Wonders.view(0, DECK + 2.6, -17, 0, DECK + 3, 4), Wonders.view(20, 5, 8, 0, 6, -4),
                        Wonders.view(0, 12.6, -23, 0, 11.5, -26), Wonders.view(-14, 26, -44, 0, 10, -18), Wonders.view(11, 12, 36, 0, 8, 20)}));
    }

    static Optional<Structure.GenerationStub> plan(Structure.GenerationContext context, SiteTerrain terrain, long seed) {
        BlockPos origin = Kit.lavaSea(context, terrain, 18, 14);
        return origin == null ? Optional.empty() : Kit.stub(piece(origin, Kit.rotation(seed), seed));
    }

    static SitePiece piece(BlockPos origin, Rotation rotation, long seed) {
        return new SitePiece(SiteKind.BROKEN_BRIDGE, 0, origin, rotation, seed, new int[0], SitePiece.box(origin, rotation, -9, -26, -END - 17, 9, 31, END + 17));
    }

    static void build(VillageBuilder b, SitePiece piece) {
        new Bridge(b).build();
    }

    private static final class Bridge {
        private final VillageBuilder b;
        /** Netherziegel mit Rissen und Flecken aus Schwarzstein; unten, wo die Lava leckt, Basalt und Magma. */
        private final Zier.Stoff oben = Zier.mischung(401, Blocks.NETHER_BRICKS, Zier.teil(Blocks.CRACKED_NETHER_BRICKS, 0.2f), Zier.teil(Blocks.POLISHED_BLACKSTONE_BRICKS, 0.1f),
                Zier.teil(Blocks.BLACKSTONE, 0.05f));
        private final Zier.Stoff stein = Zier.verlauf(Zier.mischung(407, Blocks.BLACKSTONE, Zier.teil(Blocks.SMOOTH_BASALT, 0.25f), Zier.teil(Blocks.MAGMA_BLOCK, 0.16f)),
                this.oben, -1, 3);
        private final Zier.Stoff rot = Zier.mischung(403, Blocks.RED_NETHER_BRICKS, Zier.teil(Blocks.NETHER_BRICKS, 0.14f));
        /** Die Ketten: graues Eisen (als Stein, Eisenblöcke wären zu kostbar) mit Rostflecken. */
        private final Zier.Stoff kette = Zier.mischung(405, Blocks.POLISHED_ANDESITE, Zier.teil(Blocks.CUT_COPPER.waxed().exposed(), 0.3f), Zier.teil(Blocks.ANDESITE, 0.15f));

        Bridge(VillageBuilder b) {
            this.b = b;
        }

        void build() {
            this.piers();
            this.deck();
            this.breach();
            this.bays();
            this.pylons();
            this.tollTower();
            this.gatehouse();
            this.chains();
            this.landings();
            this.lights();
            this.dwellers();
        }

        private BlockState brick(int x, int y, int z) {
            return this.stein.at(this.b, x, y, z);
        }

        /** Ist (z) in der eingestürzten Mitte? Am Rand ausgefranst. */
        private boolean broken(int x, int y, int z) {
            int edge = 3 + (this.b.chance(x, y + 40, z, 0.5f) ? 1 : 0) + (y < DECK - 2 ? -1 : 0);
            return Math.abs(z) <= edge;
        }

        /** Die Pfeiler: vom Grund der Lava bis unter die Fahrbahn, mit Wellenbrechern an beiden Seiten. */
        private void piers() {
            for (int p : PIERS) {
                for (int x = -3; x <= 3; x++) {
                    for (int z = p - 1; z <= p + 1; z++) {
                        this.b.column(x, z, this.brick(x, -1, z), 0);
                        for (int y = -1; y < DECK; y++) {
                            this.b.set(x, y, z, y == 3 ? this.rot.at(this.b, x, y, z) : this.brick(x, y, z));
                        }
                    }
                }
                // Wellenbrecher: an beiden Längsseiten in zwei Stufen spitz zulaufend
                for (int side : new int[] {-1, 1}) {
                    Direction hin = side < 0 ? Direction.EAST : Direction.WEST;
                    for (int z = p - 1; z <= p + 1; z++) {
                        this.b.column(side * 4, z, this.brick(side * 4, -1, z), 0);
                        for (int y = -1; y <= 2; y++) {
                            this.b.set(side * 4, y, z, this.brick(side * 4, y, z));
                        }
                        this.b.set(side * 4, 3, z, VillageBuilder.stairs(Blocks.NETHER_BRICK_STAIRS, hin, Half.BOTTOM));
                    }
                    this.b.column(side * 5, p, this.brick(side * 5, -1, p), 0);
                    for (int y = -1; y <= 0; y++) {
                        this.b.set(side * 5, y, p, this.brick(side * 5, y, p));
                    }
                    this.b.set(side * 5, 1, p, VillageBuilder.stairs(Blocks.NETHER_BRICK_STAIRS, hin, Half.BOTTOM));
                }
            }
        }

        /** Die Fahrbahn mit ihren Bögen: zwischen den Pfeilern hängt der Bogen tief an den Pfeilern und steigt zur Mitte. */
        private void deck() {
            for (int z = -END; z <= END; z++) {
                int[] span = this.span(z);
                for (int x = -3; x <= 3; x++) {
                    int bottom = DECK;
                    if (span != null) {
                        double t = (z - span[0] + 0.5) / (span[1] - span[0] + 1);
                        double arch = 1.0 + 4.0 * Math.sqrt(Math.max(0.0, 1.0 - (2 * t - 1) * (2 * t - 1)));
                        bottom = (int) Math.round(arch);
                    }
                    for (int y = Math.min(bottom, DECK); y <= DECK; y++) {
                        if (!this.broken(x, y, z)) {
                            this.b.set(x, y, z, y == DECK && Math.abs(x) <= 1 ? this.rot.at(this.b, x, y, z) : this.brick(x, y, z));
                        }
                    }
                    for (int y = DECK + 1; y <= DECK + 4; y++) {
                        this.b.set(x, y, z, Kit.s(Blocks.AIR));
                    }
                    // die Unterseite des Bogens: wo er zum Nachbarn hin ansteigt, eine umgedrehte Stufe (sieht gerundet aus)
                    if (span != null && bottom < DECK && bottom > 1 && !this.broken(x, bottom, z)) {
                        int prev = this.bottomAt(z - 1);
                        int next = this.bottomAt(z + 1);
                        if (prev > bottom && next <= bottom) {
                            this.b.set(x, bottom, z, VillageBuilder.stairs(Blocks.NETHER_BRICK_STAIRS, Direction.SOUTH, Half.TOP));
                        } else if (next > bottom && prev <= bottom) {
                            this.b.set(x, bottom, z, VillageBuilder.stairs(Blocks.NETHER_BRICK_STAIRS, Direction.NORTH, Half.TOP));
                        }
                    }
                }
                // die Brüstung: Mauerstücke aus Netherziegeln, dazwischen Zaun; darunter ein vorgekragtes Gesims
                if (!this.broken(0, DECK, z)) {
                    for (int side : new int[] {-1, 1}) {
                        this.b.set(side * 3, DECK + 1, z, z % 4 == 0 ? Kit.s(Blocks.NETHER_BRICK_WALL) : Kit.s(Blocks.NETHER_BRICK_FENCE));
                        if (!this.b.chance(side, 409, z, 0.08f)) {
                            this.b.set(side * 4, DECK, z, VillageBuilder.stairs(Blocks.RED_NETHER_BRICK_STAIRS, side < 0 ? Direction.EAST : Direction.WEST, Half.TOP));
                        }
                    }
                }
            }
        }

        /** Die Unterkante der Brücke über z (an Pfeilern und Enden die Fahrbahn selbst). */
        private int bottomAt(int z) {
            int[] span = this.span(z);
            if (span == null) {
                return -1;
            }
            double t = (z - span[0] + 0.5) / (span[1] - span[0] + 1);
            return (int) Math.round(1.0 + 4.0 * Math.sqrt(Math.max(0.0, 1.0 - (2 * t - 1) * (2 * t - 1))));
        }

        /** Welcher Bogen über z liegt (Anfang und Ende), oder null, wenn dort ein Pfeiler steht. */
        private int[] span(int z) {
            int[] edges = {-END, PIERS[0] - 1, PIERS[0] + 1, PIERS[1] - 1, PIERS[1] + 1, PIERS[2] - 1, PIERS[2] + 1, PIERS[3] - 1, PIERS[3] + 1, END};
            for (int i = 0; i < edges.length; i += 2) {
                if (z > edges[i] && z < edges[i + 1]) {
                    return new int[] {edges[i] + 1, edges[i + 1] - 1};
                }
            }
            return null;
        }

        /** Die eingestürzte Mitte: ausgefranste Kanten, rissige Ziegel, Trümmer in der Lava, darin ein schräg abgestürztes Stück Fahrbahn. */
        private void breach() {
            for (int z = -6; z <= 6; z++) {
                for (int x = -3; x <= 3; x++) {
                    for (int y = 1; y <= DECK; y++) {
                        BlockState here = this.b.get(x, y, z);
                        if (!here.isAir() && this.b.chance(x, y + 70, z, 0.3f)) {
                            this.b.set(x, y, z, Kit.s(Blocks.CRACKED_NETHER_BRICKS));
                        }
                    }
                }
            }
            // Trümmer: Brocken ragen aus der Lava
            int[][] rubble = {{-2, -1}, {1, 1}, {3, -2}, {-1, 2}, {2, 0}, {-3, 1}, {0, -2}, {5, 1}, {-5, -2}, {6, -1}, {4, 3}};
            for (int i = 0; i < rubble.length; i++) {
                int x = rubble[i][0];
                int z = rubble[i][1];
                this.b.column(x, z, this.brick(x, -2, z), 0);
                this.b.set(x, -1, z, this.brick(x, -1, z));
                if (i % 2 == 0) {
                    this.b.set(x, 0, z, i % 4 == 0 ? Kit.s(Blocks.NETHER_BRICK_STAIRS) : Kit.s(Blocks.CRACKED_NETHER_BRICKS));
                }
            }
            // ein Stück Fahrbahn ist im Ganzen abgestürzt und steckt schräg in der Lava
            for (int i = 0; i <= 4; i++) {
                for (int z = -2; z <= 1; z++) {
                    int x = -8 + i;
                    int y = -1 + (int) Math.round(i * 0.8) + (z > 0 ? 1 : 0);
                    if (i == 4 && this.b.chance(x, 411, z, 0.5f)) {
                        continue;
                    }
                    this.b.set(x, y, z, z == 1 ? Kit.s(Blocks.NETHER_BRICK_WALL) : this.rot.at(this.b, x, y, z));
                    if (z < 1) {
                        this.b.set(x, y - 1, z, this.brick(x, y - 1, z));
                    }
                }
            }
        }

        /** Über den äußeren Pfeilern weitet sich die Brücke zu Austritten auf Kragsteinen: Bänke und Feuerschalen für müde Reisende. */
        private void bays() {
            for (int p : new int[] {PIERS[0], PIERS[3]}) {
                for (int side : new int[] {-1, 1}) {
                    Direction hin = side < 0 ? Direction.EAST : Direction.WEST;
                    for (int z = p - 2; z <= p + 2; z++) {
                        boolean ecke = Math.abs(z - p) == 2;
                        this.b.set(side * 4, DECK, z, this.brick(side * 4, DECK, z));
                        this.b.set(side * 4, DECK - 1, z, ecke ? VillageBuilder.stairs(Blocks.NETHER_BRICK_STAIRS, hin, Half.TOP) : this.brick(side * 4, DECK - 1, z));
                        this.b.set(side * 3, DECK + 1, z, ecke ? Kit.s(Blocks.NETHER_BRICK_WALL) : Kit.s(Blocks.AIR));
                        if (ecke) {
                            this.b.set(side * 4, DECK + 1, z, Kit.s(Blocks.NETHER_BRICK_WALL));
                        } else {
                            this.b.set(side * 4, DECK - 2, z, VillageBuilder.stairs(Blocks.NETHER_BRICK_STAIRS, hin, Half.TOP));
                            this.b.set(side * 5, DECK, z, this.rot.at(this.b, side * 5, DECK, z));
                            this.b.set(side * 5, DECK - 1, z, VillageBuilder.stairs(Blocks.NETHER_BRICK_STAIRS, hin, Half.TOP));
                            this.b.set(side * 5, DECK + 1, z, z == p ? this.rot.at(this.b, side * 5, DECK + 1, z) : Kit.s(Blocks.NETHER_BRICK_WALL));
                        }
                    }
                    if (side == (p < 0 ? 1 : -1)) {
                        Kit.campfire(this.b, side * 5, DECK + 2, p, Blocks.SOUL_CAMPFIRE, true);
                    } else {
                        this.b.set(side * 5, DECK + 2, p, Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false));
                        this.b.set(side * 4, DECK + 1, p, VillageBuilder.stairs(Blocks.NETHER_BRICK_STAIRS, side < 0 ? Direction.WEST : Direction.EAST, Half.BOTTOM));
                    }
                }
            }
        }

        /**
         * Die Pylone zu beiden Seiten der Lücke: je zwei Türme neben der Fahrbahn, oben durch einen Bogen verbunden. Der nordwestliche ist
         * in halber Höhe abgebrochen, mit ihm der Bogen.
         */
        private void pylons() {
            for (int p : new int[] {PIERS[1], PIERS[2]}) {
                for (int side : new int[] {-1, 1}) {
                    boolean stumpf = p > 0 && side < 0;
                    int cx = side * 4;
                    for (int x = cx - 1; x <= cx + 1; x++) {
                        for (int z = p - 1; z <= p + 1; z++) {
                            this.b.column(x, z, this.brick(x, -1, z), 0);
                            int hoch = stumpf ? 10 + (int) Math.round((x - cx) * 0.8 - (z - p) * 0.9 + this.b.noise(x, 413, z) * 1.6) : 15;
                            boolean kern = x == cx || z == p;
                            for (int y = -1; y <= hoch; y++) {
                                this.b.set(x, y, z, y == DECK || y == 12 ? this.rot.at(this.b, x, y, z) : !kern && y > DECK && y < 12
                                        ? Kit.s(Blocks.POLISHED_BLACKSTONE_BRICKS) : this.brick(x, y, z));
                            }
                        }
                    }
                    // eine Nische zur Fahrbahn, darin eine Seelenlaterne
                    this.b.set(side * 3, DECK + 3, p, VillageBuilder.stairs(Blocks.NETHER_BRICK_STAIRS, side < 0 ? Direction.WEST : Direction.EAST, Half.TOP));
                    this.b.set(side * 3, DECK + 2, p, Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false));
                    if (stumpf) {
                        continue;
                    }
                    Zier.ring(this.b, cx - 2, p - 2, cx + 2, p + 2, 15, Blocks.RED_NETHER_BRICK_STAIRS, Half.TOP, null);
                    int spitze = this.b.spire(cx - 2, p - 2, cx + 2, p + 2, 16, Kit.s(Blocks.RED_NETHER_BRICKS), Blocks.RED_NETHER_BRICK_STAIRS);
                    this.b.set(cx, spitze + 1, p, Kit.s(Blocks.NETHER_BRICK_FENCE));
                    // schmale Scharten, dahinter glüht es
                    for (int s : new int[] {-1, 1}) {
                        this.b.set(cx, 13, p + s, Kit.s(Blocks.STAINED_GLASS_PANE.pick(DyeColor.ORANGE)));
                        this.b.set(cx, 14, p + s, Kit.s(Blocks.STAINED_GLASS_PANE.pick(DyeColor.ORANGE)));
                    }
                    this.b.set(cx, 13, p, Kit.s(Blocks.SHROOMLIGHT));
                    this.b.set(cx, 14, p, Kit.s(Blocks.SHROOMLIGHT));
                }
                // der Bogen zwischen den Pylonen
                for (int x = -2; x <= 2; x++) {
                    boolean rest = p > 0 && x < 1 + (this.b.chance(x, 415, p, 0.5f) ? 1 : 0);
                    if (rest) {
                        continue;
                    }
                    this.b.set(x, 13, p, this.rot.at(this.b, x, 13, p));
                    this.b.set(x, 14, p, this.brick(x, 14, p));
                    this.b.set(x, 15, p, x % 2 == 0 ? Kit.s(Blocks.NETHER_BRICK_WALL) : VillageBuilder.slab(Blocks.NETHER_BRICK_SLAB, SlabType.BOTTOM));
                    if (Math.abs(x) == 2) {
                        this.b.set(x, 12, p, this.brick(x, 12, p));
                        this.b.set(x, 11, p, VillageBuilder.stairs(Blocks.NETHER_BRICK_STAIRS, x < 0 ? Direction.WEST : Direction.EAST, Half.TOP));
                    } else if (Math.abs(x) == 1) {
                        this.b.set(x, 12, p, VillageBuilder.stairs(Blocks.NETHER_BRICK_STAIRS, x < 0 ? Direction.WEST : Direction.EAST, Half.TOP));
                    } else {
                        this.b.set(x, 12, p, Kit.s(Blocks.CHISELED_NETHER_BRICKS));
                    }
                }
            }
        }

        /**
         * Der Zollturm am Südende: Durchgang auf Höhe der Fahrbahn, darüber die Zollstube mit der Truhe, dann ein vorgekragter Wehrgang und die
         * Glockenstube unter einem steilen Dach. Die Leiter führt bis hinauf.
         */
        private void tollTower() {
            int z0 = -END - 6;
            int z1 = -END;
            for (int x = -4; x <= 4; x++) {
                for (int z = z0; z <= z1; z++) {
                    boolean corner = Math.abs(x) == 4 && (z == z0 || z == z1);
                    this.b.column(x, z, this.brick(x, -1, z), 0);
                    for (int y = -1; y <= 16; y++) {
                        this.b.set(x, y, z, corner || y == DECK ? this.rot.at(this.b, x, y, z) : this.brick(x, y, z));
                    }
                }
            }
            // Strebepfeiler an den Längsseiten, die mittleren höher
            for (int side : new int[] {-1, 1}) {
                Direction aus = side < 0 ? Direction.WEST : Direction.EAST;
                for (int z = z0; z <= z1; z += 3) {
                    this.b.column(side * 5, z, this.brick(side * 5, -1, z), 0);
                    Zier.strebe(this.b, side * 4, z, aus, -1, z == -24 ? 12 : 9, this.stein, Blocks.NETHER_BRICK_STAIRS);
                }
            }
            // der Durchgang (drei breit, drei hoch) mit Spitzbogen
            for (int z = z0; z <= z1; z++) {
                for (int x = -1; x <= 1; x++) {
                    this.b.set(x, DECK, z, Kit.s(Blocks.RED_NETHER_BRICKS));
                    for (int y = DECK + 1; y <= DECK + 3; y++) {
                        this.b.set(x, y, z, Kit.s(Blocks.AIR));
                    }
                }
                this.b.set(-1, DECK + 3, z, VillageBuilder.stairs(Blocks.NETHER_BRICK_STAIRS, Direction.WEST, Half.TOP));
                this.b.set(1, DECK + 3, z, VillageBuilder.stairs(Blocks.NETHER_BRICK_STAIRS, Direction.EAST, Half.TOP));
            }
            // die Zollstube darüber (Boden y 10), Leiter in einer Nische
            for (int x = -3; x <= 3; x++) {
                for (int z = z0 + 1; z <= z1 - 1; z++) {
                    for (int y = 11; y <= 14; y++) {
                        this.b.set(x, y, z, Kit.s(Blocks.AIR));
                    }
                }
            }
            this.head(z0, z1);
            for (int y = DECK + 1; y <= 16; y++) {
                this.b.set(3, y, -24, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.WEST));
            }
            for (int y = DECK + 1; y <= DECK + 2; y++) {
                this.b.set(2, y, -24, Kit.s(Blocks.AIR));
            }
            Kit.chest(this.b, CHEST.getX(), CHEST.getY(), CHEST.getZ(), Direction.NORTH, Kit.loot("broken_bridge"));
            this.b.set(-1, 11, -26, Kit.s(Blocks.LECTERN));
            Kit.barrel(this.b, -3, 11, -26, Direction.UP);
            Kit.barrel(this.b, -3, 11, -25, Direction.EAST);
            Kit.candles(this.b, -3, 12, -26, Blocks.CANDLE, 3, true);
            this.b.set(-3, 11, -22, Kit.s(Blocks.CHISELED_BOOKSHELF));
            this.b.set(1, 11, -26, VillageBuilder.stairs(Blocks.CRIMSON_STAIRS, Direction.EAST, Half.BOTTOM));
            for (int x = -1; x <= 1; x++) {
                for (int z = -24; z <= -22; z++) {
                    if (x != 0 || z != -24) {
                        this.b.set(x, 11, z, Kit.s(Blocks.CARPET.pick(x == 0 ? DyeColor.ORANGE : DyeColor.RED)));
                    }
                }
            }
            this.b.hangingLantern(0, 14, -24, Blocks.SOUL_LANTERN);
            for (int side : new int[] {-1, 1}) {
                for (int z : new int[] {-25, -23}) {
                    Kit.window(this.b, side * 4, 12, z, 2, Kit.s(Blocks.STAINED_GLASS_PANE.pick(DyeColor.ORANGE)));
                }
            }
            this.coin(z0 - 1);
            this.coin(z1 + 1);
            // rote Banner zu beiden Seiten der Münze
            for (int x : new int[] {-3, 3}) {
                this.b.set(x, 13, z0 - 1, Blocks.WALL_BANNER.pick(DyeColor.RED).defaultBlockState()
                        .setValue(HorizontalDirectionalBlock.FACING, Direction.NORTH));
                this.b.set(x, 13, z1 + 1, Blocks.WALL_BANNER.pick(DyeColor.RED).defaultBlockState()
                        .setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH));
            }
        }

        /** Der Kopf des Zollturms: Kragsteine, ein Wehrgang mit Zinnen, darüber auf Pfosten das steile Dach mit der Glocke. */
        private void head(int z0, int z1) {
            Zier.ring(this.b, -5, z0 - 1, 5, z1 + 1, 15, Blocks.NETHER_BRICK_STAIRS, Half.TOP, null);
            for (int x = -5; x <= 5; x++) {
                for (int z = z0 - 1; z <= z1 + 1; z++) {
                    boolean rand = Math.abs(x) == 5 || z == z0 - 1 || z == z1 + 1;
                    this.b.set(x, 16, z, rand ? this.rot.at(this.b, x, 16, z) : this.brick(x, 16, z));
                    if (rand) {
                        this.b.set(x, 17, z, this.brick(x, 17, z));
                        boolean zinne = Math.abs(x) == 5 ? Math.floorMod(z - z0, 4) < 2 : Math.floorMod(x, 4) < 2 && Math.abs(x) < 5;
                        boolean ecke = Math.abs(x) == 5 && (z == z0 - 1 || z == z1 + 1);
                        if (zinne || ecke) {
                            this.b.set(x, 18, z, Kit.s(ecke ? Blocks.RED_NETHER_BRICKS : Blocks.NETHER_BRICK_WALL));
                        }
                        if (ecke) {
                            this.b.set(x, 19, z, Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false));
                        }
                    }
                }
            }
            // die Glockenstube: sechs Pfosten, ein Balkenkranz, das Dach
            int za = z0 + 1;
            int zb = z1 - 1;
            for (int x : new int[] {-3, 3}) {
                for (int z : new int[] {za, zb}) {
                    for (int y = 17; y <= 19; y++) {
                        this.b.set(x, y, z, Kit.s(Blocks.POLISHED_BLACKSTONE_BRICKS));
                    }
                }
            }
            Zier.ring(this.b, -4, za - 1, 4, zb + 1, 20, Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS, Half.TOP, null);
            for (int x = -3; x <= 3; x++) {
                for (int z = za; z <= zb; z++) {
                    this.b.set(x, 20, z, Math.abs(x) == 3 || z == za || z == zb || z == -24 ? Kit.s(Blocks.CRIMSON_PLANKS) : Kit.s(Blocks.AIR));
                }
            }
            int spitze = this.b.spire(-4, za - 1, 4, zb + 1, 21, Kit.s(Blocks.RED_NETHER_BRICKS), Blocks.RED_NETHER_BRICK_STAIRS);
            for (int x = -1; x <= 1; x += 2) {
                this.b.set(x, spitze + 1, -24, Kit.s(Blocks.NETHER_BRICK_FENCE));
            }
            this.b.set(0, 19, -24, Blocks.BELL.defaultBlockState().setValue(BellBlock.ATTACHMENT, BellAttachType.CEILING).setValue(BellBlock.FACING, Direction.EAST));
            for (int z : new int[] {za, zb}) {
                this.b.set(0, 19, z, Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
            }
        }

        /** Das Zeichen des Zolls: eine große Münze aus Kupfer an der Wand, der Rand geprägt, in der Mitte ein Loch wie bei alten Münzen. */
        private void coin(int z) {
            for (int x = -2; x <= 2; x++) {
                for (int y = -2; y <= 2; y++) {
                    double d = Math.sqrt(x * x + y * y);
                    if (d > 2.5) {
                        continue;
                    }
                    BlockState state = d < 0.5 ? Kit.s(Blocks.CHISELED_COPPER.waxed().exposed()) : d < 1.6 ? Kit.s(Blocks.CUT_COPPER.waxed().unaffected())
                            : Kit.s(Blocks.CUT_COPPER.waxed().exposed());
                    this.b.set(x, 12 + y, z, state);
                }
            }
        }

        /** Das Torhaus am Nordende: halb verfallen, der Durchgang noch offen, ein Fass mit Zollgut. */
        private void gatehouse() {
            int z0 = END;
            int z1 = END + 4;
            for (int x = -4; x <= 4; x++) {
                for (int z = z0; z <= z1; z++) {
                    this.b.column(x, z, this.brick(x, -1, z), 0);
                    // im Nordosten steht es noch hoch, nach Westen und Süden ist es weggebrochen
                    int hoch = (int) Math.round(11.0 + x * 0.75 + (z - z0) * 0.35 + (this.b.noise(x, 417, z) - 0.5) * 3.0);
                    hoch = Math.max(Math.abs(x) <= 1 ? 10 : 8, Math.min(15, hoch));
                    for (int y = -1; y <= hoch; y++) {
                        boolean hohl = y >= 11 && Math.abs(x) <= 3 && z > z0 && z < z1;
                        if (!hohl) {
                            this.b.set(x, y, z, Math.abs(x) == 4 && (z == z0 || z == z1) || y == DECK ? this.rot.at(this.b, x, y, z) : this.brick(x, y, z));
                        }
                    }
                    if (hoch < 15 && this.b.chance(x, 419, z, 0.4f) && (Math.abs(x) == 4 || z == z0 || z == z1)) {
                        this.b.set(x, hoch + 1, z, VillageBuilder.stairs(Blocks.NETHER_BRICK_STAIRS, Direction.EAST, Half.BOTTOM));
                    }
                }
            }
            for (int side : new int[] {-1, 1}) {
                for (int z = z0; z <= z1; z += 4) {
                    this.b.column(side * 5, z, this.brick(side * 5, -1, z), 0);
                    Zier.strebe(this.b, side * 4, z, side < 0 ? Direction.WEST : Direction.EAST, -1, side < 0 ? 7 : 10, this.stein, Blocks.NETHER_BRICK_STAIRS);
                }
            }
            for (int z = z0; z <= z1; z++) {
                for (int x = -1; x <= 1; x++) {
                    this.b.set(x, DECK, z, Kit.s(Blocks.RED_NETHER_BRICKS));
                    for (int y = DECK + 1; y <= DECK + 3; y++) {
                        this.b.set(x, y, z, Kit.s(Blocks.AIR));
                    }
                }
            }
            // ein Fenster steht noch in der Ostwand, daneben ein Rest des alten Banners
            for (int y = 12; y <= 13; y++) {
                this.b.set(4, y, z0 + 2, Kit.s(Blocks.IRON_BARS));
            }
            Kit.lootBarrel(this.b, 1, DECK + 1, z0 + 2, Kit.loot("broken_bridge_toll"));
            Kit.barrel(this.b, 1, DECK + 2, z0 + 2, Direction.UP);
        }

        /** Die Ketten: von den Pylonen in weitem Schwung zum Zollturm und zum Torhaus, an der Lücke hängen gerissene Enden herab. */
        private void chains() {
            for (int side : new int[] {-1, 1}) {
                this.swing(side * 4, PIERS[1] - 2, 15, -END + 1, 15, 3.4);
                Zier.riesenkette(this.b, side * 4, side < 0 ? 4 : 1, 14, PIERS[1] + 2, this.kette);
            }
            this.swing(4, PIERS[2] + 2, 15, END - 1, 13, 3.0);
            Zier.riesenkette(this.b, 4, 4, 14, PIERS[2] - 2, this.kette);
        }

        /** Eine durchhängende Kette längs z in der Ebene x: Glieder von fünf Blöcken, abwechselnd flach und hochkant, ineinandergehakt. */
        private void swing(int x, int z0, int y0, int z1, int y1, double durchhang) {
            int lang = Math.abs(z1 - z0);
            int dir = z1 > z0 ? 1 : -1;
            for (int glied = 0; glied * 3 <= lang; glied++) {
                for (int q = 0; q <= 4; q++) {
                    int s = glied * 3 + q;
                    if (s > lang) {
                        break;
                    }
                    double t = s / (double) lang;
                    int y = (int) Math.round(y0 + (y1 - y0) * t - 4.0 * durchhang * t * (1.0 - t));
                    for (int k = -1; k <= 1; k++) {
                        if (k == 0 && q > 0 && q < 4) {
                            continue;
                        }
                        Zier.set(this.b, glied % 2 == 0 ? x + k : x, glied % 2 == 0 ? y : y + k, z0 + dir * s, this.kette);
                    }
                }
            }
        }

        /**
         * An beiden Enden führt vom Durchgang eine Treppe hinab zu einem Anleger über der Lava (seit 2.0.1): Wer übers Lavameer
         * kommt, steigt dort zu Fuß hinauf auf die Brücke.
         */
        private void landings() {
            for (int dir : new int[] {-1, 1}) {
                int start = dir < 0 ? -END - 7 : END + 5;            // der erste Block vor dem Zollturm, vor dem Torhaus
                Direction up = dir < 0 ? Direction.SOUTH : Direction.NORTH;
                for (int k = 0; k < DECK + 3; k++) {
                    int z = start + dir * k;
                    int step = DECK - k;                              // die Schicht der Stufe (6 … 1), danach der Anleger
                    int top = Math.max(step, 0);
                    for (int x = -2; x <= 2; x++) {
                        boolean rail = Math.abs(x) == 2;
                        this.b.column(x, z, this.brick(x, -1, z), 0);
                        for (int y = -1; y < top; y++) {
                            this.b.set(x, y, z, this.brick(x, y, z));
                        }
                        if (rail) {
                            this.b.set(x, top, z, this.brick(x, top, z));
                            this.b.set(x, top + 1, z, Kit.s(Blocks.NETHER_BRICK_FENCE));
                        } else {
                            this.b.set(x, top, z, step > 0 ? VillageBuilder.stairs(Blocks.NETHER_BRICK_STAIRS, up, Half.BOTTOM)
                                    : Kit.s(Blocks.RED_NETHER_BRICKS));
                        }
                        for (int y = top + (rail ? 2 : 1); y <= top + 3; y++) {
                            this.b.set(x, y, z, Kit.s(Blocks.AIR));
                        }
                    }
                }
                // am Fuß der Treppe zwei Pfeiler mit Seelenlaternen
                int end = start + dir * (DECK + 2);
                for (int x : new int[] {-3, 3}) {
                    this.b.column(x, end, this.brick(x, -1, end), 0);
                    for (int y = -1; y <= 2; y++) {
                        this.b.set(x, y, end, y == 2 ? Kit.s(Blocks.RED_NETHER_BRICKS) : this.brick(x, y, end));
                    }
                    this.b.set(x, 3, end, Kit.s(Blocks.NETHER_BRICK_WALL));
                    this.b.set(x, 4, end, Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false));
                }
            }
        }

        /** Seelenlaternen auf der Brüstung, alle acht Blöcke. */
        private void lights() {
            for (int z : new int[] {-19, -10, 10, 19}) {
                for (int side : new int[] {-1, 1}) {
                    this.b.set(side * 3, DECK + 1, z, Kit.s(Blocks.NETHER_BRICK_WALL));
                    this.b.set(side * 3, DECK + 2, z, Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false));
                }
            }
        }

        /** Über der Lücke kreisen Glutgeister, im Zollturm wacht ein Brandgebein. */
        private void dwellers() {
            Kit.mob(this.b, ModEntities.BLAZE.get(), -1, DECK + 2, 0, Direction.SOUTH);
            Kit.mob(this.b, ModEntities.BLAZE.get(), 2, DECK + 4, 2, Direction.NORTH);
            Kit.mob(this.b, ModEntities.WITHER_SKELETON.get(), 0, DECK + 1, -18, Direction.NORTH);
        }
    }
}
