package io.github.sirschrolli.kingdomsatwar.gametest;

import static io.github.sirschrolli.kingdomsatwar.gametest.BiomeBeastGameTests.cleanup;
import static io.github.sirschrolli.kingdomsatwar.gametest.BiomeBeastGameTests.expect;
import static io.github.sirschrolli.kingdomsatwar.gametest.BiomeBeastGameTests.feeder;
import static io.github.sirschrolli.kingdomsatwar.gametest.BiomeBeastGameTests.keepLoaded;
import static io.github.sirschrolli.kingdomsatwar.gametest.BiomeBeastGameTests.own;
import static io.github.sirschrolli.kingdomsatwar.gametest.BiomeBeastGameTests.pen;
import static io.github.sirschrolli.kingdomsatwar.gametest.BiomeBeastGameTests.remove;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.entity.creature.Companions;
import io.github.sirschrolli.kingdomsatwar.entity.creature.biome.CompanionBird;
import io.github.sirschrolli.kingdomsatwar.entity.creature.biome.OwlEntity;
import io.github.sirschrolli.kingdomsatwar.entity.creature.biome.RavenEntity;
import io.github.sirschrolli.kingdomsatwar.entity.creature.wild.WildFox;
import io.github.sirschrolli.kingdomsatwar.registry.BiomeBeasts;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.ModTags;
import io.github.sirschrolli.kingdomsatwar.worldgen.overworld.OverworldBiomes;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Die neuen Begleiter (2.5.4): Rabe, Eule und Fuchs – Werte und Biome, das Zähmen (aufrecht scheuen sie, geduckt fressen sie aus der
 * Hand), der Späher-Rabe, die Nachtwache der Eule, der Fuchs, der seinem Herrn vertraut, ihm folgt, die Hühner in Ruhe lässt und ihm
 * Funde bringt.
 */
