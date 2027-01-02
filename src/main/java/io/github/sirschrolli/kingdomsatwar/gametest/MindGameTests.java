package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.entity.combat.Combat;

import io.github.sirschrolli.kingdomsatwar.entity.mind.Habits;
import io.github.sirschrolli.kingdomsatwar.entity.mind.Lessons;
import io.github.sirschrolli.kingdomsatwar.entity.mind.Mind;
import io.github.sirschrolli.kingdomsatwar.entity.mind.Minds;
import io.github.sirschrolli.kingdomsatwar.entity.mind.PressGoal;
import io.github.sirschrolli.kingdomsatwar.entity.mind.Prey;
import io.github.sirschrolli.kingdomsatwar.entity.mind.Senses;
import io.github.sirschrolli.kingdomsatwar.entity.mind.Stealth;
import io.github.sirschrolli.kingdomsatwar.entity.monster.MonsterShot;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Tests der klügeren Monster von 2.0: hören, spüren, suchen, lauern, umzingeln, um den Schild herum, Steine und Deckung, wenn sie nicht herankommen,
 * nachsetzen, dazulernen, und wie gut Dunkelheit und hohes Gras verbergen.
 */
final class MindGameTests {
    private static final List<DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>>> TESTS = new ArrayList<>();
    private static final List<String> NAMES = new ArrayList<>();
    private static final List<Integer> TICKS = new ArrayList<>();

    static {
        add("mind_hears", 700, MindGameTests::hears);
        add("mind_tracks", 900, MindGameTests::tracks);
        add("mind_searches", 900, MindGameTests::searches);
        add("mind_lurks", 500, MindGameTests::lurks);
        add("mind_caught", 400, MindGameTests::caught);
        add("mind_archer", 400, MindGameTests::archer);
        add("mind_smells", 900, MindGameTests::smells);
        add("mind_glimpse", 700, MindGameTests::glimpse);
        add("mind_doorstep", 2300, MindGameTests::doorstep);
        add("mind_rooted", 200, MindGameTests::rooted);
        add("mind_ring", 700, MindGameTests::ring);
        add("mind_shield", 1300, MindGameTests::shield);
        add("mind_bash", 500, MindGameTests::bash);
        add("mind_stones", 700, MindGameTests::stones);
        add("mind_cover", 900, MindGameTests::cover);
        add("mind_presses", 300, MindGameTests::presses);
        add("mind_learns", 500, MindGameTests::learns);
        add("mind_stealth", 200, MindGameTests::stealth);
        add("mind_cost", 900, MindGameTests::cost);
        add("mind_bosses", 100, MindGameTests::bosses);
    }

    static {
        // nur auf Wunsch (-Dkingdomsatwar.kopfprobe=true): jedes Monster der Mod, einmal mit und einmal ohne Kopf
        if (Boolean.getBoolean("kingdomsatwar.kopfprobe")) {
            add("mind_survey", 200000, MindGameTests::survey);
        }
    }

    private MindGameTests() {}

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

    /** Die Monster eines Tests kümmert nur dessen eigener Spieler (der Lärm nebenan lockte sie sonst fort). */
    private static final java.util.Map<GameTestHelper, java.util.UUID> OWN = new java.util.WeakHashMap<>();

    private static int floor(GameTestHelper helper) {
        TownGameTests.clearArea(helper);
        return TownGameTests.ground(helper);
    }

    private static ServerPlayer player(GameTestHelper helper, double x, double z, float yaw) {
        ServerPlayer player = Fix11WesenGameTests.player(helper, "test-mind", helper.absoluteVec(new Vec3(x, TownGameTests.ground(helper), z)), yaw);
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(400.0);
        player.setHealth(400.0f);
        OWN.put(helper, player.getUUID());
        helper.onEachTick(() -> {
            player.setOnGround(true);                                                 // (das sagt sonst sein Client)
            player.doTick();                                                          // (die Verbindung des Testspielers tickt ihn sonst nicht)
        });
        return player;
    }

    /** Ein Monster mit Kopf, das keine besonderen Angriffe beginnt. */
    private static <T extends Mob> T monster(GameTestHelper helper, EntityType<T> type, double x, double z, float yaw) {
        Vec3 at = helper.absoluteVec(new Vec3(x, TownGameTests.ground(helper), z));
        T mob = type.create(helper.getLevel(), EntitySpawnReason.MOB_SUMMONED);
        helper.assertTrue(mob != null, "kein " + type);
        mob.snapTo(at.x, at.y, at.z, yaw, 0.0f);
        mob.setYBodyRot(yaw);
        mob.setYHeadRot(yaw);
        mob.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
        mob.setPersistenceRequired();
        helper.assertTrue(helper.getLevel().addFreshEntity(mob), "die Welt nimmt es nicht an");
        Combat.pause(mob, 100000);
        Minds.wake(mob, OWN.get(helper));
        return mob;
    }

    private static void wall(GameTestHelper helper, int x1, int z1, int x2, int z2, int height, Block block) {
        int y = TownGameTests.ground(helper);
        for (int x = Math.min(x1, x2); x <= Math.max(x1, x2); x++) {
            for (int z = Math.min(z1, z2); z <= Math.max(z1, z2); z++) {
                for (int h = 0; h < height; h++) {
                    helper.setBlock(new BlockPos(x, y + h, z), block);
                }
            }
        }
    }

    private static void put(GameTestHelper helper, ServerPlayer player, double x, double z) {
        Vec3 at = helper.absoluteVec(new Vec3(x, TownGameTests.ground(helper), z));
        player.snapTo(at.x, at.y, at.z, player.getYRot(), player.getXRot());
        player.setOnGround(true);
    }

    private static void done(GameTestHelper helper, ServerPlayer player) {
        Fix11WesenGameTests.leave(player);
        helper.succeed();
    }

