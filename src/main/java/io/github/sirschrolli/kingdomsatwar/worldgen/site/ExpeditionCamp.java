package io.github.sirschrolli.kingdomsatwar.worldgen.site;

import io.github.sirschrolli.kingdomsatwar.loot.ModLootTables;
import io.github.sirschrolli.kingdomsatwar.registry.Expeditions;
import io.github.sirschrolli.kingdomsatwar.world.expedition.ExpeditionLeg;
import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.network.Filterable;
import net.minecraft.util.Mth;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.block.BannerBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.GrindstoneBlock;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraft.world.level.block.StandingSignBlock;
import net.minecraft.world.level.block.entity.BannerBlockEntity;
import net.minecraft.world.level.block.entity.BannerPatternLayers;
import net.minecraft.world.level.block.entity.BannerPatterns;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * Die Lager der verschollenen Expedition (seit 3.3.10) – die Expedition des Kartografen Aldric Weißdorn, die den Thron der alten Könige
 * suchte. Vier Lager auf einer Spur ({@link io.github.sirschrolli.kingdomsatwar.world.expedition.ExpeditionTrails}), jedes ärmlicher als
 * das vorige:
 *
 * <ol>
 *   <li><b>Das Basislager</b> (entsteht mit der Welt, in Wäldern, Taigas, Ebenen und auf Bergwiesen): ein großes Zelt mit zwei
 *       Feldbetten, ein Vorratszelt, die kalte Feuerstelle mit dem Kochkessel, die Flagge der Expedition, Brennholz, eine Truhe mit
 *       Vorräten und dem ersten Kartenblatt, auf einem Lesepult Aldrics Tagebuch;</li>
 *   <li><b>Das Lager im Regen:</b> ein Zelt steht noch, ein zweites ist eingestürzt, ein Karren mit gebrochenem Rad, umgestürzte Fässer,
 *       Schlamm; in der Truhe das zweite Blatt und die nächsten Seiten des Tagebuchs;</li>
 *   <li><b>Das Lager in Eile:</b> ein zerrissenes Zelt voller Spinnweben, die Gebeine eines Lasttiers mit seiner Packtruhe (darin das
 *       dritte Blatt und das Tagebuch), ein Grab mit einem Schild;</li>
 *   <li><b>Das letzte Lager:</b> ein Unterschlupf unter einem Felsen, ein Bettzeug, Aldrics Gebeine, kalte Kerzen und seine Truhe – darin
 *       das letzte Tagebuch und sein Fund.</li>
 * </ol>
 *
 * <p>Eigene Koordinaten: y = 0 ist der erste freie Block über dem Boden des Platzes.
 */
public final class ExpeditionCamp {
    public static final int BASE = 1;
    public static final int RAIN = 2;
    public static final int HASTE = 3;
    public static final int LAST = 4;
    /** Seiten des Tagebuchs je Lager. */
    public static final int[] PAGES = {2, 2, 2, 3};
    /** Wer das Tagebuch schrieb. */
    public static final String AUTHOR = "Aldric Weißdorn";

    private ExpeditionCamp() {}

    static Optional<Structure.GenerationStub> plan(Structure.GenerationContext context, SiteTerrain terrain, long seed) {
        BlockPos origin = Kit.land(context, terrain, 11, 3);
        if (origin == null) {
            return Optional.empty();
        }
        return Kit.stub(piece(origin, seed, BASE, origin, seed));
    }

    /** Das Lager {@code stage} (1 bis 4) der Spur, die am Basislager {@code trailOrigin} mit dem Samen {@code trailSeed} beginnt. */
    public static SitePiece piece(BlockPos origin, long seed, int stage, BlockPos trailOrigin, long trailSeed) {
        int[] data = {Mth.clamp(stage, BASE, LAST), trailOrigin.getX(), trailOrigin.getY(), trailOrigin.getZ(), (int) (trailSeed >>> 32),
                (int) trailSeed};
        Rotation rotation = Kit.rotation(seed);
        return new SitePiece(SiteKind.EXPEDITION, 0, origin, rotation, seed, data, SitePiece.box(origin, rotation, -16, -8, -16, 16, 12, 16));
    }

