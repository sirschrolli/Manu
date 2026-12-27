package io.github.sirschrolli.kingdomsatwar.worldgen.site;

import io.github.sirschrolli.kingdomsatwar.abyss.AbyssTerrain;
import io.github.sirschrolli.kingdomsatwar.registry.AbyssBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * Die Kettenfeste (seit 2.0): eine Burg aus Chaosgestein auf einem treibenden Felsen, der an vier gewaltigen Ketten von
 * Ankerfelsen hoch darüber hängt. Eine runde Ringmauer mit vier Türmen umschließt den Hof, in der Mitte steht der
 * Bergfried mit drei Geschossen: unten die Rüstkammer, darüber die Zellen mit Ketten an den Wänden, oben die Halle mit
 * dem Thron des Kettenfürsten (ein Mini-Boss, seit 2.0). Weltnähte glühen im Fels. Skelette halten Wache.
 *
 * <p>Eigene Koordinaten: y = 0 ist der Hof (Fußboden y = -1).
 */
final class ChainKeep {
    /** Halbe Kantenlänge des Bergfrieds und die Höhen seiner Geschosse (Fußböden). */
    static final int K = 4;
    static final int[] FLOORS = {-1, 5, 10};
    static final int ROOF = 15;
    /** Hier wacht der Kettenfürst: oben in der Halle vor seinem Thron, den Blick zur Treppe. */
    static final BlockPos THRONE = new BlockPos(0, FLOORS[2] + 1, -2);
    static final BlockPos CHEST = new BlockPos(-3, 0, -3);
    static final double ROCK = 12.5;

    private ChainKeep() {}

    static void register() {
        Wonders.add(new Wonders.Wonder(SiteKind.CHAIN_KEEP, "kettenfeste", "Chain Keep", "Kettenfeste", 3, Wonders.Ground.AIR, false,
                ChainKeep::plan, ChainKeep::build, origin -> piece(origin, Rotation.NONE, 0x7B21L),
                new double[][] {Wonders.view(-21, 16, 22, 0, 8, 0), Wonders.view(18, -10, -18, 0, 6, 0), Wonders.view(-6.6, 11.4, 6.6, 0, 5, 0),
                        Wonders.view(2.5, FLOORS[2] + 2.6, 2.5, 0, FLOORS[2] + 1.5, -2), Wonders.view(-2.5, FLOORS[1] + 2.6, 2.5, -2, FLOORS[1] + 1.5, -2)}));
    }

    static Optional<Structure.GenerationStub> plan(Structure.GenerationContext context, SiteTerrain terrain, long seed) {
        BlockPos origin = Kit.sky(context, terrain, seed, AbyssTerrain.BOTTOM + 40, AbyssTerrain.TOP - 50, 14, 4);
        return origin == null ? Optional.empty() : Kit.stub(piece(origin, Kit.rotation(seed), seed));
    }

    static SitePiece piece(BlockPos origin, Rotation rotation, long seed) {
        return new SitePiece(SiteKind.CHAIN_KEEP, 0, origin, rotation, seed, new int[0], SitePiece.box(origin, rotation, -18, -32, -18, 18, 38, 18));
    }

    static void build(VillageBuilder b, SitePiece piece) {
        new Keep(b).build();
    }

    private static final class Keep {
        private final VillageBuilder b;

        Keep(VillageBuilder b) {
            this.b = b;
        }

