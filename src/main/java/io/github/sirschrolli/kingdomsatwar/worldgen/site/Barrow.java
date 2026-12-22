package io.github.sirschrolli.kingdomsatwar.worldgen.site;

import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * Das Hünengrab (seit 2.0): ein grasbewachsener Grabhügel, umringt von einem Kreis stehender Steine – manche umgestürzt.
 * Vorn ein Tor aus zwei Findlingen und einem Deckstein; ein Gang aus Steinplatten führt hinab in die Grabkammer des alten
 * Fürsten. Dort liegen seine Gebeine auf einer steinernen Bahre zwischen Kerzen und Urnen, an seinen Füßen der Grabschatz,
 * in den Nischen Schädel und Krüge – und in der Wand hinter ihm schläft etwas, das die Toten weckt.
 *
 * <p>Seit 1.0 Beta 18: Auf dem Hügel krallt sich ein uralter Baum fest (man sieht ihn von weitem), Randsteine fassen den Fuß ein, vor dem Tor
 * öffnen sich zwei Reihen aufrechter Steine wie Arme zu einem Vorhof, und im Steinkreis tragen drei Steinpaare noch ihre Decksteine.
 *
 * <p>Eigene Koordinaten: Mitte des Hügels bei (0, 0, 0), y = 0 ist der erste freie Block über dem Boden; vorn (+z) das Tor.
 */
final class Barrow {
    /** Die Kammer: x -3..3, z -4..2, Fußboden auf y = -3 (man steht auf -2), Decke auf y = 3. */
    static final int FLOOR = -3;
    static final double MOUND = 10.5;
    static final double RING = 14.5;
    static final BlockPos HOARD = new BlockPos(0, -2, 2);
    static final BlockPos SPAWNER = new BlockPos(0, -2, -5);

    private Barrow() {}

    static void register() {
        Wonders.add(new Wonders.Wonder(SiteKind.BARROW, "huenengrab", "Barrow", "Hünengrab", 3, Wonders.Ground.LAND, false,
                Barrow::plan, Barrow::build, origin -> piece(origin, Rotation.NONE, 0xBA22L),
                new double[][] {Wonders.view(-16, 8, 18, 0, 2, 0), Wonders.view(0.5, 1, 17, 0.5, 0.5, 6), Wonders.view(0.5, -1.4, 4, 0, -1.5, -3),
                        Wonders.view(2.5, -1, 1.5, -1, -1.5, -3)}));
    }

    static Optional<Structure.GenerationStub> plan(Structure.GenerationContext context, SiteTerrain terrain, long seed) {
        BlockPos origin = Kit.land(context, terrain, 12, 4);
        return origin == null ? Optional.empty() : Kit.stub(piece(origin, Kit.rotation(seed), seed));
    }

    static SitePiece piece(BlockPos origin, Rotation rotation, long seed) {
        int r = (int) RING + 3;
        // (seit 1.0 Beta 18 höher: auf dem Hügel steht ein alter Baum)
        return new SitePiece(SiteKind.BARROW, 0, origin, rotation, seed, new int[0], SitePiece.box(origin, rotation, -r, FLOOR - 3, -r, r, 21, r));
    }

    static void build(VillageBuilder b, SitePiece piece) {
        new Grave(b).build();
    }

    private static final class Grave {
        private final VillageBuilder b;

        Grave(VillageBuilder b) {
            this.b = b;
        }

        void build() {
            this.ground();
            this.mound();
            this.chamber();
            this.passage();
            this.portal();
            this.stones();
            this.growth();
        }

        /** Der Stein der Findlinge: Tuff, unten bemoost, in Flecken Andesit und Bruchstein. */
        private static final Zier.Stoff FINDLING = Zier.verlauf(Zier.mischung(17, Blocks.TUFF, Zier.teil(Blocks.MOSSY_COBBLESTONE, 0.42f),
                Zier.teil(Blocks.ANDESITE, 0.2f)), Zier.mischung(18, Blocks.TUFF, Zier.teil(Blocks.ANDESITE, 0.3f), Zier.teil(Blocks.COBBLESTONE, 0.14f),
                Zier.teil(Blocks.MOSSY_COBBLESTONE, 0.08f)), 0, 4);