    public static int stage(SitePiece piece) {
        return Mth.clamp(piece.data(0), BASE, LAST);
    }

    public static BlockPos trailOrigin(SitePiece piece) {
        return new BlockPos(piece.data(1), piece.data(2), piece.data(3));
    }

    public static long trailSeed(SitePiece piece) {
        return ((long) piece.data(4) << 32) | (piece.data(5) & 0xFFFFFFFFL);
    }

    /** Was ein so gebautes Lager einnimmt (Weltkoordinaten). */
    public static BoundingBox area(SitePiece piece) {
        return SitePiece.box(piece.origin(), piece.rotation(), -11, -2, -11, 11, 6, 11);
    }

    static void build(VillageBuilder b, SitePiece piece) {
        new Camp(b, piece).build();
    }

    // =====================================================================================
    // Tagebuch und Kartenblatt
    // =====================================================================================

    /** Aldrics Tagebuch, wie es im Lager {@code stage} liegt (im letzten Lager: das letzte Tagebuch). */
    public static ItemStack diary(int stage) {
        int s = Mth.clamp(stage, BASE, LAST);
        String key = "book.kingdomsatwar.expedition." + s;
        List<Filterable<Component>> pages = new ArrayList<>();
        for (int k = 1; k <= PAGES[s - 1]; k++) {
            pages.add(Filterable.passThrough(Component.translatable(key + ".page" + k)));
        }
        ItemStack stack = new ItemStack(Items.WRITTEN_BOOK);
        stack.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough(AUTHOR), AUTHOR, 0, pages, true));
        stack.set(DataComponents.CUSTOM_NAME, Component.translatable(key + ".title").withStyle(style -> style.withItalic(false)));
        return stack;
    }

    /** Das Kartenblatt, das vom Lager {@code leg} zum nächsten führt. */
    public static ItemStack note(BlockPos trailOrigin, long trailSeed, int leg) {
        ItemStack stack = new ItemStack(Expeditions.EXPEDITION_NOTE.get());
        stack.set(Expeditions.LEG.get(), new ExpeditionLeg(trailOrigin, trailSeed, leg));
        return stack;
    }

    // =====================================================================================
    // Bauen
    // =====================================================================================

    private static final class Camp {
        private final VillageBuilder b;
        private final int stage;
        private final BlockPos trailOrigin;
        private final long trailSeed;
        private final long seed;
        private final BlockState top;
        private final BlockState fill;
        private final Kit.Wood wood = Kit.spruce();

        Camp(VillageBuilder b, SitePiece piece) {
            this.b = b;
            this.stage = stage(piece);
            this.trailOrigin = trailOrigin(piece);
            this.trailSeed = trailSeed(piece);
            this.seed = piece.seed();
            BlockState ground = b.get(0, -1, 0);
            Block block = ground.getBlock();
            boolean natural = ground.is(Blocks.GRASS_BLOCK) || ground.is(Blocks.PODZOL) || ground.is(Blocks.MYCELIUM) || ground.is(Blocks.COARSE_DIRT)
                    || ground.is(Blocks.DIRT) || ground.is(Blocks.ROOTED_DIRT) || ground.is(Blocks.SAND) || ground.is(Blocks.RED_SAND)
                    || ground.is(Blocks.MUD) || ground.is(Blocks.MOSS_BLOCK) || ground.is(Blocks.GRAVEL) || ground.is(Blocks.SNOW_BLOCK)
                    || ground.is(Blocks.STONE) || ground.is(Blocks.ANDESITE) || ground.is(Blocks.GRANITE) || ground.is(Blocks.DIORITE)
                    || ground.is(Blocks.TERRACOTTA) || ground.is(Blocks.CALCITE);
            this.top = natural ? block.defaultBlockState() : Blocks.GRASS_BLOCK.defaultBlockState();
            this.fill = this.top.is(Blocks.SAND) ? Blocks.SANDSTONE.defaultBlockState()
                    : this.top.is(Blocks.RED_SAND) ? Blocks.RED_SANDSTONE.defaultBlockState()
                    : this.top.is(Blocks.STONE) || this.top.is(Blocks.ANDESITE) || this.top.is(Blocks.GRANITE) || this.top.is(Blocks.DIORITE)
                            || this.top.is(Blocks.CALCITE) || this.top.is(Blocks.TERRACOTTA) || this.top.is(Blocks.GRAVEL) ? this.top
                    : Blocks.DIRT.defaultBlockState();
        }

        void build() {
            switch (this.stage) {
                case RAIN -> this.rain();
                case HASTE -> this.haste();
                case LAST -> this.last();
                default -> this.base();
            }
        }

        // ---------------------------------------------------------------- die vier Lager

        /**
         * Das Basislager: großes Zelt mit zwei Feldbetten, Vorratszelt mit Fässern und Heu, die kalte Feuerstelle mit dem Kochkessel und
         * zwei Stämmen zum Sitzen, Aldrics Ecke (Truhe, Kartentisch mit Laterne und Stuhl, Lesepult), die Flagge, gestapeltes Brennholz;
         * der Boden ringsum ausgetreten.
         */
        private void base() {
            Kit.pad(this.b, 9.5, this.top, this.fill, 8);
            this.trample(8.0, 0.2, 0.36);
            this.tent(-2, -7, -3, 3, DyeColor.WHITE, DyeColor.GREEN, 0.0f);
            this.b.bed(-4, 0, -4, Blocks.BED.pick(DyeColor.GREEN), Direction.NORTH);
            this.b.bed(0, 0, -4, Blocks.BED.pick(DyeColor.GREEN), Direction.NORTH);
            Kit.barrel(this.b, -2, 0, -6, Direction.UP);
            this.b.hangingLantern(-2, 2, -5, Blocks.LANTERN);
            this.ropes(-2, -3, 3);
            // das Vorratszelt mit Fässern und Heu, daneben gestapelte Vorräte
            this.tent(5, -5, -3, 2, DyeColor.WHITE, DyeColor.GREEN, 0.0f);
            Kit.barrel(this.b, 4, 0, -4, Direction.UP);
            this.b.set(5, 0, -4, Blocks.HAY_BLOCK.defaultBlockState());
            Kit.barrel(this.b, 6, 0, -4, Direction.NORTH);
            Kit.barrel(this.b, 8, 0, -4, Direction.UP);
            Kit.barrel(this.b, 8, 1, -4, Direction.WEST);
            this.b.set(8, 0, -3, Blocks.HAY_BLOCK.defaultBlockState());
            // die kalte Feuerstelle mit dem Kochkessel, zwei Stämme zum Sitzen
            Kit.campfire(this.b, 1, 0, 2, Blocks.CAMPFIRE, false);
            this.b.set(-1, 0, 2, Blocks.CAULDRON.defaultBlockState());
            this.b.set(0, 0, 4, this.wood.log(Direction.Axis.X));
            this.b.set(1, 0, 4, this.wood.log(Direction.Axis.X));
            this.b.set(3, 0, 1, this.wood.log(Direction.Axis.Z));
            this.b.set(3, 0, 2, this.wood.log(Direction.Axis.Z));
            // Aldrics Ecke: die Vorräte mit dem Kartenblatt, der Kartentisch mit Laterne und Stuhl, das Tagebuch auf dem Lesepult
            Kit.barrel(this.b, -6, 0, 0, Direction.UP);
            this.chest(-6, 0, 1, Direction.EAST, ModLootTables.SITE_EXPEDITION, note(this.trailOrigin, this.trailSeed, 1));
            this.b.set(-6, 0, 2, Blocks.CARTOGRAPHY_TABLE.defaultBlockState());
            this.b.set(-6, 1, 2, Blocks.LANTERN.defaultBlockState());
            Kit.chair(this.b, -7, 0, 2, this.wood, Direction.EAST);
            this.lectern(-6, 0, 3, Direction.EAST, diary(BASE));
            // die Flagge der Expedition an ihrer Stange: eine weiße Weltkugel auf Grün
            for (int y = 0; y <= 2; y++) {
                this.b.set(5, y, 3, this.wood.fence().defaultBlockState());
            }
            this.flag(5, 3, 3);
            // Brennholz, neben den Vorräten gestapelt
            for (int z = -2; z <= 0; z++) {
                this.b.set(8, 0, z, this.wood.log(Direction.Axis.X));
            }
            this.b.set(8, 1, -2, this.wood.log(Direction.Axis.X));
            this.b.set(8, 1, -1, this.wood.log(Direction.Axis.X));
        }

        /** Das Lager im Regen: ein Zelt steht, eines ist eingestürzt, ein Karren mit gebrochenem Rad, umgestürzte Fässer, Schlamm, Pfützen. */
        private void rain() {
            Kit.pad(this.b, 8.5, this.top, this.fill, 8);
            this.mud(0.4);
            this.tent(-2, -6, -3, 2, DyeColor.WHITE, DyeColor.GREEN, 0.08f);
            this.b.bed(-2, 0, -4, Blocks.BED.pick(DyeColor.GREEN), Direction.NORTH);
            this.ropes(-2, -3, 2);
            // das eingestürzte Zelt: die Leinwand liegt am Boden, darunter Falten, daneben die gebrochene Stange
            for (int x = 2; x <= 6; x++) {
                for (int z = -6; z <= -3; z++) {
                    boolean fold = (x == 3 && z == -5) || (x == 5 && z == -4);
                    Block carpet = Blocks.CARPET.pick(z == -5 ? DyeColor.GREEN : DyeColor.WHITE);
                    this.b.set(x, 0, z, fold ? VillageBuilder.stairs(Blocks.WOOL_STAIRS.pick(DyeColor.WHITE), Direction.EAST, Half.BOTTOM)
                            : carpet.defaultBlockState());
                }
            }
            this.b.set(4, 0, -2, this.wood.log(Direction.Axis.X));
            this.b.set(5, 0, -2, this.wood.log(Direction.Axis.X));
            // die kalte Feuerstelle
            Kit.campfire(this.b, 0, 0, 2, Blocks.CAMPFIRE, false);
            this.b.set(0, 0, 4, this.wood.log(Direction.Axis.X));
            // der Karren: ein Boden aus Brettern, ein Rad am Platz, das andere liegt daneben
            for (int x = -6; x <= -5; x++) {
                for (int z = 1; z <= 3; z++) {
                    this.b.set(x, 0, z, this.wood.slab(SlabType.TOP));
                }
            }
            this.b.set(-7, 0, 2, Blocks.GRINDSTONE.defaultBlockState().setValue(GrindstoneBlock.FACE, AttachFace.FLOOR)
                    .setValue(GrindstoneBlock.FACING, Direction.NORTH));
            this.b.set(-4, 0, 4, Blocks.DARK_OAK_TRAPDOOR.defaultBlockState());
            Kit.barrel(this.b, -6, 1, 1, Direction.UP);
            // umgestürzte Fässer
            Kit.barrel(this.b, 3, 0, 2, Direction.EAST);
            Kit.barrel(this.b, 4, 0, 3, Direction.UP);
            // Pfützen im Schlamm
            this.puddle(2, 0);
            this.puddle(3, 0);
            this.puddle(-3, 2);
            this.puddle(6, 1);
            // die Truhe: Vorräte, das zweite Kartenblatt, die nächsten Seiten des Tagebuchs
            this.chest(-2, 0, -1, Direction.SOUTH, ModLootTables.SITE_EXPEDITION, note(this.trailOrigin, this.trailSeed, 2), diary(RAIN));
        }

        /**
         * Das Lager in Eile: ein zerrissenes Zelt voller Spinnweben, die Gebeine eines Lasttiers halb im Boden mit seiner Packtruhe, ein
         * Grab mit Schild und einer Mohnblume.
         */
        private void haste() {
            Kit.pad(this.b, 8.5, this.top, this.fill, 8);
            this.tent(0, -5, -2, 2, DyeColor.WHITE, DyeColor.GREEN, 0.35f);
            this.b.set(-1, 0, -4, Blocks.CARPET.pick(DyeColor.GREEN).defaultBlockState());
            Kit.cobwebs(this.b, -2, 1, -5, 2, 2, -2, 0.18f);
            // eine Decke, draußen am Feuer liegen gelassen
            this.b.set(-2, 0, 2, Blocks.CARPET.pick(DyeColor.WHITE).defaultBlockState());
            this.b.set(-2, 0, 3, Blocks.CARPET.pick(DyeColor.GREEN).defaultBlockState());
            // die Gebeine des Lasttiers, halb im Boden: die Wirbel (von oben rund), die Rippen, der Schädel; die Packtruhe daneben
            BlockState vertebra = Blocks.BONE_BLOCK.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y);
            BlockState rib = Blocks.BONE_BLOCK.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z);
            for (int x = 4; x <= 6; x++) {
                this.b.set(x, -1, 0, vertebra);
            }
            this.b.set(5, -1, -1, rib);
            this.b.set(5, -1, 1, rib);
            this.b.set(7, 0, 0, Blocks.SKELETON_SKULL.defaultBlockState().setValue(SkullBlock.ROTATION, 4));
            this.chest(4, 0, 2, Direction.SOUTH, ModLootTables.SITE_EXPEDITION, note(this.trailOrigin, this.trailSeed, 3), diary(HASTE));
            // das Grab: ein Fleck grober Erde mit einer Mohnblume, am Kopf ein Pfahl mit dem Schild
            this.b.set(-4, -1, 1, Blocks.COARSE_DIRT.defaultBlockState());
            this.b.set(-4, -1, 2, Blocks.COARSE_DIRT.defaultBlockState());
            this.b.set(-4, 0, 0, this.wood.fence().defaultBlockState());
            this.sign(-4, 1, 0, "grave");
            this.b.set(-4, 0, 2, Blocks.POPPY.defaultBlockState());
            // die kalte Feuerstelle, ein umgestürztes Fass
            Kit.campfire(this.b, 0, 0, 3, Blocks.CAMPFIRE, false);
            Kit.barrel(this.b, 2, 0, -1, Direction.NORTH);
        }

        /**
         * Das letzte Lager: ein Felsbrocken, der sich über eine Höhlung neigt; darin Aldrics Schädel am Kopfende seiner Decke, seine
         * Truhe und kalte Kerzen; draußen die kalte Feuerstelle und ein paar Steine.
         */
        private void last() {
            Kit.pad(this.b, 7.5, this.top, this.fill, 8);
            this.boulder();
            // (Schädel: ROTATION 0 blickt nach Norden, 4 nach Osten, 8 nach Süden – hier zum Eingang)
            this.b.set(-1, 0, -3, Blocks.SKELETON_SKULL.defaultBlockState().setValue(SkullBlock.ROTATION, 8));
            this.b.set(-1, 0, -2, Blocks.CARPET.pick(DyeColor.GREEN).defaultBlockState());
            this.b.set(-1, 0, -1, Blocks.CARPET.pick(DyeColor.GREEN).defaultBlockState());
            this.chest(1, 0, -3, Direction.SOUTH, ModLootTables.SITE_EXPEDITION_LAST, diary(LAST));
            Kit.candles(this.b, 2, 0, -3, Blocks.CANDLE, 3, false);
            Kit.candles(this.b, 0, 0, -4, Blocks.CANDLE, 1, false);
            Kit.cobwebs(this.b, -2, 2, -4, 2, 2, -3, 0.35f);
            // draußen die kalte Feuerstelle und ein paar Steine
            Kit.campfire(this.b, 0, 0, 3, Blocks.CAMPFIRE, false);
            this.b.set(-5, 0, 1, Blocks.MOSSY_COBBLESTONE.defaultBlockState());
            this.b.set(4, 0, 2, VillageBuilder.slab(Blocks.COBBLESTONE_SLAB, SlabType.BOTTOM));
            this.b.set(-3, 0, 4, VillageBuilder.slab(Blocks.STONE_SLAB, SlabType.BOTTOM));
            this.b.set(3, 0, 4, Blocks.DEAD_BUSH.defaultBlockState());
        }

        // ---------------------------------------------------------------- Bauteile

        /**
         * Ein Zelt mit Satteldach in Richtung z (von {@code z0} hinten bis {@code z1} vorn, offen), {@code half} Blöcke zu jeder Seite der
         * Mitte {@code cx}: Leinwand aus Wollstufen, der First aus Wolle, in der Mitte ein farbiges Band; hinten zu. Mit {@code torn}
         * fehlen Stücke der Leinwand.
         */
        private void tent(int cx, int z0, int z1, int half, DyeColor canvas, DyeColor stripe, float torn) {
            int middle = (z0 + z1) / 2;
            for (int z = z0; z <= z1; z++) {
                DyeColor color = z == middle ? stripe : canvas;
                Block stairs = Blocks.WOOL_STAIRS.pick(color);
                for (int k = 0; k < half; k++) {
                    if (torn <= 0.0f || this.b.noise(cx - half + k, k, z) >= torn) {
                        this.b.set(cx - half + k, k, z, VillageBuilder.stairs(stairs, Direction.EAST, Half.BOTTOM));
                    }
                    if (torn <= 0.0f || this.b.noise(cx + half - k, k, z) >= torn) {
                        this.b.set(cx + half - k, k, z, VillageBuilder.stairs(stairs, Direction.WEST, Half.BOTTOM));
                    }
                }
                if (torn <= 0.0f || this.b.noise(cx, half, z) >= torn * 0.6f) {
                    this.b.set(cx, half, z, Blocks.WOOL.pick(color).defaultBlockState());
                }
            }
            // hinten zu
            for (int k = 0; k < half; k++) {
                for (int x = cx - half + k + 1; x <= cx + half - k - 1; x++) {
                    if (torn <= 0.0f || this.b.noise(x, k, z0 - 1) >= torn) {
                        this.b.set(x, k, z0, Blocks.WOOL.pick(canvas).defaultBlockState());
                    }
                }
            }
        }

        /** Die Zeltleinen vorn: zwei Pflöcke neben dem Eingang. */
        private void ropes(int cx, int z1, int half) {
            this.b.set(cx - half - 1, 0, z1 + 1, this.wood.fence().defaultBlockState());
            this.b.set(cx + half + 1, 0, z1 + 1, this.wood.fence().defaultBlockState());
        }

        /** Wächst hier Gras (oder Podsol, Erde)? Nur dann gibt es Schlamm, Pfützen, ausgetretenen Boden und Moos. */
        private boolean soft() {
            return this.top.is(Blocks.GRASS_BLOCK) || this.top.is(Blocks.PODZOL) || this.top.is(Blocks.DIRT);
        }

        /** Schlammige Flecken auf dem Platz (auf Gras grobe Erde, in der Mitte der Flecken Schlamm). */
        private void mud(double share) {
            if (!this.soft()) {
                return;
            }
            for (int x = -7; x <= 7; x++) {
                for (int z = -7; z <= 7; z++) {
                    double n = Kit.smooth(this.b, x, z, 3.0, 61);
                    if (x * x + z * z <= 49 && n < share && this.b.get(x, 0, z).isAir()) {
                        this.b.set(x, -1, z, n < share * 0.6 ? Blocks.MUD.defaultBlockState() : Blocks.COARSE_DIRT.defaultBlockState());
                    }
                }
            }
        }

        /** Eine Pfütze: ein Block Wasser im Boden (darunter Schlamm), ringsum fester Grund oder Wasser. */
        private void puddle(int x, int z) {
            if (!this.soft() || !this.b.get(x, 0, z).isAir()) {
                return;
            }
            for (Direction side : Direction.Plane.HORIZONTAL) {
                BlockState next = this.b.get(x + side.getStepX(), -1, z + side.getStepZ());
                if (!next.is(Blocks.WATER) && !VillageBuilder.isSolidGround(next)) {
                    return;
                }
            }
            this.b.set(x, -2, z, Blocks.MUD.defaultBlockState());
            this.b.set(x, -1, z, Blocks.WATER.defaultBlockState());
        }

        /** Ausgetretener Boden: Trampelpfad und grobe Erde in weichen Flecken, zur Mitte hin mehr. */
        private void trample(double r, double path, double coarse) {
            if (!this.soft()) {
                return;
            }
            int reach = (int) Math.ceil(r);
            for (int x = -reach; x <= reach; x++) {
                for (int z = -reach; z <= reach; z++) {
                    double d = Math.sqrt(x * x + z * z) / r;
                    if (d > 1.0) {
                        continue;
                    }
                    double n = Kit.smooth(this.b, x, z, 2.5, 47) * (0.55 + 0.7 * d);
                    if (n < path) {
                        this.b.set(x, -1, z, Blocks.DIRT_PATH.defaultBlockState());
                    } else if (n < coarse) {
                        this.b.set(x, -1, z, Blocks.COARSE_DIRT.defaultBlockState());
                    }
                }
            }
        }

        /** Die Flagge der Expedition (ein stehendes Banner): eine weiße Weltkugel in weißem Rand auf Grün, nach vorn gewandt. */
        private void flag(int x, int y, int z) {
            this.b.set(x, y, z, Blocks.BANNER.pick(DyeColor.GREEN).defaultBlockState().setValue(BannerBlock.ROTATION, 0));
            BlockPos pos = this.b.world(x, y, z);
            if (this.b.inside(pos) && this.b.level.getBlockEntity(pos) instanceof BannerBlockEntity banner) {
                var patterns = this.b.level.registryAccess().lookupOrThrow(Registries.BANNER_PATTERN);
                ItemStack stack = new ItemStack(Items.BANNER.pick(DyeColor.GREEN));
                stack.set(DataComponents.BANNER_PATTERNS, new BannerPatternLayers.Builder()
                        .add(patterns.getOrThrow(BannerPatterns.GLOBE), DyeColor.WHITE)
                        .add(patterns.getOrThrow(BannerPatterns.BORDER), DyeColor.WHITE).build());
                banner.applyComponentsFromItemStack(stack);
                banner.setChanged();
            }
        }

        /**
         * Der Felsen des letzten Lagers: ein schiefer Brocken (13 breit, gut 6 hoch), der sich nach vorn über eine Höhlung neigt (fünf
         * breit, drei hoch, vier tief, der Boden grobe Erde und Kies); oben bemoost, wo Gras wächst; darunter bis zum Boden gefüllt.
         */
        private void boulder() {
            boolean green = this.soft();
            for (int x = -7; x <= 7; x++) {
                for (int z = -10; z <= 2; z++) {
                    int low = Integer.MAX_VALUE;
                    for (int y = -1; y <= 6; y++) {
                        if (!this.inRock(x, y, z)) {
                            continue;
                        }
                        boolean mossy = green && y >= 1 && !this.inRock(x, y + 1, z) && this.b.noise(x, y + 13, z) < 0.6f;
                        this.b.set(x, y, z, mossy ? Blocks.MOSS_BLOCK.defaultBlockState() : this.rock(x, y, z));
                        low = Math.min(low, y);
                    }
                    if (low != Integer.MAX_VALUE) {
                        for (int y = low - 1; y >= low - 6 && !VillageBuilder.isSolidGround(this.b.get(x, y, z)); y--) {
                            this.b.set(x, y, z, this.rock(x, y, z));
                        }
                    }
                }
            }
            for (int x = -2; x <= 2; x++) {
                for (int z = -4; z <= 1; z++) {
                    for (int y = 0; y <= 2; y++) {
                        // hinten oben bleibt die Höhlung rund
                        if (!((x == -2 || x == 2) && y == 2 && z <= -3)) {
                            this.b.set(x, y, z, Blocks.AIR.defaultBlockState());
                        }
                    }
                    if (z <= 0) {
                        this.b.set(x, -1, z, this.b.noise(x, 5, z) < 0.55f ? Blocks.COARSE_DIRT.defaultBlockState() : Blocks.GRAVEL.defaultBlockState());
                    }
                }
            }
        }

        /** Gehört (x, y, z) zum Felsen? Ein Ellipsoid, das mit der Höhe nach vorn rückt (der Überhang), mit etwas Rauschen am Rand. */
        private boolean inRock(int x, int y, int z) {
            double front = -5.0 + 0.8 * Math.max(0, y);
            double dx = x / 6.5;
            double dy = y / 5.5;
            double dz = (z - front) / 4.0;
            return dx * dx + dy * dy + dz * dz + (this.b.noise(x, y + 40, z) - 0.5) * 0.35 <= 1.0;
        }

        private BlockState rock(int x, int y, int z) {
            float n = this.b.noise(x, y + 31, z);
            return (n < 0.4f ? Blocks.STONE : n < 0.6f ? Blocks.ANDESITE : n < 0.8f ? Blocks.COBBLESTONE : Blocks.MOSSY_COBBLESTONE)
                    .defaultBlockState();
        }

        /** Eine Truhe mit Beute aus {@code loot}; die Gegenstände {@code items} liegen schon darin (in der Mitte). */
        private void chest(int x, int y, int z, Direction facing, ResourceKey<LootTable> loot, ItemStack... items) {
            BlockPos pos = this.b.world(x, y, z);
            if (!this.b.inside(pos)) {
                return;
            }
            this.b.set(x, y, z, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, facing));
            if (this.b.level.getBlockEntity(pos) instanceof ChestBlockEntity chest) {
                // (erst die Gegenstände, dann die Beute: Eine Truhe mit Beutetabelle würde sonst beim Hineinlegen schon geöffnet)
                int[] slots = {13, 11, 15};
                for (int i = 0; i < items.length && i < slots.length; i++) {
                    chest.setItem(slots[i], items[i]);
                }
                chest.setLootTable(loot, pos.asLong() ^ this.seed);
            }
        }

        /** Ein Lesepult mit dem Tagebuch; {@code facing} zeigt zum Leser. */
        private void lectern(int x, int y, int z, Direction facing, ItemStack book) {
            BlockPos pos = this.b.world(x, y, z);
            if (!this.b.inside(pos)) {
                return;
            }
            this.b.set(x, y, z, Blocks.LECTERN.defaultBlockState().setValue(LecternBlock.FACING, facing).setValue(LecternBlock.HAS_BOOK, true));
            if (this.b.level.getBlockEntity(pos) instanceof LecternBlockEntity lectern) {
                lectern.setBook(book);
            }
        }

        /** Ein Schild (Fichte) mit zwei Zeilen {@code sign.kingdomsatwar.expedition.<name>.1} und {@code .2}, zur Vorderseite gewandt. */
        private void sign(int x, int y, int z, String name) {
            BlockPos pos = this.b.world(x, y, z);
            if (!this.b.inside(pos)) {
                return;
            }
            this.b.set(x, y, z, Blocks.SPRUCE_SIGN.defaultBlockState().setValue(StandingSignBlock.ROTATION, 0));
            if (this.b.level.getBlockEntity(pos) instanceof SignBlockEntity sign && sign.getLevel() != null) {
                String key = "sign.kingdomsatwar.expedition." + name;
                var front = net.minecraft.world.level.block.entity.SignTextSlot.FRONT;
                sign.setText(sign.getText(front).asMutable().setLine(1, Component.translatable(key + ".1"))
                        .setLine(2, Component.translatable(key + ".2")).asImmutable(), front);
            }
        }
    }
}
