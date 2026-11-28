package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.accessory.Accessory;
import io.github.sirschrolli.kingdomsatwar.entity.combat.Family;
import io.github.sirschrolli.kingdomsatwar.entity.miniboss.MiniBoss;
import io.github.sirschrolli.kingdomsatwar.entity.miniboss.MiniBossCore;
import io.github.sirschrolli.kingdomsatwar.entity.miniboss.MiniSpecial;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierType;
import io.github.sirschrolli.kingdomsatwar.registry.AccessoryItems;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import io.github.sirschrolli.kingdomsatwar.rules.Hardness;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Tests der Hüter der Wunder der Dimensionen (2.0): Jede ihrer Künste wirkt (trifft oder ruft Diener); jeder hat mindestens
 * vier Künste, genau eine nur in Rage, zählt für die Härte als Boss, ohne in {@code c:bosses} zu stehen; seine Beute bringt
 * Stoffe seiner Welt, ein paar Münzen und manchmal sein Relikt – nur, wenn ein Spieler ihn besiegt.
 */
final class RealmLordGameTests {
    private static final Identifier TOWN = KingdomsAtWar.id("test_town");

    /** Eine Kunst: wer, welche, wie weit der Ritter steht und ob er getroffen wird oder Diener erscheinen. */
    private record Case(String name, Supplier<? extends EntityType<? extends Mob>> type, String special, double distance, boolean minions) {}

    /** Ein Hüter und sein Relikt. */
    private record Lord(Supplier<? extends EntityType<? extends Mob>> type, Accessory relic) {}

    private static final List<Lord> LORDS = List.of(
            new Lord(ModEntities.GORRAK, Accessory.JAILER_BRACELET),
            new Lord(ModEntities.CHORUS_WARDEN, Accessory.CHORUS_RING),
            new Lord(ModEntities.SHADOW_ARCHIVIST, Accessory.ARCHIVIST_AMULET),
            new Lord(ModEntities.VOID_KEEPER, Accessory.BEACON_RING),
            new Lord(ModEntities.CHAIN_LORD, Accessory.CHAIN_BELT),
            new Lord(ModEntities.GHOST_CAPTAIN, Accessory.CAPTAIN_AMULET),
            new Lord(ModEntities.THORN_QUEEN, Accessory.ROSE_BRACELET));

    private static final List<Case> CASES = List.of(
            new Case("gorrak_chain", ModEntities.GORRAK, "chain", 6.0, false),
            new Case("gorrak_stomp", ModEntities.GORRAK, "stomp", 3.5, false),
            new Case("gorrak_prisoners", ModEntities.GORRAK, "prisoners", 6.0, true),
            new Case("gorrak_brand", ModEntities.GORRAK, "brand", 8.0, false),
            new Case("chorus_phase", ModEntities.CHORUS_WARDEN, "phase", 8.0, false),
            new Case("chorus_hedge", ModEntities.CHORUS_WARDEN, "hedge", 8.0, false),
            new Case("chorus_blossoms", ModEntities.CHORUS_WARDEN, "blossoms", 8.0, false),
            new Case("chorus_vermin", ModEntities.CHORUS_WARDEN, "vermin", 6.0, true),
            new Case("archivist_pages", ModEntities.SHADOW_ARCHIVIST, "pages", 8.0, false),
            new Case("archivist_shackle", ModEntities.SHADOW_ARCHIVIST, "shackle", 6.0, false),
            new Case("archivist_whirl", ModEntities.SHADOW_ARCHIVIST, "whirl", 3.5, false),
            new Case("archivist_readers", ModEntities.SHADOW_ARCHIVIST, "readers", 6.0, true),
            new Case("keeper_rift", ModEntities.VOID_KEEPER, "rift", 8.0, false),
            new Case("keeper_beacon", ModEntities.VOID_KEEPER, "beacon", 8.0, false),
            new Case("keeper_flash", ModEntities.VOID_KEEPER, "flash", 3.5, false),
            new Case("keeper_echoes", ModEntities.VOID_KEEPER, "echoes", 6.0, true),
            new Case("chain_whip", ModEntities.CHAIN_LORD, "whip", 8.0, false),
            new Case("chain_shackle", ModEntities.CHAIN_LORD, "shackle", 6.0, false),
            new Case("chain_quake", ModEntities.CHAIN_LORD, "quake", 3.5, false),
            new Case("chain_drag", ModEntities.CHAIN_LORD, "drag", 7.0, false),
            new Case("captain_cannonade", ModEntities.GHOST_CAPTAIN, "cannonade", 8.0, false),
            new Case("captain_board", ModEntities.GHOST_CAPTAIN, "board", 8.0, false),
            new Case("captain_crew", ModEntities.GHOST_CAPTAIN, "crew", 6.0, true),
            new Case("captain_maelstrom", ModEntities.GHOST_CAPTAIN, "maelstrom", 7.0, false),
            new Case("queen_vines", ModEntities.THORN_QUEEN, "vines", 8.0, false),
            new Case("queen_roses", ModEntities.THORN_QUEEN, "roses", 8.0, false),
            new Case("queen_bramble", ModEntities.THORN_QUEEN, "bramble", 6.0, false),
            new Case("queen_volley", ModEntities.THORN_QUEEN, "volley", 8.0, false),
            new Case("queen_court", ModEntities.THORN_QUEEN, "court", 6.0, true));

