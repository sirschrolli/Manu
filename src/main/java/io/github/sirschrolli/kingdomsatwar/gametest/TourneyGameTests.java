package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.entity.creature.farm.FarmHorse;
import io.github.sirschrolli.kingdomsatwar.knight.KnightLance;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.Tourneys;
import io.github.sirschrolli.kingdomsatwar.tourney.Joust;
import io.github.sirschrolli.kingdomsatwar.tourney.Lists;
import io.github.sirschrolli.kingdomsatwar.tourney.Ranking;
import io.github.sirschrolli.kingdomsatwar.tourney.TiltBlock;
import io.github.sirschrolli.kingdomsatwar.tourney.Tourney;
import io.github.sirschrolli.kingdomsatwar.tourney.TourneyBoardBlockEntity;
import io.github.sirschrolli.kingdomsatwar.tourney.TourneyKnightEntity;
import io.github.sirschrolli.kingdomsatwar.tourney.Tournament;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Tests zu den Ritterturnieren (3.0.5): Die Tafel findet ihre Schranken (gerade Reihe, lang genug, Bahn frei); die Wertung (Tempo und
 * Helm) und der Ruhm; die Rangliste (je zwei Ritter der großen Reiche, immer dieselben, tägliche Tjoste); Melden mit Startgeld (einmal
 * am Tag, drei Gegner immer stärker), Aufgeben; eine ganze Tjost bis zum ersten Gang – der Ritter reitet ein, wartet, zählt herunter,
 * sprengt an, der Stoß des Spielers zählt; der Turniersieg bringt Preisgeld, Turniersieg und Fortschritte.
 */
final class TourneyGameTests {
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LISTS =
            ModGameTests.TEST_FUNCTIONS.register("tourney_lists", () -> TourneyGameTests::lists);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> RANKING =
            ModGameTests.TEST_FUNCTIONS.register("tourney_ranking", () -> TourneyGameTests::ranking);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> JOIN =
            ModGameTests.TEST_FUNCTIONS.register("tourney_join", () -> TourneyGameTests::join);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> JOUST =
            ModGameTests.TEST_FUNCTIONS.register("tourney_joust", () -> TourneyGameTests::joust);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CHAMPION =
            ModGameTests.TEST_FUNCTIONS.register("tourney_champion", () -> TourneyGameTests::champion);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> AIM =
            ModGameTests.TEST_FUNCTIONS.register("tourney_aim", () -> TourneyGameTests::aim);

    /** Die Schranken im Testfeld: längs x von {@value #FROM} bis {@value #TO}, quer bei z = {@value #ACROSS}. */
    private static final int FROM = 8;
    private static final int TO = 25;
    private static final int ACROSS = 20;
    /** Die Höhe gleich über dem Steinboden des Testfelds. */
    private static final int Y = 0;
    private static final BlockPos BOARD = new BlockPos(FROM - 1, Y, ACROSS - 4);