public final class WildCompanionGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BASICS =
            ModGameTests.TEST_FUNCTIONS.register("wild_companion_basics", () -> WildCompanionGameTests::basics);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> RAVEN_TAME =
            ModGameTests.TEST_FUNCTIONS.register("wild_companion_raven_tame", () -> WildCompanionGameTests::ravenTaming);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> RAVEN_SCOUT =
            ModGameTests.TEST_FUNCTIONS.register("wild_companion_raven_scout", () -> WildCompanionGameTests::ravenScout);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> RAVEN_FOLLOW =
            ModGameTests.TEST_FUNCTIONS.register("wild_companion_raven_follow", () -> WildCompanionGameTests::ravenFollow);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> OWL_TAME =
            ModGameTests.TEST_FUNCTIONS.register("wild_companion_owl_tame", () -> WildCompanionGameTests::owlTaming);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> OWL_WATCH =
            ModGameTests.TEST_FUNCTIONS.register("wild_companion_owl_watch", () -> WildCompanionGameTests::owlWatch);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FOX_TAME =
            ModGameTests.TEST_FUNCTIONS.register("wild_companion_fox_tame", () -> WildCompanionGameTests::foxTaming);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FOX_FOLLOW =
            ModGameTests.TEST_FUNCTIONS.register("wild_companion_fox_follow", () -> WildCompanionGameTests::foxFollow);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FOX_FIND =
            ModGameTests.TEST_FUNCTIONS.register("wild_companion_fox_find", () -> WildCompanionGameTests::foxFind);

    private WildCompanionGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : List.of(BASICS, RAVEN_TAME, RAVEN_SCOUT, OWL_TAME, OWL_WATCH, FOX_TAME)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 200, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
        for (var test : List.of(RAVEN_FOLLOW, FOX_FOLLOW, FOX_FIND)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 900, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    // =====================================================================================
    // Grundlagen
    // =====================================================================================

    /** Rabe und Eule sind Tiere mit Beute und Spawn-Ei, mit ihren Werten, und leben in ihren Biomen (und nur dort). */
    private static void basics(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<EntityType<? extends Mob>> types = List.of(BiomeBeasts.RAVEN.get(), BiomeBeasts.OWL.get());
        double[] health = {6.0, 8.0};
        for (int i = 0; i < types.size(); i++) {
            EntityType<? extends Mob> type = types.get(i);
            String name = BuiltInRegistries.ENTITY_TYPE.getKey(type).getPath();
            helper.assertTrue(type.getCategory() == MobCategory.CREATURE, name + ": keine Tiergruppe");
            helper.assertTrue(type.getDefaultLootTable().isPresent(), name + ": keine Beute");
            helper.assertTrue(BuiltInRegistries.ITEM.containsKey(KingdomsAtWar.id(name + "_spawn_egg")), name + ": kein Spawn-Ei");
            Mob mob = own(helper, helper.spawnWithNoFreeWill(type, new BlockPos(2 + i * 3, 1, 4)));
            helper.assertTrue(Math.abs(mob.getAttributeValue(Attributes.MAX_HEALTH) - health[i]) < 1.0e-3,
                    name + ": Lebenspunkte " + mob.getAttributeValue(Attributes.MAX_HEALTH) + " statt " + health[i]);
            helper.assertTrue(mob instanceof CompanionBird bird && bird.getVariant() >= 0 && bird.getVariant() < bird.variants(),
                    name + ": keine gültige Art");
        }
        var biomes = level.registryAccess().lookupOrThrow(Registries.BIOME);
        expect(helper, biomes, Biomes.DARK_FOREST, ModTags.Biomes.HAS_RAVENS, true);
        expect(helper, biomes, Biomes.OLD_GROWTH_SPRUCE_TAIGA, ModTags.Biomes.HAS_RAVENS, true);
        expect(helper, biomes, OverworldBiomes.PRIMEVAL_FOREST, ModTags.Biomes.HAS_RAVENS, true);
        expect(helper, biomes, Biomes.PLAINS, ModTags.Biomes.HAS_RAVENS, false);
        expect(helper, biomes, Biomes.DESERT, ModTags.Biomes.HAS_RAVENS, false);
        expect(helper, biomes, Biomes.FOREST, ModTags.Biomes.HAS_OWLS, true);
        expect(helper, biomes, Biomes.SNOWY_PLAINS, ModTags.Biomes.HAS_OWLS, true);
        expect(helper, biomes, Biomes.DESERT, ModTags.Biomes.HAS_OWLS, false);
        expect(helper, biomes, Biomes.OCEAN, ModTags.Biomes.HAS_OWLS, false);
        // der Fuchs: zähmen mit rohem Hühnchen (Beeren bleiben fürs Züchten); er bringt nur Kleinkram, nie etwas Wertvolles
        helper.assertTrue(WildFox.isTreat(new ItemStack(Items.CHICKEN)), "Rohes Hühnchen zähmt den Fuchs nicht");
        helper.assertFalse(WildFox.isTreat(new ItemStack(Items.SWEET_BERRIES)), "Beeren zähmen den Fuchs");
        Set<Item> valuable = Set.of(Items.DIAMOND, Items.EMERALD, Items.GOLD_INGOT, Items.IRON_INGOT, Items.NETHERITE_SCRAP);
        int nuggets = 0;
        for (int i = 0; i < 2000; i++) {
            ItemStack find = WildFox.rollFind(level.getRandom());
            helper.assertTrue(find.getCount() == 1 && !valuable.contains(find.getItem()), "Ein zu wertvoller Fund: " + find);
            helper.assertFalse(find.has(net.minecraft.core.component.DataComponents.FOOD), "Ein Fund zum Essen (den fräße er selbst): " + find);
            nuggets += find.is(Items.GOLD_NUGGET) ? 1 : 0;
        }
        helper.assertTrue(nuggets < 100, "Zu oft Gold: " + nuggets + " von 2000");
        cleanup(helper);
        helper.succeed();
    }

    // =====================================================================================
    // Rabe
    // =====================================================================================

    /**
     * Rabe zähmen: Wer aufrecht kommt, vor dem fliegt er auf (das Gold bleibt in der Hand); geduckt nimmt er Goldklümpchen aus der Hand
     * und nimmt den Spender bald als Herrn an – mit mehr Leben, und er setzt sich.
     */
    private static void ravenTaming(GameTestHelper helper) {
        tameBird(helper, BiomeBeasts.RAVEN.get(), Items.GOLD_NUGGET, 12.0f);
    }

    private static void tameBird(GameTestHelper helper, EntityType<? extends CompanionBird> type, Item food, float tameHealth) {
        pen(helper, Blocks.GRASS_BLOCK);
        CompanionBird bird = own(helper, helper.spawnWithNoFreeWill(type, new BlockPos(4, 1, 5)));
        bird.setAge(0);
        ServerPlayer owner = feeder(helper, new BlockPos(4, 1, 3), 0.0f);
        owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(food, 4));
        bird.mobInteract(owner, InteractionHand.MAIN_HAND);
        helper.assertTrue(owner.getMainHandItem().getCount() == 4, "Aufrecht frisst er doch aus der Hand");
        helper.assertTrue(bird.isFlying(), "Aufrecht fliegt er nicht auf");
        helper.assertFalse(bird.isTame(), "Aufrecht ist er gleich zahm");
        bird.land();
        owner.setShiftKeyDown(true);
        for (int i = 0; i < 120 && !bird.isTame(); i++) {
            owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(food, 4));
            bird.mobInteract(owner, InteractionHand.MAIN_HAND);
            helper.assertTrue(owner.getMainHandItem().getCount() == 3, "Geduckt frisst er nicht aus der Hand");
        }
        helper.assertTrue(bird.isTame() && bird.isOwnedBy(owner), "Er lässt sich nicht zähmen");
        helper.assertTrue(bird.getMaxHealth() == tameHealth, "Gezähmt hat er nicht mehr Leben: " + bird.getMaxHealth());
        helper.assertTrue(bird.isOrderedToSit(), "Gezähmt setzt er sich nicht");
        // Rechtsklick mit leerer Hand: aufstehen
        owner.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        bird.mobInteract(owner, InteractionHand.MAIN_HAND);
        helper.assertFalse(bird.isOrderedToSit(), "Auf Rechtsklick steht er nicht auf");
        remove(helper, owner);
        cleanup(helper);
        helper.succeed();
    }

    /** Der Späher: Monster nahe seinem Herrn leuchten auf (nur in Reichweite, höchstens sechs), gezähmte Tiere nicht. */
    private static void ravenScout(GameTestHelper helper) {
        pen(helper, Blocks.GRASS_BLOCK);
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = feeder(helper, new BlockPos(4, 1, 4), 0.0f);
        RavenEntity raven = own(helper, helper.spawnWithNoFreeWill(BiomeBeasts.RAVEN.get(), new BlockPos(5, 1, 4)));
        raven.setAge(0);
        raven.tame(owner);
        raven.setOrderedToSit(false);
        Mob near = own(helper, helper.spawnWithNoFreeWill(ModEntities.ZOMBIE.get(), new BlockPos(2, 1, 6)));
        Mob far = own(helper, helper.spawnWithNoFreeWill(ModEntities.ZOMBIE.get(), new BlockPos(4, 1, 4)));
        far.setPos(far.getX() + 26.0, far.getY(), far.getZ());
        WildFox pet = own(helper, helper.spawnWithNoFreeWill(ModEntities.FOX.get(), new BlockPos(6, 1, 6)));
        pet.tame(owner);
        // (Monster aus den Nachbartests können mitzählen – darum nur „mindestens einer“)
        int marked = raven.scout(level);
        helper.assertTrue(marked >= 1 && marked <= RavenEntity.MARK_MAX, "Markiert: " + marked);
        helper.assertTrue(near.hasEffect(MobEffects.GLOWING), "Der nahe Zombie leuchtet nicht");
        helper.assertFalse(far.hasEffect(MobEffects.GLOWING), "Der ferne Zombie leuchtet");
        helper.assertFalse(pet.hasEffect(MobEffects.GLOWING), "Der gezähmte Fuchs leuchtet");
        // sitzend späht er nicht
        near.removeEffect(MobEffects.GLOWING);
        raven.setOrderedToSit(true);
        helper.assertTrue(raven.scout(level) == 0, "Sitzend späht er doch");
        remove(helper, owner);
        cleanup(helper);
        helper.succeed();
    }

    /** Steht sein Herr hoch oben, fliegt der gezähmte Rabe zu ihm hinauf. */
    private static void ravenFollow(GameTestHelper helper) {
        pen(helper, Blocks.GRASS_BLOCK);
        keepLoaded(helper);
        for (int y = 1; y <= 5; y++) {
            helper.setBlock(1, y, 1, Blocks.STONE);
        }
        ServerPlayer owner = feeder(helper, new BlockPos(1, 6, 1), 0.0f);
        RavenEntity raven = own(helper, helper.spawn(BiomeBeasts.RAVEN.get(), new BlockPos(6, 1, 6)));
        raven.setAge(0);
        raven.tame(owner);
        raven.setOrderedToSit(false);
        helper.succeedWhen(() -> {
            helper.assertTrue(raven.isFlying(), "Er fliegt seinem Herrn nicht nach");
            remove(helper, owner);
            cleanup(helper, raven);
        });
    }

    // =====================================================================================
    // Eule
    // =====================================================================================

    /** Eule zähmen: wie der Rabe, nur mit rohem Kaninchen. */
    private static void owlTaming(GameTestHelper helper) {
        tameBird(helper, BiomeBeasts.OWL.get(), Items.RABBIT, 16.0f);
    }

    /** Die Nachtwache: nur bei Nacht, nur gezähmt und nur in ihrer Nähe sieht ihr Herr mit ihren Augen. */
    private static void owlWatch(GameTestHelper helper) {
        pen(helper, Blocks.GRASS_BLOCK);
        ServerPlayer owner = feeder(helper, new BlockPos(4, 1, 3), 0.0f);
        OwlEntity owl = own(helper, helper.spawnWithNoFreeWill(BiomeBeasts.OWL.get(), new BlockPos(4, 1, 5)));
        owl.setAge(0);
        helper.assertFalse(owl.keepWatch(true), "Wild wacht sie für ihn");
        owl.tame(owner);
        helper.assertFalse(owl.keepWatch(false), "Bei Tag wacht sie");
        helper.assertTrue(owner.getEffect(MobEffects.NIGHT_VISION) == null, "Nachtsicht bei Tag");
        helper.assertTrue(owl.keepWatch(true), "Bei Nacht wacht sie nicht");
        var vision = owner.getEffect(MobEffects.NIGHT_VISION);
        helper.assertTrue(vision != null && vision.getDuration() > 200, "Keine (lange genug) Nachtsicht: " + vision);
        owner.removeEffect(MobEffects.NIGHT_VISION);
        owl.setPos(owl.getX() + OwlEntity.WATCH_RANGE + 4.0, owl.getY(), owl.getZ());
        helper.assertFalse(owl.keepWatch(true), "Aus der Ferne wacht sie");
        helper.assertTrue(owner.getEffect(MobEffects.NIGHT_VISION) == null, "Nachtsicht aus der Ferne");
        helper.assertTrue(owl.getMaxHeadYRot() > 100, "Den Kopf dreht sie nicht weit genug");
        remove(helper, owner);
        cleanup(helper);
        helper.succeed();
    }

    // =====================================================================================
    // Fuchs
    // =====================================================================================

    /**
     * Fuchs zähmen: aufrecht scheut er (das Hühnchen bleibt in der Hand), geduckt frisst er es und nimmt den Spender bald als Herrn an –
     * mit mehr Leben; er setzt sich, vertraut ihm wie einem Züchter (das bleibt beim Speichern), lässt die Hühner in Ruhe und wird von
     * anderen Begleitern nicht angegriffen.
     */
    private static void foxTaming(GameTestHelper helper) {
        pen(helper, Blocks.GRASS_BLOCK);
        ServerLevel level = helper.getLevel();
        WildFox fox = own(helper, helper.spawnWithNoFreeWill(ModEntities.FOX.get(), new BlockPos(4, 1, 5)));
        fox.setAge(0);
        ServerPlayer owner = feeder(helper, new BlockPos(4, 1, 3), 0.0f);
        owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.CHICKEN, 4));
        fox.mobInteract(owner, InteractionHand.MAIN_HAND);
        helper.assertTrue(owner.getMainHandItem().getCount() == 4, "Aufrecht frisst er doch aus der Hand");
        helper.assertFalse(fox.isTame(), "Aufrecht ist er gleich zahm");
        owner.setShiftKeyDown(true);
        for (int i = 0; i < 120 && !fox.isTame(); i++) {
            owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.CHICKEN, 4));
            fox.mobInteract(owner, InteractionHand.MAIN_HAND);
            helper.assertTrue(owner.getMainHandItem().getCount() == 3, "Geduckt frisst er nicht aus der Hand");
        }
        helper.assertTrue(fox.isTame() && fox.isOwnedBy(owner), "Der Fuchs lässt sich nicht zähmen");
        helper.assertTrue(fox.getMaxHealth() == (float) WildFox.TAME_HEALTH, "Gezähmt hat er nicht mehr Leben: " + fox.getMaxHealth());
        helper.assertTrue(fox.isOrderedToSit() && fox.isSitting(), "Gezähmt setzt er sich nicht");
        // Hühner lässt er in Ruhe
        Mob chicken = own(helper, helper.spawnWithNoFreeWill(ModEntities.FARM_CHICKEN.get(), new BlockPos(6, 1, 6)));
        fox.setTarget(chicken);
        helper.assertTrue(fox.getTarget() == null, "Gezähmt jagt er die Hühner");
        helper.assertFalse(Companions.wantsToAttack(fox, owner), "Andere Begleiter würden den gezähmten Fuchs angreifen");
        // Speichern und Laden: Herr, Befehl, Leben und Vertrauen bleiben
        TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
        fox.saveWithoutId(out);
        CompoundTag tag = out.buildResult();
        int[] uuid = UUIDUtil.uuidToIntArray(owner.getUUID());
        boolean trusted = tag.getList("Trusted").map(list -> list.stream()
                .anyMatch(t -> t instanceof IntArrayTag ints && Arrays.equals(ints.getAsIntArray(), uuid))).orElse(false);
        helper.assertTrue(trusted, "Er vertraut seinem Herrn nicht: " + tag.get("Trusted"));
        WildFox loaded = ModEntities.FOX.get().create(level, EntitySpawnReason.LOAD);
        loaded.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), tag));
        helper.assertTrue(loaded.isOwnedBy(owner), "Nach dem Laden gehört er niemandem");
        helper.assertTrue(loaded.isOrderedToSit(), "Nach dem Laden sitzt er nicht mehr");
        helper.assertTrue(loaded.getMaxHealth() == (float) WildFox.TAME_HEALTH, "Nach dem Laden hat er weniger Leben");
        loaded.discard();
        // ein wilder Fuchs jagt Hühner wie gewohnt
        WildFox wild = own(helper, helper.spawnWithNoFreeWill(ModEntities.FOX.get(), new BlockPos(2, 1, 2)));
        wild.setTarget(chicken);
        helper.assertTrue(wild.getTarget() == chicken, "Ein wilder Fuchs jagt keine Hühner mehr");
        remove(helper, owner);
        cleanup(helper);
        helper.succeed();
    }

    /** Ist sein Herr weit fort (hoch oben auf einer Plattform), springt der gezähmte Fuchs zu ihm. */
    private static void foxFollow(GameTestHelper helper) {
        pen(helper, Blocks.GRASS_BLOCK);
        keepLoaded(helper);
        for (int x = 1; x <= 7; x++) {
            for (int z = 1; z <= 7; z++) {
                helper.setBlock(x, 18, z, Blocks.STONE);
            }
        }
        ServerPlayer owner = feeder(helper, new BlockPos(4, 19, 4), 0.0f);
        WildFox fox = own(helper, helper.spawn(ModEntities.FOX.get(), new BlockPos(4, 1, 4)));
        fox.setAge(0);
        fox.tame(owner);
        fox.setOrderedToSit(false);
        helper.succeedWhen(() -> {
            helper.assertTrue(fox.distanceTo(owner) < 5.0, "Er folgt seinem Herrn nicht: " + fox.distanceTo(owner));
            remove(helper, owner);
            cleanup(helper, fox);
        });
    }

    /** Der Spürfuchs: er gräbt etwas aus und bringt es seinem Herrn (vor die Füße oder gleich in die Tasche). */
    private static void foxFind(GameTestHelper helper) {
        pen(helper, Blocks.GRASS_BLOCK);
        keepLoaded(helper);
        ServerPlayer owner = feeder(helper, new BlockPos(2, 1, 2), 0.0f);
        WildFox fox = own(helper, helper.spawn(ModEntities.FOX.get(), new BlockPos(6, 1, 6)));
        fox.setAge(0);
        fox.tame(owner);
        fox.setOrderedToSit(false);
        fox.findSoon();
        AABB around = new AABB(owner.blockPosition()).inflate(4.0);
        boolean[] carried = {false};
        helper.onEachTick(() -> carried[0] |= !fox.getItemBySlot(EquipmentSlot.MAINHAND).isEmpty());
        helper.succeedWhen(() -> {
            helper.assertTrue(carried[0], "Er gräbt nichts aus: Boden " + fox.onGround() + ", Ziel " + fox.getTarget() + ", Maul "
                    + fox.getItemBySlot(EquipmentSlot.MAINHAND) + ", Abstand " + fox.distanceTo(owner) + ", sitzt " + fox.isSitting()
                    + ", schläft " + fox.isSleeping() + ", Herr " + fox.presentOwner() + ", unter ihm "
                    + helper.getLevel().getBlockState(fox.blockPosition().below()) + ", Ziele " + fox.goalSelector.getAvailableGoals().stream()
                    .filter(g -> g.isRunning()).map(g -> g.getGoal().getClass().getSimpleName()).toList());
            boolean dropped = !helper.getLevel().getEntitiesOfClass(ItemEntity.class, around, item -> item.getOwner() == fox).isEmpty();
            boolean pocketed = owner.getInventory().contains(stack -> !stack.isEmpty());
            helper.assertTrue(fox.getItemBySlot(EquipmentSlot.MAINHAND).isEmpty() && (dropped || pocketed), "Er bringt den Fund nicht");
            remove(helper, owner);
            cleanup(helper, fox);
        });
    }
}
