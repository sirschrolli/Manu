package io.github.sirschrolli.kingdomsatwar.worldgen.site;

import io.github.sirschrolli.kingdomsatwar.loot.ModLootTables;
import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.entity.BrushableBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * Die Karawanserei: Mitten in der Wüste steht die Ruine einer Herberge der alten Handelsstraßen – ein Geviert aus
 * Sandstein mit Ecktürmen und einem großen Tor, innen ein Hof mit Laubengang aus Spitzbögen, dahinter die Kammern der
 * Händler, das Dach zum Teil eingestürzt, überall Flugsand. Im Hof steht ein ausgetrockneter Brunnen; wer an der Leiter
 * hinabsteigt, findet unten den Schatzkeller der Karawanenmeister – und ihre Falle. In einer Ecke des Hofs haben
 * Schatzsucher zu graben begonnen (verdächtiger Sand mit Scherben).
 *
 * <p>Eigene Koordinaten: Mitte des Hofs bei (0, 0, 0), y = 0 ist der Boden, das Tor liegt im Süden (z = 11).
 */
final class Caravanserai {
    static final int HALF = 11;
    /** Was in den Kammern steht (x, z; siehe {@code rooms()}): daneben häuft sich kein Flugsand. */
    static final int[][] GOODS = {{8, 5}, {9, 5}, {9, 4}, {10, 6}, {10, 4}, {-9, -5}, {-9, -4}, {-10, -6}, {-8, 8}, {-9, 9}};

    private Caravanserai() {}

    static Optional<Structure.GenerationStub> plan(Structure.GenerationContext context, SiteTerrain terrain, long seed) {
        ChunkPos chunk = context.chunkPos();
        int x = chunk.getMiddleBlockX();
        int z = chunk.getMiddleBlockZ();
        int[] span = terrain.span(x, z, HALF, 5);
        if (terrain.water(x, z) || span[1] - span[0] > 6) {
            return Optional.empty();
        }
        // auf der Höhe der Mitte, eher etwas tiefer (Dünen ringsum werden angeschnitten)
        int y = (span[0] + span[1] + 1) / 2;
        Rotation rotation = Rotation.values()[Math.floorMod((int) (seed >>> 7), 4)];
        BlockPos origin = new BlockPos(x, y, z);
        BoundingBox box = box(new BlockPos(x, y, z));
        return Optional.of(new Structure.GenerationStub(origin,
                builder -> builder.addPiece(new SitePiece(SiteKind.CARAVANSERAI, 0, origin, rotation, seed, new int[0], box))));
    }

    /** Der Bereich der Karawanserei (seit 1.0 Beta 12 mit den runden Ecktürmen, seit Beta 17 mit Palmen, Tränke und Weg ringsum). */
    static BoundingBox box(BlockPos o) {
        return new BoundingBox(o.getX() - HALF - 9, o.getY() - 9, o.getZ() - HALF - 9, o.getX() + HALF + 9, o.getY() + 18, o.getZ() + HALF + 9);
    }

    static void build(VillageBuilder b, SitePiece piece) {
        new Inn(b).build();
    }

    private static final class Inn {
        private final VillageBuilder b;

        Inn(VillageBuilder b) {
            this.b = b;
        }

        private final Zier.Stoff mauer = Altreich.mauer(31);

        /** Mauerwerk aus Quadern (seit 1.0 Beta 17 mit einem Band aus bemalten Kacheln unter dem Dach), unten ein glatter Sockel. */
        BlockState wall(int x, int y, int z) {
            if (y == 1) {
                return Blocks.CUT_SANDSTONE.defaultBlockState();
            }
            if (y == 5) {
                return Altreich.band(this.b, (Math.abs(x) == HALF ? z : x) + 12, x, y, z, 0.22f);
            }
            return this.mauer.at(this.b, x, y, z);
        }

        /** Stufenzinnen: ein Block mit Platte, zu beiden Seiten eine Treppe, dazwischen eine Lücke. */
        void merlon(int x, int z) {
            boolean alongX = Math.abs(z) == HALF;
            Direction plus = alongX ? Direction.EAST : Direction.SOUTH;
            switch (Math.floorMod(alongX ? x : z, 4)) {
                case 0 -> {
                    this.b.set(x, 7, z, Altreich.SCHRIFT);
                    this.b.set(x, 8, z, VillageBuilder.slab(Blocks.SMOOTH_SANDSTONE_SLAB, SlabType.BOTTOM));
                }
                case 1 -> this.b.set(x, 7, z, VillageBuilder.stairs(Blocks.SMOOTH_SANDSTONE_STAIRS, plus.getOpposite(), Half.BOTTOM));
                case 3 -> this.b.set(x, 7, z, VillageBuilder.stairs(Blocks.SMOOTH_SANDSTONE_STAIRS, plus, Half.BOTTOM));
                default -> {
                }
            }
        }

