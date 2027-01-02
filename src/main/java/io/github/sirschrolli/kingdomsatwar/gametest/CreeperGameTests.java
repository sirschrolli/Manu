package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.entity.combat.Combat;
import io.github.sirschrolli.kingdomsatwar.entity.combat.Family;
import io.github.sirschrolli.kingdomsatwar.entity.combat.MoveKind;
import io.github.sirschrolli.kingdomsatwar.entity.combat.Style;
import io.github.sirschrolli.kingdomsatwar.entity.combat.Temper;
import io.github.sirschrolli.kingdomsatwar.entity.creature.creeper.Aftermath;
import io.github.sirschrolli.kingdomsatwar.entity.creature.creeper.CreeperAct;
import io.github.sirschrolli.kingdomsatwar.entity.creature.creeper.CreeperClips;
import io.github.sirschrolli.kingdomsatwar.entity.creature.creeper.CreeperMotor;
import io.github.sirschrolli.kingdomsatwar.entity.creature.creeper.CreeperShot;
import io.github.sirschrolli.kingdomsatwar.entity.creature.creeper.CrystalSpear;
import io.github.sirschrolli.kingdomsatwar.entity.creature.creeper.GasCloud;
import io.github.sirschrolli.kingdomsatwar.entity.creature.creeper.KelpRope;
import io.github.sirschrolli.kingdomsatwar.entity.creature.creeper.RootSnare;
import io.github.sirschrolli.kingdomsatwar.entity.creature.monster.PlantCreeper;
import io.github.sirschrolli.kingdomsatwar.entity.creature.monster.PlantCreeper.Look;
import io.github.sirschrolli.kingdomsatwar.entity.miniboss.UrkriecherEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierType;
import io.github.sirschrolli.kingdomsatwar.registry.CreeperEntities;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.world.HillLairs;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Tests der Kriecher von 2.0: ihre Werte (auch bei denen aus älteren Spielständen), wer wo zu Hause ist, die Tarnung, die elf Attacken – jede gehört genau einer
 * Art –, die Explosion ohne einen einzigen zerstörten Block und was danach am Boden zurückbleibt.
 */
final class CreeperGameTests {
    private static final List<DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>>> TESTS = new ArrayList<>();
    private static final List<String> NAMES = new ArrayList<>();
    private static final List<Integer> TICKS = new ArrayList<>();

    static {
        add("creeper_kinds", 200, CreeperGameTests::kinds);
        add("creeper_homes", 100, CreeperGameTests::homes);
        add("creeper_old_saves", 200, CreeperGameTests::oldSaves);
        add("creeper_burst", 400, CreeperGameTests::burst);
        add("creeper_fuse", 700, CreeperGameTests::fuse);
        add("creeper_hide", 700, CreeperGameTests::hide);
        add("creeper_blind", 700, CreeperGameTests::blind);
        add("creeper_void", 500, CreeperGameTests::void_);
        add("creeper_aftermath", 900, CreeperGameTests::aftermath);
        add("creeper_roots", 400, CreeperGameTests::roots);
        add("creeper_spines", 300, CreeperGameTests::spines);
        add("creeper_avalanche", 400, CreeperGameTests::avalanche);
        add("creeper_spores", 300, CreeperGameTests::spores);
        add("creeper_seeds", 400, CreeperGameTests::seeds);
        add("creeper_cornered", 400, CreeperGameTests::cornered);
        add("creeper_gas", 400, CreeperGameTests::gas);
        add("creeper_rope", 400, CreeperGameTests::rope);
        add("creeper_roll", 400, CreeperGameTests::roll);
        add("creeper_crystals", 400, CreeperGameTests::crystals);
        add("creeper_embers", 400, CreeperGameTests::embers);
        add("creeper_pull", 400, CreeperGameTests::pull);
        add("creeper_eggs", 100, CreeperGameTests::eggs);
        add("urkriecher_sleep", 500, CreeperGameTests::giantSleeps);
        add("urkriecher_stomp", 300, CreeperGameTests::giantStomps);
        add("urkriecher_roots", 300, CreeperGameTests::giantRoots);
        add("urkriecher_seeds", 400, CreeperGameTests::giantSeeds);
        add("urkriecher_roar", 300, CreeperGameTests::giantRoars);
        add("urkriecher_death", 300, CreeperGameTests::giantDies);
        add("urkriecher_lairs", 200, CreeperGameTests::giantLairs);
    }

    private CreeperGameTests() {}

    private static void add(String name, int ticks, Consumer<GameTestHelper> test) {
        TESTS.add(ModGameTests.TEST_FUNCTIONS.register(name, () -> test));
        NAMES.add(name);
        TICKS.add(ticks);
    }

    static void init() {}

    static void register(RegisterGameTestsEvent event) {
        for (int i = 0; i < TESTS.size(); i++) {
            TownGameTests.own(event, TESTS.get(i), NAMES.get(i), TICKS.get(i));
        }
    }

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    private static int floor(GameTestHelper helper) {
        TownGameTests.clearArea(helper);
        return TownGameTests.ground(helper);
    }

    /** Ein Kriecher dieser Art, der keine Attacke von selbst beginnt. */
    private static PlantCreeper creeper(GameTestHelper helper, Look look, double x, double z, float yaw) {
        Vec3 at = helper.absoluteVec(new Vec3(x, TownGameTests.ground(helper), z));
        PlantCreeper mob = ModEntities.CREEPER.get().create(helper.getLevel(), EntitySpawnReason.MOB_SUMMONED);
        helper.assertTrue(mob != null, "kein Kriecher");
        mob.setLook(look);
        mob.snapTo(at.x, at.y, at.z, yaw, 0.0f);
        mob.setYBodyRot(yaw);
        mob.setYHeadRot(yaw);
        mob.setPersistenceRequired();
        helper.assertTrue(helper.getLevel().addFreshEntity(mob), "die Welt nimmt ihn nicht an");
        Combat.pause(mob, 100000);
        return mob;
    }