    private static double flat(Mob mob, ServerPlayer player) {
        return Math.hypot(mob.getX() - player.getX(), mob.getZ() - player.getZ());
    }

    /** Winkel (Grad) zwischen dem Blick des Spielers und dem Monster: 0 vor ihm, 180 hinter ihm. */
    private static double off(ServerPlayer player, Mob mob) {
        Vec3 look = Vec3.directionFromRotation(0.0f, player.getYRot());
        Vec3 to = mob.position().subtract(player.position()).multiply(1.0, 0.0, 1.0).normalize();
        return Math.toDegrees(Math.acos(Math.clamp(look.dot(to), -1.0, 1.0)));
    }

    // =====================================================================================
    // Ohne Ziel
    // =====================================================================================

    /** Hinter der Mauer wird gegraben: Er horcht auf, geht außen herum und findet ihn. Wer schleicht, ist leise. */
    private static void hears(GameTestHelper helper) {
        floor(helper);
        wall(helper, 20, 2, 20, 18, 5, Blocks.STONE);
        ServerPlayer player = player(helper, 25.5, 10.5, 90.0f);
        Mob zombie = monster(helper, ModEntities.ZOMBIE.get(), 14.5, 10.5, 90.0f);
        Vec3 at = player.position();
        helper.runAfterDelay(20, () -> {
            helper.assertTrue(zombie.getTarget() == null && Minds.mood(zombie) == Mind.Mood.CALM, "er weiß schon von ihm: " + Minds.mood(zombie));
            Senses.noise(helper.getLevel(), player, at, 6.0f);
            helper.assertTrue(Minds.mood(zombie) == Mind.Mood.CALM, "so leise dürfte er es nicht hören");
        });
        // (ab hier das Ereignis des Spiels selbst: Ein Knall ist auch durch die Mauer zu hören)
        helper.runAfterDelay(40, () -> helper.getLevel().gameEvent(player, net.minecraft.world.level.gameevent.GameEvent.EXPLODE, at));
        helper.runAfterDelay(42, () -> helper.assertTrue(Minds.mood(zombie) == Mind.Mood.LISTENING || Minds.mood(zombie) == Mind.Mood.CURIOUS, "er horcht nicht auf: " + Minds.mood(zombie)));
        helper.runAfterDelay(52, () -> helper.getLevel().gameEvent(player, net.minecraft.world.level.gameevent.GameEvent.EXPLODE, at));
        helper.runAfterDelay(62, () -> helper.getLevel().gameEvent(player, net.minecraft.world.level.gameevent.GameEvent.EXPLODE, at));
        helper.runAfterDelay(72, () -> {
            helper.getLevel().gameEvent(player, net.minecraft.world.level.gameevent.GameEvent.EXPLODE, at);
            helper.assertTrue(Minds.mood(zombie) == Mind.Mood.CURIOUS, "er geht nicht nachsehen: " + Minds.mood(zombie));
            ModGameTests.await(helper, () -> zombie.getTarget() == player, 520, () -> "er findet ihn nicht (steht " + zombie.position().subtract(at) + ", " + Minds.mood(zombie) + ")",
                    () -> done(helper, player));
        });
    }

    /** Er kommt an einer Spur vorbei und folgt ihr um die Ecke bis zu dem, der sie gelegt hat. */
    private static void tracks(GameTestHelper helper) {
        floor(helper);
        wall(helper, 4, 14, 30, 14, 5, Blocks.STONE);
        wall(helper, 4, 6, 30, 6, 5, Blocks.STONE);          // (ein Gang: So schlendert er nicht vorher schon davon)
        wall(helper, 4, 6, 4, 14, 5, Blocks.STONE);
        ServerPlayer player = player(helper, 6.5, 10.5, 0.0f);
        monster(helper, ModEntities.ZOMBIE.get(), 45.5, 45.5, 0.0f).setNoAi(true);     // (ohne irgendeinen Kopf merkt sich der Testserver keine Spuren)
        // erst an der Mauer entlang nach Osten, dann um ihr Ende herum und dahinter zurück
        List<Vec3> way = new ArrayList<>();
        for (double x = 6.5; x <= 33.5; x += 1.5) {
            way.add(new Vec3(x, 0.0, 10.5));
        }
        for (double z = 12.0; z <= 20.0; z += 1.5) {
            way.add(new Vec3(33.5, 0.0, z));
        }
        for (double x = 32.0; x >= 14.0; x -= 1.5) {
            way.add(new Vec3(x, 0.0, 20.5));
        }
        for (int i = 0; i < way.size(); i++) {
            Vec3 step = way.get(i);
            helper.runAfterDelay(4 + i * 4L, () -> put(helper, player, step.x, step.z));
        }
        int end = 4 + way.size() * 4 + 6;
        helper.runAfterDelay(end, () -> {
            helper.assertTrue(Prey.of(player).trailLength() > 14, "keine Spur: " + Prey.of(player).trailLength());
            Mob zombie = monster(helper, ModEntities.ZOMBIE.get(), 8.5, 9.5, 180.0f);
            boolean[] corner = {false};
            Set<Mind.Mood> moods = EnumSet.noneOf(Mind.Mood.class);
            helper.onEachTick(() -> {
                moods.add(Minds.mood(zombie));
                corner[0] |= zombie.getX() > helper.absoluteVec(new Vec3(29.5, 0.0, 0.0)).x;
            });
            ModGameTests.await(helper, () -> Minds.mood(zombie) == Mind.Mood.TRACKING, 220, () -> "er nimmt die Spur nicht auf (" + Minds.nose(zombie, player) + ")", () ->
                    ModGameTests.await(helper, () -> zombie.getTarget() == player, 520, () -> "er folgt ihr nicht bis zum Ende (" + moods + ", Ecke " + corner[0] + ")", () -> {
                        helper.assertTrue(corner[0], "er kam nicht um die Ecke");
                        done(helper, player);
                    }));
        });
    }

