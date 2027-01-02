package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.economy.Coin;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.fortune.FortuneTellerEntity;
import io.github.sirschrolli.kingdomsatwar.fortune.Tarot;
import io.github.sirschrolli.kingdomsatwar.fortune.TarotCard;
import io.github.sirschrolli.kingdomsatwar.fortune.TarotCardItem;
import io.github.sirschrolli.kingdomsatwar.loot.ModLootTables;
import io.github.sirschrolli.kingdomsatwar.registry.Fortune;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.FortuneTent;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.SitePiece;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Tests der Wahrsagerin (3.6.1): die Lesung (drei Silber, eine Karte am Tag, die Wirkung bis zum Morgen, das Andenken, am nächsten
 * Tag wieder), ihr Fluch (wer sie schlägt, wird verflucht – sie selbst bleibt heil), die Kristallkugel und das Zelt (die Wahrsagerin an
 * ihrem Platz hinter dem Tisch, Kugel, Lesepult mit Buch, Truhe, freier Eingang).
 */
final class FortuneGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> READING =
            ModGameTests.TEST_FUNCTIONS.register("tarot_reading", () -> FortuneGameTests::reading);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CURSE =
            ModGameTests.TEST_FUNCTIONS.register("tarot_curse", () -> FortuneGameTests::curse);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TENT =
            ModGameTests.TEST_FUNCTIONS.register("fortune_tent", () -> FortuneGameTests::tent);

    private FortuneGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : List.of(READING, CURSE, TENT)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 200, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    private static void floor(GameTestHelper helper) {
        for (int x = 0; x < 9; x++) {
            for (int z = 0; z < 9; z++) {
                helper.setBlock(x, 0, z, Blocks.STONE);
            }
        }
    }

    private static void leave(ServerPlayer player) {
        if (player.level().getServer().getPlayerList().getPlayer(player.getUUID()) != null) {
            player.level().getServer().getPlayerList().remove(player);
        }
    }

    private static FortuneTellerEntity teller(GameTestHelper helper, BlockPos pos) {
        FortuneTellerEntity teller = helper.spawn(Fortune.FORTUNE_TELLER.get(), pos);
        teller.setHome(helper.absolutePos(pos));
        return teller;
    }

    private static int cards(ServerPlayer player) {
        int n = 0;
        for (ItemStack stack : player.getInventory().getNonEquipmentItems()) {
            if (stack.getItem() instanceof TarotCardItem) {
                n += stack.getCount();
            }
        }
        return n;
    }

    /** Ob die Karte gewirkt hat: Erfahrung (Magier) oder ihre Wirkung, die bis zum Morgen hält. */
    private static boolean bestowed(ServerPlayer player, TarotCard card, int xpBefore) {
        if (card.effect() == null) {
            return player.totalExperience >= xpBefore + Tarot.MAGICIAN_XP;
        }
        MobEffectInstance effect = player.getEffect(card.effect());
        return effect != null && effect.getDuration() >= Tarot.MIN_TICKS - 5;
    }

    // =====================================================================================

    /** Eine Lesung: kostet drei Silber, gibt eine Karte (Wirkung und Andenken), geht nur einmal am Tag – am nächsten wieder. */
    private static void reading(GameTestHelper helper) {
        floor(helper);
        FortuneTellerEntity teller = teller(helper, new BlockPos(4, 1, 5));
        ServerPlayer player = BiomeBeastGameTests.survivor(helper, new BlockPos(4, 1, 2), 0.0f);
        player.setGameMode(GameType.SURVIVAL);
        try {
            ServerLevel level = helper.getLevel();
            // ohne Geld: nichts
            helper.assertTrue(Tarot.draw(player, teller, 1) == null, "Ohne Geld gezogen");
            helper.assertTrue(player.getData(ModAttachments.TAROT_DAY) != Tarot.day(level), "Ohne Geld als gezogen vermerkt");
            // drei Silber und ein Bronze: die Lesung kostet die drei Silber
            player.getInventory().add(new ItemStack(Coin.SILVER.item(), 3));
            player.getInventory().add(new ItemStack(Coin.BRONZE.item(), 1));
            int xp = player.totalExperience;
            TarotCard card = Tarot.draw(player, teller, 1);
            helper.assertTrue(card != null, "Keine Karte gezogen");
            helper.assertTrue(Coins.total(player) == 1, "Falsch bezahlt: " + Coins.total(player) + " Bronze übrig statt 1");
            helper.assertTrue(cards(player) == 1, "Kein Andenken: " + cards(player));
            helper.assertTrue(bestowed(player, card, xp), "Die Karte " + card.id() + " wirkt nicht");
            helper.assertTrue(player.getData(ModAttachments.TAROT_DAY) == Tarot.day(level), "Der Tag ist nicht vermerkt");
            helper.assertTrue(teller.isReading() && !teller.getMainHandItem().isEmpty(), "Die Wahrsagerin hält die Karte nicht hoch");
            // am selben Tag nicht noch einmal (auch mit Geld)
            player.getInventory().add(new ItemStack(Coin.SILVER.item(), 3));
            helper.assertTrue(Tarot.draw(player, teller, 0) == null, "Am selben Tag zweimal gezogen");
            helper.assertTrue(Coins.total(player) == 28, "Für nichts bezahlt: " + Coins.total(player));
            // zu weit fort: nichts
            player.setData(ModAttachments.TAROT_DAY, Tarot.day(level) - 1);
            BiomeBeastGameTests.place(helper, player, new BlockPos(4, 1, 2).north(12), 0.0f);
            helper.assertTrue(Tarot.draw(player, teller, 2) == null, "Aus der Ferne gezogen");
            // am nächsten Tag (der Vermerk ist von gestern): wieder
            BiomeBeastGameTests.place(helper, player, new BlockPos(4, 1, 2), 0.0f);
            TarotCard second = Tarot.draw(player, teller, 2);
            helper.assertTrue(second != null, "Am nächsten Tag keine Karte");
            helper.assertTrue(Coins.total(player) == 1, "Am nächsten Tag falsch bezahlt: " + Coins.total(player));
            helper.assertTrue(cards(player) == 2, "Kein zweites Andenken: " + cards(player));
            // Segen und Fluch: sieben und fünf, jede mit eigener Wirkung (der Magier mit Erfahrung)
            int blessings = 0;
            for (TarotCard c : TarotCard.values()) {
                blessings += c.blessing() ? 1 : 0;
                helper.assertTrue(c == TarotCard.MAGICIAN || c.effect() != null, "Die Karte " + c.id() + " hat keine Wirkung");
                helper.assertTrue(Fortune.card(c).get().card() == c, "Das Andenken zu " + c.id() + " stimmt nicht");
            }
            helper.assertTrue(blessings == 7, "Segen: " + blessings + " statt 7");
            helper.assertTrue(Tarot.untilDawn(level) >= Tarot.MIN_TICKS && Tarot.untilDawn(level) <= 24000, "Bis zum Morgen: " + Tarot.untilDawn(level));
            leave(player);
            helper.succeed();
        } catch (RuntimeException e) {
            leave(player);
            throw e;
        }
    }

    /** Wer die Wahrsagerin schlägt, den trifft ihr Fluch; sie selbst nimmt keinen Schaden. */
    private static void curse(GameTestHelper helper) {
        floor(helper);
        FortuneTellerEntity teller = teller(helper, new BlockPos(4, 1, 5));
        ServerPlayer player = BiomeBeastGameTests.survivor(helper, new BlockPos(4, 1, 3), 0.0f);
        player.setGameMode(GameType.SURVIVAL);
        try {
            float health = teller.getHealth();
            boolean hurt = teller.hurtServer(helper.getLevel(), helper.getLevel().damageSources().playerAttack(player), 6.0f);
            helper.assertTrue(!hurt && teller.getHealth() >= health, "Die Wahrsagerin nimmt Schaden");
            helper.assertTrue(teller.isAlive(), "Die Wahrsagerin ist gefallen");
            boolean cursed = false;
            for (TarotCard card : TarotCard.values()) {
                if (!card.blessing() && card.effect() != null && player.hasEffect(card.effect())) {
                    cursed = player.getEffect(card.effect()).getDuration() > FortuneTellerEntity.CURSE_TICKS - 20;
                }
            }
            helper.assertTrue(cursed, "Kein Fluch auf dem, der sie schlägt");
            helper.assertTrue(!teller.removeWhenFarAway(1.0e6), "Sie verschwindet in der Ferne");
            leave(player);
            helper.succeed();
        } catch (RuntimeException e) {
            leave(player);
            throw e;
        }
    }

    /** Das Zelt: die Wahrsagerin hinter dem Tisch, die Kugel darauf, Lesepult mit Buch, Truhe, freier Eingang. */
    private static void tent(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos o = new BlockPos(86_000, 100, 86_000);
        List<long[]> forced = new ArrayList<>();
        for (int cx = (o.getX() - 20) >> 4; cx <= (o.getX() + 20) >> 4; cx++) {
            for (int cz = (o.getZ() - 20) >> 4; cz <= (o.getZ() + 20) >> 4; cz++) {
                if (level.setChunkForced(cx, cz, true)) {
                    forced.add(new long[] {cx, cz});
                }
                level.getChunk(cx, cz);
            }
        }
        // eine ebene Wiese: Gras über Erde, darüber Luft
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int dx = -16; dx <= 16; dx++) {
            for (int dz = -16; dz <= 16; dz++) {
                for (int dy = -6; dy <= 14; dy++) {
                    pos.set(o.getX() + dx, o.getY() + dy, o.getZ() + dz);
                    level.removeBlockEntity(pos);
                    level.setBlock(pos, dy >= 0 ? Blocks.AIR.defaultBlockState() : dy == -1 ? Blocks.GRASS_BLOCK.defaultBlockState()
                            : Blocks.DIRT.defaultBlockState(), 2 | 16);
                }
            }
        }
        SitePiece piece = FortuneTent.piece(o, 0L);
        BoundingBox box = piece.getBoundingBox();
        BoundingBox all = new BoundingBox(box.minX(), level.getMinY(), box.minZ(), box.maxX(), level.getMaxY(), box.maxZ());
        piece.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), RandomSource.create(7), all,
                ChunkPos.containing(o), o);
        BoundingBox area = FortuneTent.area(piece);
        // (auf einem frisch gestarteten Server dauert es, bis ein so fernes Stück Land seine Wesen kennt)
        ModGameTests.await(helper, () -> !level.getEntitiesOfClass(FortuneTellerEntity.class, AABB.of(area).inflate(4.0), Entity::isAlive).isEmpty(), 160, () -> "Wahrsagerzelt: niemand da", () -> {
            List<String> problems = new ArrayList<>();
            BlockPos home = FortuneTent.local(piece, FortuneTent.TELLER.getX(), FortuneTent.TELLER.getY(), FortuneTent.TELLER.getZ());
            List<FortuneTellerEntity> tellers = level.getEntitiesOfClass(FortuneTellerEntity.class, AABB.of(area).inflate(4.0), Entity::isAlive);
            if (tellers.size() != 1) {
                problems.add(tellers.size() + " Wahrsagerinnen");
            } else {
                FortuneTellerEntity teller = tellers.getFirst();
                if (teller.blockPosition().distManhattan(home) > 1) {
                    problems.add("sie steht nicht hinter dem Tisch: " + teller.blockPosition() + " statt " + home);
                }
                if (!home.equals(teller.home())) {
                    problems.add("ihr Platz ist " + teller.home() + " statt " + home);
                }
                if (!teller.isPersistenceRequired()) {
                    problems.add("sie kann verschwinden");
                }
            }
            for (int dy = 0; dy < 2; dy++) {
                BlockPos p = home.above(dy);
                if (!passable(level, p)) {
                    problems.add("an ihrem Platz ist bei " + p + " kein Raum (" + level.getBlockState(p).getBlock() + ")");
                }
            }
            BlockPos ball = FortuneTent.local(piece, FortuneTent.BALL.getX(), FortuneTent.BALL.getY(), FortuneTent.BALL.getZ());
            BlockState state = level.getBlockState(ball);
            if (!state.is(Fortune.CRYSTAL_BALL.get())) {
                problems.add("keine Kristallkugel auf dem Tisch: " + state.getBlock());
            } else if (state.getLightEmission() < 8) {
                problems.add("die Kugel leuchtet nicht: " + state.getLightEmission());
            }
            BlockPos lectern = FortuneTent.local(piece, FortuneTent.LECTERN.getX(), FortuneTent.LECTERN.getY(), FortuneTent.LECTERN.getZ());
            if (!(level.getBlockEntity(lectern) instanceof LecternBlockEntity desk) || !desk.hasBook()) {
                problems.add("kein Buch der Karten auf dem Lesepult");
            }
            BlockPos chest = FortuneTent.local(piece, FortuneTent.CHEST.getX(), FortuneTent.CHEST.getY(), FortuneTent.CHEST.getZ());
            BlockEntity be = level.getBlockEntity(chest);
            if (!(be instanceof RandomizableContainerBlockEntity c) || !ModLootTables.SITE_FORTUNE_TENT.equals(c.getLootTable())) {
                problems.add("keine Truhe mit der Beute des Zelts");
            }
            // der Eingang ist frei, ebenso der Weg zum Tisch
            for (int z = 1; z <= 4; z++) {
                for (int dy = 0; dy < 2; dy++) {
                    BlockPos p = FortuneTent.local(piece, 0, dy, z);
                    if (!passable(level, p)) {
                        problems.add("der Weg zum Tisch ist bei " + p + " versperrt (" + level.getBlockState(p).getBlock() + ")");
                    }
                }
            }
            for (FortuneTellerEntity teller : tellers) {
                teller.discard();
            }
            for (long[] c : forced) {
                level.setChunkForced((int) c[0], (int) c[1], false);
            }
            helper.assertTrue(problems.isEmpty(), "Wahrsagerzelt: " + String.join("; ", problems));
            helper.succeed();
        });
    }

    /** Frei zum Durchgehen: nichts oder nur etwas Flaches wie ein Teppich. */
    private static boolean passable(ServerLevel level, BlockPos p) {
        var shape = level.getBlockState(p).getCollisionShape(level, p);
        return shape.isEmpty() || shape.max(net.minecraft.core.Direction.Axis.Y) <= 0.07;
    }
}
