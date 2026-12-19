package io.github.sirschrolli.kingdomsatwar.worldgen.site;

import io.github.sirschrolli.kingdomsatwar.registry.FaeBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * Der Feenmarkt (seit 2.0): auf einer Blütenwiese eine gepflasterte Marktgasse mit einem Brunnen aus Mondstein in der Mitte
 * und fünf Ständen unter gestreiften Markisen – Bäckerin, Blumenstand, Tränke, Früchte und Edelsteine. An der Nordseite
 * eine kleine Bühne mit Notenblock, Musikbox und Vorhang, Laternen auf Pfählen säumen die Gasse. Feen handeln hier.
 *
 * <p>Eigene Koordinaten: y = 0 ist der Boden (Fußboden y = -1); die Gasse läuft von Westen nach Osten (z = -2 … 2).
 */
final class FaeMarket {
    static final BlockPos CHEST = new BlockPos(8, 0, -6);
    static final double PAD = 14.5;

    private FaeMarket() {}

    /** Ein Stand: Mitte x, auf welcher Seite der Gasse (-1 Norden, +1 Süden), Markisenfarben und was er feilbietet. */
    private record Stall(int cx, int side, DyeColor a, DyeColor c, int kind) {}

    static void register() {
        Wonders.add(new Wonders.Wonder(SiteKind.FAE_MARKET, "feenmarkt", "Fae Market", "Feenmarkt", 3, Wonders.Ground.LAND, false,
                FaeMarket::plan, FaeMarket::build, origin -> piece(origin, Rotation.NONE, 0x9A41L),
                new double[][] {Wonders.view(-16, 10, 14, 0, 1, 0), Wonders.view(15, 3.5, 0.5, 0, 1.5, 0), Wonders.view(-8, 2.2, 0.5, -8, 1.5, -5),
                        Wonders.view(8, 2.2, 0.5, 8, 1.5, 5), Wonders.view(0.5, 2.5, 3, 0, 1.5, -5)}));
    }

    static Optional<Structure.GenerationStub> plan(Structure.GenerationContext context, SiteTerrain terrain, long seed) {
        BlockPos origin = Kit.land(context, terrain, 12, 3);
        return origin == null ? Optional.empty() : Kit.stub(piece(origin, Kit.rotation(seed), seed));
    }

    static SitePiece piece(BlockPos origin, Rotation rotation, long seed) {
        int r = (int) PAD + 5;
        return new SitePiece(SiteKind.FAE_MARKET, 0, origin, rotation, seed, new int[0], SitePiece.box(origin, rotation, -r, -6, -r, r, 14, r));
    }

    static void build(VillageBuilder b, SitePiece piece) {
        new Market(b).build();
    }

    private static final class Market {
        private final VillageBuilder b;
        private final Kit.Wood glimmer = Kit.Wood.mod("glimmerwood", Kit.oak());

        Market(VillageBuilder b) {
            this.b = b;
        }

        void build() {
            Kit.pad(this.b, PAD, Kit.s(FaeBlocks.FAE_GRASS.get()), Kit.s(FaeBlocks.FAE_SOIL.get()), 12);
            this.street();
            this.fountain();
            Stall[] stalls = {new Stall(-8, -1, DyeColor.BROWN, DyeColor.WHITE, 0), new Stall(8, -1, DyeColor.CYAN, DyeColor.WHITE, 4),
                    new Stall(-8, 1, DyeColor.PINK, DyeColor.LIME, 1), new Stall(0, 1, DyeColor.PURPLE, DyeColor.LIGHT_BLUE, 2),
                    new Stall(8, 1, DyeColor.ORANGE, DyeColor.YELLOW, 3)};
            for (Stall stall : stalls) {
                this.stall(stall);
            }
            this.stage();
            this.lamps();
            this.meadow();
            Kit.mob(this.b, ModEntities.FAIRY.get(), -8, 0, -2, Direction.NORTH);
            Kit.mob(this.b, ModEntities.FAIRY.get(), 8, 0, 2, Direction.SOUTH);
            Kit.mob(this.b, ModEntities.FAIRY.get(), 2, 1, 0, Direction.WEST);
        }

