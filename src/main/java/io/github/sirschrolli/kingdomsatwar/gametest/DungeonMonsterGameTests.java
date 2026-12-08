package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonChampions;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonFurnisher;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonTheme;
import io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster.BoneCaller;
import io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster.DungeonMonster;
import io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster.FrostTortoise;
import io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster.HammerThrall;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierType;
import io.github.sirschrolli.kingdomsatwar.loot.ModLootTables;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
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
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Die Gegner der Dungeons (seit 3.2.11): alle sechzehn erscheinen, haben Beute und Künste (die sich auslösen lassen, ohne dass etwas
 * bricht) und stehen nicht unter den Bossen; einige Künste tun genau, was sie sollen (Grabstein-Schild, Panzer, Gebeine rufen,
 * Rüstungsbrecher, Heulen, Griff, Stromschlag, Hammerfaust); und die Champions (stärker, bessere Beute, wie oft) samt der Mischung
 * der Gegner je Dungeonart.
 */
final class DungeonMonsterGameTests {
    private static final Identifier TOWN = KingdomsAtWar.id("test_town");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> KINDS = test("dungeon_monster_kinds", DungeonMonsterGameTests::kinds);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> EFFECTS = test("dungeon_monster_effects",
            DungeonMonsterGameTests::effects);
    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> CHAMPION = test("dungeon_monster_champion",
            DungeonMonsterGameTests::champion);

    private DungeonMonsterGameTests() {}

    private static DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> test(String name, Consumer<GameTestHelper> function) {
        return ModGameTests.TEST_FUNCTIONS.register(name, () -> function);
    }

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : List.of(KINDS, EFFECTS, CHAMPION)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, TOWN, 600, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    /**
     * Die Gegner (in der Reihenfolge der Dungeonarten; seit 3.3.3 achtzehn mit Skarabäus und Sandgeist, seit 3.3.4 zwanzig mit Spinnling
     * und Weberin, seit 3.3.5 zweiundzwanzig mit Sporenbovist und Schreitpilz, seit 3.3.6 vierundzwanzig mit Aufziehsoldat und
     * Zahnradroller).
     */
    static List<Supplier<? extends EntityType<? extends Mob>>> all() {
        return List.of(ModEntities.GRAVE_WARDEN, ModEntities.CRYPT_CRAWLER, ModEntities.BONE_CALLER, ModEntities.WAILING_SPIRIT,
                ModEntities.SLAG_GOLEM, ModEntities.SPARK_IMP, ModEntities.HAMMER_THRALL, ModEntities.SOOT_WING,
                ModEntities.FROST_SPIRIT, ModEntities.ICE_SPIDER, ModEntities.RIME_WOLF, ModEntities.FROST_TORTOISE,
                ModEntities.SHELL_WARRIOR, ModEntities.DEEP_EEL, ModEntities.CORAL_GOLEM, ModEntities.SILT_KRAKEN,
                ModEntities.SCARAB, ModEntities.SAND_WRAITH, ModEntities.SPIDERLING, ModEntities.WEB_WEAVER, ModEntities.SPORE_PUFFER,
                ModEntities.SHROOM_WALKER, ModEntities.CLOCKWORK_SOLDIER, ModEntities.GEAR_ROLLER);
    }

    /** Ein freies, ebenes Feld (Stein, darüber Luft) und keine Wesen darauf. */
    private static void clear(GameTestHelper helper) {
        for (int x = 1; x <= 46; x++) {
            for (int z = 1; z <= 46; z++) {
                helper.setBlock(x, 0, z, Blocks.STONE);
                for (int y = 1; y <= 8; y++) {
                    helper.setBlock(x, y, z, Blocks.AIR);
                }
            }
        }
        for (Entity e : helper.getLevel().getEntities((Entity) null, AABB.encapsulatingFullBlocks(helper.absolutePos(new BlockPos(0, 0, 0)),
                helper.absolutePos(new BlockPos(47, 12, 47))), e -> !(e instanceof ServerPlayer))) {
            e.discard();
        }
    }