        /** Außen (seit 1.0 Beta 17): ein Sockel ringsum, Lisenen mit abgeschrägtem Kopf, Holzgitter in den Fenstern, angewehter Sand. */
        void facade() {
            for (Direction side : Direction.Plane.HORIZONTAL) {
                Direction along = side.getClockWise();
                for (int a = -8; a <= 8; a++) {
                    if (side == Direction.SOUTH && Math.abs(a) <= 5) {
                        continue;       // hier steht das Tor
                    }
                    int wx = side.getStepX() * HALF + along.getStepX() * a;
                    int wz = side.getStepZ() * HALF + along.getStepZ() * a;
                    boolean low = this.ruined(wx, 4, wz) || this.ruined(wx, 5, wz);
                    if (Math.floorMod(a, 4) == 0) {
                        Zier.strebe(this.b, wx, wz, side, 1, low ? 3 : 5, this.mauer, Blocks.SMOOTH_SANDSTONE_STAIRS);
                    } else {
                        Zier.fuss(this.b, wx + side.getStepX(), 0, wz + side.getStepZ(), 8, this.mauer);
                        this.b.set(wx + side.getStepX(), 1, wz + side.getStepZ(), VillageBuilder.stairs(Blocks.SANDSTONE_STAIRS, side.getOpposite(), Half.BOTTOM));
                    }
                    if (Math.floorMod(a, 4) == 2) {
                        this.b.set(wx, 3, wz, Blocks.ACACIA_FENCE);
                    }
                }
            }
        }

        /** Vor den Mauern: der gepflasterte Weg zum Tor, Palmen, eine Tränke mit Heu für die Kamele, Sandwehen. */
        void outside() {
            Zier.weg(this.b, 3.8, Zier.mischung(33, Blocks.SMOOTH_SANDSTONE, Zier.teil(Blocks.SAND, 0.34f), Zier.teil(Blocks.CUT_SANDSTONE, 0.22f)),
                    0, HALF + 2, 0, HALF + 6);
            for (int x = -HALF - 5; x <= HALF + 5; x++) {
                for (int z = -HALF - 5; z <= HALF + 5; z++) {
                    int ring = this.ring(x, z);
                    if (ring <= HALF + 1 || Math.abs(x) <= 6 && z > 0) {
                        continue;
                    }
                    int hoch = Math.min(2, (int) Math.round((0.36 - Zier.fleck(this.b, x, 0, z, 4.2, 35)) * 9.0) - (ring - HALF - 2));
                    int y = hoch > 0 ? Kit.groundAt(this.b, x, z, 6) : Integer.MIN_VALUE;
                    for (int k = 0; k < hoch && y != Integer.MIN_VALUE; k++) {
                        Kit.plant(this.b, x, y + k, z, Kit.s(Blocks.SAND));
                    }
                }
            }
            for (int[] p : new int[][] {{-7, 16, 8, 1}, {8, 15, 7, 0}, {-16, -4, 8, 2}, {16, 6, 7, 3}}) {
                Zier.fuss(this.b, p[0], 0, p[1], 7, Zier.rein(Blocks.JUNGLE_LOG));
                Kit.palm(this.b, p[0], 1, p[1], Direction.from2DDataValue(p[3]), p[2]);
            }
            int[][] things = {{9, 17}, {10, 17}, {11, 17}, {12, 17}, {13, 17}, {13, 15}, {11, 19}};
            for (int i = 0; i < things.length; i++) {
                int x = things[i][0];
                int z = things[i][1];
                int y = Kit.groundAt(this.b, x, z, 6);
                if (y == Integer.MIN_VALUE) {
                    continue;
                }
                this.b.set(x, y, z, switch (i) {
                    case 0, 3 -> Altreich.SCHRIFT;
                    case 1, 2 -> Blocks.WATER_CAULDRON.defaultBlockState().setValue(net.minecraft.world.level.block.LayeredCauldronBlock.LEVEL, 2);
                    case 4, 5 -> Kit.s(Blocks.HAY_BLOCK);
                    default -> Kit.s(Blocks.ACACIA_FENCE);
                });
            }
        }

        int ring(int x, int z) {
            return Math.max(Math.abs(x), Math.abs(z));
        }

        /** Eingestürzt? (eine Ecke des Gevierts und einzelne Stellen im Dach) */
        boolean ruined(int x, int y, int z) {
            boolean corner = x >= 6 && z <= -6 && y >= 3 + (int) (this.b.noise(x, 3, z) * 3);
            return corner || y >= 5 && this.b.chance(x, 5, z, 0.08f);
        }

        /** Fehlte hier nur eine einzige Dachplatte, und ringsum läge noch alles? Das sähe nach einem Baufehler aus statt nach Verfall, und man fiele hinein. */
        boolean lone(int x, int z) {
            for (Direction d : Direction.Plane.HORIZONTAL) {
                int ring = this.ring(x + d.getStepX(), z + d.getStepZ());
                if (ring < 5 || ring > HALF || this.ruined(x + d.getStepX(), 5, z + d.getStepZ())) {
                    return false;
                }
            }
            return true;
        }

