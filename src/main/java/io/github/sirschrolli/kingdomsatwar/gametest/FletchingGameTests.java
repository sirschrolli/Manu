package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.economy.citizen.Trading;
import io.github.sirschrolli.kingdomsatwar.entity.villager.VillageProfession;
import io.github.sirschrolli.kingdomsatwar.entity.villager.VillageTrades;
import io.github.sirschrolli.kingdomsatwar.fletching.ArrowKind;
import io.github.sirschrolli.kingdomsatwar.fletching.CraftedArrowEntity;
import io.github.sirschrolli.kingdomsatwar.fletching.CraftedArrowItem;
import io.github.sirschrolli.kingdomsatwar.registry.Fletching;
import io.github.sirschrolli.kingdomsatwar.registry.ModDamageTypes;
import io.github.sirschrolli.kingdomsatwar.registry.ModEffects;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.advancements.AdvancementHolder;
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
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Tests des Pfeilmachers (3.7.5): die Spitzen (Stahl trifft härter als ein gewöhnlicher Pfeil, Silber trifft Untote doppelt, ein Schwein
 * aber nicht), die Widerhaken (das Schwein blutet – durch die Rüstung, bis die Blutung vorbei ist –, ein Untoter und ein Golem nicht),
 * der Brandsatz (das Ziel brennt lange, der Nachbar kurz, der Ferne nicht; kein Block fängt Feuer; ein Lagerfeuer zündet er an;
 * aufgehoben ist er ein gewöhnlicher Pfeil), Bogen, Spender und Tag, und der Silberpfeil, der einen Untoten erlegt („Silber gegen die
 * Nacht“), samt den Waren des Pfeilmachers im Dorf.
 */
