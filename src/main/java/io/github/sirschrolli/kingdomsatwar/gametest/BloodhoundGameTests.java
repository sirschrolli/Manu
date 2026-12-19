package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.bounty.Bounties;
import io.github.sirschrolli.kingdomsatwar.bounty.Gang;
import io.github.sirschrolli.kingdomsatwar.bounty.Gangs;
import io.github.sirschrolli.kingdomsatwar.entity.creature.bloodhound.Bloodhound;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.BanditEntity;
import io.github.sirschrolli.kingdomsatwar.registry.Legends;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import java.util.List;
import java.util.Optional;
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
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.Attributes;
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
 * Der Bluthund (3.4.8): Mit Fleisch zähmt man ihn; zahm folgt er, sitzt auf Befehl und stellt Banditen. Hält ihm sein Herr einen
 * Steckbrief hin, nimmt er die Fährte der Bande auf (ist die Jagd vorbei, winselt er nur) und läuft voraus bis ins Lager – bleibt der
 * Herr zurück, wartet er auf ihn; am Lager schlägt er an. Er lebt in den Taigas.
 */
final class BloodhoundGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");
    private static final Identifier TOWN = KingdomsAtWar.id("test_town");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TAME =
            ModGameTests.TEST_FUNCTIONS.register("bloodhound_tame", () -> BloodhoundGameTests::tame);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SCENT =
            ModGameTests.TEST_FUNCTIONS.register("bloodhound_scent", () -> BloodhoundGameTests::scent);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TRAIL =
            ModGameTests.TEST_FUNCTIONS.register("bloodhound_trail", () -> BloodhoundGameTests::trail);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BANDIT =
            ModGameTests.TEST_FUNCTIONS.register("bloodhound_bandit", () -> BloodhoundGameTests::bandit);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TAIGA =
            ModGameTests.TEST_FUNCTIONS.register("bloodhound_taiga", () -> BloodhoundGameTests::taiga);

    private BloodhoundGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : List.of(TAME, SCENT, BANDIT, TAIGA)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 400, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
        event.registerTest(TRAIL.getId(), new FunctionGameTestInstance(TRAIL.key(),
                new TestData<>(environment, Level.OVERWORLD, TOWN, 900, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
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

    private static Bloodhound hound(GameTestHelper helper, Vec3 rel) {
        ServerLevel level = helper.getLevel();
        Bloodhound hound = Legends.BLOODHOUND.get().create(level, EntitySpawnReason.SPAWN_ITEM_USE);
        Vec3 at = helper.absoluteVec(rel);
        hound.snapTo(at.x, at.y, at.z, 0.0f, 0.0f);
        hound.finalizeSpawn(level, level.getCurrentDifficultyAt(BlockPos.containing(at)), EntitySpawnReason.SPAWN_ITEM_USE, null);
        hound.setPersistenceRequired();
        level.addFreshEntity(hound);
        return hound;
    }

    private static boolean done(ServerPlayer player, String path) {
        AdvancementHolder holder = player.level().getServer().getAdvancements().get(KingdomsAtWar.id(path));
        return holder != null && player.getAdvancements().getOrStartProgress(holder).isDone();
    }

    /** Eine Bande, deren Lager schon steht (ohne Hauptmann, damit keiner entsteht) – bei {@code camp}. */
    private static Gang gang(ServerLevel level, BlockPos camp, int state) {
        Gangs gangs = Gangs.of(level.getServer());
        Gang gang = new Gang(gangs.nextId(), "Ulf", 0, 1, camp, 30, 0, Bounties.day(level), state, Optional.empty(), Optional.empty(),
                Optional.empty());
        gangs.put(gang);
        gangs.save(level.getServer());
        return gang;
    }

    private static void close(ServerLevel level, Gang gang) {
        Gangs gangs = Gangs.of(level.getServer());
        gangs.put(gang.withState(Gang.CLOSED));
        gangs.save(level.getServer());
    }

    // =====================================================================================
    // Tests
    // =====================================================================================

    /**
     * Mit Fleisch zähmt man ihn (nicht jedes Stück gelingt; der Erfolg „Treuer Spürhund“ kommt) – verdorbenes nimmt er nicht. Zahm hat
     * er mehr Leben, setzt sich auf Befehl (leere Hand) und steht wieder auf. Welpen zahmer Eltern gehören demselben Herrn.
     */
    private static void tame(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Bloodhound hound = hound(helper, new Vec3(2.5, 1, 4.5));
        Bloodhound mate = hound(helper, new Vec3(6.5, 1, 4.5));
        ServerPlayer player = player(helper, "test-bloodhound-tame", helper.absoluteVec(new Vec3(4.5, 1, 4.5)));
        helper.startSequence().thenIdle(2).thenExecute(() -> {
            helper.assertTrue(!hound.isTame(), "Wild schon zahm");
            helper.assertTrue(hound.isFood(new ItemStack(Items.COOKED_BEEF)) && hound.isFood(new ItemStack(Items.MUTTON)), "Fleisch ist kein Futter");
            helper.assertTrue(!hound.isFood(new ItemStack(Items.ROTTEN_FLESH)) && !hound.isFood(new ItemStack(Items.BONE)),
                    "Verdorbenes oder Knochen zähmen ihn");
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BEEF, 64));
            int tries = 0;
            while (!hound.isTame() && tries++ < 60) {
                hound.interact(player, InteractionHand.MAIN_HAND, hound.position());
            }
            helper.assertTrue(hound.isTame() && hound.isOwnedBy(player), "Nach " + tries + " Stück Fleisch nicht zahm");
            helper.assertTrue(player.getMainHandItem().getCount() == 64 - tries, "Das Fleisch wird nicht verfüttert");
            helper.assertTrue(done(player, "adventure/bloodhound"), "Kein Erfolg „Treuer Spürhund“");
            helper.assertTrue(hound.getAttributeBaseValue(Attributes.MAX_HEALTH) > 20.0, "Zahm nicht kräftiger");
            helper.assertTrue(hound.isOrderedToSit(), "Frisch gezähmt bleibt er nicht sitzen");
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            hound.interact(player, InteractionHand.MAIN_HAND, hound.position());
            helper.assertTrue(!hound.isOrderedToSit(), "Er steht nicht auf");
            hound.interact(player, InteractionHand.MAIN_HAND, hound.position());
            helper.assertTrue(hound.isOrderedToSit(), "Er setzt sich nicht");
            mate.tame(player);
            Bloodhound puppy = (Bloodhound) hound.getBreedOffspring(level, mate);
            helper.assertTrue(puppy != null && puppy.isTame() && puppy.isOwnedBy(player), "Der Welpe gehört nicht dem Herrn der Eltern");
            helper.assertTrue(puppy.getVariant() == hound.getVariant() || puppy.getVariant() == mate.getVariant(), "Der Welpe gleicht keinem Elternteil");
            puppy.discard();
            leave(player);
            hound.discard();
            mate.discard();
        }).thenSucceed();
    }

    /**
     * Der Steckbrief: Der Herr hält ihn hin – der Hund nimmt die Fährte der Bande auf (Erfolg „Auf der Fährte“). Bei einer Bande, deren
     * Jagd vorbei ist, bleibt die Fährte kalt; ein Fremder kann ihn nicht auf eine Fährte setzen.
     */
    private static void scent(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Bloodhound hound = hound(helper, new Vec3(2.5, 1, 4.5));
        ServerPlayer player = player(helper, "test-bloodhound-scent", helper.absoluteVec(new Vec3(4.5, 1, 4.5)));
        ServerPlayer stranger = player(helper, "test-bloodhound-stranger", helper.absoluteVec(new Vec3(6.5, 1, 4.5)));
        Gang hunted = gang(level, helper.absolutePos(new BlockPos(4, 1, 200)), Gang.CAMPED);
        Gang over = gang(level, helper.absolutePos(new BlockPos(4, 1, -200)), Gang.CLOSED);
        helper.startSequence().thenIdle(2).thenExecute(() -> {
            hound.tame(player);
            stranger.setItemInHand(InteractionHand.MAIN_HAND, Bounties.poster(hunted));
            hound.interact(stranger, InteractionHand.MAIN_HAND, hound.position());
            helper.assertTrue(hound.trailGang() < 0, "Ein Fremder setzt ihn auf die Fährte");
            player.setItemInHand(InteractionHand.MAIN_HAND, Bounties.poster(over));
            hound.interact(player, InteractionHand.MAIN_HAND, hound.position());
            helper.assertTrue(hound.trailGang() < 0 && !hound.isTrailing(), "Die Fährte einer zerschlagenen Bande ist nicht kalt");
            player.setItemInHand(InteractionHand.MAIN_HAND, Bounties.poster(hunted));
            hound.interact(player, InteractionHand.MAIN_HAND, hound.position());
            helper.assertTrue(hound.trailGang() == hunted.id() && hunted.camp().equals(hound.trailCamp()) && hound.isTrailing(),
                    "Er nimmt die Fährte nicht auf");
            helper.assertTrue(player.getMainHandItem().is(io.github.sirschrolli.kingdomsatwar.registry.Bounty.WANTED_POSTER.get()),
                    "Der Steckbrief ist weg");
            helper.assertTrue(done(player, "adventure/bloodhound_trail"), "Kein Erfolg „Auf der Fährte“");
            close(level, hunted);
        }).thenWaitUntil(() -> helper.assertTrue(!hound.isTrailing(), "Die Fährte bleibt, obwohl die Jagd vorbei ist")).thenExecute(() -> {
            leave(player);
            leave(stranger);
            close(level, over);
            hound.discard();
        }).thenSucceed();
    }

    /**
     * Die Fährte bis ins Lager (40 Blöcke): Er läuft voraus, wartet, wenn der Herr mehr als {@link Bloodhound#LEAD} Blöcke zurückbleibt,
     * läuft weiter, wenn er nachkommt, und schlägt am Lager an (Erfolg „Gestellt!“); dann ist die Fährte zu Ende.
     */
    private static void trail(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Bloodhound hound = hound(helper, new Vec3(3.5, 1, 24.5));
        ServerPlayer player = player(helper, "test-bloodhound-trail", helper.absoluteVec(new Vec3(4.5, 1, 22.5)));
        Gang gang = gang(level, helper.absolutePos(new BlockPos(44, 1, 24)), Gang.CAMPED);
        double startX = hound.getX();
        helper.startSequence().thenIdle(2).thenExecute(() -> {
            hound.tame(player);
            hound.setOrderedToSit(false);
            player.setItemInHand(InteractionHand.MAIN_HAND, Bounties.poster(gang));
            hound.interact(player, InteractionHand.MAIN_HAND, hound.position());
            helper.assertTrue(hound.isTrailing(), "Keine Fährte");
        }).thenWaitUntil(() -> helper.assertTrue(hound.getX() - startX > 10.0, "Er läuft nicht zum Lager"))
                .thenWaitUntil(() -> helper.assertTrue(hound.distanceTo(player) > Bloodhound.LEAD - 1, "Er läuft nicht voraus"))
                .thenIdle(40).thenExecute(() -> {
            helper.assertTrue(hound.distanceTo(player) < Bloodhound.LEAD + 4, "Er wartet nicht auf seinen Herrn: " + hound.distanceTo(player));
            helper.assertTrue(hound.isTrailing(), "Die Fährte ist zu früh zu Ende");
            Vec3 ahead = helper.absoluteVec(new Vec3(18.5, 1, 22.5));
            player.teleportTo(level, ahead.x, ahead.y, ahead.z, java.util.Set.of(), 0.0f, 0.0f, true);
        }).thenWaitUntil(() -> helper.assertTrue(!hound.isTrailing() && hound.trailCamp() == null, "Er findet das Lager nicht")).thenExecute(() -> {
            helper.assertTrue(hound.campDistance() == Double.MAX_VALUE, "Die Fährte bleibt");
            Vec3 camp = Vec3.atBottomCenterOf(gang.camp());
            helper.assertTrue(Math.abs(hound.getX() - camp.x) < Bloodhound.ARRIVE + 2, "Er schlägt zu weit vom Lager an");
            helper.assertTrue(done(player, "adventure/bloodhound_camp"), "Kein Erfolg „Gestellt!“");
            close(level, gang);
            leave(player);
            hound.discard();
        }).thenSucceed();
    }

    /** Zahm stellt er Banditen in der Nähe; wild lässt er sie in Ruhe. */
    private static void bandit(GameTestHelper helper) {
        Bloodhound tame = hound(helper, new Vec3(1.5, 1, 1.5));
        Bloodhound wild = hound(helper, new Vec3(1.5, 1, 7.5));
        ServerPlayer player = player(helper, "test-bloodhound-bandit", helper.absoluteVec(new Vec3(0.5, 1, 4.5)));
        BanditEntity bandit = helper.spawn(ModEntities.BANDIT.get(), new Vec3(7.5, 1, 4.5));
        bandit.setNoAi(true);
        bandit.setPersistenceRequired();
        helper.startSequence().thenIdle(2).thenExecute(() -> {
            tame.tame(player);
            tame.setOrderedToSit(false);
        }).thenWaitUntil(() -> helper.assertTrue(tame.getTarget() == bandit, "Der zahme Hund stellt den Banditen nicht")).thenExecute(() -> {
            helper.assertTrue(wild.getTarget() == null, "Der wilde Hund greift an");
            leave(player);
            tame.discard();
            wild.discard();
            bandit.discard();
        }).thenSucceed();
    }

    /** In den Taigas lebt er (als Kreatur, einzeln oder zu zweit), nicht in der Ebene; jedes Mal eine der drei Gestalten. */
    private static void taiga(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        helper.assertTrue(Legends.BLOODHOUND.get().getCategory() == MobCategory.CREATURE, "Falsche Gruppe");
        for (ResourceKey<Biome> key : List.of(Biomes.TAIGA, Biomes.SNOWY_TAIGA, Biomes.OLD_GROWTH_PINE_TAIGA, Biomes.OLD_GROWTH_SPRUCE_TAIGA)) {
            Biome biome = level.registryAccess().lookupOrThrow(Registries.BIOME).getOrThrow(key).value();
            MobSpawnSettings spawns = biome.getAttributes().applyModifier(EnvironmentAttributes.NATURAL_MOB_SPAWNS, MobSpawnSettings.EMPTY);
            helper.assertTrue(spawns.getMobsToSpawn(MobCategory.CREATURE).unwrap().stream()
                    .anyMatch(entry -> entry.value().type() == Legends.BLOODHOUND.get()), key.identifier() + " ohne Bluthunde");
        }
        Biome plains = level.registryAccess().lookupOrThrow(Registries.BIOME).getOrThrow(Biomes.PLAINS).value();
        helper.assertTrue(plains.getAttributes().applyModifier(EnvironmentAttributes.NATURAL_MOB_SPAWNS, MobSpawnSettings.EMPTY)
                .getMobsToSpawn(MobCategory.CREATURE).unwrap().stream().noneMatch(entry -> entry.value().type() == Legends.BLOODHOUND.get()),
                "Bluthunde in der Ebene");
        Bloodhound hound = hound(helper, new Vec3(4.5, 1, 4.5));
        hound.setNoAi(true);
        helper.assertTrue(hound.getVariant() >= 0 && hound.getVariant() < Bloodhound.VARIANTS, "Unbekannte Gestalt");
        helper.assertTrue(hound.canBeLeashed(), "Er lässt sich nicht an die Leine legen");
        helper.assertTrue(Legends.BLOODHOUND_SPAWN_EGG.get() != null, "Kein Spawn-Ei");
        hound.discard();
        helper.succeed();
    }
}