    private static <T extends Mob> T place(GameTestHelper helper, EntityType<T> type, double x, double z, float yaw) {
        T mob = helper.spawn(type, new BlockPos((int) x, 1, (int) z));
        Vec3 at = helper.absoluteVec(new Vec3(x, 1.0, z));
        mob.snapTo(at.x, at.y, at.z, yaw, 0.0f);
        mob.setYBodyRot(yaw);
        mob.setYHeadRot(yaw);
        mob.setPersistenceRequired();
        return mob;
    }

    /** Ein Ritter ohne eigenen Willen als Ziel (viel Leben, damit er alles aushält). */
    private static LivingEntity knight(GameTestHelper helper, double x, double z) {
        LivingEntity knight = helper.spawnWithNoFreeWill(ModEntities.SOLDIERS.get(SoldierType.KNIGHT).get(), new BlockPos((int) x, 1, (int) z));
        Vec3 at = helper.absoluteVec(new Vec3(x, 1.0, z));
        knight.snapTo(at.x, at.y, at.z, 180.0f, 0.0f);
        knight.getAttribute(Attributes.MAX_HEALTH).setBaseValue(800.0);
        knight.setHealth(800.0f);
        return knight;
    }

    // =====================================================================================
    // alle sechzehn
    // =====================================================================================

    /** Jeder erscheint, hat Leben, eine Beutetabelle und Künste, steht nicht unter den Bossen; jede Kunst läuft durch, ohne dass etwas bricht. */
    private static void kinds(GameTestHelper helper) {
        clear(helper);
        ServerLevel level = helper.getLevel();
        List<String> problems = new ArrayList<>();
        List<DungeonMonster> monsters = new ArrayList<>();
        List<LivingEntity> targets = new ArrayList<>();
        List<Supplier<? extends EntityType<? extends Mob>>> types = all();
        for (int i = 0; i < types.size(); i++) {
            EntityType<? extends Mob> type = types.get(i).get();
            String name = EntityType.getKey(type).getPath();
            // (sechs je Reihe, seit es zweiundzwanzig sind)
            double x = 4.5 + (i % 6) * 7.5;
            double z = 4.5 + (i / 6) * 11.0;
            Mob mob = place(helper, type, x, z, 0.0f);
            if (!(mob instanceof DungeonMonster monster)) {
                problems.add(name + " ist kein Dungeongegner");
                continue;
            }
            if (monster.getHealth() <= 0.0f || monster.getHealth() < monster.getMaxHealth()) {
                problems.add(name + ": Leben " + monster.getHealth() + "/" + monster.getMaxHealth());
            }
            if (monster.skillCount() < 1 || monster.skillCount() > DungeonMonster.MAX_SKILLS) {
                problems.add(name + ": " + monster.skillCount() + " Künste");
            }
            if (type.builtInRegistryHolder().is(net.neoforged.neoforge.common.Tags.EntityTypes.BOSSES)) {
                problems.add(name + " steht in c:bosses");
            }
            var key = type.getDefaultLootTable();
            if (key.isEmpty() || level.getServer().reloadableRegistries().getLootTable(key.get()) == LootTable.EMPTY) {
                problems.add(name + " hat keine Beutetabelle");
            }
            monsters.add(monster);
            targets.add(knight(helper, x, z + 3.0));
        }
        if (!problems.isEmpty()) {
            helper.fail(String.join("; ", problems));
            return;
        }
        // jede Kunst einmal, nacheinander (je Kunst Zeit genug für Ausholen und Nachspiel)
        for (int skill = 0; skill < DungeonMonster.MAX_SKILLS; skill++) {
            int s = skill;
            helper.runAfterDelay(5 + skill * 70, () -> {
                for (int i = 0; i < monsters.size(); i++) {
                    DungeonMonster monster = monsters.get(i);
                    if (monster.isAlive() && s < monster.skillCount()) {
                        monster.resetCooldowns();
                        monster.force(s, targets.get(i));
                    }
                }
            });
        }
        helper.runAfterDelay(5 + DungeonMonster.MAX_SKILLS * 70, () -> {
            Set<String> gone = new HashSet<>();
            for (DungeonMonster monster : monsters) {
                if (monster.isRemoved() && !monster.isDeadOrDying()) {
                    gone.add(EntityType.getKey(monster.getType()).getPath());
                }
            }
            helper.assertTrue(gone.isEmpty(), "verschwunden: " + gone);
            helper.succeed();
        });
    }