        private BlockState megalith(int x, int y, int z) {
            return FINDLING.at(this.b, x, y, z);
        }

        private BlockState wall(int x, int y, int z) {
            return Kit.weathered(this.b, x, y, z, Kit.s(Blocks.STONE_BRICKS), Kit.s(Blocks.MOSSY_STONE_BRICKS), 0.35f, Kit.s(Blocks.CRACKED_STONE_BRICKS),
                    0.2f);
        }

        /** Unter Hügel und Steinkreis: Bäume fort, Senken aufgefüllt. */
        private void ground() {
            int r = (int) RING + 2;
            for (int x = -r; x <= r; x++) {
                for (int z = -r; z <= r; z++) {
                    double d = Math.sqrt(x * x + z * z);
                    if (d > RING + 1.5) {
                        continue;
                    }
                    for (int y = 0; y <= 14; y++) {
                        BlockState old = this.b.get(x, y, z);
                        if (old.is(BlockTags.LOGS) || old.is(BlockTags.LEAVES)) {
                            this.b.set(x, y, z, Kit.s(Blocks.AIR));
                        }
                    }
                    if (d <= MOUND + 1) {
                        Kit.column(this.b, x, z, Kit.s(Blocks.GRASS_BLOCK), Kit.s(Blocks.DIRT), 0);
                    }
                }
            }
        }

        /** Wie hoch der Hügel an dieser Stelle ist (0: kein Hügel): eine Kuppel, dazu ein Rücken über dem Gang, der bis an das Tor reicht. */
        private int height(int x, int z) {
            double d = Math.sqrt(x * x + z * z);
            double h = d > MOUND ? 0.0 : 6.2 * Math.sqrt(1.0 - (d / MOUND) * (d / MOUND));
            if (z >= 5 && z <= 10 && Math.abs(x) <= 5) {
                h = Math.max(h, 4.9 - x * x * 0.17);
            }
            return h <= 0.0 ? 0 : (int) Math.round(h + (Zier.fleck(this.b, x, 0, z, 3.0, 5) - 0.5) * 1.1);
        }

        /** Der Hügel: eine flache Kuppel aus Erde, oben Gras in Flecken von Moos, mit Farnen, Büschen und Blumen. */
        private void mound() {
            int r = (int) Math.ceil(MOUND);
            for (int x = -r; x <= r; x++) {
                for (int z = -r; z <= r; z++) {
                    int h = this.height(x, z);
                    if (h <= 0 || !this.b.here(x, 0, z)) {
                        continue;
                    }
                    for (int y = -1; y < h; y++) {
                        BlockState state = y == h - 1 ? Kit.s(Zier.fleck(this.b, x, 1, z, 3.4, 8) < 0.24f ? Blocks.MOSS_BLOCK : Blocks.GRASS_BLOCK)
                                : DeepLair.pick(this.b, x, y, z, 9, Kit.s(Blocks.DIRT), Kit.s(Blocks.DIRT), Kit.s(Blocks.COARSE_DIRT),
                                        Kit.s(Blocks.ROOTED_DIRT));
                        this.b.set(x, y, z, state);
                    }
                    if (this.b.chance(x, 41, z, 0.4f)) {
                        float p = Zier.fleck(this.b, x, 2, z, 3.0, 11);
                        this.b.set(x, h, z, Kit.s(p < 0.2f ? Blocks.FERN : p < 0.34f ? Blocks.BUSH : p < 0.42f ? Blocks.OXEYE_DAISY : p < 0.5f ? Blocks.POPPY
                                : Blocks.SHORT_GRASS));
                    }
                }
            }
            // Randsteine fassen den Fuß des Hügels ein, mal einer, mal zwei hoch; vor dem Tor bleibt es frei
            int k = (int) MOUND + 1;
            for (int x = -k; x <= k; x++) {
                for (int z = -k; z <= k; z++) {
                    double d = Math.sqrt(x * x + z * z);
                    if (d < MOUND - 0.4 || d > MOUND + 0.7 || z > 8 && Math.abs(x) <= 6 || this.height(x, z) > 1 || !this.b.here(x, 0, z)) {
                        continue;
                    }
                    float n = Zier.fleck(this.b, x, 3, z, 2.0, 13);
                    if (n < 0.24f) {
                        continue;
                    }
                    Zier.fuss(this.b, x, -1, z, 6, FINDLING);
                    this.b.set(x, 0, z, this.megalith(x, 0, z));
                    if (n > 0.62f) {
                        this.b.set(x, 1, z, n > 0.8f ? this.megalith(x, 1, z) : VillageBuilder.slab(Blocks.TUFF_SLAB, SlabType.BOTTOM));
                    }
                }
            }
        }