final class FletchingGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> HEADS =
            ModGameTests.TEST_FUNCTIONS.register("arrows_heads", () -> FletchingGameTests::heads);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BARBED =
            ModGameTests.TEST_FUNCTIONS.register("arrows_barbed", () -> FletchingGameTests::barbed);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FIRE =
            ModGameTests.TEST_FUNCTIONS.register("arrows_fire", () -> FletchingGameTests::fire);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SHOOT =
            ModGameTests.TEST_FUNCTIONS.register("arrows_shoot", () -> FletchingGameTests::shoot);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SILVER_HUNT =
            ModGameTests.TEST_FUNCTIONS.register("arrows_silver_hunt", () -> FletchingGameTests::silverHunt);

    private FletchingGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : List.of(HEADS, BARBED, FIRE, SHOOT, SILVER_HUNT)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 200, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    /** Eine Steinwand am hinteren Rand (z = 8), in der Pfeile stecken bleiben, die nichts treffen. */
    private static void wall(GameTestHelper helper) {
        for (int x = 0; x < 9; x++) {
            for (int y = 1; y < 4; y++) {
                helper.setBlock(x, y, 8, Blocks.STONE);
            }
        }
    }

    /** Ein Ziel ohne eigenen Willen und ohne Ausrüstung, mit 100 Leben (damit man den Schaden messen kann). */
    private static <T extends Mob> T target(GameTestHelper helper, EntityType<T> type, double x, double z) {
        ServerLevel level = helper.getLevel();
        T mob = type.create(level, EntitySpawnReason.COMMAND);
        helper.assertTrue(mob != null, "Kein Ziel: " + type);
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100.0);
        mob.setHealth(100.0f);
        mob.setNoAi(true);
        Vec3 at = helper.absoluteVec(new Vec3(x, 1.0, z));
        mob.snapTo(at.x, at.y, at.z, 180.0f, 0.0f);
        level.addFreshEntity(mob);
        return mob;
    }

    /** Ein Pfeil des Pfeilmachers, der von (x, y, z) mit Tempo 2 geradeaus fliegt. */
    private static CraftedArrowEntity fly(GameTestHelper helper, ArrowKind kind, Vec3 from, Vec3 velocity) {
        ServerLevel level = helper.getLevel();
        Vec3 at = helper.absoluteVec(from);
        CraftedArrowEntity arrow = new CraftedArrowEntity(level, at.x, at.y, at.z, new ItemStack(kind.item()), null, kind);
        arrow.setDeltaMovement(velocity);
        arrow.setNoGravity(true);
        level.addFreshEntity(arrow);
        return arrow;
    }

    /** Ein gewöhnlicher Pfeil (zum Vergleich). */
    private static Arrow plain(GameTestHelper helper, Vec3 from, Vec3 velocity) {
        ServerLevel level = helper.getLevel();
        Vec3 at = helper.absoluteVec(from);
        Arrow arrow = new Arrow(EntityTypes.ARROW, level);
        arrow.setPos(at.x, at.y, at.z);
        arrow.setDeltaMovement(velocity);
        arrow.setNoGravity(true);
        level.addFreshEntity(arrow);
        return arrow;
    }

    private static final Vec3 AHEAD = new Vec3(0.0, 0.0, 2.0);
    private static final Vec3 DOWN = new Vec3(0.0, -2.0, 0.0);

    private static float lost(Mob mob) {
        return 100.0f - mob.getHealth();
    }

    private static boolean done(ServerPlayer player, String path) {
        AdvancementHolder holder = player.level().getServer().getAdvancements().get(KingdomsAtWar.id(path));
        return holder != null && player.getAdvancements().getOrStartProgress(holder).isDone();
    }

    private static void leave(ServerPlayer player) {
        if (player.level().getServer().getPlayerList().getPlayer(player.getUUID()) != null) {
            player.level().getServer().getPlayerList().remove(player);
        }
    }

    // =====================================================================================

    /**
     * Die Spitzen: Stahl trifft ein Schwein um die Hälfte härter als ein gewöhnlicher Pfeil, Silber trifft es wie ein gewöhnlicher – einen
     * Untoten aber doppelt so hart wie ein gewöhnlicher Pfeil ihn trifft.
     */
    private static void heads(GameTestHelper helper) {
        wall(helper);
        List<Mob> mobs = new ArrayList<>();
        Mob plainPig = target(helper, ModEntities.FARM_PIG.get(), 0.5, 6.5);
        Mob steelPig = target(helper, ModEntities.FARM_PIG.get(), 2.5, 6.5);
        Mob silverPig = target(helper, ModEntities.FARM_PIG.get(), 4.5, 6.5);
        Mob plainHusk = target(helper, ModEntities.HUSK.get(), 6.5, 6.5);
        Mob silverHusk = target(helper, ModEntities.HUSK.get(), 8.5, 6.5);
        mobs.addAll(List.of(plainPig, steelPig, silverPig, plainHusk, silverHusk));
        helper.runAfterDelay(2, () -> {
            plain(helper, new Vec3(0.5, 1.5, 3.5), AHEAD);
            fly(helper, ArrowKind.STEEL, new Vec3(2.5, 1.5, 3.5), AHEAD);
            fly(helper, ArrowKind.SILVER, new Vec3(4.5, 1.5, 3.5), AHEAD);
            plain(helper, new Vec3(6.5, 1.5, 3.5), AHEAD);
            fly(helper, ArrowKind.SILVER, new Vec3(8.5, 1.5, 3.5), AHEAD);
        });
        helper.runAfterDelay(14, () -> {
            float plain = lost(plainPig);
            float steel = lost(steelPig);
            float silver = lost(silverPig);
            float husk = lost(plainHusk);
            float bane = lost(silverHusk);
            KingdomsAtWar.LOGGER.info("[Test] Pfeilspitzen: gewöhnlich {}, Stahl {}, Silber {} – Untoter: gewöhnlich {}, Silber {}", plain, steel,
                    silver, husk, bane);
            helper.assertTrue(plain > 0.0f && husk > 0.0f, "Die gewöhnlichen Pfeile treffen nicht");
            helper.assertTrue(steel >= plain * 1.4f, "Stahl trifft nicht härter: " + steel + " gegen " + plain);
            helper.assertTrue(Math.abs(silver - plain) < 0.6f, "Silber trifft ein Schwein anders als ein gewöhnlicher Pfeil: " + silver);
            helper.assertTrue(bane >= husk * 1.8f, "Silber trifft den Untoten nicht doppelt: " + bane + " gegen " + husk);
            mobs.forEach(Mob::discard);
            helper.succeed();
        });
    }

    /**
     * Widerhaken: Das Schwein blutet (der Schaden geht durch die Rüstung), bis die Blutung vorbei ist – vier halbe Herzen mehr als der
     * Treffer; der Untote und der Golem bluten nicht.
     */
    private static void barbed(GameTestHelper helper) {
        wall(helper);
        Mob pig = target(helper, ModEntities.FARM_PIG.get(), 1.5, 6.5);
        Mob control = target(helper, ModEntities.FARM_PIG.get(), 3.5, 6.5);
        Mob husk = target(helper, ModEntities.HUSK.get(), 5.5, 6.5);
        Mob golem = target(helper, ModEntities.IRON_GOLEM.get(), 7.5, 6.0);
        pig.getAttribute(Attributes.ARMOR).setBaseValue(20.0);
        control.getAttribute(Attributes.ARMOR).setBaseValue(20.0);
        helper.runAfterDelay(2, () -> {
            fly(helper, ArrowKind.BARBED, new Vec3(1.5, 1.5, 3.5), AHEAD);
            plain(helper, new Vec3(3.5, 1.5, 3.5), AHEAD);
            fly(helper, ArrowKind.BARBED, new Vec3(5.5, 1.5, 3.5), AHEAD);
            fly(helper, ArrowKind.BARBED, new Vec3(7.5, 1.8, 3.0), AHEAD);
        });
        helper.runAfterDelay(14, () -> {
            helper.assertTrue(pig.hasEffect(ModEffects.BLEEDING), "Das Schwein blutet nicht");
            helper.assertFalse(husk.hasEffect(ModEffects.BLEEDING), "Der Untote blutet");
            helper.assertFalse(golem.hasEffect(ModEffects.BLEEDING), "Der Golem blutet");
            helper.assertTrue(lost(husk) > 0.0f && lost(golem) > 0.0f, "Die Widerhakenpfeile treffen nicht");
        });
        // (nach dem ersten Tropfen: Minecraft vergisst die Art des letzten Schadens nach zwei Sekunden)
        helper.runAfterDelay(36, () -> helper.assertTrue(pig.getLastDamageSource() != null && pig.getLastDamageSource().is(ModDamageTypes.BLEEDING),
                "Der letzte Schaden war nicht die Blutung"));
        helper.runAfterDelay(140, () -> {
            float bleeding = lost(pig) - lost(control);
            KingdomsAtWar.LOGGER.info("[Test] Widerhaken: Schwein {}, Vergleich {}, Blutung {}", lost(pig), lost(control), bleeding);
            helper.assertFalse(pig.hasEffect(ModEffects.BLEEDING), "Die Blutung hört nicht auf");
            helper.assertTrue(bleeding >= 3.5f && bleeding <= 4.5f, "Die Blutung kostet nicht vier halbe Herzen (durch die Rüstung): " + bleeding);
            for (Mob mob : List.of(pig, control, husk, golem)) {
                mob.discard();
            }
            helper.succeed();
        });
    }

    /**
     * Der Brandsatz: Das Ziel brennt lange (acht Sekunden), das Schwein daneben kurz, das ferne gar nicht, und kein Block fängt Feuer; ein
     * Brandpfeil zündet ein Lagerfeuer an; einer, der im Boden steckt, ist aufgehoben ein gewöhnlicher Pfeil.
     */
    private static void fire(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        wall(helper);
        Mob hit = target(helper, ModEntities.FARM_PIG.get(), 2.5, 6.5);
        Mob near = target(helper, ModEntities.FARM_PIG.get(), 3.5, 6.5);
        Mob far = target(helper, ModEntities.FARM_PIG.get(), 7.5, 6.5);
        BlockPos campfire = new BlockPos(1, 1, 2);
        helper.setBlock(campfire, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false));
        ServerPlayer player = BiomeBeastGameTests.survivor(helper, new BlockPos(4, 1, 1), 0.0f);
        CraftedArrowEntity[] ground = new CraftedArrowEntity[1];
        helper.runAfterDelay(2, () -> {
            fly(helper, ArrowKind.FIRE, new Vec3(2.5, 1.5, 3.5), AHEAD);
            fly(helper, ArrowKind.FIRE, new Vec3(1.5, 4.0, 2.5), DOWN);
            ground[0] = fly(helper, ArrowKind.FIRE, new Vec3(7.5, 4.0, 2.5), DOWN);
            ground[0].pickup = AbstractArrow.Pickup.ALLOWED;
        });
        helper.runAfterDelay(8, () -> {
            try {
                helper.assertTrue(hit.getRemainingFireTicks() > 100, "Das Ziel brennt nicht lange: " + hit.getRemainingFireTicks());
                helper.assertTrue(near.getRemainingFireTicks() > 0 && near.getRemainingFireTicks() <= 80,
                        "Das Schwein daneben brennt nicht kurz: " + near.getRemainingFireTicks());
                helper.assertTrue(far.getRemainingFireTicks() <= 0, "Das ferne Schwein brennt");
                helper.assertTrue(helper.getBlockState(campfire).getValue(CampfireBlock.LIT), "Das Lagerfeuer brennt nicht");
                for (int x = 0; x < 9; x++) {
                    for (int y = 1; y < 5; y++) {
                        for (int z = 0; z < 9; z++) {
                            helper.assertFalse(helper.getBlockState(new BlockPos(x, y, z)).is(Blocks.FIRE), "Ein Block brennt bei " + x + " " + y + " " + z);
                        }
                    }
                }
            } catch (RuntimeException e) {
                leave(player);
                throw e;
            }
        });
        helper.runAfterDelay(24, () -> {
            try {
                CraftedArrowEntity arrow = ground[0];
                helper.assertTrue(arrow.stuck(), "Der Brandpfeil steckt nicht im Boden");
                arrow.playerTouch(player);
                helper.assertTrue(player.getInventory().countItem(Items.ARROW) == 1, "Aufgehoben ist er kein gewöhnlicher Pfeil");
                helper.assertTrue(player.getInventory().countItem(Fletching.FIRE_ARROW.get()) == 0, "Der Brandsatz ist nicht verbrannt");
                for (Mob mob : List.of(hit, near, far)) {
                    mob.discard();
                }
                level.getEntitiesOfClass(AbstractArrow.class, helper.getBounds().inflate(2.0)).forEach(AbstractArrow::discard);
                helper.succeed();
            } finally {
                leave(player);
            }
        });
    }

    /** Bogen, Spender und Tag: Alle vier sind Pfeile; der Bogen schießt den Stahlpfeil (einer weniger), der Spender den Silberpfeil. */
    private static void shoot(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        wall(helper);
        for (var arrow : Fletching.arrows()) {
            helper.assertTrue(new ItemStack(arrow.get()).is(ItemTags.ARROWS), arrow.getId() + " ist kein Pfeil");
            CraftedArrowItem item = arrow.get();
            AbstractArrow made = item.asProjectile(level, helper.absoluteVec(new Vec3(4.5, 3.0, 4.5)), new ItemStack(item), Direction.SOUTH)
                    instanceof AbstractArrow a ? a : null;
            helper.assertTrue(made instanceof CraftedArrowEntity c && c.kind() == item.kind() && c.baseDamage() == item.kind().damage(),
                    arrow.getId() + " fliegt nicht als sein eigener Pfeil");
        }
        ServerPlayer player = BiomeBeastGameTests.survivor(helper, new BlockPos(1, 1, 1), 0.0f);
        // (sonst hätte er Pfeile ohne Ende)
        player.getAbilities().instabuild = false;
        player.onUpdateAbilities();
        BlockPos dispenser = new BlockPos(6, 1, 1);
        helper.setBlock(dispenser, Blocks.DISPENSER.defaultBlockState().setValue(DispenserBlock.FACING, Direction.SOUTH));
        helper.runAfterDelay(2, () -> {
            try {
                if (level.getBlockEntity(helper.absolutePos(dispenser)) instanceof DispenserBlockEntity box) {
                    box.setItem(0, new ItemStack(Fletching.SILVER_ARROW.get(), 2));
                }
                helper.setBlock(dispenser.east(), Blocks.REDSTONE_BLOCK);
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BOW));
                player.getInventory().setItem(1, new ItemStack(Fletching.STEEL_ARROW.get(), 3));
                ItemStack bow = player.getMainHandItem();
                boolean shot = ((BowItem) Items.BOW).releaseUsing(bow, level, player, bow.getUseDuration(player) - 20);
                helper.assertTrue(shot, "Der Bogen schießt nicht");
                helper.assertTrue(player.getInventory().countItem(Fletching.STEEL_ARROW.get()) == 2, "Der Bogen nimmt keinen Stahlpfeil");
            } catch (RuntimeException e) {
                leave(player);
                throw e;
            }
        });
        helper.runAfterDelay(20, () -> {
            try {
                List<CraftedArrowEntity> flying = level.getEntitiesOfClass(CraftedArrowEntity.class, helper.getBounds().inflate(2.0));
                helper.assertTrue(flying.stream().anyMatch(a -> a.kind() == ArrowKind.STEEL && a.getOwner() == player),
                        "Kein Stahlpfeil vom Bogen");
                helper.assertTrue(flying.stream().anyMatch(a -> a.kind() == ArrowKind.SILVER && a.getOwner() == null),
                        "Kein Silberpfeil aus dem Spender");
                flying.forEach(CraftedArrowEntity::discard);
                helper.succeed();
            } finally {
                leave(player);
            }
        });
    }

    /** Ein Silberpfeil erlegt einen Untoten: „Silber gegen die Nacht“. Und der Pfeilmacher im Dorf verkauft alle vier. */
    private static void silverHunt(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        wall(helper);
        List<Trading.Offer> offers = VillageTrades.offers(VillageProfession.FLETCHER, level.registryAccess(), 7L);
        for (var arrow : Fletching.arrows()) {
            helper.assertTrue(offers.stream().anyMatch(o -> o.get().is(arrow.get()) && o.giveCoins() > 0),
                    "Der Pfeilmacher verkauft keine " + arrow.getId());
        }
        Mob husk = target(helper, ModEntities.HUSK.get(), 4.5, 6.5);
        husk.setHealth(1.0f);
        ServerPlayer player = BiomeBeastGameTests.survivor(helper, new BlockPos(1, 1, 1), 0.0f);
        helper.runAfterDelay(2, () -> {
            CraftedArrowEntity arrow = fly(helper, ArrowKind.SILVER, new Vec3(4.5, 1.5, 3.5), AHEAD);
            arrow.setOwner(player);
        });
        helper.runAfterDelay(12, () -> {
            try {
                helper.assertTrue(husk.isDeadOrDying(), "Der Untote lebt noch");
                helper.assertTrue(done(player, "kingdoms/silver_hunt"), "Kein „Silber gegen die Nacht“");
                husk.discard();
                helper.succeed();
            } finally {
                leave(player);
            }
        });
    }
}