    // =====================================================================================
    // einzelne Künste
    // =====================================================================================

    /**
     * Was die Künste bewirken – acht kleine Felder nebeneinander: der Grabstein des Grabwächters hält Pfeile von vorn ab (von hinten
     * nicht), der eingeigelte Frostpanzer nimmt kaum Schaden und kommt nach dem Frostschlag wieder heraus, der Knochenrufer ruft ein, zwei
     * Gerippe, der Rüstungsbrecher beult die Rüstung ein, das Heulen stachelt das Rudel an, der Krake zieht heran, der Stromschlag
     * trifft, die Hammerfaust setzt in Brand.
     */
    private static void effects(GameTestHelper helper) {
        clear(helper);
        ServerLevel level = helper.getLevel();
        List<String> problems = new ArrayList<>();

        // 1. Grabwächter: Pfeil von vorn prallt ab, von hinten trifft er
        var warden = place(helper, ModEntities.GRAVE_WARDEN.get(), 5.5, 6.5, 0.0f);
        warden.setNoAi(true);
        // 2. Frostpanzer
        var tortoise = place(helper, ModEntities.FROST_TORTOISE.get(), 17.5, 6.5, 0.0f);
        LivingEntity tortoiseFoe = knight(helper, 17.5, 9.5);
        // 3. Knochenrufer
        var caller = place(helper, ModEntities.BONE_CALLER.get(), 29.5, 6.5, 0.0f);
        LivingEntity callerFoe = knight(helper, 29.5, 10.5);
        // 4. Hammerknecht
        var thrall = place(helper, ModEntities.HAMMER_THRALL.get(), 41.5, 6.5, 0.0f);
        // (ein Wiedergänger ohne eigenen Willen als Ziel: Soldaten legen ihre eigene Rüstung an)
        Mob thrallFoe = helper.spawnWithNoFreeWill(ModEntities.ZOMBIE.get(), new BlockPos(41, 1, 9));
        thrallFoe.snapTo(helper.absoluteVec(new Vec3(41.5, 1.0, 9.0)).x, helper.absoluteVec(new Vec3(41.5, 1.0, 9.0)).y,
                helper.absoluteVec(new Vec3(41.5, 1.0, 9.0)).z, 180.0f, 0.0f);
        thrallFoe.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200.0);
        thrallFoe.setHealth(200.0f);
        thrallFoe.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
        thrallFoe.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
        // 5. Raureifwölfe
        var wolf = place(helper, ModEntities.RIME_WOLF.get(), 5.5, 28.5, 0.0f);
        var mate = place(helper, ModEntities.RIME_WOLF.get(), 7.5, 28.5, 0.0f);
        LivingEntity wolfFoe = knight(helper, 6.5, 33.5);
        // 6. Schlickkrake
        var kraken = place(helper, ModEntities.SILT_KRAKEN.get(), 17.5, 28.5, 0.0f);
        LivingEntity krakenFoe = knight(helper, 17.5, 33.5);
        // 7. Tiefenaal
        var eel = place(helper, ModEntities.DEEP_EEL.get(), 29.5, 28.5, 0.0f);
        LivingEntity eelFoe = knight(helper, 29.5, 31.5);
        // 8. Schlackengolem
        var golem = place(helper, ModEntities.SLAG_GOLEM.get(), 41.5, 28.5, 0.0f);
        LivingEntity golemFoe = knight(helper, 41.5, 31.5);

