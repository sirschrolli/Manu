package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.dragon.DragonBreed;
import io.github.sirschrolli.kingdomsatwar.dragon.DragonCharacter;
import io.github.sirschrolli.kingdomsatwar.dragon.DragonType;
import io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonEntity;
import io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonMenu;
import io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonStage;
import io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonStunt;
import io.github.sirschrolli.kingdomsatwar.entity.dragon.Perch;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierType;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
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
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/** Was ein Drache trägt und wie er zuschlägt (seit 2.0): Sattel für zwei, Satteltaschen, das Drachenfenster, Biss, Pranke und Schwanz. */
final class DragonGearGameTests {
    private static final Identifier TOWN = KingdomsAtWar.id("test_town");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SADDLE = test("dragon_saddle", DragonGearGameTests::saddle);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BAGS = test("dragon_bags", DragonGearGameTests::bags);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WINDOW = test("dragon_window", DragonGearGameTests::window);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BLOWS = test("dragon_blows", DragonGearGameTests::blows);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PYGMY = test("dragon_pygmy", DragonGearGameTests::pygmy);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PYGMY_FIGHT = test("dragon_pygmy_fight", DragonGearGameTests::pygmyFight);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> RARE = test("dragon_rare", DragonGearGameTests::rare);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> RARE_EGGS = test("dragon_rare_eggs", DragonGearGameTests::rareEggs);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CHARACTER = test("dragon_character", DragonGearGameTests::character);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CHARACTER_DEEDS = test("dragon_character_deeds", DragonGearGameTests::deeds);

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MARKS = test("dragon_marks", DragonGearGameTests::marks);

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> DYED = test("dragon_dyed", DragonGearGameTests::dyed);

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STUNTS = test("dragon_stunts", DragonGearGameTests::stunts);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LEAP = test("dragon_leap", DragonGearGameTests::leap);

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ROOST = test("dragon_roost", DragonGearGameTests::roost);

    private DragonGearGameTests() {}

