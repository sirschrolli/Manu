package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.block.SeatBlock;
import io.github.sirschrolli.kingdomsatwar.block.jail.JailLedgerBlock;
import io.github.sirschrolli.kingdomsatwar.bounty.BanditCaptain;
import io.github.sirschrolli.kingdomsatwar.bounty.Bounties;
import io.github.sirschrolli.kingdomsatwar.bounty.Gang;
import io.github.sirschrolli.kingdomsatwar.bounty.Gangs;
import io.github.sirschrolli.kingdomsatwar.bounty.Jail;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.economy.Reputation;
import io.github.sirschrolli.kingdomsatwar.economy.town.Blueprint;
import io.github.sirschrolli.kingdomsatwar.economy.town.BuildingType;
import io.github.sirschrolli.kingdomsatwar.entity.SeatEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.BanditEntity;
import io.github.sirschrolli.kingdomsatwar.network.JailLedgerPayload;
import io.github.sirschrolli.kingdomsatwar.registry.Bounty;
import io.github.sirschrolli.kingdomsatwar.registry.Jails;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.war.LandWatch;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Kerker und Lösegeld (seit 3.2.4): Ein schwer verwundeter Bandit ergibt sich (wenn er sich ergibt) – er kniet ohne Waffe und ist für
 * niemanden mehr ein Gegner; einer, der kämpft, fällt; der Hauptmann ergibt sich erst, wenn keiner seiner Leute mehr kämpft. Fesseln
 * binden ihn und legen ihn an die Kette, die nichts zurücklässt, wenn man ihn loslässt. Am Pult kommen die Gefesselten auf freie
 * Pritschen (sind es zu wenige, bleibt einer draußen); Lösegeld erst nach einem Tag, Ausliefern jederzeit. Der gesuchte Hauptmann:
 * gefesselt ist seine Bande „gefangen“, ausgeliefert gibt es sein Kopfgeld, gegen Lösegeld anderthalbmal so viel. Und der Kerker der
 * Siedlung steht vollständig – mit drei Zellen, in die das Pult seine Gefangenen setzt.
 */
