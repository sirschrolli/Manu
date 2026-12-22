package io.github.sirschrolli.kingdomsatwar.worldgen.site;

import io.github.sirschrolli.kingdomsatwar.fortune.FortuneTellerEntity;
import io.github.sirschrolli.kingdomsatwar.fortune.TarotCard;
import io.github.sirschrolli.kingdomsatwar.loot.ModLootTables;
import io.github.sirschrolli.kingdomsatwar.registry.Fortune;
import io.github.sirschrolli.kingdomsatwar.registry.MystikBlocks;
import io.github.sirschrolli.kingdomsatwar.worldgen.umbrer.VillageBuilder;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.BannerBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.StandingSignBlock;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * Das Wahrsagerzelt (seit 3.6.1): ein rundes Zelt in Violett und Gold auf einer Wiese, mit spitzem Dach und einem Wimpel obenauf; am
 * Eingang sind Samtvorhänge zur Seite gerafft. Drinnen liegt ein Teppich, in der Mitte steht ein Tisch mit einem Tuch bis zum Boden,
 * darauf die {@link io.github.sirschrolli.kingdomsatwar.fortune.CrystalBallBlock Kristallkugel} zwischen Kerzen und Amethyst. Dahinter
 * steht die {@link FortuneTellerEntity Wahrsagerin}; an den Seiten eine Truhe, ein Fass mit Braustand, ein Lesepult mit dem Buch der
 * Karten, ein Bücherregal. Vor dem Zelt ein Schild, zwei Laternen und Blumen.
 *
 * <p>Eigene Koordinaten: y = 0 ist der erste freie Block über dem Boden, (0, 0) die Mitte des Zelts; der Eingang liegt im Süden (+z).
 */
public final class FortuneTent {
    /** Innen ist frei, was näher als {@link #INNER} an der Mitte liegt; bis {@link #LINING} hängt Samt, bis {@link #WALL} das Zelttuch. */
    static final double INNER = 3.5;
    static final double LINING = 4.3;
    static final double WALL = 5.2;
    /** Wo die Wahrsagerin steht (hinter dem Tisch, Blick zum Eingang). */
    public static final BlockPos TELLER = new BlockPos(0, 0, -1);
    /** Die Kristallkugel auf dem Tisch. */
    public static final BlockPos BALL = new BlockPos(0, 1, 0);
    /** Die Truhe (Westseite). */
    public static final BlockPos CHEST = new BlockPos(-3, 0, -1);
    /** Das Lesepult mit dem Buch der Karten (Ostseite). */
    public static final BlockPos LECTERN = new BlockPos(3, 0, -1);
    public static final String AUTHOR = "Madame Zora";

    private FortuneTent() {}

    /** Ein Punkt in eigenen Koordinaten, in der Welt (gedreht wie beim Bauen). */
    public static BlockPos local(SitePiece piece, int x, int y, int z) {
        return piece.origin().offset(new BlockPos(x, y, z).rotate(piece.rotation()));
    }

    static Optional<Structure.GenerationStub> plan(Structure.GenerationContext context, SiteTerrain terrain, long seed) {
        BlockPos origin = Kit.land(context, terrain, 9, 3);
        if (origin == null) {
            return Optional.empty();
        }
        return Kit.stub(piece(origin, seed));
    }

    public static SitePiece piece(BlockPos origin, long seed) {
        Rotation rotation = Kit.rotation(seed);
        return new SitePiece(SiteKind.FORTUNE_TENT, 0, origin, rotation, seed, new int[0], SitePiece.box(origin, rotation, -14, -6, -14, 14, 14, 14));
    }

    /** Was das Zelt mit seinem Vorplatz einnimmt (Weltkoordinaten). */
    public static BoundingBox area(SitePiece piece) {
        return SitePiece.box(piece.origin(), piece.rotation(), -7, -1, -7, 7, 11, 10);
    }

    static void build(VillageBuilder b, SitePiece piece) {
        new Tent(b).build();
    }

    // =====================================================================================
    // Das Buch der Karten
    // =====================================================================================