        /** Die Grabkammer: gemauert, die Bahre mit den Gebeinen, Kerzen, Urnen, Nischen, der Schatz, der Spawner in der Wand. */
        private void chamber() {
            for (int x = -4; x <= 4; x++) {
                for (int z = -5; z <= 3; z++) {
                    for (int y = FLOOR; y <= 3; y++) {
                        boolean shell = x == -4 || x == 4 || z == -5 || z == 3 || y == FLOOR || y == 3;
                        if (shell) {
                            this.b.set(x, y, z, y == FLOOR ? (this.b.chance(x, y, z, 0.3f) ? Kit.s(Blocks.COBBLESTONE) : Kit.s(Blocks.STONE_BRICKS))
                                    : y == 3 ? Kit.s(Blocks.SMOOTH_STONE) : this.wall(x, y, z));
                        } else {
                            this.b.set(x, y, z, Kit.s(Blocks.AIR));
                        }
                    }
                }
            }
            // Pfeiler aus Findlingen in den Ecken, die Decke tragen
            for (int[] c : new int[][] {{-3, -4}, {3, -4}, {-3, 2}, {3, 2}}) {
                for (int y = FLOOR + 1; y <= 2; y++) {
                    this.b.set(c[0], y, c[1], this.megalith(c[0], y, c[1]));
                }
            }
            // die Bahre mit den Gebeinen
            for (int z = -3; z <= 0; z++) {
                for (int x = -1; x <= 1; x++) {
                    this.b.set(x, -2, z, Kit.s(Blocks.POLISHED_ANDESITE));
                }
                this.b.set(0, -1, z, z == -3 ? Blocks.SKELETON_SKULL.defaultBlockState().setValue(SkullBlock.ROTATION, 0)
                        : Kit.s(Blocks.CARPET.pick(net.minecraft.world.item.DyeColor.WHITE)));
            }
            for (int[] c : new int[][] {{-1, -3}, {1, -3}, {-1, 0}, {1, 0}}) {
                Kit.candles(this.b, c[0], -1, c[1], Blocks.CANDLE, 1 + Math.floorMod(c[0] + c[1], 3), false);
            }
            Kit.chest(this.b, HOARD.getX(), HOARD.getY(), HOARD.getZ(), Direction.NORTH, Kit.loot("barrow_hoard"));
            // Urnen und Nischen an den Seiten
            for (int x : new int[] {-3, 3}) {
                for (int z = -2; z <= 0; z++) {
                    this.b.set(x, -2, z, Kit.s(z == -1 ? Blocks.DECORATED_POT : Blocks.AIR));
                    this.b.set(x + Integer.signum(x), -1, z, Kit.s(Blocks.AIR));
                    this.b.set(x + Integer.signum(x), 0, z, Kit.s(Blocks.AIR));
                }
                this.b.set(x + Integer.signum(x), -2, -1, Kit.s(Blocks.STONE_BRICK_SLAB).setValue(net.minecraft.world.level.block.SlabBlock.TYPE,
                        SlabType.TOP));
                this.b.set(x + Integer.signum(x), -1, -1, Blocks.SKELETON_SKULL.defaultBlockState().setValue(SkullBlock.ROTATION, x < 0 ? 4 : 12));
                this.b.set(x + Integer.signum(x), -1, -2, Kit.s(Blocks.DECORATED_POT));
            }
            Kit.lootBarrel(this.b, -3, -2, -3, Kit.loot("barrow"));
            // hinter der Bahre in der Wand: der Spawner, vor ihm Spinnweben
            this.b.set(SPAWNER.getX(), SPAWNER.getY() + 1, SPAWNER.getZ(), Kit.s(Blocks.AIR));
            DeepLair.spawner(this.b, SPAWNER.getX(), SPAWNER.getY(), SPAWNER.getZ(), ModEntities.SKELETON.get());
            Kit.cobwebs(this.b, -3, 1, -4, 3, 2, 2, 0.12f);
            this.b.hangingLantern(0, 2, -1, Blocks.SOUL_LANTERN);
        }

