package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.BanditEntity;
import io.github.sirschrolli.kingdomsatwar.knight.ThrowKnifeGoal;
import io.github.sirschrolli.kingdomsatwar.knight.ThrowingWeaponItem;
import io.github.sirschrolli.kingdomsatwar.knight.ThrownWeaponEntity;
import io.github.sirschrolli.kingdomsatwar.registry.Knights;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import java.util.List;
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
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Tests von Ritter und Reiter (seit 2.5): die Wurfwaffen (2.5.0) – ein Wurfmesser trifft und bleibt in der Wand stecken, wo man es
 * wieder aufhebt; der Wurfspeer fliegt erst, wenn er ausgeholt ist; die Bola fesselt; Banditen werfen Messer, die man nicht
 * aufheben kann –, die Rossharnische (2.5.1): Ein Pferd trägt sie und ist gepanzert, Färben gibt eine Schabracke, der Kessel
 * wäscht sie ab, das Schlachtross trägt Stahl mit blauer Schabracke – und der berittene Kampf (2.5.2): Die Ritterlanze trifft im
 * Galopp hart und zu Fuß nicht, hebt Reiter aus dem Sattel, trägt gefärbt einen Wimpel; der Reiterhieb; die Stechpuppe wertet,
 * kreist, schickt den Sandsack und lässt sich aufstellen und umwerfen.
 */