    /** Das Buch auf dem Lesepult: was die zwölf Karten bedeuten (je Seite drei). */
    public static ItemStack book() {
        List<Filterable<Component>> pages = new ArrayList<>();
        pages.add(Filterable.passThrough(Component.translatable("book.kingdomsatwar.tarot.page1")));
        TarotCard[] cards = TarotCard.values();
        for (int i = 0; i < cards.length; i += 3) {
            MutableComponent page = Component.empty();
            for (int k = i; k < Math.min(cards.length, i + 3); k++) {
                TarotCard card = cards[k];
                if (k > i) {
                    page.append("\n\n");
                }
                page.append(Component.literal(card.numeral() + " ").append(card.displayName()).withStyle(ChatFormatting.BOLD))
                        .append("\n").append(card.effectText().withStyle(card.blessing() ? ChatFormatting.DARK_GREEN : ChatFormatting.DARK_RED));
            }
            pages.add(Filterable.passThrough(page));
        }
        ItemStack stack = new ItemStack(Items.WRITTEN_BOOK);
        stack.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough(AUTHOR), AUTHOR, 0, pages, true));
        stack.set(DataComponents.CUSTOM_NAME, Component.translatable("book.kingdomsatwar.tarot.title").withStyle(style -> style.withItalic(false)));
        return stack;
    }

    // =====================================================================================

    private static final class Tent {
        private final VillageBuilder b;
        private final BlockState top;

        Tent(VillageBuilder b) {
            this.b = b;
            BlockState ground = Zier.boden(b, 24);
            boolean natural = ground.is(Blocks.GRASS_BLOCK) || ground.is(Blocks.PODZOL) || ground.is(Blocks.DIRT) || ground.is(Blocks.COARSE_DIRT);
            this.top = natural ? ground.getBlock().defaultBlockState() : Blocks.GRASS_BLOCK.defaultBlockState();
        }

        void build() {
            Kit.pad(this.b, 9.0, this.top, Blocks.DIRT.defaultBlockState(), 12);
            this.floor();
            this.walls();
            this.roof();
            this.entrance();
            this.furniture();
            this.outside();
            this.teller();
        }

        private static double dist(int x, int z) {
            return Math.sqrt(x * x + z * z);
        }

        /** Die Bahnen des Zelttuchs: 12 Streifen um die Mitte, abwechselnd violett und gold. */
        private static BlockState cloth(int x, int z) {
            double a = Math.atan2(x + 0.01, z + 0.013);
            int sector = (int) Math.floor((a + Math.PI) / (Math.PI * 2.0) * 12.0);
            return (sector % 2 == 0 ? Blocks.WOOL.purple() : Blocks.WOOL.yellow()).defaultBlockState();
        }

        /** Der Boden: Dielen aus dunkler Eiche, darauf ein runder Teppich – violett mit goldenem Ring. */
        private void floor() {
            for (int x = -6; x <= 6; x++) {
                for (int z = -6; z <= 6; z++) {
                    double d = dist(x, z);
                    if (d > WALL) {
                        continue;
                    }
                    this.b.set(x, -1, z, Blocks.DARK_OAK_PLANKS.defaultBlockState());
                    if (d <= INNER) {
                        Block carpet = d < 1.6 ? Blocks.CARPET.magenta() : d < 2.6 ? Blocks.CARPET.yellow() : Blocks.CARPET.purple();
                        this.b.set(x, 0, z, carpet.defaultBlockState());
                        for (int y = 1; y <= 9; y++) {
                            this.b.set(x, y, z, Blocks.AIR.defaultBlockState());
                        }
                    }
                }
            }
        }

        /**
         * Die Wand: außen das gestreifte Zelttuch (drei Blöcke hoch), innen ein Futter aus Samt (vier Blöcke hoch, unten mit der
         * Goldborte) und darüber eine Decke aus Samt – drinnen ist es dunkel und warm, nur Kerzen, Kugel und Laterne leuchten.
         */
        private void walls() {
            for (int x = -6; x <= 6; x++) {
                for (int z = -6; z <= 6; z++) {
                    double d = dist(x, z);
                    if (d <= INNER || d > WALL) {
                        continue;
                    }
                    boolean lining = d <= LINING;
                    for (int y = 0; y <= (lining ? 3 : 2); y++) {
                        BlockState state = !lining ? cloth(x, z) : y == 0 ? MystikBlocks.VELVET_CURTAIN_FRINGE.get().defaultBlockState()
                                : MystikBlocks.VELVET_CURTAIN.get().defaultBlockState();
                        this.b.set(x, y, z, state);
                    }
                }
            }
            for (int x = -4; x <= 4; x++) {
                for (int z = -4; z <= 4; z++) {
                    if (dist(x, z) <= 3.6) {
                        this.b.set(x, 4, z, MystikBlocks.VELVET_CURTAIN.get().defaultBlockState());
                    }
                }
            }
        }

        /**
         * Das Dach: ein Kegel aus denselben Bahnen; ringsum über der Wand eine Blende aus Samt mit goldenen Fransen; obenauf ein
         * goldener Knauf und ein Wimpel.
         */
        private void roof() {
            double[][] rings = {{4.2, 5.7}, {3.6, 4.9}, {2.6, 4.0}, {1.7, 3.1}, {0.8, 2.2}, {-1.0, 1.3}};
            for (int i = 0; i < rings.length; i++) {
                int y = 3 + i;
                for (int x = -6; x <= 6; x++) {
                    for (int z = -6; z <= 6; z++) {
                        double d = dist(x, z);
                        if (d > rings[i][0] && d <= rings[i][1]) {
                            this.b.set(x, y, z, i == 0 ? MystikBlocks.VELVET_CURTAIN_FRINGE.get().defaultBlockState() : cloth(x, z));
                        }
                    }
                }
            }
            this.b.set(0, 9, 0, Blocks.GOLD_BLOCK.defaultBlockState());
            this.b.set(0, 10, 0, Blocks.BANNER.purple().defaultBlockState().setValue(BannerBlock.ROTATION, 0));
        }

        /** Der Eingang im Süden: drei Blöcke breit, die Vorhänge aus Samt zur Seite gerafft. */
        private void entrance() {
            for (int x = -1; x <= 1; x++) {
                for (int z = 3; z <= 6; z++) {
                    if (dist(x, z) > INNER && dist(x, z) <= WALL + 0.3) {
                        for (int y = 0; y <= (x == 0 ? 2 : 1); y++) {
                            this.b.set(x, y, z, Blocks.AIR.defaultBlockState());
                        }
                        this.b.set(x, -1, z, Blocks.DARK_OAK_PLANKS.defaultBlockState());
                    }
                }
            }
            for (int x : new int[] {-2, 2}) {
                for (int z = 4; z <= 5; z++) {
                    if (dist(x, z) <= WALL) {
                        this.b.set(x, 0, z, MystikBlocks.VELVET_CURTAIN_FRINGE.get().defaultBlockState());
                        this.b.set(x, 1, z, MystikBlocks.VELVET_CURTAIN.get().defaultBlockState());
                        this.b.set(x, 2, z, MystikBlocks.VELVET_CURTAIN.get().defaultBlockState());
                    }
                }
            }
        }

        /**
         * Drinnen: der Tisch mit dem Tuch, darauf Kugel, Kerzen und Amethyst; dahinter ihr Stuhl; an den Seiten Truhe, Fass mit
         * Braustand, Lesepult und Regal; in den Ecken Amethyst und Kerzen; eine Laterne hängt von der Spitze.
         */
        private void furniture() {
            for (int x = -1; x <= 1; x++) {
                this.b.set(x, 0, 0, MystikBlocks.VELVET_CURTAIN_FRINGE.get().defaultBlockState());
            }
            this.b.set(BALL.getX(), BALL.getY(), BALL.getZ(), Fortune.CRYSTAL_BALL.get().defaultBlockState());
            Kit.candles(this.b, -1, 1, 0, Blocks.DYED_CANDLE.purple(), 3, true);
            this.b.set(1, 1, 0, Blocks.MEDIUM_AMETHYST_BUD.defaultBlockState().setValue(AmethystClusterBlock.FACING, Direction.UP));
            // ihr Stuhl: Lehne im Norden
            this.b.set(0, 0, -2, Blocks.DARK_OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH)
                    .setValue(StairBlock.HALF, Half.BOTTOM));
            // Westseite: Truhe, Fass mit Braustand
            Kit.chest(this.b, CHEST.getX(), CHEST.getY(), CHEST.getZ(), Direction.EAST, ModLootTables.SITE_FORTUNE_TENT);
            Kit.barrel(this.b, -3, 0, 0, Direction.UP);
            this.b.set(-3, 1, 0, Blocks.BREWING_STAND.defaultBlockState());
            this.b.set(-3, 0, 1, Blocks.POTTED_ALLIUM.defaultBlockState());
            // Ostseite: Lesepult mit dem Buch, Regal, eine Vase
            this.lectern();
            this.b.set(3, 0, 0, Blocks.BOOKSHELF.defaultBlockState());
            this.b.set(3, 0, 1, Blocks.DECORATED_POT.defaultBlockState());
            // hinten: Kerzen und Amethyst auf den Dielen
            for (int[] p : new int[][] {{-1, -3}, {1, -3}, {-2, -2}, {2, -2}}) {
                this.b.set(p[0], -1, p[1], Blocks.DARK_OAK_PLANKS.defaultBlockState());
            }
            Kit.candles(this.b, -1, 0, -3, Blocks.DYED_CANDLE.magenta(), 2, true);
            Kit.candles(this.b, 1, 0, -3, Blocks.DYED_CANDLE.purple(), 3, true);
            this.b.set(-2, 0, -2, Blocks.LARGE_AMETHYST_BUD.defaultBlockState().setValue(AmethystClusterBlock.FACING, Direction.UP));
            this.b.set(2, 0, -2, Blocks.MEDIUM_AMETHYST_BUD.defaultBlockState().setValue(AmethystClusterBlock.FACING, Direction.UP));
            this.b.hangingLantern(-2, 3, -2, Blocks.LANTERN);
            this.b.hangingLantern(2, 3, -2, Blocks.LANTERN);
        }

        private void lectern() {
            BlockPos pos = this.b.world(LECTERN.getX(), LECTERN.getY(), LECTERN.getZ());
            if (!this.b.inside(pos)) {
                return;
            }
            this.b.set(LECTERN.getX(), LECTERN.getY(), LECTERN.getZ(), Blocks.LECTERN.defaultBlockState()
                    .setValue(LecternBlock.FACING, Direction.WEST).setValue(LecternBlock.HAS_BOOK, true));
            if (this.b.level.getBlockEntity(pos) instanceof LecternBlockEntity lectern) {
                lectern.setBook(book());
            }
        }

        /** Vor dem Zelt: ein Weg, zwei Laternen auf Pfosten, ein Schild, Blumen ringsum. */
        private void outside() {
            for (int z = 6; z <= 10; z++) {
                for (int x = -1; x <= 1; x++) {
                    if (Math.abs(x) == 1 && this.b.noise(x, 311, z) < 0.3f) {
                        continue;
                    }
                    this.b.set(x, -1, z, Blocks.DIRT_PATH.defaultBlockState());
                    this.b.set(x, 0, z, Blocks.AIR.defaultBlockState());
                }
            }
            for (int x : new int[] {-3, 3}) {
                this.b.set(x, 0, 7, Blocks.DARK_OAK_FENCE.defaultBlockState());
                this.b.set(x, 1, 7, Blocks.DARK_OAK_FENCE.defaultBlockState());
                this.b.set(x, 2, 7, Blocks.LANTERN.defaultBlockState());
            }
            this.sign(2, 0, 9);
            Block[] flowers = {Blocks.ALLIUM, Blocks.LILAC, Blocks.PEONY, Blocks.CORNFLOWER, Blocks.OXEYE_DAISY, Blocks.AZURE_BLUET};
            for (int x = -9; x <= 9; x++) {
                for (int z = -9; z <= 9; z++) {
                    double d = dist(x, z);
                    if (d <= 6.0 || d > 8.4 || Math.abs(x) <= 2 && z > 0) {
                        continue;
                    }
                    float n = this.b.noise(x, 313, z);
                    if (n < 0.22f && this.b.get(x, -1, z).is(Blocks.GRASS_BLOCK) && this.b.get(x, 0, z).isAir()) {
                        Block flower = flowers[(int) (this.b.noise(x, 317, z) * flowers.length) % flowers.length];
                        Kit.plant(this.b, x, 0, z, flower.defaultBlockState());
                    }
                }
            }
        }

        /** Ein Schild am Weg: „Die Zukunft – aus den Karten gelesen – 3 Silber“. */
        private void sign(int x, int y, int z) {
            BlockPos pos = this.b.world(x, y, z);
            if (!this.b.inside(pos)) {
                return;
            }
            this.b.set(x, y, z, Blocks.DARK_OAK_SIGN.defaultBlockState().setValue(StandingSignBlock.ROTATION, 0));
            if (this.b.level.getBlockEntity(pos) instanceof SignBlockEntity sign && sign.getLevel() != null) {
                var front = net.minecraft.world.level.block.entity.SignTextSlot.FRONT;
                sign.setText(sign.getText(front).asMutable().setLine(0, Component.translatable("sign.kingdomsatwar.fortune_tent.1"))
                        .setLine(1, Component.translatable("sign.kingdomsatwar.fortune_tent.2"))
                        .setLine(2, Component.translatable("sign.kingdomsatwar.fortune_tent.3")).asImmutable(), front);
            }
        }

        /** Die Wahrsagerin hinter ihrem Tisch, den Blick zum Eingang. */
        private void teller() {
            BlockPos pos = this.b.world(TELLER.getX(), TELLER.getY(), TELLER.getZ());
            if (!this.b.inside(pos)) {
                return;
            }
            FortuneTellerEntity teller = Fortune.FORTUNE_TELLER.get().create(this.b.level.getLevel(), EntitySpawnReason.STRUCTURE);
            if (teller == null) {
                return;
            }
            float yaw = this.b.worldDirection(Direction.SOUTH).toYRot();
            teller.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, yaw, 0.0f);
            teller.setYHeadRot(yaw);
            teller.setYBodyRot(yaw);
            teller.finalizeSpawn(this.b.level, this.b.level.getCurrentDifficultyAt(pos), EntitySpawnReason.STRUCTURE, null);
            teller.setPersistenceRequired();
            teller.setHome(pos);
            this.b.spawn(teller);
        }
    }
}