    /** Der Spieler verschwindet: Er folgt ihm, sucht mehrere Stellen ab und ruft einen anderen herbei. */
    private static void searches(GameTestHelper helper) {
        floor(helper);
        wall(helper, 18, 4, 18, 28, 5, Blocks.STONE);
        ServerPlayer player = player(helper, 14.5, 14.5, 90.0f);
        Mob zombie = monster(helper, ModEntities.ZOMBIE.get(), 8.5, 14.5, -90.0f);
        Mob other = monster(helper, ModEntities.ZOMBIE.get(), 6.5, 30.5, 0.0f);
        wall(helper, 2, 24, 14, 24, 5, Blocks.STONE);
        Set<Mind.Mood> moods = EnumSet.noneOf(Mind.Mood.class);
        Set<Mind.Mood> others = EnumSet.noneOf(Mind.Mood.class);
        ModGameTests.await(helper, () -> zombie.getTarget() == player, 100, () -> "er sieht ihn nicht", () -> {
            // er ist weg: weit hinter der Mauer, und dort eingemauert
            put(helper, player, 40.5, 40.5);
            wall(helper, 39, 39, 41, 39, 4, Blocks.STONE);
            wall(helper, 39, 41, 41, 41, 4, Blocks.STONE);
            wall(helper, 39, 40, 39, 40, 4, Blocks.STONE);
            wall(helper, 41, 40, 41, 40, 4, Blocks.STONE);
            helper.onEachTick(() -> {
                moods.add(Minds.mood(zombie));
                others.add(Minds.mood(other));
            });
            ModGameTests.await(helper, () -> moods.contains(Mind.Mood.SEARCHING), 260, () -> "er sucht nicht: " + moods + " Ziel " + zombie.getTarget(), () -> {
                Vec3 from = zombie.position();
                double[] far = {0.0};
                helper.onEachTick(() -> far[0] = Math.max(far[0], zombie.position().distanceTo(from)));
                ModGameTests.await(helper, () -> Minds.mood(zombie) == Mind.Mood.CALM || Minds.mood(zombie) == Mind.Mood.LURKING, 720, () -> "er hört nicht auf zu suchen", () -> {
                    helper.assertTrue(far[0] > 3.0, "er sieht sich nicht um: " + far[0]);
                    helper.assertTrue(others.contains(Mind.Mood.CURIOUS), "er ruft keinen herbei: " + others);
                    done(helper, player);
                });
            });
        });
    }

    /** Er lauert still, obwohl er ihn sieht, und springt erst los, wenn er nahe genug ist. */
    private static void lurks(GameTestHelper helper) {
        floor(helper);
        ServerPlayer player = player(helper, 24.5, 10.5, -90.0f);
        Mob zombie = monster(helper, ModEntities.ZOMBIE.get(), 10.5, 10.5, -90.0f);
        Minds.lurk(zombie, player, zombie.position(), player.position());
        boolean[] seen = {false};
        helper.onEachTick(() -> seen[0] |= zombie.getTarget() != null);
        helper.runAfterDelay(120, () -> {
            helper.assertTrue(!seen[0] && Minds.mood(zombie) == Mind.Mood.LURKING, "er verrät sich: " + Minds.mood(zombie) + " " + seen[0]);
            put(helper, player, 15.5, 10.5);
            ModGameTests.await(helper, () -> zombie.getTarget() == player, 60, () -> "er springt nicht los (" + Minds.mood(zombie) + ")", () -> {
                helper.assertTrue(Minds.of(zombie).rushing(), "er springt nicht schneller los");
                // getroffen hält er nicht länger still
                done(helper, player);
            });
        });
    }

    /** Sieht man einem Lauernden eine Weile zu, merkt er, dass er entdeckt ist, und kommt. */
    private static void caught(GameTestHelper helper) {
        floor(helper);
        ServerPlayer player = player(helper, 24.5, 10.5, -90.0f);
        Mob zombie = monster(helper, ModEntities.ZOMBIE.get(), 10.5, 10.5, -90.0f);
        Minds.lurk(zombie, player, zombie.position(), player.position());
        helper.runAfterDelay(60, () -> {
            helper.assertTrue(Minds.mood(zombie) == Mind.Mood.LURKING, "er lauert nicht: " + Minds.mood(zombie));
            Vec3 at = player.position();
            player.snapTo(at.x, at.y, at.z, 90.0f, 0.0f);
            ModGameTests.await(helper, () -> zombie.getTarget() == player, 90, () -> "er bleibt stehen, obwohl er ihn ansieht (" + Minds.mood(zombie) + ")", () -> done(helper, player));
        });
    }

    /** Wer schießt, wartet nicht, bis man ihm auf die Füße tritt. */
    private static void archer(GameTestHelper helper) {
        floor(helper);
        ServerPlayer player = player(helper, 24.5, 10.5, -90.0f);
        Mob archer = monster(helper, ModEntities.SKELETON.get(), 9.5, 10.5, -90.0f);
        archer.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
        Minds.lurk(archer, player, archer.position(), player.position());
        helper.runAfterDelay(80, () -> {
            helper.assertTrue(archer.getTarget() == null && Minds.mood(archer) == Mind.Mood.LURKING, "er verrät sich: " + Minds.mood(archer));
            put(helper, player, 20.5, 10.5);
            ModGameTests.await(helper, () -> archer.getTarget() == player, 60, () -> "er schießt nicht (" + Minds.mood(archer) + ")", () -> done(helper, player));
        });
    }

