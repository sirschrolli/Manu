package io.github.sirschrolli.kingdomsatwar.worldgen.site;

import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.ShadowBlocks;
import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * Der Mondbrunnen (seit 2.0): ein Stufenbrunnen der Umbrer – eine quadratische Grube, deren Wände in neun Stufen zu einem
 * stillen Wasser hinabführen, das Stufenmuster aus poliertem Schattenstein, Ziegeln und Bändern aus gemeißeltem Stein,
 * gekerbt von kleinen Zierstufen. In der Mitte jeder Seite eine breite Treppe hinab, auf halber Tiefe Absätze mit
 * Opferschalen und der Truhe. Um die Grube ein gepflasterter Platz mit Brüstung, an den Ecken vier Pavillons mit
 * Mondlaternen. Auf dem Grund leuchtet Nachtkristall; Glimmermoos überwächst manche Stufe. Glimmerfalter umschwirren das Licht.
 *
 * <p>Seit 1.0 Beta 18 steht im Norden das Mondtor: ein siebzehn Blöcke hoher Ring aus Mondsilber und Schattenstein, durch dessen runde Öffnung
 * man auf den Brunnen schaut (das Wahrzeichen; vorher ein schmales Tor mit einer Sichel). Die Pavillons haben zwei Dächer übereinander, im
 * Pflaster am Eingang liegen die Mondphasen, und zwei alte Schattenbäume beugen sich über den Platz.
 *
 * <p>Eigene Koordinaten: y = 0 ist der Platz (Fußboden y = -1); die Grube liegt um (0, 0, 0).
 */
final class MoonWell {
    /** Halbe Kantenlänge der Grube (Ring 0 … HALF von der Mitte bis zum Rand). */
    static final int HALF = 9;
    /** Der Ring am Ufer: bis zu ihm reichen die Treppen, innerhalb steht das Wasser. */
    static final int SHORE = 3;
    static final BlockPos CHEST = new BlockPos(-5, -5, -5);
    static final double PAD = 18.5;

    private MoonWell() {}

    static void register() {
        Wonders.add(new Wonders.Wonder(SiteKind.MOON_WELL, "mondbrunnen", "Moon Well", "Mondbrunnen", 3, Wonders.Ground.LAND, false,
                MoonWell::plan, MoonWell::build, origin -> piece(origin, Rotation.NONE, 0x5A11L),
                new double[][] {Wonders.view(-16, 10, 17, 0, -4, 0), Wonders.view(0.5, -1.4, 7.5, -1, -7, -1), Wonders.view(8, 6, 21, 0, 4, -13),
                        Wonders.view(-15.5, 2.2, 15.5, -12, 2, 12), Wonders.view(1, -3.4, -1, -5, -5, -5)}));
    }

    static Optional<Structure.GenerationStub> plan(Structure.GenerationContext context, SiteTerrain terrain, long seed) {
        BlockPos origin = Kit.land(context, terrain, 13, 4);
        return origin == null ? Optional.empty() : Kit.stub(piece(origin, Kit.rotation(seed), seed));
    }

    static SitePiece piece(BlockPos origin, Rotation rotation, long seed) {
        int r = (int) PAD + 5;
        return new SitePiece(SiteKind.MOON_WELL, 0, origin, rotation, seed, new int[0], SitePiece.box(origin, rotation, -r, -16, -r, r, 18, r));
    }

    static void build(VillageBuilder b, SitePiece piece) {
        new Well(b).build();
    }

    private static final class Well {
        private final VillageBuilder b;

        Well(VillageBuilder b) {
            this.b = b;
        }

        void build() {
            Kit.pad(this.b, PAD, Kit.s(ShadowBlocks.SHADOW_GRASS.get()), Kit.s(ShadowBlocks.SHADOW_SOIL.get()), 12);
            this.plaza();
            this.pit();
            this.flights();
            this.landings();
            this.pavilions();
            this.gate();
            this.greenery();
            Kit.mob(this.b, ModEntities.GLIMMER_MOTH.get(), 12, 1, 12, Direction.WEST);
            Kit.mob(this.b, ModEntities.GLIMMER_MOTH.get(), -2, -6, 3, Direction.NORTH);
        }

