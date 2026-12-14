package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.block.WagonWheelBlock;
import io.github.sirschrolli.kingdomsatwar.bounty.BanditCaptain;
import io.github.sirschrolli.kingdomsatwar.bounty.Bounties;
import io.github.sirschrolli.kingdomsatwar.bounty.Gang;
import io.github.sirschrolli.kingdomsatwar.bounty.Gangs;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.hero.HeroLevel;
import io.github.sirschrolli.kingdomsatwar.quest.AmbushSite;
import io.github.sirschrolli.kingdomsatwar.quest.ChainLog;
import io.github.sirschrolli.kingdomsatwar.quest.QuestChain;
import io.github.sirschrolli.kingdomsatwar.quest.QuestChains;
import io.github.sirschrolli.kingdomsatwar.quest.QuestSites;
import io.github.sirschrolli.kingdomsatwar.registry.Adventures;
import io.github.sirschrolli.kingdomsatwar.registry.Bounty;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import java.util.List;
import java.util.Optional;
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
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Tests zu den Questreihen (3.1.0): die Karawane von der Spur über die Bande bis zur Schatulle (mit dem Lohn), der Hauptmann einer
 * Bande aus einer Reihe (er trägt die Schatulle statt des Siegelrings), die Unruhe der Toten (erst ab Heldenstufe 30; Jagd,
 * Gruftkönig, Bericht), Aufgeben und „schon eine andere Reihe“, und die Spur selbst (wie sie aussieht, und dass sie entsteht, wenn
 * jemand in die Nähe kommt).
 */
