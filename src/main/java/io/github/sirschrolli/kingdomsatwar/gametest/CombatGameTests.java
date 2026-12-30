package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.entity.combat.Combat;
import io.github.sirschrolli.kingdomsatwar.entity.combat.Family;
import io.github.sirschrolli.kingdomsatwar.entity.combat.MoveKind;
import io.github.sirschrolli.kingdomsatwar.entity.combat.moves.SpecialMoves;
import io.github.sirschrolli.kingdomsatwar.entity.combat.Style;
import io.github.sirschrolli.kingdomsatwar.entity.combat.Temper;
import io.github.sirschrolli.kingdomsatwar.entity.monster.MonsterShot;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierType;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.projectile.EvokerFangs;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/** Tests der Kampfstile (seit 1.14): jedes Monster kämpft anders, und jeder besondere Angriff tut, was er soll. */
final class CombatGameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> STYLES =
            ModGameTests.TEST_FUNCTIONS.register("combat_styles", () -> CombatGameTests::styles);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LUNGE =
            ModGameTests.TEST_FUNCTIONS.register("combat_lunge", () -> CombatGameTests::lunge);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SLAM =
            ModGameTests.TEST_FUNCTIONS.register("combat_slam", () -> CombatGameTests::slam);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SWEEP =
            ModGameTests.TEST_FUNCTIONS.register("combat_sweep", () -> CombatGameTests::sweep);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CHARGE =
            ModGameTests.TEST_FUNCTIONS.register("combat_charge", () -> CombatGameTests::charge);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> GRAB =
            ModGameTests.TEST_FUNCTIONS.register("combat_grab", () -> CombatGameTests::grab);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> GUARD =
            ModGameTests.TEST_FUNCTIONS.register("combat_guard", () -> CombatGameTests::guard);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ARROWS =
            ModGameTests.TEST_FUNCTIONS.register("combat_arrows", () -> CombatGameTests::arrows);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WEB =
            ModGameTests.TEST_FUNCTIONS.register("combat_web", () -> CombatGameTests::web);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CREEPER =
            ModGameTests.TEST_FUNCTIONS.register("combat_creeper", () -> CombatGameTests::creeper);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CURSE =
            ModGameTests.TEST_FUNCTIONS.register("combat_curse", () -> CombatGameTests::curse);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FANGS =
            ModGameTests.TEST_FUNCTIONS.register("combat_fangs", () -> CombatGameTests::fangs);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FIRE =
            ModGameTests.TEST_FUNCTIONS.register("combat_fire", () -> CombatGameTests::fire);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ROAR =
            ModGameTests.TEST_FUNCTIONS.register("combat_roar_frenzy", () -> CombatGameTests::roarFrenzy);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BURST =
            ModGameTests.TEST_FUNCTIONS.register("combat_burst", () -> CombatGameTests::burst);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> AMBUSH =
            ModGameTests.TEST_FUNCTIONS.register("combat_ambush", () -> CombatGameTests::ambush);
    // ---- seit 1.0 Beta 8: die zwölf neuen Angriffe
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TRIP =
            ModGameTests.TEST_FUNCTIONS.register("combat_trip", () -> CombatGameTests::trip);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BACKHAND =
            ModGameTests.TEST_FUNCTIONS.register("combat_backhand", () -> CombatGameTests::backhand);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> HEADBUTT =
            ModGameTests.TEST_FUNCTIONS.register("combat_headbutt", () -> CombatGameTests::headbutt);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> DISARM =
            ModGameTests.TEST_FUNCTIONS.register("combat_disarm", () -> CombatGameTests::disarm);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LEECH =
            ModGameTests.TEST_FUNCTIONS.register("combat_leech", () -> CombatGameTests::leech);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SUNDER =
            ModGameTests.TEST_FUNCTIONS.register("combat_sunder", () -> CombatGameTests::sunder);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> QUAKE =
            ModGameTests.TEST_FUNCTIONS.register("combat_quake", () -> CombatGameTests::quake);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FROST =
            ModGameTests.TEST_FUNCTIONS.register("combat_frost_breath", () -> CombatGameTests::frostBreath);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> NET =
            ModGameTests.TEST_FUNCTIONS.register("combat_net", () -> CombatGameTests::net);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SPEAR =
            ModGameTests.TEST_FUNCTIONS.register("combat_spear", () -> CombatGameTests::spear);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SHARDS =
            ModGameTests.TEST_FUNCTIONS.register("combat_shards", () -> CombatGameTests::shards);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> LIGHTNING =
            ModGameTests.TEST_FUNCTIONS.register("combat_lightning", () -> CombatGameTests::lightning);

    private CombatGameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : List.of(STYLES, LUNGE, SLAM, SWEEP, CHARGE, GRAB, GUARD, ARROWS, WEB, CREEPER, CURSE, FANGS, FIRE, ROAR, BURST, AMBUSH,
                TRIP, BACKHAND, HEADBUTT, DISARM, LEECH, SUNDER, QUAKE, FROST, NET, SPEAR, SHARDS, LIGHTNING)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 300, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    private static void floor(GameTestHelper helper) {
        for (int x = 0; x < 9; x++) {
            for (int z = 0; z < 9; z++) {
                helper.setBlock(x, 0, z, Blocks.STONE);
            }
        }
        helper.getLevel().getServer().setDifficulty(Difficulty.HARD, true);
    }

    /** Ein Ritter, der viel aushält und still steht. */
    private static LivingEntity knight(GameTestHelper helper, double x, double z) {
        LivingEntity knight = helper.spawnWithNoFreeWill(ModEntities.SOLDIERS.get(SoldierType.KNIGHT).get(), new BlockPos(0, 1, 0));
        knight.getAttribute(Attributes.MAX_HEALTH).setBaseValue(600.0);
        knight.setHealth(600.0f);
        knight.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0.0);
        Vec3 at = helper.absoluteVec(new Vec3(x, 1.0, z));
        knight.snapTo(at.x, at.y, at.z, 0.0f, 0.0f);
        return knight;
    }

    /** Ein Monster mit eigenem Willen (sonst hätte es keinen Kampf), mit Helm gegen die Sonne. */
    private static <T extends Mob> T monster(GameTestHelper helper, EntityType<T> type, double x, double z, Temper temper, MoveKind... moves) {
        Vec3 at = helper.absoluteVec(new Vec3(x, 1.0, z));
        T mob = type.create(helper.getLevel(), EntitySpawnReason.MOB_SUMMONED);
        helper.assertTrue(mob != null, "kein " + type);
        mob.snapTo(at.x, at.y, at.z, 0.0f, 0.0f);
        mob.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
        mob.setPersistenceRequired();
        helper.getLevel().addFreshEntity(mob);
        helper.assertTrue(Combat.fight(mob) != null, "kein Kampfstil: " + mob.getName().getString());
        Combat.setStyle(mob, new Style(temper, List.of(moves), 1.0f));
        Combat.pause(mob, 100000);
        return mob;
    }

    private static float hurt(LivingEntity knight) {
        return knight.getMaxHealth() - knight.getHealth();
    }

    /** Erzwingt den Angriff und wartet, bis er vorbei ist (oder {@code done} früher eintritt). */
    private static void run(GameTestHelper helper, Mob mob, MoveKind kind, LivingEntity target, int maxTicks,
            java.util.function.BooleanSupplier done, java.util.function.Supplier<String> message, Runnable then) {
        helper.assertTrue(Combat.force(mob, kind, target), "kein Kampf für " + kind);
        helper.runAfterDelay(2, () -> ModGameTests.await(helper, () -> done.getAsBoolean() || Combat.current(mob) == null, maxTicks, message,
                () -> {
                    if (!done.getAsBoolean()) {
                        helper.fail(message.get());
                        return;
                    }
                    then.run();
                }));
    }

    // =====================================================================================

    /**
     * Kaum zwei Wiedergänger kämpfen gleich – jeder beherrscht genau einen besonderen Angriff (seit 1.0 Beta 8), aus einer
     * großen Auswahl –, und der Kampfstil überlebt Speichern und Laden. Ältere Spielstände mit mehreren Angriffen behalten
     * einen davon.
     */
    private static void styles(GameTestHelper helper) {
        floor(helper);
        ServerLevel level = helper.getLevel();
        Set<Temper> tempers = new HashSet<>();
        Set<List<MoveKind>> sets = new HashSet<>();
        Combat.rollInTests = true;
        try {
            rollMany(helper, level, tempers, sets);
            migrate(helper, level);
        } finally {
            Combat.rollInTests = false;
        }
        helper.assertTrue(tempers.size() >= 4, "zu wenige Temperamente: " + tempers);
        helper.assertTrue(sets.size() >= 5, "zu wenige verschiedene Angriffe: " + sets);
        // jede Familie hat genug zur Wahl (bis auf die drei mit eigenen Angriffen), und jeder neue Angriff kommt vor
        Set<MoveKind> used = new HashSet<>();
        for (Family family : Family.values()) {
            for (boolean ranged : new boolean[] {false, true}) {
                List<MoveKind> pool = family.pool(ranged);
                used.addAll(pool);
                boolean own = family == Family.NACHTWIDDER || family == Family.SEELENREIHER || family == Family.ASCHENGEIST;
                helper.assertTrue(own ? pool.isEmpty() : pool.size() >= 4, family + (ranged ? " (Fernkampf)" : "") + ": " + pool);
                helper.assertTrue(pool.stream().distinct().count() == pool.size(), family + ": doppelt: " + pool);
            }
        }
        for (MoveKind kind : List.of(MoveKind.TRIP, MoveKind.BACKHAND, MoveKind.HEADBUTT, MoveKind.DISARM, MoveKind.LEECH, MoveKind.SUNDER,
                MoveKind.QUAKE, MoveKind.FROST_BREATH, MoveKind.NET, MoveKind.SPEAR, MoveKind.SHARDS, MoveKind.LIGHTNING, MoveKind.CIRCLE,
                MoveKind.GUARD)) {
            helper.assertTrue(used.contains(kind), "kein Monster beherrscht " + kind.title());
        }
        // ein Stil wie bis Beta 7 (drei Angriffe) behält einen passenden; ein heutiger bleibt, wie er ist
        Style old = new Style(Temper.LAUERND, List.of(MoveKind.LUNGE, MoveKind.SLAM, MoveKind.CIRCLE), 0.9f);
        Style settled = old.settled(level.getRandom(), Family.BRANDGEBEIN, false);
        helper.assertTrue(settled.moves().size() == 1 && List.of(MoveKind.LUNGE, MoveKind.SLAM).contains(settled.moves().getFirst())
                && settled.temper() == Temper.LAUERND && settled.tempo() == 0.9f, "alter Stil: " + settled);
        Style foreign = new Style(Temper.ZAEH, List.of(MoveKind.GUARD), 1.0f).settled(level.getRandom(), Family.UNTOTE, false);
        helper.assertTrue(foreign.moves().size() == 1 && Family.UNTOTE.pool(false).contains(foreign.moves().getFirst()), "fremder Stil: " + foreign);
        Style today = new Style(Temper.RASEND, List.of(MoveKind.TOPPLE), 1.1f);
        helper.assertTrue(today.settled(level.getRandom(), Family.UNTOTE, false) == today, "heutiger Stil verändert");
        helper.assertTrue(new Style(Temper.ZAEH, List.of(MoveKind.SLAM), 1.0f).settled(level.getRandom(), Family.NACHTWIDDER, false).moves().isEmpty(),
                "Nachtwidder mit fremdem Angriff");
        helper.succeed();
    }

    /** Ein Wiedergänger aus einem alten Spielstand (drei Angriffe von früher) kommt mit genau einer der Attacken in die Welt, die seit 2.0 nur Zombies haben. */
    private static void migrate(GameTestHelper helper, ServerLevel level) {
        Mob mob = ModEntities.ZOMBIE.get().create(level, EntitySpawnReason.MOB_SUMMONED);
        Vec3 at = helper.absoluteVec(new Vec3(4.5, 1.0, 7.5));
        mob.snapTo(at.x, at.y, at.z, 0.0f, 0.0f);
        mob.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
        Style old = new Style(Temper.ANFUEHRER, List.of(MoveKind.GRAB, MoveKind.THROW, MoveKind.ROAR), 1.0f);
        mob.setData(io.github.sirschrolli.kingdomsatwar.registry.ModAttachments.COMBAT_STYLE.get(), old);
        level.addFreshEntity(mob);
        Style now = Combat.style(mob);
        helper.assertTrue(now != null && now.moves().size() == 1 && Family.UNTOTE.pool(false).contains(now.moves().getFirst()) && now.temper() == Temper.ANFUEHRER,
                "alter Spielstand: " + now);
        helper.assertTrue(now.equals(mob.getData(io.github.sirschrolli.kingdomsatwar.registry.ModAttachments.COMBAT_STYLE.get())),
                "neuer Stil nicht gespeichert");
        mob.discard();
    }

    private static void rollMany(GameTestHelper helper, ServerLevel level, Set<Temper> tempers, Set<List<MoveKind>> sets) {
        // (hundertfünfzigmal: Bei vierzig fehlte einmal in anderthalbtausend Läufen eine der fünf Attacken)
        for (int i = 0; i < 150; i++) {
            Mob mob = ModEntities.ZOMBIE.get().create(level, EntitySpawnReason.MOB_SUMMONED);
            Vec3 at = helper.absoluteVec(new Vec3(1.5 + i % 7, 1.0, 1.5 + i / 7 % 6));
            mob.snapTo(at.x, at.y, at.z, 0.0f, 0.0f);
            mob.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
            level.addFreshEntity(mob);
            Style style = Combat.style(mob);
            helper.assertTrue(style != null, "kein Kampfstil");
            helper.assertTrue(style.moves().size() == 1, "nicht genau ein Angriff: " + style.moves());
            helper.assertTrue(Family.UNTOTE.pool(false).contains(style.moves().getFirst()), "fremder Angriff: " + style.moves());
            tempers.add(style.temper());
            sets.add(style.moves());
            if (i == 0) {
                TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
                mob.saveWithoutId(out);
                CompoundTag tag = out.buildResult();
                tag.remove("UUID");
                Mob copy = (Mob) mob.getType().create(level, EntitySpawnReason.LOAD);
                copy.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), tag));
                Vec3 c = helper.absoluteVec(new Vec3(7.5, 1.0, 7.5));
                copy.snapTo(c.x, c.y, c.z, 0.0f, 0.0f);
                level.addFreshEntity(copy);
                helper.assertTrue(style.equals(Combat.style(copy)), "Kampfstil nach dem Laden: " + style + " -> " + Combat.style(copy));
                copy.discard();
            }
            mob.discard();
        }
    }

    /** Ansprung: aus sechs Blöcken Abstand – es fliegt heran und trifft. */
    private static void lunge(GameTestHelper helper) {
        floor(helper);
        LivingEntity knight = knight(helper, 7.5, 4.5);
        Mob mob = monster(helper, ModEntities.ZOMBIE.get(), 1.5, 4.5, Temper.UNGESTUEM, MoveKind.LUNGE);
        double start = mob.getX();
        run(helper, mob, MoveKind.LUNGE, knight, 80, () -> hurt(knight) > 0.0f,
                () -> "Ansprung traf nicht (Weg " + (mob.getX() - start) + ", jetzt " + Combat.current(mob) + ")",
                () -> {
                    helper.assertTrue(mob.getX() - start > 3.0, "kaum gesprungen: " + (mob.getX() - start));
                    helper.succeed();
                });
    }

    /** Hammerschlag: wer im Ring steht, wird getroffen und hochgeworfen. */
    private static void slam(GameTestHelper helper) {
        floor(helper);
        LivingEntity knight = knight(helper, 5.6, 4.5);
        Mob mob = monster(helper, ModEntities.ZOMBIE.get(), 3.5, 4.5, Temper.ZAEH, MoveKind.SLAM);
        run(helper, mob, MoveKind.SLAM, knight, 60, () -> hurt(knight) > 0.0f, () -> "Hammerschlag traf nicht", helper::succeed);
    }

    /** Wirbelhieb: beide Ritter ringsum werden getroffen. */
    private static void sweep(GameTestHelper helper) {
        floor(helper);
        LivingEntity a = knight(helper, 6.3, 4.5);
        LivingEntity b = knight(helper, 2.7, 4.5);
        Mob mob = monster(helper, ModEntities.VINDICATOR.get(), 4.5, 4.5, Temper.UNGESTUEM, MoveKind.SWEEP);
        mob.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_AXE));
        run(helper, mob, MoveKind.SWEEP, a, 60, () -> hurt(a) > 0.0f && hurt(b) > 0.0f,
                () -> "Wirbelhieb: vorn " + hurt(a) + ", hinten " + hurt(b), helper::succeed);
    }

    /** Sturmangriff: aus sieben Blöcken – der Ritter wird getroffen und fortgeschleudert. */
    private static void charge(GameTestHelper helper) {
        floor(helper);
        LivingEntity knight = knight(helper, 7.5, 4.5);
        Mob mob = monster(helper, ModEntities.VINDICATOR.get(), 0.5, 4.5, Temper.UNGESTUEM, MoveKind.CHARGE);
        run(helper, mob, MoveKind.CHARGE, knight, 90, () -> hurt(knight) > 0.0f,
                () -> "Sturmangriff traf nicht (" + mob.position() + ")", helper::succeed);
    }

    /** Umklammern: der Gepackte ist langsam und kann nichts abbauen. */
    private static void grab(GameTestHelper helper) {
        floor(helper);
        LivingEntity knight = knight(helper, 5.8, 4.5);
        Mob mob = monster(helper, ModEntities.ZOMBIE.get(), 4.3, 4.5, Temper.ZAEH, MoveKind.GRAB);
        run(helper, mob, MoveKind.GRAB, knight, 40,
                () -> knight.hasEffect(MobEffects.MINING_FATIGUE) && knight.getEffect(MobEffects.SLOWNESS) != null
                        && knight.getEffect(MobEffects.SLOWNESS).getAmplifier() >= 3,
                () -> "Umklammern packte nicht", helper::succeed);
    }

    /** Deckung: von vorn kommt kaum etwas durch, und es schlägt zurück; von hinten bricht sie. */
    private static void guard(GameTestHelper helper) {
        floor(helper);
        LivingEntity front = knight(helper, 6.5, 4.5);
        Mob mob = monster(helper, ModEntities.ZOMBIE.get(), 4.5, 4.5, Temper.ZAEH, MoveKind.GUARD);
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200.0);
        mob.setHealth(200.0f);
        ServerLevel level = helper.getLevel();
        helper.assertTrue(Combat.force(mob, MoveKind.GUARD, front), "kein Kampf");
        ModGameTests.await(helper, () -> Combat.acting(mob), 30, () -> "Deckung kam nicht", () -> {
            float before = mob.getHealth();
            mob.hurtServer(level, level.damageSources().mobAttack(front), 10.0f);
            float blocked = before - mob.getHealth();
            helper.assertTrue(blocked > 0.0f && blocked <= 3.0f, "von vorn nicht abgefangen: " + blocked);
            ModGameTests.await(helper, () -> hurt(front) > 0.0f, 10, () -> "kein Gegenschlag", () -> {
                // von hinten: neu decken, dann trifft es voll
                LivingEntity back = knight(helper, 2.5, 4.5);
                helper.assertTrue(Combat.force(mob, MoveKind.GUARD, front), "kein Kampf");
                ModGameTests.await(helper, () -> Combat.acting(mob), 30, () -> "zweite Deckung kam nicht", () -> {
                    float b2 = mob.getHealth();
                            mob.hurtServer(level, level.damageSources().mobAttack(back), 10.0f);
                    float full = b2 - mob.getHealth();
                    helper.assertTrue(full >= 7.0f, "von hinten abgefangen: " + full);
                    helper.succeed();
                });
            });
        });
    }

    /** Gerippe: die Salve schießt drei Pfeile, der Zielschuss einen schnellen, harten. */
    private static void arrows(GameTestHelper helper) {
        floor(helper);
        LivingEntity knight = knight(helper, 8.5, 8.5);
        Mob mob = monster(helper, ModEntities.SKELETON.get(), 0.5, 0.5, Temper.LAUERND, MoveKind.VOLLEY, MoveKind.AIMED);
        mob.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
        ServerLevel level = helper.getLevel();
        java.util.function.IntSupplier count = () -> level.getEntitiesOfClass(AbstractArrow.class, ModGameTests.ownArea(helper, 8.0),
                a -> a.getOwner() == mob).size();
        run(helper, mob, MoveKind.VOLLEY, knight, 60, () -> count.getAsInt() >= 3, () -> "Salve: " + count.getAsInt() + " Pfeile", () -> {
            for (AbstractArrow a : level.getEntitiesOfClass(AbstractArrow.class, ModGameTests.ownArea(helper, 8.0))) {
                a.discard();
            }
            helper.runAfterDelay(2, () -> run(helper, mob, MoveKind.AIMED, knight, 80,
                    () -> level.getEntitiesOfClass(AbstractArrow.class, ModGameTests.ownArea(helper, 8.0),
                            a -> a.getOwner() == mob && a.isCritArrow() && a.getDeltaMovement().length() > 2.0).size() == 1
                            || hurt(knight) > 0.0f,
                    () -> "kein Zielschuss", helper::succeed));
        });
    }

    /** Netzschuss: der Getroffene klebt fest, und unter ihm liegt kurz ein Netz. */
    private static void web(GameTestHelper helper) {
        floor(helper);
        LivingEntity knight = knight(helper, 7.5, 4.5);
        Mob mob = monster(helper, ModEntities.SPIDER.get(), 1.5, 4.5, Temper.UNGESTUEM, MoveKind.SPIT);
        ServerLevel level = helper.getLevel();
        helper.assertTrue(Combat.force(mob, MoveKind.SPIT, knight), "kein Kampf");
        ModGameTests.await(helper, () -> knight.getEffect(MobEffects.SLOWNESS) != null && knight.getEffect(MobEffects.SLOWNESS).getAmplifier() >= 3,
                80, () -> "Netz traf nicht (" + level.getEntitiesOfClass(MonsterShot.class, ModGameTests.ownArea(helper, 8.0)).size() + " Geschosse)",
                () -> {
                    BlockPos feet = knight.blockPosition();
                    helper.assertTrue(level.getBlockState(feet).is(Blocks.COBWEB), "kein Netz unter dem Ritter");
                    helper.runAfterDelay(MonsterShot.WEB_TICKS + 10, () -> {
                        helper.assertFalse(level.getBlockState(feet).is(Blocks.COBWEB), "Netz vergeht nicht");
                        helper.succeed();
                    });
                });
    }

    /** Kriecher: die Finte bläht ihn auf, ohne dass er knallt; die Ranke zieht den Ritter heran. */
    private static void creeper(GameTestHelper helper) {
        floor(helper);
        LivingEntity knight = knight(helper, 7.5, 4.5);
        Creeper mob = monster(helper, ModEntities.CREEPER.get(), 1.5, 4.5, Temper.LAUERND, MoveKind.FEINT, MoveKind.VINE);
        boolean[] swelled = {false};
        helper.assertTrue(Combat.force(mob, MoveKind.FEINT, knight), "kein Kampf");
        ModGameTests.await(helper, () -> {
            swelled[0] |= mob.getSwelling(1.0f) > 0.3f;
            return Combat.current(mob) == null;
        }, 60, () -> "Finte endet nicht", () -> {
            helper.assertTrue(swelled[0], "Finte blähte nicht auf");
            helper.assertTrue(mob.isAlive() && mob.getSwellDir() <= 0, "Finte knallte (oder brennt weiter)");
            double before = knight.distanceTo(mob);
            helper.assertTrue(Combat.force(mob, MoveKind.VINE, knight), "kein Kampf");
            ModGameTests.await(helper, () -> knight.distanceTo(mob) < before - 2.0, 60,
                    () -> "Ranke zog nicht: " + before + " -> " + knight.distanceTo(mob), () -> {
                        mob.setSwellDir(-1);
                        Combat.pause(mob, 100000);
                        mob.discard();
                        helper.succeed();
                    });
        });
    }

    /** Fluchkreis: wer drin steht, wird langsam und schwach. */
    private static void curse(GameTestHelper helper) {
        floor(helper);
        LivingEntity knight = knight(helper, 7.5, 4.5);
        Mob mob = monster(helper, ModEntities.WITCH.get(), 1.5, 4.5, Temper.ZAEH, MoveKind.CURSE);
        run(helper, mob, MoveKind.CURSE, knight, 60, () -> knight.hasEffect(MobEffects.WEAKNESS) && knight.hasEffect(MobEffects.SLOWNESS),
                () -> "Fluchkreis wirkte nicht", helper::succeed);
    }

    /** Fangkreis: um den Ritter brechen Fangzähne hervor. */
    private static void fangs(GameTestHelper helper) {
        floor(helper);
        LivingEntity knight = knight(helper, 7.5, 4.5);
        Mob mob = monster(helper, ModEntities.EVOKER.get(), 1.5, 4.5, Temper.ZAEH, MoveKind.FANGS);
        ServerLevel level = helper.getLevel();
        run(helper, mob, MoveKind.FANGS, knight, 60,
                () -> level.getEntitiesOfClass(EvokerFangs.class, knight.getBoundingBox().inflate(3.0)).size() >= 12,
                () -> "zu wenige Fangzähne: " + level.getEntitiesOfClass(EvokerFangs.class, knight.getBoundingBox().inflate(3.0)).size(),
                helper::succeed);
    }

    /** Glutgeist: der Feuerring setzt den Ritter am Boden in Brand, die Flammensäule trifft ihn. */
    private static void fire(GameTestHelper helper) {
        floor(helper);
        LivingEntity knight = knight(helper, 6.5, 4.5);
        Mob mob = monster(helper, ModEntities.BLAZE.get(), 3.5, 4.5, Temper.ZAEH, MoveKind.FIRE_RING, MoveKind.PILLAR);
        mob.setNoGravity(true);
        run(helper, mob, MoveKind.FIRE_RING, knight, 60, () -> hurt(knight) > 0.0f && knight.isOnFire(), () -> "Feuerring traf nicht", () -> {
            knight.clearFire();
            float before = hurt(knight);
            helper.runAfterDelay(12, () -> run(helper, mob, MoveKind.PILLAR, knight, 60, () -> hurt(knight) > before,
                    () -> "Flammensäule traf nicht", helper::succeed));
        });
    }

    /** Kampfschrei: die Artgenossen werden schneller und stärker; ein Rasender gerät verwundet in Raserei. */
    private static void roarFrenzy(GameTestHelper helper) {
        floor(helper);
        LivingEntity knight = knight(helper, 8.5, 4.5);
        Mob leader = monster(helper, ModEntities.ZOMBIE.get(), 1.5, 4.5, Temper.ANFUEHRER, MoveKind.ROAR);
        Mob ally = monster(helper, ModEntities.ZOMBIE.get(), 1.5, 1.5, Temper.RASEND);
        run(helper, leader, MoveKind.ROAR, knight, 40, () -> ally.hasEffect(MobEffects.SPEED) && ally.hasEffect(MobEffects.STRENGTH),
                () -> "Kampfschrei wirkte nicht", () -> {
                    helper.assertFalse(Combat.frenzied(ally), "Raserei zu früh");
                    double speed = ally.getAttributeValue(Attributes.MOVEMENT_SPEED);
                    ally.setHealth(ally.getMaxHealth() * 0.4f);
                    ModGameTests.await(helper, () -> Combat.frenzied(ally), 20, () -> "keine Raserei", () -> {
                        helper.assertTrue(ally.getAttributeValue(Attributes.MOVEMENT_SPEED) > speed, "Raserei macht nicht schneller");
                        helper.succeed();
                    });
                });
    }

    /** Schmetterlandung: der große Schleim springt und landet mit Wucht. */
    private static void burst(GameTestHelper helper) {
        floor(helper);
        LivingEntity knight = knight(helper, 6.5, 4.5);
        // erst groß, dann in die Welt (die kleinsten Schleime haben keinen Kampfstil)
        io.github.sirschrolli.kingdomsatwar.entity.creature.monster.Ooze mob = ModEntities.SLIME.get().create(helper.getLevel(),
                EntitySpawnReason.MOB_SUMMONED);
        mob.setSize(3, true);
        Vec3 at = helper.absoluteVec(new Vec3(2.5, 1.0, 4.5));
        mob.snapTo(at.x, at.y, at.z, 0.0f, 0.0f);
        mob.setPersistenceRequired();
        helper.getLevel().addFreshEntity(mob);
        helper.assertTrue(Combat.fight(mob) != null, "großer Schleim ohne Kampfstil");
        Combat.setStyle(mob, new Style(Temper.UNGESTUEM, List.of(MoveKind.BURST), 1.0f));
        Combat.pause(mob, 100000);
        run(helper, mob, MoveKind.BURST, knight, 80, () -> hurt(knight) > 0.0f, () -> "Schmetterlandung traf nicht", helper::succeed);
    }

    /** Hinterhalt: der Leerwandler steht danach hinter dem Ritter und trifft ihn. */
    private static void ambush(GameTestHelper helper) {
        floor(helper);
        LivingEntity knight = knight(helper, 4.5, 4.5);
        knight.setYRot(0.0f);
        knight.setYHeadRot(0.0f);
        Mob mob = monster(helper, ModEntities.ENDERMAN.get(), 4.5, 8.0, Temper.ZAEH, MoveKind.AMBUSH);
        run(helper, mob, MoveKind.AMBUSH, knight, 60, () -> hurt(knight) > 0.0f,
                () -> "Hinterhalt traf nicht (" + mob.position() + ", Ritter " + knight.position() + ")", () -> {
                    // „hinter“ dem Ritter: er schaut nach Süden (+z), der Leerwandler steht nördlich von ihm
                    helper.assertTrue(mob.getZ() < knight.getZ(), "nicht hinter dem Ritter: " + mob.position());
                    helper.succeed();
                });
    }

    // =====================================================================================
    // seit 1.0 Beta 8
    // =====================================================================================

    private static int slowness(LivingEntity e) {
        var effect = e.getEffect(MobEffects.SLOWNESS);
        return effect == null ? -1 : effect.getAmplifier();
    }

    /** Fußfeger: der Ritter vor ihm strauchelt (kaum ein Schritt) und nimmt ein wenig Schaden. */
    private static void trip(GameTestHelper helper) {
        floor(helper);
        LivingEntity knight = knight(helper, 5.6, 4.5);
        Mob mob = monster(helper, ModEntities.ZOMBIE.get(), 3.5, 4.5, Temper.UNGESTUEM, MoveKind.TRIP);
        run(helper, mob, MoveKind.TRIP, knight, 50, () -> slowness(knight) >= 3 && hurt(knight) > 0.0f,
                () -> "Fußfeger: Langsamkeit " + slowness(knight) + ", Schaden " + hurt(knight), helper::succeed);
    }

    /** Rückhand: der Ritter wird getroffen und fortgeschleudert. */
    private static void backhand(GameTestHelper helper) {
        floor(helper);
        LivingEntity knight = knight(helper, 5.4, 4.5);
        Vec3 start = knight.position();
        Mob mob = monster(helper, ModEntities.VINDICATOR.get(), 3.5, 4.5, Temper.UNGESTUEM, MoveKind.BACKHAND);
        mob.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_AXE));
        run(helper, mob, MoveKind.BACKHAND, knight, 50,
                () -> hurt(knight) > 0.0f && (knight.getDeltaMovement().horizontalDistance() > 0.8 || knight.position().distanceTo(start) > 1.5),
                () -> "Rückhand: Schaden " + hurt(knight) + ", Schwung " + knight.getDeltaMovement(), helper::succeed);
    }

    /** Kopfstoß: der Verwüster rammt den Ritter, der taumelt benommen. */
    private static void headbutt(GameTestHelper helper) {
        floor(helper);
        LivingEntity knight = knight(helper, 6.0, 4.5);
        Mob mob = monster(helper, ModEntities.RAVAGER.get(), 1.8, 4.5, Temper.UNGESTUEM, MoveKind.HEADBUTT);
        run(helper, mob, MoveKind.HEADBUTT, knight, 60, () -> knight.hasEffect(MobEffects.NAUSEA) && hurt(knight) > 0.0f,
                () -> "Kopfstoß traf nicht (" + mob.position() + ")", helper::succeed);
    }

    /** Entwaffnen: die Schläge des Ritters sind danach kraftlos (Schwäche II). */
    private static void disarm(GameTestHelper helper) {
        floor(helper);
        LivingEntity knight = knight(helper, 5.2, 4.5);
        knight.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        knight.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
        Mob mob = monster(helper, ModEntities.ZOMBIE.get(), 3.5, 4.5, Temper.ZAEH, MoveKind.DISARM);
        run(helper, mob, MoveKind.DISARM, knight, 50,
                () -> knight.getEffect(MobEffects.WEAKNESS) != null && knight.getEffect(MobEffects.WEAKNESS).getAmplifier() >= 1,
                () -> "Entwaffnen wirkte nicht", helper::succeed);
    }

    /** Lebensraub: was der Treffer nimmt, heilt den Wiedergänger. */
    private static void leech(GameTestHelper helper) {
        floor(helper);
        LivingEntity knight = knight(helper, 5.2, 4.5);
        Mob mob = monster(helper, ModEntities.ZOMBIE.get(), 3.5, 4.5, Temper.RASEND, MoveKind.LEECH);
        mob.setHealth(mob.getMaxHealth() * 0.4f);
        float before = mob.getHealth();
        run(helper, mob, MoveKind.LEECH, knight, 60, () -> mob.getHealth() > before + 0.5f && hurt(knight) > 0.0f,
                () -> "Lebensraub: Leben " + before + " -> " + mob.getHealth() + ", Schaden " + hurt(knight), () -> {
                    helper.assertTrue(mob.getHealth() - before <= mob.getMaxHealth() * 0.25f + 0.01f, "heilt zu viel: " + (mob.getHealth() - before));
                    helper.succeed();
                });
    }

    /** Rüstungsbrecher: die Rüstung des Ritters ist danach zerbeult (weniger Rüstung). */
    private static void sunder(GameTestHelper helper) {
        floor(helper);
        LivingEntity knight = knight(helper, 5.3, 4.5);
        knight.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
        Mob mob = monster(helper, ModEntities.VINDICATOR.get(), 3.5, 4.5, Temper.ZAEH, MoveKind.SUNDER);
        mob.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_AXE));
        helper.runAfterDelay(1, () -> {
            double armor = knight.getAttributeValue(Attributes.ARMOR);
            run(helper, mob, MoveKind.SUNDER, knight, 60, () -> knight.hasEffect(io.github.sirschrolli.kingdomsatwar.registry.ModEffects.DENTED_ARMOR),
                    () -> "Rüstungsbrecher wirkte nicht (Schaden " + hurt(knight) + ")", () -> {
                        helper.assertTrue(knight.getAttributeValue(Attributes.ARMOR) <= armor - 3.9,
                                "Rüstung nicht zerbeult: " + armor + " -> " + knight.getAttributeValue(Attributes.ARMOR));
                        helper.succeed();
                    });
        });
    }

    /** Erdstoß: die Felsspitzen laufen über den Boden und werfen den Ritter hoch. */
    private static void quake(GameTestHelper helper) {
        floor(helper);
        LivingEntity knight = knight(helper, 7.2, 4.5);
        Mob mob = monster(helper, ModEntities.RAVAGER.get(), 1.5, 4.5, Temper.ZAEH, MoveKind.QUAKE);
        run(helper, mob, MoveKind.QUAKE, knight, 70, () -> hurt(knight) > 0.0f, () -> "Erdstoß traf nicht", helper::succeed);
    }

    /** Frostatem: der Ritter im Kegel wird langsam und beginnt zu erfrieren. */
    private static void frostBreath(GameTestHelper helper) {
        floor(helper);
        LivingEntity knight = knight(helper, 6.3, 4.5);
        Mob mob = monster(helper, ModEntities.ZOMBIE.get(), 3.5, 4.5, Temper.UNGESTUEM, MoveKind.FROST_BREATH);
        run(helper, mob, MoveKind.FROST_BREATH, knight, 60, () -> knight.getTicksFrozen() > 40 && knight.hasEffect(MobEffects.SLOWNESS),
                () -> "Frostatem: Frost " + knight.getTicksFrozen(), helper::succeed);
    }

    /** Netzwurf: das Netz legt sich um den Ritter (er steckt fest) und löst sich nach einer Weile wieder. */
    private static void net(GameTestHelper helper) {
        floor(helper);
        LivingEntity knight = knight(helper, 7.5, 4.5);
        Mob mob = monster(helper, ModEntities.ZOMBIE.get(), 1.5, 4.5, Temper.UNGESTUEM, MoveKind.NET);
        ServerLevel level = helper.getLevel();
        helper.assertTrue(Combat.force(mob, MoveKind.NET, knight), "kein Kampf");
        ModGameTests.await(helper, () -> slowness(knight) >= 1, 80, () -> "Netz traf nicht", () -> {
            BlockPos feet = knight.blockPosition();
            helper.assertTrue(level.getBlockState(feet).is(io.github.sirschrolli.kingdomsatwar.registry.ArenaGear.GLADIATOR_NET_BLOCK.get()),
                    "kein Netz um den Ritter");
            helper.runAfterDelay(io.github.sirschrolli.kingdomsatwar.block.arena.GladiatorNetBlock.LIFETIME + 10, () -> {
                helper.assertFalse(level.getBlockState(feet).is(io.github.sirschrolli.kingdomsatwar.registry.ArenaGear.GLADIATOR_NET_BLOCK.get()),
                        "Netz löst sich nicht");
                helper.succeed();
            });
        });
    }

    /** Speerwurf: der Wurfspeer trifft den Ritter – und niemand kann ihn aufheben. */
    private static void spear(GameTestHelper helper) {
        floor(helper);
        LivingEntity knight = knight(helper, 8.0, 4.5);
        Mob mob = monster(helper, ModEntities.SKELETON.get(), 1.0, 4.5, Temper.UNGESTUEM, MoveKind.SPEAR);
        mob.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
        ServerLevel level = helper.getLevel();
        boolean[] seen = {false};
        helper.assertTrue(Combat.force(mob, MoveKind.SPEAR, knight), "kein Kampf");
        ModGameTests.await(helper, () -> {
            for (var spear : level.getEntitiesOfClass(io.github.sirschrolli.kingdomsatwar.knight.ThrownWeaponEntity.class,
                    ModGameTests.ownArea(helper, 8.0), s -> s.getOwner() == mob)) {
                seen[0] = true;
                helper.assertTrue(spear.pickup == AbstractArrow.Pickup.DISALLOWED, "der Speer eines Monsters ließe sich aufheben");
            }
            return hurt(knight) > 0.0f;
        }, 60, () -> "Speer traf nicht (geworfen: " + seen[0] + ")", () -> {
            helper.assertTrue(seen[0], "kein Wurfspeer");
            helper.succeed();
        });
    }

    /** Splitterfächer: fünf Splitter auf einmal (beim Glutgeist Funken). */
    private static void shards(GameTestHelper helper) {
        floor(helper);
        LivingEntity knight = knight(helper, 7.5, 4.5);
        Mob mob = monster(helper, ModEntities.BLAZE.get(), 2.5, 4.5, Temper.ZAEH, MoveKind.SHARDS);
        mob.setNoGravity(true);
        ServerLevel level = helper.getLevel();
        java.util.function.Supplier<List<MonsterShot>> shots = () -> level.getEntitiesOfClass(MonsterShot.class, ModGameTests.ownArea(helper, 8.0),
                s -> s.getOwner() == mob);
        helper.assertTrue(Combat.force(mob, MoveKind.SHARDS, knight), "kein Kampf");
        ModGameTests.await(helper, () -> shots.get().size() >= 5, 50, () -> "Splitterfächer: " + shots.get().size() + " Splitter", () -> {
            helper.assertTrue(shots.get().stream().allMatch(s -> s.kind() == MonsterShot.Kind.SPARK), "keine Funken beim Glutgeist");
            ModGameTests.await(helper, () -> hurt(knight) > 0.0f, 40, () -> "kein Splitter traf", helper::succeed);
        });
    }

    /** Blitzschlag: wer im Kreis stehen bleibt, wird getroffen; wer hinaustritt, nicht. */
    private static void lightning(GameTestHelper helper) {
        floor(helper);
        LivingEntity knight = knight(helper, 7.0, 4.5);
        Mob mob = monster(helper, ModEntities.WITCH.get(), 1.5, 4.5, Temper.ZAEH, MoveKind.LIGHTNING);
        // nur der Blitz soll treffen (keine Tränke der Hexe dazwischen)
        mob.targetSelector.removeAllGoals(goal -> true);
        mob.setTarget(null);
        run(helper, mob, MoveKind.LIGHTNING, knight, 60, () -> hurt(knight) > 0.0f, () -> "Blitz traf nicht", () -> {
            float before = hurt(knight);
            helper.runAfterDelay(10, () -> {
                helper.assertTrue(Combat.force(mob, MoveKind.LIGHTNING, knight), "kein Kampf");
                // erst folgt der Kreis, dann steht er still – jetzt zur Seite treten
                helper.runAfterDelay(4 + SpecialMoves.Lightning.FOLLOW + 3, () -> {
                    Vec3 away = helper.absoluteVec(new Vec3(7.0, 1.0, 1.2));
                    knight.snapTo(away.x, away.y, away.z, 0.0f, 0.0f);
                });
                helper.runAfterDelay(4 + SpecialMoves.Lightning.DELAY + 8, () -> {
                    helper.assertTrue(hurt(knight) <= before + 0.01f, "Blitz traf, obwohl der Ritter hinaustrat: " + before + " -> " + hurt(knight));
                    helper.succeed();
                });
            });
        });
    }
}