    private TourneyGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event) {
        for (var test : List.of(LISTS, RANKING, JOIN, JOUST, CHAMPION, AIM)) {
            Holder<TestEnvironmentDefinition<?>> environment = event.registerEnvironment(KingdomsAtWar.id(test.getId().getPath()));
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, TownGameTests.TOWN, 600, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    /** Baut die Schranken (18 Stück) und die Tafel daneben. */
    private static TourneyBoardBlockEntity build(GameTestHelper helper) {
        for (int x = FROM; x <= TO; x++) {
            helper.setBlock(new BlockPos(x, Y, ACROSS), Tourneys.TILT.get().defaultBlockState().setValue(TiltBlock.AXIS, Direction.Axis.X));
        }
        helper.setBlock(BOARD, Tourneys.TOURNEY_BOARD.get().defaultBlockState());
        TourneyBoardBlockEntity board = helper.getLevel().getBlockEntity(helper.absolutePos(BOARD)) instanceof TourneyBoardBlockEntity entity
                ? entity : null;
        helper.assertTrue(board != null, "Die Tafel hat kein Blockobjekt");
        return board;
    }

    private static ServerPlayer player(GameTestHelper helper, String name) {
        ServerPlayer player = MageGameTests.survivalPlayer(helper, name, new io.netty.channel.embedded.EmbeddedChannel[1], 0);
        player.getAbilities().invulnerable = false;
        player.getAbilities().instabuild = false;
        player.getAbilities().mayfly = false;
        player.getAbilities().flying = false;
        return player;
    }

    private static void cleanup(GameTestHelper helper, ServerPlayer... players) {
        MinecraftServer server = helper.getLevel().getServer();
        for (ServerPlayer player : players) {
            if (player.isPassenger()) {
                player.stopRiding();
            }
            if (server.getPlayerList().getPlayer(player.getUUID()) != null) {
                server.getPlayerList().remove(player);
            }
        }
        AABB area = new AABB(helper.absolutePos(BlockPos.ZERO)).inflate(64.0);
        for (TourneyKnightEntity knight : helper.getLevel().getEntitiesOfClass(TourneyKnightEntity.class, area)) {
            knight.vanish(helper.getLevel());
        }
    }

    // =====================================================================================
    // Die Schranken
    // =====================================================================================

    /**
     * Die Tafel findet die nächste Schranke und die ganze gerade Reihe; zu kurz, zu lang, ein Hindernis in der Bahn; eine zerbrochene
     * Schranke teilt die Reihe.
     */
    private static void lists(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        helper.assertTrue(!helper.getBlockState(new BlockPos(FROM, Y - 1, ACROSS)).isAir()
                && helper.getBlockState(new BlockPos(FROM, Y, ACROSS)).isAir(), "Der Boden liegt anders als gedacht: "
                + helper.getBlockState(new BlockPos(FROM, Y - 2, ACROSS)) + " / " + helper.getBlockState(new BlockPos(FROM, Y - 1, ACROSS))
                + " / " + helper.getBlockState(new BlockPos(FROM, Y, ACROSS)) + " / " + helper.getBlockState(new BlockPos(FROM, Y + 1, ACROSS)));
        build(helper);
        Lists lists = Lists.find(level, helper.absolutePos(BOARD));
        helper.assertTrue(lists != null, "Keine Schranken gefunden");
        helper.assertTrue(lists.axis() == Direction.Axis.X && lists.count() == TO - FROM + 1 && lists.longEnough(),
                "Falsche Schranken: " + lists);
        helper.assertTrue(lists.from() == helper.absolutePos(new BlockPos(FROM, Y, ACROSS)).getX()
                && lists.across() == helper.absolutePos(new BlockPos(FROM, Y, ACROSS)).getZ(), "Falsche Lage: " + lists);
        BlockPos obstruction = lists.obstruction(level);
        helper.assertTrue(obstruction == null, "Die Bahn sollte frei sein, Hindernis bei " + obstruction + " ("
                + (obstruction == null ? "" : level.getBlockState(obstruction) + ", relativ " + helper.relativePos(obstruction)) + ")");
        helper.assertTrue(lists.intact(level), "Die Reihe sollte ganz sein");
        // Rechnen: Seiten, Enden, wo sie warten
        Vec3 lane = lists.at(lists.stand(0), -Lists.LANE);
        helper.assertTrue(Math.abs(lists.side(lane) + Lists.LANE) < 1.0E-6 && lists.nearerEnd(lane) == 0 && lists.stand(0) < lists.from(),
                "Falsch gerechnet: " + lane);
        helper.assertTrue(Math.abs(lists.yaw(1) + 90.0f) < 0.01f && Math.abs(lists.yaw(-1) - 90.0f) < 0.01f, "Falsche Blickrichtung");
        // ein Hindernis in der Bahn
        BlockPos block = new BlockPos(FROM + 5, Y, ACROSS + 2);
        helper.setBlock(block, Blocks.OAK_FENCE);
        helper.assertTrue(helper.absolutePos(block).equals(lists.obstruction(level)), "Das Hindernis wird nicht gefunden");
        helper.setBlock(block, Blocks.AIR);
        // eine zerbrochene Schranke: die Reihe ist nicht mehr ganz, die Tafel findet nur noch das kurze Stück
        helper.setBlock(new BlockPos(FROM + 4, Y, ACROSS), Blocks.AIR);
        helper.assertTrue(!lists.intact(level), "Die Lücke fällt nicht auf");
        Lists rest = Lists.find(level, helper.absolutePos(BOARD));
        helper.assertTrue(rest != null && rest.count() == 4 && !rest.longEnough(), "Nach der Lücke: " + rest);
        // die Tafel meldet es
        ServerPlayer player = player(helper, "test-tourney-lists");
        Coins.give(player, 30);
        TourneyBoardBlockEntity board = (TourneyBoardBlockEntity) level.getBlockEntity(helper.absolutePos(BOARD));
        var refusal = Tournament.refusal(level, player, board);
        helper.assertTrue(refusal != null && refusal.getString().contains("4"), "Zu kurz wird nicht gemeldet: " + refusal);
        cleanup(helper, player);
        helper.succeed();
    }

    // =====================================================================================
    // Wertung und Rangliste
    // =====================================================================================

    /**
     * Die Wertung: zu langsam nichts, sonst ein Punkt, im Galopp zwei, am Helm einer mehr; ein Meisterstoß hebt Ungeübte leichter aus
     * dem Sattel. Der Ruhm: gleich starke tauschen 16, wer einen Stärkeren schlägt, gewinnt mehr. Die Rangliste: je zwei Ritter aus den
     * großen Reichen, immer dieselben; kleinere Reiche kommen dazu; die täglichen Tjoste verschieben Ruhm, aber keinen aus dem Nichts.
     */
    private static void ranking(GameTestHelper helper) {
        helper.assertTrue(Joust.score(3.9, true) == 0 && Joust.score(4.0, false) == 1 && Joust.score(8.0, false) == 2
                && Joust.score(5.0, true) == 2 && Joust.score(12.0, true) == 3, "Falsche Wertung");
        helper.assertTrue(Joust.unhorseChance(0.0f) > Joust.unhorseChance(1.0f) && Joust.unhorseChance(1.0f) > 0.0f, "Falsch beim Sturz");
        helper.assertTrue(Math.abs(Ranking.expected(1000, 1000) - 0.5) < 1.0E-9 && Ranking.expected(1200, 1000) > 0.7, "Falsch erwartet");

        Ranking ranking = new Ranking();
        ranking.ensureRoster(List.of());
        List<Ranking.Entry> knights = ranking.knights();
        helper.assertTrue(knights.size() == 8, "Statt 8 Rittern: " + knights.size());
        Set<String> realms = new HashSet<>();
        for (Ranking.Entry knight : knights) {
            realms.add(knight.realmId());
            helper.assertTrue(knight.rating() > 900 && knight.rating() < 1400 && !knight.name().isEmpty(), "Seltsamer Ritter: " + knight.key());
        }
        helper.assertTrue(realms.size() == 4, "Nicht aus allen großen Reichen: " + realms);
        Ranking again = new Ranking();
        again.ensureRoster(List.of());
        for (Ranking.Entry knight : knights) {
            Ranking.Entry twin = again.get(knight.key());
            helper.assertTrue(twin != null && twin.name().equals(knight.name()) && twin.rating() == knight.rating(),
                    "Der Ritter ist nicht immer derselbe: " + knight.key());
        }
        // ein kleineres Reich kommt dazu (einmal)
        Realm lesser = Realm.lesser(3, -2, 0x1234L);
        ranking.ensureRoster(List.of(lesser, lesser));
        helper.assertTrue(ranking.knights().size() == 9 && ranking.get(Ranking.knightKey(lesser, 0)) != null, "Das kleinere Reich fehlt");
        // eine Tjost zwischen gleich starken
        Ranking.Entry a = knights.get(0);
        Ranking.Entry b = knights.get(1);
        int sum = a.rating() + b.rating();
        int before = a.rating();
        ranking.bout(a, b, Ranking.K);
        helper.assertTrue(a.rating() + b.rating() == sum && a.rating() > before && a.wins() == 1 && b.bouts() == 1, "Ruhm falsch verteilt");
        // tägliche Tjoste: der erste Tag zählt nur, dann reiten sie
        int total = 0;
        for (Ranking.Entry knight : ranking.knights()) {
            total += knight.rating();
        }
        RandomSource random = RandomSource.create(7L);
        helper.assertTrue(ranking.newDay(10L, random) && !ranking.newDay(10L, random), "Der Tag wird nicht gemerkt");
        helper.assertTrue(ranking.newDay(11L, random), "Der nächste Tag kommt nicht");
        int after = 0;
        int bouts = 0;
        for (Ranking.Entry knight : ranking.knights()) {
            after += knight.rating();
            bouts += knight.bouts();
        }
        helper.assertTrue(after == total && bouts > 2, "Die täglichen Tjoste stimmen nicht: " + total + " → " + after + ", " + bouts);
        // sortiert, Rang
        List<Ranking.Entry> sorted = ranking.sorted();
        helper.assertTrue(sorted.get(0).rating() >= sorted.get(sorted.size() - 1).rating() && ranking.rank(sorted.get(0).key()) == 1,
                "Falsch sortiert");
        helper.succeed();
    }

    // =====================================================================================
    // Melden
    // =====================================================================================

    /**
     * Melden kostet das Startgeld, bringt drei verschiedene Gegner (der zweite nicht schwächer als der erste, der dritte nicht schwächer
     * als der zweite) und den ersten Ritter in die Schranken; zweimal geht nicht, ein zweiter Spieler muss warten, am selben Tag nicht
     * noch einmal. Aufgeben kostet Ruhm, der Ritter reitet davon.
     */
    private static void join(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TourneyBoardBlockEntity board = build(helper);
        ServerPlayer player = player(helper, "test-tourney-join");
        ServerPlayer other = player(helper, "test-tourney-other");
        Coins.give(player, 30);
        Coins.give(other, 30);
        Vec3 at = helper.absoluteVec(new Vec3(FROM - 2.0, Y, ACROSS - 1.6));
        player.teleportTo(level, at.x, at.y, at.z, Set.of(), -90.0f, 0.0f, true);
        other.teleportTo(level, at.x, at.y, at.z - 2.0, Set.of(), -90.0f, 0.0f, true);
        helper.assertTrue(Tournament.refusal(level, player, board) == null, "Melden sollte gehen: " + Tournament.refusal(level, player, board));
        Tournament.Result result = Tournament.join(level, player, board);
        helper.assertTrue(result.success(), "Melden fehlgeschlagen: " + result.message().getString());
        helper.assertTrue(Coins.total(player) == 30 - Tournament.FEE, "Startgeld nicht bezahlt: " + Coins.total(player));
        Tourney tourney = board.tourney();
        helper.assertTrue(tourney != null && tourney.player().equals(player.getUUID()), "Kein Turnier");
        Ranking ranking = Ranking.of(level.getServer());
        List<String> opponents = tourney.opponents();
        helper.assertTrue(opponents.size() == 3 && new HashSet<>(opponents).size() == 3, "Keine drei verschiedenen Gegner: " + opponents);
        int r0 = ranking.get(opponents.get(0)).rating();
        int r1 = ranking.get(opponents.get(1)).rating();
        int r2 = ranking.get(opponents.get(2)).rating();
        helper.assertTrue(r0 <= r1 && r1 <= r2, "Die Gegner werden nicht stärker: " + r0 + ", " + r1 + ", " + r2);
        helper.assertTrue(!Tournament.join(level, player, board).success(), "Zweimal gemeldet");
        helper.assertTrue(!Tournament.join(level, other, board).success(), "Ein zweiter Spieler reitet mit");
        int[] phase = {0};
        int[] rating = {0};
        helper.succeedWhen(() -> {
            if (phase[0] == 0) {
                // der erste Ritter reitet ein und wartet an seinem Ende
                helper.assertTrue(tourney.knight() != null && level.getEntity(tourney.knight()) instanceof TourneyKnightEntity,
                        "Der Ritter ist noch nicht da");
                TourneyKnightEntity knight = (TourneyKnightEntity) level.getEntity(tourney.knight());
                helper.assertTrue(knight.isPassenger() && knight.horse() != null && knight.key().equals(opponents.get(0)),
                        "Der Ritter sitzt nicht im Sattel");
                helper.assertTrue(tourney.phase() == Tourney.Phase.READY, "Er wartet noch nicht: " + tourney.phase());
                helper.assertTrue(KnightLance.pennant(knight.getMainHandItem()) >= 0 && knight.getOffhandItem().is(Items.SHIELD),
                        "Lanze mit Wimpel und Schild fehlen");
                Vec3 stand = tourney.lists().at(tourney.lists().stand(1), Lists.LANE);
                helper.assertTrue(knight.position().distanceTo(stand) < 1.5, "Er wartet nicht an seinem Ende: " + knight.position() + " statt " + stand);
                Ranking.Entry me = ranking.get(player.getUUID().toString());
                rating[0] = me.rating();
                phase[0] = 1;
                Tournament.Result left = Tournament.leave(level, player, board);
                helper.assertTrue(left.success(), "Aufgeben ging nicht");
                return;
            }
            helper.assertTrue(board.tourney() == null, "Das Turnier läuft noch");
            helper.assertTrue(level.getEntitiesOfClass(TourneyKnightEntity.class, new AABB(helper.absolutePos(BlockPos.ZERO)).inflate(64.0)).isEmpty(),
                    "Der Ritter ist noch da");
            helper.assertTrue(ranking.get(player.getUUID().toString()).rating() < rating[0], "Aufgeben kostet keinen Ruhm");
            helper.assertTrue(!Tournament.join(level, player, board).success(), "Am selben Tag noch einmal gemeldet");
            Ranking.of(level.getServer()).forgetDay(player.getUUID());
            helper.assertTrue(Tournament.refusal(level, player, board) == null || Coins.total(player) < Tournament.FEE,
                    "Am nächsten Tag geht es nicht wieder");
            cleanup(helper, player, other);
        });
    }

    // =====================================================================================
    // Eine Tjost
    // =====================================================================================

    /**
     * Ein ganzer Gang: Der Spieler sitzt am westlichen Ende auf seinem Pferd, die Lanze in der Hand; der Ritter reitet am anderen Ende
     * ein, wartet, die Uhr zählt herunter, er sprengt an (Lanze eingelegt) – der Spieler stößt im Galopp auf seinen Helm (drei Punkte),
     * sie sind aneinander vorbei (sein Stoß ist gewürfelt, tötet aber nicht), dann wendet er um das Ende der Schranke (oder die Tjost ist
     * vorbei, wenn er aus dem Sattel geflogen ist).
     */
    private static void joust(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TourneyBoardBlockEntity board = build(helper);
        ServerPlayer player = player(helper, "test-tourney-joust");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(io.github.sirschrolli.kingdomsatwar.registry.Knights.KNIGHT_LANCE.get()));
        Coins.give(player, 30);
        Lists lists = Lists.find(level, helper.absolutePos(BOARD));
        Vec3 at = lists.at(lists.stand(0), -Lists.LANE);
        player.teleportTo(level, at.x, at.y, at.z, Set.of(), lists.yaw(1), 0.0f, true);
        FarmHorse horse = ModEntities.FARM_HORSE.get().create(level, EntitySpawnReason.COMMAND);
        horse.snapTo(at.x, at.y, at.z, lists.yaw(1), 0.0f);
        horse.setTamed(true);
        horse.setNoAi(true);
        horse.setItemSlot(EquipmentSlot.SADDLE, new ItemStack(Items.SADDLE));
        level.addFreshEntity(horse);
        player.startRiding(horse, true, true);
        helper.assertTrue(player.getVehicle() == horse, "Der Spieler sitzt nicht auf");
        Tournament.Result result = Tournament.join(level, player, board);
        helper.assertTrue(result.success(), "Melden fehlgeschlagen: " + result.message().getString());
        Tourney tourney = board.tourney();
        boolean[] seen = new boolean[4]; // gewartet, gezählt, angesprengt (Lanze eingelegt), gestoßen
        float health = player.getHealth();
        helper.onEachTick(() -> {
            if (tourney.phase() == Tourney.Phase.READY) {
                seen[0] = true;
            }
            if (tourney.phase() == Tourney.Phase.COUNTDOWN) {
                seen[1] = true;
            }
            if (tourney.phase() != Tourney.Phase.CHARGE || tourney.knight() == null
                    || !(level.getEntity(tourney.knight()) instanceof TourneyKnightEntity knight)) {
                return;
            }
            if (knight.isUsingItem()) {
                seen[2] = true;
            }
            // der Spieler stößt im Galopp auf den Helm, sobald der Ritter in Reichweite der Lanze ist
            double distance = knight.getEyePosition().distanceTo(player.getEyePosition());
            if (!seen[3] && distance < 4.8 && distance > 2.8) {
                seen[3] = true;
                Vec3 look = knight.getEyePosition().subtract(player.getEyePosition());
                float yaw = Lists.yaw(look.x, look.z);
                float pitch = (float) (-Math.atan2(look.y, look.horizontalDistance()) * 180.0 / Math.PI);
                player.setYRot(yaw);
                player.setXRot(pitch);
                player.setYHeadRot(yaw);
                if (!player.isUsingItem()) {
                    player.startUsingItem(InteractionHand.MAIN_HAND);
                }
                Vec3 ahead = new Vec3(look.x, 0.0, look.z).normalize();
                player.setKnownMovement(ahead.scale(10.0 / 20.0));
                ItemStack lance = player.getMainHandItem();
                var kinetic = lance.get(DataComponents.KINETIC_WEAPON);
                kinetic.damageEntities(lance, lance.getUseDuration(player) - (kinetic.delayTicks() + 2), player, EquipmentSlot.MAINHAND);
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(seen[0] && seen[1], "Nicht gewartet oder nicht gezählt");
            helper.assertTrue(seen[3], "Der Ritter kam nicht in Reichweite");
            helper.assertTrue(seen[2], "Der Ritter hat die Lanze nicht eingelegt");
            helper.assertTrue(tourney.phase() == Tourney.Phase.TURN || tourney.phase() == Tourney.Phase.RESULT
                    || tourney.phase() == Tourney.Phase.READY, "Der Gang ist noch nicht vorbei: " + tourney.phase());
            helper.assertTrue(tourney.scorePlayer() == 3, "Der Meisterstoß zählt nicht drei: " + tourney.scorePlayer());
            helper.assertTrue(player.isAlive() && player.getHealth() >= 1.0f, "Die stumpfe Lanze hat getötet");
            helper.assertTrue(tourney.phase() == Tourney.Phase.RESULT || tourney.pass() == 1, "Kein zweiter Gang: " + tourney.pass());
            helper.assertTrue(tourney.phase() == Tourney.Phase.RESULT || player.getHealth() <= health,
                    "Seltsam: mehr Leben als vorher");
            horse.discard();
            cleanup(helper, player);
        });
    }

    /**
     * Gezielt auf das Bild: Der Spieler hält die Lanze eingelegt und zielt im Galopp auf den Helm – aber dahin, wo der Ritter vor drei
     * Ticks war (so hinkt sein Bild hinterher). Der Herold zählt es trotzdem (drei Punkte), ohne dass die Lanze selbst trifft.
     */
    private static void aim(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TourneyBoardBlockEntity board = build(helper);
        ServerPlayer player = player(helper, "test-tourney-aim");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(io.github.sirschrolli.kingdomsatwar.registry.Knights.KNIGHT_LANCE.get()));
        Coins.give(player, 30);
        Lists lists = Lists.find(level, helper.absolutePos(BOARD));
        Vec3 at = lists.at(lists.stand(0), -Lists.LANE);
        player.teleportTo(level, at.x, at.y, at.z, Set.of(), lists.yaw(1), 0.0f, true);
        FarmHorse horse = ModEntities.FARM_HORSE.get().create(level, EntitySpawnReason.COMMAND);
        horse.snapTo(at.x, at.y, at.z, lists.yaw(1), 0.0f);
        horse.setTamed(true);
        horse.setNoAi(true);
        horse.setItemSlot(EquipmentSlot.SADDLE, new ItemStack(Items.SADDLE));
        level.addFreshEntity(horse);
        player.startRiding(horse, true, true);
        helper.assertTrue(Tournament.join(level, player, board).success(), "Melden fehlgeschlagen");
        Tourney tourney = board.tourney();
        java.util.ArrayDeque<Vec3> seen = new java.util.ArrayDeque<>();
        int[] most = {0, 0};
        helper.onEachTick(() -> {
            most[0] = Math.max(most[0], player.getTicksUsingItem());
            if (tourney.phase() == Tourney.Phase.CHARGE) {
                most[1]++;
            }
            if (tourney.phase() == Tourney.Phase.COUNTDOWN && !player.isUsingItem()) {
                player.startUsingItem(InteractionHand.MAIN_HAND);   // früh eingelegt: bis zum Ansturm ist die Lanze bereit
            }
            if (tourney.phase() == Tourney.Phase.COUNTDOWN || tourney.phase() == Tourney.Phase.CHARGE) {
                player.doTick();   // die Probespieler laufen nicht von selbst (so zählt auch die Zeit mit eingelegter Lanze)
            }
            if (tourney.phase() != Tourney.Phase.CHARGE || tourney.knight() == null
                    || !(level.getEntity(tourney.knight()) instanceof TourneyKnightEntity knight)) {
                return;
            }
            seen.addFirst(knight.getEyePosition());
            if (seen.size() > 4) {
                seen.removeLast();
            }
            player.setKnownMovement(new Vec3(0.5, 0.0, 0.0));   // 10 Blöcke je Sekunde nach Osten
            if (seen.size() == 4) {
                // das Bild ist drei Ticks alt
                Vec3 look = seen.getLast().add(0.0, 0.05, 0.0).subtract(player.getEyePosition());
                float yaw = Lists.yaw(look.x, look.z);
                float pitch = (float) (-Math.atan2(look.y, look.horizontalDistance()) * 180.0 / Math.PI);
                player.setYRot(yaw);
                player.setXRot(pitch);
                player.setYHeadRot(yaw);
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(tourney.phase() == Tourney.Phase.CHARGE || tourney.phase() == Tourney.Phase.TURN
                    || tourney.phase() == Tourney.Phase.RESULT || tourney.phase() == Tourney.Phase.READY, "Noch kein Ansturm: " + tourney.phase());
            helper.assertTrue(tourney.passPlayer() == 3 || tourney.scorePlayer() == 3,
                    "Gezielt auf das Bild zählt nicht drei: " + tourney.passPlayer() + " / " + tourney.scorePlayer() + " (eingelegt "
                            + most[0] + " Ticks, Ansturm " + most[1] + " Ticks, " + player.isUsingItem() + ")");
            horse.discard();
            cleanup(helper, player);
        });
    }

    // =====================================================================================
    // Der Turniersieg
    // =====================================================================================

    /**
     * Drei gewonnene Tjoste: Nach jeder kommt der nächste Ritter, nach der dritten gibt es das Preisgeld (ein Gold), einen Turniersieg
     * in der Rangliste und die Fortschritte; wer im Finale verliert, bekommt das Startgeld zurück.
     */
    private static void champion(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TourneyBoardBlockEntity board = build(helper);
        ServerPlayer player = player(helper, "test-tourney-champion");
        Coins.give(player, Tournament.FEE);
        Vec3 at = helper.absoluteVec(new Vec3(FROM - 2.0, Y, ACROSS - 1.6));
        player.teleportTo(level, at.x, at.y, at.z, Set.of(), -90.0f, 0.0f, true);
        helper.assertTrue(Tournament.join(level, player, board).success(), "Melden fehlgeschlagen");
        helper.assertTrue(Coins.total(player) == 0, "Startgeld nicht bezahlt");
        Ranking ranking = Ranking.of(level.getServer());
        Ranking.Entry me = ranking.get(player.getUUID().toString());
        int start = me.rating();
        Tournament.decideForTests(level, board, true);
        helper.assertTrue(board.tourney() != null && board.tourney().round() == 1 && board.tourney().phase() == Tourney.Phase.ENTER,
                "Keine zweite Runde");
        Tournament.decideForTests(level, board, true);
        helper.assertTrue(board.tourney() != null && board.tourney().round() == 2, "Kein Finale");
        Tournament.decideForTests(level, board, true);
        helper.assertTrue(board.tourney() == null, "Das Turnier ist nicht aus");
        helper.assertTrue(Coins.total(player) == Tournament.PRIZE, "Kein Preisgeld: " + Coins.total(player));
        helper.assertTrue(me.titles() == 1 && me.wins() == 3 && me.rating() > start, "Kein Turniersieg in der Rangliste");
        helper.assertTrue(done(helper, player, "kingdoms/joust") && done(helper, player, "kingdoms/tourney"), "Fortschritte fehlen");
        // im Finale verloren: das Startgeld zurück
        ranking.forgetDay(player.getUUID());
        Coins.give(player, Tournament.FEE - Coins.total(player) + Tournament.FEE);
        int purse = Coins.total(player);
        helper.assertTrue(Tournament.join(level, player, board).success(), "Zweites Turnier nicht gemeldet");
        Tournament.roundForTests(board, 2);
        Tournament.decideForTests(level, board, false);
        helper.assertTrue(board.tourney() == null && Coins.total(player) == purse - Tournament.FEE + Tournament.RUNNER_UP,
                "Das Startgeld kommt nicht zurück: " + Coins.total(player));
        cleanup(helper, player);
        helper.succeed();
    }

    private static boolean done(GameTestHelper helper, ServerPlayer player, String path) {
        var holder = helper.getLevel().getServer().getAdvancements().get(KingdomsAtWar.id(path));
        return holder != null && player.getAdvancements().getOrStartProgress(holder).isDone();
    }
}