    private static DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> test(String name, Consumer<GameTestHelper> what) {
        return ModGameTests.TEST_FUNCTIONS.register(name, () -> what);
    }

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : java.util.List.of(SADDLE, BAGS, WINDOW, BLOWS, PYGMY, PYGMY_FIGHT, RARE, RARE_EGGS, CHARACTER, CHARACTER_DEEDS, MARKS, DYED, STUNTS, LEAP, ROOST)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, TOWN, 500, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    /** Der Zwergdrache klettert auf die Schulter, geht mit, ist dort sicher und niemandem im Weg, lässt sich absetzen und kommt nach dem Laden zurück. */
    private static void pygmy(GameTestHelper helper) {
        DragonEntity dragon = dragon(helper, DragonBreed.PYGMY, DragonStage.JUVENILE);
        ServerPlayer owner = player(helper, dragon);
        ServerLevel level = helper.getLevel();
        dragon.setNoAi(false);
        dragon.tame(owner);
        helper.assertTrue(dragon.getBbWidth() < 0.6f && !dragon.rideable() && dragon.canFly(), "Ein Zwergdrache ist zu groß, zu stark oder kann nicht fliegen");
        dragon.mobInteract(owner, InteractionHand.MAIN_HAND);
        helper.assertTrue(dragon.perchedOn() == owner && Perch.on(owner) == dragon, "Er sitzt nicht auf der Schulter");
        helper.runAfterDelay(5, () -> owner.setPos(owner.getX() + 4.0, owner.getY(), owner.getZ() + 2.0));
        helper.runAfterDelay(9, () -> {
            helper.assertTrue(dragon.distanceTo(owner) < 1.7f && dragon.getY() > owner.getY() + 1.0, "Er geht nicht mit");
            helper.assertTrue(!dragon.isPickable() && !dragon.hurtServer(level, level.damageSources().inWall(), 2.0f), "Er ist im Weg oder nimmt dort oben Schaden");
            Perch.set(owner, helper.absolutePos(new BlockPos(20, TownGameTests.ground(helper) - 1, 20)), net.minecraft.core.Direction.UP);
            helper.assertTrue(!dragon.isPerched() && dragon.getMode() == DragonEntity.MODE_SIT, "Er lässt sich nicht absetzen");
            helper.assertTrue(dragon.distanceToSqr(net.minecraft.world.phys.Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(20, TownGameTests.ground(helper), 20)))) < 0.5,
                    "Er sitzt woanders");
            owner.setPos(dragon.getX() + 2.0, dragon.getY(), dragon.getZ());
            dragon.mobInteract(owner, InteractionHand.MAIN_HAND);
            TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
            dragon.saveWithoutId(out);
            DragonEntity again = ModEntities.dragonType(DragonBreed.PYGMY).create(level, EntitySpawnReason.LOAD);
            again.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), out.buildResult()));
            dragon.discard();
            helper.assertTrue(!again.isPerched(), "Er sitzt nach dem Laden in der Luft");
            again.setUUID(java.util.UUID.randomUUID());
            level.addFreshEntity(again);
            helper.succeedWhen(() -> {
                helper.assertTrue(Perch.on(owner) == again, "Nach dem Laden kommt er nicht zurück auf die Schulter");
                again.discard();
                owner.discard();
            });
        });
    }

    /** Jeder Drache hat sein Wesen, es bleibt ihm nach dem Laden, und es zeigt sich in seinen Werten. */
    private static void character(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        int[] seen = new int[DragonCharacter.values().length];
        for (int i = 0; i < 4000; i++) {
            seen[DragonCharacter.of(java.util.UUID.randomUUID()).ordinal()]++;
        }
        for (DragonCharacter character : DragonCharacter.values()) {
            helper.assertTrue(seen[character.ordinal()] > 300, character + " ist zu selten: " + seen[character.ordinal()] + " von 4000");
            DragonEntity dragon = ModEntities.dragonType(DragonBreed.EARTH).create(level, EntitySpawnReason.COMMAND);
            as(dragon, character, DragonStage.ADULT);
            helper.assertTrue(dragon.character() == character, "Er ist " + dragon.character() + " statt " + character);
            helper.assertTrue(Math.abs(dragon.getMaxHealth() - DragonBreed.EARTH.health(DragonStage.ADULT) * character.health()) < 0.01, character + ": Leben " + dragon.getMaxHealth());
            helper.assertTrue(Math.abs(dragon.getAttributeValue(Attributes.ARMOR) - DragonBreed.EARTH.armor(DragonStage.ADULT) - character.armor()) < 0.01, character + ": Rüstung");
            helper.assertTrue(Math.abs(dragon.getAttributeValue(Attributes.ATTACK_DAMAGE) - DragonBreed.EARTH.attack(DragonStage.ADULT) * character.attack()) < 0.01, character + ": Angriff");
            TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
            dragon.saveWithoutId(out);
            DragonEntity again = ModEntities.dragonType(DragonBreed.EARTH).create(level, EntitySpawnReason.LOAD);
            again.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), out.buildResult()));
            helper.assertTrue(again.character() == character && Math.abs(again.getMaxHealth() - dragon.getMaxHealth()) < 0.01 && Math.abs(again.getHealth() - dragon.getHealth()) < 0.01,
                    character + " ist nach dem Laden " + again.character() + " mit " + again.getHealth() + " von " + again.getMaxHealth());
            dragon.discard();
            again.discard();
        }
        // der gierige frisst Gold und wächst davon
        DragonEntity greedy = dragon(helper, DragonBreed.EARTH, DragonStage.JUVENILE);
        as(greedy, DragonCharacter.GREEDY, DragonStage.JUVENILE);
        ServerPlayer owner = player(helper, greedy);
        greedy.tame(owner);
        float before = greedy.getGrowthProgress();
        owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GOLD_INGOT));
        greedy.mobInteract(owner, InteractionHand.MAIN_HAND);
        helper.assertTrue(owner.getMainHandItem().isEmpty() && greedy.getGrowthProgress() > before, "Er verschmäht das Gold");
        greedy.discard();
        owner.discard();
        helper.succeed();
    }

    /** Der sanfte wärmt seinen verletzten Herrn, der verspielte bringt etwas mit, der wachsame zeigt den Creeper. */
    private static void deeds(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        DragonEntity dragon = dragon(helper, DragonBreed.EARTH, DragonStage.JUVENILE);
        as(dragon, DragonCharacter.GENTLE, DragonStage.JUVENILE);
        ServerPlayer owner = player(helper, dragon);
        dragon.tame(owner);
        owner.setHealth(4.0f);
        dragon.wakeTraits();
        helper.runAfterDelay(30, () -> {
            helper.assertTrue(owner.hasEffect(net.minecraft.world.effect.MobEffects.REGENERATION), "Der sanfte Drache wärmt ihn nicht");
            owner.setHealth(owner.getMaxHealth());
            as(dragon, DragonCharacter.PLAYFUL, DragonStage.JUVENILE);
            dragon.wakeTraits();
        });
        boolean[] brought = {false};
        helper.onEachTick(() -> brought[0] |= !level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, dragon.getBoundingBox().inflate(6.0)).isEmpty());
        net.minecraft.world.entity.monster.Creeper[] creeper = new net.minecraft.world.entity.monster.Creeper[1];
        helper.runAfterDelay(60, () -> {
            helper.assertTrue(brought[0], "Der verspielte Drache bringt nichts mit");
            as(dragon, DragonCharacter.WATCHFUL, DragonStage.JUVENILE);
            creeper[0] = net.minecraft.world.entity.EntityTypes.CREEPER.create(level, EntitySpawnReason.COMMAND);
            creeper[0].setNoAi(true);
            creeper[0].snapTo(owner.getX() + 7.0, owner.getY(), owner.getZ(), 0.0f, 0.0f);
            level.addFreshEntity(creeper[0]);
            dragon.wakeTraits();
        });
        helper.runAfterDelay(90, () -> {
            // (aus dem Creeper kann beim Erscheinen eine der wilden Arten geworden sein)
            var near = level.getEntitiesOfClass(net.minecraft.world.entity.monster.Creeper.class, owner.getBoundingBox().inflate(12.0));
            helper.assertTrue(near.stream().anyMatch(c -> c.hasEffect(net.minecraft.world.effect.MobEffects.GLOWING)), "Der wachsame Drache sieht den Creeper nicht (" + near.size() + " da)");
            near.forEach(net.minecraft.world.entity.Entity::discard);
            dragon.discard();
            owner.discard();
            helper.succeed();
        });
    }

    /** Wer knapp davonkommt, behält eine Narbe; für jeden Boss ein Ring; beides übersteht das Laden. */
    private static void marks(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        DragonEntity dragon = dragon(helper, DragonBreed.LIGHTNING, DragonStage.ADULT);
        dragon.setNoAi(false);
        dragon.setTame(true, false);
        helper.assertTrue(dragon.scars() == 0 && dragon.rings() == 0, "Er kommt schon gezeichnet zur Welt");
        dragon.setHealth(dragon.getMaxHealth() * 0.08f);
        helper.runAfterDelay(4, () -> dragon.setHealth(dragon.getMaxHealth()));
        helper.runAfterDelay(8, () -> {
            helper.assertTrue(dragon.scars() == 1, "Er hat " + dragon.scars() + " Narben statt einer");
            var pyrrhon = ModEntities.PYRRHON.get().create(level, EntitySpawnReason.COMMAND);
            var nyxar = ModEntities.NYXAR.get().create(level, EntitySpawnReason.COMMAND);
            helper.assertTrue(dragon.marks().honour(pyrrhon) && dragon.marks().honour(nyxar) && !dragon.marks().honour(pyrrhon), "Ein Boss zählt zweimal oder gar nicht");
            helper.assertTrue(dragon.rings() == 2, "Er trägt " + dragon.rings() + " Ringe statt zwei");
            TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
            dragon.saveWithoutId(out);
            DragonEntity again = ModEntities.dragonType(DragonBreed.LIGHTNING).create(level, EntitySpawnReason.LOAD);
            again.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), out.buildResult()));
            helper.assertTrue(again.scars() == 1 && again.rings() == 2 && !again.marks().honour(nyxar), "Nach dem Laden sind Narben oder Ringe weg");
            pyrrhon.discard();
            nyxar.discard();
            again.discard();
            dragon.discard();
            helper.succeed();
        });
    }

    /** Ein großer Drache braucht mehr Farbstoff als ein kleiner; die Farbe bleibt nach dem Laden, und Wasser wäscht sie ab. */
    private static void dyed(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        DragonEntity dragon = dragon(helper, DragonBreed.FIRE, DragonStage.ADULT);
        ServerPlayer owner = player(helper, dragon);
        dragon.tame(owner);
        owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DYE.blue(), 2));
        dragon.mobInteract(owner, InteractionHand.MAIN_HAND);
        helper.assertTrue(dragon.dye() == null && owner.getMainHandItem().getCount() == 2, "Zwei Farbstoffe reichen für einen ausgewachsenen Drachen");
        owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DYE.blue(), 9));
        dragon.mobInteract(owner, InteractionHand.MAIN_HAND);
        helper.assertTrue(dragon.dye() == net.minecraft.world.item.DyeColor.BLUE && owner.getMainHandItem().getCount() == 9 - dragon.dyeNeeded(), "Er ist nicht blau, sondern " + dragon.dye());
        TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
        dragon.saveWithoutId(out);
        DragonEntity again = ModEntities.dragonType(DragonBreed.FIRE).create(level, EntitySpawnReason.LOAD);
        again.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), out.buildResult()));
        helper.assertTrue(again.dye() == net.minecraft.world.item.DyeColor.BLUE, "Nach dem Laden ist die Farbe weg");
        again.discard();
        owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WATER_BUCKET));
        dragon.mobInteract(owner, InteractionHand.MAIN_HAND);
        helper.assertTrue(dragon.dye() == null && owner.getMainHandItem().is(Items.BUCKET), "Die Farbe geht nicht ab");
        dragon.discard();
        owner.discard();
        helper.succeed();
    }

    private static DragonEntity airborne(GameTestHelper helper, DragonBreed breed, double high) {
        DragonEntity dragon = dragon(helper, breed, DragonStage.ADULT);
        dragon.setNoAi(false);
        dragon.removeAllGoals(goal -> true);
        dragon.setPos(dragon.getX(), dragon.getY() + high, dragon.getZ());
        dragon.setFlying(true);
        return dragon;
    }

    /** Looping: hinauf, rücklings hinüber und wieder dort heraus, wo er begann. Kehre: Danach fliegt er höher und andersherum. Rolle: zur Seite, und Pfeile gehen daneben. */
    private static void stunts(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        DragonEntity dragon = airborne(helper, DragonBreed.LIGHTNING, 14.0);
        double[] top = {0.0};
        double y = dragon.getY();
        dragon.setDeltaMovement(0.0, 0.0, 0.7);
        helper.assertTrue(dragon.flight().begin(DragonStunt.LOOP) && !dragon.flight().begin(DragonStunt.TURN), "Er beginnt keinen Looping oder zwei Kunststücke zugleich");
        helper.onEachTick(() -> top[0] = Math.max(top[0], dragon.getY() - y));
        helper.runAfterDelay(20, () -> helper.assertTrue(dragon.flight().over(0.0f) > 2.6f && dragon.flight().over(0.0f) < 4.2f, "In der Mitte liegt er nicht auf dem Rücken: " + dragon.flight().over(0.0f)));
        helper.runAfterDelay(41, () -> {
            helper.assertTrue(dragon.flight().stunt() == null && top[0] > 5.0 && Math.abs(dragon.getY() - y) < 2.5, "Der Looping geht nicht auf: höchstens " + top[0] + ", am Ende " + (dragon.getY() - y));
            helper.assertTrue(dragon.flight().breath() < 90.0f, "Es kostet keine Puste");
        });
        double[] at = new double[2];
        helper.runAfterDelay(60, () -> {
            dragon.setYRot(0.0f);
            at[0] = dragon.getY();
            helper.assertTrue(dragon.flight().begin(DragonStunt.TURN), "Er macht keine Kehre (Puste " + dragon.flight().breath() + ")");
        });
        helper.runAfterDelay(92, () -> {
            helper.assertTrue(Math.abs(net.minecraft.util.Mth.wrapDegrees(dragon.getYRot() - 180.0f)) < 25.0f, "Nach der Kehre schaut er nach " + dragon.getYRot());
            helper.assertTrue(dragon.getY() > at[0] + 2.0, "Die Kehre bringt ihn nicht höher: " + (dragon.getY() - at[0]));
            dragon.setYRot(0.0f);
            dragon.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        });
        helper.runAfterDelay(200, () -> {
            // (ohne Ziel ist er inzwischen gelandet: noch einmal hinauf)
            dragon.setPos(dragon.getX(), y, dragon.getZ());
            dragon.setFlying(true);
            at[1] = dragon.getX();
            helper.assertTrue(dragon.flight().begin(DragonStunt.ROLL_LEFT), "Er rollt nicht (Puste " + dragon.flight().breath() + ")");
        });
        helper.runAfterDelay(206, () -> {
            var arrow = net.minecraft.world.entity.EntityTypes.ARROW.create(level, EntitySpawnReason.COMMAND);
            float before = dragon.getHealth();
            dragon.hurtServer(level, level.damageSources().arrow(arrow, null), 6.0f);
            helper.assertTrue(dragon.getHealth() == before, "In der Rolle trifft ihn ein Pfeil");
            arrow.discard();
        });
        helper.runAfterDelay(222, () -> {
            helper.assertTrue(dragon.getX() > at[1] + 4.0, "Die Rolle nach links trägt ihn nicht zur Seite: " + (dragon.getX() - at[1]));
            dragon.discard();
            helper.succeed();
        });
    }

    /** Wer abspringt, trifft im Fallen härter und fällt weich; wer ruft, sitzt wieder im Sattel, bevor er unten ist. */
    private static void leap(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        DragonEntity dragon = airborne(helper, DragonBreed.EARTH, 26.0);
        ServerPlayer owner = player(helper, dragon);
        dragon.tame(owner);
        owner.setPos(dragon.getX(), dragon.getY() + 3.0, dragon.getZ());
        helper.assertTrue(owner.startRiding(dragon), "Er sitzt nicht auf");
        owner.stopRiding();
        helper.assertTrue(io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonLeap.leaping(owner), "Der Sprung aus der Höhe zählt nicht");
        double[] down = {0.0, 0.0};
        int[] phase = {0};
        SoldierEntity foe = foe(level, owner.getX() + 9.0, helper.absolutePos(new BlockPos(0, TownGameTests.ground(helper), 0)).getY(), owner.getZ());
        foe.getAttribute(Attributes.MAX_HEALTH).setBaseValue(400.0);
        foe.setHealth(400.0f);
        helper.onEachTick(() -> {
            if (owner.isPassenger() || owner.isRemoved()) {
                return;
            }
            // (ein Testspieler fällt nicht von selbst)
            down[0] = Math.min(1.6, down[0] + 0.08);
            owner.setPos(owner.getX(), owner.getY() - down[0], owner.getZ());
            owner.setDeltaMovement(0.0, -down[0], 0.0);
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.tick.PlayerTickEvent.Post(owner));
            if (phase[0] == 0 && owner.getY() < foe.getY() + 14.0) {
                phase[0] = 1;
                foe.hurtServer(level, level.damageSources().playerAttack(owner), 10.0f);
                down[1] = 400.0f - foe.getHealth();
                foe.discard();
                io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonLeap.call(owner);
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(phase[0] == 1 && owner.getVehicle() == dragon, "Er fängt ihn nicht auf (Abstand " + dragon.distanceTo(owner) + ", Phase " + phase[0] + ")");
            helper.assertTrue(owner.getY() > foe.getY() + 0.5, "Erst am Boden fängt er ihn auf");
            helper.assertTrue(down[1] > 0.0, "Der Hieb aus dem Fall trifft nicht");
            dragon.discard();
            owner.discard();
        });
    }

    /** Am Drachenhorst: Drachen erholen sich, mit Pfleger doppelt so gut, jedes Ei brütet, und der Pfleger geht zu ihnen und füttert sie. */
    private static void roost(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TownGameTests.clearTowns(level.getServer());
        DragonEntity dragon = dragon(helper, DragonBreed.EARTH, DragonStage.JUVENILE);
        ServerPlayer owner = player(helper, dragon);
        dragon.tame(owner);
        BlockPos ground = helper.absolutePos(new BlockPos(24, TownGameTests.ground(helper), 24));
        var town = TownGameTests.found(helper, owner, new BlockPos(24, TownGameTests.ground(helper), 24));
        var roost = new io.github.sirschrolli.kingdomsatwar.economy.town.Town.Building(io.github.sirschrolli.kingdomsatwar.economy.town.BuildingType.DRAGON_ROOST, ground.offset(-6, 0, 6),
                Rotation.NONE);
        BlockPos nest = ground.offset(6, 0, 4);
        var egg = io.github.sirschrolli.kingdomsatwar.registry.ModBlocks.dragonEgg(DragonBreed.WATER);
        helper.assertTrue(io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonRoost.care(level, nest) == 0 && !egg.canIncubate(level, nest, egg.defaultBlockState()), "Ohne Horst gibt es Pflege");
        town.addBuilding(roost);
        helper.assertTrue(io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonRoost.care(level, nest) == 1, "Der Horst wirkt nicht");
        helper.assertTrue(!egg.canIncubate(level, nest, egg.defaultBlockState()), "Ohne Pfleger brütet ein Wasserei im Trockenen");
        dragon.setNoAi(false);
        dragon.removeAllGoals(goal -> true);
        dragon.setInSittingPose(true);
        dragon.setHealth(dragon.getMaxHealth() * 0.5f);
        float[] health = {dragon.getHealth(), 0.0f};
        helper.runAfterDelay(121, () -> {
            health[1] = dragon.getHealth() - health[0];
            helper.assertTrue(health[1] > 0.0f, "Er erholt sich am Horst nicht");
            // (ein anderer Test kann inzwischen alle Siedlungen gelöscht haben: darum hier noch einmal gründen)
            TownGameTests.clearTowns(level.getServer());
            var home = TownGameTests.found(helper, owner, new BlockPos(24, TownGameTests.ground(helper), 24));
            home.addBuilding(roost);
            var keeper = io.github.sirschrolli.kingdomsatwar.economy.town.TownManager.spawnCitizen(level, home, io.github.sirschrolli.kingdomsatwar.economy.town.Profession.DRAGON_KEEPER);
            helper.assertTrue(keeper != null && home.workers(roost.origin()) == 1, "Der Pfleger findet keine Arbeit am Horst");
            helper.assertTrue(io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonRoost.care(level, nest) == 2 && egg.canIncubate(level, nest, egg.defaultBlockState()), "Mit Pfleger brütet das Ei nicht");
            keeper.discard();
            dragon.discard();
            owner.discard();
            TownGameTests.clearTowns(level.getServer());
            helper.succeed();
        });
    }

    /** Gibt ihm eine Kennung, zu der dieses Wesen gehört. */
    private static void as(DragonEntity dragon, DragonCharacter character, DragonStage stage) {
        java.util.UUID id = java.util.UUID.randomUUID();
        while (DragonCharacter.of(id) != character) {
            id = java.util.UUID.randomUUID();
        }
        dragon.setUUID(id);
        dragon.applyStage(stage, true);
    }

    /** Ein Ritter ohne Herrn, der nur dasteht. */
    private static SoldierEntity foe(ServerLevel level, double x, double y, double z) {
        SoldierEntity foe = ModEntities.SOLDIERS.get(SoldierType.KNIGHT).get().create(level, EntitySpawnReason.COMMAND);
        foe.snapTo(x, y, z, 180.0f, 0.0f);
        foe.setNoAi(true);
        foe.setPersistenceRequired();
        level.addFreshEntity(foe);
        return foe;
    }

    /** Greift etwas seinen Herrn an, springt er herunter, kämpft und kommt danach von selbst zurück. */
    private static void pygmyFight(GameTestHelper helper) {
        DragonEntity dragon = dragon(helper, DragonBreed.PYGMY, DragonStage.ADULT);
        ServerPlayer owner = player(helper, dragon);
        ServerLevel level = helper.getLevel();
        dragon.setNoAi(false);
        dragon.tame(owner);
        dragon.mobInteract(owner, InteractionHand.MAIN_HAND);
        helper.assertTrue(dragon.isPerched(), "Er sitzt nicht auf der Schulter");
        SoldierEntity foe = foe(level, owner.getX() + 5.0, owner.getY(), owner.getZ());
        float full = foe.getHealth();
        boolean[] left = {false};
        helper.runAfterDelay(4, () -> dragon.setTarget(foe));
        helper.onEachTick(() -> {
            left[0] |= !dragon.isPerched();
            if (foe.isAlive() && foe.getHealth() < full - 0.5f) {
                foe.discard();
                dragon.setTarget(null);
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(left[0], "Er bleibt sitzen, obwohl sein Herr einen Gegner hat");
            helper.assertTrue(foe.isRemoved(), "Er trifft den Gegner nicht (Leben " + foe.getHealth() + ", Abstand " + dragon.distanceTo(foe) + ")");
            helper.assertTrue(dragon.isPerched(), "Nach dem Kampf kommt er nicht zurück (Abstand " + dragon.distanceTo(owner) + ")");
            dragon.discard();
            owner.discard();
        });
    }

    /** Die seltenen Drachen: Größe, Leben, Panzer, Odem. */
    private static void rare(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        for (DragonBreed breed : DragonBreed.values()) {
            if (!breed.rare()) {
                continue;
            }
            DragonEntity dragon = ModEntities.dragonType(breed).create(level, EntitySpawnReason.COMMAND);
            helper.assertTrue(dragon.getBreed() == breed && dragon.getStage() == DragonStage.HATCHLING, breed + ": falsche Art");
            for (DragonStage stage : DragonStage.values()) {
                dragon.applyStage(stage, true);
                helper.assertTrue(Math.abs(dragon.getMaxHealth() - breed.health(stage) * dragon.character().health()) < 0.01, breed + ": Leben " + dragon.getMaxHealth());
                helper.assertTrue(Math.abs(dragon.getScale() - breed.size(stage)) < 0.001, breed + ": Größe " + dragon.getScale());
            }
            helper.assertTrue(dragon.rideable() == (breed != DragonBreed.PYGMY), breed + ": Reiten");
            dragon.discard();
        }
        // der Knochendrache zehrt, der Kristalldrache geht durch die Rüstung
        breath(helper, DragonBreed.BONE, (dragon, foe) ->
                helper.assertTrue(foe.hasEffect(net.minecraft.world.effect.MobEffects.WITHER), "Der Seelenodem zehrt nicht"));
        helper.runAfterDelay(70, () -> breath(helper, DragonBreed.CRYSTAL, (dragon, foe) -> {
            double each = dragon.getAttributeValue(Attributes.ATTACK_DAMAGE) * 0.35 * 0.9;
            helper.assertTrue(400.0f - foe.getHealth() > each * 2.5, "Der Splitterodem bleibt in der Rüstung stecken: " + (400.0f - foe.getHealth()) + " statt je " + each);
            helper.runAfterDelay(5, helper::succeed);
        }));
    }

    /** Ein Drache dieser Art speit auf einen schwer gepanzerten Ritter; danach wird nachgesehen. */
    private static void breath(GameTestHelper helper, DragonBreed breed, java.util.function.BiConsumer<DragonEntity, SoldierEntity> check) {
        ServerLevel level = helper.getLevel();
        DragonEntity dragon = dragon(helper, breed, DragonStage.ADULT);
        SoldierEntity foe = foe(level, dragon.getX(), dragon.getY(), dragon.getZ() + 10.0);
        foe.getAttribute(Attributes.MAX_HEALTH).setBaseValue(400.0);
        foe.setHealth(400.0f);
        foe.getAttribute(Attributes.ARMOR).setBaseValue(30.0);
        helper.runAfterDelay(3, () -> helper.assertTrue(dragon.startBreath(foe.getEyePosition().subtract(dragon.headPosition()).normalize()), breed + ": speit nicht"));
        helper.runAfterDelay(55, () -> {
            helper.assertTrue(foe.getHealth() < 400.0f, breed + ": Der Odem trifft nicht");
            check.accept(dragon, foe);
            foe.discard();
            dragon.discard();
        });
    }

    /** Jedes seltene Ei weiß, was darin steckt, und braucht seinen eigenen Platz zum Ausbrüten. */
    private static void rareEggs(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        TownGameTests.clearArea(helper);
        BlockPos at = helper.absolutePos(new BlockPos(24, TownGameTests.ground(helper) + 1, 20));
        for (DragonBreed breed : DragonBreed.values()) {
            if (!breed.rare()) {
                continue;
            }
            var egg = io.github.sirschrolli.kingdomsatwar.registry.ModBlocks.dragonEgg(breed);
            helper.assertTrue(egg.getBreed() == breed, breed + ": falsches Ei");
            level.setBlockAndUpdate(at, egg.defaultBlockState());
            helper.assertTrue(!egg.canIncubate(level, at, level.getBlockState(at)), breed + ": brütet auf nacktem Boden");
            java.util.List<BlockPos> around = java.util.List.of(at.east(), at.west());
            level.setBlockAndUpdate(around.get(0), (switch (breed) {
                case CRYSTAL -> net.minecraft.world.level.block.Blocks.AMETHYST_BLOCK;
                case BONE -> net.minecraft.world.level.block.Blocks.SOUL_LANTERN;
                case TWIN -> net.minecraft.world.level.block.Blocks.MAGMA_BLOCK;
                default -> net.minecraft.world.level.block.Blocks.GLOWSTONE;
            }).defaultBlockState());
            if (breed == DragonBreed.TWIN) {
                helper.assertTrue(!egg.canIncubate(level, at, level.getBlockState(at)), "Das Zwillingsei brütet auch ohne Eis");
                level.setBlockAndUpdate(around.get(1), net.minecraft.world.level.block.Blocks.PACKED_ICE.defaultBlockState());
            } else if (breed == DragonBreed.PYGMY) {
                level.setBlockAndUpdate(at.west().below(), net.minecraft.world.level.block.Blocks.GRASS_BLOCK.defaultBlockState());
                level.setBlockAndUpdate(around.get(1), net.minecraft.world.level.block.Blocks.POPPY.defaultBlockState());
            }
            if (breed != DragonBreed.PYGMY) {                                             // (das Licht kommt erst einen Tick später an)
                helper.assertTrue(egg.canIncubate(level, at, level.getBlockState(at)), breed + ": brütet nicht am rechten Ort");
            }
            around.forEach(p -> level.setBlockAndUpdate(p, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState()));
        }
        level.setBlockAndUpdate(at, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
        helper.succeed();
    }

    private static DragonEntity dragon(GameTestHelper helper, DragonStage stage) {
        return dragon(helper, DragonBreed.ICE, stage);
    }

    private static DragonEntity dragon(GameTestHelper helper, DragonBreed breed, DragonStage stage) {
        ServerLevel level = helper.getLevel();
        TownGameTests.clearArea(helper);
        BlockPos at = helper.absolutePos(new BlockPos(24, TownGameTests.ground(helper), 20));
        DragonEntity dragon = ModEntities.dragonType(breed).create(level, EntitySpawnReason.COMMAND);
        dragon.applyStage(stage, true);
        dragon.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0.0f, 0.0f);
        dragon.setYBodyRot(0.0f);
        dragon.setYHeadRot(0.0f);
        dragon.setNoAi(true);
        dragon.setPersistenceRequired();
        level.addFreshEntity(dragon);
        return dragon;
    }

    private static ServerPlayer player(GameTestHelper helper, DragonEntity near) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        player.connection.markClientLoaded();
        player.setPos(near.getX() + 3.0, near.getY(), near.getZ());
        return player;
    }

    /** Auf den Rücken passt nur einer, mit Drachensattel passen zwei: vorn der Herr, dahinter sein Freund. Ein gewöhnlicher Sattel passt nicht. */
    private static void saddle(GameTestHelper helper) {
        DragonEntity dragon = dragon(helper, DragonStage.ADULT);
        ServerPlayer owner = player(helper, dragon);
        ServerPlayer friend = player(helper, dragon);
        try {
            dragon.tame(owner);
            owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SADDLE));
            dragon.mobInteract(owner, InteractionHand.MAIN_HAND);
            helper.assertTrue(!dragon.isSaddled(), "Ein Pferdesattel passt auf den Drachen");
            owner.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            dragon.mobInteract(owner, InteractionHand.MAIN_HAND);
            helper.assertTrue(owner.getVehicle() == dragon, "Der Herr sitzt nicht auf");
            dragon.mobInteract(friend, InteractionHand.MAIN_HAND);
            helper.assertTrue(friend.getVehicle() == null, "Ohne Sattel ist Platz für zwei");
            owner.stopRiding();
            owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.DRAGON_SADDLE.get()));
            dragon.mobInteract(owner, InteractionHand.MAIN_HAND);
            helper.assertTrue(dragon.isSaddled() && owner.getMainHandItem().isEmpty(), "Der Drachensattel liegt nicht auf");
            dragon.mobInteract(friend, InteractionHand.MAIN_HAND);
            helper.assertTrue(friend.getVehicle() == null, "Der Freund fliegt ohne den Herrn los");
            dragon.mobInteract(owner, InteractionHand.MAIN_HAND);
            dragon.mobInteract(friend, InteractionHand.MAIN_HAND);
            helper.assertTrue(owner.getVehicle() == dragon && friend.getVehicle() == dragon, "Mit Sattel sitzen nicht beide auf");
            helper.assertTrue(dragon.getControllingPassenger() == owner, "Der Falsche lenkt");
            dragon.positionRider(owner);
            dragon.positionRider(friend);
            helper.assertTrue(owner.getZ() > friend.getZ() + 0.5 && friend.getY() > dragon.getY() + 1.8, "Der Freund sitzt nicht hinter dem Herrn");
            helper.succeed();
        } finally {
            owner.stopRiding();
            friend.stopRiding();
            owner.discard();
            friend.discard();
        }
    }

    /** Satteltaschen brauchen einen Sattel, ihr Inhalt übersteht Speichern und Laden, und die Schere löst sie samt Inhalt. */
    private static void bags(GameTestHelper helper) {
        DragonEntity dragon = dragon(helper, DragonStage.ADULT);
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = player(helper, dragon);
        try {
            dragon.tame(owner);
            owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.DRAGON_SADDLEBAGS.get()));
            dragon.mobInteract(owner, InteractionHand.MAIN_HAND);
            helper.assertTrue(!dragon.hasBags() && !owner.getMainHandItem().isEmpty(), "Taschen ohne Sattel");
            dragon.setItemSlot(EquipmentSlot.SADDLE, new ItemStack(ModItems.DRAGON_SADDLE.get()));
            dragon.mobInteract(owner, InteractionHand.MAIN_HAND);
            helper.assertTrue(dragon.hasBags() && owner.getMainHandItem().isEmpty(), "Die Taschen hängen nicht am Sattel");
            dragon.bags().setItem(4, new ItemStack(Items.DIAMOND, 7));
            TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
            dragon.saveWithoutId(out);
            DragonEntity loaded = ModEntities.DRAGONS.get(DragonType.ICE).get().create(level, EntitySpawnReason.COMMAND);
            loaded.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), out.buildResult()));
            helper.assertTrue(loaded.hasBags() && loaded.isSaddled() && loaded.bags().getItem(4).is(Items.DIAMOND) && loaded.bags().getItem(4).getCount() == 7,
                    "Nach dem Laden fehlt etwas aus den Taschen");
            loaded.discard();
            owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SHEARS));
            dragon.mobInteract(owner, InteractionHand.MAIN_HAND);
            helper.assertTrue(!dragon.hasBags() && dragon.bags().isEmpty() && dragon.isSaddled(), "Die Schere löst die Taschen nicht (oder gleich den Sattel mit)");
            int diamonds = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, dragon.getBoundingBox().inflate(4.0), e -> e.getItem().is(Items.DIAMOND))
                    .stream().mapToInt(e -> e.getItem().getCount()).sum();
            helper.assertTrue(diamonds == 7, "Der Inhalt liegt nicht am Boden: " + diamonds);
            helper.succeed();
        } finally {
            owner.discard();
        }
    }

    /** Im Drachenfenster: anlegen mit Umschalt-Klick, der Sattel bleibt, solange Taschen daran hängen, volle Taschen bleiben hängen; ein Befehl gilt nach dem Absteigen. */
    private static void window(GameTestHelper helper) {
        DragonEntity dragon = dragon(helper, DragonStage.ADULT);
        ServerPlayer owner = player(helper, dragon);
        try {
            dragon.tame(owner);
            owner.getInventory().setItem(0, new ItemStack(ModItems.DRAGON_SADDLE.get()));
            owner.getInventory().setItem(1, new ItemStack(ModItems.DRAGON_SADDLEBAGS.get()));
            owner.getInventory().setItem(2, new ItemStack(ModItems.STEEL_DRAGON_ARMOR.get()));
            owner.getInventory().setItem(3, new ItemStack(Items.APPLE, 5));
            // (ein Testspieler hat keine Leitung, über die sich ein Fenster öffnen ließe)
            DragonMenu menu = DragonMenu.of(1, owner.getInventory(), dragon);
            owner.containerMenu = menu;
            int hotbar = 4 + DragonEntity.BAG_SLOTS + 27;
            for (int i = 0; i < 4; i++) {
                menu.quickMoveStack(owner, hotbar + i);
            }
            ItemStack banner = io.github.sirschrolli.kingdomsatwar.war.Realm.RABENSTEIN.banner(helper.getLevel().registryAccess());
            owner.getInventory().setItem(4, banner.copy());
            menu.quickMoveStack(owner, hotbar + 4);
            helper.assertTrue(ItemStack.isSameItemSameComponents(dragon.banner(), banner) && owner.getInventory().getItem(4).isEmpty(), "Das Banner steckt nicht am Sattel");
            TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, helper.getLevel().registryAccess());
            dragon.saveWithoutId(out);
            DragonEntity again = ModEntities.dragonType(DragonBreed.ICE).create(helper.getLevel(), EntitySpawnReason.LOAD);
            again.load(TagValueInput.create(ProblemReporter.DISCARDING, helper.getLevel().registryAccess(), out.buildResult()));
            helper.assertTrue(ItemStack.isSameItemSameComponents(again.banner(), banner), "Nach dem Laden ist das Banner weg");
            again.discard();
            menu.quickMoveStack(owner, 3);
            helper.assertTrue(dragon.banner().isEmpty() && owner.getInventory().contains(banner), "Das Banner geht nicht ab");
            helper.assertTrue(dragon.isSaddled() && dragon.hasBags() && dragon.getBodyArmorItem().is(ModItems.STEEL_DRAGON_ARMOR.get()), "Umschalt-Klick legt nicht alles an");
            helper.assertTrue(dragon.bags().countItem(Items.APPLE) == 5, "Die Äpfel liegen nicht in den Taschen");
            helper.assertTrue(!menu.getSlot(1).mayPickup(owner) && !menu.getSlot(2).mayPickup(owner), "Sattel oder volle Taschen lassen sich abnehmen");
            dragon.bags().clearContent();
            menu.quickMoveStack(owner, 2);
            helper.assertTrue(!dragon.hasBags() && owner.getInventory().countItem(ModItems.DRAGON_SADDLEBAGS.get()) == 1, "Leere Taschen gehen nicht ab");
            owner.startRiding(dragon);
            menu.clickMenuButton(owner, DragonEntity.MODE_SIT);
            helper.assertTrue(!dragon.isOrderedToSit() && dragon.wishedMode() == DragonEntity.MODE_SIT, "Er setzt sich unter seinem Reiter hin");
            owner.stopRiding();
            helper.assertTrue(dragon.getMode() == DragonEntity.MODE_SIT, "Nach dem Absteigen bleibt er nicht hier");
            helper.succeed();
        } finally {
            owner.stopRiding();
            owner.closeContainer();
            owner.discard();
        }
    }

    /** Vor ihm beißt er, dicht vor der Brust schlägt die Pranke, hinter ihm der Schwanz; getroffen wird erst nach dem Ausholen, und wer wegspringt, entgeht dem Hieb. */
    private static void blows(GameTestHelper helper) {
        DragonEntity dragon = dragon(helper, DragonStage.ADULT);
        ServerLevel level = helper.getLevel();
        SoldierEntity knight = ModEntities.SOLDIERS.get(SoldierType.KNIGHT).get().create(level, EntitySpawnReason.COMMAND);
        knight.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000.0);
        knight.setHealth(1000.0f);
        knight.setNoAi(true);
        level.addFreshEntity(knight);
        double[][] at = {{0.0, 5.4}, {0.6, 2.6}, {0.8, -4.4}, {0.0, 5.4}};
        int[] lands = {5, 9, 13, 5};
        int start = 5;
        for (int i = 0; i < at.length; i++) {
            int n = i;
            helper.runAtTickTime(start, () -> {
                knight.snapTo(dragon.getX() + at[n][0], dragon.getY(), dragon.getZ() + at[n][1], 180.0f, 0.0f);
                knight.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
                knight.setHealth(1000.0f);
                knight.damageCooldownTime = 0;
                helper.assertTrue(dragon.strike(level, knight) > 0, "Hieb " + n + " erreicht ihn nicht");
                helper.assertTrue(knight.getHealth() >= 1000.0f, "Hieb " + n + " trifft ohne Ausholen");
            });
            if (n == 3) {
                helper.runAtTickTime(start + 2, () -> knight.snapTo(dragon.getX() + 9.0, dragon.getY(), dragon.getZ() + 9.0, 180.0f, 0.0f));
            }
            helper.runAtTickTime(start + lands[i] + 2, () -> helper.assertTrue(knight.getHealth() < 1000.0f == (n != 3),
                    n == 3 ? "Er trifft, obwohl das Ziel weggesprungen ist" : "Hieb " + n + " trifft nicht"));
            start += 40;
        }
        helper.runAtTickTime(start, helper::succeed);
    }
}