    private static LivingEntity knight(GameTestHelper helper, double x, double z) {
        LivingEntity knight = helper.spawnWithNoFreeWill(ModEntities.SOLDIERS.get(SoldierType.KNIGHT).get(), new BlockPos(1, TownGameTests.ground(helper), 1));
        knight.getAttribute(Attributes.MAX_HEALTH).setBaseValue(600.0);
        knight.setHealth(600.0f);
        knight.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0.0);
        Vec3 at = helper.absoluteVec(new Vec3(x, TownGameTests.ground(helper), z));
        knight.snapTo(at.x, at.y, at.z, 180.0f, 0.0f);
        return knight;
    }

    private static ServerPlayer player(GameTestHelper helper, double x, double z, float yaw) {
        ServerPlayer player = Fix11WesenGameTests.player(helper, "test-creeper", helper.absoluteVec(new Vec3(x, TownGameTests.ground(helper), z)), yaw);
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(400.0);
        player.setHealth(400.0f);
        helper.onEachTick(() -> {
            player.setOnGround(true);
            player.doTick();
        });
        return player;
    }

    private static float hurt(LivingEntity victim) {
        return victim.getMaxHealth() - victim.getHealth();
    }

    private static boolean near(double a, double b, double by) {
        return Math.abs(a - b) <= by;
    }

    private static void force(GameTestHelper helper, PlantCreeper mob, MoveKind kind, LivingEntity target) {
        Combat.setStyle(mob, new Style(Temper.ZAEH, List.of(kind), 1.0f));
        mob.setTarget(target);
        helper.assertTrue(Combat.force(mob, kind, target), "kein Kampf für " + kind);
    }

    /** Diese Art greift mit dieser Attacke einen Ritter an, der {@code far} Blöcke entfernt steht. */
    private static void attack(GameTestHelper helper, PlantCreeper mob, MoveKind kind, LivingEntity target) {
        helper.runAfterDelay(3, () -> force(helper, mob, kind, target));
    }

    private static <T extends Entity> List<T> around(GameTestHelper helper, Class<T> type) {
        Vec3 low = helper.absoluteVec(new Vec3(0.0, -4.0, 0.0));
        return helper.getLevel().getEntitiesOfClass(type, new AABB(low, low.add(48.0, 30.0, 48.0)));
    }

    /** Danach ist die Attacke vorbei, und er steht wieder frei. */
    private static void over(GameTestHelper helper, PlantCreeper mob) {
        ModGameTests.await(helper, () -> Combat.current(mob) == null && mob.motor().act() == CreeperAct.NONE, 120,
                () -> "die Attacke endet nicht (" + Combat.current(mob) + ", " + mob.motor().act() + ")", helper::succeed);
    }

    // =====================================================================================

    /** Elf Arten: jede mit eigenen Werten, eigener Größe, eigener Attacke – und allen Bewegungen, die der Server von ihr verlangt. */
    private static void kinds(GameTestHelper helper) {
        floor(helper);
        Set<MoveKind> moves = EnumSet.noneOf(MoveKind.class);
        for (Look look : Look.values()) {
            PlantCreeper mob = creeper(helper, look, 4 + look.ordinal() * 3.5, 8.5, 0.0f);
            helper.assertTrue(near(mob.getMaxHealth(), look.health, 0.01) && near(mob.getHealth(), look.health, 0.01), look + ": Leben " + mob.getHealth() + " von " + mob.getMaxHealth());
            helper.assertTrue(look.health >= 36.0, look + " hält nicht mehr aus als früher");
            helper.assertTrue(near(mob.getAttributeBaseValue(Attributes.MOVEMENT_SPEED), look.speed, 1.0e-4), look + ": Tempo");
            helper.assertTrue(near(mob.getBbWidth(), 0.6, 0.01) && near(mob.getBbHeight(), 1.7, 0.01), look + ": Größe " + mob.getBbWidth() + " × " + mob.getBbHeight());
            Family family = Family.of(mob);
            helper.assertTrue(family != null && Combat.fight(mob) != null && Combat.fight(mob).family == family, look + " kämpft wie " + (Combat.fight(mob) == null ? "keiner" : Combat.fight(mob).family));
            helper.assertTrue(family.pool(false).size() == 1 && moves.add(family.pool(false).getFirst()), look + " hat keine eigene Attacke: " + family.pool(false));
            Style style = Combat.style(mob);
            helper.assertTrue(style != null && style.moves().equals(family.pool(false)), look + " will etwas anderes: " + style);
            for (CreeperAct act : CreeperAct.values()) {
                String clip = act.clip(look.id());
                helper.assertTrue(clip == null || CreeperClips.of(look.id(), clip).ticks() > 0, look + " hat keine Bewegung für " + act + " (" + clip + ")");
            }
        }
        helper.assertTrue(moves.size() == Look.values().length, "nur " + moves.size() + " Attacken");
        for (Family family : Family.values()) {
            for (boolean ranged : new boolean[] {false, true}) {
                helper.assertTrue(family.name().startsWith("KRIECHER_") || family.pool(ranged).stream().noneMatch(moves::contains), family + " beherrscht eine Attacke der Kriecher");
            }
        }
        helper.succeed();
    }

    /** Wer wo zu Hause ist. */
    private static void homes(GameTestHelper helper) {
        var biomes = helper.getLevel().registryAccess().lookupOrThrow(Registries.BIOME);
        var homes = java.util.Map.ofEntries(java.util.Map.entry(Biomes.FOREST, Look.WALD), java.util.Map.entry(Biomes.PLAINS, Look.WALD), java.util.Map.entry(Biomes.DESERT, Look.WUESTE),
                java.util.Map.entry(Biomes.SNOWY_TAIGA, Look.SCHNEE), java.util.Map.entry(Biomes.JUNGLE, Look.DSCHUNGEL), java.util.Map.entry(Biomes.SWAMP, Look.SUMPF),
                java.util.Map.entry(Biomes.MANGROVE_SWAMP, Look.SUMPF), java.util.Map.entry(Biomes.BEACH, Look.KUESTE), java.util.Map.entry(Biomes.WINDSWEPT_HILLS, Look.BERG),
                java.util.Map.entry(Biomes.STONY_PEAKS, Look.BERG), java.util.Map.entry(Biomes.NETHER_WASTES, Look.GLUT), java.util.Map.entry(Biomes.END_HIGHLANDS, Look.LEERE));
        homes.forEach((biome, look) -> helper.assertTrue(PlantCreeper.lookFor(biomes.getOrThrow(biome), false) == look,
                biome.identifier() + ": " + PlantCreeper.lookFor(biomes.getOrThrow(biome), false) + " statt " + look));
        helper.assertTrue(PlantCreeper.lookFor(biomes.getOrThrow(Biomes.FOREST), true) == Look.HOEHLE, "unter Tage");
        // unter null, wo der Tiefenschiefer anfängt, sind sie aus Kristall
        ServerLevel level = helper.getLevel();
        BlockPos deep = new BlockPos(helper.absolutePos(BlockPos.ZERO).getX(), level.getMinY() + 6, helper.absolutePos(BlockPos.ZERO).getZ());
        helper.assertTrue(level.canSeeSky(deep) || PlantCreeper.lookFor(level, deep) == Look.TIEFE, "tief unten: " + PlantCreeper.lookFor(level, deep));
        helper.succeed();
    }

    /** Einer aus 1.1: halb tot, mit alten Grundwerten und einer Attacke, die es nicht mehr gibt. Er bekommt, was seiner Art zusteht, und behält seinen Anteil an Leben. */
    private static void oldSaves(GameTestHelper helper) {
        floor(helper);
        ServerLevel level = helper.getLevel();
        int x = 6;
        for (Look look : List.of(Look.WALD, Look.SCHNEE, Look.HOEHLE)) {
            PlantCreeper mob = creeper(helper, look, x, 8.5, 0.0f);
            x += 6;
            mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(20.0);
            mob.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.25);
            mob.setHealth(10.0f);
            Combat.setStyle(mob, new Style(Temper.LAUERND, List.of(MoveKind.FEINT), 1.0f));
            TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
            mob.saveWithoutId(out);
            CompoundTag tag = out.buildResult();
            mob.discard();
            PlantCreeper old = ModEntities.CREEPER.get().create(level, EntitySpawnReason.LOAD);
            old.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), tag));
            old.setUUID(UUID.randomUUID());
            helper.assertTrue(level.addFreshEntity(old), "die Welt nimmt ihn nicht an");
            helper.assertTrue(old.getLook() == look, look + " wurde " + old.getLook());
            helper.assertTrue(near(old.getMaxHealth(), look.health, 0.01) && near(old.getHealth(), look.health * 0.5, 0.05), look + ", von früher: Leben " + old.getHealth() + " von " + old.getMaxHealth());
            helper.assertTrue(near(old.getAttributeBaseValue(Attributes.MOVEMENT_SPEED), look.speed, 1.0e-4), look + ", von früher: Tempo");
            Style style = Combat.style(old);
            helper.assertTrue(style != null && style.moves().equals(Family.of(old).pool(false)), look + ", von früher: Attacke " + style);
        }
        helper.succeed();
    }

    /** Jede Art zerplatzt neben Glas, Truhe und Blumen, ohne dass etwas kaputtgeht; der Ritter daneben spürt es, und am Boden bleibt etwas zurück. */
    private static void burst(GameTestHelper helper) {
        int y = floor(helper);
        ServerLevel level = helper.getLevel();
        List<PlantCreeper> mobs = new ArrayList<>();
        List<LivingEntity> knights = new ArrayList<>();
        List<BlockPos> spots = new ArrayList<>();
        List<BlockState> blocks = new ArrayList<>();
        List<ItemEntity> items = new ArrayList<>();
        Block[] fragile = {Blocks.GLASS, Blocks.DANDELION, Blocks.TORCH, Blocks.OAK_LEAVES};
        for (Look look : Look.values()) {
            double x = 6.5 + look.ordinal() % 4 * 11.0;
            double z = 6.5 + look.ordinal() / 4 * 14.0;
            PlantCreeper mob = creeper(helper, look, x, z, 0.0f);
            mob.setNoAi(true);
            mobs.add(mob);
            knights.add(knight(helper, x, z + 2.2));
            for (int i = 0; i < fragile.length; i++) {
                BlockPos pos = BlockPos.containing(x + (i < 2 ? -2 : 2), y, z + (i % 2 == 0 ? -1 : 1));
                helper.setBlock(pos.below(), Blocks.GRASS_BLOCK);
                // (Laub ohne Baum verginge sonst von selbst)
                helper.setBlock(pos, fragile[i] == Blocks.OAK_LEAVES ? fragile[i].defaultBlockState().setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true) : fragile[i].defaultBlockState());
                spots.add(pos);
            }
            for (int dx = -4; dx <= 4; dx++) {
                for (int dz = -4; dz <= 4; dz++) {
                    spots.add(BlockPos.containing(x + dx, y - 1, z + dz));
                }
            }
            Vec3 at = helper.absoluteVec(new Vec3(x - 1.0, y + 0.1, z));
            ItemEntity item = new ItemEntity(level, at.x, at.y, at.z, new ItemStack(Items.DIAMOND), 0.0, 0.0, 0.0);
            item.setNeverPickUp();
            level.addFreshEntity(item);
            items.add(item);
        }
        helper.runAfterDelay(4, () -> {
            spots.forEach(pos -> blocks.add(helper.getBlockState(pos)));
            float[] before = new float[knights.size()];
            for (int i = 0; i < knights.size(); i++) {
                before[i] = hurt(knights.get(i));
                mobs.get(i).burst();
            }
            for (int i = 0; i < knights.size(); i++) {
                Look look = mobs.get(i).getLook();
                float by = hurt(knights.get(i)) - before[i];
                helper.assertTrue(by >= 5.0f, look + " tut kaum weh: " + by);          // (durch einen Ritterharnisch, zwei Blöcke daneben)
                helper.assertTrue(mobs.get(i).bursting() && !mobs.get(i).isAlive(), look + " lebt noch");
            }
            helper.runAfterDelay(3, () -> {
                for (int i = 0; i < mobs.size(); i++) {
                    Look look = mobs.get(i).getLook();
                    Aftermath left = Aftermath.near(level, mobs.get(i).position(), 2.5);
                    helper.assertTrue(left != null && left.look() == look, look + " lässt nichts zurück: " + left);
                }
                helper.runAfterDelay(PlantCreeper.SCATTERS + 4, () -> {
                    for (int i = 0; i < mobs.size(); i++) {
                        helper.assertTrue(mobs.get(i).isRemoved(), mobs.get(i).getLook() + " verschwindet nicht");
                        helper.assertTrue(items.get(i).isAlive(), mobs.get(i).getLook() + " hat den Diamanten zerstört");
                    }
                    for (int i = 0; i < spots.size(); i++) {
                        helper.assertTrue(helper.getBlockState(spots.get(i)) == blocks.get(i), "Block " + blocks.get(i) + " bei " + spots.get(i) + " ist jetzt " + helper.getBlockState(spots.get(i)));
                    }
                    helper.assertTrue(helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absoluteVec(Vec3.ZERO), helper.absoluteVec(new Vec3(48, 20, 48))),
                            e -> !e.getItem().is(Items.DIAMOND) && !(e.getItem().is(Items.GUNPOWDER))).isEmpty(), "etwas ist zerbrochen");
                    helper.succeed();
                });
            });
        });
    }

    /** Von selbst: Er sieht den Spieler, läuft hin, die Lunte brennt; läuft man fort, erlischt sie, bleibt man, geht er hoch. */
    private static void fuse(GameTestHelper helper) {
        floor(helper);
        ServerPlayer player = player(helper, 24.5, 24.5, 180.0f);
        PlantCreeper mob = creeper(helper, Look.WALD, 24.5, 14.5, 0.0f);
        ModGameTests.await(helper, () -> mob.getSwelling(1.0f) > 0.35f, 200, () -> "er zündet nicht (Abstand " + mob.distanceTo(player) + ", Ziel " + mob.getTarget() + ")", () -> {
            Vec3 away = helper.absoluteVec(new Vec3(24.5, TownGameTests.ground(helper), 34.5));
            player.snapTo(away.x, away.y, away.z, 180.0f, 0.0f);
            ModGameTests.await(helper, () -> mob.getSwelling(1.0f) <= 0.01f && mob.isAlive(), 60, () -> "die Lunte erlischt nicht: " + mob.getSwelling(1.0f), () ->
                    ModGameTests.await(helper, () -> mob.bursting(), 300, () -> "er kommt nicht wieder (Abstand " + mob.distanceTo(player) + ")", () -> {
                        helper.assertTrue(hurt(player) > 5.0f, "kaum Schaden: " + hurt(player));
                        Fix11WesenGameTests.leave(player);
                        helper.succeed();
                    }));
        });
    }

    /** Die Tarnung: Er steht still da; wer weit genug vorbeigeht, merkt nichts; wer zu nahe kommt, dem springt er entgegen. Auch ein Schlag weckt ihn. */
    private static void hide(GameTestHelper helper) {
        int y = floor(helper);
        ServerPlayer player = player(helper, 24.5, 40.5, 180.0f);
        PlantCreeper mob = creeper(helper, Look.WUESTE, 24.5, 12.5, 0.0f);
        PlantCreeper other = creeper(helper, Look.SCHNEE, 8.5, 12.5, 0.0f);
        helper.setBlock(new BlockPos(24, y - 1, 12), Blocks.SAND);
        helper.setBlock(new BlockPos(8, y - 1, 12), Blocks.SNOW_BLOCK);
        mob.setTarget(null);
        mob.motor().hide(true);
        other.motor().hide(true);
        helper.runAfterDelay(40, () -> {
            helper.assertTrue(mob.lurking() && other.lurking(), "er hält nicht still: " + mob.act() + ", " + other.act());
            helper.assertTrue(mob.getBbHeight() < 1.0f, "sein Kasten ragt aus dem Versteck: " + mob.getBbHeight());
            Vec3 past = helper.absoluteVec(new Vec3(24.5, y, 19.5));
            player.snapTo(past.x, past.y, past.z, 180.0f, 0.0f);
            Vec3 stood = mob.position();
            helper.runAfterDelay(60, () -> {
                helper.assertTrue(mob.lurking() && mob.getTarget() == null && mob.position().distanceTo(stood) < 0.2, "er verrät sich auf sieben Blöcke: " + mob.act());
                other.hurtServer(helper.getLevel(), helper.getLevel().damageSources().playerAttack(player), 1.0f);
                helper.assertTrue(!other.lurking(), "ein Schlag weckt ihn nicht");
                Vec3 close = helper.absoluteVec(new Vec3(24.5, y, 12.5 + CreeperMotor.POUNCE - 0.8));
                player.snapTo(close.x, close.y, close.z, 180.0f, 0.0f);
                ModGameTests.await(helper, () -> !mob.lurking() && mob.getTarget() == player && mob.getBbHeight() > 1.6f, 30, () -> "er bricht nicht hervor: " + mob.act() + ", " + mob.getBbHeight(), () -> {
                    Fix11WesenGameTests.leave(player);
                    helper.succeed();
                });
            });
        });
    }

    /** Der Höhlenkriecher ist blind: Wer stillsteht, den bemerkt er nicht; wer rennt, den hört er – und wer dann wieder still wird, den verliert er. */
    private static void blind(GameTestHelper helper) {
        int y = floor(helper);
        ServerPlayer player = player(helper, 24.5, 24.5, 180.0f);
        PlantCreeper mob = creeper(helper, Look.HOEHLE, 24.5, 14.5, 0.0f);
        boolean[] runs = {false};
        int[] step = {0};
        helper.onEachTick(() -> {
            if (runs[0]) {
                Vec3 at = helper.absoluteVec(new Vec3(24.5 + 3.0 * Math.sin(step[0]++ * 0.12), y, 24.5));
                player.setSprinting(true);
                player.xo = player.getX();
                player.zo = player.getZ();
                player.setPos(at.x, at.y, at.z);
            }
        });
        helper.runAfterDelay(80, () -> {
            helper.assertTrue(mob.getTarget() == null, "er hört jemanden, der still dasteht");
            runs[0] = true;
            ModGameTests.await(helper, () -> mob.getTarget() == player, 60, () -> "er hört den Laufenden nicht", () -> {
                runs[0] = false;
                player.setSprinting(false);
                // so weit weg, dass er nicht gleich über ihn stolpert
                Vec3 off = helper.absoluteVec(new Vec3(40.5, y, 40.5));
                player.snapTo(off.x, off.y, off.z, 180.0f, 0.0f);
                ModGameTests.await(helper, () -> mob.getTarget() == null, 100, () -> "er verliert den Stillen nicht", () -> {
                    Fix11WesenGameTests.leave(player);
                    helper.succeed();
                });
            });
        });
    }

    /** Der Leerenkriecher verschwindet und steht gleich darauf hinter seinem Ziel. */
    private static void void_(GameTestHelper helper) {
        floor(helper);
        LivingEntity knight = knight(helper, 24.5, 30.5);
        PlantCreeper mob = creeper(helper, Look.LEERE, 24.5, 14.5, 0.0f);
        knight.setYRot(180.0f);
        mob.setTarget(knight);
        double before = mob.distanceTo(knight);
        ModGameTests.await(helper, () -> mob.act() == CreeperAct.APPEAR, 160, () -> "er springt nicht: " + mob.act() + ", Ziel " + mob.getTarget(), () -> {
            double far = mob.distanceTo(knight);
            helper.assertTrue(before > 14.0 && far < 7.0, "Abstand " + before + " -> " + far);
            helper.assertTrue(mob.getZ() > knight.getZ() - 1.5, "er steht nicht hinter ihm: " + mob.position().subtract(knight.position()));
            helper.succeed();
        });
    }

    /** Jedes der elf Felder wirkt auf seine Weise – aber nicht auf Monster –, und keines bleibt liegen. */
    private static void aftermath(GameTestHelper helper) {
        floor(helper);
        ServerLevel level = helper.getLevel();
        List<Aftermath> fields = new ArrayList<>();
        List<LivingEntity> knights = new ArrayList<>();
        for (Look look : Look.values()) {
            double x = 6.5 + look.ordinal() % 4 * 11.0;
            double z = 6.5 + look.ordinal() / 4 * 14.0;
            LivingEntity knight = knight(helper, x + 0.6, z);
            knights.add(knight);
            fields.add(Aftermath.leave(level, look, helper.absoluteVec(new Vec3(x, TownGameTests.ground(helper), z)), 1.0f, 120));
        }
        PlantCreeper mob = creeper(helper, Look.WALD, 6.5, 7.5, 0.0f);
        // sie treten auf der Stelle (die Stacheln spürt nur, wer sich bewegt)
        helper.onEachTick(() -> {
            LivingEntity sand = knights.get(Look.WUESTE.ordinal());
            sand.setDeltaMovement(sand.tickCount % 8 < 4 ? 0.16 : -0.16, sand.getDeltaMovement().y, 0.0);
        });
        boolean[] slow = new boolean[knights.size()];
        boolean[] special = new boolean[knights.size()];
        helper.onEachTick(() -> {
            for (int i = 0; i < knights.size(); i++) {
                LivingEntity k = knights.get(i);
                slow[i] |= k.hasEffect(MobEffects.SLOWNESS);
                special[i] |= switch (Look.values()[i]) {
                    case HOEHLE -> k.hasEffect(MobEffects.POISON) && k.hasEffect(MobEffects.NAUSEA);
                    case SUMPF -> k.hasEffect(MobEffects.POISON);
                    case DSCHUNGEL -> k.hasEffect(MobEffects.WEAKNESS);
                    case SCHNEE -> k.getTicksFrozen() > 60;
                    case GLUT -> k.isOnFire();
                    default -> true;
                };
            }
        });
        helper.runAfterDelay(124, () -> {
            for (int i = 0; i < knights.size(); i++) {
                Look look = Look.values()[i];
                helper.assertTrue(fields.get(i).isRemoved(), look + ": das Feld bleibt liegen");
                helper.assertTrue(special[i], look + ": das Feld wirkt nicht");
                boolean slows = look == Look.WALD || look == Look.SCHNEE || look == Look.SUMPF || look == Look.KUESTE || look == Look.BERG;
                helper.assertTrue(!slows || slow[i], look + ": das Feld hält nicht auf");
                boolean hurts = look != Look.BERG && look != Look.SCHNEE && look != Look.SUMPF;
                helper.assertTrue(!hurts || hurt(knights.get(i)) > 0.5f, look + ": das Feld tut nicht weh");
            }
            helper.assertTrue(hurt(mob) <= 0.0f && !mob.hasEffect(MobEffects.SLOWNESS), "es trifft auch Kriecher");
            helper.succeed();
        });
    }

    // =====================================================================================
    // Die Attacken
    // =====================================================================================

    /** Wurzeln packen den Ritter und halten ihn fest; wer rechtzeitig weggeht, entkommt. */
    private static void roots(GameTestHelper helper) {
        int y = floor(helper);
        LivingEntity knight = knight(helper, 24.5, 22.5);
        PlantCreeper mob = creeper(helper, Look.WALD, 24.5, 15.5, 0.0f);
        mob.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.0);                                // (sonst nutzt er den Griff, geht hin und zündet)
        attack(helper, mob, MoveKind.ROOTS, knight);
        ModGameTests.await(helper, () -> around(helper, RootSnare.class).stream().anyMatch(r -> r.holds(knight)), 90, () -> "sie packen nicht zu (" + around(helper, RootSnare.class).size() + ")", () -> {
            helper.assertTrue(knight.getAttributeValue(Attributes.MOVEMENT_SPEED) < 1.0e-3, "er kann noch laufen: " + knight.getAttributeValue(Attributes.MOVEMENT_SPEED));
            ModGameTests.await(helper, () -> around(helper, RootSnare.class).isEmpty(), RootSnare.HOLDS + RootSnare.SINKS + 40, () -> "sie lassen nicht los", () -> {
                helper.assertTrue(knight.getAttributeValue(Attributes.MOVEMENT_SPEED) > 0.01, "er hängt noch fest");
                ModGameTests.await(helper, () -> Combat.current(mob) == null, 60, () -> "der Griff endet nicht", () -> {
                    float before = hurt(knight);
                    mob.setTarget(knight);
                    force(helper, mob, MoveKind.ROOTS, knight);
                    ModGameTests.await(helper, () -> !around(helper, RootSnare.class).isEmpty(), 60, () -> "keine zweiten Wurzeln", () -> {
                        Vec3 away = helper.absoluteVec(new Vec3(32.5, y, 30.5));
                        knight.snapTo(away.x, away.y, away.z, 180.0f, 0.0f);
                        helper.runAfterDelay(RootSnare.WARNS + 12, () -> {
                            helper.assertTrue(hurt(knight) <= before && knight.getAttributeValue(Attributes.MOVEMENT_SPEED) > 0.01, "gepackt, obwohl er weggegangen ist");
                            helper.succeed();
                        });
                    });
                });
            });
        });
    }

    /** Ein Fächer Stacheln: Wer davorsteht, wird getroffen. */
    private static void spines(GameTestHelper helper) {
        floor(helper);
        LivingEntity knight = knight(helper, 24.5, 22.5);
        PlantCreeper mob = creeper(helper, Look.WUESTE, 24.5, 15.5, 0.0f);
        attack(helper, mob, MoveKind.SPINES, knight);
        int[] most = {0};
        helper.onEachTick(() -> most[0] = Math.max(most[0], around(helper, CreeperShot.class).size()));
        ModGameTests.await(helper, () -> hurt(knight) > 0.0f, 90, () -> "kein Stachel trifft (" + most[0] + " flogen)", () -> {
            helper.assertTrue(most[0] >= 6, "nur " + most[0] + " Stacheln");
            helper.assertTrue(hurt(knight) <= 24.0f, "zu viel Schaden: " + hurt(knight));
            over(helper, mob);
        });
    }

    /** Das Eisvieh stürmt los und wirft den Ritter um. */
    private static void avalanche(GameTestHelper helper) {
        floor(helper);
        LivingEntity knight = knight(helper, 24.5, 24.5);
        PlantCreeper mob = creeper(helper, Look.SCHNEE, 24.5, 14.5, 0.0f);
        attack(helper, mob, MoveKind.AVALANCHE, knight);
        Vec3 stood = knight.position();
        ModGameTests.await(helper, () -> hurt(knight) > 0.0f, 140, () -> "er trifft nicht (Abstand " + mob.distanceTo(knight) + ", " + mob.act() + ")", () -> {
            helper.assertTrue(knight.getTicksFrozen() > 50, "ihm wird nicht kalt");
            ModGameTests.await(helper, () -> knight.position().distanceTo(stood) > 1.5, 30, () -> "er fliegt nicht: " + knight.position().distanceTo(stood), () -> over(helper, mob));
        });
    }

    /** In der Sporenwolke sieht man nichts mehr. */
    private static void spores(GameTestHelper helper) {
        floor(helper);
        LivingEntity knight = knight(helper, 24.5, 18.5);
        PlantCreeper mob = creeper(helper, Look.HOEHLE, 24.5, 15.5, 0.0f);
        attack(helper, mob, MoveKind.SPORE_CLOUD, knight);
        ModGameTests.await(helper, () -> knight.hasEffect(MobEffects.BLINDNESS) && knight.hasEffect(MobEffects.POISON), 90, () -> "die Wolke wirkt nicht", () -> over(helper, mob));
    }

    /** Die Kapsel fliegt im Bogen, springt auf und geht hoch – ohne den Boden zu zerstören. */
    private static void seeds(GameTestHelper helper) {
        int y = floor(helper);
        LivingEntity knight = knight(helper, 24.5, 26.5);
        PlantCreeper mob = creeper(helper, Look.DSCHUNGEL, 24.5, 14.5, 0.0f);
        BlockPos glass = new BlockPos(25, y, 27);
        helper.setBlock(glass, Blocks.GLASS);
        attack(helper, mob, MoveKind.SEEDS, knight);
        ModGameTests.await(helper, () -> !around(helper, CreeperShot.class).isEmpty(), 90, () -> "er wirft nicht", () ->
                ModGameTests.await(helper, () -> hurt(knight) > 0.0f, 90, () -> "die Kapsel trifft nicht", () -> {
                    helper.assertTrue(helper.getBlockState(glass).is(Blocks.GLASS), "das Glas ist zersprungen");
                    over(helper, mob);
                }));
    }

    /** Er weicht zurück und kommt nicht weg: Werfen muss er trotzdem. */
    private static void cornered(GameTestHelper helper) {
        int y = floor(helper);
        for (int x = 12; x <= 37; x++) {                                                // (nur auf festem Grund sucht er sich einen Platz)
            for (int z = 3; z <= 22; z++) {
                helper.setBlock(new BlockPos(x, y - 1, z), Blocks.STONE);
            }
        }
        LivingEntity knight = knight(helper, 24.5, 20.5);
        PlantCreeper mob = creeper(helper, Look.DSCHUNGEL, 24.5, 15.5, 0.0f);
        mob.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.0);
        helper.runAfterDelay(3, () -> mob.setTarget(knight));
        ModGameTests.await(helper, () -> !mob.getNavigation().isDone(), 200, () -> "er weicht nicht zurück (Ziel " + mob.getTarget() + ", Abstand " + mob.distanceTo(knight)
                + ", " + mob.act() + ")", () -> {
            force(helper, mob, MoveKind.SEEDS, knight);
            ModGameTests.await(helper, () -> !around(helper, CreeperShot.class).isEmpty(), 90, () -> "er wirft nicht: " + Combat.current(mob) + ", " + mob.act(), helper::succeed);
        });
    }

    /** Das Faulgas treibt auf den Ritter zu, vergiftet ihn und entzündet sich. */
    private static void gas(GameTestHelper helper) {
        floor(helper);
        LivingEntity knight = knight(helper, 24.5, 20.5);
        PlantCreeper mob = creeper(helper, Look.SUMPF, 24.5, 15.5, 0.0f);
        attack(helper, mob, MoveKind.SWAMP_GAS, knight);
        ModGameTests.await(helper, () -> !around(helper, GasCloud.class).isEmpty(), 90, () -> "kein Gas", () ->
                ModGameTests.await(helper, () -> knight.isOnFire() && hurt(knight) > 2.0f, GasCloud.DRIFTS + 20,
                        () -> "es zündet nicht bei ihm (Schaden " + hurt(knight) + ", Abstand " + around(helper, GasCloud.class).stream().map(g -> g.distanceTo(knight)).toList() + ")", () -> over(helper, mob)));
    }

    /** Das Tangseil zieht den Ritter heran. */
    private static void rope(GameTestHelper helper) {
        floor(helper);
        LivingEntity knight = knight(helper, 24.5, 24.5);
        PlantCreeper mob = creeper(helper, Look.KUESTE, 24.5, 15.5, 0.0f);
        double before = knight.distanceTo(mob);
        attack(helper, mob, MoveKind.KELP_ROPE, knight);
        ModGameTests.await(helper, () -> around(helper, KelpRope.class).stream().anyMatch(r -> r.caught() == knight), 90, () -> "es fängt ihn nicht", () ->
                ModGameTests.await(helper, () -> knight.distanceTo(mob) < before - 4.0, 60, () -> "es zieht nicht: " + before + " -> " + knight.distanceTo(mob), () -> {
                    mob.setSwellDir(-1);
                    ModGameTests.await(helper, () -> around(helper, KelpRope.class).isEmpty(), 60, () -> "das Seil bleibt", helper::succeed);
                }));
    }

    /** Der Fels rollt den Ritter nieder; Pfeile prallen dabei ab. */
    private static void roll(GameTestHelper helper) {
        floor(helper);
        ServerLevel level = helper.getLevel();
        LivingEntity knight = knight(helper, 24.5, 24.5);
        PlantCreeper mob = creeper(helper, Look.BERG, 24.5, 14.5, 0.0f);
        attack(helper, mob, MoveKind.BOULDER, knight);
        boolean[] arrow = {false};
        helper.onEachTick(() -> {
            if (!arrow[0] && mob.act() == CreeperAct.RUSH) {
                arrow[0] = true;
                var shaft = net.minecraft.world.entity.EntityTypes.ARROW.create(level, EntitySpawnReason.TRIGGERED);
                mob.hurtServer(level, level.damageSources().arrow(shaft, knight), 6.0f);
                helper.assertTrue(hurt(mob) <= 0.0f, "der Pfeil prallt nicht ab");
            }
        });
        ModGameTests.await(helper, () -> hurt(knight) > 0.0f, 140, () -> "er trifft nicht (Abstand " + mob.distanceTo(knight) + ", " + mob.act() + ")", () -> {
            helper.assertTrue(arrow[0], "er ist nicht gerollt");
            over(helper, mob);
        });
    }

    /** Speer um Speer schießt aus dem Boden auf den Ritter zu – und verschwindet wieder. */
    private static void crystals(GameTestHelper helper) {
        floor(helper);
        LivingEntity knight = knight(helper, 24.5, 22.5);
        PlantCreeper mob = creeper(helper, Look.TIEFE, 24.5, 15.5, 0.0f);
        attack(helper, mob, MoveKind.CRYSTALS, knight);
        int[] most = {0};
        helper.onEachTick(() -> most[0] = Math.max(most[0], around(helper, CrystalSpear.class).size()));
        ModGameTests.await(helper, () -> hurt(knight) > 0.0f, 120, () -> "kein Speer trifft (" + most[0] + ")", () ->
                ModGameTests.await(helper, () -> around(helper, CrystalSpear.class).isEmpty(), 100, () -> "sie bleiben stehen", () -> {
                    helper.assertTrue(most[0] >= 6, "nur " + most[0] + " Speere");
                    over(helper, mob);
                }));
    }

    /** Er rennt mitten durch den Ritter; hinter ihm brennt der Boden. */
    private static void embers(GameTestHelper helper) {
        floor(helper);
        LivingEntity knight = knight(helper, 24.5, 22.5);
        PlantCreeper mob = creeper(helper, Look.GLUT, 24.5, 14.5, 0.0f);
        attack(helper, mob, MoveKind.EMBERS, knight);
        ModGameTests.await(helper, () -> hurt(knight) > 0.0f && knight.isOnFire(), 140, () -> "er trifft nicht (Abstand " + mob.distanceTo(knight) + ", " + mob.act() + ")", () ->
                ModGameTests.await(helper, () -> mob.getZ() > knight.getZ() + 2.0, 60, () -> "er rennt nicht hindurch", () -> {
                    helper.assertTrue(around(helper, Aftermath.class).size() >= 4, "es brennt nicht hinter ihm: " + around(helper, Aftermath.class).size());
                    over(helper, mob);
                }));
    }

    /** Der Sog zieht den Ritter heran, dann schlagen die Schalen zu. */
    private static void pull(GameTestHelper helper) {
        floor(helper);
        LivingEntity knight = knight(helper, 24.5, 21.5);
        PlantCreeper mob = creeper(helper, Look.LEERE, 24.5, 15.5, 0.0f);
        double before = knight.distanceTo(mob);
        mob.motor().settle(1000);
        attack(helper, mob, MoveKind.VOID_PULL, knight);
        ModGameTests.await(helper, () -> knight.distanceTo(mob) < before - 1.5, 140, () -> "er zieht nicht: " + before + " -> " + knight.distanceTo(mob) + " (" + mob.act() + ")", () -> {
            mob.setSwellDir(-1);
            over(helper, mob);
        });
    }

    /** Jedes Ei gibt genau seine Art, das alte den, der hier zu Hause ist. */
    private static void eggs(GameTestHelper helper) {
        int y = floor(helper);
        ServerLevel level = helper.getLevel();
        CreeperEntities.eggs().forEach((look, egg) -> {
            ItemStack stack = new ItemStack(egg.get());
            BlockPos at = helper.absolutePos(new BlockPos(6 + look.ordinal() * 3, y, 10));
            Entity mob = ModEntities.CREEPER.get().spawn(level, stack, null, at, EntitySpawnReason.SPAWN_ITEM_USE, false, false);
            helper.assertTrue(mob instanceof PlantCreeper creeper && creeper.getLook() == look, "Ei " + look + " gab " + (mob instanceof PlantCreeper c ? c.getLook() : mob));
            helper.assertTrue(near(((PlantCreeper) mob).getHealth(), look.health, 0.01), look + " aus dem Ei: Leben " + ((PlantCreeper) mob).getHealth());
        });
        helper.succeed();
    }

    // =====================================================================================
    // Der Urkriecher
    // =====================================================================================

    private static UrkriecherEntity giant(GameTestHelper helper, double x, double z, float yaw) {
        Vec3 at = helper.absoluteVec(new Vec3(x, TownGameTests.ground(helper), z));
        UrkriecherEntity giant = CreeperEntities.URKRIECHER.get().create(helper.getLevel(), EntitySpawnReason.MOB_SUMMONED);
        giant.snapTo(at.x, at.y, at.z, yaw, 0.0f);
        giant.setYBodyRot(yaw);
        giant.setYHeadRot(yaw);
        helper.assertTrue(helper.getLevel().addFreshEntity(giant), "die Welt nimmt ihn nicht an");
        return giant;
    }

    /** Er greift mit dieser Kunst an – und hat danach die Hände wieder frei. */
    private static void art(GameTestHelper helper, UrkriecherEntity giant, String id, LivingEntity target) {
        helper.runAfterDelay(3, () -> {
            giant.miniBoss().wake(helper.getLevel(), null);
            ModGameTests.await(helper, () -> giant.act() == UrkriecherEntity.Act.NONE, 100, () -> "er steht nicht auf: " + giant.act(), () -> {
                helper.assertTrue(giant.miniBoss().force(helper.getLevel(), id, target), "keine Kunst " + id);
            });
        });
    }

    /** Er schläft als Hügel, bis man ihm nahe kommt; dann steht er auf. Läuft man davon, legt er sich wieder hin. */
    private static void giantSleeps(GameTestHelper helper) {
        int y = floor(helper);
        ServerPlayer player = player(helper, 24.5, 40.5, 180.0f);
        UrkriecherEntity giant = giant(helper, 24.5, 12.5, 0.0f);
        helper.assertTrue(giant.act() == UrkriecherEntity.Act.SLEEP, "er schläft nicht: " + giant.act());
        helper.runAfterDelay(40, () -> {
            helper.assertTrue(near(giant.getBbHeight(), 3.6, 0.05), "Größe " + giant.getBbHeight());
            helper.assertTrue(!giant.isAwake() && giant.act() == UrkriecherEntity.Act.SLEEP, "er wacht auf, obwohl niemand da ist");
            Vec3 close = helper.absoluteVec(new Vec3(24.5, y, 20.5));
            player.snapTo(close.x, close.y, close.z, 180.0f, 0.0f);
            ModGameTests.await(helper, () -> giant.isAwake() && giant.act() == UrkriecherEntity.Act.WAKE, 40, () -> "er schläft weiter", () ->
                    ModGameTests.await(helper, () -> giant.act() != UrkriecherEntity.Act.WAKE, 90, () -> "er steht nicht auf", () -> {
                        helper.assertTrue(giant.getTarget() == player, "er sieht den Spieler nicht: " + giant.getTarget());
                        giant.miniBoss().rest(helper.getLevel());
                        helper.assertTrue(!giant.isAwake() && giant.act() == UrkriecherEntity.Act.SLEEP && giant.getHealth() == giant.getMaxHealth(), "er schläft nicht wieder ein");
                        Fix11WesenGameTests.leave(player);
                        helper.succeed();
                    }));
        });
    }

    /** Der Erdstoß trifft hart, wer davorsteht; die Welle danach trifft, wer weiter weg am Boden steht – und kein Block nimmt Schaden. */
    private static void giantStomps(GameTestHelper helper) {
        int y = floor(helper);
        UrkriecherEntity giant = giant(helper, 24.5, 14.5, 0.0f);
        LivingEntity near = knight(helper, 24.5, 18.0);
        LivingEntity far = knight(helper, 24.5, 24.0);
        BlockPos glass = new BlockPos(26, y, 18);
        helper.setBlock(glass, Blocks.GLASS);
        art(helper, giant, "stomp", near);
        ModGameTests.await(helper, () -> hurt(near) > 0.0f, 160, () -> "der Stoß trifft nicht", () -> {
            float hard = hurt(near);
            ModGameTests.await(helper, () -> hurt(far) > 0.0f, 30, () -> "die Welle läuft nicht", () -> {
                helper.assertTrue(hurt(far) < hard, "die Welle trifft härter als der Stoß: " + hurt(far) + " gegen " + hard);
                helper.assertTrue(helper.getBlockState(glass).is(Blocks.GLASS), "das Glas ist zersprungen");
                helper.succeed();
            });
        });
    }

    private static void giantRoots(GameTestHelper helper) {
        floor(helper);
        UrkriecherEntity giant = giant(helper, 24.5, 14.5, 0.0f);
        LivingEntity knight = knight(helper, 24.5, 24.5);
        art(helper, giant, "roots", knight);
        ModGameTests.await(helper, () -> around(helper, RootSnare.class).stream().anyMatch(r -> r.holds(knight)), 190,
                () -> "keine Wurzel hält ihn (" + around(helper, RootSnare.class).size() + ")", () -> {
                    helper.assertTrue(around(helper, RootSnare.class).size() >= 3, "nur " + around(helper, RootSnare.class).size() + " Wurzeln");
                    helper.succeed();
                });
    }

    private static void giantSeeds(GameTestHelper helper) {
        floor(helper);
        UrkriecherEntity giant = giant(helper, 24.5, 10.5, 0.0f);
        LivingEntity knight = knight(helper, 24.5, 24.5);
        art(helper, giant, "seeds", knight);
        Set<Integer> seen = new java.util.HashSet<>();
        helper.onEachTick(() -> around(helper, CreeperShot.class).forEach(s -> seen.add(s.getId())));
        ModGameTests.await(helper, () -> hurt(knight) > 0.0f, 220, () -> "kein Samen trifft (" + seen.size() + ")", () -> helper.runAfterDelay(60, () -> {
            helper.assertTrue(seen.size() >= 7, "nur " + seen.size() + " Samen");
            helper.succeed();
        }));
    }

    /** Das Gebrüll wirft zurück und ruft Waldkriecher aus dem Boden; stirbt er, vergehen sie. */
    private static void giantRoars(GameTestHelper helper) {
        floor(helper);
        ServerLevel level = helper.getLevel();
        UrkriecherEntity giant = giant(helper, 24.5, 14.5, 0.0f);
        LivingEntity knight = knight(helper, 24.5, 19.5);
        Vec3 stood = knight.position();
        art(helper, giant, "roar", knight);
        ModGameTests.await(helper, () -> giant.miniBoss().minionCount(level) >= 2, 170, () -> "niemand kommt: " + giant.miniBoss().minionCount(level), () ->
                ModGameTests.await(helper, () -> around(helper, PlantCreeper.class).stream().allMatch(c -> !c.lurking() && c.getTarget() == knight), 60, () -> "sie stehen nicht auf", () -> {
                    helper.assertTrue(knight.position().distanceTo(stood) > 1.0 && knight.hasEffect(MobEffects.WEAKNESS), "das Gebrüll wirkt nicht");
                    giant.kill(level);
                    helper.assertTrue(around(helper, PlantCreeper.class).stream().noneMatch(LivingEntity::isAlive), "seine Kleinen leben weiter");
                    helper.succeed();
                }));
    }

    private static void giantDies(GameTestHelper helper) {
        floor(helper);
        UrkriecherEntity giant = giant(helper, 24.5, 14.5, 0.0f);
        helper.runAfterDelay(5, () -> {
            giant.kill(helper.getLevel());
            helper.runAfterDelay(UrkriecherEntity.FALLS - 10, () -> {
                helper.assertTrue(!giant.isRemoved(), "er verschwindet, bevor er liegt");
                ModGameTests.await(helper, giant::isRemoved, 30, () -> "er bleibt liegen", helper::succeed);
            });
        });
    }

    /** Er sucht sich eine Lichtung – fern von allem, was jemand gebaut hat. */
    private static void giantLairs(GameTestHelper helper) {
        int y = floor(helper);
        ServerLevel level = helper.getLevel();
        for (int x = 0; x < 48; x++) {
            for (int z = 0; z < 48; z++) {
                helper.setBlock(new BlockPos(x, y - 1, z), Blocks.GRASS_BLOCK);
            }
        }
        BlockPos spot = helper.absolutePos(new BlockPos(24, y, 24));
        if (io.github.sirschrolli.kingdomsatwar.economy.town.TownManager.tooClose(level, spot, null) != null) {
            helper.succeed();                                                               // (nebenan prüft gerade jemand eine Siedlung: Dann taugt hier nichts)
            return;
        }
        helper.assertTrue(HillLairs.fits(level, spot), "eine freie Wiese taugt nicht");
        helper.setBlock(new BlockPos(32, y, 24), Blocks.OAK_PLANKS);
        helper.assertTrue(!HillLairs.fits(level, spot), "er legt sich neben ein Haus");
        helper.setBlock(new BlockPos(32, y, 24), Blocks.AIR);
        helper.setBlock(new BlockPos(25, y, 25), Blocks.STONE);
        helper.assertTrue(!HillLairs.fits(level, spot), "er legt sich auf einen Stein");
        helper.setBlock(new BlockPos(25, y, 25), Blocks.AIR);
        UrkriecherEntity giant = HillLairs.put(level, spot, level.getRandom());
        helper.assertTrue(giant != null && HillLairs.near(level, giant.position()), "er liegt nicht da");
        helper.succeed();
    }
}
