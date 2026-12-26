package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonMaps;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonTheme;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonTraders;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.economy.citizen.Trading;
import io.github.sirschrolli.kingdomsatwar.entity.villager.DungeonTrader;
import io.github.sirschrolli.kingdomsatwar.registry.DungeonSpoils;
import io.github.sirschrolli.kingdomsatwar.registry.Dungeons;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.MapDecorations;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Der Dungeonhändler (seit 3.2.9): seine Waren (alles für die Dungeons, alles sehr teuer) und ein echter Kauf; die Karte zu einem Dungeon
 * (Name nach der Art, das Zeichen des Eingangs); sein Stand im Dorf (Theke, Sonnensegel, Blick zur Mitte), nur ein Händler je Dorf, nach
 * {@code /kill} ein neuer am selben Platz, und wer ihn fortschiebt, findet ihn wieder hinter der Theke.
 */
final class DungeonTraderGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_town");
    /** Die Mitte der Testfläche – hier die Mitte des „Dorfplatzes“. */
    private static final BlockPos MIDDLE = new BlockPos(24, 2, 24);

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WARES = test("dungeon_trader_wares", DungeonTraderGameTests::wares);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MAP = test("dungeon_trader_map", DungeonTraderGameTests::map);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STAND = test("dungeon_trader_stand", DungeonTraderGameTests::stand);

    private DungeonTraderGameTests() {}

    private static DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> test(String name, Consumer<GameTestHelper> function) {
        return ModGameTests.TEST_FUNCTIONS.register(name, () -> function);
    }

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> test : List.of(WARES, MAP, STAND)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 300, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    /** Ein freier Platz mit Steinboden um {@code center} (Halbmesser {@code r}, fünf Blöcke hoch frei). */
    private static void clear(ServerLevel level, BlockPos center, int r) {
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                level.setBlock(center.offset(dx, -1, dz), Blocks.STONE.defaultBlockState(), 3);
                for (int dy = 0; dy <= 4; dy++) {
                    level.setBlock(center.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), 3);
                }
            }
        }
    }

    private static List<DungeonTrader> traders(ServerLevel level, BlockPos at, double range) {
        return level.getEntitiesOfClass(DungeonTrader.class, new AABB(at).inflate(range), Entity::isAlive);
    }

    // =====================================================================================
    // Waren
    // =====================================================================================

    /** Was er verkauft: die Karte und die fünf Dungeondinge, jedes mindestens zwei Gold teuer; ein Gewölbeschlüssel wird wirklich gekauft. */
    @SuppressWarnings("removal")
    private static void wares(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos spot = helper.absolutePos(MIDDLE);
        clear(level, spot, 4);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.getAbilities().instabuild = false;
        player.snapTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, 0.0f, 0.0f);
        DungeonTrader trader = ModEntities.DUNGEON_TRADER.get().create(level, EntitySpawnReason.COMMAND);
        helper.assertTrue(trader != null, "der Dungeonhändler lässt sich nicht erzeugen");
        trader.setup(0, "Test", spot.east(2));
        trader.snapTo(spot.getX() + 2.5, spot.getY(), spot.getZ() + 0.5, 0.0f, 0.0f);
        trader.setNoAi(true);
        level.addFreshEntity(trader);
        Runnable cleanup = () -> {
            trader.discard();
            player.getInventory().clearContent();
            level.getServer().getPlayerList().remove(player);
        };
        List<Trading.Offer> offers = trader.baseOffers();
        DungeonGameTests.check(helper, cleanup, offers.size() == 6, offers.size() + " Angebote (erwartet: sechs)");
        DungeonGameTests.check(helper, cleanup, offers.getFirst().special().equals(DungeonMaps.OFFER), "die Karte ist nicht das erste Angebot");
        for (Trading.Offer offer : offers) {
            DungeonGameTests.check(helper, cleanup, offer.giveCoins() >= DungeonTrader.MAP_PRICE && offer.giveCoins() >= 324 && offer.give().isEmpty(),
                    "zu billig oder kein Verkauf: " + offer.get() + " für " + offer.giveCoins());
        }
        int key = -1;
        for (int i = 0; i < offers.size(); i++) {
            if (offers.get(i).get().is(DungeonSpoils.VAULT_KEY.get())) {
                key = i;
            }
        }
        DungeonGameTests.check(helper, cleanup, key >= 0, "kein Gewölbeschlüssel im Angebot");
        for (var item : List.of(DungeonSpoils.RETURN_SCROLL.get(), DungeonSpoils.SOUL_CHIME.get(), DungeonSpoils.DEPTH_COMPASS.get())) {
            DungeonGameTests.check(helper, cleanup, offers.stream().anyMatch(o -> o.get().is(item)), "nicht im Angebot: " + item);
        }
        // ein echter Kauf: genau der Preis (ohne Ansehen kein Rabatt) – sieben Bronze bleiben übrig
        Trading.Offer offer = Trading.offers(player, trader).get(key);
        player.getInventory().clearContent();
        Coins.give(player, offer.giveCoins() + 7);
        Trading.Result result = Trading.trade(player, trader.getId(), key);
        DungeonGameTests.check(helper, cleanup, result == Trading.Result.DONE, "Kauf des Schlüssels: " + result);
        DungeonGameTests.check(helper, cleanup, player.getInventory().countItem(DungeonSpoils.VAULT_KEY.get()) == 1, "der Schlüssel fehlt");
        DungeonGameTests.check(helper, cleanup, Coins.total(player) == 7, "Wechselgeld " + Coins.total(player) + " (erwartet: 7)");
        // ohne Geld kein Kauf
        Trading.Result broke = Trading.trade(player, trader.getId(), key);
        DungeonGameTests.check(helper, cleanup, broke == Trading.Result.MISSING_COINS, "Kauf ohne Geld: " + broke);
        cleanup.run();
        helper.succeed();
    }

    // =====================================================================================
    // Karten
    // =====================================================================================

    /** Die Karte zu einem Dungeon: eine gefüllte Karte, benannt nach der Art des Eingangs, das Zeichen des Eingangs genau dort. */
    private static void map(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos gate = helper.absolutePos(MIDDLE).offset(300, 0, -200);
        for (DungeonTheme theme : DungeonTheme.values()) {
            ItemStack map = DungeonMaps.map(level, gate, theme);
            helper.assertTrue(map.is(Items.FILLED_MAP), theme + ": keine gefüllte Karte");
            var name = map.get(DataComponents.ITEM_NAME);
            helper.assertTrue(name != null && name.getContents() instanceof TranslatableContents t
                    && t.getKey().equals("item.kingdomsatwar.map.dungeon." + theme.id()), theme + ": falscher Name " + name);
            MapDecorations decorations = map.getOrDefault(DataComponents.MAP_DECORATIONS, MapDecorations.EMPTY);
            boolean marked = decorations.decorations().values().stream().anyMatch(entry -> entry.type().value() == Dungeons.GATE_MARK.get()
                    && (int) entry.x() == gate.getX() && (int) entry.z() == gate.getZ());
            helper.assertTrue(marked, theme + ": das Zeichen des Eingangs fehlt oder sitzt falsch: " + decorations);
        }
        helper.assertTrue(DungeonMaps.icon().is(Items.FILLED_MAP), "das Bild im Handelsfenster ist keine Karte");
        helper.succeed();
    }

    // =====================================================================================
    // Der Stand
    // =====================================================================================

    /**
     * Auf einem freien Platz baut sich der Händler seinen Stand: Fässer als Theke, das Sonnensegel aus Wolle darüber, er selbst dahinter
     * mit Blick zur Mitte. Nur ein Händler je Dorf; nach {@code /kill} tritt ein neuer an denselben Platz (der Stand bleibt); wer ihn
     * fortschiebt, findet ihn bald wieder hinter der Theke.
     */
    private static void stand(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos center = helper.absolutePos(MIDDLE);
        clear(level, center, 15);
        DungeonTraders.forget(level, center);
        traders(level, center, 30.0).forEach(Entity::discard);
        Runnable cleanup = () -> {
            traders(level, center, 30.0).forEach(Entity::discard);
            DungeonTraders.forget(level, center);
            clear(level, center, 15);
        };
        try {
            DungeonTrader first = DungeonTraders.settle(level, center);
            DungeonTraders.Stand stand = DungeonTraders.stand(level, center);
            DungeonGameTests.check(helper, cleanup, first != null && stand != null, "kein Händler oder kein Platz gemerkt");
            DungeonGameTests.check(helper, cleanup, stand.stall(), "auf freiem Platz kein Stand gebaut");
            BlockPos home = stand.home();
            Direction facing = stand.facing();
            Direction side = facing.getClockWise();
            DungeonGameTests.check(helper, cleanup, home.distManhattan(center) >= 5 && Math.abs(home.getY() - center.getY()) <= 1,
                    "der Stand steht nicht am Rand des Platzes: " + home.toShortString());
            // er blickt zur Mitte
            Vec3 toCenter = Vec3.atCenterOf(center).subtract(Vec3.atCenterOf(home));
            DungeonGameTests.check(helper, cleanup, toCenter.dot(new Vec3(facing.getStepX(), 0, facing.getStepZ())) > 0.0,
                    "der Stand blickt nicht zur Mitte (" + facing + ")");
            DungeonGameTests.check(helper, cleanup, level.getBlockState(home.relative(facing).relative(side)).is(Blocks.BARREL)
                    && level.getBlockState(home.relative(facing).relative(side, -1)).is(Blocks.BARREL), "die Theke fehlt");
            DungeonGameTests.check(helper, cleanup, level.getBlockState(home.above(3)).is(Blocks.WOOL.black())
                    || level.getBlockState(home.above(3)).is(Blocks.WOOL.purple()), "kein Sonnensegel über dem Händler");
            DungeonGameTests.check(helper, cleanup, level.getBlockState(home.above(2)).isAir(), "unter dem Sonnensegel kein Platz für den Kopf");
            DungeonGameTests.check(helper, cleanup, first.home() != null && first.home().equals(home), "der Händler hat einen anderen Platz");
            // nur einer je Dorf
            DungeonTrader again = DungeonTraders.settle(level, center);
            DungeonGameTests.check(helper, cleanup, again == first && traders(level, center, 30.0).size() == 1,
                    traders(level, center, 30.0).size() + " Händler nach dem zweiten Mal (erwartet: einer)");
            // nach /kill: ein neuer am selben Platz, der Stand bleibt
            first.discard();
            DungeonTrader next = DungeonTraders.settle(level, center);
            DungeonGameTests.check(helper, cleanup, next != null && next != first && next.blockPosition().equals(home),
                    "nach dem Tod kein neuer Händler an seinem Platz");
            DungeonGameTests.check(helper, cleanup, DungeonTraders.stand(level, center).equals(stand), "der Platz hat sich geändert");
            // fortgeschoben: zurück hinter die Theke
            next.teleportTo(home.getX() + 0.5 + 6.0 * facing.getStepX(), home.getY(), home.getZ() + 0.5 + 6.0 * facing.getStepZ());
            helper.runAfterDelay(60, () -> {
                DungeonGameTests.check(helper, cleanup, next.distanceToSqr(Vec3.atBottomCenterOf(home)) < 2.5 * 2.5,
                        "der Händler ist nicht zurück an seinem Stand: " + next.blockPosition().toShortString() + " statt " + home.toShortString());
                cleanup.run();
                helper.succeed();
            });
        } catch (RuntimeException e) {
            cleanup.run();
            throw e;
        }
    }
}