    private static final List<DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>>> SPECIALS = new ArrayList<>();

    static {
        for (Case c : CASES) {
            SPECIALS.add(ModGameTests.TEST_FUNCTIONS.register("realmlord_" + c.name(), () -> helper -> special(helper, c)));
        }
    }

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> RULES =
            ModGameTests.TEST_FUNCTIONS.register("realmlord_rules", () -> RealmLordGameTests::rules);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LOOT =
            ModGameTests.TEST_FUNCTIONS.register("realmlord_loot", () -> RealmLordGameTests::loot);

    private RealmLordGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        List<DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>>> all = new ArrayList<>(SPECIALS);
        all.addAll(List.of(RULES, LOOT));
        for (var test : all) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, TOWN, 300, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    /** Ein ebener Steinboden mit Luft darüber (die Hüter sind groß). */
    private static void arena(GameTestHelper helper) {
        for (int x = 2; x <= 45; x++) {
            for (int z = 2; z <= 45; z++) {
                helper.setBlock(x, 0, z, Blocks.STONE);
                for (int y = 1; y <= 12; y++) {
                    helper.setBlock(x, y, z, Blocks.AIR);
                }
            }
        }
        helper.getLevel().getServer().setDifficulty(Difficulty.HARD, true);
    }

    /** Der Hüter in der Mitte; seine gewöhnlichen Hiebe richten keinen Schaden an (nur seine Künste sollen zählen). */
    private static Mob lord(GameTestHelper helper, EntityType<? extends Mob> type) {
        Mob lord = helper.spawn(type, new BlockPos(24, 1, 24));
        Vec3 at = helper.absoluteVec(new Vec3(24.5, 1.0, 24.5));
        lord.snapTo(at.x, at.y, at.z, 0.0f, 0.0f);
        lord.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(0.0);
        return lord;
    }

    /** Ein Ritter, der viel aushält und still steht – {@code distance} Blöcke südlich des Hüters. */
    private static LivingEntity knight(GameTestHelper helper, double distance) {
        LivingEntity knight = helper.spawnWithNoFreeWill(ModEntities.SOLDIERS.get(SoldierType.KNIGHT).get(), new BlockPos(24, 1, 24));
        knight.getAttribute(Attributes.MAX_HEALTH).setBaseValue(800.0);
        knight.setHealth(800.0f);
        Vec3 at = helper.absoluteVec(new Vec3(24.5, 1.0, 24.5 + distance));
        knight.snapTo(at.x, at.y, at.z, 180.0f, 0.0f);
        return knight;
    }

    private static MiniBossCore core(Mob lord) {
        return ((MiniBoss) lord).miniBoss();
    }

    private static float hurt(LivingEntity e) {
        return e.getMaxHealth() - e.getHealth();
    }

    // =====================================================================================

    /** Eine Kunst wirkt: der Ritter wird getroffen (oder Diener erscheinen). */
    private static void special(GameTestHelper helper, Case c) {
        arena(helper);
        ServerLevel level = helper.getLevel();
        Mob lord = lord(helper, c.type().get());
        LivingEntity knight = knight(helper, c.distance());
        helper.runAfterDelay(5, () -> {
            MiniBossCore core = core(lord);
            helper.assertTrue(core.force(level, c.special(), knight), "keine Kunst " + c.special() + " bei " + lord.getName().getString());
            MiniSpecial current = core.current();
            helper.assertTrue(current != null && current.id().equals(c.special()), c.special() + " läuft nicht");
            helper.assertTrue(((MiniBoss) lord).isAwake(), "er ist nicht erwacht");
            ModGameTests.await(helper, () -> c.minions() ? core.minionCount(level) >= 1 : hurt(knight) > 0.0f, 220,
                    () -> c.name() + ": nichts geschehen (Schaden " + hurt(knight) + ", Diener " + core.minionCount(level) + ")", helper::succeed);
        });
    }