        private BlockState polished() {
            return Kit.s(ShadowBlocks.POLISHED_SHADOW_STONE.base().get());
        }

        private BlockState bricks(int x, int y, int z) {
            return this.b.chance(x, y, z, 0.12f) ? Kit.s(ShadowBlocks.CRACKED_SHADOW_STONE_BRICKS.get()) : Kit.s(ShadowBlocks.SHADOW_STONE_BRICKS.base().get());
        }

        private BlockState chiseled() {
            return Kit.s(ShadowBlocks.CHISELED_SHADOW_STONE.get());
        }

        private BlockState pillar() {
            return ShadowBlocks.DEEP_SHADOW_STONE.get().defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y);
        }

        private BlockState lantern(boolean hanging) {
            return ShadowBlocks.MOON_LANTERN.get().defaultBlockState().setValue(LanternBlock.HANGING, hanging);
        }

        private static int ring(int x, int z) {
            return Math.max(Math.abs(x), Math.abs(z));
        }

        /** Der Fußboden des Rings m: am Rand (m = HALF) bei -2, jeder Ring nach innen einen Block tiefer. */
        private static int floorAt(int m) {
            return m - HALF - 2;
        }

        /** Gehört (x, z) zu einer der vier großen Treppen (in der Mitte jeder Seite, drei breit, vom Rand bis ans Ufer)? */
        private static boolean flight(int x, int z) {
            int m = ring(x, z);
            return m <= HALF && m >= SHORE && (Math.abs(x) <= 1 && Math.abs(z) == m || Math.abs(z) <= 1 && Math.abs(x) == m);
        }

        /** Die Richtung von der Mitte weg (zur Kante der Stufe hin): so steigen die Treppen nach außen an. */
        private static Direction outward(int x, int z) {
            if (Math.abs(x) >= Math.abs(z)) {
                return x >= 0 ? Direction.EAST : Direction.WEST;
            }
            return z >= 0 ? Direction.SOUTH : Direction.NORTH;
        }

