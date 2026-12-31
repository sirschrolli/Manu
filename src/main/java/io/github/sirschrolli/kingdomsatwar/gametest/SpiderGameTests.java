package io.github.sirschrolli.kingdomsatwar.gametest;

import io.github.sirschrolli.kingdomsatwar.entity.combat.Combat;
import io.github.sirschrolli.kingdomsatwar.entity.crawl.CrawlGoals;
import io.github.sirschrolli.kingdomsatwar.entity.crawl.CrawlPath;
import io.github.sirschrolli.kingdomsatwar.entity.crawl.Crawler;
import io.github.sirschrolli.kingdomsatwar.entity.crawl.Crawls;
import io.github.sirschrolli.kingdomsatwar.entity.creature.monster.WildSpider;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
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
                spider.setInvulnerableTime(0);
                spider.setHealth(spider.getMaxHealth());
                spider.hurtServer(level, level.damageSources().generic(), 4.0f);
            }
            helper.assertTrue(!spider.crawler().holds() && spider.crawler().dazed(), "Zwanzig Treffer, und sie liegt nicht unten: " + spider.crawler().mode() + " " + spider.crawler().face()
                    + " " + helper.relativeVec(spider.position()) + " " + spider.getHealth());
        });
        helper.runAfterDelay(135, () -> helper.assertTrue(spider.crawler().act() == io.github.sirschrolli.kingdomsatwar.entity.crawl.SpiderAct.BACK,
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
}