    /**
     * Jeder Hüter hat mindestens vier Künste (genau eine nur in Rage), zählt für die Härte als Boss, steht nicht in c:bosses,
     * hat keinen Kampfstil der gewöhnlichen Monster, verschwindet nicht in der Ferne und schläft, bis man ihn stört.
     */
    private static void rules(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        for (Lord lord : LORDS) {
            Mob mob = lord.type().get().create(level, EntitySpawnReason.MOB_SUMMONED);
            helper.assertTrue(mob instanceof MiniBoss, "kein Mini-Boss: " + lord.type().get());
            String name = mob.getName().getString();
            List<MiniSpecial> specials = core(mob).specials();
            helper.assertTrue(specials.size() >= 4, name + ": " + specials.size() + " Künste");
            helper.assertTrue(specials.stream().filter(MiniSpecial::enragedOnly).count() == 1, name + ": nicht genau eine Kunst der Rage");
            helper.assertTrue(specials.stream().map(MiniSpecial::id).distinct().count() == specials.size(), name + ": zwei Künste mit gleichem Namen");
            helper.assertTrue(Hardness.isBoss(mob), name + " zählt für die Härte nicht als Boss");
            helper.assertFalse(lord.type().get().builtInRegistryHolder().is(net.neoforged.neoforge.common.Tags.EntityTypes.BOSSES), name + " steht in c:bosses");
            helper.assertTrue(Family.of(mob) == null, name + " hat einen Kampfstil der gewöhnlichen Monster");
            helper.assertFalse(mob.removeWhenFarAway(1000.0), name + " verschwindet in der Ferne");
            helper.assertFalse(((MiniBoss) mob).isAwake(), name + " ist wach, bevor jemand kommt");
            helper.assertTrue(mob.getMaxHealth() >= 150.0f, name + ": nur " + mob.getMaxHealth() + " Lebenspunkte");
            mob.discard();
        }
        // die Relikte: episch, ohne Rezept, mit Wirkungen
        for (Lord lord : LORDS) {
            Accessory relic = lord.relic();
            helper.assertTrue(relic.relic(), relic + " ist kein Relikt");
            helper.assertTrue(relic.stats().size() >= 2, relic + ": nur " + relic.stats().size() + " Wirkung(en)");
            boolean recipe = level.getServer().getRecipeManager().getRecipes().stream()
                    .anyMatch(holder -> holder.id().identifier().getPath().equals(relic.id()));
            helper.assertFalse(recipe, relic + " hat ein Rezept");
        }
        helper.assertTrue(java.util.Arrays.stream(Accessory.values()).filter(Accessory::relic).count() == LORDS.size(),
                "nicht jedes Relikt gehört einem Hüter");
        helper.succeed();
    }

    /**
     * Die Beute: das Relikt nur bei einem Sieg eines Spielers, dann etwa jedes dritte Mal; dazu immer Münzen, höchstens ein
     * Herzkristall, der nur selten.
     */
    private static void loot(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        try {
            for (Lord lord : LORDS) {
                LootTable table = level.getServer().reloadableRegistries().getLootTable(lord.type().get().getDefaultLootTable().orElseThrow());
                String name = EntityType.getKey(lord.type().get()).getPath();
                Item relic = AccessoryItems.get(lord.relic());
                int rolls = 400;
                int relics = 0;
                int hearts = 0;
                for (int roll = 0; roll < rolls; roll++) {
                    Map<Item, Integer> loot = roll(table, params(level, player, true));
                    relics += loot.getOrDefault(relic, 0);
                    int crystals = loot.getOrDefault(ModItems.HEART_CRYSTAL.get(), 0);
                    helper.assertTrue(crystals <= 1, name + ": " + crystals + " Herzkristalle – " + loot);
                    hearts += crystals;
                    helper.assertTrue(loot.getOrDefault(ModItems.GOLD_COIN.get(), 0) >= 1, name + ": keine Goldmünze – " + loot);
                    helper.assertTrue(loot.getOrDefault(ModItems.GOLD_COIN.get(), 0) <= 4, name + ": zu viele Goldmünzen – " + loot);
                    for (Accessory other : Accessory.values()) {
                        if (other != lord.relic()) {
                            helper.assertFalse(loot.containsKey(AccessoryItems.get(other)), name + " lässt " + other + " fallen");
                        }
                    }
                    Map<Item, Integer> alone = roll(table, params(level, player, false));
                    helper.assertFalse(alone.containsKey(relic), name + ": das Relikt fällt auch ohne Spieler");
                    helper.assertFalse(alone.containsKey(ModItems.HEART_CRYSTAL.get()), name + ": ein Herzkristall ohne Spieler");
                }
                // 35 % (ohne Plünderung): bei 400 Würfen zwischen 25 und 45 %
                helper.assertTrue(relics >= rolls / 4 && relics <= rolls * 45 / 100, name + ": das Relikt " + relics + "× in " + rolls + " Siegen");
                helper.assertTrue(hearts < rolls / 2, name + ": " + hearts + " Herzkristalle in " + rolls + " Siegen");
            }
        } finally {
            player.discard();
        }
        helper.succeed();
    }

    private static LootParams params(ServerLevel level, ServerPlayer player, boolean withPlayer) {
        LootParams.Builder builder = new LootParams.Builder(level)
                .withParameter(LootContextParams.THIS_ENTITY, player)
                .withParameter(LootContextParams.ORIGIN, player.position())
                .withParameter(LootContextParams.DAMAGE_SOURCE, level.damageSources().generic());
        if (withPlayer) {
            builder.withParameter(LootContextParams.LAST_DAMAGE_PLAYER, player);
        }
        return builder.create(LootContextParamSets.ENTITY);
    }

    private static Map<Item, Integer> roll(LootTable table, LootParams params) {
        Map<Item, Integer> loot = new HashMap<>();
        for (ItemStack stack : table.getRandomItems(params)) {
            if (!stack.isEmpty()) {
                loot.merge(stack.getItem(), stack.getCount(), Integer::sum);
            }
        }
        return loot;
    }
}