        /** Die Gasse: Feensteinziegel mit Mondsteinbändern, an den Rändern bemoost. */
        private void street() {
            for (int x = -15; x <= 15; x++) {
                for (int z = -3; z <= 3; z++) {
                    BlockState state = Math.floorMod(x, 6) == 0 ? Kit.s(FaeBlocks.MOONSTONE_BRICKS.base().get())
                            : Math.abs(z) == 3 && this.b.chance(x, 2, z, 0.4f) ? Kit.s(FaeBlocks.MOSSY_FAESTONE_BRICKS.get())
                            : Kit.s(FaeBlocks.FAESTONE_BRICKS.base().get());
                    this.b.set(x, -1, z, state);
                }
            }
        }

        /** Der Brunnen: ein rundes Becken aus Mondsteinziegeln, Mondlilien, in der Mitte eine Säule mit Laterne. */
        private void fountain() {
            for (int x = -3; x <= 3; x++) {
                for (int z = -3; z <= 3; z++) {
                    double d = Math.sqrt(x * x + z * z);
                    if (d > 3.2) {
                        continue;
                    }
                    if (d > 2.2) {
                        this.b.set(x, -1, z, Kit.s(FaeBlocks.MOONSTONE_BRICKS.base().get()));
                        this.b.set(x, 0, z, VillageBuilder.slab(FaeBlocks.MOONSTONE_BRICKS.slab().get(), SlabType.BOTTOM));
                    } else {
                        this.b.set(x, -2, z, Kit.s(FaeBlocks.FAESTONE.base().get()));
                        this.b.set(x, -1, z, Kit.s(Blocks.WATER));
                    }
                }
            }
            for (int y = -1; y <= 2; y++) {
                this.b.set(0, y, 0, Kit.s(FaeBlocks.CHISELED_MOONSTONE.get()));
            }
            this.b.set(0, 3, 0, Kit.s(Blocks.SOUL_LANTERN));
            this.b.set(1, 0, 1, Kit.s(FaeBlocks.MOON_LILY.get()));
            this.b.set(-1, 0, -1, Kit.s(FaeBlocks.MOON_LILY.get()));
        }

        /** Ein Stand an der Gasse (x0 … x1 = cx ± 2, von der Gasse aus z = 4 … 7 tief), mit Markise und Ware. */
        private void stall(Stall s) {
            int side = s.side();
            int front = side * 4;
            int back = side * 7;
            Direction toStreet = side < 0 ? Direction.SOUTH : Direction.NORTH;
            // Pfosten
            for (int[] p : new int[][] {{s.cx() - 2, front}, {s.cx() + 2, front}, {s.cx() - 2, back}, {s.cx() + 2, back}}) {
                for (int y = 0; y <= 3; y++) {
                    this.b.set(p[0], y, p[1], this.glimmer.fence().defaultBlockState());
                }
            }
            // Boden unter dem Stand
            for (int x = s.cx() - 2; x <= s.cx() + 2; x++) {
                for (int z = Math.min(front, back); z <= Math.max(front, back); z++) {
                    this.b.set(x, -1, z, this.glimmer.planks().defaultBlockState());
                }
            }
            // die Markise: gestreift, zur Gasse hin abfallend, vorn ein Volant
            for (int x = s.cx() - 2; x <= s.cx() + 2; x++) {
                DyeColor color = Math.floorMod(x, 2) == 0 ? s.a() : s.c();
                for (int i = 0; i <= 3; i++) {
                    int z = back - side * i;
                    int y = i <= 1 ? 5 : 4;
                    this.b.set(x, y, z, i == 2 ? VillageBuilder.stairs(Blocks.WOOL_STAIRS.pick(color), toStreet.getOpposite(),
                            net.minecraft.world.level.block.state.properties.Half.BOTTOM) : Kit.s(Blocks.WOOL.pick(color)));
                }
                this.b.set(x, 4, front + side * -1, VillageBuilder.slab(Blocks.WOOL_SLAB.pick(color), SlabType.TOP));
                this.b.set(x, 4, back, Kit.s(Blocks.WOOL.pick(color)));
            }
            // die Theke vorn
            for (int x = s.cx() - 1; x <= s.cx() + 1; x++) {
                this.b.set(x, 0, front, x == s.cx() ? Kit.s(Blocks.BARREL) : this.glimmer.planks().defaultBlockState());
            }
            this.b.hangingLantern(s.cx(), 3, front + side * 1, Blocks.LANTERN);
            this.goods(s, front, back, side);
        }