final class KnightGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> KNIFE =
            ModGameTests.TEST_FUNCTIONS.register("throwing_knife", () -> KnightGameTests::knife);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PICKUP =
            ModGameTests.TEST_FUNCTIONS.register("throwing_pickup", () -> KnightGameTests::pickup);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> JAVELIN =
            ModGameTests.TEST_FUNCTIONS.register("throwing_javelin", () -> KnightGameTests::javelin);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BOLA =
            ModGameTests.TEST_FUNCTIONS.register("throwing_bola", () -> KnightGameTests::bola);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BOLA_WALL =
            ModGameTests.TEST_FUNCTIONS.register("throwing_bola_wall", () -> KnightGameTests::bolaWall);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BANDIT =
            ModGameTests.TEST_FUNCTIONS.register("throwing_bandit", () -> KnightGameTests::bandit);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BARDING =
            ModGameTests.TEST_FUNCTIONS.register("barding_horse", () -> KnightGameTests::barding);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BARDING_DYE =
            ModGameTests.TEST_FUNCTIONS.register("barding_dye", () -> KnightGameTests::bardingDye);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BARDING_WASH =
            ModGameTests.TEST_FUNCTIONS.register("barding_wash", () -> KnightGameTests::bardingWash);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BARDING_WARHORSE =
            ModGameTests.TEST_FUNCTIONS.register("barding_warhorse", () -> KnightGameTests::bardingWarhorse);

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LANCE_CHARGE =
            ModGameTests.TEST_FUNCTIONS.register("lance_charge", () -> KnightGameTests::lanceCharge);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LANCE_UNHORSE =
            ModGameTests.TEST_FUNCTIONS.register("lance_unhorse", () -> KnightGameTests::lanceUnhorse);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LANCE_PENNANT =
            ModGameTests.TEST_FUNCTIONS.register("lance_pennant", () -> KnightGameTests::lancePennant);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> MOUNTED_STRIKE =
            ModGameTests.TEST_FUNCTIONS.register("mounted_strike", () -> KnightGameTests::mountedStrike);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> QUINTAIN_RATING =
            ModGameTests.TEST_FUNCTIONS.register("quintain_rating", () -> KnightGameTests::quintainRating);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> QUINTAIN_SANDBAG =
            ModGameTests.TEST_FUNCTIONS.register("quintain_sandbag", () -> KnightGameTests::quintainSandbag);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> QUINTAIN_PLACE =
            ModGameTests.TEST_FUNCTIONS.register("quintain_place", () -> KnightGameTests::quintainPlace);

    private KnightGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : List.of(KNIFE, PICKUP, JAVELIN, BOLA, BOLA_WALL, BANDIT, BARDING, BARDING_DYE, BARDING_WASH, BARDING_WARHORSE,
                LANCE_CHARGE, LANCE_UNHORSE, LANCE_PENNANT, MOUNTED_STRIKE, QUINTAIN_RATING, QUINTAIN_SANDBAG, QUINTAIN_PLACE)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 200, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    /** Ein Spieler bei {@code pos}, der auf {@code target} schaut (Augenhöhe auf Augenhöhe), mit der Waffe in der Hand. */
    private static ServerPlayer thrower(GameTestHelper helper, BlockPos pos, Vec3 target, ItemStack weapon) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        Vec3 at = helper.absoluteVec(Vec3.atBottomCenterOf(pos));
        Vec3 look = target.subtract(at.add(0.0, player.getEyeHeight(), 0.0));
        float yaw = (float) (-Math.atan2(look.x, look.z) * 180.0 / Math.PI);
        float pitch = (float) (-Math.atan2(look.y, Math.sqrt(look.x * look.x + look.z * look.z)) * 180.0 / Math.PI);
        player.snapTo(at.x, at.y, at.z, yaw, pitch);
        player.setYHeadRot(yaw);
        player.setItemInHand(InteractionHand.MAIN_HAND, weapon);
        return player;
    }

    private static void remove(GameTestHelper helper, ServerPlayer player) {
        helper.getLevel().getServer().getPlayerList().remove(player);
    }

    /** Nur das eigene Feld (die Felder der anderen Tests liegen gleich daneben). */
    private static AABB area(GameTestHelper helper) {
        return new AABB(Vec3.atLowerCornerOf(helper.absolutePos(new BlockPos(-2, -1, -2))),
                Vec3.atLowerCornerOf(helper.absolutePos(new BlockPos(11, 10, 11))));
    }

    private static void cleanup(GameTestHelper helper) {
        helper.getLevel().getEntitiesOfClass(Entity.class, area(helper), e -> !(e instanceof Player)).forEach(Entity::discard);
    }

    /** Ein Wurfmesser fliegt auf Rechtsklick (eins vom Stapel), trifft einen Zombie, und gleich darauf ruht die Hand kurz. */
    private static void knife(GameTestHelper helper) {
        Mob zombie = helper.spawnWithNoFreeWill(ModEntities.ZOMBIE.get(), new BlockPos(4, 1, 7));
        // ohne Rüstung: weder ein Helm noch die eigene Rüstung des Untoten (2 Punkte) fängt etwas ab – sonst kämen statt 4 nur 3,94 an
        // (ohne Helm brennt er bei Tag und verlor so meist mehr; nachts oder mit Helm schlug der Test fehl)
        for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            zombie.setItemSlot(slot, ItemStack.EMPTY);
        }
        zombie.getAttribute(Attributes.ARMOR).setBaseValue(0.0);
        Vec3 aim = zombie.position().add(0.0, 1.0, 0.0);
        ServerPlayer player = thrower(helper, new BlockPos(4, 1, 1), aim, new ItemStack(Knights.THROWING_KNIFE.get(), 3));
        float health = zombie.getHealth();
        player.getMainHandItem().use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        helper.assertTrue(player.getMainHandItem().getCount() == 2, "Es fliegt nicht genau ein Messer");
        helper.assertTrue(player.getCooldowns().isOnCooldown(player.getMainHandItem()), "Nach dem Wurf ruht die Hand nicht");
        List<ThrownWeaponEntity> thrown = helper.getLevel().getEntitiesOfClass(ThrownWeaponEntity.class, area(helper));
        helper.assertTrue(thrown.size() == 1 && thrown.getFirst().kind() == ThrowingWeaponItem.Kind.KNIFE && thrown.getFirst().getOwner() == player,
                "Kein Wurfmesser im Flug");
        helper.succeedWhen(() -> {
            helper.assertTrue(zombie.getHealth() <= health - ThrowingWeaponItem.Kind.KNIFE.damage + 0.01f,
                    "Das Messer trifft nicht (Leben " + zombie.getHealth() + " von " + health + ")");
            remove(helper, player);
            cleanup(helper);
        });
    }

    /** Ein Wurfbeil bleibt in der Wand stecken; wer es geworfen hat, hebt es wieder auf. */
    private static void pickup(GameTestHelper helper) {
        for (int x = 2; x <= 6; x++) {
            for (int y = 1; y <= 4; y++) {
                helper.setBlock(x, y, 7, Blocks.STONE);
            }
        }
        Vec3 aim = helper.absoluteVec(new Vec3(4.5, 2.2, 7.0));
        ServerPlayer player = thrower(helper, new BlockPos(4, 1, 3), aim, new ItemStack(Knights.THROWING_AXE.get()));
        player.getMainHandItem().use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        helper.assertTrue(player.getMainHandItem().isEmpty(), "Das Beil ist noch in der Hand");
        helper.succeedWhen(() -> {
            List<ThrownWeaponEntity> thrown = helper.getLevel().getEntitiesOfClass(ThrownWeaponEntity.class, area(helper));
            helper.assertTrue(thrown.size() == 1 && thrown.getFirst().stuck(), "Das Beil steckt nicht in der Wand");
            ThrownWeaponEntity axe = thrown.getFirst();
            helper.assertTrue(axe.pickup == AbstractArrow.Pickup.ALLOWED, "Das Beil lässt sich nicht aufheben");
            axe.playerTouch(player);
            helper.assertTrue(player.getInventory().countItem(Knights.THROWING_AXE.get()) == 1 && axe.isRemoved(),
                    "Das Beil ist nicht wieder aufgehoben");
            remove(helper, player);
            for (int x = 2; x <= 6; x++) {
                for (int y = 1; y <= 4; y++) {
                    helper.setBlock(x, y, 7, Blocks.AIR);
                }
            }
            cleanup(helper);
        });
    }

    /** Der Wurfspeer fliegt nur, wenn er lange genug ausgeholt ist – kurz ausgeholt schwächer, ganz ausgeholt mit voller Kraft. */
    private static void javelin(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Vec3 aim = helper.absoluteVec(new Vec3(4.5, 3.0, 8.5));
        ServerPlayer player = thrower(helper, new BlockPos(4, 1, 1), aim, new ItemStack(Knights.JAVELIN.get(), 3));
        ItemStack javelins = player.getMainHandItem();
        ThrowingWeaponItem item = (ThrowingWeaponItem) javelins.getItem();
        int duration = item.getUseDuration(javelins, player);
        helper.assertFalse(item.releaseUsing(javelins, level, player, duration - (ThrowingWeaponItem.CHARGE_MIN - 3)),
                "Kurz angetippt fliegt der Speer schon");
        helper.assertTrue(javelins.getCount() == 3, "Ein Speer ist fort, ohne zu fliegen");
        helper.assertTrue(item.releaseUsing(javelins, level, player, duration - ThrowingWeaponItem.CHARGE_FULL - 2), "Ganz ausgeholt fliegt der Speer nicht");
        List<ThrownWeaponEntity> thrown = level.getEntitiesOfClass(ThrownWeaponEntity.class, area(helper));
        helper.assertTrue(thrown.size() == 1 && thrown.getFirst().kind() == ThrowingWeaponItem.Kind.JAVELIN, "Kein Wurfspeer im Flug");
        double speed = thrown.getFirst().getDeltaMovement().length();
        helper.assertTrue(Math.abs(speed - ThrowingWeaponItem.Kind.JAVELIN.velocity) < 0.25, "Der Speer fliegt nicht mit voller Kraft: " + speed);
        helper.assertTrue(javelins.getCount() == 2, "Es fliegt nicht genau ein Speer");
        remove(helper, player);
        cleanup(helper);
        helper.succeed();
    }

    /**
     * Die Bola fesselt: Der Getroffene kommt kaum vom Fleck (starke Langsamkeit), die Bola hängt um seine Beine – und fällt nach ein
     * paar Sekunden ab (liegt dann am Boden) oder reißt.
     */
    private static void bola(GameTestHelper helper) {
        Mob zombie = helper.spawnWithNoFreeWill(ModEntities.ZOMBIE.get(), new BlockPos(4, 1, 6));
        Vec3 aim = zombie.position().add(0.0, 0.9, 0.0);
        ServerPlayer player = thrower(helper, new BlockPos(4, 1, 2), aim, new ItemStack(Knights.BOLA.get()));
        player.getMainHandItem().use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        ThrownWeaponEntity[] bola = new ThrownWeaponEntity[1];
        int[] waited = {0};
        helper.startSequence()
                .thenWaitUntil(() -> {
                    var slow = zombie.getEffect(MobEffects.SLOWNESS);
                    if (slow == null && ++waited[0] % 30 == 0) {
                        // jeder Wurf streut ein wenig: Ging er daneben, wirft er noch einmal
                        helper.getLevel().getEntitiesOfClass(ThrownWeaponEntity.class, area(helper)).forEach(ThrownWeaponEntity::discard);
                        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Knights.BOLA.get()));
                        player.getMainHandItem().use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
                    }
                    helper.assertTrue(slow != null && slow.getAmplifier() >= 3, "Die Bola fesselt nicht");
                    List<ThrownWeaponEntity> thrown = helper.getLevel().getEntitiesOfClass(ThrownWeaponEntity.class, area(helper));
                    helper.assertTrue(thrown.size() == 1 && thrown.getFirst().wrapped() == zombie, "Die Bola hängt nicht um die Beine");
                    helper.assertTrue(thrown.getFirst().position().distanceTo(zombie.position()) < 1.0, "Die Bola hängt nicht am Getroffenen");
                    bola[0] = thrown.getFirst();
                })
                .thenWaitUntil(() -> helper.assertTrue(bola[0].isRemoved() || (bola[0].wrapped() == null && bola[0].stuck()),
                        "Die Bola fällt nicht ab"))
                .thenExecute(() -> {
                    helper.assertTrue(bola[0].isRemoved() || bola[0].getY() < zombie.getY() + 0.3, "Die Bola liegt nicht am Boden");
                    remove(helper, player);
                    cleanup(helper);
                })
                .thenSucceed();
    }

    /** An einer Wand bleibt die Bola nicht hängen: Sie prallt ab und liegt dann am Boden. */
    private static void bolaWall(GameTestHelper helper) {
        for (int x = 2; x <= 6; x++) {
            for (int y = 1; y <= 4; y++) {
                helper.setBlock(x, y, 7, Blocks.STONE);
            }
        }
        Vec3 aim = helper.absoluteVec(new Vec3(4.5, 2.6, 7.0));
        ServerPlayer player = thrower(helper, new BlockPos(4, 1, 3), aim, new ItemStack(Knights.BOLA.get()));
        player.getMainHandItem().use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        double floor = helper.absoluteVec(new Vec3(0.0, 1.0, 0.0)).y;
        helper.succeedWhen(() -> {
            List<ThrownWeaponEntity> thrown = helper.getLevel().getEntitiesOfClass(ThrownWeaponEntity.class, area(helper));
            helper.assertTrue(thrown.size() == 1 && thrown.getFirst().stuck(), "Die Bola liegt nicht still");
            helper.assertTrue(thrown.getFirst().getY() < floor + 0.3, "Die Bola hängt an der Wand (Höhe " + (thrown.getFirst().getY() - floor) + ")");
            remove(helper, player);
            for (int x = 2; x <= 6; x++) {
                for (int y = 1; y <= 4; y++) {
                    helper.setBlock(x, y, 7, Blocks.AIR);
                }
            }
            cleanup(helper);
        });
    }

    /** Ein Bandit mit der Axt wirft Messer (er hat den Wurf im Kopf) – und die lassen sich nicht aufheben. */
    private static void bandit(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BanditEntity bandit = helper.spawn(ModEntities.BANDIT.get(), new BlockPos(4, 1, 1));
        helper.assertFalse(bandit.isArcher(), "Der Bandit ist ein Bogenschütze");
        helper.assertTrue(bandit.goalSelector.getAvailableGoals().stream().anyMatch(g -> g.getGoal() instanceof ThrowKnifeGoal),
                "Der Bandit wirft keine Messer");
        // (nah genug, dass die Streuung des Wurfs ihn nie vorbeigehen lässt – sie hängt vom Schwierigkeitsgrad ab, und den stellen
        // andere Tests um; seit 1.0 Beta 8 hier fest auf „schwer“ wie in den Tests der Kampfstile, nachdem in der CI einmal ein
        // Messer danebenging)
        level.getServer().setDifficulty(net.minecraft.world.Difficulty.HARD, true);
        Mob zombie = helper.spawnWithNoFreeWill(ModEntities.ZOMBIE.get(), new BlockPos(4, 1, 5));
        ThrownWeaponEntity knife = ThrowKnifeGoal.throwAt(level, bandit, zombie);
        helper.assertTrue(knife.pickup == AbstractArrow.Pickup.DISALLOWED, "Die Messer der Banditen lassen sich aufheben");
        helper.assertTrue(knife.getDeltaMovement().z > 1.0, "Das Messer fliegt nicht auf das Ziel zu");
        float health = zombie.getHealth();
        // (auch ein geübter Werfer verfehlt einmal – seit 1.0 Beta 16 wirft er alle zwei Sekunden das nächste)
        helper.onEachTick(() -> {
            if (helper.getTick() % 40 == 0 && bandit.isAlive() && zombie.isAlive() && zombie.getHealth() >= health) {
                ThrowKnifeGoal.throwAt(level, bandit, zombie);
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(zombie.getHealth() < health, "Das Messer des Banditen trifft nicht");
            cleanup(helper);
        });
    }

    /** Ein Pferd trägt jeden Rossharnisch der Mod im Rüstungsplatz – und ist damit so gepanzert, wie der Harnisch verspricht. */
    private static void barding(GameTestHelper helper) {
        var horse = helper.spawnWithNoFreeWill(ModEntities.FARM_HORSE.get(), new BlockPos(4, 1, 4));
        horse.setTamed(true);
        int[] armor = {6, 9, 13};
        List<net.neoforged.neoforge.registries.DeferredItem<net.minecraft.world.item.Item>> bardings = Knights.bardings();
        for (var barding : bardings) {
            helper.assertTrue(horse.isEquippableInSlot(new ItemStack(barding.get()), net.minecraft.world.entity.EquipmentSlot.BODY),
                    "Das Pferd trägt keinen " + barding.getId().getPath());
        }
        double base = horse.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR);
        int[] step = {0};
        horse.setItemSlot(net.minecraft.world.entity.EquipmentSlot.BODY, new ItemStack(bardings.getFirst().get()));
        helper.succeedWhen(() -> {
            double now = horse.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR);
            helper.assertTrue(Math.abs(now - base - armor[step[0]]) < 0.01,
                    bardings.get(step[0]).getId().getPath() + ": Rüstung " + (now - base) + " statt " + armor[step[0]]);
            if (step[0] < bardings.size() - 1) {
                step[0]++;
                horse.setItemSlot(net.minecraft.world.entity.EquipmentSlot.BODY, new ItemStack(bardings.get(step[0]).get()));
                helper.fail("weiter mit dem nächsten Harnisch");
            }
            cleanup(helper);
        });
    }

    /** Färben (in der Werkbank, wie Lederrüstung) gibt dem Rossharnisch eine Schabracke in der Farbe. */
    private static void bardingDye(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        for (var barding : Knights.bardings()) {
            net.minecraft.world.item.crafting.CraftingInput input = net.minecraft.world.item.crafting.CraftingInput.of(2, 1,
                    List.of(new ItemStack(barding.get()), new ItemStack(net.minecraft.world.item.Items.DYE.red())));
            var recipe = level.recipeAccess().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING, input, level);
            helper.assertTrue(recipe.isPresent(), barding.getId().getPath() + " lässt sich nicht färben");
            ItemStack dyed = recipe.get().value().assemble(input);
            helper.assertTrue(dyed.is(barding.get()), "Beim Färben wird aus " + barding.getId().getPath() + " etwas anderes");
            int color = io.github.sirschrolli.kingdomsatwar.knight.Bardings.caparison(dyed);
            helper.assertTrue(color >= 0 && (color >> 16 & 0xFF) > (color & 0xFF), barding.getId().getPath() + ": keine rote Schabracke (" + color + ")");
        }
        helper.assertTrue(io.github.sirschrolli.kingdomsatwar.knight.Bardings.caparison(new ItemStack(Knights.STEEL_BARDING.get())) < 0,
                "Ein ungefärbter Harnisch hat eine Schabracke");
        helper.succeed();
    }

    /** Im Wasserkessel wäscht man die Schabracke wieder ab (der Kessel verliert Wasser). */
    private static void bardingWash(GameTestHelper helper) {
        BlockPos cauldron = new BlockPos(4, 1, 4);
        helper.setBlock(cauldron, Blocks.WATER_CAULDRON.defaultBlockState().setValue(net.minecraft.world.level.block.LayeredCauldronBlock.LEVEL, 3));
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        ItemStack dyed = io.github.sirschrolli.kingdomsatwar.knight.Bardings.caparisoned(Knights.MITHRIL_BARDING.get(), 0x3355CC);
        player.setItemInHand(InteractionHand.MAIN_HAND, dyed);
        BlockPos at = helper.absolutePos(cauldron);
        var state = helper.getLevel().getBlockState(at);
        net.minecraft.core.cauldron.CauldronInteractions.WATER.get(dyed).interact(state, helper.getLevel(), at, player, InteractionHand.MAIN_HAND, dyed);
        helper.assertTrue(io.github.sirschrolli.kingdomsatwar.knight.Bardings.caparison(player.getMainHandItem()) < 0, "Die Schabracke ist nicht abgewaschen");
        helper.assertTrue(helper.getLevel().getBlockState(at).getValue(net.minecraft.world.level.block.LayeredCauldronBlock.LEVEL) == 2,
                "Der Kessel hat kein Wasser verloren");
        remove(helper, player);
        helper.setBlock(cauldron, Blocks.AIR);
        helper.succeed();
    }

    /** Das Schlachtross eines Lanzenreiters trägt Stahl und darüber die blaue Schabracke des Heeres. */
    private static void bardingWarhorse(GameTestHelper helper) {
        var knight = helper.spawnWithNoFreeWill(ModEntities.SOLDIERS.get(io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierType.KNIGHT).get(),
                new BlockPos(4, 1, 4));
        var horse = io.github.sirschrolli.kingdomsatwar.entity.soldier.Warhorse.saddleUp(helper.getLevel(), knight);
        helper.assertTrue(horse != null, "Kein Schlachtross");
        ItemStack body = horse.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.BODY);
        helper.assertTrue(body.is(Knights.STEEL_BARDING.get()), "Das Schlachtross trägt keinen Stahlharnisch");
        helper.assertTrue(io.github.sirschrolli.kingdomsatwar.knight.Bardings.caparison(body) == io.github.sirschrolli.kingdomsatwar.knight.Bardings.ARMY_BLUE,
                "Die Schabracke ist nicht blau");
        cleanup(helper);
        helper.succeed();
    }

    // =====================================================================================
    // Berittener Kampf (2.5.2)
    // =====================================================================================

    /** Ein Ziel mit viel Leben, ohne eigenen Willen (eine Mumie, wie bei den Tests der Truppen). */
    private static net.minecraft.world.entity.Mob dummy(GameTestHelper helper, Vec3 at, double health) {
        var mob = ModEntities.HUSK.get().create(helper.getLevel(), net.minecraft.world.entity.EntitySpawnReason.COMMAND);
        mob.snapTo(at.x, at.y, at.z, 180.0f, 0.0f);
        mob.setNoAi(true);
        mob.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(health);
        mob.setHealth((float) health);
        helper.getLevel().addFreshEntity(mob);
        return mob;
    }

    /** Ein Stoß der eingelegten Lanze, als ritte der Spieler mit {@code speed} Blöcken je Sekunde in Blickrichtung an. */
    private static void charge(ServerPlayer player, double speed) {
        ItemStack lance = player.getMainHandItem();
        if (!player.isUsingItem()) {
            player.startUsingItem(InteractionHand.MAIN_HAND);
        }
        Vec3 ahead = player.getLookAngle().multiply(1.0, 0.0, 1.0).normalize();
        player.setKnownMovement(ahead.scale(speed / 20.0));
        var kinetic = lance.get(net.minecraft.core.component.DataComponents.KINETIC_WEAPON);
        int used = kinetic.delayTicks() + 2;
        kinetic.damageEntities(lance, lance.getUseDuration(player) - used, player, net.minecraft.world.entity.EquipmentSlot.MAINHAND);
    }

    private static boolean done(GameTestHelper helper, ServerPlayer player, String path) {
        var holder = helper.getLevel().getServer().getAdvancements().get(KingdomsAtWar.id(path));
        return holder != null && player.getAdvancements().getOrStartProgress(holder).isDone();
    }

    /**
     * Die eingelegte Ritterlanze trifft im Galopp (12 Blöcke je Sekunde) hart – mehr als jeder Speer von Minecraft –, splittert dabei; zu
     * Fuß (5 Blöcke je Sekunde, im Sprung 7) trifft sie gar nicht.
     */
    private static void lanceCharge(GameTestHelper helper) {
        var target = dummy(helper, helper.absoluteVec(new Vec3(4.5, 1.0, 5.5)), 100.0);
        Vec3 aim = target.position().add(0.0, 1.0, 0.0);
        ServerPlayer walker = thrower(helper, new BlockPos(4, 1, 1), aim, new ItemStack(Knights.KNIGHT_LANCE.get()));
        charge(walker, 5.0);
        helper.assertTrue(target.getHealth() >= 100.0f, "Zu Fuß trifft die Lanze (Leben " + target.getHealth() + ")");
        remove(helper, walker);
        ServerPlayer jumper = thrower(helper, new BlockPos(4, 1, 1), aim, new ItemStack(Knights.KNIGHT_LANCE.get()));
        charge(jumper, 7.0);
        helper.assertTrue(target.getHealth() >= 100.0f, "Im Sprung zu Fuß trifft die Lanze (Leben " + target.getHealth() + ")");
        remove(helper, jumper);
        ServerPlayer rider = thrower(helper, new BlockPos(4, 1, 1), aim, new ItemStack(Knights.KNIGHT_LANCE.get()));
        charge(rider, 12.0);
        float dealt = 100.0f - target.getHealth();
        helper.assertTrue(dealt >= 14.0f, "Im Galopp trifft die Lanze zu schwach: " + dealt);
        helper.assertTrue(rider.getMainHandItem().getDamageValue() > 0, "Die Lanze nutzt sich nicht ab");
        // ein eiserner Speer bei gleichem Ritt trifft schwächer
        var second = dummy(helper, helper.absoluteVec(new Vec3(4.5, 1.0, 5.5)), 100.0);
        target.discard();
        ServerPlayer spearman = thrower(helper, new BlockPos(4, 1, 1), aim, new ItemStack(net.minecraft.world.item.Items.IRON_SPEAR));
        charge(spearman, 12.0);
        float spear = 100.0f - second.getHealth();
        helper.assertTrue(spear > 0.0f && dealt > spear + 2.0f, "Die Lanze trifft nicht härter als ein Speer: " + dealt + " gegen " + spear);
        remove(helper, rider);
        remove(helper, spearman);
        cleanup(helper);
        helper.succeed();
    }

    /** Wer im Sattel sitzt, fliegt hinaus, taumelt kurz, und der Ritter bekommt „Aus dem Sattel“. */
    private static void lanceUnhorse(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var horse = ModEntities.FARM_HORSE.get().create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
        Vec3 at = helper.absoluteVec(new Vec3(4.5, 1.0, 5.5));
        horse.snapTo(at.x, at.y, at.z, 180.0f, 0.0f);
        horse.setNoAi(true);
        level.addFreshEntity(horse);
        var foe = dummy(helper, at, 100.0);
        foe.startRiding(horse, true, true);
        helper.assertTrue(foe.isPassenger(), "Die Mumie sitzt nicht auf");
        ServerPlayer knight = thrower(helper, new BlockPos(4, 1, 1), foe.position().add(0.0, foe.getBbHeight() * 0.6, 0.0),
                new ItemStack(Knights.KNIGHT_LANCE.get()));
        charge(knight, 12.0);
        helper.assertTrue(!foe.isPassenger(), "Der Reiter sitzt noch im Sattel");
        helper.assertTrue(foe.hasEffect(MobEffects.SLOWNESS), "Wer aus dem Sattel fliegt, taumelt nicht");
        helper.assertTrue(done(helper, knight, "kingdoms/unhorse"), "Kein Fortschritt „Aus dem Sattel“");
        remove(helper, knight);
        cleanup(helper);
        helper.succeed();
    }

    /** Gefärbt trägt die Lanze einen Wimpel (im Kessel wieder abzuwaschen); die Lanzenreiter des Heeres tragen ihn blau. */
    private static void lancePennant(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        net.minecraft.world.item.crafting.CraftingInput input = net.minecraft.world.item.crafting.CraftingInput.of(2, 1,
                List.of(new ItemStack(Knights.KNIGHT_LANCE.get()), new ItemStack(net.minecraft.world.item.Items.DYE.green())));
        var recipe = level.recipeAccess().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING, input, level);
        helper.assertTrue(recipe.isPresent(), "Die Ritterlanze lässt sich nicht färben");
        ItemStack dyed = recipe.get().value().assemble(input);
        int color = io.github.sirschrolli.kingdomsatwar.knight.KnightLance.pennant(dyed);
        helper.assertTrue(dyed.is(Knights.KNIGHT_LANCE.get()) && color >= 0 && (color >> 8 & 0xFF) > (color >> 16 & 0xFF),
                "Kein grüner Wimpel (" + color + ")");
        helper.assertTrue(io.github.sirschrolli.kingdomsatwar.knight.KnightLance.pennant(new ItemStack(Knights.KNIGHT_LANCE.get())) < 0,
                "Eine ungefärbte Lanze hat einen Wimpel");
        // verzaubern wie ein Speer (Schärfe, Ausfall, Haltbarkeit), aber kein Speer (sie hat ihre eigene Haltung)
        ItemStack plain = new ItemStack(Knights.KNIGHT_LANCE.get());
        helper.assertTrue(plain.is(net.minecraft.tags.ItemTags.SHARP_WEAPON_ENCHANTABLE) && plain.is(net.minecraft.tags.ItemTags.LUNGE_ENCHANTABLE)
                && plain.is(net.minecraft.tags.ItemTags.DURABILITY_ENCHANTABLE) && !plain.is(net.minecraft.tags.ItemTags.SPEARS),
                "Die Ritterlanze lässt sich nicht wie ein Speer verzaubern");
        // im Kessel abwaschen
        BlockPos cauldron = new BlockPos(4, 1, 4);
        helper.setBlock(cauldron, Blocks.WATER_CAULDRON.defaultBlockState().setValue(net.minecraft.world.level.block.LayeredCauldronBlock.LEVEL, 3));
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, dyed);
        BlockPos pos = helper.absolutePos(cauldron);
        net.minecraft.core.cauldron.CauldronInteractions.WATER.get(dyed).interact(level.getBlockState(pos), level, pos, player, InteractionHand.MAIN_HAND, dyed);
        helper.assertTrue(io.github.sirschrolli.kingdomsatwar.knight.KnightLance.pennant(player.getMainHandItem()) < 0,
                "Der Wimpel ist nicht abgewaschen");
        remove(helper, player);
        helper.setBlock(cauldron, Blocks.AIR);
        // der Lanzenreiter des Heeres
        var lancer = helper.spawnWithNoFreeWill(ModEntities.SOLDIERS.get(io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierType.LANCER).get(),
                new BlockPos(6, 1, 6));
        lancer.equip();
        helper.assertTrue(io.github.sirschrolli.kingdomsatwar.knight.KnightLance.pennant(lancer.getMainHandItem())
                == io.github.sirschrolli.kingdomsatwar.knight.Bardings.ARMY_BLUE, "Der Lanzenreiter trägt keinen blauen Wimpel");
        cleanup(helper);
        helper.succeed();
    }

    /**
     * Der Reiterhieb: aus dem Sattel im Galopp trifft ein Schwert bis anderthalbfach – nicht im Schritt, nicht ohne Schwung, nicht
     * mit der Lanze und nicht zu Fuß.
     */
    private static void mountedStrike(GameTestHelper helper) {
        helper.assertTrue(io.github.sirschrolli.kingdomsatwar.knight.MountedCombat.rideMultiplier(3.0) == 1.0f, "Reiterhieb im Schritt");
        helper.assertTrue(Math.abs(io.github.sirschrolli.kingdomsatwar.knight.MountedCombat.rideMultiplier(8.0) - 1.2727f) < 0.01f,
                "Reiterhieb im Trab falsch");
        helper.assertTrue(io.github.sirschrolli.kingdomsatwar.knight.MountedCombat.rideMultiplier(20.0) == 1.5f, "Reiterhieb über anderthalbfach");
        ServerLevel level = helper.getLevel();
        var horse = ModEntities.FARM_HORSE.get().create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
        Vec3 at = helper.absoluteVec(new Vec3(4.5, 1.0, 2.5));
        horse.snapTo(at.x, at.y, at.z, 0.0f, 0.0f);
        horse.setNoAi(true);
        horse.setTamed(true);
        horse.setItemSlot(net.minecraft.world.entity.EquipmentSlot.SADDLE, new ItemStack(net.minecraft.world.item.Items.SADDLE));
        level.addFreshEntity(horse);
        var foe = dummy(helper, helper.absoluteVec(new Vec3(4.5, 1.0, 5.5)), 100.0);
        ServerPlayer player = thrower(helper, new BlockPos(4, 1, 2), foe.position().add(0.0, 1.0, 0.0), new ItemStack(net.minecraft.world.item.Items.IRON_SWORD));
        player.setKnownMovement(new Vec3(0.0, 0.0, 0.6));
        float walking = io.github.sirschrolli.kingdomsatwar.knight.MountedCombat.rideBonus(player, foe, 1.0f);
        player.startRiding(horse, true, true);
        player.setKnownMovement(new Vec3(0.0, 0.0, 0.6));
        float riding = io.github.sirschrolli.kingdomsatwar.knight.MountedCombat.rideBonus(player, foe, 1.0f);
        float weak = io.github.sirschrolli.kingdomsatwar.knight.MountedCombat.rideBonus(player, foe, 0.5f);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Knights.KNIGHT_LANCE.get()));
        float lance = io.github.sirschrolli.kingdomsatwar.knight.MountedCombat.rideBonus(player, foe, 1.0f);
        helper.assertTrue(walking == 1.0f, "Reiterhieb zu Fuß: " + walking);
        helper.assertTrue(Math.abs(riding - (1.0f + 10.0f / 22.0f)) < 0.01f, "Reiterhieb im Galopp: " + riding);
        helper.assertTrue(weak == 1.0f, "Reiterhieb ohne Schwung: " + weak);
        helper.assertTrue(lance == 1.0f, "Reiterhieb mit der Lanze: " + lance);
        player.stopRiding();
        remove(helper, player);
        cleanup(helper);
        helper.succeed();
    }

    /** Eine Stechpuppe bei {@code pos}, den Schild nach Norden (zum Spieler, der von Norden kommt). */
    private static io.github.sirschrolli.kingdomsatwar.knight.QuintainEntity quintain(GameTestHelper helper, BlockPos pos) {
        var quintain = Knights.QUINTAIN_ENTITY.get().create(helper.getLevel(), net.minecraft.world.entity.EntitySpawnReason.COMMAND);
        Vec3 at = helper.absoluteVec(Vec3.atBottomCenterOf(pos));
        quintain.snapTo(at.x, at.y, at.z, 180.0f, 0.0f);
        helper.getLevel().addFreshEntity(quintain);
        return quintain;
    }

    /**
     * Die Wertung der Stechpuppe (Treffer ab 8, guter Stoß ab 13, Meisterstoß ab 18 – der bringt den Fortschritt), der Balken kreist
     * nach dem Stoß und pendelt zurück; schleichend geschlagen fällt sie um und lässt sich aufheben.
     */
    private static void quintainRating(GameTestHelper helper) {
        helper.assertTrue(io.github.sirschrolli.kingdomsatwar.knight.QuintainEntity.rate(7.9f) == io.github.sirschrolli.kingdomsatwar.knight.QuintainEntity.Rating.WEAK
                && io.github.sirschrolli.kingdomsatwar.knight.QuintainEntity.rate(8.0f) == io.github.sirschrolli.kingdomsatwar.knight.QuintainEntity.Rating.HIT
                && io.github.sirschrolli.kingdomsatwar.knight.QuintainEntity.rate(13.0f) == io.github.sirschrolli.kingdomsatwar.knight.QuintainEntity.Rating.GOOD
                && io.github.sirschrolli.kingdomsatwar.knight.QuintainEntity.rate(18.0f) == io.github.sirschrolli.kingdomsatwar.knight.QuintainEntity.Rating.MASTER,
                "Falsche Wertung");
        var quintain = quintain(helper, new BlockPos(4, 1, 6));
        ServerLevel level = helper.getLevel();
        ServerPlayer player = thrower(helper, new BlockPos(4, 1, 1), quintain.position().add(0.0, 2.0, 0.0), new ItemStack(Knights.KNIGHT_LANCE.get()));
        charge(player, 14.5);
        helper.assertTrue(done(helper, player, "kingdoms/master_thrust"), "Ein Meisterstoß ohne Fortschritt „Meisterstoß“ (Lanze im Galopp)");
        int[] phase = {0};
        float[] most = {0.0f};
        helper.succeedWhen(() -> {
            most[0] = Math.max(most[0], Math.abs(quintain.spinSpeed()));
            if (phase[0] == 0) {
                helper.assertTrue(most[0] > 20.0f, "Der Balken kreist nicht (" + most[0] + " Grad je Tick)");
                phase[0] = 1;
                helper.fail("weiter: der Balken soll zur Ruhe kommen");
            }
            if (phase[0] == 1) {
                helper.assertTrue(quintain.spinSpeed() == 0.0f && Math.abs(net.minecraft.util.Mth.wrapDegrees(quintain.spin(1.0f))) < 0.5f,
                        "Der Balken ist noch nicht in Ruhe (" + quintain.spin(1.0f) + ")");
                // schleichend geschlagen: sie fällt um und liegt als Gegenstand da
                player.stopUsingItem();
                player.setShiftKeyDown(true);
                quintain.hurtServer(level, level.damageSources().playerAttack(player), 1.0f);
                phase[0] = 2;
            }
            helper.assertTrue(quintain.isRemoved(), "Die Stechpuppe fällt nicht um");
            helper.assertTrue(!level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, area(helper),
                    e -> e.getItem().is(Knights.QUINTAIN.get())).isEmpty(), "Die Stechpuppe liegt nicht als Gegenstand da");
            remove(helper, player);
            cleanup(helper);
        });
    }

    /** Wer nur zuschlägt (oder zu langsam ist), den holt der Sandsack ein: aus dem Sattel und ein halbes Herz. */
    private static void quintainSandbag(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var quintain = quintain(helper, new BlockPos(4, 1, 5));
        var horse = ModEntities.FARM_HORSE.get().create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
        Vec3 at = helper.absoluteVec(new Vec3(3.5, 1.0, 3.5));
        horse.snapTo(at.x, at.y, at.z, 0.0f, 0.0f);
        horse.setNoAi(true);
        horse.setTamed(true);
        level.addFreshEntity(horse);
        ServerPlayer player = thrower(helper, new BlockPos(3, 1, 3), quintain.position().add(0.0, 2.0, 0.0), new ItemStack(net.minecraft.world.item.Items.IRON_SWORD));
        player.startRiding(horse, true, true);
        quintain.hurtServer(level, level.damageSources().playerAttack(player), 6.0f);
        helper.runAfterDelay(io.github.sirschrolli.kingdomsatwar.knight.QuintainEntity.SANDBAG_TICKS + 3, () -> {
            helper.assertTrue(!player.isPassenger(), "Der Sandsack wirft nicht aus dem Sattel");
            // (frisch erschienene Spieler sind ein paar Sekunden unverwundbar – also zählt hier der Stoß, nicht das halbe Herz)
            Vec3 away = player.position().subtract(quintain.position()).multiply(1.0, 0.0, 1.0).normalize();
            helper.assertTrue(player.getDeltaMovement().multiply(1.0, 0.0, 1.0).dot(away) > 0.2,
                    "Der Sandsack stößt nicht weg (" + player.getDeltaMovement() + ")");
            remove(helper, player);
            cleanup(helper);
            helper.succeed();
        });
    }

    /** Aufgestellt wie ein Rüstungsständer: auf dem Block, den Schild zum Spieler; ein Stück vom Stapel. */
    private static void quintainPlace(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        helper.setBlock(4, 0, 6, Blocks.STONE);
        Vec3 floor = helper.absoluteVec(new Vec3(4.5, 1.0, 6.5));
        ServerPlayer player = thrower(helper, new BlockPos(4, 1, 2), floor, new ItemStack(Knights.QUINTAIN.get(), 2));
        BlockPos below = helper.absolutePos(new BlockPos(4, 0, 6));
        var hit = new net.minecraft.world.phys.BlockHitResult(floor, net.minecraft.core.Direction.UP, below, false);
        var result = player.getMainHandItem().useOn(new net.minecraft.world.item.context.UseOnContext(player, InteractionHand.MAIN_HAND, hit));
        helper.assertTrue(result.consumesAction(), "Die Stechpuppe lässt sich nicht aufstellen");
        var placed = level.getEntitiesOfClass(io.github.sirschrolli.kingdomsatwar.knight.QuintainEntity.class, area(helper));
        helper.assertTrue(placed.size() == 1, "Keine Stechpuppe aufgestellt (" + placed.size() + ")");
        float facing = net.minecraft.util.Mth.wrapDegrees(placed.getFirst().getYRot() - (player.getYRot() + 180.0f));
        helper.assertTrue(Math.abs(facing) <= 22.5f, "Die Stechpuppe schaut nicht zum Spieler (" + facing + ")");
        helper.assertTrue(Math.abs(placed.getFirst().getY() - floor.y) < 0.01, "Die Stechpuppe steht nicht auf dem Block");
        helper.assertTrue(player.getMainHandItem().getCount() == 1, "Kein Stück vom Stapel genommen");
        remove(helper, player);
        cleanup(helper);
        helper.succeed();
    }
}