        void build() {
            this.ground();
            this.walls();
            this.arcade();
            this.facade();
            this.towers();
            this.gate();
            this.courtyard();
            this.cellar();
            this.rooms();
            this.sand();
            this.bazaar();
            this.outside();
        }

        /** Fundament bis zum Boden der Wüste, darüber alles frei (Dünen werden angeschnitten). */
        void ground() {
            for (int x = -HALF; x <= HALF; x++) {
                for (int z = -HALF; z <= HALF; z++) {
                    for (int y = -1; y >= -8; y--) {
                        BlockState s = this.b.get(x, y, z);
                        if (s.isSolidRender() && y < -1) {
                            break;
                        }
                        this.b.set(x, y, z, Blocks.SANDSTONE.defaultBlockState());
                    }
                    boolean court = this.ring(x, z) <= 4;
                    this.b.set(x, 0, z, court ? (this.b.chance(x, 0, z, 0.7f) ? Blocks.SAND.defaultBlockState()
                            : Blocks.SMOOTH_SANDSTONE.defaultBlockState())
                            : (Math.floorMod(x + z, 2) == 0 ? Blocks.SMOOTH_SANDSTONE.defaultBlockState() : Blocks.CUT_SANDSTONE.defaultBlockState()));
                    for (int y = 1; y <= 11; y++) {
                        this.b.set(x, y, z, Blocks.AIR.defaultBlockState());
                    }
                }
            }
        }

        /** Außenmauer (mit Zinnen) und die Mauer zwischen Laubengang und Kammern, Dach über Kammern und Gang. */
        void walls() {
            for (int x = -HALF; x <= HALF; x++) {
                for (int z = -HALF; z <= HALF; z++) {
                    int ring = this.ring(x, z);
                    if (ring == HALF) {
                        for (int y = 1; y <= 6; y++) {
                            if (!this.ruined(x, y, z)) {
                                this.b.set(x, y, z, this.wall(x, y, z));
                            }
                        }
                        if (!this.ruined(x, 7, z)) {
                            this.merlon(x, z);
                        }
                        // schmale Fenster in die Kammern
                        if ((Math.floorMod(x, 4) == 2 && Math.abs(z) == HALF || Math.floorMod(z, 4) == 2 && Math.abs(x) == HALF) && ring == HALF
                                && Math.abs(x) < 9 | Math.abs(z) < 9) {
                            this.b.set(x, 3, z, Blocks.AIR.defaultBlockState());
                        }
                    } else if (ring == 7) {
                        for (int y = 1; y <= 4; y++) {
                            this.b.set(x, y, z, this.wall(x, y, z));
                        }
                    }
                    if (ring >= 5 && ring <= HALF && (!this.ruined(x, 5, z) || this.lone(x, z))) {
                        this.b.set(x, 5, z, ring == 5 ? Blocks.CUT_SANDSTONE.defaultBlockState() : Blocks.SMOOTH_SANDSTONE.defaultBlockState());
                    }
                    if (ring == 5 && !this.ruined(x, 6, z)) {
                        this.b.set(x, 6, z, Math.floorMod(x + z, 2) == 0 ? Blocks.SANDSTONE_WALL.defaultBlockState()
                                : Blocks.SMOOTH_SANDSTONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM));
                    }
                }
            }
            // Türen von den Kammern zum Laubengang (in der Mitte jeder Kammer)
            for (Direction d : Direction.Plane.HORIZONTAL) {
                for (int s : new int[] {-6, 0, 6}) {
                    int x = d.getStepX() * 7 + (d.getAxis() == Direction.Axis.Z ? s : 0);
                    int z = d.getStepZ() * 7 + (d.getAxis() == Direction.Axis.X ? s : 0);
                    for (int y = 1; y <= 3; y++) {
                        this.b.set(x, y, z, Blocks.AIR.defaultBlockState());
                    }
                    this.b.set(x, 4, z, Blocks.CHISELED_SANDSTONE.defaultBlockState());
                }
            }
            // Trennwände zwischen den Kammern
            for (Direction d : Direction.Plane.HORIZONTAL) {
                for (int s : new int[] {-3, 3}) {
                    for (int r = 8; r <= 10; r++) {
                        int x = d.getStepX() * r + (d.getAxis() == Direction.Axis.Z ? s : 0);
                        int z = d.getStepZ() * r + (d.getAxis() == Direction.Axis.X ? s : 0);
                        for (int y = 1; y <= 4; y++) {
                            this.b.set(x, y, z, this.wall(x, y, z));
                        }
                    }
                }
            }
        }