        /** Was auf der Theke und im Stand liegt. */
        private void goods(Stall s, int front, int back, int side) {
            int cx = s.cx();
            int mid = front + side;
            switch (s.kind()) {
                case 0 -> { // Bäckerin
                    this.b.set(cx - 1, 1, front, Kit.s(Blocks.CAKE));
                    this.b.set(cx + 1, 1, front, Kit.s(Blocks.CAKE));
                    this.b.set(cx - 1, 0, back - side, Kit.s(Blocks.HAY_BLOCK));
                    this.b.set(cx + 1, 0, back - side, Kit.s(Blocks.SMOKER));
                    Kit.lootBarrel(this.b, cx, 0, mid + side, Kit.loot("fae_market_goods"));
                }
                case 1 -> { // Blumen
                    this.b.set(cx - 1, 1, front, Kit.s(Blocks.POTTED_ALLIUM));
                    this.b.set(cx, 1, front, Kit.s(Blocks.POTTED_PINK_TULIP));
                    this.b.set(cx + 1, 1, front, Kit.s(FaeBlocks.POTTED_GLIMMERWOOD_SAPLING.get()));
                    for (int x = cx - 1; x <= cx + 1; x++) {
                        this.b.set(x, 0, back - side, Kit.s(FaeBlocks.FAE_MOSS.get()));
                        Kit.plant(this.b, x, 1, back - side, Kit.s(x == cx ? FaeBlocks.FAE_ROSE.get() : FaeBlocks.MOONBELL.get()));
                    }
                }
                case 2 -> { // Tränke
                    this.b.set(cx - 1, 1, front, Kit.s(Blocks.BREWING_STAND));
                    this.b.set(cx + 1, 1, front, Blocks.DYED_CANDLE.pick(DyeColor.PURPLE).defaultBlockState().setValue(CandleBlock.CANDLES, 3)
                            .setValue(CandleBlock.LIT, true));
                    this.b.set(cx - 1, 0, back - side, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 2));
                    this.b.set(cx + 1, 0, back - side, Kit.s(Blocks.DECORATED_POT));
                    this.b.set(cx, 0, back - side, Kit.s(Blocks.BOOKSHELF));
                }
                case 3 -> { // Früchte
                    this.b.set(cx - 1, 1, front, Kit.s(Blocks.MELON));
                    this.b.set(cx + 1, 1, front, Kit.s(Blocks.PUMPKIN));
                    this.b.set(cx - 1, 0, back - side, Kit.s(Blocks.MELON));
                    this.b.set(cx + 1, 0, back - side, Kit.s(Blocks.PUMPKIN));
                    Kit.lootBarrel(this.b, cx, 0, back - side, Kit.loot("fae_market_goods"));
                }
                case 4 -> { // Edelsteine
                    this.b.set(cx - 1, 1, front, Blocks.AMETHYST_CLUSTER.defaultBlockState().setValue(AmethystClusterBlock.FACING, Direction.UP));
                    this.b.set(cx + 1, 1, front, Kit.s(FaeBlocks.MOONSTONE_BLOCK.get()));
                    Kit.chest(this.b, CHEST.getX(), CHEST.getY(), CHEST.getZ(), Direction.SOUTH, Kit.loot("fae_market"));
                    this.b.set(cx - 1, 0, back - side, Kit.s(Blocks.AMETHYST_BLOCK));
                    this.b.set(cx + 1, 0, back - side, Kit.s(FaeBlocks.CHISELED_MOONSTONE.get()));
                }
                default -> { // Stoffe
                    DyeColor[] colors = {DyeColor.RED, DyeColor.YELLOW, DyeColor.LIGHT_BLUE, DyeColor.MAGENTA, DyeColor.LIME};
                    for (int i = 0; i < 3; i++) {
                        this.b.set(cx - 1 + i, 1, front, Kit.s(Blocks.CARPET.pick(colors[i])));
                    }
                    for (int i = 0; i < 2; i++) {
                        this.b.set(cx - 1, i, back - side, Kit.s(Blocks.WOOL.pick(colors[i + 2])));
                        this.b.set(cx + 1, i, back - side, Kit.s(Blocks.WOOL.pick(colors[i])));
                    }
                    Kit.facing(this.b, cx, 0, back - side, Blocks.LOOM, side < 0 ? Direction.SOUTH : Direction.NORTH);
                }
            }
        }