        void build() {
            for (int x = -16; x <= 16; x++) {
                for (int z = -16; z <= 16; z++) {
                    for (int y = -20; y <= 34; y++) {
                        if (!this.b.get(x, y, z).isAir()) {
                            this.b.set(x, y, z, Kit.s(Blocks.AIR));
                        }
                    }
                }
            }
            Kit.floatingRock(this.b, 0, 0, ROCK, 18, Kit.s(AbyssBlocks.POLISHED_CHAOS_STONE.base().get()), Kit.s(AbyssBlocks.CHAOS_STONE.base().get()),
                    Kit.s(AbyssBlocks.CHAOS_STONE.base().get()), Kit.s(AbyssBlocks.WORLD_SEAM.get()), 0.05f);
            this.yard();
            this.wall();
            this.keep();
            this.armory();
            this.cells();
            this.hall();
            this.chains();
            for (int[] g : new int[][] {{6, 3}, {-6, -3}}) {
                Mob guard = Kit.mob(this.b, ModEntities.SKELETON.get(), g[0], 0, g[1], Direction.SOUTH);
                if (guard != null) {
                    guard.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
                    guard.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.CHAINMAIL_HELMET));
                }
            }
            Kit.mob(this.b, ModEntities.SKELETON.get(), 0, FLOORS[1] + 1, 2, Direction.NORTH);
            DeepLair.boss(this.b, ModEntities.CHAIN_LORD.get(), THRONE.getX(), THRONE.getY(), THRONE.getZ(), 0.0, Direction.SOUTH);
        }

        private final Zier.Stoff mauer = Zier.mischung(361, AbyssBlocks.CHAOS_STONE_BRICKS.base().get(), Zier.teil(AbyssBlocks.CRACKED_CHAOS_STONE_BRICKS.get(), 0.18f),
                Zier.teil(AbyssBlocks.CHAOS_STONE.base().get(), 0.12f), Zier.teil(Blocks.POLISHED_BLACKSTONE_BRICKS, 0.14f));

        private BlockState bricks(int x, int y, int z) {
            // hier und da reißt eine Weltnaht das Mauerwerk auf
            return this.b.noise(x * 3, y * 5 + 363, z * 7) < 0.012f ? Kit.s(AbyssBlocks.WORLD_SEAM.get()) : this.mauer.at(this.b, x, y, z);
        }

        private BlockState polished() {
            return Kit.s(AbyssBlocks.POLISHED_CHAOS_STONE.base().get());
        }

        /** Der Hof: ein Pflaster aus Ziegeln und poliertem Stein, ein Weg zum Tor des Bergfrieds. */
        private void yard() {
            for (int x = -10; x <= 10; x++) {
                for (int z = -10; z <= 10; z++) {
                    double d = Math.sqrt(x * x + z * z);
                    if (d <= 10.5) {
                        this.b.set(x, -1, z, (x + z & 1) == 0 ? this.polished() : this.bricks(x, -1, z));
                    }
                }
            }
            for (int z = K + 1; z <= 10; z++) {
                this.b.set(0, -1, z, Kit.s(AbyssBlocks.CHISELED_CHAOS_STONE.get()));
            }
        }

        /** Die Ringmauer mit Zinnen und einem Tor im Süden, vier runde Türme mit Laternen. */
        private void wall() {
            for (int x = -12; x <= 12; x++) {
                for (int z = -12; z <= 12; z++) {
                    double d = Math.sqrt(x * x + z * z);
                    if (d > 10.5 || d <= 9.5) {
                        continue;
                    }
                    for (int y = 0; y <= 4; y++) {
                        this.b.set(x, y, z, this.bricks(x, y, z));
                    }
                    if ((x + z & 1) == 0) {
                        this.b.set(x, 5, z, this.bricks(x, 5, z));
                    }
                }
            }
            // das Tor
            for (int x = -1; x <= 1; x++) {
                for (int y = 0; y <= 3; y++) {
                    for (int z = 9; z <= 11; z++) {
                        this.b.set(x, y, z, Kit.s(Blocks.AIR));
                    }
                }
                this.b.set(x, 3, 10, Kit.s(Blocks.IRON_BARS));
            }
            // vier Türme
            for (int[] t : new int[][] {{7, 7}, {-7, 7}, {7, -7}, {-7, -7}}) {
                Kit.disc(this.b, t[0], t[1], 1.5, -1, this.polished());
                // seit 1.0 Beta 17: gemischtes Mauerwerk, ein Kranz aus Kragsteinen, glühende Scharten und ein spitzes Dach aus roten Ziegeln
                for (int dx = -4; dx <= 4; dx++) {
                    for (int dz = -4; dz <= 4; dz++) {
                        double d = Math.sqrt(dx * dx + dz * dz);
                        int x = t[0] + dx;
                        int z = t[1] + dz;
                        if (d <= 2.7 && d > 1.7) {
                            for (int y = 0; y <= 9; y++) {
                                boolean scharte = y >= 6 && y <= 7 && (dx == 0 || dz == 0);
                                this.b.set(x, y, z, scharte ? Kit.s(Blocks.STAINED_GLASS_PANE.pick(DyeColor.ORANGE)) : this.bricks(x, y, z));
                            }
                        } else if (d <= 1.7) {
                            this.b.set(x, 5, z, this.polished());
                            this.b.set(x, 9, z, this.polished());
                            if (d < 0.5) {
                                this.b.set(x, 6, z, Kit.s(Blocks.SHROOMLIGHT));
                            }
                        } else if (d <= 3.7 && Math.sqrt(x * x + z * z) > 7.5) {
                            this.b.set(x, 9, z, VillageBuilder.ringStair(AbyssBlocks.CHAOS_STONE_BRICKS.stairs().get(), Half.TOP, dx, dz, 3.7));
                        }
                    }
                }
                this.b.cone(t[0], t[1], 10, 3.4, Kit.s(Blocks.RED_NETHER_BRICKS), Blocks.RED_NETHER_BRICK_STAIRS);
                // ein Durchgang auf Hofhöhe
                int dx = -Integer.signum(t[0]) * 2;
                int dz = -Integer.signum(t[1]) * 2;
                for (int y = 0; y <= 1; y++) {
                    this.b.set(t[0] + dx, y, t[1], Kit.s(Blocks.AIR));
                }
            }
        }

        /** Der Bergfried: drei Geschosse über quadratischem Grundriss, Fenster, Zinnen, Treppen an der Ostwand. */
        private void keep() {
            for (int x = -K; x <= K; x++) {
                for (int z = -K; z <= K; z++) {
                    boolean edge = Math.abs(x) == K || Math.abs(z) == K;
                    boolean corner = Math.abs(x) == K && Math.abs(z) == K;
                    for (int y = 0; y <= ROOF; y++) {
                        BlockState state = Kit.s(Blocks.AIR);
                        if (edge) {
                            state = corner ? this.polished() : y == 0 ? this.polished() : this.bricks(x, y, z);
                        } else if (y == FLOORS[1] || y == FLOORS[2] || y == ROOF) {
                            state = Kit.s(Blocks.DARK_OAK_PLANKS);
                        }
                        this.b.set(x, y, z, state);
                    }
                    this.b.set(x, -1, z, this.polished());
                    // Zinnen
                    if (edge && (x + z & 1) == 0) {
                        this.b.set(x, ROOF + 1, z, this.bricks(x, ROOF + 1, z));
                    }
                }
            }
            // das Tor im Süden, schmale Fenster
            for (int y = 0; y <= 2; y++) {
                this.b.set(0, y, K, Kit.s(Blocks.AIR));
            }
            this.b.set(0, 3, K, Kit.s(Blocks.IRON_BARS));
            for (int[] w : new int[][] {{K, 0}, {-K, 0}, {0, -K}}) {
                for (int f = 1; f <= 2; f++) {
                    Kit.window(this.b, w[0], FLOORS[f] + 2, w[1], 2, Kit.s(Blocks.IRON_BARS));
                }
                Kit.window(this.b, w[0], 2, w[1], 1, Kit.s(Blocks.IRON_BARS));
            }
            // die Treppe an der Ostwand, zweiläufig: unten an der Mauer nach Norden hinauf (die unterste Stufe zur Wand gedreht –
            // geradeaus stünde man vor der Südmauer –, so betritt man sie vom Raum aus), oben daneben wieder nach Süden; die
            // oberste Stufe jedes Laufs liegt in der Decke, darüber Löcher (übereinander gebaut, stießen die Stützen des oberen
            // Laufs dem, der unten hinaufgeht, an den Kopf)
            this.flight(3, FLOORS[0], FLOORS[1], 3, Direction.NORTH, true);
            this.flight(2, FLOORS[1], FLOORS[2], -2, Direction.SOUTH, false);
            // eine Leiter durchs Dach hinaus (neben dem Erkertürmchen: In der Ecke selbst steht es über ihr)
            this.b.ladder(-2, FLOORS[2] + 1, ROOF, -3, Direction.SOUTH);
            // Banner der Feste über dem Tor
            for (int x : new int[] {-2, 0, 2}) {
                this.b.set(x, x == 0 ? 6 : 8, K + 1, Blocks.WALL_BANNER.pick(DyeColor.RED).defaultBlockState()
                        .setValue(net.minecraft.world.level.block.WallBannerBlock.FACING, Direction.SOUTH));
            }
            this.crown();
            this.b.hangingLantern(0, FLOORS[1] - 1, 0, Blocks.SOUL_LANTERN);
        }

        /**
         * Der Kopf des Bergfrieds (seit 1.0 Beta 17): Sockel und Gesimse, an den Ecken Erkertürmchen auf Kragsteinen mit spitzen roten Hauben, auf dem
         * Dach eine Feuerschale.
         */
        private void crown() {
            Block treppe = AbyssBlocks.CHAOS_STONE_BRICKS.stairs().get();
            Zier.ring(this.b, -K - 1, -K - 1, K + 1, K + 1, 0, treppe, Half.BOTTOM, (x, z) -> z > K && Math.abs(x) <= 1);
            Zier.ring(this.b, -K - 1, -K - 1, K + 1, K + 1, FLOORS[1], treppe, Half.TOP, null);
            Zier.ring(this.b, -K - 1, -K - 1, K + 1, K + 1, ROOF, treppe, Half.TOP, null);
            for (int s = -1; s <= 1; s += 2) {
                for (int t = -1; t <= 1; t += 2) {
                    int cx = s * K;
                    int cz = t * K;
                    for (int dx = -1; dx <= 1; dx++) {
                        for (int dz = -1; dz <= 1; dz++) {
                            int x = cx + dx;
                            int z = cz + dz;
                            boolean aussen = dx == s || dz == t;
                            for (int y = 11; y <= ROOF + 3; y++) {
                                if (aussen || dx == 0 && dz == 0 || y > ROOF) {
                                    this.b.set(x, y, z, y == ROOF + 2 && (dx == 0 || dz == 0) && !(dx == 0 && dz == 0) ? Kit.s(Blocks.STAINED_GLASS_PANE.pick(DyeColor.ORANGE))
                                            : y == ROOF + 2 && dx == 0 && dz == 0 ? Kit.s(Blocks.SHROOMLIGHT) : this.bricks(x, y, z));
                                }
                            }
                            if (aussen) {
                                this.b.set(x, 10, z, VillageBuilder.stairs(treppe, dx == s ? (s > 0 ? Direction.WEST : Direction.EAST)
                                        : (t > 0 ? Direction.NORTH : Direction.SOUTH), Half.TOP));
                            }
                        }
                    }
                    this.b.cone(cx, cz, ROOF + 4, 2.4, Kit.s(Blocks.RED_NETHER_BRICKS), Blocks.RED_NETHER_BRICK_STAIRS);
                }
            }
            for (int x = -1; x <= 1; x++) {
                for (int z = -1; z <= 1; z++) {
                    this.b.set(x + 1, ROOF + 1, z + 1, x == 0 && z == 0 ? Kit.s(Blocks.SHROOMLIGHT) : VillageBuilder.slab(AbyssBlocks.CHAOS_STONE_BRICKS.slab().get(),
                            SlabType.BOTTOM));
                }
            }
            Kit.campfire(this.b, 1, ROOF + 2, 1, Blocks.SOUL_CAMPFIRE, true);
        }

        /** Unten die Rüstkammer: Amboss, Schleifstein, Fässer mit Pfeilen, die Truhe der Feste. */
        private void armory() {
            Kit.chest(this.b, CHEST.getX(), CHEST.getY(), CHEST.getZ(), Direction.SOUTH, Kit.loot("chain_keep"));
            this.b.set(-2, 0, -3, Kit.s(Blocks.ANVIL));
            this.b.set(-1, 0, -3, Kit.s(Blocks.GRINDSTONE));
            Kit.barrel(this.b, -3, 0, -1, Direction.UP);
            Kit.barrel(this.b, -3, 1, -1, Direction.UP);
            Kit.barrel(this.b, -3, 0, 0, Direction.UP);
            this.b.set(1, 0, -3, Kit.s(Blocks.SMITHING_TABLE));
            this.b.set(-3, 0, 2, Kit.s(Blocks.FLETCHING_TABLE));
        }

        /**
         * Ein Lauf der Treppe in der Spalte x, von Geschoss {@code floor} zu {@code next}: die erste Stufe bei z0, jede weitere
         * eine höher und einen Block weiter in Richtung {@code up}, darunter Bretter; die oberste bündig in der Decke, über den
         * letzten Stufen ein Loch in ihr. {@code winder}: die erste Stufe ist zur Wand gedreht (man betritt sie von der Seite).
         */
        private void flight(int x, int floor, int next, int z0, Direction up, boolean winder) {
            int rise = next - floor;
            for (int i = 0; i < rise; i++) {
                int z = z0 + up.getStepZ() * i;
                int y = floor + 1 + i;
                // das Loch oben: über jeder Stufe, über der man den Kopf in die Decke stieße
                if (y + 3 >= next && i < rise - 1) {
                    this.b.set(x, next, z, Kit.s(Blocks.AIR));
                }
                this.b.set(x, y, z, VillageBuilder.stairs(Blocks.DARK_OAK_STAIRS, winder && i == 0 ? Direction.EAST : up, Half.BOTTOM));
                for (int yy = floor + 1; yy < y; yy++) {
                    this.b.set(x, yy, z, Kit.s(Blocks.DARK_OAK_PLANKS));
                }
            }
        }

        /** In der Mitte die Zellen: Gitter, Ketten an den Wänden, Gebeine. */
        private void cells() {
            int y = FLOORS[1] + 1;
            for (int z = -3; z <= -1; z++) {
                this.b.set(-1, y, z, Kit.s(Blocks.IRON_BARS));
                this.b.set(-1, y + 1, z, Kit.s(Blocks.IRON_BARS));
                this.b.set(-1, y + 2, z, Kit.s(Blocks.IRON_BARS));
            }
            for (int x = -3; x <= -1; x++) {
                this.b.set(x, y, 0, Kit.s(Blocks.IRON_BARS));
                this.b.set(x, y + 1, 0, Kit.s(Blocks.IRON_BARS));
                this.b.set(x, y + 2, 0, Kit.s(Blocks.IRON_BARS));
            }
            this.b.set(-2, y, 0, Kit.s(Blocks.AIR));
            this.b.set(-2, y + 1, 0, Kit.s(Blocks.AIR));
            for (int yy = y + 1; yy <= FLOORS[2] - 1; yy++) {
                this.b.set(-3, yy, -3, Kit.s(Blocks.IRON_CHAIN));
                this.b.set(-3, yy, -1, Kit.s(Blocks.IRON_CHAIN));
            }
            this.b.set(-2, y, -2, Blocks.SKELETON_SKULL.defaultBlockState().setValue(SkullBlock.ROTATION, 4));
            Kit.lootBarrel(this.b, -3, y, -2, Kit.loot("chain_keep_cell"));
            Kit.cobwebs(this.b, -3, y + 1, -3, -2, y + 3, -1, 0.25f);
        }

        /** Oben die Halle: ein roter Läufer zum Thron, der Thron aus gemeißeltem Chaosgestein, Kerzen, die Schatztruhe. */
        private void hall() {
            int y = FLOORS[2] + 1;
            for (int z = -2; z <= 3; z++) {
                this.b.set(0, y, z, Kit.s(Blocks.CARPET.pick(DyeColor.RED)));
            }
            this.b.set(0, y, -3, Kit.s(AbyssBlocks.CHISELED_CHAOS_STONE.get()));
            this.b.set(0, y + 1, -3, Kit.s(AbyssBlocks.CHISELED_CHAOS_STONE.get()));
            this.b.set(-1, y, -3, VillageBuilder.stairs(AbyssBlocks.CHAOS_STONE_BRICKS.stairs().get(), Direction.EAST, Half.BOTTOM));
            this.b.set(1, y, -3, VillageBuilder.stairs(AbyssBlocks.CHAOS_STONE_BRICKS.stairs().get(), Direction.WEST, Half.BOTTOM));
            this.b.set(0, y + 2, -3, Kit.s(AbyssBlocks.WORLD_SEAM.get()));
            Kit.chest(this.b, -3, y, -3, Direction.EAST, Kit.loot("chain_keep_hoard"));
            Kit.candles(this.b, 2, y, -3, Blocks.DYED_CANDLE.pick(DyeColor.RED), 3, true);
            Kit.candles(this.b, -3, y, -2, Blocks.DYED_CANDLE.pick(DyeColor.RED), 3, true);        // (nicht vor dem Thron wie rechts: dort lehnt die Leiter)
            for (int x : new int[] {-3, 3}) {
                for (int yy = y; yy <= y + 3; yy++) {
                    this.b.set(x, yy, 3, Kit.s(Blocks.IRON_CHAIN));
                }
            }
        }

        /** Die Ketten: von den Türmen hinauf zu vier Ankerfelsen hoch über der Feste. */
        private void chains() {
            for (int[] t : new int[][] {{7, 7}, {-7, 7}, {7, -7}, {-7, -7}}) {
                int ax = t[0] + Integer.signum(t[0]) * 2;
                int az = t[1] + Integer.signum(t[1]) * 2;
                int anchor = 34;
                this.anchor(ax, anchor, az);
                // seit 1.0 Beta 17 Glieder so groß wie Türen, aus rostigem Kupfer (vorher dünne Eisenketten, die man kaum sah)
                Zier.riesenkette(this.b, t[0], 17, anchor - 1, t[1], Zier.mischung(365, Blocks.CUT_COPPER.waxed().exposed(), Zier.teil(Blocks.CUT_COPPER.waxed().weathered(), 0.3f)));
            }
            Zier.unterseite(this.b, 11.0, -22, 0.05f, 0.0f, Blocks.SOUL_LANTERN.defaultBlockState().setValue(net.minecraft.world.level.block.LanternBlock.HANGING, true), 367);
            // an der Ringmauer hängen Ketten herab
            for (int[] k : new int[][] {{11, 3}, {11, -3}, {-11, 3}, {-11, -3}, {3, -11}, {-3, -11}}) {
                this.b.set(k[0], 3, k[1], VillageBuilder.stairs(AbyssBlocks.CHAOS_STONE_BRICKS.stairs().get(), Math.abs(k[0]) == 11 ? (k[0] > 0 ? Direction.WEST : Direction.EAST)
                        : Direction.SOUTH, Half.TOP));
                for (int y = 0; y <= 2; y++) {
                    this.b.set(k[0], y, k[1], Kit.s(Blocks.IRON_CHAIN));
                }
            }
        }

        /** Ein Ankerfels: ein kleiner Brocken aus Chaosgestein mit einer Weltnaht, unten ein Ring für die Kette. */
        private void anchor(int cx, int cy, int cz) {
            for (int x = -3; x <= 3; x++) {
                for (int z = -3; z <= 3; z++) {
                    for (int y = -3; y <= 2; y++) {
                        double d = Math.sqrt(x * x + z * z * 1.0 + (y + 0.5) * (y + 0.5) * 1.6);
                        if (d <= 3.0 + (this.b.noise(cx + x, cy + y, cz + z) - 0.5) * 0.8) {
                            this.b.set(cx + x, cy + y, cz + z, this.b.chance(cx + x, cy + y, cz + z, 0.08f) ? Kit.s(AbyssBlocks.WORLD_SEAM.get())
                                    : Kit.s(AbyssBlocks.CHAOS_STONE.base().get()));
                        }
                    }
                }
            }
        }
    }
}
