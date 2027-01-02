package io.github.sirschrolli.kingdomsatwar.gametest;

import com.mojang.authlib.GameProfile;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.entity.monster.VampireEntity;
import io.github.sirschrolli.kingdomsatwar.entity.villager.VillagerEntity;
import io.github.sirschrolli.kingdomsatwar.hero.HeroLevel;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import io.github.sirschrolli.kingdomsatwar.rules.WorldModes;
import io.github.sirschrolli.kingdomsatwar.vampire.BatForm;
import io.github.sirschrolli.kingdomsatwar.vampire.CoffinBlock;
import io.github.sirschrolli.kingdomsatwar.vampire.Vampirism;
import io.netty.channel.ChannelHandler;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Tests des Vampir-Modus (2.0): Weltmodus, Verwandlung, kein Aufstieg, Blutpunkte (Verfall, Obergrenze, jeder Punkt stärker),
 * Tag und Nacht, Sonne, Vampire (Biss, Schattenschritt, seinesgleichen verschont), Särge, die Fledermausgestalt (2.1.1). Die Tests mit Tageszeit laufen in
 * eigenen Umgebungen (eigene Durchgänge), damit sie die Uhr der Welt stellen dürfen, ohne andere Tests zu stören.
 */
final class VampireGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> RULES =
            ModGameTests.TEST_FUNCTIONS.register("vampire_rules", () -> VampireGameTests::rules);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CONVERSION =
            ModGameTests.TEST_FUNCTIONS.register("vampire_conversion", () -> VampireGameTests::conversion);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FEEDING =
            ModGameTests.TEST_FUNCTIONS.register("vampire_feeding", () -> VampireGameTests::feeding);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> KIN =
            ModGameTests.TEST_FUNCTIONS.register("vampire_spares_kin", () -> VampireGameTests::kin);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SHADOW_STEP =
            ModGameTests.TEST_FUNCTIONS.register("vampire_shadow_step", () -> VampireGameTests::shadowStep);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BITE =
            ModGameTests.TEST_FUNCTIONS.register("vampire_bite", () -> VampireGameTests::bite);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> DAY =
            ModGameTests.TEST_FUNCTIONS.register("vampire_day", () -> VampireGameTests::day);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> COFFIN_DAY =
            ModGameTests.TEST_FUNCTIONS.register("vampire_coffin_day", () -> VampireGameTests::coffinDay);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> NIGHT =
            ModGameTests.TEST_FUNCTIONS.register("vampire_night", () -> VampireGameTests::night);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> COFFIN_NIGHT =
            ModGameTests.TEST_FUNCTIONS.register("vampire_coffin_night", () -> VampireGameTests::coffinNight);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TRADE =
            ModGameTests.TEST_FUNCTIONS.register("vampire_trade", () -> VampireGameTests::trade);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SHUNNED =
            ModGameTests.TEST_FUNCTIONS.register("vampire_shunned", () -> VampireGameTests::shunned);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> VILLAGE =
            ModGameTests.TEST_FUNCTIONS.register("vampire_village_plan", () -> VampireGameTests::villagePlan);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BAT_FORM =
            ModGameTests.TEST_FUNCTIONS.register("vampire_bat_form", () -> VampireGameTests::batForm);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BAT_SUN =
            ModGameTests.TEST_FUNCTIONS.register("vampire_bat_sun", () -> VampireGameTests::batSun);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BLOOD_PATH =
            ModGameTests.TEST_FUNCTIONS.register("vampire_blood_path", () -> VampireGameTests::bloodPath);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> KEEPS_MIGHT =
            ModGameTests.TEST_FUNCTIONS.register("vampire_keeps_might", () -> VampireGameTests::keepsMight);
    // die Vampire schlafen am Tag im Sarg (2.3.3)
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> COFFIN_SLEEP =
            ModGameTests.TEST_FUNCTIONS.register("vampire_coffin_sleep", () -> VampireGameTests::coffinSleep);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> COFFIN_FREE =
            ModGameTests.TEST_FUNCTIONS.register("vampire_coffin_free", () -> VampireGameTests::coffinFree);

    private VampireGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event) {
        Holder<TestEnvironmentDefinition<?>> plain = event.registerEnvironment(KingdomsAtWar.id("vampire"));
        Holder<TestEnvironmentDefinition<?>> day = event.registerEnvironment(KingdomsAtWar.id("vampire_day"));
        Holder<TestEnvironmentDefinition<?>> night = event.registerEnvironment(KingdomsAtWar.id("vampire_night"));
        for (var test : List.of(RULES, CONVERSION, FEEDING, KIN, SHADOW_STEP, BITE, TRADE, SHUNNED, VILLAGE, BAT_FORM, BLOOD_PATH, COFFIN_SLEEP,
                COFFIN_FREE)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(plain, Level.OVERWORLD, ARENA, 300, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
        for (var test : List.of(DAY, COFFIN_DAY, BAT_SUN, KEEPS_MIGHT)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(day, Level.OVERWORLD, ARENA, 300, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
        for (var test : List.of(NIGHT, COFFIN_NIGHT)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(night, Level.OVERWORLD, ARENA, 300, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    /** Ein Spieler im Überlebensmodus (der Test-Spieler des Spiels ist im Kreativmodus – den verbrennt keine Sonne). */
    static ServerPlayer survivor(GameTestHelper helper, Vec3 at) {
        ServerLevel level = helper.getLevel();
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "test-vampire"), false);
        ServerPlayer player = new ServerPlayer(level.getServer(), level, cookie.gameProfile(), cookie.clientInformation()) {
            @Override
            public GameType gameMode() {
                return GameType.SURVIVAL;
            }
        };
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(new ChannelHandler[] {connection});
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        Vec3 abs = helper.absoluteVec(at);
        player.snapTo(abs.x, abs.y, abs.z, 0.0f, 0.0f);
        player.connection.markClientLoaded();   // sonst ist er unverwundbar wie ein Spieler, der gerade erst die Welt lädt
        player.setGameMode(GameType.SURVIVAL);   // die Fähigkeiten (unverwundbar?) folgen dem Spielmodus des Servers
        return player;
    }

    private static void leave(ServerPlayer player) {
        player.level().getServer().getPlayerList().remove(player);
    }

    /** Stellt die Uhr der Oberwelt (die Helligkeit folgt im nächsten Tick). */
    private static void time(GameTestHelper helper, int ticks) {
        ServerLevel level = helper.getLevel();
        level.dimensionType().defaultClock().ifPresent(clock -> level.getServer().clockManager().setTotalTicks(clock, ticks));
    }

    private static void floor(GameTestHelper helper, Block block) {
        for (int x = 0; x < 9; x++) {
            for (int z = 0; z < 9; z++) {
                helper.setBlock(x, 0, z, block);
            }
        }
    }

    // =====================================================================================
    // Regeln, Blut, kein Aufstieg
    // =====================================================================================

    private static void rules(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        boolean before = WorldModes.vampire(level);
        WorldModes.force(level.getServer(), true);
        helper.assertTrue(WorldModes.vampire(level), "Der Vampir-Modus lässt sich nicht einschalten");
        WorldModes.force(level.getServer(), false);
        helper.assertFalse(WorldModes.vampire(level), "Der Vampir-Modus lässt sich nicht ausschalten");
        // ohne Vampir-Modus kommen keine Vampire (Spawnregel)
        BlockPos pos = helper.absolutePos(new BlockPos(4, 1, 4));
        helper.assertFalse(VampireEntity.checkVampireSpawnRules(ModEntities.VAMPIRE.get(), level, EntitySpawnReason.NATURAL, pos, level.getRandom()),
                "Vampire erscheinen auch ohne Vampir-Modus");
        WorldModes.force(level.getServer(), before);

        // jeder Blutpunkt stärkt mehr als der vorige
        for (int p = 0; p < Vampirism.MAX_BLOOD - 1; p++) {
            double now = Vampirism.bloodDamage(p + 1) - Vampirism.bloodDamage(p);
            double next = Vampirism.bloodDamage(p + 2) - Vampirism.bloodDamage(p + 1);
            helper.assertTrue(next > now, "Der Punkt " + (p + 2) + " stärkt nicht mehr als der vorige");
            helper.assertTrue(Vampirism.bloodSpeed(p + 2) - Vampirism.bloodSpeed(p + 1) > Vampirism.bloodSpeed(p + 1) - Vampirism.bloodSpeed(p),
                    "Das Tempo wächst nicht mit jedem Punkt stärker");
        }

        ServerPlayer player = survivor(helper, new Vec3(4.5, 1, 4.5));
        try {
            // kein Aufstieg mehr
            int xp = HeroLevel.of(player).experience();
            Vampirism.turn(player, false);
            helper.assertTrue(Vampirism.isVampire(player), "Kein Vampir nach der Verwandlung");
            HeroLevel.award(player, 5000);
            helper.assertTrue(HeroLevel.of(player).experience() == xp, "Ein Vampir bekommt noch Heldenerfahrung");
            // Blut: höchstens 20, Schaden und Tempo wachsen
            double base = player.getAttributeValue(Attributes.ATTACK_DAMAGE);
            Vampirism.feed(player, 3);
            helper.assertTrue(Vampirism.blood(player) == 3, "Drei Blutpunkte erwartet, " + Vampirism.blood(player) + " gefunden");
            helper.assertTrue(player.getAttributeValue(Attributes.ATTACK_DAMAGE) > base, "Blut stärkt die Schläge nicht");
            Vampirism.feed(player, 40);
            helper.assertTrue(Vampirism.blood(player) == Vampirism.MAX_BLOOD, "Mehr als " + Vampirism.MAX_BLOOD + " Blutpunkte");
            // Blut verfällt
            long now = level.getGameTime();
            player.setData(ModAttachments.VAMPIRE, new Vampirism.State(true, List.of(now - 5, now - 1, now + 200), false));
            Vampirism.second(player);
            helper.assertTrue(Vampirism.blood(player) == 1, "Verfallenes Blut zählt noch: " + Vampirism.blood(player));
            helper.assertTrue(player.getData(ModAttachments.VAMPIRE).blood().size() == 1, "Verfallenes Blut wird nicht entfernt");
            // die Blutphiole: +3 für Vampire
            ItemStack vial = new ItemStack(ModItems.BLOOD_VIAL.get());
            vial.finishUsingItem(level, player);
            helper.assertTrue(Vampirism.blood(player) == 4, "Die Blutphiole gibt keine drei Blutpunkte");
        } finally {
            leave(player);
        }
        helper.succeed();
    }

    // =====================================================================================
    // Verwandlung
    // =====================================================================================

    private static void conversion(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        boolean before = WorldModes.vampire(level);
        floor(helper, Blocks.STONE);
        VampireEntity vampire = helper.spawnWithNoFreeWill(ModEntities.VAMPIRE.get(), new BlockPos(2, 1, 2));
        Monster zombie = helper.spawnWithNoFreeWill(ModEntities.ZOMBIE.get(), new BlockPos(6, 1, 2));
        ServerPlayer bitten = survivor(helper, new Vec3(2.5, 1, 4.5));
        ServerPlayer outside = survivor(helper, new Vec3(4.5, 1, 4.5));
        ServerPlayer clawed = survivor(helper, new Vec3(6.5, 1, 4.5));
        try {
            // im Vampir-Modus: wen ein Vampir tötet, der wird einer – wen ein Zombie tötet, nicht
            WorldModes.force(level.getServer(), true);
            bitten.hurtServer(level, level.damageSources().mobAttack(vampire), 1000.0f);
            helper.assertTrue(Vampirism.isVampire(bitten), "Vom Vampir getötet, aber kein Vampir");
            helper.assertTrue(bitten.getData(ModAttachments.VAMPIRE).fresh(), "Die Verwandlung wird beim Wiedererscheinen nicht gemeldet");
            clawed.hurtServer(level, level.damageSources().mobAttack(zombie), 1000.0f);
            helper.assertFalse(Vampirism.isVampire(clawed), "Vom Zombie getötet und doch ein Vampir");
            // ohne Vampir-Modus: keine Verwandlung
            WorldModes.force(level.getServer(), false);
            outside.hurtServer(level, level.damageSources().mobAttack(vampire), 1000.0f);
            helper.assertFalse(Vampirism.isVampire(outside), "Verwandlung ohne Vampir-Modus");
        } finally {
            WorldModes.force(level.getServer(), before);
            leave(bitten);
            leave(outside);
            leave(clawed);
        }
        helper.succeed();
    }

    /** Wer als Vampir tötet, trinkt: Blutpunkte (Dorfbewohner zwei, Bosse fünf) und ein Herz. */
    private static void feeding(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        floor(helper, Blocks.STONE);
        ServerPlayer player = survivor(helper, new Vec3(4.5, 1, 4.5));
        try {
            Vampirism.turn(player, false);
            player.setHealth(10.0f);
            Monster zombie = helper.spawnWithNoFreeWill(ModEntities.ZOMBIE.get(), new BlockPos(2, 1, 2));
            zombie.hurtServer(level, level.damageSources().playerAttack(player), 1000.0f);
            helper.assertTrue(Vampirism.blood(player) == 1, "Ein Zombie gibt nicht einen Blutpunkt: " + Vampirism.blood(player));
            helper.assertTrue(player.getHealth() > 10.0f, "Das Trinken heilt nicht");
            var villager = helper.spawnWithNoFreeWill(ModEntities.VILLAGER.get(), new BlockPos(6, 1, 6));
            villager.hurtServer(level, level.damageSources().playerAttack(player), 1000.0f);
            helper.assertTrue(Vampirism.blood(player) == 3, "Ein Dorfbewohner gibt nicht zwei Blutpunkte: " + Vampirism.blood(player));
            // jeder Treffer stillt mit Blut etwas Leben
            player.setHealth(10.0f);
            Monster target = helper.spawnWithNoFreeWill(ModEntities.ZOMBIE.get(), new BlockPos(6, 1, 2));
            target.hurtServer(level, level.damageSources().playerAttack(player), 4.0f);
            helper.assertTrue(player.getHealth() > 10.0f, "Treffer mit Blut stillen kein Leben");
        } finally {
            leave(player);
        }
        helper.succeed();
    }

    // =====================================================================================
    // Der Vampir
    // =====================================================================================

    /** Einen Spieler, der selbst Vampir ist, verschont er (es sei denn, der greift ihn an). */
    private static void kin(GameTestHelper helper) {
        floor(helper, Blocks.STONE);
        VampireEntity vampire = helper.spawnWithNoFreeWill(ModEntities.VAMPIRE.get(), new BlockPos(2, 1, 2));
        ServerPlayer human = survivor(helper, new Vec3(6.5, 1, 6.5));
        ServerPlayer kin = survivor(helper, new Vec3(6.5, 1, 2.5));
        try {
            vampire.setTarget(human);
            helper.assertTrue(vampire.getTarget() == human, "Der Vampir jagt keinen Menschen");
            Vampirism.turn(kin, false);
            vampire.setTarget(kin);
            helper.assertTrue(vampire.getTarget() == null, "Der Vampir jagt seinesgleichen");
            helper.assertFalse(vampire.isPreventingPlayerRest(helper.getLevel(), kin), "Der Vampir stört seinesgleichen im Sarg");
            helper.assertTrue(vampire.isPreventingPlayerRest(helper.getLevel(), human), "Der Vampir lässt Menschen ruhig schlafen");
        } finally {
            leave(human);
            leave(kin);
        }
        helper.succeed();
    }

    /** Der Schattenschritt: der Vampir löst sich auf und steht hinter seinem Opfer. */
    private static void shadowStep(GameTestHelper helper) {
        floor(helper, Blocks.STONE);
        VampireEntity vampire = helper.spawnWithNoFreeWill(ModEntities.VAMPIRE.get(), new BlockPos(1, 1, 1));
        var villager = helper.spawnWithNoFreeWill(ModEntities.VILLAGER.get(), new BlockPos(5, 1, 5));
        // das Opfer schaut nach Norden (−z): „hinter“ ihm ist Süden
        villager.setYRot(180.0f);
        villager.setYHeadRot(180.0f);
        villager.setYBodyRot(180.0f);
        helper.runAfterDelay(2, () -> {
            vampire.setTarget(villager);
            helper.assertTrue(vampire.forceShadowStep(villager), "Kein Platz für den Schattenschritt");
        });
        // gemessen gleich nach dem Auftauchen (sein Biss danach stößt das Opfer fort)
        helper.runAfterDelay(2 + VampireEntity.VANISH_TICKS + 2, () -> {
            Vec3 to = vampire.position().subtract(villager.position());
            helper.assertTrue(to.horizontalDistance() < 3.0, "Der Vampir steht nicht beim Opfer: " + to.horizontalDistance());
            Vec3 look = Vec3.directionFromRotation(0.0f, villager.getYRot());
            helper.assertTrue(to.x * look.x + to.z * look.z < 0.0, "Der Vampir steht nicht hinter dem Opfer");
            helper.succeed();
        });
    }

    /** Der Biss stillt dem Vampir die Hälfte des Schadens als Leben. */
    private static void bite(GameTestHelper helper) {
        floor(helper, Blocks.STONE);
        VampireEntity vampire = helper.spawnWithNoFreeWill(ModEntities.VAMPIRE.get(), new BlockPos(3, 1, 3));
        var villager = helper.spawnWithNoFreeWill(ModEntities.VILLAGER.get(), new BlockPos(4, 1, 3));
        vampire.setHealth(10.0f);
        helper.runAfterDelay(2, () -> {
            float before = villager.getHealth();
            vampire.doHurtTarget(helper.getLevel(), villager);
            helper.assertTrue(villager.getHealth() < before, "Der Biss trifft nicht");
            helper.assertTrue(vampire.getHealth() > 10.0f, "Der Biss heilt den Vampir nicht");
            helper.succeed();
        });
    }

    // =====================================================================================
    // Die Fledermausgestalt (2.1.1)
    // =====================================================================================

    /**
     * Nur ein Vampir mit Blut wird zur Fledermaus: halb so groß, fliegend, wehrlos; das Fliegen kostet Blut, ein Treffer holt
     * sie herunter, danach sammelt sich die Gestalt kurz – und ohne Blut fällt sie zurück.
     */
    private static void batForm(GameTestHelper helper) {
        floor(helper, Blocks.STONE);
        // ein Dach: Am Tag holte ihn sonst die Sonne herunter (das Licht braucht ein paar Ticks)
        helper.setBlock(4, 3, 4, Blocks.STONE);
        ServerLevel level = helper.getLevel();
        ServerPlayer player = survivor(helper, new Vec3(4.5, 1, 4.5));
        var villager = helper.spawnWithNoFreeWill(ModEntities.VILLAGER.get(), new BlockPos(5, 1, 4));
        helper.runAfterDelay(20, () -> batFormChecks(helper, level, player, villager));
    }

    private static void batFormChecks(GameTestHelper helper, ServerLevel level, ServerPlayer player, net.minecraft.world.entity.LivingEntity villager) {
        try {
            helper.assertFalse(BatForm.transform(player), "Ein Mensch wird zur Fledermaus");
            Vampirism.turn(player, false);
            helper.assertFalse(BatForm.transform(player), "Ohne Blut zur Fledermaus geworden");
            Vampirism.feed(player, 3);
            player.setHealth(14.0f);
            float maxBefore = player.getMaxHealth();
            helper.assertTrue(BatForm.transform(player), "Mit Blut keine Fledermaus");
            helper.assertTrue(Math.abs(player.getMaxHealth() - maxBefore / 2.0f) < 0.01f, "Die Fledermaus hat nicht halb so viele Herzen: "
                    + player.getMaxHealth() + " von " + maxBefore);
            helper.assertTrue(Math.abs(player.getHealth() - 7.0f) < 0.01f, "Das Leben schrumpft nicht mit: " + player.getHealth());
            helper.assertTrue(BatForm.isBat(player), "Verwandelt, aber keine Fledermaus");
            helper.assertTrue(Vampirism.blood(player) == 2, "Die Verwandlung kostet nicht einen Blutpunkt: " + Vampirism.blood(player));
            helper.assertTrue(Math.abs(player.getScale() - 0.5f) < 0.01f, "Die Fledermaus ist nicht halb so groß: " + player.getScale());
            helper.assertTrue(player.getBbHeight() < 1.0f, "Die Fledermaus passt durch kein Loch: " + player.getBbHeight());
            helper.assertTrue(player.mayFly() && player.getAbilities().flying, "Die Fledermaus fliegt nicht");
            // wehrlos: sie schlägt nicht zu
            float before = villager.getHealth();
            player.attack(villager);
            helper.assertTrue(villager.getHealth() == before, "Die Fledermaus schlägt zu");
            // die Anzeige rechnet wie der Server: zwei Punkte tragen sie noch zweimal 20 Sekunden plus den Rest
            long now = level.getGameTime();
            BatForm.State state = player.getData(ModAttachments.BAT_FORM);
            long left = BatForm.remaining(player.getData(ModAttachments.VAMPIRE), state, now);
            helper.assertTrue(left == state.nextDrain() - now + 2L * BatForm.DRAIN_TICKS, "Falsche Flugzeit in der Anzeige: " + left);
            // das Fliegen kostet Blut
            player.setData(ModAttachments.BAT_FORM, new BatForm.State(state.since(), now, 0L));
            BatForm.tick(player);
            helper.assertTrue(BatForm.isBat(player), "Nach dem ersten Blutpunkt keine Fledermaus mehr");
            helper.assertTrue(Vampirism.blood(player) == 1, "Das Fliegen kostet kein Blut: " + Vampirism.blood(player));
            // ein Treffer holt sie herunter (und zählt doppelt: 7 − 1 = 6 als Fledermaus, also 12 danach)
            player.hurtServer(level, level.damageSources().generic(), 1.0f);
            helper.assertFalse(BatForm.isBat(player), "Nach einem Treffer noch Fledermaus");
            helper.assertTrue(Math.abs(player.getMaxHealth() - maxBefore) < 0.01f, "Nach der Rückverwandlung nicht wieder alle Herzen: " + player.getMaxHealth());
            helper.assertTrue(Math.abs(player.getHealth() - 12.0f) < 0.01f, "Das Leben wächst nicht mit: " + player.getHealth());
            helper.assertTrue(Math.abs(player.getScale() - 1.0f) < 0.01f, "Nach der Rückverwandlung nicht wieder groß: " + player.getScale());
            helper.assertFalse(player.mayFly(), "Nach der Rückverwandlung fliegt er noch");
            // gleich danach sammelt sich die Gestalt noch
            helper.assertFalse(BatForm.transform(player), "Ohne Pause wieder zur Fledermaus");
            // ohne Blut fällt sie zurück
            player.setData(ModAttachments.BAT_FORM, BatForm.State.NONE);
            helper.assertTrue(BatForm.transform(player), "Mit dem letzten Blutpunkt keine Fledermaus");
            helper.assertTrue(Vampirism.blood(player) == 0, "Der letzte Blutpunkt bleibt: " + Vampirism.blood(player));
            BatForm.State last = player.getData(ModAttachments.BAT_FORM);
            player.setData(ModAttachments.BAT_FORM, new BatForm.State(last.since(), level.getGameTime(), 0L));
            BatForm.tick(player);
            helper.assertFalse(BatForm.isBat(player), "Ohne Blut noch Fledermaus");
            helper.assertFalse(player.mayFly(), "Ohne Blut fliegt er noch");
        } finally {
            leave(player);
        }
        helper.succeed();
    }

    /**
     * In der Sonne verwandelt sich kein Vampir – im Schatten schon, und fliegt die Fledermaus ins Licht, holt es sie herunter.
     * Das Dach steht von Anfang an (Licht und Schatten folgen einem neuen Block erst einige Ticks später – bei voller Last des
     * Testservers auch einmal länger: geprüft wird, sobald der Schatten unter dem Dach angekommen ist).
     */
    private static void batSun(GameTestHelper helper) {
        time(helper, 6000);
        floor(helper, Blocks.STONE);
        helper.setBlock(2, 3, 2, Blocks.STONE);
        Vec3 open = new Vec3(6.5, 1, 6.5);
        Vec3 shade = new Vec3(2.5, 1, 2.5);
        ServerPlayer player = survivor(helper, open);
        Vampirism.turn(player, false);
        Vampirism.feed(player, 5);
        BlockPos roofed = BlockPos.containing(helper.absoluteVec(shade.add(0.0, 1.62, 0.0)));
        boolean[] checked = new boolean[1];
        for (int wait = 20; wait <= 200; wait += 5) {
            int tick = wait;
            helper.runAfterDelay(tick, () -> {
                if (checked[0] || tick < 200 && helper.getLevel().canSeeSky(roofed)) {
                    return;
                }
                checked[0] = true;
                batSunCheck(helper, player, open, shade);
            });
        }
    }

    private static void batSunCheck(GameTestHelper helper, ServerPlayer player, Vec3 open, Vec3 shade) {
        try {
            helper.assertTrue(Vampirism.inSun(player), "Unter freiem Himmel am Mittag keine Sonne");
            helper.assertFalse(BatForm.transform(player), "In der Sonne zur Fledermaus geworden");
            move(helper, player, shade);
            helper.assertFalse(Vampirism.inSun(player), "Unter dem Dach noch Sonne");
            helper.assertTrue(BatForm.transform(player), "Im Schatten keine Fledermaus");
            BatForm.tick(player);
            helper.assertTrue(BatForm.isBat(player), "Im Schatten zurückverwandelt");
            move(helper, player, open);
            BatForm.tick(player);
            helper.assertFalse(BatForm.isBat(player), "In der Sonne noch Fledermaus");
        } finally {
            leave(player);
        }
        helper.succeed();
    }

    private static void move(GameTestHelper helper, ServerPlayer player, Vec3 to) {
        Vec3 abs = helper.absoluteVec(to);
        player.snapTo(abs.x, abs.y, abs.z, 0.0f, 0.0f);
    }

    // =====================================================================================
    // Tag und Nacht, Sonne, Särge
    // =====================================================================================

    /** Am Tag: schwächer und langsamer, unter freiem Himmel brennt die Sonne. */
    private static void day(GameTestHelper helper) {
        time(helper, 6000);
        floor(helper, Blocks.STONE);
        ServerPlayer player = survivor(helper, new Vec3(4.5, 1, 4.5));
        Vampirism.turn(player, false);
        helper.runAfterDelay(3, () -> {
            try {
                helper.assertTrue(Vampirism.phase(helper.getLevel()) == Vampirism.Phase.DAY, "Mittag ist kein Tag");
                double damage = player.getAttributeValue(Attributes.ATTACK_DAMAGE);
                double base = player.getAttributeBaseValue(Attributes.ATTACK_DAMAGE);
                float health = player.getHealth();
                helper.assertTrue(Vampirism.inSun(player), "Unter freiem Himmel am Mittag keine Sonne");
                Vampirism.second(player);
                helper.assertTrue(player.getAttributeValue(Attributes.ATTACK_DAMAGE) < base * 0.9,
                        "Am Tag nicht geschwächt (" + player.getAttributeValue(Attributes.ATTACK_DAMAGE) + " von " + damage + ")");
                helper.assertTrue(player.getHealth() < health, "Die Sonne brennt nicht");
            } finally {
                leave(player);
            }
            helper.succeed();
        });
    }

    /**
     * Der Blutpfad (seit 2.3.1): Tropfen bringen Stufen (ein langer Weg: 25 bis Stufe 2, 7175 bis Stufe 15), je Stufe ein Punkt; die Reihen
     * verlangen ihre Stufe; die Fähigkeiten wirken (Blut hält länger, Sonne, Lebensraub, Fledermaus); ein Mensch sammelt nichts.
     */
    private static void bloodPath(GameTestHelper helper) {
        floor(helper, Blocks.STONE);
        ServerPlayer player = survivor(helper, new Vec3(4.5, 1, 4.5));
        try {
            // seit 2.3.1 ein langer Pfad: 25 Tropfen bis Stufe 2, 350 bis Stufe 5, 2325 bis Stufe 10, 7175 bis Stufe 15
            helper.assertTrue(io.github.sirschrolli.kingdomsatwar.vampire.BloodPath.total(2) == 25
                    && io.github.sirschrolli.kingdomsatwar.vampire.BloodPath.total(5) == 350
                    && io.github.sirschrolli.kingdomsatwar.vampire.BloodPath.total(10) == 2325
                    && io.github.sirschrolli.kingdomsatwar.vampire.BloodPath.total(15) == io.github.sirschrolli.kingdomsatwar.vampire.BloodPath.TOTAL
                    && io.github.sirschrolli.kingdomsatwar.vampire.BloodPath.TOTAL == 7175, "Schwellen des Blutpfads");
            // ein Mensch sammelt keine Tropfen
            io.github.sirschrolli.kingdomsatwar.vampire.BloodPath.gain(player, 50);
            helper.assertTrue(io.github.sirschrolli.kingdomsatwar.vampire.BloodPath.of(player).essence() == 0, "Ein Mensch sammelt Tropfen");
            Vampirism.turn(player, false);
            var path = io.github.sirschrolli.kingdomsatwar.vampire.BloodPath.of(player);
            helper.assertTrue(path.level() == 1 && path.unspent() == 1, "Ein frischer Vampir: Stufe 1 mit einem Punkt");
            // Blut trinken bringt ihn weiter
            Vampirism.feed(player, 24);
            path = io.github.sirschrolli.kingdomsatwar.vampire.BloodPath.of(player);
            helper.assertTrue(path.essence() == 24 && path.level() == 1, "Schon vor 25 Tropfen Stufe 2: " + path);
            Vampirism.feed(player, 1);
            path = io.github.sirschrolli.kingdomsatwar.vampire.BloodPath.of(player);
            helper.assertTrue(path.essence() == 25 && path.level() == 2 && path.unspent() == 2, "Nach 25 Tropfen nicht Stufe 2: " + path);
            // die zweite Reihe erst ab Stufe 5
            helper.assertFalse(io.github.sirschrolli.kingdomsatwar.vampire.BloodPath.learn(player,
                    io.github.sirschrolli.kingdomsatwar.vampire.BloodPath.Skill.NIGHT_HUNTER), "Nachtjäger schon auf Stufe 2");
            helper.assertTrue(io.github.sirschrolli.kingdomsatwar.vampire.BloodPath.learn(player,
                    io.github.sirschrolli.kingdomsatwar.vampire.BloodPath.Skill.BLOODTHIRST), "Blutdurst lässt sich nicht lernen");
            helper.assertTrue(io.github.sirschrolli.kingdomsatwar.vampire.BloodPath.learn(player,
                    io.github.sirschrolli.kingdomsatwar.vampire.BloodPath.Skill.SUNSKIN), "Sonnenhaut lässt sich nicht lernen");
            helper.assertFalse(io.github.sirschrolli.kingdomsatwar.vampire.BloodPath.learn(player,
                    io.github.sirschrolli.kingdomsatwar.vampire.BloodPath.Skill.SUNSKIN), "Mehr Ränge als Punkte");
            // Blutdurst: ein neuer Tropfen hält 30 Sekunden länger; Sonnenhaut: ein Viertel weniger Sonne
            long now = player.level().getGameTime();
            Vampirism.feed(player, 1);
            long newest = player.getData(ModAttachments.VAMPIRE).blood().stream().mapToLong(Long::longValue).max().orElse(0L);
            helper.assertTrue(newest - now == Vampirism.BLOOD_TICKS + 600, "Blutdurst verlängert das Blut nicht: " + (newest - now));
            helper.assertTrue(Math.abs(io.github.sirschrolli.kingdomsatwar.vampire.BloodPath.sunFactor(player) - 0.75f) < 1.0e-6,
                    "Sonnenhaut wirkt nicht");
            // ganz oben: alle Ränge, Lebensraub und Schattenschwinge
            io.github.sirschrolli.kingdomsatwar.vampire.BloodPath.set(player, new io.github.sirschrolli.kingdomsatwar.vampire.BloodPath.Path(
                    io.github.sirschrolli.kingdomsatwar.vampire.BloodPath.total(15), List.of(3, 3, 3, 3, 2)));
            path = io.github.sirschrolli.kingdomsatwar.vampire.BloodPath.of(player);
            helper.assertTrue(path.level() == 15 && path.unspent() == 1, "Stufe 15 mit einem letzten Punkt: " + path);
            helper.assertTrue(io.github.sirschrolli.kingdomsatwar.vampire.BloodPath.learn(player,
                    io.github.sirschrolli.kingdomsatwar.vampire.BloodPath.Skill.SHADOW_WINGS), "Der letzte Rang lässt sich nicht lernen");
            helper.assertTrue(io.github.sirschrolli.kingdomsatwar.vampire.BloodPath.of(player).unspent() == 0, "Punkte übrig");
            helper.assertTrue(Math.abs(io.github.sirschrolli.kingdomsatwar.vampire.BloodPath.drain(player) - 0.09f) < 1.0e-6, "Lebensraub");
            helper.assertTrue(io.github.sirschrolli.kingdomsatwar.vampire.BloodPath.batTicks(player) == 1000, "Schattenschwinge");
            // wer aus der Zeit vor 2.3.1 mehr Ränge hat, als seine Stufe jetzt hergibt, bekommt die Punkte zurück
            io.github.sirschrolli.kingdomsatwar.vampire.BloodPath.set(player, new io.github.sirschrolli.kingdomsatwar.vampire.BloodPath.Path(
                    595, List.of(3, 3, 2, 1, 1)));
            helper.assertTrue(io.github.sirschrolli.kingdomsatwar.vampire.BloodPath.check(player), "Zu viele Ränge bleiben stehen");
            path = io.github.sirschrolli.kingdomsatwar.vampire.BloodPath.of(player);
            helper.assertTrue(path.essence() == 595 && path.spent() == 0 && path.level() == 6 && path.unspent() == 6,
                    "Nach dem Zurücksetzen: " + path);
            helper.assertFalse(io.github.sirschrolli.kingdomsatwar.vampire.BloodPath.check(player), "Ein gültiger Pfad wird zurückgesetzt");
            io.github.sirschrolli.kingdomsatwar.vampire.BloodPath.set(player, new io.github.sirschrolli.kingdomsatwar.vampire.BloodPath.Path(
                    io.github.sirschrolli.kingdomsatwar.vampire.BloodPath.TOTAL, List.of(3, 3, 3, 3, 3)));
            // mehr Tropfen als bis Stufe 15 nötig zählen nicht weiter
            io.github.sirschrolli.kingdomsatwar.vampire.BloodPath.gain(player, 500);
            helper.assertTrue(io.github.sirschrolli.kingdomsatwar.vampire.BloodPath.of(player).essence()
                    == io.github.sirschrolli.kingdomsatwar.vampire.BloodPath.total(15), "Über die höchste Stufe hinaus gesammelt");
        } finally {
            leave(player);
        }
        helper.succeed();
    }

    /**
     * Ein Held auf Stufe 1000 wird Vampir (seit 2.2.4): Heldenkraft und Stärke bleiben ihm ganz – der Tag schwächt nur Faust und
     * Waffe, auch mit einem Schwert in der Hand und gleich nach dem Wechsel der Waffe. (Seit 3.8.0 kommt die Heldenkraft aus dem Baum:
     * die volle Heldenhand.)
     */
    private static void keepsMight(GameTestHelper helper) {
        time(helper, 6000);
        floor(helper, Blocks.STONE);
        ServerPlayer player = survivor(helper, new Vec3(4.5, 1, 4.5));
        io.github.sirschrolli.kingdomsatwar.hero.HeroLevel.set(player, io.github.sirschrolli.kingdomsatwar.hero.HeroLevel.Hero.withTalents(
                io.github.sirschrolli.kingdomsatwar.hero.HeroLevel.total(io.github.sirschrolli.kingdomsatwar.hero.HeroLevel.MAX_LEVEL),
                List.of(40, 40, 40, 40, 40, 40, 31, 31, 31, 31), 0).with(io.github.sirschrolli.kingdomsatwar.hero.HeroSkill.HERO_MIGHT, 40));
        helper.runAfterDelay(2, () -> {
            double human = player.getAttributeValue(Attributes.ATTACK_DAMAGE);
            double fist = player.getAttributeBaseValue(Attributes.ATTACK_DAMAGE);
            double might = human - fist;
            helper.assertTrue(might > 19.0, "Stärke und Heldenkraft fehlen (" + might + ")");
            Vampirism.turn(player, false);
            Vampirism.second(player);
            double vampire = player.getAttributeValue(Attributes.ATTACK_DAMAGE);
            helper.assertTrue(Math.abs(vampire - (might + fist * 0.75)) < 1.0e-6,
                    "Am Tag schwächt der Tag die Heldenkraft mit (" + vampire + " statt " + (might + fist * 0.75) + ")");
            // mit dem Schwert: nur Faust und Klinge werden schwächer
            player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_SWORD));
            player.doTick();   // der Test-Spieler läuft nicht mit dem Server: einen Tick lang Ausrüstung prüfen (Ereignis, neue Waffe)
            helper.runAfterDelay(1, () -> {
                player.doTick();   // … und im nächsten Tick rechnet der Vampir mit der neuen Klinge
                try {
                    double sword = player.getAttributeValue(Attributes.ATTACK_DAMAGE);
                    double natural = fist + 5.0;
                    helper.assertTrue(Math.abs(sword - (might + natural * 0.75)) < 1.0e-6,
                            "Mit dem Schwert am Tag " + sword + " statt " + (might + natural * 0.75));
                } finally {
                    leave(player);
                }
                helper.succeed();
            });
        });
    }

    /** Am Tag legt sich ein Vampir in den Sarg (der Deckel schließt sich) – ein Mensch nicht. */
    private static void coffinDay(GameTestHelper helper) {
        time(helper, 6000);
        floor(helper, Blocks.STONE);
        BlockPos foot = new BlockPos(4, 1, 5);
        BlockPos head = new BlockPos(4, 1, 4);
        placeCoffin(helper, foot, head);
        ServerPlayer human = survivor(helper, new Vec3(2.5, 1, 4.5));
        ServerPlayer vampire = survivor(helper, new Vec3(6.5, 1, 4.5));
        Vampirism.turn(vampire, false);
        helper.runAfterDelay(3, () -> {
            try {
                use(helper, human, head);
                helper.assertFalse(human.isSleeping(), "Ein Mensch legt sich in den Sarg");
                use(helper, vampire, head);
                helper.assertTrue(vampire.isSleeping(), "Der Vampir legt sich am Tag nicht in den Sarg");
                helper.assertTrue(Vampirism.inCoffin(vampire), "Der Vampir liegt nicht im Sarg");
                helper.assertTrue(helper.getBlockState(head).getValue(CoffinBlock.OCCUPIED), "Der Deckel schließt sich nicht");
                helper.assertTrue(helper.getBlockState(foot).getValue(CoffinBlock.OCCUPIED), "Der Deckel am Fußende schließt sich nicht");
                helper.assertTrue(vampire.getY() - helper.absolutePos(head).getY() < 0.3, "Der Vampir liegt nicht im Sarg, sondern darauf");
                // er liegt auf dem Samt, nicht im Holz (sonst sinkt er im Spiel durch den Sarg und zuckt auf und ab)
                net.minecraft.world.phys.AABB body = vampire.getBoundingBox();
                helper.assertTrue(helper.getLevel().noCollision(vampire, body.deflate(1.0E-4)), "Der Vampir steckt im Holz des Sargs");
                helper.assertFalse(helper.getLevel().noCollision(vampire, body.move(0.0, -0.05, 0.0)), "Der Vampir liegt nicht auf dem Boden des Sargs");
                // der Sarg ist sein Wiedereinstiegspunkt
                var respawn = vampire.getRespawnConfig();
                helper.assertTrue(respawn != null && respawn.respawnData().pos().equals(helper.absolutePos(head)), "Der Sarg ist kein Wiedereinstiegspunkt");
                vampire.stopSleepInBed(true, true);
                helper.assertFalse(helper.getBlockState(head).getValue(CoffinBlock.OCCUPIED), "Der Deckel öffnet sich nicht wieder");
            } finally {
                leave(human);
                leave(vampire);
            }
            helper.succeed();
        });
    }

    /** In der Nacht: stärker, schneller, Nachtsicht – und im Sarg keine Ruhe. */
    private static void night(GameTestHelper helper) {
        time(helper, 18000);
        floor(helper, Blocks.STONE);
        ServerPlayer player = survivor(helper, new Vec3(4.5, 1, 4.5));
        Vampirism.turn(player, false);
        helper.runAfterDelay(3, () -> {
            try {
                helper.assertTrue(Vampirism.phase(helper.getLevel()) == Vampirism.Phase.NIGHT, "Mitternacht ist keine Nacht");
                double base = player.getAttributeBaseValue(Attributes.ATTACK_DAMAGE);
                float health = player.getHealth();
                Vampirism.second(player);
                helper.assertTrue(player.getAttributeValue(Attributes.ATTACK_DAMAGE) > base * 1.1, "In der Nacht nicht gestärkt");
                helper.assertTrue(player.getAttributeValue(Attributes.MOVEMENT_SPEED) > player.getAttributeBaseValue(Attributes.MOVEMENT_SPEED),
                        "In der Nacht nicht schneller");
                helper.assertTrue(player.hasEffect(MobEffects.NIGHT_VISION), "Keine Nachtsicht in der Nacht");
                helper.assertTrue(player.getHealth() >= health, "Die Nacht verbrennt ihn");
            } finally {
                leave(player);
            }
            helper.succeed();
        });
    }

    private static void coffinNight(GameTestHelper helper) {
        time(helper, 18000);
        floor(helper, Blocks.STONE);
        BlockPos foot = new BlockPos(4, 1, 5);
        BlockPos head = new BlockPos(4, 1, 4);
        placeCoffin(helper, foot, head);
        ServerPlayer vampire = survivor(helper, new Vec3(6.5, 1, 4.5));
        Vampirism.turn(vampire, false);
        helper.runAfterDelay(3, () -> {
            try {
                use(helper, vampire, head);
                helper.assertFalse(vampire.isSleeping(), "Der Vampir verschläft die Nacht im Sarg");
            } finally {
                leave(vampire);
            }
            helper.succeed();
        });
    }

    // =====================================================================================
    // Handel unter Vampiren, Dörfer der Menschen und der Vampire (2.1)
    // =====================================================================================

    /**
     * Ein Vampir handelt mit einem Spieler, der selbst Vampir ist (Blut im Angebot), nicht mit einem Menschen; der Wirt der
     * Menschen weist den Vampir ab, der Wirt der Blutschenke im Vampirdorf den Menschen.
     */
    private static void trade(GameTestHelper helper) {
        floor(helper, Blocks.STONE);
        VampireEntity vampire = helper.spawnWithNoFreeWill(ModEntities.VAMPIRE.get(), new BlockPos(4, 1, 4));
        io.github.sirschrolli.kingdomsatwar.entity.villager.VillagerEntity human = helper.spawnWithNoFreeWill(ModEntities.VILLAGER.get(),
                new BlockPos(2, 1, 6));
        human.setup(io.github.sirschrolli.kingdomsatwar.entity.villager.VillageProfession.INNKEEPER, 0, "Agnes", null, "", null, null, 7L);
        io.github.sirschrolli.kingdomsatwar.entity.villager.VillagerEntity night = helper.spawnWithNoFreeWill(ModEntities.VILLAGER.get(),
                new BlockPos(6, 1, 6));
        night.setup(io.github.sirschrolli.kingdomsatwar.entity.villager.VillageProfession.INNKEEPER, 0, "Vlad", null, "", null, null, 7L);
        night.setVampire(true);
        ServerPlayer mortal = survivor(helper, new Vec3(4.5, 1, 2.5));
        ServerPlayer kin = survivor(helper, new Vec3(4.5, 1, 6.5));
        Vampirism.turn(kin, false);
        helper.runAfterDelay(3, () -> {
            try {
                var hand = net.minecraft.world.InteractionHand.MAIN_HAND;
                vampire.interact(mortal, hand, vampire.position());
                helper.assertTrue(vampire.getCustomer() == null, "Der Vampir handelt mit einem Menschen");
                // (ruft ein Vampirdorf der Tests nebenan die Vampire der Nacht, jagt er dort – mitten in der Jagd handelt er nicht)
                vampire.setTarget(null);
                vampire.interact(kin, hand, vampire.position());
                helper.assertTrue(vampire.getCustomer() == kin, "Der Vampir handelt nicht mit seinesgleichen");
                helper.assertTrue(vampire.baseOffers().stream().anyMatch(o -> o.get().is(ModItems.BLOOD_VIAL.get())), "Der Vampir hat kein Blut");
                human.interact(kin, hand, human.position());
                helper.assertTrue(human.getCustomer() == null, "Der Wirt der Menschen handelt mit einem Vampir");
                human.interact(mortal, hand, human.position());
                helper.assertTrue(human.getCustomer() == mortal, "Der Wirt der Menschen handelt nicht mit einem Menschen");
                night.interact(mortal, hand, night.position());
                helper.assertTrue(night.getCustomer() == null, "Der Wirt der Blutschenke handelt mit einem Menschen");
                night.interact(kin, hand, night.position());
                helper.assertTrue(night.getCustomer() == kin, "Der Wirt der Blutschenke handelt nicht mit einem Vampir");
                helper.assertTrue(night.baseOffers().stream().anyMatch(o -> o.get().is(ModItems.BLOOD_VIAL.get())),
                        "In der Blutschenke gibt es kein Blut");
            } finally {
                leave(mortal);
                leave(kin);
            }
            helper.succeed();
        });
    }

    /** Die Wache eines Dorfs greift einen Spieler an, der Vampir ist – einen Menschen nicht. */
    private static void shunned(GameTestHelper helper) {
        floor(helper, Blocks.STONE);
        BlockPos post = new BlockPos(2, 1, 4);
        io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity guard = helper.spawn(
                ModEntities.SOLDIERS.get(io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierType.SWORDSMAN).get(), post);
        guard.guardVillage("Testdorf", helper.absolutePos(post));
        ServerPlayer mortal = survivor(helper, new Vec3(6.5, 1, 2.5));
        ServerPlayer kin = survivor(helper, new Vec3(6.5, 1, 6.5));
        Vampirism.turn(kin, false);
        helper.runAfterDelay(60, () -> {
            try {
                helper.assertTrue(guard.getTarget() != mortal, "Die Wache greift einen Menschen an");
                helper.assertTrue(guard.getTarget() == kin, "Die Wache greift den Vampir nicht an (Ziel " + guard.getTarget() + ")");
            } finally {
                leave(mortal);
                leave(kin);
                guard.discard();
            }
            helper.succeed();
        });
    }

    /**
     * Ein Vampirdorf (geplant auf ebenem Land): alles in der Spielart der Nacht, Blutschenke, Schmiede, Gruftkapelle, ein
     * Friedhof – keine Felder, Weiden, Mühlen, Scheunen, Bäckereien, Söldner oder Bogner. Ein Dorf der Menschen aus
     * demselben Startwert ist davon unberührt.
     */
    private static void villagePlan(GameTestHelper helper) {
        java.util.Set<io.github.sirschrolli.kingdomsatwar.worldgen.village.VillageBuilding> kinds = new java.util.HashSet<>();
        int villages = 0;
        for (long seed : new long[] {31L, 33L, 35L, 37L}) {
            var pieces = io.github.sirschrolli.kingdomsatwar.worldgen.village.KingdomVillageStructure.planFlat(
                    io.github.sirschrolli.kingdomsatwar.worldgen.village.VillageStyle.TIMBER, null, 0, 0, 64, seed, true);
            if (pieces.isEmpty()) {
                continue;
            }
            villages++;
            for (var piece : pieces) {
                helper.assertTrue(piece.night(), "Ein Teil des Vampirdorfs ist nicht in der Spielart der Nacht: " + piece.kind());
                if (piece.building() != null) {
                    kinds.add(piece.building());
                }
            }
            var human = io.github.sirschrolli.kingdomsatwar.worldgen.village.KingdomVillageStructure.planFlat(
                    io.github.sirschrolli.kingdomsatwar.worldgen.village.VillageStyle.TIMBER, null, 0, 0, 64, seed);
            helper.assertTrue(!human.isEmpty() && human.stream().noneMatch(io.github.sirschrolli.kingdomsatwar.worldgen.village.KingdomVillagePiece::night),
                    "Das Dorf der Menschen gerät in die Nacht");
        }
        helper.assertTrue(villages >= 3, "Zu wenige Vampirdörfer geplant: " + villages);
        for (var want : List.of(io.github.sirschrolli.kingdomsatwar.worldgen.village.VillageBuilding.TAVERN,
                io.github.sirschrolli.kingdomsatwar.worldgen.village.VillageBuilding.SMITHY,
                io.github.sirschrolli.kingdomsatwar.worldgen.village.VillageBuilding.CHAPEL,
                io.github.sirschrolli.kingdomsatwar.worldgen.village.VillageBuilding.GRAVEYARD)) {
            helper.assertTrue(kinds.contains(want), "Im Vampirdorf fehlt " + want.id() + " (" + kinds + ")");
        }
        for (var never : List.of(io.github.sirschrolli.kingdomsatwar.worldgen.village.VillageBuilding.FIELD,
                io.github.sirschrolli.kingdomsatwar.worldgen.village.VillageBuilding.SHEEPFOLD,
                io.github.sirschrolli.kingdomsatwar.worldgen.village.VillageBuilding.WINDMILL,
                io.github.sirschrolli.kingdomsatwar.worldgen.village.VillageBuilding.BARN,
                io.github.sirschrolli.kingdomsatwar.worldgen.village.VillageBuilding.BAKERY,
                io.github.sirschrolli.kingdomsatwar.worldgen.village.VillageBuilding.MERCENARY_HALL,
                io.github.sirschrolli.kingdomsatwar.worldgen.village.VillageBuilding.BOWYER,
                io.github.sirschrolli.kingdomsatwar.worldgen.village.VillageBuilding.FISHING_HUT)) {
            helper.assertFalse(kinds.contains(never), "Im Vampirdorf steht " + never.id());
        }
        helper.succeed();
    }

    // =====================================================================================
    // Am Tag im Sarg (2.3.3)
    // =====================================================================================

    /**
     * Von der Morgendämmerung bis zur Abenddämmerung ist Schlafenszeit; dann geht der Vampir zu seinem Sarg, legt sich hinein
     * (der Deckel schließt sich), und wer einen Sarg hat, verschwindet nicht. Ein Hieb weckt ihn, nachts steht er auf, am
     * nächsten Tag liegt er wieder darin – und verschwindet er im Schlaf, öffnet sich der Sarg.
     */
    private static void coffinSleep(GameTestHelper helper) {
        floor(helper, Blocks.STONE);
        roof(helper);
        helper.assertTrue(VampireEntity.bedtime(23000L) && VampireEntity.bedtime(6000L) && VampireEntity.bedtime(12900L) && VampireEntity.bedtime(22300L)
                && !VampireEntity.bedtime(13000L) && !VampireEntity.bedtime(18000L) && !VampireEntity.bedtime(22299L), "Schlafenszeit falsch");
        ServerLevel level = helper.getLevel();
        placeCoffin(helper, new BlockPos(4, 1, 5), new BlockPos(4, 1, 4));
        BlockPos head = helper.absolutePos(new BlockPos(4, 1, 4));
        VampireEntity vampire = helper.spawn(ModEntities.VAMPIRE.get(), new BlockPos(4, 1, 7));
        vampire.timeOverride = 6000L;
        vampire.setCoffin(helper.absolutePos(new BlockPos(4, 1, 5)));
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(vampire.isSleeping() && vampire.getSleepingPos().filter(head::equals).isPresent()
                        && level.getBlockState(head).getValue(CoffinBlock.OCCUPIED), "Der Vampir legt sich nicht in seinen Sarg"))
                .thenExecute(() -> {
                    helper.assertTrue(head.equals(vampire.coffin()), "Sein Sarg ist nicht das Kopfteil: " + vampire.coffin());
                    helper.assertFalse(vampire.removeWhenFarAway(200.0), "Ein Vampir mit Sarg verschwindet, wenn niemand da ist");
                    // ein Hieb weckt ihn
                    vampire.hurtServer(level, level.damageSources().playerAttack(player), 1.0f);
                    helper.assertFalse(vampire.isSleeping(), "Er schläft trotz Hieb weiter");
                    helper.assertFalse(level.getBlockState(head).getValue(CoffinBlock.OCCUPIED), "Der Sarg bleibt nach dem Hieb zu");
                    // nachts steht er auf
                    vampire.timeOverride = 18000L;
                })
                .thenIdle(20)
                .thenExecute(() -> {
                    helper.assertFalse(vampire.isSleeping(), "In der Nacht liegt er im Sarg");
                    vampire.timeOverride = 1000L;
                })
                .thenWaitUntil(() -> helper.assertTrue(vampire.isSleeping(), "Am nächsten Morgen liegt er nicht wieder im Sarg"))
                .thenExecute(() -> {
                    vampire.discard();
                    helper.assertFalse(level.getBlockState(head).getValue(CoffinBlock.OCCUPIED), "Der Sarg bleibt zu, als er verschwindet");
                })
                .thenSucceed();
    }

    /**
     * Ein Vampir ohne eigenen Sarg (er kam in der Nacht) sucht sich am Morgen einen freien – nicht den eines Bewohners – und
     * behält ihn (dann verschwindet er nicht mehr).
     */
    private static void coffinFree(GameTestHelper helper) {
        floor(helper, Blocks.STONE);
        roof(helper);
        ServerLevel level = helper.getLevel();
        placeCoffin(helper, new BlockPos(2, 1, 5), new BlockPos(2, 1, 4));
        placeCoffin(helper, new BlockPos(6, 1, 5), new BlockPos(6, 1, 4));
        BlockPos owned = helper.absolutePos(new BlockPos(2, 1, 4));
        BlockPos free = helper.absolutePos(new BlockPos(6, 1, 4));
        VillagerEntity villager = helper.spawn(ModEntities.VILLAGER.get(), new BlockPos(1, 1, 7));
        villager.setup(io.github.sirschrolli.kingdomsatwar.entity.villager.VillageProfession.INNKEEPER, 0, "Vlad", null, "", owned, null, 7L);
        villager.setVampire(true);
        villager.setTimeOverride(8000L);   // seine Arbeitszeit: Er ist wach (der Sarg gehört trotzdem ihm)
        // näher am Sarg des Bewohners als am freien
        VampireEntity vampire = helper.spawn(ModEntities.VAMPIRE.get(), new BlockPos(2, 1, 7));
        vampire.timeOverride = 3000L;
        helper.assertTrue(vampire.removeWhenFarAway(200.0), "Ein Vampir ohne Sarg bleibt für immer");
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(vampire.isSleeping(), "Der Vampir findet keinen freien Sarg"))
                .thenExecute(() -> {
                    helper.assertTrue(vampire.getSleepingPos().filter(free::equals).isPresent(), "Er legt sich in den Sarg eines Bewohners");
                    helper.assertTrue(free.equals(vampire.coffin()) && !vampire.removeWhenFarAway(200.0), "Er behält den Sarg nicht");
                    helper.assertFalse(level.getBlockState(owned).getValue(CoffinBlock.OCCUPIED), "Der Sarg des Bewohners ist belegt");
                    vampire.discard();
                    villager.discard();
                })
                .thenSucceed();
    }

    /** Ein Dach über dem Feld: Unter freiem Himmel verbrennt der Vampir am Tag (und flieht vor der Sonne statt zu schlafen). */
    private static void roof(GameTestHelper helper) {
        for (int x = 0; x < 9; x++) {
            for (int z = 0; z < 9; z++) {
                helper.setBlock(x, 5, z, Blocks.STONE);
            }
        }
    }

    private static void placeCoffin(GameTestHelper helper, BlockPos foot, BlockPos head) {
        BlockState state = ModBlocks.COFFIN.get().defaultBlockState().setValue(CoffinBlock.FACING, Direction.NORTH);
        helper.setBlock(foot, state.setValue(CoffinBlock.PART, BedPart.FOOT));
        helper.setBlock(head, state.setValue(CoffinBlock.PART, BedPart.HEAD));
    }

    private static void use(GameTestHelper helper, ServerPlayer player, BlockPos rel) {
        BlockPos pos = helper.absolutePos(rel);
        BlockState state = helper.getLevel().getBlockState(pos);
        state.useWithoutItem(helper.getLevel(), player, new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
    }
}
