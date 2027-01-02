package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.economy.Reputation;
import io.github.sirschrolli.kingdomsatwar.entity.villager.GuildHerald;
import io.github.sirschrolli.kingdomsatwar.hero.HeroLevel;
import io.github.sirschrolli.kingdomsatwar.quest.Quest;
import io.github.sirschrolli.kingdomsatwar.quest.QuestLog;
import io.github.sirschrolli.kingdomsatwar.quest.QuestTarget;
import io.github.sirschrolli.kingdomsatwar.quest.QuestTemplate;
import io.github.sirschrolli.kingdomsatwar.quest.Quests;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Tests der Aufträge (2.0): die Angebote (drei verschiedene, Stufen nach Heldenstufe, neue erst am nächsten Tag), annehmen
 * (höchstens drei), aufgeben, abgeben beim Bringen (die Waren werden genommen, die Belohnung kommt) und bei der Jagd (nur
 * passende Wesen zählen), Speichern und Verschicken, und der Gildenherold selbst (unverwundbar, bleibt, hat Namen und Zuhause).
 */
final class QuestGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");
    private static final List<DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>>> TESTS = new ArrayList<>();

    static {
        TESTS.add(ModGameTests.TEST_FUNCTIONS.register("quest_offers", () -> QuestGameTests::offers));
        TESTS.add(ModGameTests.TEST_FUNCTIONS.register("quest_accept", () -> QuestGameTests::accept));
        TESTS.add(ModGameTests.TEST_FUNCTIONS.register("quest_collect", () -> QuestGameTests::collect));
        TESTS.add(ModGameTests.TEST_FUNCTIONS.register("quest_hunt", () -> QuestGameTests::hunt));
        TESTS.add(ModGameTests.TEST_FUNCTIONS.register("quest_codec", () -> QuestGameTests::codec));
        TESTS.add(ModGameTests.TEST_FUNCTIONS.register("quest_herald", () -> QuestGameTests::herald));
    }

    private QuestGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : TESTS) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 200, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    /** Ein Spieler für den Test – am Ende wieder abmelden. */
    private static ServerPlayer player(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        player.connection.markClientLoaded();
        BlockPos at = helper.absolutePos(new BlockPos(2, 2, 2));
        player.setPos(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
        return player;
    }

    private static void done(GameTestHelper helper, ServerPlayer player) {
        helper.getLevel().getServer().getPlayerList().remove(player);
    }

    private static void level(ServerPlayer player, int level) {
        HeroLevel.set(player, new HeroLevel.Hero(HeroLevel.total(level), List.of(), 0));
    }

    /** Ein Auftrag nach Vorlage mit fester Menge (ohne Würfeln). */
    private static Quest quest(QuestTemplate template, int amount) {
        return new Quest(template.id(), amount, 0, 45, 150, 4, ItemStack.EMPTY);
    }

    private static void offers(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        RandomSource random = RandomSource.create(7L);
        // ein Anfänger bekommt drei verschiedene Aufträge der ersten Stufe
        for (int round = 0; round < 20; round++) {
            List<Quest> offers = Quests.offers(player, QuestLog.EMPTY, random);
            helper.assertValueEqual(offers.size(), Quests.OFFERS, "Anzahl der Angebote");
            Set<String> ids = new HashSet<>();
            for (Quest quest : offers) {
                QuestTemplate template = quest.kind();
                helper.assertTrue(template != null, "Unbekannte Vorlage " + quest.template());
                helper.assertValueEqual(template.tier(), 1, "Stufe eines Anfänger-Angebots");
                helper.assertTrue(quest.amount() >= template.min() && quest.amount() <= template.max(), "Menge außerhalb der Grenzen");
                helper.assertTrue(quest.coins() > 0 && quest.coins() % 9 == 0, "Belohnung nicht in ganzen Silbermünzen: " + quest.coins());
                helper.assertTrue(quest.experience() > 0, "Keine Heldenerfahrung");
                ids.add(quest.template());
            }
            helper.assertValueEqual(ids.size(), offers.size(), "Doppelte Angebote");
        }
        // ab Stufe 30 kommt die zweite, ab 80 die dritte Stufe dazu (bis 3.7: 15 und 40)
        level(player, QuestTemplate.TIER_2_LEVEL);
        List<Integer> tiers = Quests.offers(player, QuestLog.EMPTY, random).stream().map(q -> q.kind().tier()).sorted().toList();
        helper.assertValueEqual(tiers, List.of(1, 2, 2), "Stufen ab Heldenstufe " + QuestTemplate.TIER_2_LEVEL);
        level(player, QuestTemplate.TIER_3_LEVEL);
        tiers = Quests.offers(player, QuestLog.EMPTY, random).stream().map(q -> q.kind().tier()).sorted().toList();
        helper.assertValueEqual(tiers, List.of(2, 3, 3), "Stufen ab Heldenstufe " + QuestTemplate.TIER_3_LEVEL);
        // was man schon angenommen hat, wird nicht noch einmal angeboten
        QuestLog log = new QuestLog(List.of(), List.of(quest(QuestTemplate.HARVEST, 32)), 0L, 0);
        level(player, 1);
        for (int round = 0; round < 20; round++) {
            for (Quest quest : Quests.offers(player, log, random)) {
                helper.assertTrue(!quest.template().equals(QuestTemplate.HARVEST.id()), "Ein laufender Auftrag wurde wieder angeboten");
            }
        }
        // die Angebote gelten einen Tag: zweimal hintereinander dieselben
        player.setData(ModAttachments.QUEST_LOG, QuestLog.EMPTY.withOffered(List.of(), -1L));
        QuestLog first = Quests.refresh(player);
        QuestLog second = Quests.refresh(player);
        helper.assertValueEqual(second.offered(), first.offered(), "Angebote am selben Tag gewechselt");
        helper.assertValueEqual(first.day(), Quests.day(helper.getLevel()), "Tag der Angebote");
        done(helper, player);
        helper.succeed();
    }

    private static void accept(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        List<Quest> offers = List.of(quest(QuestTemplate.HARVEST, 32), quest(QuestTemplate.COAL, 24), quest(QuestTemplate.BREAD, 12));
        player.setData(ModAttachments.QUEST_LOG, new QuestLog(offers, List.of(quest(QuestTemplate.IRON, 10), quest(QuestTemplate.SALT, 12)),
                Quests.day(helper.getLevel()), 0));
        helper.assertTrue(!Quests.accept(player, 5), "Ein Angebot außerhalb der Liste angenommen");
        helper.assertTrue(Quests.accept(player, 1), "Angebot nicht angenommen");
        QuestLog log = Quests.of(player);
        helper.assertValueEqual(log.active().size(), 3, "Aufträge nach dem Annehmen");
        helper.assertValueEqual(log.active().get(2).template(), QuestTemplate.COAL.id(), "Angenommener Auftrag");
        helper.assertValueEqual(log.offered().size(), 2, "Das Angebot ist noch auf der Tafel");
        // mehr als drei gehen nicht
        helper.assertTrue(!Quests.accept(player, 0), "Vierter Auftrag angenommen");
        helper.assertValueEqual(Quests.of(player).active().size(), Quests.MAX_ACTIVE, "Mehr als drei Aufträge");
        // aufgeben: der Auftrag ist weg, ohne Strafe und ohne dass er als erfüllt zählt
        helper.assertTrue(Quests.abandon(player, 0), "Aufgeben ging nicht");
        log = Quests.of(player);
        helper.assertValueEqual(log.active().size(), 2, "Aufträge nach dem Aufgeben");
        helper.assertValueEqual(log.done(), 0, "Aufgeben zählte als erfüllt");
        helper.assertTrue(Quests.accept(player, 0), "Nach dem Aufgeben ist wieder Platz");
        done(helper, player);
        helper.succeed();
    }

    private static void collect(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        Quest harvest = new Quest(QuestTemplate.HARVEST.id(), 40, 0, 45, 150, 4, ItemStack.EMPTY);
        Quest timber = new Quest(QuestTemplate.TIMBER.id(), 20, 0, 36, 120, 4, ItemStack.EMPTY);
        player.setData(ModAttachments.QUEST_LOG, new QuestLog(List.of(), List.of(harvest, timber), Quests.day(helper.getLevel()), 0));
        // zu wenig Weizen: nichts passiert
        player.getInventory().add(new ItemStack(Items.WHEAT, 30));
        helper.assertTrue(!Quests.turnIn(player, 0), "Abgegeben mit zu wenig Weizen");
        helper.assertValueEqual(Quests.count(player, QuestTemplate.HARVEST), 30, "Gezählter Weizen");
        // genug (auf zwei Stapel verteilt): der Weizen wird genommen, der Rest bleibt
        player.getInventory().add(new ItemStack(Items.WHEAT, 15));
        int coins = Coins.total(player);
        int experience = HeroLevel.of(player).experience();
        int fame = Reputation.points(player);
        helper.assertTrue(Quests.turnIn(player, 0), "Abgeben ging nicht");
        helper.assertValueEqual(Quests.count(player, QuestTemplate.HARVEST), 5, "Weizen nach dem Abgeben");
        helper.assertValueEqual(Coins.total(player) - coins, 45, "Münzen der Belohnung");
        helper.assertValueEqual(HeroLevel.of(player).experience() - experience, 150, "Heldenerfahrung der Belohnung");
        helper.assertValueEqual(Reputation.points(player) - fame, 4, "Ansehen der Belohnung");
        QuestLog log = Quests.of(player);
        helper.assertValueEqual(log.done(), 1, "Erfüllte Aufträge");
        helper.assertValueEqual(log.active().size(), 1, "Der Auftrag ist noch offen");
        // Gruppen: beliebige Stämme zählen zusammen
        player.getInventory().add(new ItemStack(Items.OAK_LOG, 12));
        player.getInventory().add(new ItemStack(Items.BIRCH_LOG, 8));
        helper.assertValueEqual(Quests.count(player, QuestTemplate.TIMBER), 20, "Stämme verschiedener Hölzer");
        helper.assertTrue(Quests.turnIn(player, 0), "Stämme nicht abgegeben");
        helper.assertValueEqual(Quests.count(player, QuestTemplate.TIMBER), 0, "Stämme nach dem Abgeben");
        helper.assertValueEqual(Quests.of(player).done(), 2, "Erfüllte Aufträge");
        done(helper, player);
        helper.succeed();
    }

    private static void hunt(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        Quest watch = quest(QuestTemplate.NIGHT_WATCH, 2);
        Quest dead = quest(QuestTemplate.REST_FOR_THE_DEAD, 1);
        Quest fire = quest(QuestTemplate.TRIAL_BY_FIRE, 1);
        player.setData(ModAttachments.QUEST_LOG, new QuestLog(List.of(), List.of(watch, dead, fire), Quests.day(helper.getLevel()), 0));
        Zombie zombie = helper.spawn(EntityTypes.ZOMBIE, new BlockPos(4, 2, 4));
        LivingEntity cow = helper.spawn(EntityTypes.COW, new BlockPos(6, 2, 4));
        helper.assertTrue(QuestTarget.OVERWORLD.matches(zombie), "Ein Zombie ist kein Monster der Oberwelt");
        helper.assertTrue(QuestTarget.UNDEAD.matches(zombie), "Ein Zombie ist kein Untoter");
        helper.assertTrue(!QuestTarget.NETHER.matches(zombie), "Ein Zombie der Oberwelt zählt für den Nether");
        helper.assertTrue(!QuestTarget.OVERWORLD.matches(cow), "Eine Kuh zählt als Monster");
        Quests.hunted(player, cow);
        helper.assertValueEqual(Quests.of(player).active().get(0).progress(), 0, "Eine Kuh hat gezählt");
        // noch nicht genug: Abgeben geht nicht
        Quests.hunted(player, zombie);
        List<Quest> active = Quests.of(player).active();
        helper.assertValueEqual(active.get(0).progress(), 1, "Nachtwache nach einem Zombie");
        helper.assertValueEqual(active.get(1).progress(), 1, "Untote nach einem Zombie");
        helper.assertValueEqual(active.get(2).progress(), 0, "Feuerprobe nach einem Zombie der Oberwelt");
        helper.assertTrue(!Quests.turnIn(player, 0), "Nachtwache vor dem Ende abgegeben");
        Quests.hunted(player, zombie);
        Quests.hunted(player, zombie);
        active = Quests.of(player).active();
        helper.assertValueEqual(active.get(0).progress(), 2, "Mehr gezählt als verlangt");
        helper.assertTrue(active.get(0).hunted(), "Nachtwache nicht erfüllt");
        int experience = HeroLevel.of(player).experience();
        helper.assertTrue(Quests.turnIn(player, 0), "Nachtwache nicht abgegeben");
        helper.assertValueEqual(HeroLevel.of(player).experience() - experience, 150, "Heldenerfahrung der Jagd");
        helper.assertValueEqual(Quests.of(player).active().size(), 2, "Aufträge nach der Abgabe");
        zombie.discard();
        cow.discard();
        done(helper, player);
        helper.succeed();
    }

    private static void codec(GameTestHelper helper) {
        Quest bonus = new Quest(QuestTemplate.BOUNTY.id(), 1, 1, 270, 1400, 16, new ItemStack(Items.DIAMOND, 2));
        QuestLog log = new QuestLog(List.of(quest(QuestTemplate.COAL, 30)), List.of(bonus, quest(QuestTemplate.SALT, 14)), 42L, 7);
        Tag tag = QuestLog.CODEC.encodeStart(helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE), log).getOrThrow();
        QuestLog back = QuestLog.CODEC.parse(helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE), tag).getOrThrow();
        helper.assertValueEqual(back.day(), 42L, "Tag nach dem Speichern");
        helper.assertValueEqual(back.done(), 7, "Erfüllte nach dem Speichern");
        helper.assertValueEqual(back.offered().size(), 1, "Angebote nach dem Speichern");
        helper.assertValueEqual(back.active().size(), 2, "Aufträge nach dem Speichern");
        helper.assertTrue(ItemStack.matches(back.active().get(0).bonus(), bonus.bonus()), "Bonus nach dem Speichern");
        helper.assertValueEqual(back.active().get(0).progress(), 1, "Fortschritt nach dem Speichern");
        // verschicken
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), helper.getLevel().registryAccess(),
                net.neoforged.neoforge.network.connection.ConnectionType.NEOFORGE);
        Quest.LIST_STREAM_CODEC.encode(buf, log.active());
        List<Quest> sent = Quest.LIST_STREAM_CODEC.decode(buf);
        helper.assertValueEqual(sent.size(), 2, "Verschickte Aufträge");
        helper.assertValueEqual(sent.get(1).amount(), 14, "Menge nach dem Verschicken");
        helper.assertTrue(ItemStack.matches(sent.get(0).bonus(), bonus.bonus()), "Bonus nach dem Verschicken");
        // jeder Auftrag hat einen Titel und (bei der Jagd) ein Ziel
        for (QuestTemplate template : QuestTemplate.values()) {
            helper.assertTrue(QuestTemplate.byId(template.id()) == template, "Vorlage nicht wiederzufinden: " + template.id());
            helper.assertTrue(!template.icon().isEmpty(), "Ohne Bild: " + template.id());
            helper.assertTrue(template.min() >= 1 && template.max() >= template.min(), "Mengen falsch: " + template.id());
        }
        helper.succeed();
    }

    private static void herald(GameTestHelper helper) {
        GuildHerald herald = ModEntities.GUILD_HERALD.get().create(helper.getLevel(), EntitySpawnReason.SPAWN_ITEM_USE);
        helper.assertTrue(herald != null, "Kein Gildenherold");
        BlockPos at = helper.absolutePos(new BlockPos(3, 2, 3));
        herald.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0.0f, 0.0f);
        herald.finalizeSpawn(helper.getLevel(), helper.getLevel().getCurrentDifficultyAt(at), EntitySpawnReason.SPAWN_ITEM_USE, null);
        helper.getLevel().addFreshEntity(herald);
        helper.assertTrue(herald.hasCustomName(), "Der Herold hat keinen Namen");
        helper.assertTrue(herald.isPersistenceRequired(), "Der Herold verschwindet");
        ServerPlayer player = player(helper);
        float health = herald.getHealth();
        herald.hurtServer(helper.getLevel(), helper.getLevel().damageSources().playerAttack(player), 10.0f);
        helper.assertValueEqual(herald.getHealth(), health, "Der Herold nahm Schaden");
        // gespeichert und wieder geladen: Name, Gesicht und Zuhause bleiben
        herald.setup(GuildHerald.VARIANTS - 1, "Adelheid", at);
        net.minecraft.world.level.storage.TagValueOutput out = net.minecraft.world.level.storage.TagValueOutput.createWithContext(
                net.minecraft.util.ProblemReporter.DISCARDING, helper.getLevel().registryAccess());
        herald.saveWithoutId(out);
        GuildHerald copy = ModEntities.GUILD_HERALD.get().create(helper.getLevel(), EntitySpawnReason.LOAD);
        copy.load(net.minecraft.world.level.storage.TagValueInput.create(net.minecraft.util.ProblemReporter.DISCARDING,
                helper.getLevel().registryAccess(), out.buildResult()));
        helper.assertTrue(copy.isFeminine(), "Das Gesicht ging verloren");
        helper.assertTrue(copy.title().getString().contains("Adelheid"), "Der Name ging verloren: " + copy.title().getString());
        helper.assertValueEqual(copy.getHomePosition(), at, "Das Zuhause ging verloren");
        herald.discard();
        done(helper, player);
        helper.succeed();
    }
}