        /** Laubengang: Spitzbögen auf Pfeilern rund um den Hof (Pfeiler bei −5, −2, 2, 5; dazwischen Bögen). */
        void arcade() {
            for (Direction side : Direction.Plane.HORIZONTAL) {
                Direction along = side.getClockWise();
                for (int a = -5; a <= 5; a++) {
                    int x = side.getStepX() * 5 + along.getStepX() * a;
                    int z = side.getStepZ() * 5 + along.getStepZ() * a;
                    boolean pillar = a == -5 || a == -2 || a == 2 || a == 5;
                    if (pillar) {
                        for (int y = 1; y <= 4; y++) {
                            this.b.set(x, y, z, y == 1 ? Blocks.CUT_SANDSTONE.defaultBlockState() : y == 4
                                    ? Blocks.CHISELED_SANDSTONE.defaultBlockState() : Blocks.SMOOTH_SANDSTONE.defaultBlockState());
                        }
                        continue;
                    }
                    this.b.set(x, 4, z, Blocks.CUT_SANDSTONE.defaultBlockState());
                    if (a == 0) {
                        continue;   // Scheitel des mittleren Bogens
                    }
                    // Kämpfer: zum nächsten Pfeiler hin geneigt
                    boolean towardsNegative = a == -4 || a == -1 || a == 3;
                    Direction toPillar = towardsNegative ? along.getOpposite() : along;
                    this.b.set(x, 3, z, VillageBuilder.stairs(Blocks.SMOOTH_SANDSTONE_STAIRS, toPillar, Half.TOP));
                }
            }
        }

        /**
         * Vier runde Ecktürme (seit 1.0 Beta 12, vorher eckige Klötze) auf den Ecken des Gevierts, mit einem Gesims und einer
         * Kuppel mit Spitze; der nordöstliche ist zur Hälfte eingestürzt.
         */
        void towers() {
            for (int[] c : new int[][] {{-1, -1}, {1, -1}, {-1, 1}, {1, 1}}) {
                boolean broken = c[0] > 0 && c[1] < 0;
                int cx = c[0] * HALF;
                int cz = c[1] * HALF;
                int top = broken ? 6 : 10;
                for (int dx = -3; dx <= 3; dx++) {
                    for (int dz = -3; dz <= 3; dz++) {
                        if (Math.sqrt(dx * dx + dz * dz) > 2.6) {
                            continue;
                        }
                        int x = cx + dx;
                        int z = cz + dz;
                        // Fundament bis zum Boden der Wüste (die Türme stehen über die Mauer hinaus)
                        for (int y = 0; y >= -8; y--) {
                            if (this.b.get(x, y, z).isSolidRender() && y < 0) {
                                break;
                            }
                            this.b.set(x, y, z, Blocks.SANDSTONE.defaultBlockState());
                        }
                        for (int y = 1; y <= top; y++) {
                            if (broken && y > 4 && this.b.chance(x, y, z, 0.5f)) {
                                this.b.set(x, y, z, Blocks.AIR.defaultBlockState());
                                continue;
                            }
                            // blinde Fenster aus türkisen Kacheln, oben ein Schmuckband
                            boolean niche = (y == 7 || y == 8 || y == 3) && Math.abs(dx) + Math.abs(dz) == 2 && dx * dz == 0;
                            this.b.set(x, y, z, !broken && y == top ? Blocks.CUT_SANDSTONE.defaultBlockState()
                                    : !broken && y == top - 1 ? Altreich.band(this.b, dx + dz + 8, x, y, z, 0.1f)
                                    : niche ? Altreich.TUERKIS : this.wall(x, y, z));
                        }
                    }
                }
                if (!broken) {
                    this.dome(cx, cz, top + 1);
                }
            }
        }

        /**
         * Eine Kuppel: Kragsteine rings um den Turmkopf, ein Tambour aus Schriftsteinen und Kacheln, darüber die Schale aus türkis
         * angelaufenem Kupfer (seit 1.0 Beta 17, vorher aus demselben Sandstein wie die Mauern), obenauf eine goldene Spitze.
         */
        void dome(int cx, int cz, int y0) {
            for (int dx = -4; dx <= 4; dx++) {
                for (int dz = -4; dz <= 4; dz++) {
                    double d = Math.sqrt(dx * dx + dz * dz);
                    if (d <= 2.6) {
                        this.b.set(cx + dx, y0, cz + dz, Math.floorMod(dx + dz, 2) == 0 ? Altreich.SCHRIFT : Altreich.TUERKIS);
                    } else if (d <= 3.7) {
                        this.b.set(cx + dx, y0 - 1, cz + dz, VillageBuilder.ringStair(Blocks.SMOOTH_SANDSTONE_STAIRS, Half.TOP, dx, dz, 3.7));
                    }
                }
            }
            int top = Zier.kuppel(this.b, cx, y0 + 1, cz, 2.9, 4, Zier.mischung(37, Blocks.CUT_COPPER.waxed().oxidized(),
                    Zier.teil(Blocks.CUT_COPPER.waxed().weathered(), 0.2f)), Blocks.CUT_COPPER_STAIRS.waxed().oxidized(), null);
            this.b.set(cx, top + 1, cz, Blocks.CHISELED_COPPER.waxed().unaffected());
            this.b.set(cx, top + 2, cz, Blocks.LIGHTNING_ROD.waxed().unaffected());
        }

