package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.entity.combat.Combat;
import io.github.sirschrolli.kingdomsatwar.entity.combat.Family;
import io.github.sirschrolli.kingdomsatwar.entity.combat.MoveKind;
import io.github.sirschrolli.kingdomsatwar.entity.combat.Style;
import io.github.sirschrolli.kingdomsatwar.entity.combat.Temper;
import io.github.sirschrolli.kingdomsatwar.entity.crawl.CrawlGoals;
import io.github.sirschrolli.kingdomsatwar.entity.crawl.CrawlPath;
import io.github.sirschrolli.kingdomsatwar.entity.crawl.Crawler;
import io.github.sirschrolli.kingdomsatwar.entity.crawl.Crawls;
import io.github.sirschrolli.kingdomsatwar.entity.crawl.SpiderAct;
import io.github.sirschrolli.kingdomsatwar.entity.creature.monster.WildCaveSpider;
import io.github.sirschrolli.kingdomsatwar.entity.creature.monster.WildSpider;
import io.github.sirschrolli.kingdomsatwar.entity.creature.monster.WildSpider.Look;
import io.github.sirschrolli.kingdomsatwar.entity.creature.spider.Broodling;
import io.github.sirschrolli.kingdomsatwar.entity.creature.spider.CrawlingSpider;
import io.github.sirschrolli.kingdomsatwar.entity.creature.spider.OrbWeb;
import io.github.sirschrolli.kingdomsatwar.entity.creature.spider.SeveredLeg;
import io.github.sirschrolli.kingdomsatwar.entity.creature.spider.SpiderClips;
import io.github.sirschrolli.kingdomsatwar.entity.creature.spider.SpiderGoals;
import io.github.sirschrolli.kingdomsatwar.entity.creature.spider.SpiderKind;
import io.github.sirschrolli.kingdomsatwar.entity.creature.spider.WebPatch;
import io.github.sirschrolli.kingdomsatwar.entity.creature.spider.Webbed;
import io.github.sirschrolli.kingdomsatwar.entity.creature.spider.Webbing;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierType;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.SpiderEntities;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;

/** Tests der Spinnen von 2.0: Wege über Wände und Decken, um Ecken und Kanten; festhalten, abseilen, fallen lassen, heruntergeschlagen werden. */
final class SpiderGameTests {
    private static final List<DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>>> TESTS = new ArrayList<>();
    private static final List<String> NAMES = new ArrayList<>();
    private static final List<Integer> TICKS = new ArrayList<>();

    static {
        add("spider_paths", 100, SpiderGameTests::paths);
        add("spider_ceiling", 500, SpiderGameTests::ceiling);
        add("spider_edges", 700, SpiderGameTests::edges);
        add("spider_thread", 500, SpiderGameTests::thread);
        add("spider_pounce", 500, SpiderGameTests::pounce);
        add("spider_struck", 500, SpiderGameTests::struck);
        add("spider_hold_lost", 400, SpiderGameTests::holdLost);
        add("spider_lurks", 900, SpiderGameTests::lurks);
        add("spider_stalks", 700, SpiderGameTests::stalks);
        add("spider_kinds", 200, SpiderGameTests::kinds);
        add("spider_eggs", 100, SpiderGameTests::eggs);
        add("spider_old_saves", 100, SpiderGameTests::oldSaves);
        add("spider_silk", 400, SpiderGameTests::silk);
        add("spider_struggle", 400, SpiderGameTests::struggle);
        add("spider_friend", 300, SpiderGameTests::friend);
        add("spider_orb_web", 500, SpiderGameTests::orbWeb);
        add("spider_weaves", 1600, SpiderGameTests::weaves);
        add("spider_trapdoor", 900, SpiderGameTests::trapdoor);
        add("spider_flowers", 700, SpiderGameTests::flowers);
        add("spider_legs", 200, SpiderGameTests::legs);
        add("spider_water", 500, SpiderGameTests::water);
        add("spider_attack_brood", 900, SpiderGameTests::brood);
        add("spider_attack_trapdoor", 500, SpiderGameTests::burrow);
        add("spider_attack_leap", 400, SpiderGameTests::leaps);
        add("spider_attack_frost", 400, SpiderGameTests::frost);
        add("spider_attack_snatch", 500, SpiderGameTests::snatch);
        add("spider_attack_net", 400, SpiderGameTests::net);
        add("spider_attack_grapple", 500, SpiderGameTests::grapple);
        add("spider_attack_stilts", 500, SpiderGameTests::stilts);
        add("spider_attack_cocoon", 400, SpiderGameTests::cocoon);
        add("spider_attack_whip", 400, SpiderGameTests::whip);
        add("spider_attack_venom", 400, SpiderGameTests::venom);
    }

    private SpiderGameTests() {}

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

    /** Ein Raum aus Stein: innen x und z von 1 bis 7, vier Blöcke hoch; gibt die Höhe des Bodens zurück (dort steht man). */
    private static int room(GameTestHelper helper) {
        TownGameTests.clearArea(helper);
        int y = TownGameTests.ground(helper);
        for (int x = 0; x <= 8; x++) {
            for (int z = 0; z <= 8; z++) {
                for (int h = -1; h <= 4; h++) {
                    boolean solid = h < 0 || h == 4 || x == 0 || x == 8 || z == 0 || z == 8;
                    helper.setBlock(new BlockPos(x, y + h, z), solid ? Blocks.STONE : Blocks.AIR);
                }
            }
        }
        return y;
    }

    private static WildSpider spider(GameTestHelper helper, double x, double y, double z, boolean free) {
        WildSpider spider = helper.spawn(ModEntities.SPIDER.get(), new Vec3(x, y, z));
        Combat.pause(spider, 100000);
        if (!free) {
            spider.removeAllGoals(goal -> true);
        }
        return spider;
    }

    /** Jemand, der stillhält. */
    private static LivingEntity prey(GameTestHelper helper, double x, double y, double z) {
        Mob mob = helper.spawn(ModEntities.CITIZEN.get(), new Vec3(x, y, z));
        mob.removeAllGoals(goal -> true);
        mob.setNoAi(true);
        mob.setPersistenceRequired();
        return mob;
    }