        /** Der Platz um die Grube: Pflaster aus poliertem Schattenstein mit einem Rautenmuster aus Ziegeln, die Brüstung am Rand. */
        private void plaza() {
            for (int x = -13; x <= 13; x++) {
                for (int z = -13; z <= 13; z++) {
                    int m = ring(x, z);
                    if (m <= HALF) {
                        continue;
                    }
                    boolean band = m == HALF + 1 || m == 13 || (x + z) % 4 == 0 && (x - z) % 4 == 0;
                    this.b.set(x, -1, z, band ? this.bricks(x, -1, z) : this.polished());
                    for (int y = 0; y <= 10; y++) {
                        this.b.set(x, y, z, Kit.s(Blocks.AIR));
                    }
                }
            }
            // die Brüstung: Mauer aus Schattensteinziegeln mit Pfosten und Laternen, an den Treppen offen
            BlockState wall = Kit.s(ShadowBlocks.SHADOW_STONE_BRICKS.wall() != null ? ShadowBlocks.SHADOW_STONE_BRICKS.wall().get() : Blocks.DEEPSLATE_BRICK_WALL);
            for (int x = -HALF - 1; x <= HALF + 1; x++) {
                for (int z = -HALF - 1; z <= HALF + 1; z++) {
                    if (ring(x, z) != HALF + 1 || Math.abs(x) <= 1 || Math.abs(z) <= 1) {
                        continue;
                    }
                    boolean post = Math.abs(x) == HALF + 1 && Math.abs(z) % 4 == 2 || Math.abs(z) == HALF + 1 && Math.abs(x) % 4 == 2;
                    this.b.set(x, 0, z, post ? this.chiseled() : wall);
                    if (post) {
                        this.b.set(x, 1, z, this.lantern(false));
                    }
                }
            }
            // die Mondphasen im Pflaster vor der südlichen Treppe: Neumond, zunehmend, voll, abnehmend, Neumond
            BlockState hell = Kit.s(ShadowBlocks.MOONSILVER_BLOCK.get());
            for (int k = -2; k <= 2; k++) {
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = 0; dz <= 2; dz++) {
                        boolean licht = k == 0 || k == -1 && dx >= 0 || k == 1 && dx <= 0;
                        this.b.set(k * 4 + dx, -1, 11 + dz, licht ? hell : this.pillar());
                    }
                }
            }
            // der Rand des Platzes: eine flache Stufe, damit er sich vom Gras abhebt
            Zier.ring(this.b, -14, -14, 14, 14, -1, ShadowBlocks.SHADOW_STONE_BRICKS.stairs().get(), Half.BOTTOM, null);
        }

        /** Die Grube: Ring um Ring eine Stufe tiefer, das Muster der Stufen, die Zierstufen, unten das Wasser. */
        private void pit() {
            for (int x = -HALF; x <= HALF; x++) {
                for (int z = -HALF; z <= HALF; z++) {
                    int m = ring(x, z);
                    int floor = floorAt(m);
                    for (int y = floor - 3; y < floor; y++) {
                        this.b.set(x, y, z, Kit.s(ShadowBlocks.SHADOW_STONE.base().get()));
                    }
                    // abwechselnd polierter Stein und Ziegel, jeder dritte Ring ein Band aus gemeißeltem Stein, hier und da Glimmermoos
                    BlockState step = m % 3 == 0 ? this.chiseled() : m % 2 == 0 ? this.polished() : this.bricks(x, floor, z);
                    if (m > SHORE && !flight(x, z) && Zier.fleck(this.b, x, floor, z, 2.8, 43) < 0.16f) {
                        step = Kit.s(ShadowBlocks.GLIMMER_MOSS.get());
                    }
                    this.b.set(x, floor, z, step);
                    for (int y = floor + 1; y <= 10; y++) {
                        this.b.set(x, y, z, Kit.s(Blocks.AIR));
                    }
                    if (m < SHORE) {
                        // das Wasser: bis auf die Höhe des Ufers
                        for (int y = floor + 1; y <= floorAt(SHORE); y++) {
                            this.b.set(x, y, z, Kit.s(Blocks.WATER));
                        }
                    } else if (!flight(x, z) && this.zigzag(x, z, m)) {
                        this.b.set(x, floor + 1, z, VillageBuilder.stairs(ShadowBlocks.POLISHED_SHADOW_STONE.stairs().get(), outward(x, z), Half.BOTTOM));
                    }
                }
            }
            // am Grund leuchtet Nachtkristall, ringsum Mondsilber
            int bottom = floorAt(0);
            this.b.set(0, bottom, 0, Kit.s(ShadowBlocks.NIGHT_CRYSTAL.get()));
            for (int x = -1; x <= 1; x++) {
                for (int z = -1; z <= 1; z++) {
                    if (x != 0 || z != 0) {
                        this.b.set(x, floorAt(Math.max(Math.abs(x), Math.abs(z))), z, Kit.s(ShadowBlocks.MOONSILVER_BLOCK.get()));
                    }
                }
            }
        }

        /** Ob auf diesem Ring an dieser Stelle eine Zierstufe sitzt: auf jedem zweiten Ring alle vier Blöcke, versetzt. */
        private boolean zigzag(int x, int z, int m) {
            int along = Math.abs(x) == m ? z : x;
            return m % 2 == 0 && Math.floorMod(along + m, 4) == 0 && Math.abs(along) < m && Math.abs(along) > 1;
        }

        /** Die großen Treppen: auf jedem Ring der Treppenbahn eine Stufe, die zum nächsten Ring hinauf ansteigt. */
        private void flights() {
            for (int x = -HALF; x <= HALF; x++) {
                for (int z = -HALF; z <= HALF; z++) {
                    if (flight(x, z)) {
                        this.b.set(x, floorAt(ring(x, z)) + 1, z, VillageBuilder.stairs(ShadowBlocks.SHADOW_STONE_BRICKS.stairs().get(), outward(x, z), Half.BOTTOM));
                    }
                }
            }
        }

        /** Die Absätze auf halber Tiefe: an den Ecken die Truhe, Opferschalen und Kerzen; Laternen auf den Stufen. */
        private void landings() {
            int c = Math.abs(CHEST.getX());
            int y = floorAt(c) + 1;
            Kit.chest(this.b, CHEST.getX(), y, CHEST.getZ(), Direction.SOUTH, Kit.loot("moon_well"));
            this.b.set(c, y, c, Kit.s(Blocks.WATER_CAULDRON));
            this.b.set(-c, y, c, Kit.s(Blocks.WATER_CAULDRON));
            // ein kleiner Opferstein (auf einer halben Stufe fänden die Kerzen keinen Halt)
            this.b.set(c, y, -c, this.polished());
            Kit.candles(this.b, c, y + 1, -c, Blocks.CANDLE, 3, true);
            for (int m : new int[] {7, 4}) {
                int yy = floorAt(m) + 1;
                for (int[] p : new int[][] {{m, 2}, {-m, -2}, {2, -m}, {-2, m}}) {
                    if (this.b.get(p[0], yy, p[1]).isAir()) {
                        this.b.set(p[0], yy, p[1], this.lantern(false));
                    }
                }
            }
        }

        /** Vier Pavillons an den Ecken des Platzes: Säulen aus Tiefschattenstein mit Kapitellen, zwei Dächer übereinander, dazwischen leuchtet Nachtkristall. */
        private void pavilions() {
            net.minecraft.world.level.block.Block stairs = ShadowBlocks.SHADOW_STONE_BRICKS.stairs().get();
            for (int sx = -1; sx <= 1; sx += 2) {
                for (int sz = -1; sz <= 1; sz += 2) {
                    int cx = sx * 12;
                    int cz = sz * 12;
                    for (int px = -2; px <= 2; px += 4) {
                        for (int pz = -2; pz <= 2; pz += 4) {
                            int x = cx + px;
                            int z = cz + pz;
                            Zier.fuss(this.b, x, -2, z, 6, Zier.rein(this.chiseled()));
                            this.b.set(x, -1, z, this.chiseled());
                            this.b.set(x, 0, z, this.chiseled());
                            for (int y = 1; y <= 3; y++) {
                                this.b.set(x, y, z, this.pillar());
                            }
                            // Kapitelle: Kragsteine nach innen
                            this.b.set(x - Integer.signum(px), 3, z, VillageBuilder.stairs(stairs, px < 0 ? Direction.WEST : Direction.EAST, Half.TOP));
                            this.b.set(x, 3, z - Integer.signum(pz), VillageBuilder.stairs(stairs, pz < 0 ? Direction.NORTH : Direction.SOUTH, Half.TOP));
                        }
                    }
                    this.b.set(cx, -1, cz, Kit.s(ShadowBlocks.MOONSILVER_BLOCK.get()));
                    this.b.hipRoof(cx - 3, cz - 3, cx + 3, cz + 3, 4, stairs, this.polished());
                    for (int x = cx - 2; x <= cx + 2; x++) {
                        for (int z = cz - 2; z <= cz + 2; z++) {
                            this.b.set(x, 4, z, x == cx && z == cz ? this.polished() : VillageBuilder.slab(ShadowBlocks.SHADOW_STONE_BRICKS.slab().get(), SlabType.TOP));
                        }
                    }
                    // die Laterne auf dem Dach: vier kurze Pfosten um einen Nachtkristall, darüber das zweite Dach
                    for (int x = cx - 1; x <= cx + 1; x++) {
                        for (int z = cz - 1; z <= cz + 1; z++) {
                            boolean ecke = x != cx && z != cz;
                            this.b.set(x, 6, z, this.polished());
                            for (int y = 7; y <= 8; y++) {
                                this.b.set(x, y, z, ecke ? this.pillar() : x == cx && z == cz ? Kit.s(ShadowBlocks.NIGHT_CRYSTAL.get()) : Kit.s(Blocks.AIR));
                            }
                        }
                    }
                    int top = this.b.hipRoof(cx - 2, cz - 2, cx + 2, cz + 2, 9, stairs, this.polished());
                    this.b.set(cx, 9, cz, this.polished());
                    this.b.set(cx, top + 1, cz, this.chiseled());
                    this.b.set(cx, top + 2, cz, this.lantern(false));
                    this.b.set(cx, 3, cz, this.lantern(true));
                }
            }
        }

        /**
         * Das Mondtor im Norden (seit 1.0 Beta 18): ein gewaltiger Ring, innen Mondsilber, außen Schattenstein, zwei Blöcke stark, unten im Boden
         * versenkt. Durch die runde Öffnung (elf Blöcke weit) geht man auf den Platz; oben hängen Laternen an Ketten, zu beiden Seiten
         * läuft eine Mauer in Stufen zu den Pavillons aus.
         */
        private void gate() {
            int cy = 6;
            BlockState silber = Kit.s(ShadowBlocks.MOONSILVER_BLOCK.get());
            for (int x = -9; x <= 9; x++) {
                for (int y = -3; y <= 15; y++) {
                    double r = Math.sqrt(x * x + (y - cy) * (y - cy));
                    if (r > 8.4) {
                        continue;
                    }
                    for (int z = -14; z <= -13; z++) {
                        if (r < 5.9) {
                            if (y >= 0) {
                                this.b.set(x, y, z, Kit.s(Blocks.AIR));
                            } else if (y == -1) {
                                this.b.set(x, y, z, this.polished());
                            }
                            continue;
                        }
                        this.b.set(x, y, z, r < 6.8 ? silber : r < 7.6 ? this.polished() : this.bricks(x, y, z));
                    }
                    // Knäufe auf dem Ring, je einer alle 30 Grad, vorn und hinten
                    double a = Math.atan2(y - cy, x) / (Math.PI / 6.0);
                    if (r >= 6.8 && r < 7.8 && y >= 1 && Math.abs(a - Math.round(a)) < 0.13) {
                        this.b.set(x, y, -12, this.chiseled());
                        this.b.set(x, y, -15, this.chiseled());
                    }
                }
            }
            for (int x = -3; x <= 3; x += 3) {
                this.b.set(x, 11, -13, Kit.s(Blocks.IRON_CHAIN));
                if (x == 0) {
                    this.b.set(x, 10, -13, Kit.s(Blocks.IRON_CHAIN));
                }
                this.b.set(x, x == 0 ? 9 : 10, -13, this.lantern(true));
            }
            // die Mauern zu den Pavillons
            for (int s = -1; s <= 1; s += 2) {
                for (int ax = 7; ax <= 10; ax++) {
                    int x = s * ax;
                    int h = 6 - (ax - 7);
                    for (int z = -14; z <= -13; z++) {
                        for (int y = 0; y < h; y++) {
                            if (this.b.get(x, y, z).isAir()) {
                                this.b.set(x, y, z, y == h - 1 ? this.chiseled() : this.bricks(x, y, z));
                            }
                        }
                        if (this.b.get(x, h, z).isAir()) {
                            this.b.set(x, h, z, VillageBuilder.stairs(ShadowBlocks.SHADOW_STONE_BRICKS.stairs().get(), s < 0 ? Direction.EAST : Direction.WEST, Half.BOTTOM));
                        }
                    }
                }
            }
        }

        /** Grün am Rand des Platzes: Sternblüten, Mondfarn und Schattensprossen in Gruppen, dazu zwei alte Schattenbäume. */
        private void greenery() {
            Zier.Stoff holz = Zier.rein(ShadowBlocks.SHADOW_WOOD.get());
            Zier.Stoff laub = Zier.rein(Zier.laub(ShadowBlocks.SHADOW_LEAVES.get()));
            Zier.altbaum(this.b, -17, 0, -3, 7, 4.6, holz, laub, null, 45);
            Zier.altbaum(this.b, 17, 0, 5, 6, 4.2, holz, laub, null, 47);
            for (int x = -19; x <= 19; x++) {
                for (int z = -19; z <= 19; z++) {
                    int m = ring(x, z);
                    if (m < 15 || Math.abs(x) <= 2 && z > 0 || !this.b.here(x, 0, z) || !this.b.chance(x, 41, z, 0.3f)) {
                        continue;
                    }
                    int y = Kit.groundAt(this.b, x, z, 6);
                    if (y == Integer.MIN_VALUE || !this.b.get(x, y, z).isAir()) {
                        continue;
                    }
                    float p = Zier.fleck(this.b, x, 0, z, 3.6, 42);
                    BlockState plant = Kit.s(p < 0.3f ? ShadowBlocks.STAR_BLOSSOM.get() : p < 0.5f ? ShadowBlocks.PALE_GRASS.get() : ShadowBlocks.SHADOW_SPROUTS.get());
                    if (plant.canSurvive(this.b.level, this.b.world(x, y, z))) {
                        Kit.plant(this.b, x, y, z, plant);
                    }
                }
            }
        }
    }
}
