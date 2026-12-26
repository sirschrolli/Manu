package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.hero.HeroAbilities;
import io.github.sirschrolli.kingdomsatwar.hero.HeroAbility;
import io.github.sirschrolli.kingdomsatwar.hero.HeroLevel;
import io.github.sirschrolli.kingdomsatwar.hero.HeroSkill;
import io.github.sirschrolli.kingdomsatwar.hero.HeroSkills;
import io.github.sirschrolli.kingdomsatwar.magic.Mana;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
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
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Tests zum Leveln seit 1.11 (seit dem großen Talentbaum, 3.8.0, alles in einem Baum): Kampf und Handwerk teilen sich einen Topf, was
 * Bergbau, Holzfällen, Ackerbau und Bogenschießen bewirken (auch in der Großmeisterschaft), die aktiven Fähigkeiten (als Knoten im
 * Baum: erst mit dem ersten Punkt, jeder weitere lässt sie schneller wieder bereit sein – und jede Wirkung) und die neuen Knoten des
 * Kampfs: Drachentöter, Berserker, Manaschild, Kampfrausch, Schwertwind, Langer Arm und Lernbegierig.
 */
final class HeroCraftGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> POT =
            ModGameTests.TEST_FUNCTIONS.register("hero_one_pot", () -> HeroCraftGameTests::onePot);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TOOLS =
            ModGameTests.TEST_FUNCTIONS.register("hero_craft_tools", () -> HeroCraftGameTests::tools);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> HARVEST =
            ModGameTests.TEST_FUNCTIONS.register("hero_craft_harvest", () -> HeroCraftGameTests::harvest);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ABILITIES =
            ModGameTests.TEST_FUNCTIONS.register("hero_abilities", () -> HeroCraftGameTests::abilities);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> COMBAT =
            ModGameTests.TEST_FUNCTIONS.register("hero_tree_combat", () -> HeroCraftGameTests::combat);

    private HeroCraftGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : List.of(POT, TOOLS, HARVEST, ABILITIES, COMBAT)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 400, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    private static ServerPlayer hero(GameTestHelper helper, BlockPos pos, Item tool) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        Vec3 at = helper.absoluteVec(Vec3.atBottomCenterOf(pos));
        player.snapTo(at.x, at.y, at.z, 0.0f, 0.0f);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(tool));
        HeroLevel.set(player, HeroLevel.Hero.NONE);
        HeroAbilities.refresh(player);
        return player;
    }

    private static void leave(GameTestHelper helper, ServerPlayer player) {
        HeroLevel.set(player, HeroLevel.Hero.NONE);
        helper.getLevel().getServer().getPlayerList().remove(player);
    }

    /** Ein Held auf dieser Stufe mit diesen Punkten in diesen Talenten (Grundknoten, Meisterschaft, Großmeisterschaft). */
    private static HeroLevel.Hero with(int level, Object... talentsAndPoints) {
        List<Integer> points = new ArrayList<>();
        for (int i = 0; i < HeroLevel.Talent.values().length; i++) {
            points.add(0);
        }
        for (int i = 0; i < talentsAndPoints.length; i += 2) {
            points.set(((HeroLevel.Talent) talentsAndPoints[i]).ordinal(), (Integer) talentsAndPoints[i + 1]);
        }
        return HeroLevel.Hero.withTalents(HeroLevel.total(level), points, 0);
    }

    private static AABB area(GameTestHelper helper) {
        return new AABB(Vec3.atLowerCornerOf(helper.absolutePos(new BlockPos(-2, -1, -2))),
                Vec3.atLowerCornerOf(helper.absolutePos(new BlockPos(11, 10, 11))));
    }

    private static int count(GameTestHelper helper, Item item) {
        int n = 0;
        for (ItemEntity drop : helper.getLevel().getEntitiesOfClass(ItemEntity.class, area(helper))) {
            if (drop.getItem().is(item)) {
                n += drop.getItem().getCount();
            }
        }
        return n;
    }

    private static void clearDrops(GameTestHelper helper) {
        for (Entity e : helper.getLevel().getEntitiesOfClass(Entity.class, area(helper), e -> !(e instanceof ServerPlayer))) {
            e.discard();
        }
    }

    private static String fmt(double d) {
        return String.format(Locale.ROOT, "%.3f", d);
    }

    // =====================================================================================
    // Ein Topf
    // =====================================================================================

    /**
     * Ein Topf (seit 3.8.0): Kampf und Handwerk nehmen dieselben Talentpunkte (einer je Stufe); ist der Topf leer, nimmt kein Knoten
     * mehr einen Punkt, gleich welcher Weg. Neu verteilen gibt den ganzen Baum zurück (drei Bronze je Punkt); passt die Verteilung nicht
     * zur Stufe, kommt alles zurück.
     */
    private static void onePot(GameTestHelper helper) {
        ServerPlayer player = hero(helper, new BlockPos(4, 1, 4), Items.AIR);
        try {
            // (seit 1.0 Beta 11 von Stufe 0 an: Stufe 10 bringt zehn Punkte)
            HeroLevel.award(player, HeroLevel.total(10));
            HeroLevel.Hero hero = HeroLevel.of(player);
            helper.assertTrue(hero.level() == 10 && hero.earned() == 10 && hero.unspent() == 10, "Punkte auf Stufe 10: " + hero.earned());
            // (seit 3.9.0 führt jeder Weg erst durch seinen Stamm: drei kleine Knoten)
            for (HeroSkill trunk : List.of(HeroSkill.CRAFT_1, HeroSkill.CRAFT_2, HeroSkill.CRAFT_3)) {
                helper.assertTrue(HeroLevel.spend(player, trunk), "Punkt in den Stamm des Handwerks: " + trunk);
            }
            for (int i = 0; i < 2; i++) {
                helper.assertTrue(HeroLevel.spend(player, HeroLevel.Talent.MINING), "Punkt " + (i + 1) + " in den Bergbau geht nicht");
            }
            for (HeroSkill trunk : List.of(HeroSkill.COMBAT_1, HeroSkill.COMBAT_2, HeroSkill.COMBAT_3)) {
                helper.assertTrue(HeroLevel.spend(player, trunk), "Punkt in den Stamm des Kampfes: " + trunk);
            }
            for (int i = 0; i < 2; i++) {
                helper.assertTrue(HeroLevel.spend(player, HeroLevel.Talent.STRENGTH), "Punkt " + (i + 1) + " in die Stärke geht nicht");
            }
            hero = HeroLevel.of(player);
            helper.assertTrue(hero.spent() == 10 && hero.unspent() == 0, "Kampf und Handwerk teilen sich die Punkte nicht: " + hero.spent());
            helper.assertTrue(!HeroLevel.spend(player, HeroLevel.Talent.WOODCUTTING) && !HeroLevel.spend(player, HeroLevel.Talent.VITALITY),
                    "Mehr Punkte als die Stufe hergibt");
            helper.assertTrue("no_points".equals(HeroLevel.blocked(hero, HeroSkill.WOODCUTTING)), "Warum das Holzfällen keinen Punkt nimmt");
            helper.assertTrue("locked".equals(HeroLevel.blocked(hero, HeroSkill.FARMING)), "Der Ackerbau ist ohne den Stamm der Natur offen");
            // neu verteilen: der ganze Baum (drei Bronze je Punkt)
            player.getInventory().add(new ItemStack(ModItems.GOLD_COIN.get(), 9));
            helper.assertValueEqual(HeroLevel.resetCost(hero), 10 * HeroLevel.RESET_PER_POINT, "Preis des Neuverteilens");
            helper.assertTrue(HeroLevel.reset(player), "Neu verteilen geht nicht");
            hero = HeroLevel.of(player);
            helper.assertTrue(hero.spent() == 0 && hero.unspent() == 10, "Nach dem Neuverteilen: " + hero.spent());
            // passt die Verteilung nicht zur Stufe, kommt alles zurück – Kampf und Handwerk
            HeroLevel.set(player, with(20, HeroLevel.Talent.STRENGTH, 3, HeroLevel.Talent.FISHING, 18));
            helper.assertTrue(HeroLevel.settle(player), "Zu viele Punkte werden nicht zurückgegeben");
            hero = HeroLevel.of(player);
            helper.assertTrue(hero.points(HeroLevel.Talent.FISHING) == 0 && hero.points(HeroLevel.Talent.STRENGTH) == 0,
                    "Der Ausgleich lässt Punkte stehen");
            HeroLevel.set(player, with(20, HeroLevel.Talent.STRENGTH, 3, HeroLevel.Talent.FISHING, 10).withTrunk(HeroSkill.Arm.COMBAT,
                    HeroSkill.Arm.NATURE));
            helper.assertTrue(!HeroLevel.settle(player) && HeroLevel.of(player).spent() == 19, "Eine passende Verteilung wurde angetastet");
            helper.succeed();
        } finally {
            leave(helper, player);
        }
    }

    // =====================================================================================
    // Werkzeuge und Bogen
    // =====================================================================================

    /**
     * Bergbau: Die Spitzhacke baut schneller ab (40 Punkte: 60 %, in der Großmeisterschaft 80 Punkte: 80 %), nicht aber Holz.
     * Holzfällen: Die Axt fällt Stämme schneller (40 Punkte: 75 %). Bogenschießen: Ein Pfeil aus dem Bogen trifft härter (40 Punkte:
     * 75 %), ein Pfeil ohne Bogen nicht.
     */
    private static void tools(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = hero(helper, new BlockPos(4, 1, 4), Items.IRON_PICKAXE);
        try {
            BlockPos pos = helper.absolutePos(new BlockPos(4, 1, 6));
            BlockState stone = Blocks.STONE.defaultBlockState();
            BlockState log = Blocks.OAK_LOG.defaultBlockState();
            float stoneBase = player.getDestroySpeed(stone, pos);
            float logPick = player.getDestroySpeed(log, pos);
            HeroLevel.set(player, with(500, HeroLevel.Talent.MINING, 40, HeroLevel.Talent.WOODCUTTING, 40));
            float stoneFast = player.getDestroySpeed(stone, pos);
            helper.assertTrue(Math.abs(stoneFast / stoneBase - 1.6f) < 0.01f, "Bergbau mit 40 Punkten: " + fmt(stoneFast / stoneBase));
            helper.assertTrue(Math.abs(player.getDestroySpeed(log, pos) - logPick) < 1.0e-4f, "Die Spitzhacke fällt Holz schneller");
            HeroLevel.set(player, with(500, HeroLevel.Talent.MINING, 80));
            float stoneGrand = player.getDestroySpeed(stone, pos);
            helper.assertTrue(Math.abs(stoneGrand / stoneBase - 1.8f) < 0.01f, "Bergbau mit 80 Punkten: " + fmt(stoneGrand / stoneBase));
            helper.assertTrue(Math.abs(HeroLevel.miningDouble(player) - 0.3f) < 1.0e-4f, "Zweites Erz mit 80 Punkten: " + HeroLevel.miningDouble(player));
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_AXE));
            HeroLevel.set(player, with(500, HeroLevel.Talent.MINING, 40, HeroLevel.Talent.WOODCUTTING, 40));
            float logFast = player.getDestroySpeed(log, pos);
            HeroLevel.set(player, HeroLevel.Hero.NONE);
            float logBase = player.getDestroySpeed(log, pos);
            helper.assertTrue(Math.abs(logFast / logBase - 1.75f) < 0.01f, "Holzfällen mit 40 Punkten: " + fmt(logFast / logBase));
            // Bogenschießen
            LivingEntity target = ModEntities.ZOMBIE.get().create(level, EntitySpawnReason.EVENT);
            if (target == null) {
                throw new IllegalStateException("Kein Zombie");
            }
            Vec3 at = helper.absoluteVec(new Vec3(4.5, 1.0, 7.5));
            target.snapTo(at.x, at.y, at.z, 180.0f, 0.0f);
            level.addFreshEntity(target);
            target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500.0);
            target.setHealth(500.0f);
            Arrow arrow = new Arrow(level, player, new ItemStack(Items.ARROW), new ItemStack(Items.BOW));
            float plain = hit(level, target, level.damageSources().arrow(arrow, player));
            HeroLevel.set(player, with(500, HeroLevel.Talent.ARCHERY, 40));
            float strong = hit(level, target, level.damageSources().arrow(arrow, player));
            helper.assertTrue(plain > 0.0f && Math.abs(strong / plain - 1.75f) < 0.02f, "Bogenschießen mit 40 Punkten: " + fmt(strong / plain));
            Arrow thrown = new Arrow(level, player, new ItemStack(Items.ARROW), null);
            float loose = hit(level, target, level.damageSources().arrow(thrown, player));
            helper.assertTrue(Math.abs(loose / plain - 1.0f) < 0.02f, "Ein Pfeil ohne Bogen trifft härter: " + fmt(loose / plain));
            helper.assertTrue(Math.abs(HeroLevel.archerySave(player) - 0.3f) < 1.0e-4f, "Pfeile gespart mit 40 Punkten: " + HeroLevel.archerySave(player));
            target.discard();
            helper.succeed();
        } finally {
            leave(helper, player);
        }
    }

    private static float hit(ServerLevel level, LivingEntity target, net.minecraft.world.damagesource.DamageSource source) {
        target.setInvulnerableTime(0);
        target.damageCooldownTime = 0;
        target.setHealth(target.getMaxHealth());
        float before = target.getHealth();
        target.hurtServer(level, source, 10.0f);
        return before - target.getHealth();
    }

    // =====================================================================================
    // Ernte, Erz und Holz
    // =====================================================================================

    /**
     * Ackerbau mit 40 Punkten: reifer Weizen gibt oft eine Ernte mehr (80 %) und wird oft gleich wieder ausgesät (50 %, wenn ein
     * Korn in der Ernte ist). Bergbau gemeistert: mitunter ein zweites Erz (15 %). Holzfällen gemeistert: mitunter ein Stamm mehr
     * (20 %). (Zufall – geprüft wird nur, was praktisch sicher ist.)
     */
    private static void harvest(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = hero(helper, new BlockPos(4, 1, 0), Items.IRON_HOE);
        try {
            clearDrops(helper);
            HeroLevel.set(player, with(500, HeroLevel.Talent.FARMING, 40, HeroLevel.Talent.MINING, 40, HeroLevel.Talent.WOODCUTTING, 40));
            CropBlock wheat = (CropBlock) Blocks.WHEAT;
            int crops = 0;
            int replanted = 0;
            for (int round = 0; round < 2; round++) {
                for (int x = 1; x <= 7; x++) {
                    for (int z = 2; z <= 8; z++) {
                        helper.setBlock(x, 1, z, Blocks.FARMLAND);
                        helper.setBlock(x, 2, z, wheat.getStateForAge(wheat.getMaxAge()));
                        BlockPos pos = helper.absolutePos(new BlockPos(x, 2, z));
                        player.gameMode.destroyBlock(pos);
                        crops++;
                        BlockState after = level.getBlockState(pos);
                        if (after.is(Blocks.WHEAT) && wheat.getAge(after) == 0) {
                            replanted++;
                        }
                    }
                }
            }
            int grain = count(helper, Items.WHEAT);
            helper.assertTrue(grain >= crops + crops / 2, "Ackerbau gibt zu selten eine Ernte mehr: " + grain + " Weizen aus " + crops + " Feldern");
            helper.assertTrue(replanted >= crops / 6, "Ackerbau sät zu selten wieder aus: " + replanted + " von " + crops);
            // Erz und Holz
            clearDrops(helper);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_PICKAXE));
            int ores = mine(helper, player, Blocks.IRON_ORE.defaultBlockState(), 3);
            int raw = count(helper, Items.RAW_IRON);
            helper.assertTrue(raw > ores, "Bergbau gibt nie ein zweites Erz: " + raw + " Roheisen aus " + ores + " Erzen");
            clearDrops(helper);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_AXE));
            int logs = mine(helper, player, Blocks.OAK_LOG.defaultBlockState(), 2);
            int got = count(helper, Items.OAK_LOG);
            helper.assertTrue(got > logs, "Holzfällen gibt nie einen Stamm mehr: " + got + " Stämme aus " + logs);
            clearDrops(helper);
            helper.succeed();
        } finally {
            leave(helper, player);
        }
    }

    /** Setzt Schicht um Schicht Blöcke und baut sie ab (gibt zurück, wie viele). */
    private static int mine(GameTestHelper helper, ServerPlayer player, BlockState state, int layers) {
        int n = 0;
        for (int y = 1; y <= layers; y++) {
            for (int x = 1; x <= 7; x++) {
                for (int z = 2; z <= 8; z++) {
                    helper.setBlock(x, y, z, Blocks.AIR);
                }
            }
        }
        for (int y = 1; y <= layers; y++) {
            for (int x = 1; x <= 7; x++) {
                for (int z = 2; z <= 8; z++) {
                    helper.setBlock(x, y, z, state);
                    player.gameMode.destroyBlock(helper.absolutePos(new BlockPos(x, y, z)));
                    n++;
                }
            }
        }
        return n;
    }

    // =====================================================================================
    // Fähigkeiten
    // =====================================================================================

    /** Ein Held auf Stufe 1000 mit einem Punkt in jeder Fähigkeit. */
    private static HeroLevel.Hero allAbilities() {
        HeroLevel.Hero hero = with(HeroLevel.MAX_LEVEL);
        for (HeroAbility ability : HeroAbility.values()) {
            hero = hero.with(ability.skill(), 1);
        }
        return hero;
    }

    /**
     * Die Fähigkeiten (seit 3.8.0 Knoten im Baum): ohne einen Punkt in ihrem Knoten geht keine (auch wählen lässt sich keine), der
     * erste Punkt schaltet sie frei, jeder weitere lässt sie schneller wieder bereit sein; nach dem Einsatz ruhen sie. Sturmlauf (Tempo
     * II, Sprungkraft), Eiserne Haut (Resistenz II), Zweiter Atem (drei Zehntel Leben, kein Gift mehr), Kampfschrei (Monster geschwächt,
     * der eigene Wolf stärker), Wirbelschlag (trifft das Monster, nicht den Golem), Adlerblick (das Monster leuchtet), Himmelssturz (hoch
     * hinaus, die Landung trifft) und Letztes Gefecht (ein tödlicher Schlag lässt ein halbes Herz).
     */
    private static void abilities(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = hero(helper, new BlockPos(4, 1, 4), Items.IRON_SWORD);
        List<Entity> spawned = new ArrayList<>();
        try {
            int last = 1;
            for (HeroAbility ability : HeroAbility.values()) {
                helper.assertTrue(ability.level() > last && ability.level() <= HeroLevel.MAX_LEVEL, "Stufen der Fähigkeiten: " + ability);
                helper.assertTrue(ability.skill().ability() == ability && ability.skill().max() > 1, "Knoten der Fähigkeit " + ability);
                last = ability.level();
            }
            // wer die erste Fähigkeit lernt, erfährt es (und bekommt beim Einloggen keinen Hinweis mehr)
            player.setData(io.github.sirschrolli.kingdomsatwar.registry.ModAttachments.HERO_ABILITIES, HeroAbilities.State.NONE);
            HeroLevel.set(player, with(HeroSkill.SPRINT.level() - 1, HeroLevel.Talent.AGILITY, HeroSkill.SPRINT.need()));
            helper.assertTrue("level".equals(HeroLevel.blocked(HeroLevel.of(player), HeroSkill.SPRINT)), "Sturmlauf vor seiner Stufe");
            HeroLevel.set(player, with(HeroSkill.SPRINT.level() + 10, HeroLevel.Talent.AGILITY, HeroSkill.SPRINT.need()));
            helper.assertTrue(!HeroAbilities.use(player, HeroAbility.SPRINT), "Sturmlauf ohne Punkt in seinem Knoten");
            helper.assertTrue(!HeroAbilities.select(player, HeroAbility.SKYFALL), "Himmelssturz lässt sich ohne Punkt wählen");
            helper.assertTrue(HeroLevel.spend(player, HeroSkill.SPRINT) && HeroAbilities.state(player).introduced(),
                    "Mit der ersten Fähigkeit gilt der Held nicht als eingeführt");
            helper.assertTrue(HeroAbilities.use(player, HeroAbility.SPRINT), "Sturmlauf mit einem Punkt geht nicht");
            MobEffectInstance speed = player.getEffect(MobEffects.SPEED);
            helper.assertTrue(speed != null && speed.getAmplifier() == 1 && player.hasEffect(MobEffects.JUMP_BOOST), "Sturmlauf wirkt nicht: " + speed);
            long rest = HeroAbilities.cooldown(player, HeroAbility.SPRINT);
            helper.assertTrue(rest > 0L && !HeroAbilities.use(player, HeroAbility.SPRINT), "Sturmlauf ruht nicht");
            helper.assertValueEqual(HeroAbility.SPRINT.cooldownTicks(HeroLevel.of(player)), HeroAbility.SPRINT.cooldownTicks(), "Ruhe mit einem Punkt");
            helper.assertTrue(!HeroAbilities.use(player, HeroAbility.WAR_CRY), "Kampfschrei ohne Punkt");
            // jeder weitere Punkt: ein Zehntel schneller wieder bereit
            HeroLevel.set(player, HeroLevel.of(player).with(HeroSkill.SPRINT, 5));
            helper.assertValueEqual(HeroAbility.SPRINT.cooldownTicks(HeroLevel.of(player)), Math.round(HeroAbility.SPRINT.cooldownTicks() * 0.6f),
                    "Ruhe mit fünf Punkten");
            HeroLevel.set(player, allAbilities());
            HeroAbilities.refresh(player);
            helper.assertTrue(HeroAbilities.select(player, HeroAbility.SKYFALL) && HeroAbilities.state(player).selectedAbility() == HeroAbility.SKYFALL,
                    "Wählen geht nicht");
            // Eiserne Haut, Zweiter Atem
            helper.assertTrue(HeroAbilities.use(player, HeroAbility.IRON_SKIN), "Eiserne Haut geht nicht");
            MobEffectInstance resistance = player.getEffect(MobEffects.RESISTANCE);
            helper.assertTrue(resistance != null && resistance.getAmplifier() == 1, "Eiserne Haut wirkt nicht: " + resistance);
            player.removeAllEffects();
            player.setHealth(player.getMaxHealth() * 0.5f);
            player.addEffect(new MobEffectInstance(MobEffects.POISON, 200, 1));
            float hp = player.getHealth();
            helper.assertTrue(HeroAbilities.use(player, HeroAbility.SECOND_WIND), "Zweiter Atem geht nicht");
            helper.assertTrue(player.getHealth() >= hp + player.getMaxHealth() * 0.29f && !player.hasEffect(MobEffects.POISON),
                    "Zweiter Atem heilt nicht oder nimmt das Gift nicht: " + player.getHealth());
            // ein Monster vor ihm, ein Golem daneben, sein Wolf dahinter
            LivingEntity zombie = creature(helper, ModEntities.ZOMBIE.get().create(level, EntitySpawnReason.EVENT), new Vec3(4.5, 1.0, 6.5), spawned);
            // (Golem und Wolf gleich in der Gestalt der Mod: die Tiere von Minecraft ersetzt sie beim Erscheinen)
            LivingEntity golem = creature(helper, ModEntities.IRON_GOLEM.get().create(level, EntitySpawnReason.EVENT), new Vec3(6.5, 1.0, 4.5),
                    spawned);
            net.minecraft.world.entity.animal.wolf.Wolf wolf = (net.minecraft.world.entity.animal.wolf.Wolf) creature(helper,
                    ModEntities.WOLF.get().create(level, EntitySpawnReason.EVENT), new Vec3(4.5, 1.0, 2.5), spawned);
            wolf.tame(player);
            helper.assertTrue(HeroAbilities.use(player, HeroAbility.WAR_CRY), "Kampfschrei geht nicht");
            helper.assertTrue(zombie.hasEffect(MobEffects.WEAKNESS) && zombie.hasEffect(MobEffects.SLOWNESS), "Der Kampfschrei schwächt das Monster nicht");
            helper.assertTrue(wolf.hasEffect(MobEffects.STRENGTH) && !golem.hasEffect(MobEffects.WEAKNESS),
                    "Der Kampfschrei stärkt den Wolf nicht oder schwächt den Golem");
            helper.assertTrue(HeroAbilities.use(player, HeroAbility.EAGLE_EYE), "Adlerblick geht nicht");
            helper.assertTrue(zombie.hasEffect(MobEffects.GLOWING) && !golem.hasEffect(MobEffects.GLOWING), "Der Adlerblick zeigt nicht das Monster");
            float zombieHp = zombie.getHealth();
            float golemHp = golem.getHealth();
            helper.assertTrue(HeroAbilities.use(player, HeroAbility.WHIRLWIND), "Wirbelschlag geht nicht");
            helper.assertTrue(zombie.getHealth() < zombieHp && golem.getHealth() >= golemHp && wolf.getHealth() >= wolf.getMaxHealth(),
                    "Der Wirbelschlag trifft die Falschen: Zombie " + zombieHp + " → " + zombie.getHealth() + ", Golem " + golem.getHealth());
            // Himmelssturz: hoch hinaus, und die Landung trifft
            zombie.setInvulnerableTime(0);
            zombie.damageCooldownTime = 0;
            zombieHp = zombie.getHealth();
            helper.assertTrue(HeroAbilities.use(player, HeroAbility.SKYFALL), "Himmelssturz geht nicht");
            helper.assertTrue(player.getDeltaMovement().y > 0.5 && HeroAbilities.falling(player), "Himmelssturz: kein Satz nach oben");
            HeroAbilities.land(player);
            helper.assertTrue(!HeroAbilities.falling(player) && zombie.getHealth() < zombieHp, "Die Landung trifft das Monster nicht");
            // Letztes Gefecht: ein tödlicher Schlag lässt ein halbes Herz
            player.setHealth(player.getMaxHealth());
            helper.assertTrue(HeroAbilities.use(player, HeroAbility.LAST_STAND) && HeroAbilities.standing(player), "Letztes Gefecht geht nicht");
            player.setInvulnerableTime(0);
            player.hurtServer(level, level.damageSources().magic(), 500.0f);
            helper.assertTrue(player.isAlive() && player.getHealth() >= 1.0f, "Im Letzten Gefecht fällt der Held: " + player.getHealth());
            // alle ruhen jetzt; aufgefrischt sind sie wieder bereit
            for (HeroAbility ability : HeroAbility.values()) {
                if (ability != HeroAbility.SPRINT) {
                    helper.assertTrue(HeroAbilities.cooldown(player, ability) > 0L, ability + " ruht nicht");
                }
            }
            HeroAbilities.refresh(player);
            helper.assertTrue(HeroAbilities.cooldown(player, HeroAbility.LAST_STAND) == 0L, "Auffrischen geht nicht");
            helper.succeed();
        } finally {
            spawned.forEach(Entity::discard);
            leave(helper, player);
        }
    }

    private static LivingEntity creature(GameTestHelper helper, LivingEntity entity, Vec3 at, List<Entity> spawned) {
        if (entity == null) {
            throw new IllegalStateException("Kein Wesen");
        }
        Vec3 p = helper.absoluteVec(at);
        entity.snapTo(p.x, p.y, p.z, 0.0f, 0.0f);
        if (entity instanceof net.minecraft.world.entity.Mob mob) {
            mob.setNoAi(true);
        }
        helper.getLevel().addFreshEntity(entity);
        spawned.add(entity);
        return entity;
    }

    // =====================================================================================
    // Die neuen Knoten des Kampfs
    // =====================================================================================

    /**
     * Die neuen Knoten (3.8.0): Kampfrausch, Schwertwind und Langer Arm heben Werte; der Drachentöter trifft Bosse härter (nicht aber
     * einen Zombie), der Berserker erst unter der Hälfte der Lebenspunkte; der Manaschild zahlt einen Teil jedes Treffers mit Mana;
     * Lernbegierig bringt mehr Heldenerfahrung.
     */
    private static void combat(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = hero(helper, new BlockPos(4, 1, 4), Items.AIR);
        List<Entity> spawned = new ArrayList<>();
        try {
            double attackSpeed = player.getAttributeValue(Attributes.ATTACK_SPEED);
            double sweep = player.getAttributeValue(Attributes.SWEEPING_DAMAGE_RATIO);
            double reach = player.getAttributeValue(Attributes.ENTITY_INTERACTION_RANGE);
            HeroLevel.set(player, with(HeroLevel.MAX_LEVEL).with(HeroSkill.FRENZY, 10).with(HeroSkill.SWEEP, 10).with(HeroSkill.REACH, 10)
                    .with(HeroSkill.DRAGONSLAYER, 20).with(HeroSkill.BERSERKER, 20).with(HeroSkill.MANA_SHIELD, 10).with(HeroSkill.LEARNER, 10));
            helper.assertTrue(Math.abs(player.getAttributeValue(Attributes.ATTACK_SPEED) - attackSpeed * 1.2) < 1.0e-6, "Kampfrausch: "
                    + player.getAttributeValue(Attributes.ATTACK_SPEED));
            helper.assertTrue(Math.abs(player.getAttributeValue(Attributes.SWEEPING_DAMAGE_RATIO) - (sweep + 0.6)) < 1.0e-6, "Schwertwind");
            helper.assertTrue(Math.abs(player.getAttributeValue(Attributes.ENTITY_INTERACTION_RANGE) - (reach + 1.0)) < 1.0e-6, "Langer Arm");
            helper.assertTrue(Math.abs(HeroSkills.dragonslayer(player) - 0.3f) < 1.0e-5f, "Drachentöter mit zwanzig Punkten");
            // der Berserker: erst unter der Hälfte der Lebenspunkte
            player.setHealth(player.getMaxHealth());
            helper.assertTrue(HeroSkills.berserker(player) == 0.0f, "Der Berserker rast bei vollem Leben");
            player.setHealth(player.getMaxHealth() * 0.4f);
            helper.assertTrue(Math.abs(HeroSkills.berserker(player) - 0.3f) < 1.0e-5f, "Berserker unter der Hälfte: " + HeroSkills.berserker(player));
            player.setHealth(player.getMaxHealth());
            // der Drachentöter trifft den Boss härter, nicht den Zombie (verglichen mit demselben Schlag ohne ihn)
            LivingEntity zombie = creature(helper, ModEntities.ZOMBIE.get().create(level, EntitySpawnReason.EVENT), new Vec3(4.5, 1.0, 6.5), spawned);
            LivingEntity boss = creature(helper, net.minecraft.world.entity.EntityTypes.WITHER.create(level, EntitySpawnReason.EVENT),
                    new Vec3(7.5, 1.0, 6.5), spawned);
            float zombieSlain = melee(level, player, zombie);
            float bossSlain = melee(level, player, boss);
            HeroLevel.set(player, HeroLevel.of(player).with(HeroSkill.DRAGONSLAYER, 0));
            float zombiePlain = melee(level, player, zombie);
            float bossPlain = melee(level, player, boss);
            helper.assertTrue(bossPlain > 0.0f && Math.abs(bossSlain / bossPlain - 1.3f) < 0.02f, "Drachentöter gegen den Boss: " + fmt(bossSlain / bossPlain));
            helper.assertTrue(zombiePlain > 0.0f && Math.abs(zombieSlain / zombiePlain - 1.0f) < 0.02f, "Drachentöter gegen den Zombie: "
                    + fmt(zombieSlain / zombiePlain));
            // der Manaschild: zehn Punkte – ein Fünftel des Treffers zahlt das Mana (vier Mana je Lebenspunkt)
            player.connection.markClientLoaded();
            player.getAbilities().invulnerable = false;
            Mana.set(player, 100.0f);
            float mana = Mana.get(player);
            player.setHealth(player.getMaxHealth());
            player.setInvulnerableTime(0);
            player.damageCooldownTime = 0;
            float before = player.getHealth();
            player.hurtServer(level, level.damageSources().generic(), 10.0f);
            helper.assertTrue(mana >= 8.0f && Math.abs(before - player.getHealth() - 8.0f) < 0.05f && Math.abs(mana - Mana.get(player) - 8.0f) < 0.05f,
                    "Manaschild: " + (before - player.getHealth()) + " Leben, " + mana + " → " + Mana.get(player) + " Mana");
            // Lernbegierig: zehn Punkte – ein Zehntel mehr Heldenerfahrung
            HeroLevel.set(player, new HeroLevel.Hero(HeroLevel.total(500), HeroLevel.of(player).skills(), 0));
            int xp = HeroLevel.of(player).experience();
            HeroLevel.award(player, 100);
            helper.assertValueEqual(HeroLevel.of(player).experience() - xp, 110, "Lernbegierig mit zehn Punkten");
            helper.succeed();
        } finally {
            spawned.forEach(Entity::discard);
            leave(helper, player);
        }
    }

    /** Ein Faustschlag des Helden mit fester Wucht – wie viel Leben er nimmt. */
    private static float melee(ServerLevel level, ServerPlayer player, LivingEntity target) {
        target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500.0);
        if (target.getAttribute(Attributes.ARMOR) != null) {
            target.getAttribute(Attributes.ARMOR).setBaseValue(0.0);
        }
        target.setInvulnerableTime(0);
        target.damageCooldownTime = 0;
        target.setHealth(500.0f);
        float before = target.getHealth();
        target.hurtServer(level, level.damageSources().playerAttack(player), 10.0f);
        return before - target.getHealth();
    }
}