        /** Der Gang: zwischen Findlingen, unter Decksteinen, über Stufen hinauf zum Tor. */
        private void passage() {
            for (int z = 3; z <= 11; z++) {
                int floor = z <= 4 ? FLOOR : z <= 6 ? FLOOR + 1 : FLOOR + 2;
                for (int x = -2; x <= 2; x++) {
                    for (int y = floor; y <= floor + 4; y++) {
                        boolean side = x == -2 || x == 2;
                        BlockState state;
                        if (y == floor) {
                            state = side ? this.megalith(x, y, z) : Kit.s(this.b.chance(x, y, z, 0.3f) ? Blocks.COBBLESTONE : Blocks.STONE_BRICKS);
                        } else if (y == floor + 4) {
                            state = Kit.s(Blocks.POLISHED_ANDESITE);
                        } else {
                            state = side ? this.megalith(x, y, z) : Kit.s(Blocks.AIR);
                        }
                        this.b.set(x, y, z, state);
                    }
                }
            }
            for (int x = -1; x <= 1; x++) {
                this.b.set(x, FLOOR + 1, 5, VillageBuilder.stairs(Blocks.STONE_BRICK_STAIRS, Direction.SOUTH, Half.BOTTOM));
                this.b.set(x, FLOOR + 2, 7, VillageBuilder.stairs(Blocks.STONE_BRICK_STAIRS, Direction.SOUTH, Half.BOTTOM));
            }
            Kit.cobwebs(this.b, -1, FLOOR + 3, 5, 1, FLOOR + 5, 9, 0.15f);
        }