    private static List<CrawlPath.Spot> way(GameTestHelper helper, WildSpider spider, BlockPos goal, Direction face) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(goal);
        CrawlPath.Spot from = spider.crawler().spot(level);
        helper.assertTrue(from != null, "Die Spinne hat keinen Platz auf einer Fläche: " + spider.position());
        List<CrawlPath.Spot> way = CrawlPath.find(level, from, Vec3.atCenterOf(at), s -> s.face() == face && s.cell().equals(at), 3000);
        helper.assertTrue(way != null, "Kein Weg nach " + goal + " an " + face);
        return way;
    }

    // =====================================================================================

    /** Vom Boden an die Decke geht es nur über eine Wand; jeder Platz des Wegs hat festen Halt. */
    private static void paths(GameTestHelper helper) {
        int y = room(helper);
        WildSpider spider = spider(helper, 2.5, y, 4.5, false);
        ServerLevel level = helper.getLevel();
        List<CrawlPath.Spot> way = way(helper, spider, new BlockPos(4, y + 3, 4), Direction.UP);
        boolean wall = false;
        for (CrawlPath.Spot spot : way) {
            helper.assertTrue(CrawlPath.firm(level, spot.cell().relative(spot.face()), spot.face().getOpposite()), "Kein Halt bei " + spot);
            helper.assertTrue(CrawlPath.open(level, spot.cell()), "Nicht frei: " + spot);
            wall |= spot.face().getAxis() != Direction.Axis.Y;
        }
        helper.assertTrue(wall, "Der Weg an die Decke führt über keine Wand");
        helper.assertTrue(way.size() >= 7 && way.size() <= 12, "So lang ist der Weg: " + way.size());
        spider.discard();
        helper.succeed();
    }

    /** Sie klettert an die Decke und bleibt dort, ohne zu fallen; oben ist ihr Kasten klein. */
    private static void ceiling(GameTestHelper helper) {
        int y = room(helper);
        WildSpider spider = spider(helper, 2.5, y, 4.5, false);
        helper.runAfterDelay(20, () -> spider.crawler().follow(way(helper, spider, new BlockPos(4, y + 3, 4), Direction.UP), 0.2));
        helper.runAfterDelay(140, () -> {
            helper.assertTrue(spider.crawler().mode() == Crawler.Mode.CLING && spider.crawler().face() == Direction.UP, "Sie hängt nicht an der Decke: " + spider.crawler().mode());
            helper.assertTrue(Crawls.holds(spider) && spider.isNoGravity(), "Sie wird nach unten gezogen");
            helper.assertTrue(spider.getBbWidth() < 1.0f, "Ihr Kasten ist noch groß");
            Vec3 at = helper.relativeVec(spider.position());
            helper.assertTrue(at.y > y + 2.9 && at.y < y + 3.2 && Math.abs(at.x - 4.5) < 0.15 && Math.abs(at.z - 4.5) < 0.15, "Sie ist woanders: " + at);
        });
        helper.runAfterDelay(240, () -> {
            helper.assertTrue(helper.relativeVec(spider.position()).y > y + 2.9, "Sie ist heruntergefallen");
            spider.crawler().drop(null);
        });
        helper.runAfterDelay(300, () -> {
            helper.assertTrue(spider.crawler().mode() == Crawler.Mode.GROUND && spider.onGround(), "Sie steht nicht am Boden: " + spider.crawler().mode());
            helper.assertTrue(spider.getHealth() >= spider.getMaxHealth(), "Der Sturz hat ihr wehgetan");
            helper.assertTrue(spider.getBbWidth() > 1.2f, "Am Boden ist ihr Kasten wieder groß");
            spider.discard();
            helper.succeed();
        });
    }

    /** Rund um einen freistehenden Block, über jede Kante. */
    private static void edges(GameTestHelper helper) {
        TownGameTests.clearArea(helper);
        int y = TownGameTests.ground(helper);
        for (int x = 0; x <= 8; x++) {
            for (int z = 0; z <= 8; z++) {
                helper.setBlock(new BlockPos(x, y - 1, z), Blocks.STONE);
            }
        }
        for (int x = 3; x <= 5; x++) {
            for (int z = 3; z <= 5; z++) {
                helper.setBlock(new BlockPos(x, y + 1, z), Blocks.STONE);
                helper.setBlock(new BlockPos(x, y + 2, z), Blocks.STONE);
            }
        }
        helper.setBlock(new BlockPos(4, y, 4), Blocks.STONE);
        WildSpider spider = spider(helper, 1.5, y, 4.5, false);
        helper.runAfterDelay(20, () -> spider.crawler().follow(way(helper, spider, new BlockPos(4, y + 3, 4), Direction.DOWN), 0.18));
        helper.runAfterDelay(200, () -> {
            Vec3 at = helper.relativeVec(spider.position());
            helper.assertTrue(at.y > y + 2.9 && Math.abs(at.x - 4.5) < 0.3, "Sie kam nicht über die Kante nach oben: " + at + " " + spider.crawler().mode());
            spider.crawler().follow(way(helper, spider, new BlockPos(5, y, 5), Direction.UP), 0.18);
        });
        helper.runAfterDelay(420, () -> {
            Vec3 at = helper.relativeVec(spider.position());
            helper.assertTrue(spider.crawler().face() == Direction.UP && at.y > y - 0.05 && at.y < y + 0.3, "Sie hängt nicht unter dem Block: " + at + " " + spider.crawler().face());
            spider.discard();
            helper.succeed();
        });
    }

    /** Am Faden hinab, still hängen und wieder hinauf. */
    private static void thread(GameTestHelper helper) {
        int y = room(helper);
        WildSpider spider = spider(helper, 2.5, y, 4.5, false);
        helper.runAfterDelay(20, () -> spider.crawler().follow(way(helper, spider, new BlockPos(4, y + 3, 4), Direction.UP), 0.25));
        helper.runAfterDelay(110, () -> spider.crawler().descend(helper.absoluteVec(new Vec3(0, y + 1.2, 0)).y, null));
        helper.runAfterDelay(160, () -> {
            helper.assertTrue(spider.crawler().dangles(), "Sie hängt nicht still am Faden: " + spider.crawler().mode() + " " + helper.relativeVec(spider.position()));
            helper.assertTrue(Math.abs(helper.relativeVec(spider.crawler().center()).y - (y + 1.2)) < 0.1, "Sie hängt auf falscher Höhe");
            spider.crawler().ascend();
        });
        helper.runAfterDelay(210, () -> {
            helper.assertTrue(spider.crawler().mode() == Crawler.Mode.CLING && spider.crawler().face() == Direction.UP, "Sie ist nicht wieder oben: " + spider.crawler().mode());
            spider.discard();
            helper.succeed();
        });
    }

    /** Sie lässt sich auf ihre Beute fallen und beißt sofort zu. */
    private static void pounce(GameTestHelper helper) {
        int y = room(helper);
        LivingEntity prey = prey(helper, 4.5, y, 4.5);
        WildSpider spider = spider(helper, 2.5, y, 2.5, false);
        helper.runAfterDelay(20, () -> spider.crawler().follow(way(helper, spider, new BlockPos(4, y + 3, 4), Direction.UP), 0.25));
        helper.runAfterDelay(110, () -> {
            helper.assertTrue(prey.getHealth() >= prey.getMaxHealth(), "Er ist schon verletzt");
            spider.crawler().drop(prey);
        });
        helper.runAfterDelay(150, () -> {
            helper.assertTrue(prey.getHealth() < prey.getMaxHealth(), "Sie hat ihn nicht getroffen");
            helper.assertTrue(spider.crawler().mode() == Crawler.Mode.GROUND, "Sie ist nicht gelandet: " + spider.crawler().mode());
            spider.discard();
            prey.discard();
            helper.succeed();
        });
    }

    /** Wer sie an der Decke trifft, holt sie herunter; dann liegt sie kurz auf dem Rücken. */
    private static void struck(GameTestHelper helper) {
        int y = room(helper);
        WildSpider spider = spider(helper, 2.5, y, 4.5, false);
        helper.runAfterDelay(20, () -> spider.crawler().follow(way(helper, spider, new BlockPos(4, y + 3, 4), Direction.UP), 0.25));
        helper.runAfterDelay(110, () -> {
            helper.assertTrue(spider.crawler().holds() && spider.crawler().face() == Direction.UP, "Sie ist gar nicht oben: " + spider.crawler().mode() + " " + helper.relativeVec(spider.position()));
            ServerLevel level = helper.getLevel();
            for (int i = 0; i < 20 && spider.crawler().holds(); i++) {
                spider.damageCooldownTime = 0;
                spider.setHealth(spider.getMaxHealth());
                spider.hurtServer(level, level.damageSources().generic(), 4.0f);
            }
            helper.assertTrue(!spider.crawler().holds() && spider.crawler().dazed(), "Zwanzig Treffer, und sie liegt nicht unten: " + spider.crawler().mode() + " " + spider.crawler().face()
                    + " " + helper.relativeVec(spider.position()) + " " + spider.getHealth());
        });
        helper.runAfterDelay(135, () -> helper.assertTrue(spider.crawler().act() == SpiderAct.BACK,
                "Sie liegt nicht auf dem Rücken: " + spider.crawler().act()));
        helper.runAfterDelay(200, () -> {
            helper.assertTrue(!spider.crawler().dazed() && !spider.crawler().busy(), "Sie kommt nicht wieder auf die Beine");
            spider.discard();
            helper.succeed();
        });
    }

    /** Wird ihr der Block unter den Füßen weggenommen, fällt sie. */
    private static void holdLost(GameTestHelper helper) {
        int y = room(helper);
        WildSpider spider = spider(helper, 2.5, y, 4.5, false);
        helper.runAfterDelay(20, () -> spider.crawler().follow(way(helper, spider, new BlockPos(4, y + 3, 4), Direction.UP), 0.25));
        helper.runAfterDelay(110, () -> {
            helper.assertTrue(spider.crawler().holds(), "Sie hängt gar nicht oben");
            helper.getLevel().setBlock(helper.absolutePos(new BlockPos(4, y + 4, 4)), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        });
        helper.runAfterDelay(150, () -> {
            helper.assertTrue(spider.crawler().mode() == Crawler.Mode.GROUND && spider.onGround(), "Sie hängt in der Luft: " + spider.crawler().mode());
            spider.discard();
            helper.succeed();
        });
    }

    /** Hat sie nichts zu tun, sucht sie sich einen Platz an der Decke und lauert dort. */
    private static void lurks(GameTestHelper helper) {
        int y = room(helper);
        WildSpider spider = spider(helper, 3.5, y, 4.5, false);
        CrawlGoals.Lurk lurk = new CrawlGoals.Lurk(spider, spider.crawler());
        helper.runAfterDelay(30, () -> {
            helper.assertTrue(lurk.climb(helper.getLevel()), "Sie findet keinen Platz an der Decke");
            spider.goalSelector.addGoal(1, lurk);
            lurk.start();
        });
        helper.runAfterDelay(200, () -> {
            helper.assertTrue(spider.crawler().mode() == Crawler.Mode.CLING && spider.crawler().face() == Direction.UP && Crawls.lurks(spider),
                    "Sie lauert nicht: " + spider.crawler().mode() + " " + spider.crawler().face());
            spider.discard();
            helper.succeed();
        });
    }

    /** Wen sie jagt, dem folgt sie über die Decke und lässt sich auf ihn fallen. */
    private static void stalks(GameTestHelper helper) {
        int y = room(helper);
        LivingEntity prey = prey(helper, 6.5, y, 6.5);
        WildSpider spider = spider(helper, 1.6, y, 1.6, false);
        CrawlGoals.Stalk stalk = new CrawlGoals.Stalk(spider, spider.crawler());
        boolean[] high = {false};
        helper.runAfterDelay(30, () -> {
            spider.setTarget(prey);
            spider.goalSelector.addGoal(2, stalk);
        });
        helper.onEachTick(() -> high[0] |= spider.crawler().holds() && spider.crawler().face() == Direction.UP);
        helper.succeedWhen(() -> {
            helper.assertTrue(high[0], "Sie war noch nicht an der Decke");
            helper.assertTrue(prey.getHealth() < prey.getMaxHealth(), "Sie hat ihn noch nicht getroffen");
            spider.discard();
            prey.discard();
        });
    }

    // =====================================================================================
    // Arten, Seide, Attacken
    // =====================================================================================

    /** Ein großer Boden aus diesem Block; gibt die Höhe zurück, auf der man steht. */
    private static int ground(GameTestHelper helper, Block block) {
        TownGameTests.clearArea(helper);
        int y = TownGameTests.ground(helper);
        for (int x = 4; x <= 44; x++) {
            for (int z = 4; z <= 44; z++) {
                helper.setBlock(new BlockPos(x, y - 1, z), block);
            }
        }
        return y;
    }

    private static WildSpider wild(GameTestHelper helper, Look look, double x, double z, float yaw) {
        Vec3 at = helper.absoluteVec(new Vec3(x, TownGameTests.ground(helper), z));
        WildSpider mob = ModEntities.SPIDER.get().create(helper.getLevel(), EntitySpawnReason.MOB_SUMMONED);
        mob.setLook(look);
        place(helper, mob, at, yaw);
        return mob;
    }

    /** Sie sieht nur bis zum Rand ihres eigenen Testfelds: Spieler aus dem Test nebenan gehen sie nichts an. */
    private static void alone(WildSpider spider) {
        spider.getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(9.0);
        spider.setTarget(null);
    }

    /**
     * Hier geht es nur ums Verstecken: Weder sucht sie sich eine Decke noch einen Gang für ihr Netz (beides hat denselben Rang und ließe sie sonst nicht mehr heran),
     * und sie spaziert nicht vorher davon (dann stand der Spieler gar nicht neben ihr, und die Blumen waren zu weit weg).
     */
    private static void onlyHides(WildSpider spider) {
        spider.removeAllGoals(goal -> goal instanceof SpiderGoals.Weave || goal instanceof CrawlGoals.Lurk || goal instanceof CrawlGoals.Stalk
                || goal instanceof net.minecraft.world.entity.ai.goal.RandomStrollGoal);
    }

    private static String state(WildSpider spider) {
        return spider.motor().act() + ", bereit " + spider.motor().ready() + ", Ziel " + spider.getTarget() + ", am Boden " + spider.onGround() + ", bei "
                + spider.position() + (spider.isRemoved() ? ", fort (" + spider.getRemovalReason() + ")" : "");
    }

    /** Die Jagdspinne läuft trocken über einen Teich; fällt sie hinein, treibt sie nach oben und steht dann auf dem Wasser. */
    private static void water(GameTestHelper helper) {
        int y = room(helper);
        for (int x = 1; x <= 7; x++) {
            for (int z = 1; z <= 7; z++) {
                helper.setBlock(new BlockPos(x, y - 2, z), Blocks.STONE);
                if (x >= 2 && x <= 6) {
                    helper.setBlock(new BlockPos(x, y - 1, z), Blocks.WATER);
                }
            }
        }
        WildSpider spider = spider(helper, 1.5, y, 4.5, false);
        spider.setLook(WildSpider.Look.SUMPF);
        spider.setYRot(-90.0f);
        double floor = helper.absoluteVec(new Vec3(0.0, y, 0.0)).y;
        Vec3 goal = helper.absoluteVec(new Vec3(7.4, y, 4.5));
        double[] low = {9.0};
        helper.runAfterDelay(10, () -> helper.assertTrue(spider.getNavigation().moveTo(goal.x, goal.y, goal.z, 1.0), "Sie findet keinen Weg über das Wasser"));
        helper.onEachTick(() -> low[0] = Math.min(low[0], spider.getY() - floor));
        ModGameTests.await(helper, () -> spider.position().distanceTo(goal) < 1.1, 160, () -> "Sie kommt nicht hinüber: " + spider.position().subtract(goal), () -> {
            helper.assertTrue(low[0] > -0.2, "Sie ist eingesunken: " + low[0]);
            Vec3 deep = helper.absoluteVec(new Vec3(4.5, y - 0.95, 4.5));
            spider.getNavigation().stop();
            spider.setDeltaMovement(Vec3.ZERO);
            spider.snapTo(deep.x, deep.y, deep.z, 0.0f, 0.0f);
            ModGameTests.await(helper, () -> Math.abs(spider.getY() - floor + 0.125) < 0.03 && spider.onGround(), 100, () -> "Sie taucht nicht auf: " + (spider.getY() - floor), helper::succeed);
        });
    }

    private static void place(GameTestHelper helper, CrawlingSpider mob, Vec3 at, float yaw) {
        mob.snapTo(at.x, at.y, at.z, yaw, 0.0f);
        mob.setYBodyRot(yaw);
        mob.setYHeadRot(yaw);
        mob.setPersistenceRequired();
        helper.assertTrue(helper.getLevel().addFreshEntity(mob), "die Welt nimmt sie nicht an");
        Combat.pause(mob, 100000);
    }

    private static LivingEntity knight(GameTestHelper helper, double x, double z) {
        LivingEntity knight = helper.spawnWithNoFreeWill(ModEntities.SOLDIERS.get(SoldierType.KNIGHT).get(), new BlockPos(1, TownGameTests.ground(helper), 1));
        knight.getAttribute(Attributes.MAX_HEALTH).setBaseValue(280.0);
        knight.setHealth(280.0f);
        knight.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0.0);
        Vec3 at = helper.absoluteVec(new Vec3(x, TownGameTests.ground(helper), z));
        knight.snapTo(at.x, at.y, at.z, 180.0f, 0.0f);
        return knight;
    }

    private static ServerPlayer player(GameTestHelper helper, String name, double x, double z, float yaw) {
        ServerPlayer player = Fix11WesenGameTests.player(helper, name, helper.absoluteVec(new Vec3(x, TownGameTests.ground(helper), z)), yaw);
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

    private static void attack(GameTestHelper helper, CrawlingSpider mob, MoveKind kind, LivingEntity target) {
        helper.runAfterDelay(5, () -> {
            Combat.setStyle(mob, new Style(Temper.ZAEH, List.of(kind), 1.0f));
            mob.setTarget(target);
            helper.assertTrue(Combat.force(mob, kind, target), "kein Kampf für " + kind);
        });
    }

    private static <T extends Entity> List<T> around(GameTestHelper helper, Class<T> type) {
        Vec3 low = helper.absoluteVec(new Vec3(0.0, -4.0, 0.0));
        return helper.getLevel().getEntitiesOfClass(type, new AABB(low, low.add(48.0, 30.0, 48.0)));
    }

    private static void over(GameTestHelper helper, CrawlingSpider mob) {
        ModGameTests.await(helper, () -> Combat.current(mob) == null && !mob.motor().act().own(), 140,
                () -> "die Attacke endet nicht (" + Combat.current(mob) + ", " + mob.motor().act() + ")", helper::succeed);
    }

    /** Elf Arten: jede mit eigenen Werten, eigener Größe und genau einer Attacke, die sonst keiner hat. */
    private static void kinds(GameTestHelper helper) {
        ground(helper, Blocks.STONE);
        Set<MoveKind> moves = EnumSet.noneOf(MoveKind.class);
        List<CrawlingSpider> all = new ArrayList<>();
        for (Look look : Look.values()) {
            all.add(wild(helper, look, 6 + look.ordinal() * 3.5, 8.5, 0.0f));
        }
        WildCaveSpider small = ModEntities.CAVE_SPIDER.get().create(helper.getLevel(), EntitySpawnReason.MOB_SUMMONED);
        place(helper, small, helper.absoluteVec(new Vec3(8.5, TownGameTests.ground(helper), 14.5)), 0.0f);
        all.add(small);
        for (CrawlingSpider mob : all) {
            SpiderKind kind = mob.kind();
            helper.assertTrue(Math.abs(mob.getMaxHealth() - kind.health) < 0.01 && Math.abs(mob.getHealth() - kind.health) < 0.01, kind + ": Leben " + mob.getHealth() + " von " + mob.getMaxHealth());
            helper.assertTrue(Math.abs(mob.getAttributeBaseValue(Attributes.ATTACK_DAMAGE) - kind.damage) < 1.0e-4, kind + ": Schaden");
            helper.assertTrue(Math.abs(mob.getAttributeBaseValue(Attributes.MOVEMENT_SPEED) - kind.speed) < 1.0e-4, kind + ": Tempo");
            helper.assertTrue(Math.abs(mob.getBbWidth() - kind.size.width()) < 0.01 && Math.abs(mob.getBbHeight() - kind.size.height()) < 0.01, kind + ": Größe " + mob.getBbWidth() + " × " + mob.getBbHeight());
            Family family = Family.of(mob);
            helper.assertTrue(family != null && Combat.fight(mob) != null && Combat.fight(mob).family == family, kind + " kämpft wie " + (Combat.fight(mob) == null ? "keine" : Combat.fight(mob).family));
            helper.assertTrue(family.pool(false).size() == 1 && moves.add(family.pool(false).getFirst()), kind + " hat keine eigene Attacke: " + family.pool(false));
            helper.assertTrue(SpiderClips.of(kind.name().toLowerCase(java.util.Locale.ROOT), "angriff").ticks() != 20 || kind == SpiderKind.WUESTE, kind + " hat keine Bewegung für ihre Attacke");
        }
        helper.assertTrue(moves.size() == SpiderKind.values().length, "nur " + moves.size() + " Attacken");
        for (Family family : Family.values()) {
            for (boolean ranged : new boolean[] {false, true}) {
                helper.assertTrue(family.name().startsWith("SPINNE_") || family.pool(ranged).stream().noneMatch(moves::contains), family + " beherrscht eine Attacke der Spinnen");
            }
        }
        all.forEach(Entity::discard);
        helper.succeed();
    }

    private static void eggs(GameTestHelper helper) {
        int y = ground(helper, Blocks.STONE);
        ServerLevel level = helper.getLevel();
        SpiderEntities.eggs().forEach((look, egg) -> {
            ItemStack stack = new ItemStack(egg.get());
            BlockPos at = helper.absolutePos(new BlockPos(6 + look.ordinal() * 3, y, 10));
            Entity mob = ModEntities.SPIDER.get().spawn(level, stack, null, at, EntitySpawnReason.SPAWN_ITEM_USE, false, false);
            helper.assertTrue(mob instanceof WildSpider spider && spider.getLook() == look, "Das Ei " + look + " gibt " + (mob instanceof WildSpider spider ? spider.getLook() : mob));
            helper.assertTrue(Math.abs(((WildSpider) mob).getMaxHealth() - look.kind().health) < 0.01, look + ": falsche Werte aus dem Ei");
            mob.discard();
        });
        helper.succeed();
    }

    /** Eine Spinne aus einer Welt vor 2.0 (halb verletzt, alte Grundwerte) bekommt die Werte ihrer Art. */
    private static void oldSaves(GameTestHelper helper) {
        ground(helper, Blocks.STONE);
        WildSpider mob = wild(helper, Look.WUESTE, 10.5, 10.5, 0.0f);
        TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, helper.getLevel().registryAccess());
        mob.saveWithoutId(out);
        CompoundTag tag = out.buildResult();
        tag.putString("Look", "wueste");
        tag.putFloat("Health", 8.0f);
        mob.discard();
        WildSpider again = ModEntities.SPIDER.get().create(helper.getLevel(), EntitySpawnReason.LOAD);
        again.load(TagValueInput.create(ProblemReporter.DISCARDING, helper.getLevel().registryAccess(), tag));
        helper.assertTrue(again.getLook() == Look.WUESTE && Math.abs(again.getMaxHealth() - SpiderKind.WUESTE.health) < 0.01, "Leben " + again.getMaxHealth());
        helper.assertTrue(again.getHealth() > 0.0f && again.getHealth() < again.getMaxHealth(), "sie ist nicht mehr verletzt: " + again.getHealth());
        helper.succeed();
    }

    /** Seide hält fest, gibt von selbst nach, und danach ist alles wie vorher. */
    private static void silk(GameTestHelper helper) {
        ground(helper, Blocks.STONE);
        ServerPlayer player = player(helper, "test-spinne-seide", 24.5, 24.5, 0.0f);
        double before = player.getAttributeValue(Attributes.MOVEMENT_SPEED);
        helper.runAfterDelay(5, () -> {
            helper.assertTrue(Webbing.wrap(player, Webbed.Kind.COCOON, 100, null), "die Seide hält nicht");
            helper.assertTrue(player.getAttributeValue(Attributes.MOVEMENT_SPEED) < 1.0e-4 && player.getAttributeValue(Attributes.JUMP_STRENGTH) < 1.0e-4, "er kann noch laufen");
            helper.assertTrue(player.getData(ModAttachments.WEBBED.get()).kind() == Webbed.Kind.COCOON && player.getData(ModAttachments.WEBBED.get()).holds(), "man sieht es ihm nicht an");
        });
        helper.runAfterDelay(80, () -> helper.assertTrue(Webbing.bound(player), "sie gibt zu früh nach"));
        helper.runAfterDelay(120, () -> {
            helper.assertTrue(!Webbing.bound(player) && !player.getData(ModAttachments.WEBBED.get()).holds(), "sie gibt nicht nach: " + Webbing.strength(player));
            helper.assertTrue(Math.abs(player.getAttributeValue(Attributes.MOVEMENT_SPEED) - before) < 1.0e-6, "er bleibt langsam");
            // Spinnen hält sie nicht
            WildSpider spider = wild(helper, Look.WITWE, 20.5, 20.5, 0.0f);
            helper.assertTrue(!Webbing.wrap(spider, Webbed.Kind.NET, 60, null), "eine Spinne hängt im Netz");
            spider.discard();
            Fix11WesenGameTests.leave(player);
            helper.succeed();
        });
    }

    /** Wer strampelt (springen drückt), ist viel früher frei. */
    private static void struggle(GameTestHelper helper) {
        ground(helper, Blocks.STONE);
        ServerPlayer player = player(helper, "test-spinne-strampeln", 24.5, 24.5, 0.0f);
        int[] kicks = {0};
        helper.runAfterDelay(5, () -> Webbing.wrap(player, Webbed.Kind.COCOON, 300, null));
        helper.onEachTick(() -> {
            if (helper.getTick() > 10 && Webbing.bound(player) && helper.getTick() % 3 == 0) {
                boolean down = helper.getTick() % 6 == 0;
                player.setLastClientInput(new Input(false, false, false, false, down, false, false));
                kicks[0] += down ? 1 : 0;
            }
        });
        ModGameTests.await(helper, () -> helper.getTick() > 12 && !Webbing.bound(player), 160, () -> "er kommt nicht frei: " + Webbing.strength(player) + " nach " + kicks[0], () -> {
            helper.assertTrue(kicks[0] >= 5 && kicks[0] <= 14, "so oft musste er strampeln: " + kicks[0]);
            Fix11WesenGameTests.leave(player);
            helper.succeed();
        });
    }

    /** Ein Freund schneidet ihn los, ohne ihn zu verletzen: mit dem Schwert auf einen Hieb. */
    private static void friend(GameTestHelper helper) {
        ground(helper, Blocks.STONE);
        ServerPlayer player = player(helper, "test-spinne-opfer", 24.5, 24.5, 0.0f);
        ServerPlayer friend = player(helper, "test-spinne-freund", 24.5, 22.8, 0.0f);
        helper.runAfterDelay(5, () -> {
            Webbing.wrap(player, Webbed.Kind.COCOON, 300, null);
            friend.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            friend.attack(player);
            helper.assertTrue(Webbing.bound(player) && Webbing.strength(player) < 0.7f, "mit der Hand reißt nichts: " + Webbing.strength(player));
            friend.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
            friend.attack(player);
            helper.assertTrue(!Webbing.bound(player), "das Schwert schneidet ihn nicht los");
            helper.assertTrue(player.getHealth() >= player.getMaxHealth(), "das hat ihm wehgetan");
            Fix11WesenGameTests.leave(player);
            Fix11WesenGameTests.leave(friend);
            helper.succeed();
        });
    }

    /** Ein Gang aus Stein, drei breit und drei hoch, der von Süden nach Norden führt. */
    private static int corridor(GameTestHelper helper) {
        int y = ground(helper, Blocks.STONE);
        for (int z = 16; z <= 32; z++) {
            for (int h = 0; h <= 3; h++) {
                helper.setBlock(new BlockPos(22, y + h, z), Blocks.STONE);
                helper.setBlock(new BlockPos(26, y + h, z), Blocks.STONE);
            }
            for (int x = 22; x <= 26; x++) {
                helper.setBlock(new BlockPos(x, y + 3, z), Blocks.STONE);
            }
        }
        return y;
    }

    /** Ein Radnetz passt genau in den Gang, hält auf, weckt die Spinne und zerreißt am Schwert. */
    private static void orbWeb(GameTestHelper helper) {
        int y = corridor(helper);
        ServerLevel level = helper.getLevel();
        OrbWeb.Gap gap = OrbWeb.gap(level, helper.absolutePos(new BlockPos(24, y, 24)));
        helper.assertTrue(gap != null && gap.wide() == 3 && gap.high() == 3, "kein Platz für ein Netz: " + gap);
        helper.assertTrue(OrbWeb.gap(level, helper.absolutePos(new BlockPos(36, y, 36))) == null, "ein Netz mitten im Freien");
        OrbWeb web = OrbWeb.spin(level, gap);
        AABB box = web.getBoundingBox();
        helper.assertTrue(Math.abs(Math.max(box.getXsize(), box.getZsize()) - 3.0) < 0.01 && Math.min(box.getXsize(), box.getZsize()) < 0.3 && Math.abs(box.getYsize() - 3.0) < 0.01, "sein Kasten: " + box);
        WildSpider spider = wild(helper, Look.WITWE, 24.5, 30.5, 180.0f);
        spider.removeAllGoals(goal -> true);
        ServerPlayer player = player(helper, "test-spinne-netz", 24.5, 24.5, 0.0f);
        ModGameTests.await(helper, () -> spider.getTarget() == player, 60, () -> "sie spürt ihn nicht im Netz", () -> {
            helper.assertTrue(web.isAlive(), "das Netz riss sofort");
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
            player.attack(web);
            helper.assertTrue(!web.isAlive(), "das Schwert zerreißt es nicht");
            spider.discard();
            Fix11WesenGameTests.leave(player);
            helper.succeed();
        });
    }

    /** Die Schwarze Witwe verhängt einen Gang, wenn sie nichts zu tun hat. */
    private static void weaves(GameTestHelper helper) {
        corridor(helper);
        WildSpider spider = wild(helper, Look.WITWE, 24.5, 24.5, 0.0f);
        spider.removeAllGoals(goal -> true);
        SpiderGoals.Weave weave = new SpiderGoals.Weave(spider);
        spider.goalSelector.addGoal(1, weave);
        // (sie sucht mit Glück: zehn Versuche etwa alle drei Sekunden)
        ModGameTests.await(helper, () -> !around(helper, OrbWeb.class).isEmpty(), 1500, () -> "sie webt kein Netz", () -> {
            around(helper, OrbWeb.class).forEach(Entity::discard);
            spider.discard();
            helper.succeed();
        });
    }

    /** Die Vogelspinne gräbt sich in den Sand; kommt jemand zu nahe, bricht sie hervor und packt ihn. */
    private static void trapdoor(GameTestHelper helper) {
        ground(helper, Blocks.SAND);
        WildSpider spider = wild(helper, Look.WUESTE, 24.5, 24.5, 0.0f);
        alone(spider);
        onlyHides(spider);
        ServerPlayer player = player(helper, "test-spinne-falltuer", 34.5, 24.5, 90.0f);
        helper.runAfterDelay(20, () -> {
            helper.assertTrue(spider.motor().canHide(), "sie kann sich hier nicht eingraben: " + state(spider));
            spider.motor().hide(false);
        });
        ModGameTests.await(helper, () -> spider.motor().act() == SpiderAct.HIDDEN, 200, () -> "sie verschwindet nicht: " + spider.motor().act(), () -> {
            helper.assertTrue(spider.getBbHeight() < 0.4f && !spider.mossy(), "man sieht noch mehr als den Deckel");
            helper.assertTrue(spider.getTarget() == null, "sie hat ihn schon bemerkt");
            Vec3 at = helper.absoluteVec(new Vec3(26.3, TownGameTests.ground(helper), 24.5));
            player.snapTo(at.x, at.y, at.z, 90.0f, 0.0f);
            ModGameTests.await(helper, () -> hurt(player) > 0.0f, 100, () -> "sie packt ihn nicht: " + state(spider), () -> {
                helper.assertTrue(spider.getBbHeight() > 0.9f, "sie ist noch flach");
                spider.discard();
                Fix11WesenGameTests.leave(player);
                helper.succeed();
            });
        });
    }

    /** Die Krabbenspinne setzt sich zwischen Blumen und rührt sich nicht, bis jemand nah genug ist. */
    private static void flowers(GameTestHelper helper) {
        int y = ground(helper, Blocks.GRASS_BLOCK);
        for (int i = -1; i <= 1; i++) {
            helper.setBlock(new BlockPos(24 + i, y, 26), Blocks.POPPY);
        }
        WildSpider spider = wild(helper, Look.BLUETE, 24.5, 24.5, 0.0f);
        alone(spider);
        onlyHides(spider);
        helper.runAfterDelay(20, () -> {
            helper.assertTrue(spider.motor().canHide(), "sie sieht die Blumen nicht: " + state(spider));
            spider.motor().hide(false);
        });
        helper.runAfterDelay(60, () -> {
            helper.assertTrue(spider.motor().act() == SpiderAct.HIDDEN && Crawls.lurks(spider), "sie lauert nicht: " + spider.motor().act());
            ServerPlayer player = player(helper, "test-spinne-blumen", 24.5, 22.2, 0.0f);
            ModGameTests.await(helper, () -> spider.getTarget() == player && !spider.motor().hidden(), 80, () -> "sie bemerkt ihn nicht", () -> {
                spider.discard();
                Fix11WesenGameTests.leave(player);
                helper.succeed();
            });
        });
    }

    /** Der Weberknecht verliert unterwegs drei Beine, nie die vorderen und nie zwei gegenüber. */
    private static void legs(GameTestHelper helper) {
        ground(helper, Blocks.STONE);
        WildSpider spider = wild(helper, Look.DUNKEL, 24.5, 24.5, 0.0f);
        spider.removeAllGoals(goal -> true);
        helper.runAfterDelay(5, () -> {
            ServerLevel level = helper.getLevel();
            for (int i = 0; i < 20 && spider.getHealth() > spider.getMaxHealth() * 0.2f; i++) {
                spider.damageCooldownTime = 0;
                spider.hurtServer(level, level.damageSources().generic(), 2.0f);
            }
            int lost = spider.lostLegs();
            helper.assertTrue(Integer.bitCount(lost) == 3 && (lost & 0b1111) == 0, "verloren: " + Integer.toBinaryString(lost) + " bei " + spider.getHealth() + " von " + spider.getMaxHealth());
            helper.assertTrue(around(helper, SeveredLeg.class).size() == 3, "am Boden liegen " + around(helper, SeveredLeg.class).size());
            helper.assertTrue(spider.getAttributeValue(Attributes.MOVEMENT_SPEED) < spider.getAttributeBaseValue(Attributes.MOVEMENT_SPEED) * 0.9, "er hinkt nicht");
            around(helper, SeveredLeg.class).forEach(Entity::discard);
            spider.discard();
            helper.succeed();
        });
    }

    // ---- je Art ihre Attacke

    private static void brood(GameTestHelper helper) {
        ground(helper, Blocks.STONE);
        LivingEntity knight = knight(helper, 24.5, 20.5);
        WildSpider mob = wild(helper, Look.WALD, 24.5, 26.5, 180.0f);
        helper.assertTrue(mob.motor().carries(), "sie trägt keine Brut");
        attack(helper, mob, MoveKind.BROOD, knight);
        ModGameTests.await(helper, () -> around(helper, Broodling.class).size() >= 5, 80, () -> "die Brut springt nicht ab: " + around(helper, Broodling.class).size(), () -> {
            helper.assertTrue(!mob.motor().carries() && mob.bare(), "sie trägt sie noch");
            ModGameTests.await(helper, () -> hurt(knight) > 0.0f, 200, () -> "keines beißt", () -> {
                knight.discard();
                mob.setTarget(null);
                ModGameTests.await(helper, () -> mob.motor().carries(), 500, () -> "sie kommen nicht zurück (" + around(helper, Broodling.class).size() + ")", () -> {
                    mob.discard();
                    helper.succeed();
                });
            });
        });
    }

    private static void burrow(GameTestHelper helper) {
        ground(helper, Blocks.SAND);
        LivingEntity knight = knight(helper, 24.5, 18.5);
        WildSpider mob = wild(helper, Look.WUESTE, 24.5, 26.5, 180.0f);
        attack(helper, mob, MoveKind.TRAPDOOR, knight);
        ModGameTests.await(helper, () -> mob.motor().act() == SpiderAct.UNDER, 60, () -> "sie taucht nicht ab: " + mob.motor().act(), () -> {
            float health = mob.getHealth();
            mob.hurtServer(helper.getLevel(), helper.getLevel().damageSources().generic(), 10.0f);
            helper.assertTrue(mob.getHealth() >= health, "unter der Erde trifft man sie");
            ModGameTests.await(helper, () -> hurt(knight) > 0.0f, 140, () -> "sie bricht nicht hervor (" + mob.motor().act() + ", Abstand " + mob.distanceTo(knight) + ")", () -> over(helper, mob));
        });
    }

    private static void leaps(GameTestHelper helper) {
        ground(helper, Blocks.STONE);
        LivingEntity knight = knight(helper, 24.5, 18.5);
        WildSpider mob = wild(helper, Look.DSCHUNGEL, 24.5, 25.5, 180.0f);
        attack(helper, mob, MoveKind.TRIPLE_LEAP, knight);
        int[] jumps = {0};
        boolean[] was = {false};
        double[] wide = {0.0, 0.0};
        double middle = helper.absoluteVec(new Vec3(24.5, 0.0, 0.0)).x;
        helper.onEachTick(() -> {
            boolean air = mob.motor().act() == SpiderAct.LEAP && !mob.onGround();
            jumps[0] += air && !was[0] ? 1 : 0;
            was[0] = air;
            wide[0] = Math.min(wide[0], mob.getX() - middle);
            wide[1] = Math.max(wide[1], mob.getX() - middle);
        });
        ModGameTests.await(helper, () -> hurt(knight) > 0.0f && jumps[0] >= 3, 120, () -> "Sprünge " + jumps[0] + ", Schaden " + hurt(knight), () -> {
            helper.assertTrue(wide[0] < -1.0 && wide[1] > 1.0, "sie springt nicht zu beiden Seiten: " + wide[0] + " bis " + wide[1]);
            over(helper, mob);
        });
    }

    private static void frost(GameTestHelper helper) {
        ground(helper, Blocks.STONE);
        LivingEntity knight = knight(helper, 24.5, 16.5);
        WildSpider mob = wild(helper, Look.SCHNEE, 24.5, 26.5, 180.0f);
        attack(helper, mob, MoveKind.FROST_WEB, knight);
        ModGameTests.await(helper, () -> Webbing.kind(knight) == Webbed.Kind.FROST && hurt(knight) > 0.0f && knight.getTicksFrozen() > 60, 100,
                () -> "er friert nicht: " + Webbing.kind(knight) + ", " + knight.getTicksFrozen(), () -> {
                    helper.assertTrue(!around(helper, WebPatch.class).isEmpty(), "kein klebriger Fleck");
                    over(helper, mob);
                });
    }

    private static void snatch(GameTestHelper helper) {
        ground(helper, Blocks.STONE);
        LivingEntity knight = knight(helper, 24.5, 18.5);
        WildSpider mob = wild(helper, Look.SUMPF, 24.5, 25.5, 180.0f);
        attack(helper, mob, MoveKind.SNATCH, knight);
        double from = knight.getZ();
        ModGameTests.await(helper, () -> Webbing.kind(knight) == Webbed.Kind.GRIP && mob.motor().act() == SpiderAct.HOLD, 80, () -> "sie packt ihn nicht: " + mob.motor().act() + ", " + mob.distanceTo(knight), () ->
                ModGameTests.await(helper, () -> knight.getZ() - from > 1.5, 70, () -> "sie schleppt ihn nicht fort: " + (knight.getZ() - from), () ->
                        ModGameTests.await(helper, () -> !Webbing.bound(knight), 100, () -> "sie lässt nicht los", () -> over(helper, mob))));
    }

    private static void net(GameTestHelper helper) {
        ground(helper, Blocks.STONE);
        LivingEntity knight = knight(helper, 24.5, 20.5);
        WildSpider mob = wild(helper, Look.WIESE, 24.5, 26.5, 180.0f);
        attack(helper, mob, MoveKind.CAST_NET, knight);
        ModGameTests.await(helper, () -> Webbing.kind(knight) == Webbed.Kind.NET, 80, () -> "das Netz trifft nicht", () -> over(helper, mob));
    }

    private static void grapple(GameTestHelper helper) {
        ground(helper, Blocks.STONE);
        LivingEntity knight = knight(helper, 24.5, 24.0);
        WildSpider mob = wild(helper, Look.BLUETE, 24.5, 26.0, 180.0f);
        attack(helper, mob, MoveKind.GRAPPLE, knight);
        ModGameTests.await(helper, () -> Webbing.kind(knight) == Webbed.Kind.GRIP, 60, () -> "sie packt nicht zu", () ->
                ModGameTests.await(helper, () -> knight.hasEffect(MobEffects.POISON), 40, () -> "kein Gift", () -> {
                    // ein kräftiger Treffer, und sie lässt los
                    mob.damageCooldownTime = 0;
                    mob.hurtServer(helper.getLevel(), helper.getLevel().damageSources().generic(), 8.0f);
                    ModGameTests.await(helper, () -> !Webbing.bound(knight), 10, () -> "sie hält trotzdem fest", () -> over(helper, mob));
                }));
    }

    private static void stilts(GameTestHelper helper) {
        ground(helper, Blocks.STONE);
        LivingEntity knight = knight(helper, 24.5, 24.0);
        WildSpider mob = wild(helper, Look.DUNKEL, 24.5, 26.3, 180.0f);
        attack(helper, mob, MoveKind.STILTS, knight);
        int[] hits = {0};
        float[] health = {knight.getHealth()};
        helper.onEachTick(() -> {
            if (knight.getHealth() < health[0]) {
                hits[0]++;
            }
            health[0] = knight.getHealth();
        });
        ModGameTests.await(helper, () -> hits[0] >= 1, 120, () -> "kein Stich trifft", () -> over(helper, mob));
    }

    private static void cocoon(GameTestHelper helper) {
        ground(helper, Blocks.STONE);
        LivingEntity knight = knight(helper, 24.5, 20.5);
        WildSpider mob = wild(helper, Look.WITWE, 24.5, 26.5, 180.0f);
        attack(helper, mob, MoveKind.COCOON, knight);
        ModGameTests.await(helper, () -> Webbing.kind(knight) == Webbed.Kind.COCOON, 80, () -> "er ist nicht eingesponnen", () -> over(helper, mob));
    }

    private static void whip(GameTestHelper helper) {
        ground(helper, Blocks.STONE);
        LivingEntity knight = knight(helper, 24.5, 22.0);
        WildSpider mob = wild(helper, Look.TIEFE, 24.5, 26.0, 180.0f);
        attack(helper, mob, MoveKind.WHIP, knight);
        ModGameTests.await(helper, () -> hurt(knight) > 0.0f, 60, () -> "der Hieb trifft nicht", () -> over(helper, mob));
    }

    private static void venom(GameTestHelper helper) {
        ground(helper, Blocks.STONE);
        LivingEntity knight = knight(helper, 24.5, 23.5);
        WildCaveSpider mob = ModEntities.CAVE_SPIDER.get().create(helper.getLevel(), EntitySpawnReason.MOB_SUMMONED);
        place(helper, mob, helper.absoluteVec(new Vec3(24.5, TownGameTests.ground(helper), 26.5)), 180.0f);
        attack(helper, mob, MoveKind.VENOM_SPRAY, knight);
        ModGameTests.await(helper, () -> knight.hasEffect(MobEffects.POISON), 60, () -> "das Gift trifft nicht", () -> over(helper, mob));
    }
}