    /** Er blutet, von drei Seiten eingemauert: Der Zombie wittert ihn durch die Wand, geht außen herum und findet ihn. */
    private static void smells(GameTestHelper helper) {
        floor(helper);
        wall(helper, 32, 20, 32, 28, 5, Blocks.STONE);
        wall(helper, 32, 20, 38, 20, 5, Blocks.STONE);
        wall(helper, 32, 28, 38, 28, 5, Blocks.STONE);
        ServerPlayer player = player(helper, 34.5, 24.5, -90.0f);
        Mob zombie = monster(helper, ModEntities.ZOMBIE.get(), 24.5, 24.5, 90.0f);
        boolean[] went = {false};
        helper.onEachTick(() -> went[0] |= Minds.mood(zombie) == Mind.Mood.CURIOUS);
        helper.runAfterDelay(100, () -> {
            helper.assertTrue(zombie.getTarget() == null && !went[0], "er weiß schon von ihm: " + Minds.mood(zombie));
            player.setHealth(120.0f);
            ModGameTests.await(helper, () -> went[0], 200, () -> "er wittert das Blut nicht (" + Minds.mood(zombie) + ")", () ->
                    ModGameTests.await(helper, () -> zombie.getTarget() == player, 520, () -> "er findet ihn nicht (" + Minds.mood(zombie) + ", " + zombie.position().subtract(player.position()) + ")",
                            () -> done(helper, player)));
        });
    }

    /** Ein Licht in der Nacht, weiter weg, als er sonst sieht: Beim zweiten Mal macht er sich auf den Weg. */
    private static void glimpse(GameTestHelper helper) {
        floor(helper);
        ServerPlayer player = player(helper, 45.5, 24.5, -90.0f);
        Mob zombie = monster(helper, ModEntities.ZOMBIE.get(), 4.5, 24.5, -90.0f);
        double start = flat(zombie, player);
        helper.runAfterDelay(10, () -> {
            Senses.glimpse(helper.getLevel(), player);
            helper.assertTrue(Minds.mood(zombie) == Mind.Mood.LISTENING, "er sieht das Licht nicht: " + Minds.mood(zombie));
        });
        helper.runAfterDelay(50, () -> Senses.glimpse(helper.getLevel(), player));
        helper.runAfterDelay(52, () -> helper.assertTrue(Minds.mood(zombie) == Mind.Mood.CURIOUS, "er kommt nicht näher: " + Minds.mood(zombie)));
        helper.runAfterDelay(56, () -> ModGameTests.await(helper, () -> flat(zombie, player) < start - 6.0, 300, () -> "er bleibt, wo er ist (" + Math.round(flat(zombie, player)) + ")",
                () -> done(helper, player)));
    }

    /** Er verschwindet im Haus und macht die Tür zu: Der Zombie sucht, legt sich neben der Haustür auf die Lauer und springt los, sobald er herauskommt. */
    private static void doorstep(GameTestHelper helper) {
        int y = floor(helper);
        wall(helper, 20, 20, 28, 20, 4, Blocks.STONE);
        wall(helper, 20, 28, 28, 28, 4, Blocks.STONE);
        wall(helper, 20, 20, 20, 28, 4, Blocks.STONE);
        wall(helper, 28, 20, 28, 28, 4, Blocks.STONE);
        for (int x = 20; x <= 28; x++) {
            for (int z = 20; z <= 28; z++) {
                helper.setBlock(new BlockPos(x, y + 4, z), Blocks.STONE);
            }
        }
        BlockPos door = new BlockPos(24, y, 20);
        door(helper, door, false);
        ServerPlayer player = player(helper, 24.5, 17.5, 180.0f);
        Mob zombie = monster(helper, ModEntities.ZOMBIE.get(), 24.5, 8.5, 0.0f);
        Minds.sly(zombie);
        Set<Mind.Mood> moods = EnumSet.noneOf(Mind.Mood.class);
        helper.onEachTick(() -> moods.add(Minds.mood(zombie)));
        ModGameTests.await(helper, () -> zombie.getTarget() == player, 80, () -> "er sieht ihn nicht", () -> {
            put(helper, player, 24.5, 25.5);
            // (hat er zuletzt hinter dem Haus gesucht, ist es bis zur Tür noch ein ganzes Stück: Bis Vorschau 8 blieben ihm dafür nur sechs Sekunden)
            java.util.function.BooleanSupplier beside = () -> {
                BlockPos at = helper.relativePos(zombie.blockPosition());
                return at.getZ() < 20 && at.getZ() >= 17 && Math.abs(at.getX() - 24) <= 3 && at.getX() != 24;
            };
            ModGameTests.await(helper, () -> Minds.mood(zombie) == Mind.Mood.LURKING, 900, () -> "er lauert nicht (" + moods + ", " + helper.relativePos(zombie.blockPosition()) + ")", () ->
                    helper.runAfterDelay(40, () -> ModGameTests.await(helper, beside, 1000, () -> "nicht neben der Tür: " + helper.relativePos(zombie.blockPosition()), () ->
                            helper.runAfterDelay(50, () -> {
                                helper.assertTrue(Minds.mood(zombie) == Mind.Mood.LURKING && zombie.getTarget() == null, "er bleibt nicht liegen: " + Minds.mood(zombie));
                                helper.assertTrue(beside.getAsBoolean(), "er bleibt nicht neben der Tür: " + helper.relativePos(zombie.blockPosition()));
                                door(helper, door, true);
                                put(helper, player, 24.5, 18.5);
                                ModGameTests.await(helper, () -> zombie.getTarget() == player, 40, () -> "er springt nicht hervor", () -> done(helper, player));
                            }))));
        });
    }