        helper.runAfterDelay(1, () -> {
            // der Grabstein: vorn (Süden, Blick nach +z) prallt ab, hinten nicht
            Vec3 w = warden.position();
            Arrow front = new Arrow(level, w.x, w.y + 1.2, w.z + 2.0, new ItemStack(Items.ARROW), null);
            front.setDeltaMovement(0.0, 0.0, -1.0);
            float before = warden.getHealth();
            boolean hit = warden.hurtServer(level, level.damageSources().arrow(front, null), 5.0f);
            if (hit || warden.getHealth() < before) {
                problems.add("Grabwächter: Pfeil von vorn traf");
            }
            Arrow back = new Arrow(level, w.x, w.y + 1.2, w.z - 2.0, new ItemStack(Items.ARROW), null);
            back.setDeltaMovement(0.0, 0.0, 1.0);
            warden.setInvulnerableTime(0);
            if (!warden.hurtServer(level, level.damageSources().arrow(back, null), 5.0f)) {
                problems.add("Grabwächter: Pfeil von hinten prallte ab");
            }
            tortoise.force(1, tortoiseFoe);
            caller.force(1, callerFoe);
            thrall.force(0, thrallFoe);
            wolf.force(0, wolfFoe);
            kraken.force(1, krakenFoe);
            eel.force(0, eelFoe);
            golem.force(0, golemFoe);
        });
        double krakenStart = 5.0;
        float eelFoeStart = 800.0f;
        helper.runAfterDelay(9, () -> {
            if (!((FrostTortoise) tortoise).shelled()) {
                problems.add("Frostpanzer nicht eingeigelt");
            } else {
                float before = tortoise.getHealth();
                tortoise.setInvulnerableTime(0);
                tortoise.hurtServer(level, level.damageSources().generic(), 8.0f);
                if (before - tortoise.getHealth() > 2.5f) {
                    problems.add("Frostpanzer eingeigelt, verlor aber " + (before - tortoise.getHealth()));
                }
            }
        });
        helper.runAfterDelay(15, () -> {
            if (!wolf.hasEffect(MobEffects.SPEED) || !mate.hasEffect(MobEffects.SPEED)) {
                problems.add("Heulen: Rudel nicht angestachelt");
            }
        });
        helper.runAfterDelay(20, () -> {
            if (eelFoe.getHealth() > eelFoeStart - 4.0f) {
                problems.add("Stromschlag traf nicht (" + eelFoe.getHealth() + ")");
            }
            if (!golemFoe.isOnFire()) {
                problems.add("Hammerfaust: Ziel brennt nicht");
            }
            if (krakenFoe.distanceTo(kraken) > krakenStart - 0.8) {
                problems.add("Griff: nicht herangezogen (" + String.format(java.util.Locale.ROOT, "%.2f", krakenFoe.distanceTo(kraken)) + ")");
            }
        });
        helper.runAfterDelay(30, () -> {
            ItemStack worn = thrallFoe.getItemBySlot(EquipmentSlot.CHEST);
            if (worn.isEmpty() || worn.getDamageValue() < HammerThrall.ARMOR_DAMAGE / 2) {
                problems.add("Rüstungsbrecher: Rüstung unversehrt (" + (worn.isEmpty() ? "weg" : worn.getDamageValue()) + ", Leben "
                        + thrallFoe.getHealth() + ", Abstand " + String.format(java.util.Locale.ROOT, "%.2f", thrall.distanceTo(thrallFoe)) + ")");
            }
            int summons = level.getEntitiesOfClass(Mob.class, caller.getBoundingBox().inflate(12.0),
                    m -> m.entityTags().contains(BoneCaller.SUMMON_TAG)).size();
            if (summons < 1 || summons > BoneCaller.MAX_SUMMONS) {
                problems.add("Knochenrufer rief " + summons + " Gerippe");
            }
        });
        helper.runAfterDelay(90, () -> {
            if (((FrostTortoise) tortoise).shelled()) {
                problems.add("Frostpanzer kam nicht wieder heraus");
            }
            if (problems.isEmpty()) {
                helper.succeed();
            } else {
                helper.fail(String.join("; ", problems));
            }
        });
    }

    // =====================================================================================
    // Champions und die Mischung
    // =====================================================================================

    /**
     * Ein Champion hat zweieinhalbmal so viel Leben und anderthalbmal so viel Schaden (einmal gekrönt bleibt gekrönt), Name und Zeichen;
     * seine Beute stammt ab der dritten Ebene aus den Schatzkammern und bringt Goldmünzen. Wie oft: jeder zehnte Raum, tiefer öfter,
     * höchstens jeder fünfte. Und je Dungeonart lauern alle vier eigenen Gegner, nie ein Boss.
     */
    private static void champion(GameTestHelper helper) {
        clear(helper);
        ServerLevel level = helper.getLevel();
        Mob plain = place(helper, ModEntities.ZOMBIE.get(), 10.5, 10.5, 0.0f);
        Mob crowned = place(helper, ModEntities.ZOMBIE.get(), 14.5, 10.5, 0.0f);
        double health = plain.getMaxHealth();
        double damage = plain.getAttributeValue(Attributes.ATTACK_DAMAGE);
        DungeonChampions.crown(crowned, DungeonTheme.ICE, 3);
        DungeonChampions.crown(crowned, DungeonTheme.ICE, 3);
        helper.assertTrue(DungeonChampions.is(crowned), "kein Champion-Zeichen");
        helper.assertTrue(Math.abs(crowned.getMaxHealth() - health * DungeonChampions.HEALTH) < 0.01,
                "Leben " + crowned.getMaxHealth() + " statt " + health * DungeonChampions.HEALTH);
        helper.assertTrue(Math.abs(crowned.getHealth() - crowned.getMaxHealth()) < 0.01, "nicht voll geheilt");
        helper.assertTrue(Math.abs(crowned.getAttributeValue(Attributes.ATTACK_DAMAGE) - damage * DungeonChampions.DAMAGE) < 0.01,
                "Schaden " + crowned.getAttributeValue(Attributes.ATTACK_DAMAGE));
        helper.assertTrue(crowned.getCustomName() != null, "kein Name");
        helper.assertTrue(DungeonChampions.theme(crowned) == DungeonTheme.ICE && DungeonChampions.floor(crowned) == 3, "Herkunft vergessen");
        helper.assertTrue(DungeonChampions.lootTable(0) == ModLootTables.DUNGEON_ROOM, "Beute oben nicht aus den Räumen");
        helper.assertTrue(DungeonChampions.lootTable(DungeonChampions.TREASURE_FLOOR) == ModLootTables.DUNGEON_TREASURE, "Beute tief nicht aus den Schatzkammern");
        List<ItemStack> loot = DungeonChampions.bonusLoot(level, crowned, 0.0f);
        helper.assertTrue(loot.stream().anyMatch(s -> s.is(ModItems.GOLD_COIN.get())), "keine Goldmünzen");
        helper.assertTrue(loot.size() >= 2, "zu wenig Beute: " + loot);
        helper.assertTrue(Math.abs(DungeonChampions.roomChance(0) - 0.1f) < 1.0e-4 && Math.abs(DungeonChampions.roomChance(20) - 0.2f) < 1.0e-4,
                "Häufigkeit " + DungeonChampions.roomChance(0) + " / " + DungeonChampions.roomChance(20));
        // die Mischung je Dungeonart: alle vier eigenen Gegner kommen vor, nie ein Boss
        List<Supplier<? extends EntityType<? extends Mob>>> types = all();
        RandomSource random = RandomSource.create(3211L);
        for (DungeonTheme theme : DungeonTheme.values()) {
            Set<EntityType<?>> seen = new HashSet<>();
            for (int k = 0; k < 3000; k++) {
                EntityType<? extends Mob> type = DungeonFurnisher.monster(theme, random);
                helper.assertFalse(type.builtInRegistryHolder().is(net.neoforged.neoforge.common.Tags.EntityTypes.BOSSES),
                        theme + ": Boss unter den Gegnern");
                seen.add(type);
            }
            // (das Sandgrab hat zwei eigene – dazu Mumien und vertrocknete Gerippe –, das Spinnennest auch – dazu Spinnen und
            // Höhlenspinnen)
            int from = switch (theme) {
                case TOMB -> 16;
                case NEST -> 18;
                case FUNGAL -> 20;
                case CLOCKWORK -> 22;
                default -> theme.ordinal() * 4;
            };
            int to = theme == DungeonTheme.TOMB || theme == DungeonTheme.NEST || theme == DungeonTheme.FUNGAL || theme == DungeonTheme.CLOCKWORK
                    ? from + 2 : from + 4;
            for (int i = from; i < to; i++) {
                EntityType<? extends Mob> own = types.get(i).get();
                helper.assertTrue(seen.contains(own), theme + ": " + EntityType.getKey(own).getPath() + " lauert nie");
            }
        }
        helper.succeed();
    }
}