        /**
         * Das Tor: zwei mächtige Findlinge unter einem doppelten Deckstein. Links und rechts setzen sich aufrechte Steine fort und schwingen nach
         * vorn (seit 1.0 Beta 18) – ein Vorhof, in dem man den Toten Gaben brachte: ein flacher Stein mit Krug und Kerzen neben dem Weg.
         */
        private void portal() {
            for (int s = -1; s <= 1; s += 2) {
                for (int ax = 2; ax <= 3; ax++) {
                    for (int z = 11; z <= 12; z++) {
                        Zier.fuss(this.b, s * ax, -2, z, 6, FINDLING);
                        for (int y = -1; y <= (ax == 3 && z == 12 ? 1 : 2); y++) {
                            this.b.set(s * ax, y, z, this.megalith(s * ax, y, z));
                        }
                    }
                }
                // die Arme des Vorhofs: nach außen niedriger, nach vorn geschwungen
                int[][] arm = {{4, 11, 4}, {5, 11, 3}, {6, 12, 4}, {7, 13, 2}, {8, 14, 3}, {8, 15, 1}};
                for (int[] a : arm) {
                    int x = s * a[0];
                    int h = a[2] + (s > 0 && a[0] == 6 ? -1 : 0);
                    Zier.fuss(this.b, x, -1, a[1], 8, FINDLING);
                    for (int y = 0; y < h; y++) {
                        this.b.set(x, y, a[1], this.megalith(x, y, a[1]));
                    }
                    if (this.b.chance(x, 61, a[1], 0.5f)) {
                        this.b.set(x, h, a[1], Kit.s(Blocks.MOSS_CARPET));
                    }
                }
            }
            for (int x = -4; x <= 4; x++) {
                for (int z = 11; z <= 12; z++) {
                    boolean ende = Math.abs(x) == 4;
                    if (!ende) {
                        this.b.set(x, 3, z, this.megalith(x, 5, z));
                    }
                    if (Math.abs(x) <= 3 && z == 11) {
                        this.b.set(x, 4, z, Math.abs(x) == 3 ? VillageBuilder.stairs(Blocks.TUFF_STAIRS, x < 0 ? Direction.EAST : Direction.WEST, Half.BOTTOM)
                                : this.megalith(x, 7, z));
                    } else if (Math.abs(x) <= 2 && z == 12 && this.b.chance(x, 63, z, 0.6f)) {
                        this.b.set(x, 4, z, Kit.s(Blocks.MOSS_CARPET));
                    }
                }
            }
            for (int x = -1; x <= 1; x++) {
                for (int z = 11; z <= 12; z++) {
                    for (int y = -1; y <= 2; y++) {
                        this.b.set(x, y, z, y == -1 ? Kit.s(Blocks.STONE_BRICKS) : Kit.s(Blocks.AIR));
                    }
                }
            }
            for (int x = -6; x <= 6; x++) {
                for (int z = 12; z <= 17; z++) {
                    double d = Math.abs(x) / 5.6 + Math.max(0, z - 14) * 0.28;
                    if (d > 1.0 || Math.abs(x) >= 2 && z == 12 && Math.abs(x) <= 3 || !this.b.here(x, 0, z)) {
                        continue;
                    }
                    int g = Kit.groundAt(this.b, x, z, 5);
                    if (g == Integer.MIN_VALUE || !Zier.erde(this.b.get(x, g - 1, z)) || Math.abs(x) >= 2 && !this.b.chance(x, -1, z, 0.75f)) {
                        continue;
                    }
                    if (!this.b.get(x, g, z).isAir() && !this.b.get(x, g, z).isSolid()) {
                        this.b.set(x, g, z, Kit.s(Blocks.AIR));
                    }
                    Zier.set(this.b, x, g - 1, z, Zier.steinweg());
                }
            }
            // der Gabenstein
            int g = Kit.groundAt(this.b, 4, 14, 5);
            if (g != Integer.MIN_VALUE) {
                this.b.set(4, g, 14, Kit.s(Blocks.POLISHED_TUFF));
                Kit.candles(this.b, 4, g + 1, 14, Blocks.CANDLE, 3, true);
            }
            int g2 = Kit.groundAt(this.b, 5, 14, 5);
            if (g2 != Integer.MIN_VALUE) {
                this.b.set(5, g2, 14, Kit.s(Blocks.DECORATED_POT));
            }
        }