    private static void door(GameTestHelper helper, BlockPos at, boolean open) {
        var state = Blocks.OAK_DOOR.defaultBlockState().setValue(net.minecraft.world.level.block.DoorBlock.FACING, net.minecraft.core.Direction.SOUTH)
                .setValue(net.minecraft.world.level.block.DoorBlock.OPEN, open);
        for (var half : net.minecraft.world.level.block.state.properties.DoubleBlockHalf.values()) {
            BlockPos pos = helper.absolutePos(half == net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER ? at : at.above());
            helper.getLevel().setBlock(pos, state.setValue(net.minecraft.world.level.block.DoorBlock.HALF, half), net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
        }
    }

    /** Ein Shulker sitzt fest: Er geht nichts nach und legt sich auch nicht auf die Lauer (sonst schösse er nicht mehr). */
    private static void rooted(GameTestHelper helper) {
        floor(helper);
        ServerPlayer player = player(helper, 24.5, 40.5, 180.0f);
        Mob shulker = monster(helper, ModEntities.SHULKER.get(), 24.5, 14.5, 0.0f);
        for (int i = 1; i <= 6; i++) {
            helper.runAfterDelay(i * 10L, () -> {
                Senses.noise(helper.getLevel(), player, shulker.position().add(3.0, 0.0, 0.0), 20.0f);
                helper.assertTrue(Minds.mood(shulker) == Mind.Mood.CALM, "er horcht: " + Minds.mood(shulker));
            });
        }
        helper.runAfterDelay(80, () -> done(helper, player));
    }

    // =====================================================================================
    // Im Kampf
    // =====================================================================================

    /** Sieben gegen einen: Sie umzingeln ihn, und nur wenige sind zugleich an ihm dran. */
    private static void ring(GameTestHelper helper) {
        floor(helper);
        ServerPlayer player = player(helper, 24.5, 24.5, 0.0f);
        List<Mob> pack = new ArrayList<>();
        for (int i = 0; i < 7; i++) {
            pack.add(monster(helper, ModEntities.ZOMBIE.get(), 20.5 + i * 1.3, 14.5, 0.0f));
        }
        double[] close = {0.0};
        int[] ticks = {0};
        double[] gap = {360.0};
        Set<Mob> struck = new java.util.HashSet<>();
        helper.onEachTick(() -> {
            if (helper.getTick() % 40 == 0) {
                io.github.sirschrolli.kingdomsatwar.KingdomsAtWar.LOGGER.info("MESSUNG mind_ring {} {}", helper.getTick(), Minds.ring(player));
            }
        });
        helper.runAfterDelay(200, () -> helper.onEachTick(() -> {
            ticks[0]++;
            close[0] += pack.stream().filter(z -> flat(z, player) < 1.9).count();
            double[] angles = pack.stream().mapToDouble(z -> Math.toDegrees(Math.atan2(z.getZ() - player.getZ(), z.getX() - player.getX()))).sorted().toArray();
            double widest = 360.0 - angles[angles.length - 1] + angles[0];
            for (int i = 1; i < angles.length; i++) {
                widest = Math.max(widest, angles[i] - angles[i - 1]);
            }
            gap[0] = Math.min(gap[0], widest);
            pack.stream().filter(z -> flat(z, player) < 1.7).forEach(struck::add);
        }));
        helper.runAfterDelay(560, () -> {
            double mean = close[0] / ticks[0];
            helper.assertTrue(gap[0] < 160.0, "sie umzingeln ihn nicht, größte Lücke " + Math.round(gap[0]) + " Grad");
            helper.assertTrue(mean > 0.4 && mean < 5.4, "so viele stehen im Mittel dicht an ihm: " + mean);
            helper.assertTrue(struck.size() >= 5, "nur " + struck.size() + " kamen an die Reihe");
            helper.assertTrue(player.getHealth() < 400.0f, "keiner schlug zu");
            done(helper, player);
        });
    }

    private static ServerPlayer shielded(GameTestHelper helper) {
        ServerPlayer player = player(helper, 24.5, 24.5, 180.0f);
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
        helper.onEachTick(() -> {
            if (!player.isUsingItem() && !player.getCooldowns().isOnCooldown(player.getOffhandItem())) {
                player.startUsingItem(InteractionHand.OFF_HAND);
            }
        });
        return player;
    }

    /** Vor einem erhobenen Schild geht er außen herum und kommt von der Seite oder von hinten. */
    private static void shield(GameTestHelper helper) {
        floor(helper);
        ServerPlayer player = shielded(helper);
        Mob zombie = monster(helper, ModEntities.ZOMBIE.get(), 24.5, 17.5, 0.0f);
        boolean[] flanks = {false};
        double[] most = {0.0};
        helper.onEachTick(() -> {
            flanks[0] |= Minds.step(zombie) == PressGoal.Step.FLANK;
            if (flat(zombie, player) < 3.5) {
                most[0] = Math.max(most[0], off(player, zombie));
            }
        });
        ModGameTests.await(helper, () -> flanks[0] && most[0] > 95.0, 1000, () -> "er kommt nicht von der Seite (geht herum: " + flanks[0] + ", höchstens " + Math.round(most[0]) + " Grad)", () ->
                ModGameTests.await(helper, () -> player.getHealth() < 399.0f, 200, () -> "am Schild vorbei trifft er trotzdem nicht", () -> done(helper, player)));
    }

    /** Kennen sie den Schild schon, schlägt einer ihn beiseite. */
    private static void bash(GameTestHelper helper) {
        floor(helper);
        ServerPlayer player = shielded(helper);
        Mob zombie = monster(helper, ModEntities.ZOMBIE.get(), 24.5, 20.5, 0.0f);
        Minds.habits(player).teach(Habits.Trick.SHIELD, helper.getLevel().getGameTime());
        ItemStack shield = player.getOffhandItem();
        ModGameTests.await(helper, () -> player.getCooldowns().isOnCooldown(shield), 360, () -> "der Schild bleibt oben (zuletzt " + Minds.step(zombie) + ")", () -> {
            helper.runAfterDelay(60, () -> {
                helper.assertTrue(!player.getCooldowns().isOnCooldown(shield), "er bleibt zu lange unten");
                done(helper, player);
            });
        });
    }

    /** Er steht auf einem Pfeiler: Der Zombie wirft Steine. */
    private static void stones(GameTestHelper helper) {
        int y = floor(helper);
        ServerPlayer player = player(helper, 24.5, 24.5, 180.0f);
        wall(helper, 24, 24, 24, 24, 5, Blocks.STONE);
        Vec3 top = helper.absoluteVec(new Vec3(24.5, y + 5, 24.5));
        helper.onEachTick(() -> {
            player.snapTo(top.x, top.y, top.z, 180.0f, 0.0f);
            player.setOnGround(true);
        });
        Mob zombie = monster(helper, ModEntities.ZOMBIE.get(), 24.5, 14.5, 0.0f);
        int[] stones = {0};
        Set<Integer> known = new java.util.HashSet<>();
        helper.onEachTick(() -> {
            for (MonsterShot shot : helper.getLevel().getEntitiesOfClass(MonsterShot.class, new AABB(top, top).inflate(24.0))) {
                if (known.add(shot.getId())) {
                    stones[0]++;
                }
            }
        });
        ModGameTests.await(helper, () -> stones[0] >= 3 && player.getHealth() < 400.0f, 600,
                () -> stones[0] + " Steine, Leben " + player.getHealth() + ", " + Minds.step(zombie) + ", Abstand " + Math.round(flat(zombie, player)), () -> done(helper, player));
    }

    /** Wer keine Hände hat, geht in Deckung und lauert; kommt er herunter und näher, greift es wieder an. */
    private static void cover(GameTestHelper helper) {
        int y = floor(helper);
        ServerPlayer player = player(helper, 24.5, 24.5, 180.0f);
        wall(helper, 24, 24, 24, 24, 5, Blocks.STONE);
        wall(helper, 19, 16, 29, 16, 9, Blocks.STONE);
        Vec3 top = helper.absoluteVec(new Vec3(24.5, y + 5, 24.5));
        boolean[] up = {true};
        helper.onEachTick(() -> {
            if (up[0]) {
                player.snapTo(top.x, top.y, top.z, 180.0f, 0.0f);
                player.setOnGround(true);
            }
        });
        Mob hound = monster(helper, ModEntities.CREEPER.get(), 24.5, 19.5, 0.0f);
        ModGameTests.await(helper, () -> Minds.mood(hound) == Mind.Mood.LURKING && !hound.hasLineOfSight(player), 420, () -> "er geht nicht in Deckung (" + Minds.step(hound) + ", "
                        + Minds.mood(hound) + ", zu sehen: " + hound.hasLineOfSight(player) + ")", () ->
                helper.runAfterDelay(140, () -> {
                    helper.assertTrue(hound.getTarget() == null, "er kommt schon wieder hervor");
                    helper.assertTrue(!hound.hasLineOfSight(player), "er lauert, wo man ihn sieht (" + hound.position().subtract(top) + ")");
                    up[0] = false;
                    Vec3 near = hound.position().add(0.0, 0.0, -4.0);
                    player.snapTo(near.x, near.y, near.z, 0.0f, 0.0f);
                    player.setOnGround(true);
                    ModGameTests.await(helper, () -> hound.getTarget() == player, 80, () -> "er springt nicht hervor (" + Minds.mood(hound) + ", Abstand " + flat(hound, player) + ")",
                            () -> done(helper, player));
                }));
    }

    /** Er isst mitten im Kampf: Da setzen sie nach. */
    private static void presses(GameTestHelper helper) {
        floor(helper);
        ServerPlayer player = player(helper, 24.5, 24.5, 180.0f);
        Mob zombie = monster(helper, ModEntities.ZOMBIE.get(), 24.5, 13.5, 0.0f);
        ModGameTests.await(helper, () -> zombie.getTarget() == player, 80, () -> "er sieht ihn nicht", () -> {
            helper.assertTrue(!Minds.of(zombie).rushing(), "er eilt schon");
            double pace = zombie.getAttributeValue(Attributes.MOVEMENT_SPEED);
            player.getFoodData().setFoodLevel(6);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BREAD));
            player.startUsingItem(InteractionHand.MAIN_HAND);
            ModGameTests.await(helper, () -> Minds.of(zombie).rushing(), 12, () -> "er setzt nicht nach (isst: " + player.isUsingItem() + ")", () -> {
                helper.assertTrue(zombie.getAttributeValue(Attributes.MOVEMENT_SPEED) > pace * 1.08, "aber nicht schneller");
                player.stopUsingItem();
                ModGameTests.await(helper, () -> !Minds.of(zombie).rushing(), 60, () -> "er eilt immer weiter", () -> {
                    helper.assertTrue(Math.abs(zombie.getAttributeValue(Attributes.MOVEMENT_SPEED) - pace) < 1.0e-4, "er bleibt schneller");
                    done(helper, player);
                });
            });
        });
    }

    /** Dreimal derselbe Kniff, dann kennen sie ihn: Vor Pfeilen springen sie zur Seite. Nach dem Kampf haben sie es vergessen. */
    private static void learns(GameTestHelper helper) {
        int y = floor(helper);
        ServerPlayer player = player(helper, 24.5, 34.5, 180.0f);
        Mob zombie = monster(helper, ModEntities.VINDICATOR.get(), 24.5, 14.5, 0.0f);     // (ein Zombie könnte die Beine verlieren: Wer kriecht, springt nicht)
        zombie.getAttribute(Attributes.MAX_HEALTH).setBaseValue(300.0);
        zombie.setHealth(300.0f);
        zombie.getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(40.0);
        Habits habits = Minds.habits(player);
        int[] shots = {0};
        double[] aside = {0.0};
        double line = helper.absoluteVec(new Vec3(24.5, y, 0.0)).x;
        ModGameTests.await(helper, () -> zombie.getTarget() == player, 80, () -> "er sieht ihn nicht", () -> {
            helper.assertTrue(!habits.knows(Habits.Trick.ARROWS, helper.getLevel().getGameTime()), "sie kennen es schon");
            helper.onEachTick(() -> {
                if (helper.getTick() % 22 == 0 && shots[0] < 14) {
                    shots[0]++;
                    Vec3 from = zombie.position().add(0.0, 1.0, 9.0);
                    Arrow arrow = new Arrow(helper.getLevel(), from.x, from.y, from.z, new ItemStack(Items.ARROW), null);
                    arrow.setOwner(player);
                    arrow.shoot(0.0, 0.02, -1.0, 1.7f, 0.0f);
                    helper.getLevel().addFreshEntity(arrow);
                }
                if (habits.knows(Habits.Trick.ARROWS, helper.getLevel().getGameTime()) && !zombie.onGround() && Math.abs(zombie.getDeltaMovement().x) > 0.12) {
                    aside[0] = Math.max(aside[0], Math.abs(zombie.getDeltaMovement().x));
                }
            });
            ModGameTests.await(helper, () -> habits.knows(Habits.Trick.ARROWS, helper.getLevel().getGameTime()), 200, () -> "nach " + shots[0] + " Pfeilen nichts gelernt", () -> {
                helper.assertTrue(shots[0] >= Habits.LESSON, "zu früh gelernt");
                ModGameTests.await(helper, () -> aside[0] > 0.12, 220, () -> "er weicht nicht aus (" + shots[0] + " Pfeile)", () -> {
                    long later = helper.getLevel().getGameTime() + 1300L;
                    helper.assertTrue(!habits.knows(Habits.Trick.ARROWS, later), "sie vergessen es nie");
                    done(helper, player);
                });
            });
        });
    }

    /** Ein Boss versucht öfter, womit er trifft, und seltener, was danebengeht; ein Ruf nach Dienern trifft nie und bleibt davon unberührt. */
    private static void bosses(GameTestHelper helper) {
        Mob boss = ModEntities.ZOMBIE.get().create(helper.getLevel(), EntitySpawnReason.MOB_SUMMONED);
        List<String> arts = List.of("trifft", "daneben", "ruf");
        int[] count = new int[3];
        Lessons.inTests = true;
        try {
            Lessons.begin(boss, "daneben");
            Lessons.hit(boss, 4.0f);                                                  // (einmal hat auch der andere getroffen)
            for (int i = 0; i < 900; i++) {
                int pick = arts.indexOf(Lessons.pick(boss, arts));
                count[pick]++;
                if (pick == 0) {
                    Lessons.hit(boss, 4.0f);
                }
            }
        } finally {
            Lessons.inTests = false;
        }
        helper.assertTrue(count[0] > count[2] * 1.5 && count[2] > count[1] * 1.4 && count[1] > 40, "er lernt nicht: trifft " + count[0] + ", daneben " + count[1] + ", ruf " + count[2]);
        helper.succeed();
    }

    /**
     * Alle Monster der Mod der Reihe nach, je drei gegen einen, der dasteht: Wie viel Schaden machen sie mit Kopf, wie viel ohne, wann trifft das erste, und
     * was tun sie? So fällt auf, wenn sich ein Monster mit seinem Kopf selbst im Weg steht.
     */
    private static void survey(GameTestHelper helper) {
        floor(helper);
        ServerPlayer player = player(helper, 24.5, 24.5, 180.0f);
        player.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1.0);
        List<EntityType<?>> types = new ArrayList<>();
        for (EntityType<?> type : net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE) {
            if (net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(type).getNamespace().equals("kingdomsatwar")
                    && type.create(helper.getLevel(), EntitySpawnReason.MOB_SUMMONED) instanceof Mob mob && io.github.sirschrolli.kingdomsatwar.rules.Hardness.isEnemy(mob)
                    && Minds.fights(mob)) {
                types.add(type);
            }
        }
        List<Mob> now = new ArrayList<>();
        int[] at = {0, 0};                                                            // welche Art, welcher Tick
        double[] sum = {0.0, 0.0};
        int[] first = {-1, -1};
        java.util.Map<String, Integer> steps = new java.util.TreeMap<>();
        Vec3 middle = player.position();
        helper.onEachTick(() -> {
            int length = 260;
            if (at[0] >= types.size() * 2) {
                return;
            }
            EntityType<?> type = types.get(at[0] / 2);
            int round = at[0] % 2;
            if (at[1] == 0) {
                for (int i = 0; i < 3; i++) {
                    Mob mob = (Mob) type.create(helper.getLevel(), EntitySpawnReason.MOB_SUMMONED);
                    mob.snapTo(middle.x + i * 2.4 - 2.4, middle.y, middle.z - 9.0, 0.0f, 0.0f);
                    mob.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
                    mob.setPersistenceRequired();
                    helper.getLevel().addFreshEntity(mob);
                    Combat.pause(mob, 100000);
                    if (round == 0) {
                        Minds.wake(mob, null);
                    }
                    now.add(mob);
                }
            }
            if (round == 0) {
                for (Mob mob : now) {
                    PressGoal.Step step = Minds.step(mob);
                    if (step != null) {
                        steps.merge(step.name(), 1, Integer::sum);
                    }
                }
            }
            float lost = 400.0f - player.getHealth();
            if (lost > 0.01f) {
                sum[round] += lost;
                if (first[round] < 0) {
                    first[round] = at[1];
                }
                player.setHealth(400.0f);
            }
            player.snapTo(middle.x, middle.y, middle.z, player.getYRot(), 0.0f);
            if (++at[1] >= length) {
                now.forEach(net.minecraft.world.entity.Entity::discard);
                for (net.minecraft.world.entity.Entity rest : helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.Entity.class, new AABB(middle, middle).inflate(40.0), e -> e != player)) {
                    rest.discard();
                }
                now.clear();
                player.removeAllEffects();
                player.clearFire();
                at[1] = 0;
                at[0]++;
                if (round == 1) {
                    boolean odd = sum[0] < sum[1] * 0.4 && sum[1] > 8.0;
                    io.github.sirschrolli.kingdomsatwar.KingdomsAtWar.LOGGER.info("MESSUNG {}{}: mit Kopf {} Schaden (ab {}), ohne {} (ab {}), {}", odd ? "!! " : "",
                            net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(type).getPath(), Math.round(sum[0]), first[0], Math.round(sum[1]), first[1], steps);
                    sum[0] = sum[1] = 0.0;
                    first[0] = first[1] = -1;
                    steps.clear();
                    if (at[0] >= types.size() * 2) {
                        done(helper, player);
                    }
                }
            }
        });
    }

    /** Achtzig Monster rings um einen, der im Kasten sitzt und Lärm macht, dann alle gegen ihn: Ein Kopf kostet je Tick nur wenige Mikrosekunden. */
    private static void cost(GameTestHelper helper) {
        floor(helper);
        ServerPlayer player = player(helper, 24.5, 24.5, 180.0f);
        wall(helper, 22, 22, 26, 22, 4, Blocks.STONE);
        wall(helper, 22, 26, 26, 26, 4, Blocks.STONE);
        wall(helper, 22, 23, 22, 25, 4, Blocks.STONE);
        wall(helper, 26, 23, 26, 25, 4, Blocks.STONE);
        for (int i = 0; i < 80; i++) {
            double a = i * Math.PI / 40.0;
            double r = 12.0 + i % 4 * 2.5;
            double x = 24.5 + Math.cos(a) * r;
            double z = 24.5 + Math.sin(a) * r;
            if (i % 2 == 0) {
                monster(helper, ModEntities.ZOMBIE.get(), x, z, i * 40.0f);
            } else {
                monster(helper, ModEntities.HUSK.get(), x, z, i * 40.0f);
            }
        }
        helper.onEachTick(() -> {
            if (helper.getTick() % 12 == 0) {
                Senses.noise(helper.getLevel(), player, player.position(), 16.0f);
            }
        });
        helper.runAfterDelay(60, () -> measure(true));
        helper.runAfterDelay(260, () -> {
            double calm = measure(false);
            for (int x = 22; x <= 26; x++) {
                for (int z = 22; z <= 26; z++) {
                    for (int h = 0; h < 4; h++) {
                        helper.setBlock(new BlockPos(x, TownGameTests.ground(helper) + h, z), Blocks.AIR);
                    }
                }
            }
            helper.runAfterDelay(100, () -> measure(true));
            helper.runAfterDelay(300, () -> {
                double fight = measure(false);
                io.github.sirschrolli.kingdomsatwar.KingdomsAtWar.LOGGER.info("MESSUNG mind_cost je Monster und Tick: ruhig {} us, im Kampf {} us", Math.round(calm * 10.0) / 10.0, Math.round(fight * 10.0) / 10.0);
                helper.assertTrue(calm < 40.0 && fight < 80.0, "zu teuer: ruhig " + calm + " µs, im Kampf " + fight + " µs");
                done(helper, player);
            });
        });
    }

    private static double measure(boolean start) {
        double mean = Minds.beats == 0L ? 0.0 : Minds.spent / 1000.0 / Minds.beats;
        Minds.measured = start;
        Minds.spent = 0L;
        Minds.beats = 0L;
        return mean;
    }

    /** Dunkelheit und hohes Gras verbergen, geduckt noch mehr; eine Fackel verrät. */
    private static void stealth(GameTestHelper helper) {
        int y = floor(helper);
        ServerPlayer player = player(helper, 24.5, 24.5, 180.0f);
        Prey prey = Prey.of(player);
        Mob zombie = monster(helper, ModEntities.ZOMBIE.get(), 4.5, 4.5, 180.0f);
        zombie.setNoAi(true);
        helper.runAfterDelay(12, () -> {
            // (wie hell es hier ist, steht nicht fest: Das Licht der frisch geräumten Fläche rechnet ein eigener Faden nach)
            helper.assertTrue(prey.visibility() >= 0.7f && Stealth.visibility(15, false, false, false, false) == 1.0f, "im Freien " + prey.visibility());
            BlockPos at = new BlockPos(24, y, 24);
            helper.setBlock(at.below(), Blocks.GRASS_BLOCK);
            helper.setBlock(at, Blocks.TALL_GRASS.defaultBlockState());
            helper.setBlock(at.above(), Blocks.TALL_GRASS.defaultBlockState().setValue(DoublePlantBlock.HALF, DoubleBlockHalf.UPPER));
        });
        helper.runAfterDelay(24, () -> {
            helper.assertTrue(prey.visibility() < 0.76f, "im hohen Gras " + prey.visibility());
            player.setShiftKeyDown(true);
        });
        helper.runAfterDelay(40, () -> {
            helper.assertTrue(player.isCrouching(), "er duckt sich nicht");
            helper.assertTrue(prey.visibility() < 0.36f, "geduckt im hohen Gras " + prey.visibility());
            helper.assertTrue(Math.abs(Stealth.visibility(2, false, false, false, false) - 0.7f) < 0.01f, "im Finstern");
            helper.assertTrue(Math.abs(Stealth.visibility(2, true, false, false, false) - 0.5f) < 0.01f, "geduckt im Finstern");
            helper.assertTrue(Stealth.visibility(2, true, false, true, false) == 1.0f, "mit einer Fackel in der Hand");
            helper.assertTrue(Stealth.visibility(2, false, false, false, true) > 0.85f && Stealth.visibility(15, false, false, false, true) == 1.0f, "blutend");
            player.setShiftKeyDown(false);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.TORCH));
            helper.assertTrue(Stealth.carriesLight(player), "eine Fackel leuchtet nicht");
            done(helper, player);
        });
    }
}