        /** Das große Tor im Süden: ein hoher Spitzbogen, dahinter ein Durchgang zum Hof, an der Seite Laternen. */
        void gate() {
            for (int z = 7; z <= HALF; z++) {
                for (int x = -2; x <= 2; x++) {
                    for (int y = 1; y <= 4; y++) {
                        this.b.set(x, y, z, Blocks.AIR.defaultBlockState());
                    }
                }
                for (int x : new int[] {-3, 3}) {
                    for (int y = 1; y <= 4; y++) {
                        this.b.set(x, y, z, this.wall(x, y, z));
                    }
                }
            }
            // seit 1.0 Beta 12 ein hohes Portal (Pischtak) über die Mauer hinaus: in der Mauer eine Nische mit Spitzbogen über dem
            // Durchgang, davor ein Rahmen aus Kacheln, ganz oben ein Gesims mit Zinnen
            for (int x = -3; x <= 3; x++) {
                for (int y = 5; y <= 11; y++) {
                    this.b.set(x, y, HALF, this.wall(x, y, HALF));
                }
            }
            for (int x = -1; x <= 1; x++) {
                this.b.set(x, 5, HALF, Blocks.AIR.defaultBlockState());
                this.b.set(x, 5, HALF - 1, Blocks.SMOOTH_SANDSTONE.defaultBlockState());
                this.b.set(x, 6, HALF - 1, Blocks.SMOOTH_SANDSTONE.defaultBlockState());
            }
            this.b.set(0, 6, HALF, Blocks.AIR.defaultBlockState());
            // (die Kämpfer zur Mauer hin geneigt: unten offen zur Mitte des Bogens)
            this.b.set(-2, 5, HALF, VillageBuilder.stairs(Blocks.SMOOTH_SANDSTONE_STAIRS, Direction.WEST, Half.TOP));
            this.b.set(2, 5, HALF, VillageBuilder.stairs(Blocks.SMOOTH_SANDSTONE_STAIRS, Direction.EAST, Half.TOP));
            this.b.set(-1, 6, HALF, VillageBuilder.stairs(Blocks.SMOOTH_SANDSTONE_STAIRS, Direction.WEST, Half.TOP));
            this.b.set(1, 6, HALF, VillageBuilder.stairs(Blocks.SMOOTH_SANDSTONE_STAIRS, Direction.EAST, Half.TOP));
            this.b.set(0, 7, HALF, Blocks.CHISELED_SANDSTONE.defaultBlockState());
            this.b.set(0, 9, HALF, Blocks.CHISELED_SANDSTONE.defaultBlockState());
            // in der Mauer über dem Bogen ein Feld aus Kacheln (seit 1.0 Beta 17), in der Mitte die Sonne
            for (int x = -2; x <= 2; x++) {
                for (int y = 8; y <= 9; y++) {
                    this.b.set(x, y, HALF, x == 0 ? Altreich.GELB : Math.abs(x) == 1 ? Altreich.OCKER : Altreich.TUERKIS);
                }
            }
            for (int y = 0; y <= 12; y++) {
                for (int x = -4; x <= 4; x++) {
                    int ax = Math.abs(x);
                    BlockState s;
                    if (y == 0) {
                        s = ax >= 3 ? Blocks.CUT_SANDSTONE.defaultBlockState() : null;
                    } else if (y == 12) {
                        s = Math.floorMod(x, 2) == 0 ? Blocks.SANDSTONE_WALL.defaultBlockState() : null;
                    } else if (y == 11) {
                        s = Blocks.CUT_SANDSTONE.defaultBlockState();
                    } else if (ax == 4) {
                        s = y % 3 == 1 ? Blocks.CHISELED_SANDSTONE.defaultBlockState() : Blocks.CUT_SANDSTONE.defaultBlockState();
                    } else if (ax == 3 || y == 10) {
                        int t = y == 10 ? x + 13 : y;
                        s = t % 3 == 0 ? Altreich.GELB : t % 3 == 1 ? Altreich.TUERKIS : Blocks.LAPIS_BLOCK.defaultBlockState();
                    } else {
                        s = null;
                    }
                    if (s != null) {
                        this.b.set(x, y, HALF + 1, s);
                    }
                    // unter dem Rahmen bis auf den Boden der Wüste
                    if (y == 0 && ax >= 3) {
                        for (int yy = -1; yy >= -8 && !this.b.get(x, yy, HALF + 1).isSolidRender(); yy--) {
                            this.b.set(x, yy, HALF + 1, Blocks.SANDSTONE.defaultBlockState());
                        }
                    }
                }
            }
            for (int x : new int[] {-5, 5}) {
                this.b.set(x, 3, HALF + 1, Blocks.WALL_TORCH.defaultBlockState()
                        .setValue(net.minecraft.world.level.block.WallTorchBlock.FACING, Direction.SOUTH));
            }
            // die Reste eines Torflügels
            this.b.set(-2, 1, HALF, Blocks.SPRUCE_TRAPDOOR.defaultBlockState()
                    .setValue(net.minecraft.world.level.block.TrapDoorBlock.FACING, Direction.NORTH)
                    .setValue(net.minecraft.world.level.block.TrapDoorBlock.OPEN, true));
        }