final class JailGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");
    private static final Identifier TOWN = KingdomsAtWar.id("test_town");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SURRENDER =
            ModGameTests.TEST_FUNCTIONS.register("jail_surrender", () -> JailGameTests::surrender);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SHACKLES =
            ModGameTests.TEST_FUNCTIONS.register("jail_shackles", () -> JailGameTests::shackles);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LEDGER =
            ModGameTests.TEST_FUNCTIONS.register("jail_ledger", () -> JailGameTests::ledger);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CAPTAIN =
            ModGameTests.TEST_FUNCTIONS.register("jail_captain", () -> JailGameTests::captain);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BUILD =
            ModGameTests.TEST_FUNCTIONS.register("jail_build", () -> JailGameTests::build);

    private JailGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : List.of(SURRENDER, SHACKLES, LEDGER, CAPTAIN)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 200, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
        event.registerTest(BUILD.getId(), new FunctionGameTestInstance(BUILD.key(),
                new TestData<>(environment, Level.OVERWORLD, TOWN, 300, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    private static ServerPlayer player(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.getInventory().clearContent();
        player.setGameMode(GameType.SURVIVAL);
        BlockPos at = helper.absolutePos(new BlockPos(4, 1, 4));
        player.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0.0f, 0.0f);
        return player;
    }

    private static <T extends BanditEntity> T bandit(GameTestHelper helper, EntityType<T> type, int x, int z) {
        T bandit = helper.spawn(type, new BlockPos(x, 1, z));
        bandit.setPersistenceRequired();
        return bandit;
    }

    /** Ein Bandit, der sich {@code player} ergeben hat und gefesselt an dessen Kette geht. */
    private static BanditEntity bound(GameTestHelper helper, ServerPlayer player, int x, int z) {
        BanditEntity bandit = bandit(helper, ModEntities.BANDIT.get(), x, z);
        bandit.surrender(helper.getLevel(), player);
        bandit.bind(helper.getLevel(), player);
        return bandit;
    }

    private static void desk(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, Jails.JAIL_LEDGER.get().defaultBlockState().setValue(JailLedgerBlock.FACING, Direction.SOUTH));
    }

    private static void bunk(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, Jails.PRISON_BUNK.get().defaultBlockState().setValue(SeatBlock.FACING, Direction.NORTH));
    }

    // =====================================================================================
    // Sich ergeben
    // =====================================================================================

    private static void surrender(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = player(helper);
        BanditEntity yields = bandit(helper, ModEntities.BANDIT.get(), 2, 2);
        yields.setYields(true);
        // ein leichter Hieb: nichts
        yields.hurtServer(level, level.damageSources().playerAttack(player), 2.0f);
        helper.assertTrue(yields.captive() == BanditEntity.FREE, "Ein leichter Hieb, und er ergibt sich schon");
        // der schwere Hieb: Er kniet nieder, ohne Waffe, und ist niemandes Gegner mehr
        yields.hurtServer(level, level.damageSources().playerAttack(player), 1000.0f);
        helper.assertTrue(yields.isAlive() && yields.captive() == BanditEntity.SURRENDERED, "Er hat sich nicht ergeben");
        helper.assertTrue(yields.getHealth() >= 2.0f && yields.getMainHandItem().isEmpty() && yields.getTarget() == null,
                "Er hat noch seine Waffe, ein Ziel oder kaum Leben: " + yields.getHealth());
        helper.assertTrue(!yields.canBeSeenAsEnemy() && !LandWatch.intruder(yields), "Wer sich ergeben hat, gilt noch als Gegner");
        yields.setTarget(player);
        helper.assertTrue(yields.getTarget() == null, "Wer sich ergeben hat, greift wieder an");
        // wer kämpft, fällt; ohne Spieler ergibt sich keiner
        BanditEntity fights = bandit(helper, ModEntities.BANDIT.get(), 7, 2);
        fights.setYields(false);
        fights.hurtServer(level, level.damageSources().playerAttack(player), 1000.0f);
        helper.assertTrue(fights.isDeadOrDying(), "Wer kämpfen will, ergibt sich trotzdem");
        BanditEntity fallen = bandit(helper, ModEntities.BANDIT.get(), 12, 2);
        fallen.setYields(true);
        fallen.hurtServer(level, level.damageSources().generic(), 1000.0f);
        helper.assertTrue(fallen.isDeadOrDying(), "Ohne Spieler ergibt sich einer");
        // der Hauptmann: erst, wenn keiner seiner Leute mehr kämpft
        BanditCaptain captain = bandit(helper, Bounty.BANDIT_CAPTAIN.get(), 4, 10);
        BanditEntity mate = bandit(helper, ModEntities.BANDIT.get(), 9, 10);
        captain.hurtServer(level, level.damageSources().playerAttack(player), captain.getMaxHealth() * 0.8f);
        helper.assertTrue(captain.isAlive() && captain.captive() == BanditEntity.FREE, "Der Hauptmann ergibt sich, obwohl seine Leute kämpfen");
        mate.surrender(level, player);
        captain.hurtServer(level, level.damageSources().playerAttack(player), 6.0f);
        helper.assertTrue(captain.isAlive() && captain.captive() == BanditEntity.SURRENDERED, "Der Hauptmann ergibt sich nicht, als er allein ist");
        // Piraten ergeben sich nie
        var pirate = helper.spawn(ModEntities.PIRATE.get(), new BlockPos(12, 1, 10));
        pirate.hurtServer(level, level.damageSources().playerAttack(player), 1000.0f);
        helper.assertTrue(pirate.isDeadOrDying(), "Ein Pirat hat sich ergeben");
        helper.succeed();
    }

    // =====================================================================================
    // Fesseln und Kette
    // =====================================================================================

    private static void shackles(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = player(helper);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Jails.SHACKLES.get(), 2));
        // Fesseln an einem, der noch kämpft: nichts
        BanditEntity free = bandit(helper, ModEntities.BANDIT.get(), 2, 2);
        free.interact(player, InteractionHand.MAIN_HAND, free.position());
        helper.assertTrue(free.captive() == BanditEntity.FREE && player.getMainHandItem().getCount() == 2, "Fesseln an einem, der kämpft");
        // an einem, der sich ergeben hat: gefesselt, an der Kette
        BanditEntity bandit = bandit(helper, ModEntities.BANDIT.get(), 6, 4);
        bandit.surrender(level, player);
        helper.assertTrue(bandit.interact(player, InteractionHand.MAIN_HAND, bandit.position()).consumesAction(), "Fesseln greifen nicht");
        helper.assertTrue(bandit.captive() == BanditEntity.BOUND, "Er ist nicht gefesselt");
        helper.assertTrue(bandit.isLeashed() && bandit.getLeashHolder() == player, "Er ist nicht an der Kette");
        helper.assertTrue(player.getMainHandItem().getCount() == 1, "Die Fesseln wurden nicht verbraucht");
        helper.assertTrue(!bandit.canBeSeenAsEnemy() && bandit.isPersistenceRequired(), "Gefesselt noch ein Gegner oder flüchtig");
        // losgelassen: Er bleibt gefesselt, und keine Leine bleibt liegen; ein Klick nimmt ihn wieder an die Kette
        bandit.dropLeash();
        helper.assertTrue(!bandit.isLeashed() && bandit.captive() == BanditEntity.BOUND, "Losgelassen nicht mehr gefesselt");
        helper.assertTrue(level.getEntitiesOfClass(ItemEntity.class, new AABB(bandit.blockPosition()).inflate(4),
                item -> item.getItem().is(Items.LEAD)).isEmpty(), "Eine Leine liegt herum");
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        bandit.interact(player, InteractionHand.MAIN_HAND, bandit.position());
        helper.assertTrue(bandit.isLeashed() && bandit.getLeashHolder() == player, "Ein Klick nimmt ihn nicht an die Kette");
        // und wer einen Gefangenen erschlägt, verliert Ansehen (unter null sinkt es nicht: erst etwas davon)
        Reputation.add(player, 10);
        int before = Reputation.points(player);
        bandit.hurtServer(level, level.damageSources().playerAttack(player), 1000.0f);
        helper.assertTrue(bandit.isDeadOrDying() && Reputation.points(player) < before, "Einen Gefangenen erschlagen kostet nichts");
        helper.succeed();
    }

    // =====================================================================================
    // Das Pult: abgeben, Lösegeld, Ausliefern
    // =====================================================================================

    private static void ledger(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = player(helper);
        BlockPos desk = new BlockPos(1, 1, 1);
        desk(helper, desk);
        BlockPos ledger = helper.absolutePos(desk);
        bunk(helper, new BlockPos(5, 1, 8));
        bunk(helper, new BlockPos(8, 1, 8));
        List<BanditEntity> led = List.of(bound(helper, player, 3, 3), bound(helper, player, 5, 3), bound(helper, player, 7, 3));
        helper.assertTrue(Jail.freeBunks(level, ledger).size() == 2, "Das Pult findet " + Jail.freeBunks(level, ledger).size() + " Pritschen");
        // drei Gefesselte, zwei Pritschen: einer bleibt draußen
        int jailed = Jail.deliver(player, ledger);
        helper.assertValueEqual(jailed, 2, "Gefangene im Kerker");
        List<BanditEntity> prisoners = Jail.prisoners(level, ledger);
        helper.assertTrue(prisoners.size() == 2 && led.stream().filter(b -> b.captive() == BanditEntity.BOUND).count() == 1,
                "Im Kerker " + prisoners.size());
        for (BanditEntity prisoner : prisoners) {
            helper.assertTrue(prisoner.getVehicle() instanceof SeatEntity seat
                    && level.getBlockState(seat.blockPosition()).is(Jails.PRISON_BUNK.get()), "Ein Gefangener sitzt nicht auf seiner Pritsche");
            helper.assertTrue(!prisoner.isLeashed(), "Im Kerker noch an der Kette");
        }
        helper.assertTrue(Jail.freeBunks(level, ledger).isEmpty(), "Besetzte Pritschen gelten als frei");
        // das Buch: zwei Gefangene, das Lösegeld noch nicht geboten
        JailLedgerPayload payload = JailLedgerPayload.of(level, ledger);
        helper.assertTrue(payload.prisoners().size() == 2 && payload.prisoners().stream().noneMatch(JailLedgerPayload.Prisoner::offered)
                && payload.prisoners().get(0).ransom() == Jail.RANSOM && payload.prisoners().get(0).bounty() == Jail.BOUNTY,
                "Das Kerkerbuch stimmt nicht: " + payload.prisoners());
        BanditEntity first = prisoners.get(0);
        BanditEntity second = prisoners.get(1);
        helper.assertTrue(!Jail.acceptRansom(player, first) && first.isAlive(), "Lösegeld vor dem ersten Tag");
        // nach einem Tag: das Lösegeld
        first.setJailedAt(level.getGameTime() - Jail.OFFER_DELAY);
        helper.assertTrue(Jail.offered(level, first), "Nach einem Tag kein Angebot");
        int coins = Coins.total(player);
        helper.assertTrue(Jail.acceptRansom(player, first) && first.isRemoved(), "Das Lösegeld wurde nicht genommen");
        helper.assertValueEqual(Coins.total(player) - coins, Jail.RANSOM, "Lösegeld");
        // Ausliefern: das Kopfgeld und Ansehen
        coins = Coins.total(player);
        int reputation = Reputation.points(player);
        helper.assertTrue(Jail.handOver(player, second) && second.isRemoved(), "Er wurde nicht ausgeliefert");
        helper.assertValueEqual(Coins.total(player) - coins, Jail.BOUNTY, "Kopfgeld");
        helper.assertTrue(Reputation.points(player) > reputation, "Ausliefern bringt kein Ansehen");
        // jetzt ist eine Pritsche frei, der dritte kommt hinein
        helper.runAfterDelay(5, () -> {
            helper.assertValueEqual(Jail.deliver(player, ledger), 1, "Der Dritte kommt nicht in den Kerker");
            helper.succeed();
        });
    }

    // =====================================================================================
    // Der gesuchte Hauptmann
    // =====================================================================================

    private static void captain(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = player(helper);
        BlockPos ledger = helper.absolutePos(new BlockPos(1, 1, 1));
        desk(helper, new BlockPos(1, 1, 1));
        BlockPos bunk = new BlockPos(6, 1, 8);
        bunk(helper, bunk);
        Gangs gangs = Gangs.of(level.getServer());
        BlockPos camp = helper.absolutePos(new BlockPos(8, 1, 8));
        Gang gang = new Gang(gangs.nextId(), "Ulf", 0, 1, camp, 30, 0, Bounties.day(level), Gang.CAMPED, Optional.empty(), Optional.empty(),
                Optional.empty());
        gangs.put(gang);
        gangs.save(level.getServer());
        BanditCaptain captain = bandit(helper, Bounty.BANDIT_CAPTAIN.get(), 4, 4);
        captain.joinGang(gang.id(), camp, 12);
        captain.surrender(level, player);
        captain.bind(level, player);
        helper.assertValueEqual(gangs.get(gang.id()).state(), Gang.CAPTURED, "Die Bande nach dem Fesseln");
        helper.assertTrue(Jail.imprison(level, captain, ledger, helper.absolutePos(bunk)) && captain.captive() == BanditEntity.JAILED,
                "Der Hauptmann kommt nicht in den Kerker");
        helper.assertValueEqual(Jail.bounty(level, captain), 30, "Kopfgeld des Hauptmanns");
        helper.assertValueEqual(Jail.ransom(level, captain), 45, "Lösegeld des Hauptmanns");
        int coins = Coins.total(player);
        helper.assertTrue(Jail.handOver(player, captain) && captain.isRemoved(), "Der Hauptmann wurde nicht ausgeliefert");
        helper.assertValueEqual(Coins.total(player) - coins, 30, "Ausgeliefert: das Kopfgeld");
        helper.assertValueEqual(gangs.get(gang.id()).state(), Gang.CLOSED, "Die Bande nach dem Ausliefern");
        // ein zweiter, gegen Lösegeld: anderthalbmal so viel, und sein Kopfgeld verfällt
        Gang other = new Gang(gangs.nextId(), "Hagen", 1, 2, camp, 20, 0, Bounties.day(level), Gang.CAMPED, Optional.empty(), Optional.empty(),
                Optional.empty());
        gangs.put(other);
        gangs.save(level.getServer());
        helper.runAfterDelay(5, () -> {
            BanditCaptain second = bandit(helper, Bounty.BANDIT_CAPTAIN.get(), 4, 4);
            second.joinGang(other.id(), camp, 12);
            second.surrender(level, player);
            second.bind(level, player);
            helper.assertTrue(Jail.imprison(level, second, ledger, helper.absolutePos(bunk)), "Der zweite Hauptmann kommt nicht in den Kerker");
            second.setJailedAt(level.getGameTime() - Jail.OFFER_DELAY);
            int before = Coins.total(player);
            helper.assertTrue(Jail.acceptRansom(player, second) && second.isRemoved(), "Kein Lösegeld für den Hauptmann");
            helper.assertValueEqual(Coins.total(player) - before, 30, "Lösegeld des zweiten Hauptmanns");
            helper.assertValueEqual(gangs.get(other.id()).state(), Gang.CLOSED, "Die Bande nach dem Lösegeld");
            helper.succeed();
        });
    }

    // =====================================================================================
    // Der Kerker der Siedlung
    // =====================================================================================

    private static void build(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TownGameTests.clearArea(helper);
        Blueprint plan = BuildingType.JAIL.blueprint();
        BlockPos origin = TownGameTests.originFor(helper, plan, 22, 22);
        plan.placeAll(level, origin, Rotation.NONE);
        helper.runAfterDelay(20, () -> {
            List<String> problems = new ArrayList<>();
            List<String> off = plan.deviations(level, origin, Rotation.NONE, 4);
            if (!off.isEmpty()) {
                problems.add("unvollständig: " + String.join(", ", off));
            }
            BlockPos ledger = origin.offset(-4, 1, -2);
            if (!level.getBlockState(ledger).is(Jails.JAIL_LEDGER.get())) {
                problems.add("kein Pult bei " + helper.relativePos(ledger));
            }
            List<BlockPos> bunks = Jail.freeBunks(level, ledger);
            if (bunks.size() != 3) {
                problems.add(bunks.size() + " Pritschen statt drei");
            }
            for (int cx : new int[] {-4, 0, 4}) {
                if (!level.getBlockState(origin.offset(cx, 1, 1)).is(Blocks.IRON_DOOR)
                        || level.getBlockState(origin.offset(cx, 1, 1)).getValue(DoorBlock.HALF) != DoubleBlockHalf.LOWER
                        || level.getBlockState(origin.offset(cx, 1, 1)).getValue(DoorBlock.OPEN)) {
                    problems.add("die Zellentür bei x " + cx + " fehlt oder steht offen");
                }
            }
            // wer gefesselt hierher kommt, sitzt danach in einer Zelle (hinter dem Gitter)
            if (problems.isEmpty()) {
                ServerPlayer player = helper.makeMockServerPlayerInLevel();
                player.snapTo(origin.getX() - 3.5, origin.getY() + 1, origin.getZ() - 1.5, 0.0f, 0.0f);
                BanditEntity bandit = ModEntities.BANDIT.get().create(level, net.minecraft.world.entity.EntitySpawnReason.EVENT);
                if (bandit == null) {
                    throw helper.assertionException("Kein Bandit");
                }
                bandit.snapTo(origin.getX() - 1.5, origin.getY() + 1, origin.getZ() - 1.5, 0.0f, 0.0f);
                level.addFreshEntity(bandit);
                bandit.surrender(level, player);
                bandit.bind(level, player);
                if (Jail.deliver(player, ledger) != 1 || !(bandit.getVehicle() instanceof SeatEntity seat)
                        || seat.blockPosition().getZ() - origin.getZ() != 3) {
                    problems.add("der Gefangene sitzt nicht in einer Zelle");
                }
                bandit.discard();
            }
            TownGameTests.clearArea(helper);
            helper.assertTrue(problems.isEmpty(), problems.size() + " Fehler: " + String.join(" ¦ ", problems));
            helper.succeed();
        });
    }
}