        /** Die Bühne im Norden der Gassenmitte: ein Podest, ein Notenblock, die Musikbox, Kerzen, dahinter ein Vorhang. */
        private void stage() {
            for (int x = -2; x <= 2; x++) {
                for (int z = -7; z <= -4; z++) {
                    this.b.set(x, 0, z, z == -4 ? VillageBuilder.slab(this.glimmer.slab(), SlabType.BOTTOM) : this.glimmer.planks().defaultBlockState());
                }
                for (int y = 1; y <= 4; y++) {
                    this.b.set(x, y, -8, Kit.s(Blocks.WOOL.pick(Math.floorMod(x, 2) == 0 ? DyeColor.MAGENTA : DyeColor.PURPLE)));
                }
            }
            this.b.set(-1, 1, -6, Kit.s(Blocks.NOTE_BLOCK));
            this.b.set(1, 1, -6, Kit.s(Blocks.JUKEBOX));
            for (int x : new int[] {-2, 2}) {
                this.b.set(x, 1, -5, Blocks.DYED_CANDLE.pick(DyeColor.WHITE).defaultBlockState().setValue(CandleBlock.CANDLES, 2)
                        .setValue(CandleBlock.LIT, true));
                for (int y = 1; y <= 4; y++) {
                    this.b.set(x * 3 / 2 + (x > 0 ? 1 : -1), y, -7, this.glimmer.logY());
                }
            }
            for (int x = -4; x <= 4; x++) {
                this.b.set(x, 5, -7, this.glimmer.log(Direction.Axis.X));
            }
            this.b.hangingLantern(0, 4, -7, Blocks.LANTERN);
        }

        /** Laternen auf Pfählen zwischen den Ständen. */
        private void lamps() {
            for (int x : new int[] {-11, -4, 4, 11}) {
                for (int z : new int[] {-3, 3}) {
                    if (x == 4 && z == 3 || x == -4 && z == 3) {
                        continue;
                    }
                    this.b.set(x, 0, z, this.glimmer.fence().defaultBlockState());
                    this.b.set(x, 1, z, this.glimmer.fence().defaultBlockState());
                    this.b.set(x, 2, z, Kit.s(Blocks.LANTERN));
                }
            }
        }

        /** Blumen auf der Wiese um den Markt. */
        private void meadow() {
            Block[] flowers = {FaeBlocks.FAE_ROSE.get(), FaeBlocks.MOONBELL.get(), FaeBlocks.FAE_SPROUTS.get(), FaeBlocks.FAE_SPROUTS.get()};
            for (int x = -18; x <= 18; x++) {
                for (int z = -18; z <= 18; z++) {
                    if (Math.abs(z) <= 8 && Math.abs(x) <= 16 || !this.b.chance(x, 80, z, 0.14f)) {
                        continue;
                    }
                    int g = Kit.groundAt(this.b, x, z, 6);
                    if (g == Integer.MIN_VALUE) {
                        continue;
                    }
                    Kit.plant(this.b, x, g, z, Kit.s(flowers[Math.floorMod(x * 5 + z * 3, flowers.length)]));
                }
            }
        }
    }
}
