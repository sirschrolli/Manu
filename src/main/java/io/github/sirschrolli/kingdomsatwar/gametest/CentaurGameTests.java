package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.entity.creature.centaur.Centaur;
import io.github.sirschrolli.kingdomsatwar.registry.Legends;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Die Zentauren (3.4.6): Wer einen angreift, hat den ganzen Trupp gegen sich. Sie jagen Monster mit dem Bogen und treten zu, wenn eines
 * zu nah kommt. Eine goldene Karotte macht den Schenkenden zum Freund des Trupps – dann verteidigen sie ihn –, bis er selbst einen von
 * ihnen schlägt. Sie leben in den Savannen.
 */
final class CentaurGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BAND =
            ModGameTests.TEST_FUNCTIONS.register("centaur_band", () -> CentaurGameTests::band);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SHOOT =
            ModGameTests.TEST_FUNCTIONS.register("centaur_shoot", () -> CentaurGameTests::shoot);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> KICK =
            ModGameTests.TEST_FUNCTIONS.register("centaur_kick", () -> CentaurGameTests::kick);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FRIEND =
            ModGameTests.TEST_FUNCTIONS.register("centaur_friend", () -> CentaurGameTests::friend);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STEPPE =
            ModGameTests.TEST_FUNCTIONS.register("centaur_steppe", () -> CentaurGameTests::steppe);

    private CentaurGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : List.of(BAND, SHOOT, KICK, FRIEND, STEPPE)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 400, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    private static ServerPlayer player(GameTestHelper helper, String name, Vec3 at) {
        ServerPlayer player = MageGameTests.survivalPlayer(helper, name, new io.netty.channel.embedded.EmbeddedChannel[1], 0);
        player.connection.markClientLoaded();
        player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        player.teleportTo(player.level(), at.x, at.y, at.z, java.util.Set.of(), 0.0f, 0.0f, true);
        player.setHealth(player.getMaxHealth());
        player.getInventory().clearContent();
        player.level().getChunkSource().move(player);
        return player;
    }

    private static void leave(ServerPlayer player) {
        if (player.level().getServer().getPlayerList().getPlayer(player.getUUID()) != null) {
            player.level().getServer().getPlayerList().remove(player);
        }
    }

    private static Centaur centaur(GameTestHelper helper, Vec3 rel) {
        ServerLevel level = helper.getLevel();
        Centaur centaur = Legends.CENTAUR.get().create(level, EntitySpawnReason.SPAWN_ITEM_USE);
        Vec3 at = helper.absoluteVec(rel);
        centaur.snapTo(at.x, at.y, at.z, 0.0f, 0.0f);
        centaur.setYHeadRot(0.0f);
        centaur.setYBodyRot(0.0f);
        centaur.finalizeSpawn(level, level.getCurrentDifficultyAt(BlockPos.containing(at)), EntitySpawnReason.SPAWN_ITEM_USE, null);
        centaur.setPersistenceRequired();
        level.addFreshEntity(centaur);
        return centaur;
    }

    /** Ein Zombie, der stillhält (mit Helm, damit er in der Sonne nicht brennt). */
    private static Zombie zombie(GameTestHelper helper, Vec3 rel) {
        Zombie zombie = helper.spawn(ModEntities.ZOMBIE.get(), rel);
        zombie.setNoAi(true);
        zombie.setPersistenceRequired();
        zombie.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
        return zombie;
    }

    private static boolean done(ServerPlayer player, String path) {
        AdvancementHolder holder = player.level().getServer().getAdvancements().get(KingdomsAtWar.id(path));
        return holder != null && player.getAdvancements().getOrStartProgress(holder).isDone();
    }

    // =====================================================================================
    // Tests
    // =====================================================================================

    /** Wer einen Zentauren angreift, den nimmt der ganze Trupp ins Ziel. */
    private static void band(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Centaur hit = centaur(helper, new Vec3(1.5, 1, 1.5));
        Centaur second = centaur(helper, new Vec3(7.5, 1, 1.5));
        Centaur third = centaur(helper, new Vec3(7.5, 1, 7.5));
        ServerPlayer player = player(helper, "test-centaur-hunter", helper.absoluteVec(new Vec3(4.5, 1, 4.5)));
        helper.assertTrue(hit.isHoldingBow(), "Er trägt keinen Bogen");
        helper.startSequence().thenIdle(2).thenExecute(() -> hit.hurtServer(level, level.damageSources().playerAttack(player), 1.0f))
                .thenWaitUntil(() -> {
                    helper.assertTrue(hit.getTarget() == player, "Der angegriffene Zentaur wehrt sich nicht");
                    helper.assertTrue(second.getTarget() == player && third.getTarget() == player, "Der Trupp hilft nicht");
                }).thenExecute(() -> {
                    leave(player);
                    for (Centaur centaur : List.of(hit, second, third)) {
                        centaur.discard();
                    }
                }).thenSucceed();
    }

    /** Ein Monster in der Nähe: Er nimmt es ins Ziel und trifft es mit seinen Pfeilen. */
    private static void shoot(GameTestHelper helper) {
        Centaur centaur = centaur(helper, new Vec3(1.5, 1, 4.5));
        Zombie zombie = zombie(helper, new Vec3(7.5, 1, 4.5));
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(centaur.getTarget() == zombie, "Er jagt den Zombie nicht"))
                .thenWaitUntil(() -> helper.assertTrue(zombie.getLastHurtByMob() == centaur, "Kein Pfeil trifft den Zombie"))
                .thenExecute(() -> {
                    centaur.discard();
                    zombie.discard();
                }).thenSucceed();
    }

    /** Kommt ein Feind zu nah, bäumt er sich auf und tritt mit den Vorderhufen zu (lange bevor ein Pfeil gespannt ist). */
    private static void kick(GameTestHelper helper) {
        Centaur centaur = centaur(helper, new Vec3(4.5, 1, 2.5));
        Zombie zombie = zombie(helper, new Vec3(4.5, 1, 4.5));
        float full = zombie.getHealth();
        helper.startSequence().thenExecute(() -> centaur.setTarget(zombie)).thenIdle(20).thenExecute(() -> {
            helper.assertTrue(zombie.getHealth() <= full - 4.0f, "Kein Huftritt: " + zombie.getHealth() + " von " + full);
            helper.assertTrue(zombie.getLastHurtByMob() == centaur, "Jemand anderes hat getroffen");
            centaur.discard();
            zombie.discard();
        }).thenSucceed();
    }

    /**
     * Eine goldene Karotte: Der Trupp nimmt den Schenkenden als Freund auf (die Karotte wird verschenkt, der Erfolg kommt). Wird der
     * Freund angegriffen, schießen sie auf den Angreifer; erlegen sie ein Monster, das hinter ihm her war, kommt „Rückendeckung“. Schlägt
     * er selbst einen von ihnen, ist die Freundschaft vorbei – und der Trupp wendet sich gegen ihn.
     */
    private static void friend(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Centaur a = centaur(helper, new Vec3(1.5, 1, 1.5));
        Centaur b = centaur(helper, new Vec3(7.5, 1, 1.5));
        Centaur c = centaur(helper, new Vec3(7.5, 1, 7.5));
        ServerPlayer player = player(helper, "test-centaur-friend", helper.absoluteVec(new Vec3(4.5, 1, 4.5)));
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GOLDEN_CARROT, 2));
        Zombie zombie = zombie(helper, new Vec3(1.5, 1, 7.5));
        helper.startSequence().thenIdle(2).thenExecute(() -> {
            a.interact(player, InteractionHand.MAIN_HAND, a.position());
            for (Centaur centaur : List.of(a, b, c)) {
                helper.assertTrue(centaur.isFriend(player), "Nicht der ganze Trupp ist ihm Freund");
                helper.assertTrue(centaur.isAlliedTo(player), "Ein Freund ist kein Verbündeter");
            }
            helper.assertTrue(player.getMainHandItem().getCount() == 1, "Die Karotte wird nicht verschenkt");
            helper.assertTrue(done(player, "adventure/centaur_friend"), "Kein Erfolg „Freund der Steppe“");
            // der Zombie greift den Freund an
            player.hurtServer(level, level.damageSources().mobAttack(zombie), 1.0f);
        }).thenWaitUntil(() -> helper.assertTrue(a.getTarget() == zombie || b.getTarget() == zombie || c.getTarget() == zombie,
                "Niemand verteidigt den Freund")).thenExecute(() -> {
            // ein Monster, das hinter dem Freund her war, fällt durch einen Zentauren
            zombie.setTarget(player);
            zombie.hurtServer(level, level.damageSources().mobAttack(a), 1000.0f);
            helper.assertTrue(done(player, "adventure/centaur_rescue"), "Kein Erfolg „Rückendeckung“");
            // der Freund schlägt einen von ihnen
            b.hurtServer(level, level.damageSources().playerAttack(player), 1.0f);
            for (Centaur centaur : List.of(a, b, c)) {
                helper.assertTrue(!centaur.isFriend(player), "Die Freundschaft hält trotz des Schlags");
            }
        }).thenWaitUntil(() -> helper.assertTrue(b.getTarget() == player && (a.getTarget() == player || c.getTarget() == player),
                "Der Trupp wendet sich nicht gegen den Verräter")).thenExecute(() -> {
            leave(player);
            for (Centaur centaur : List.of(a, b, c)) {
                centaur.discard();
            }
        }).thenSucceed();
    }

    /** In den Savannen reiten sie (als Kreaturen, in Trupps); jedes Mal eine der fünf Gestalten, mit dem Bogen in der Hand. */
    private static void steppe(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        helper.assertTrue(Legends.CENTAUR.get().getCategory() == MobCategory.CREATURE, "Falsche Gruppe");
        for (ResourceKey<Biome> key : List.of(Biomes.SAVANNA, Biomes.SAVANNA_PLATEAU, Biomes.WINDSWEPT_SAVANNA)) {
            Biome biome = level.registryAccess().lookupOrThrow(Registries.BIOME).getOrThrow(key).value();
            MobSpawnSettings spawns = biome.getAttributes().applyModifier(EnvironmentAttributes.NATURAL_MOB_SPAWNS, MobSpawnSettings.EMPTY);
            helper.assertTrue(spawns.getMobsToSpawn(MobCategory.CREATURE).unwrap().stream()
                    .anyMatch(entry -> entry.value().type() == Legends.CENTAUR.get() && entry.value().count().minInclusive() >= 3),
                    key.identifier() + " ohne Zentauren");
        }
        Centaur centaur = centaur(helper, new Vec3(4.5, 1, 4.5));
        centaur.setNoAi(true);
        helper.assertTrue(centaur.getVariant() >= 0 && centaur.getVariant() < Centaur.VARIANTS, "Unbekannte Gestalt");
        helper.assertTrue(centaur.isHoldingBow(), "Ohne Bogen");
        helper.assertTrue(centaur.isLeader(), "Der Erste eines Trupps führt ihn nicht an");
        helper.assertTrue(!centaur.removeWhenFarAway(10000.0), "Er verschwindet, wenn niemand in der Nähe ist");
        helper.assertTrue(!centaur.canBeLeashed(), "Er lässt sich an die Leine legen");
        helper.assertTrue(Legends.CENTAUR_SPAWN_EGG.get() != null, "Kein Spawn-Ei");
        centaur.discard();
        helper.succeed();
    }
}