        /**
         * Der Steinkreis: aufrechte Steine, zwei Blöcke breit, oben abgeschrägt; drei Paare tragen noch ihren Deckstein, zwei Steine liegen
         * umgestürzt im Gras. Die Oberkanten liegen auf festen Höhen über dem Platz – so passen die Hälften über Chunkgrenzen zusammen.
         */
        private void stones() {
            for (int k = 0; k < 12; k++) {
                double a = Math.toRadians(k * 30.0 + 15.0);
                double cos = Math.cos(a);
                double sin = Math.sin(a);
                int x = (int) Math.round(cos * RING);
                int z = (int) Math.round(sin * RING);
                if (z > 8 && Math.abs(x) < 9) {
                    continue;
                }
                // entlang des Kreises: die Richtung, in die der Stein breit ist
                boolean quer = Math.abs(sin) > Math.abs(cos);
                int ex = quer ? 1 : 0;
                int ez = quer ? 0 : 1;
                if (k == 4 || k == 10) {
                    for (int i = -1; i <= 2; i++) {
                        int px = x + (quer ? i : 0);
                        int pz = z + (quer ? 0 : i);
                        int ground = Kit.groundAt(this.b, px, pz, 8);
                        if (ground != Integer.MIN_VALUE) {
                            this.b.set(px, ground, pz, this.megalith(px, 0, pz));
                            this.b.set(px, ground - 1, pz, this.megalith(px, 0, pz));
                        }
                    }
                    continue;
                }
                boolean paar = k == 0 || k == 5 || k == 8;
                int h = paar ? 5 : 3 + Math.floorMod(k * 7, 3);
                this.monolith(x, z, ex, ez, h, !paar);
                if (paar) {
                    this.monolith(x + ex * 4, z + ez * 4, ex, ez, h, false);
                    for (int i = -1; i <= 6; i++) {
                        int px = x + ex * i;
                        int pz = z + ez * i;
                        this.b.set(px, h, pz, i == -1 || i == 6 ? VillageBuilder.stairs(Blocks.TUFF_STAIRS, quer ? i < 0 ? Direction.EAST : Direction.WEST
                                : i < 0 ? Direction.SOUTH : Direction.NORTH, Half.TOP) : this.megalith(px, h + 2, pz));
                        if (i > -1 && i < 6 && this.b.chance(px, h + 1, pz, 0.45f)) {
                            this.b.set(px, h + 1, pz, Kit.s(Blocks.MOSS_CARPET));
                        }
                    }
                }
            }
        }

        /** Ein aufrechter Stein, zwei Blöcke breit in Richtung (ex, ez), {@code h} hoch; {@code spitz}: oben zu einer Seite abgeschrägt. */
        private void monolith(int x, int z, int ex, int ez, int h, boolean spitz) {
            for (int i = 0; i <= 1; i++) {
                int px = x + ex * i;
                int pz = z + ez * i;
                Zier.fuss(this.b, px, -1, pz, 9, FINDLING);
                int top = h - (spitz && i == 1 ? 1 : 0);
                for (int y = 0; y < top; y++) {
                    this.b.set(px, y, pz, this.megalith(px, y, pz));
                }
                if (spitz) {
                    Direction hoch = ex != 0 ? Direction.WEST : Direction.NORTH;
                    this.b.set(px, top, pz, i == 1 ? VillageBuilder.stairs(Blocks.TUFF_STAIRS, hoch, Half.BOTTOM) : Kit.s(Blocks.MOSS_CARPET));
                }
            }
        }

        /** Der alte Baum auf dem Hügel, der Weg davor, Glühwürmchen und Kraut zwischen den Steinen. */
        private void growth() {
            Zier.altbaum(this.b, 0, this.height(0, -2), -2, 7, 5.4, Zier.mischung(19, Blocks.DARK_OAK_WOOD, Zier.teil(Blocks.OAK_WOOD, 0.3f)),
                    (bb, x, y, z) -> Zier.laub(Zier.wahl(bb, x, y, z, 21, 0.25f, Blocks.OAK_LEAVES, Blocks.AZALEA_LEAVES)), null, 23);
            Zier.kraut(this.b, MOUND + 0.5, 17.0, 0.3f, 25, (x, z) -> z > 10 && Math.abs(x) <= 3, Blocks.SHORT_GRASS, Blocks.FERN, Blocks.OXEYE_DAISY,
                    Blocks.SHORT_GRASS, Blocks.BUSH, Blocks.FIREFLY_BUSH);
        }
    }
}