final class ChainGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CARAVAN =
            ModGameTests.TEST_FUNCTIONS.register("chain_caravan", () -> ChainGameTests::caravan);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CAPTAIN =
            ModGameTests.TEST_FUNCTIONS.register("chain_captain", () -> ChainGameTests::captain);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CRYPT =
            ModGameTests.TEST_FUNCTIONS.register("chain_crypt", () -> ChainGameTests::crypt);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ABANDON =
            ModGameTests.TEST_FUNCTIONS.register("chain_abandon", () -> ChainGameTests::abandon);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SITE =
            ModGameTests.TEST_FUNCTIONS.register("chain_site", () -> ChainGameTests::site);

    private ChainGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event) {
        Holder<TestEnvironmentDefinition<?>> plain = event.registerEnvironment(KingdomsAtWar.id("chain"));
        add(event, plain, CARAVAN, 300);
        add(event, plain, CAPTAIN, 100);
        add(event, plain, CRYPT, 400);
        add(event, plain, ABANDON, 300);
        add(event, plain, SITE, 200);
    }

    private static void add(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment,
            DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> test, int maxTicks) {
        event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                new TestData<>(environment, Level.OVERWORLD, ARENA, maxTicks, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    private static void floor(GameTestHelper helper) {
        for (int x = 0; x < 9; x++) {
            for (int z = 0; z < 9; z++) {
                helper.setBlock(x, 0, z, Blocks.GRASS_BLOCK);
                for (int y = 1; y < 6; y++) {
                    helper.setBlock(x, y, z, Blocks.AIR);
                }
            }
        }
    }

    /** Ein Spieler in der Mitte, ohne Reihen und mit der Heldenstufe {@code level}. */
    private static ServerPlayer player(GameTestHelper helper, int level) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.connection.markClientLoaded();
        player.getAbilities().invulnerable = true;
        player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        player.getInventory().clearContent();
        Vec3 at = helper.absoluteVec(new Vec3(4.5, 1, 4.5));
        player.snapTo(at.x, at.y, at.z, 0.0f, 0.0f);
        player.setData(ModAttachments.QUEST_CHAINS, ChainLog.EMPTY);
        HeroLevel.set(player, new HeroLevel.Hero(HeroLevel.total(level), List.of(), 0));
        return player;
    }

    private static void leave(ServerPlayer player) {
        player.setData(ModAttachments.QUEST_CHAINS, ChainLog.EMPTY);
        player.discard();
    }

    // =====================================================================================
    // Die verschwundene Karawane
    // =====================================================================================

    /**
     * Die ganze Reihe: Beginnen (die Spur liegt 300 bis 500 Blöcke weit und muss erst entstehen), an der Spur (dann wartet eine Bande
     * ein Stück weiter), die Bande gesprengt (dann die Schatulle zurück), Abgeben ohne Schatulle geht nicht, mit ihr ist die Reihe
     * geschafft – Lohn der Kapitel und der Reihe, kein zweites Mal.
     */
    private static void caravan(GameTestHelper helper) {
        floor(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer player = player(helper, 1);
        Vec3 home = player.position();
        int coins = Coins.total(player);
        helper.assertTrue(QuestChains.start(player, QuestChain.CARAVAN), "Die Reihe beginnt nicht");
        ChainLog log = QuestChains.of(player);
        helper.assertTrue(log.chain() == QuestChain.CARAVAN && log.chapter() == 0 && log.target().isPresent(), "Kein erstes Kapitel: " + log);
        BlockPos trail = log.target().get();
        double far = Math.sqrt(trail.distSqr(player.blockPosition()));
        helper.assertTrue(far > 250 && far < 560, "Die Spur liegt " + (int) far + " Blöcke weit");
        QuestSites sites = QuestSites.of(level);
        helper.assertTrue(sites.waiting(trail), "Die Spur ist nicht vorgemerkt");
        // fern der Spur geschieht nichts
        QuestChains.check(player);
        helper.assertValueEqual(QuestChains.of(player).chapter(), 0, "Kapitel ohne die Spur");
        // die Spur ist entstanden (wie sie aussieht, prüft chain_site) – er steht davor
        sites.pending().stream().filter(site -> site.pos().equals(trail)).forEach(sites::remove);
        sites.save(level);
        player.setPos(trail.getX() + 3.5, trail.getY(), trail.getZ() + 0.5);
        QuestChains.check(player);
        log = QuestChains.of(player);
        helper.assertTrue(log.chapter() == 1 && log.gang() > 0 && log.target().isPresent(), "Kein Kapitel mit der Bande: " + log);
        Gangs gangs = Gangs.of(level.getServer());
        Gang gang = gangs.get(log.gang());
        helper.assertTrue(gang != null && gang.state() == Gang.WAITING && QuestChains.questGang(gang) && gang.camp().equals(log.target().get()),
                "Die Bande wartet nicht: " + gang);
        double gangFar = Math.sqrt(gang.camp().distSqr(trail));
        helper.assertTrue(gangFar > 100 && gangFar < 360, "Das Lager liegt " + (int) gangFar + " Blöcke von der Spur");
        player.setPos(home.x, home.y, home.z);
        // der Hauptmann ist gefallen (dass er die Schatulle trägt, prüft chain_captain)
        gangs.put(gang.withState(Gang.BROKEN));
        gangs.save(level.getServer());
        QuestChains.check(player);
        log = QuestChains.of(player);
        helper.assertTrue(log.chapter() == 2 && QuestChain.CARAVAN.chapter(2).atHerald(), "Kein Kapitel zum Abgeben: " + log);
        helper.assertValueEqual(gangs.get(gang.id()).state(), Gang.CLOSED, "Bande nach dem Kapitel");
        // abgeben: ohne Schatulle nicht, mit ihr ist die Reihe geschafft
        helper.assertFalse(QuestChains.turnIn(player), "Abgeben ohne Schatulle");
        player.getInventory().add(new ItemStack(Adventures.CARAVAN_CASKET.get()));
        helper.assertTrue(QuestChains.turnIn(player), "Die Schatulle wird nicht genommen");
        log = QuestChains.of(player);
        helper.assertTrue(log.active().isEmpty() && log.finished(QuestChain.CARAVAN), "Die Reihe ist nicht geschafft: " + log);
        helper.assertFalse(player.getInventory().contains(new ItemStack(Adventures.CARAVAN_CASKET.get())), "Die Schatulle bleibt beim Spieler");
        helper.assertValueEqual(Coins.total(player) - coins, 9 + 18 + 54, "Lohn in Bronze");
        helper.assertTrue(QuestChains.state(log, 1, QuestChain.CARAVAN) == QuestChains.State.DONE, "Nicht abgeschlossen");
        helper.assertFalse(QuestChains.start(player, QuestChain.CARAVAN), "Die Reihe beginnt ein zweites Mal");
        leave(player);
        helper.succeed();
    }

    /** Der Hauptmann einer Bande aus einer Reihe: Er fällt, und bei ihm liegt die Schatulle – kein Siegelring. */
    private static void captain(GameTestHelper helper) {
        floor(helper);
        ServerLevel level = helper.getLevel();
        BlockPos center = helper.absolutePos(new BlockPos(4, 1, 4));
        Gangs gangs = Gangs.of(level.getServer());
        Gang gang = new Gang(gangs.nextId(), "Ulf", 0, 1, center, 0, 0, Bounties.day(level), Gang.WAITING, Optional.empty(),
                Optional.of(QuestChains.GANG_KEY + "test:caravan"), Optional.empty());
        gangs.put(gang);
        gangs.save(level.getServer());
        Bounties.materialize(level, gang);
        Gang camped = gangs.get(gang.id());
        if (camped == null || camped.captain().isEmpty() || !(level.getEntity(camped.captain().get()) instanceof BanditCaptain captain)) {
            throw helper.assertionException("Kein Hauptmann im Lager");
        }
        ServerPlayer player = player(helper, 1);
        Vec3 at = captain.position();
        captain.hurtServer(level, level.damageSources().playerAttack(player), 10000.0f);
        helper.runAfterDelay(3, () -> {
            helper.assertTrue(captain.isDeadOrDying(), "Der Hauptmann lebt noch");
            AABB around = new AABB(at, at).inflate(4);
            List<ItemEntity> caskets = level.getEntitiesOfClass(ItemEntity.class, around, item -> item.getItem().is(Adventures.CARAVAN_CASKET.get()));
            List<ItemEntity> rings = level.getEntitiesOfClass(ItemEntity.class, around, item -> item.getItem().is(Bounty.CAPTAIN_RING.get()));
            helper.assertTrue(caskets.size() == 1 && rings.isEmpty(), "Schatullen " + caskets.size() + ", Ringe " + rings.size());
            helper.assertValueEqual(gangs.get(gang.id()).state(), Gang.BROKEN, "Bande nach dem Sieg");
            gangs.put(gangs.get(gang.id()).withState(Gang.CLOSED));
            gangs.save(level.getServer());
            leave(player);
            helper.succeed();
        });
    }

    // =====================================================================================
    // Die Unruhe der Toten
    // =====================================================================================

    /**
     * Erst ab Heldenstufe 30 (bis 3.7: 15). Totenwache: 15 Untote (ein Skelett, das man nicht selbst erlegt, zählt nicht); der Gruftkönig – fällt
     * ein anderer Gegner, zählt es nicht; dann der Bericht. Der Lohn der Kapitel und der Reihe.
     */
    private static void crypt(GameTestHelper helper) {
        floor(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer player = player(helper, 1);
        helper.assertTrue(QuestChains.state(QuestChains.of(player), 1, QuestChain.CRYPT) == QuestChains.State.LOCKED, "Nicht gesperrt");
        helper.assertFalse(QuestChains.start(player, QuestChain.CRYPT), "Beginnt ohne die Heldenstufe");
        HeroLevel.set(player, new HeroLevel.Hero(HeroLevel.total(QuestChain.CRYPT.level()), List.of(), 0));
        int coins = Coins.total(player);
        helper.assertTrue(QuestChains.start(player, QuestChain.CRYPT), "Die Reihe beginnt nicht");
        Vec3 at = helper.absoluteVec(new Vec3(6.5, 1, 6.5));
        // ein Untoter, den ein anderer erlegt: zählt nicht
        Zombie stray = EntityTypes.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
        stray.snapTo(at.x, at.y, at.z, 0.0f, 0.0f);
        level.addFreshEntity(stray);
        stray.hurtServer(level, level.damageSources().generic(), 1000.0f);
        helper.assertValueEqual(QuestChains.of(player).progress(), 0, "Fremder Untoter");
        for (int i = 0; i < 15; i++) {
            Zombie zombie = EntityTypes.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
            zombie.snapTo(at.x, at.y, at.z, 0.0f, 0.0f);
            level.addFreshEntity(zombie);
            zombie.hurtServer(level, level.damageSources().playerAttack(player), 1000.0f);
            if (i == 13) {
                helper.assertTrue(QuestChains.of(player).chapter() == 0 && QuestChains.of(player).progress() == 14,
                        "Totenwache nach 14: " + QuestChains.of(player));
            }
        }
        ChainLog log = QuestChains.of(player);
        helper.assertTrue(log.chapter() == 1 && log.progress() == 0, "Kein Kapitel mit dem Gruftkönig: " + log);
        // ein anderer Gegner fällt: zählt nicht
        Zombie other = EntityTypes.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
        other.snapTo(at.x, at.y, at.z, 0.0f, 0.0f);
        level.addFreshEntity(other);
        other.hurtServer(level, level.damageSources().playerAttack(player), 1000.0f);
        helper.assertValueEqual(QuestChains.of(player).chapter(), 1, "Kapitel nach einem fremden Gegner");
        // der Gruftkönig fällt (in der Nähe)
        var king = ModEntities.CRYPT_KING.get().create(level, EntitySpawnReason.COMMAND);
        king.snapTo(at.x, at.y, at.z, 0.0f, 0.0f);
        level.addFreshEntity(king);
        king.kill(level);
        log = QuestChains.of(player);
        helper.assertTrue(log.chapter() == 2 && QuestChain.CRYPT.chapter(2).kind() == QuestChain.Kind.REPORT, "Kein Bericht: " + log);
        helper.assertTrue(QuestChains.turnIn(player), "Der Bericht wird nicht angenommen");
        log = QuestChains.of(player);
        helper.assertTrue(log.active().isEmpty() && log.finished(QuestChain.CRYPT), "Die Reihe ist nicht geschafft: " + log);
        helper.assertValueEqual(Coins.total(player) - coins, 18 + 27 + 81, "Lohn in Bronze");
        leave(player);
        helper.succeed();
    }

    // =====================================================================================
    // Aufgeben, eine andere Reihe
    // =====================================================================================

    /** Aufgeben (danach kann sie neu beginnen); solange eine Reihe läuft, beginnt keine andere. Am Herold nur, was dort hingehört. */
    private static void abandon(GameTestHelper helper) {
        floor(helper);
        int level = QuestChain.CRYPT.level();
        ServerPlayer player = player(helper, level);
        helper.assertTrue(QuestChains.start(player, QuestChain.CARAVAN), "Die Reihe beginnt nicht");
        helper.assertTrue(QuestChains.state(QuestChains.of(player), level, QuestChain.CRYPT) == QuestChains.State.BUSY, "Nicht beschäftigt");
        helper.assertFalse(QuestChains.start(player, QuestChain.CRYPT), "Eine zweite Reihe beginnt");
        helper.assertFalse(QuestChains.turnIn(player), "Die Spur wird am Herold abgegeben");
        helper.assertTrue(QuestChains.abandon(player), "Aufgeben geht nicht");
        ChainLog log = QuestChains.of(player);
        helper.assertTrue(log.active().isEmpty() && !log.finished(QuestChain.CARAVAN), "Nach dem Aufgeben: " + log);
        helper.assertFalse(QuestChains.abandon(player), "Aufgeben ohne Reihe");
        helper.assertTrue(QuestChains.start(player, QuestChain.CARAVAN), "Die Reihe beginnt nicht neu");
        QuestChains.abandon(player);
        leave(player);
        helper.succeed();
    }

    // =====================================================================================
    // Die Spur
    // =====================================================================================

    /**
     * Die überfallene Karawane: der Wagen auf der Seite (Bretter), drei Wagenräder, die aufgebrochene Kiste mit Brot. Und: eine
     * vorgemerkte Spur entsteht, sobald jemand in die Nähe kommt.
     */
    private static void site(GameTestHelper helper) {
        floor(helper);
        ServerLevel level = helper.getLevel();
        BlockPos center = AmbushSite.build(level, helper.absolutePos(new BlockPos(4, 1, 4)), 7L);
        helper.assertTrue(level.getBlockState(center).is(Blocks.SPRUCE_PLANKS) && level.getBlockState(center.above()).is(Blocks.SPRUCE_PLANKS),
                "Kein Wagen bei " + center);
        int wheels = 0;
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-4, 0, -4), center.offset(4, 2, 4))) {
            if (level.getBlockState(pos).getBlock() instanceof WagonWheelBlock) {
                wheels++;
            }
        }
        helper.assertValueEqual(wheels, 3, "Wagenräder");
        helper.assertTrue(level.getBlockEntity(center.offset(3, 0, -1)) instanceof ChestBlockEntity chest && chest.getItem(3).is(Items.BREAD),
                "Die Kiste ist nicht aufgebrochen");
        // eine vorgemerkte Spur entsteht, sobald jemand in der Nähe ist
        floor(helper);
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-4, 0, -4), center.offset(4, 3, 4))) {
            if (!pos.equals(center.below())) {
                level.setBlock(pos.immutable(), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        floor(helper);
        BlockPos at = helper.absolutePos(new BlockPos(4, 1, 4));
        QuestSites sites = QuestSites.of(level);
        sites.add(new QuestSites.Site(at, 11L));
        sites.save(level);
        ServerPlayer player = player(helper, 1);
        helper.succeedWhen(() -> {
            helper.assertFalse(QuestSites.of(level).waiting(at), "Die Spur entsteht nicht");
            helper.assertBlockPresent(Blocks.SPRUCE_PLANKS, new BlockPos(4, 1, 4));
            leave(player);
        });
    }
}