        /**
         * Der Hof: ein ausgetrockneter Brunnen mit Haspel (an dessen Leiter der Weg in den Keller führt), ein paar Reste des
         * Markts und in der Nordwestecke die Grube der Schatzsucher mit verdächtigem Sand.
         */
        void courtyard() {
            for (int x = -2; x <= 2; x++) {
                for (int z = -2; z <= 2; z++) {
                    if (Math.abs(x) == 2 || Math.abs(z) == 2) {
                        this.b.set(x, 1, z, Math.abs(x) == 2 && Math.abs(z) == 2 ? Blocks.CHISELED_SANDSTONE.defaultBlockState()
                                : Blocks.SMOOTH_SANDSTONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP));
                        this.b.set(x, 0, z, Blocks.CUT_SANDSTONE.defaultBlockState());
                    }
                }
            }
            // Haspel über dem Brunnen
            for (int y = 2; y <= 4; y++) {
                this.b.set(-2, y, 0, Blocks.SPRUCE_FENCE);
                this.b.set(2, y, 0, Blocks.SPRUCE_FENCE);
            }
            for (int x = -2; x <= 2; x++) {
                this.b.set(x, 5, 0, Blocks.SPRUCE_LOG.defaultBlockState().setValue(net.minecraft.world.level.block.RotatedPillarBlock.AXIS,
                        Direction.Axis.X));
            }
            this.b.set(0, 4, 0, Blocks.IRON_CHAIN);
            // Markt: Teppiche, Fässer, Krüge
            this.b.set(3, 1, 3, Blocks.CARPET.pick(DyeColor.RED));
            this.b.set(4, 1, 3, Blocks.CARPET.pick(DyeColor.ORANGE));
            this.b.set(3, 1, 4, Blocks.CARPET.pick(DyeColor.ORANGE));
            this.b.set(4, 1, 4, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
            this.b.set(-4, 1, 4, Blocks.DECORATED_POT);
            this.b.set(-4, 1, 3, Blocks.DECORATED_POT);
            // tote Büsche im Sand (auf Sandstein hielten sie nicht)
            this.b.set(4, 0, -1, Blocks.SAND);
            this.b.set(4, 1, -1, Blocks.DEAD_BUSH);
            this.b.set(-3, 0, 1, Blocks.SAND);
            this.b.set(-3, 1, 1, Blocks.DEAD_BUSH);
            // Grube der Schatzsucher (Nordwestecke)
            for (int x = -4; x <= -2; x++) {
                for (int z = -4; z <= -3; z++) {
                    this.b.set(x, 0, z, Blocks.AIR.defaultBlockState());
                    this.brushable(x, -1, z, x == -3 || z == -4, BuiltInLootTables.DESERT_PYRAMID_ARCHAEOLOGY);
                }
            }
            this.b.set(-4, 1, -2, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
            this.b.set(-5 + 1, 1, -1, Blocks.LANTERN);
        }

        /** Der Basar im Hof: Sonnensegel aus buntem Tuch über den Warenresten, eine Palme, Lampen in den Kammern, Kissen (seit 1.0 Beta 17). */
        void bazaar() {
            for (int x = 3; x <= 4; x++) {
                for (int z = 2; z <= 4; z++) {
                    if (!this.b.chance(x, 45, z, 0.12f)) {
                        this.b.set(x, 3, z, VillageBuilder.slab(Blocks.WOOL_SLAB.pick(z % 2 == 0 ? DyeColor.ORANGE : DyeColor.WHITE), SlabType.TOP));
                    }
                }
            }
            this.b.set(3, 1, 2, Blocks.ACACIA_FENCE);
            this.b.set(3, 2, 2, Blocks.ACACIA_FENCE);
            this.b.set(3, 3, 2, VillageBuilder.slab(Blocks.WOOL_SLAB.pick(DyeColor.ORANGE), SlabType.TOP));
            Kit.palm(this.b, 3, 1, -3, Direction.WEST, 8);
            this.b.set(3, 0, -3, Blocks.SAND);
            for (int[] p : new int[][] {{9, 0}, {-9, 0}, {0, -9}, {9, 9}, {-9, 7}}) {
                this.b.hangingLantern(p[0], 4, p[1], Blocks.LANTERN);
            }
            for (int[] p : new int[][] {{-10, 1, 0}, {-10, 1, 1}, {10, 1, -1}, {10, 1, 0}, {-1, 1, -10}, {0, 1, -10}}) {
                this.b.set(p[0], p[1], p[2], VillageBuilder.slab(Blocks.WOOL_SLAB.pick((p[0] + p[2]) % 2 == 0 ? DyeColor.RED : DyeColor.YELLOW), SlabType.BOTTOM));
            }
        }

        void brushable(int x, int y, int z, boolean suspicious, ResourceKey<LootTable> loot) {
            if (!suspicious) {
                this.b.set(x, y, z, Blocks.SAND.defaultBlockState());
                return;
            }
            BlockPos pos = this.b.world(x, y, z);
            if (!this.b.inside(pos)) {
                return;
            }
            this.b.set(x, y, z, Blocks.SUSPICIOUS_SAND.defaultBlockState());
            if (this.b.level.getBlockEntity(pos) instanceof BrushableBlockEntity brushable) {
                brushable.setLootTable(loot, pos.asLong());
            }
        }

        /**
         * Der Schatzkeller unter dem Brunnen: Leiter hinab, ein Gang nach Süden, eine Kammer mit Säulen, Krügen und zwei
         * Truhen der Karawanenmeister. In der Mitte liegt eine Druckplatte – darunter Sprengstoff.
         */
        void cellar() {
            // der Brunnenschacht (unten auf Höhe des Kellerbodens)
            for (int y = -7; y <= 0; y++) {
                for (int x = -1; x <= 1; x++) {
                    for (int z = -1; z <= 1; z++) {
                        this.b.set(x, y, z, y == -7 ? Blocks.SAND.defaultBlockState() : Blocks.AIR.defaultBlockState());
                    }
                }
                for (int x = -2; x <= 2; x++) {
                    for (int z = -2; z <= 2; z++) {
                        if ((Math.abs(x) == 2 || Math.abs(z) == 2) && y < 0) {
                            this.b.set(x, y, z, Blocks.SANDSTONE.defaultBlockState());
                        }
                    }
                }
                if (y > -7) {
                    this.b.set(0, y, -1, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.SOUTH));
                }
            }
            this.b.set(0, 1, -1, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.SOUTH));
            this.b.set(0, 1, -2, Blocks.CUT_SANDSTONE.defaultBlockState());
            // Kammer südlich des Schachts
            for (int x = -4; x <= 4; x++) {
                for (int z = 2; z <= 8; z++) {
                    for (int y = -7; y <= -1; y++) {
                        boolean shell = Math.abs(x) == 4 || z == 8 || y == -7 || y == -1;
                        this.b.set(x, y, z, shell ? (y == -7 ? Blocks.SMOOTH_SANDSTONE.defaultBlockState() : this.wall(x, y + 9, z))
                                : Blocks.AIR.defaultBlockState());
                    }
                }
            }
            // Boden aus Ziegeln, Säulen, Krüge, Kerzen
            for (int x = -3; x <= 3; x++) {
                for (int z = 3; z <= 7; z++) {
                    this.b.set(x, -7, z, Math.floorMod(x + z, 2) == 0 ? Blocks.CUT_SANDSTONE.defaultBlockState()
                            : Blocks.TERRACOTTA.defaultBlockState());
                }
            }
            for (int[] c : new int[][] {{-2, 4}, {2, 4}, {-2, 6}, {2, 6}}) {
                for (int y = -6; y <= -2; y++) {
                    this.b.set(c[0], y, c[1], y == -6 || y == -2 ? Blocks.CHISELED_SANDSTONE.defaultBlockState()
                            : Blocks.SMOOTH_SANDSTONE.defaultBlockState());
                }
            }
            this.b.chest(-1, -6, 7, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH),
                    ModLootTables.SITE_CARAVANSERAI_TREASURE);
            this.b.chest(1, -6, 7, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH),
                    ModLootTables.SITE_CARAVANSERAI_TREASURE);
            this.b.set(-3, -6, 7, Blocks.DECORATED_POT);
            this.b.set(3, -6, 7, Blocks.DECORATED_POT);
            this.b.set(-3, -6, 3, Blocks.DECORATED_POT);
            this.b.set(0, -6, 7, Blocks.CANDLE.defaultBlockState().setValue(net.minecraft.world.level.block.CandleBlock.CANDLES, 3));
            this.b.set(0, -2, 5, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
            // die Falle: Druckplatte über Sprengstoff
            this.b.set(0, -6, 5, Blocks.STONE_PRESSURE_PLATE);
            for (int x = -1; x <= 1; x++) {
                for (int z = 4; z <= 6; z++) {
                    this.b.set(x, -8, z, Blocks.TNT);
                }
            }
            this.b.set(0, -8, 5, Blocks.TNT);
        }

        /** Die Kammern der Händler: Betten aus Teppich und Heu, Webstuhl, Truhe eines Reisenden. */
        void rooms() {
            this.b.set(8, 1, 5, Blocks.HAY_BLOCK);
            this.b.set(9, 1, 5, Blocks.CARPET.pick(DyeColor.RED));
            this.b.set(9, 1, 4, Blocks.CARPET.pick(DyeColor.RED));
            this.b.set(10, 1, 6, Blocks.LOOM.defaultBlockState().setValue(net.minecraft.world.level.block.LoomBlock.FACING, Direction.WEST));
            this.b.chest(10, 1, 4, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.WEST),
                    ModLootTables.SITE_CARAVANSERAI_TRAVELER);
            this.b.set(-9, 1, -5, Blocks.CARPET.pick(DyeColor.ORANGE));
            this.b.set(-9, 1, -4, Blocks.CARPET.pick(DyeColor.ORANGE));
            this.b.set(-10, 1, -6, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
            this.b.set(-10, 2, -6, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP));
            this.b.set(-8, 1, 8, Blocks.CAULDRON);
            this.b.set(-9, 1, 9, Blocks.DECORATED_POT);
            this.b.set(9, 3, -9, Blocks.COBWEB);
            this.b.set(-9, 4, 9, Blocks.COBWEB);
        }

        /**
         * Darf auf (x, z) Flugsand liegen? Im Laubengang nur, wo daneben ein offener Bogen zum Hof ist (dort geht man um den
         * Haufen herum – neben einem Pfeiler und in den Ecken versperrte er den Gang), in den Bögen selbst nie.
         */
        boolean sandy(int x, int z) {
            int ring = this.ring(x, z);
            if (ring == 5 || ring == 7) {
                return false;                   // nicht in den Bögen zum Hof, nicht in den Türen der Kammern
            }
            if (ring != 6) {
                return true;
            }
            if (Math.abs(x) == 6 && Math.abs(z) == 6) {
                return false;
            }
            int along = Math.abs(x) == 6 ? z : x;
            return !(along == -5 || along == -2 || along == 2 || along == 5);
        }

        /** Steht neben (x, z) (auch schräg) etwas aus den Kammern – eine Truhe, ein Fass, ein Webstuhl, Heu, ein Kessel? */
        boolean besideGoods(int x, int z) {
            for (int[] g : GOODS) {
                if (Math.abs(g[0] - x) <= 1 && Math.abs(g[1] - z) <= 1) {
                    return true;
                }
            }
            return false;
        }

        /** Steht (x, z) vor oder hinter einer Tür zwischen Laubengang und Kammer? */
        boolean doorway(int x, int z) {
            for (Direction d : Direction.Plane.HORIZONTAL) {
                for (int s : new int[] {-6, 0, 6}) {
                    for (int r : new int[] {6, 8}) {
                        if (x == d.getStepX() * r + (d.getAxis() == Direction.Axis.Z ? s : 0)
                                && z == d.getStepZ() * r + (d.getAxis() == Direction.Axis.X ? s : 0)) {
                            return true;
                        }
                    }
                }
            }
            return false;
        }

        /**
         * Flugsand in Kammern, Gang und Hof; Schutt an der eingestürzten Ecke. Vor und hinter den Türen der Kammern bleibt der
         * Weg frei, und Haufen (zwei hoch, über die man nicht springt) liegen nur an der Außenmauer.
         */
        void sand() {
            for (int x = -HALF + 1; x <= HALF - 1; x++) {
                for (int z = -HALF + 1; z <= HALF - 1; z++) {
                    if (!this.b.get(x, 1, z).isAir()) {
                        continue;
                    }
                    if (Math.abs(x) <= 2 && Math.abs(z) <= 2 || this.doorway(x, z) || !this.sandy(x, z)) {
                        continue;
                    }
                    float n = this.b.noise(x, 41, z);
                    boolean nearWall = this.ring(x, z) >= 9 || this.ring(x, z) == 6;
                    // in den Kammern nur an der Außenmauer – und nie neben einer Truhe, einem Webstuhl oder Fass: sonst käme
                    // man nur mit einem Sprung auf den Sandhaufen an sie heran
                    boolean room = this.ring(x, z) >= 8;
                    boolean drift = !room || this.ring(x, z) == HALF - 1 && !this.besideGoods(x, z);
                    if (drift && n < (nearWall ? 0.3f : 0.12f)) {
                        this.b.set(x, 1, z, Blocks.SAND.defaultBlockState());
                        if (n < 0.08f && this.ring(x, z) == HALF - 1 && this.b.get(x, 2, z).isAir()) {
                            this.b.set(x, 2, z, Blocks.SAND.defaultBlockState());
                        }
                    }
                    if (x >= 6 && z <= -6 && this.b.chance(x, 42, z, 0.45f)) {
                        this.b.set(x, 1, z, this.b.chance(x, 43, z, 0.5f) ? Blocks.SANDSTONE.defaultBlockState()
                                : Blocks.SMOOTH_SANDSTONE_SLAB.defaultBlockState());
                    }
                }
            }
        }
    }
}
