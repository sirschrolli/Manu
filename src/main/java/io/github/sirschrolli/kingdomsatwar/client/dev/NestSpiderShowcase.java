package io.github.sirschrolli.kingdomsatwar.client.dev;

import static io.github.sirschrolli.kingdomsatwar.client.dev.RulerShowcase.OX;
import static io.github.sirschrolli.kingdomsatwar.client.dev.RulerShowcase.OZ;

import io.github.sirschrolli.kingdomsatwar.client.dev.RulerShowcase.Stage;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.client.dev.WildSpiderShowcase.Cue;
import io.github.sirschrolli.kingdomsatwar.client.dev.WildSpiderShowcase.Rig;
import io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster.DungeonMonster;
import io.github.sirschrolli.kingdomsatwar.entity.miniboss.MiniBoss;
import io.github.sirschrolli.kingdomsatwar.entity.voidrealm.StarWeaverEntity;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Vorführung der Spinnen aus Dungeons und Nestern und der großen (2.0): jede aus der Nähe, von der Seite und von hinten; dazu ihre Künste als Filme. */
final class NestSpiderShowcase {
    /** {@code home}: „nest“, „eis“ oder „stern“ ({@link SpiderStage#nest}); {@code high}: worauf die Kamera blickt, im Verhältnis zur Höhe. */
    private record Actor(String name, Supplier<? extends EntityType<? extends Mob>> type, String home, double high) {}

    private static final List<Actor> ACTORS = List.of(
            new Actor("eis", () -> ModEntities.ICE_SPIDER.get(), "eis", 0.55),
            new Actor("spinnling", () -> ModEntities.SPIDERLING.get(), "nest", 0.5),
            new Actor("weberin", () -> ModEntities.WEB_WEAVER.get(), "nest", 0.55),
            new Actor("brutmutter", () -> ModEntities.BROOD_MOTHER.get(), "nest", 0.55),
            new Actor("koenigin", () -> ModEntities.SPIDER_QUEEN.get(), "nest", 0.6),
            new Actor("ritter", () -> ModEntities.SPIDER_KNIGHT.get(), "nest", 0.6),
            new Actor("sternweberin", () -> ModEntities.STAR_WEAVER.get(), "stern", 0.5),
            new Actor("sternling", () -> ModEntities.STAR_SPIDERLING.get(), "stern", 0.5));

    private NestSpiderShowcase() {}

    private static Actor actor(String name) {
        return ACTORS.stream().filter(a -> a.name().equals(name)).findFirst().orElseThrow();
    }

    private static Mob put(ServerLevel level, Stage stage, Actor actor, double x, double z, float yaw, boolean still) {
        Mob mob = actor.type().get().create(level, EntitySpawnReason.COMMAND);
        RulerShowcase.place(level, mob, new Vec3(OX + x, stage.y, OZ + z), yaw, still);
        if (mob instanceof MiniBoss mini) {
            mini.miniBoss().setHome(mob.blockPosition());
            mini.miniBoss().hold(100000);
        }
        return mob;
    }

    static void portraits(Deque<Step> steps, boolean lizards) {
        Stage stage = new Stage();
        RulerShowcase.prepare(steps, stage);
        WildSpiderShowcase.look(steps, lizards);
        String one = lizards ? "nestechse_" : "nestspinne_";
        String home = "";
        for (Actor actor : ACTORS) {
            Mob[] mob = new Mob[1];
            boolean dress = !actor.home().equals(home);
            home = actor.home();
            steps.add(Step.server(level -> {
                RulerShowcase.clear(level, stage);
                if (dress) {
                    SpiderStage.nest(level, stage.y, actor.home(), 9, 8);
                }
                mob[0] = put(level, stage, actor, 0.5, -0.5, 26.0f, true);
                if (mob[0] instanceof MiniBoss mini) {
                    mini.setAwake(true);
                }
            }));
            steps.add(RulerShowcase.at(stage, 0.0, 3.0, 8.0, 0.5, 1.0, -0.5));
            steps.add(Step.waitTicks(80));
            steps.add(Step.waitForChunks(800));
            shot(steps, stage, mob, actor, one + actor.name(), -12.0, 0.42, 1.85);
            shot(steps, stage, mob, actor, one + actor.name() + "_seite", 40.0, 0.26, 1.95);
        }
    }

    /** Die Bossleisten der großen: mit Spinnen und (für alle, die keine sehen mögen) mit Echsen. */
    static void bars(Deque<Step> steps) {
        Stage stage = new Stage();
        RulerShowcase.prepare(steps, stage);
        steps.add(Step.hud(true));
        for (String name : new String[] {"koenigin", "ritter", "brutmutter", "sternweberin"}) {
            Actor actor = actor(name);
            steps.add(Step.server(level -> {
                RulerShowcase.clear(level, stage);
                SpiderStage.nest(level, stage.y, actor.home(), 9, 8);
                Mob mob = put(level, stage, actor, 0.5, -0.5, 20.0f, false);
                mob.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.0);
                if (mob instanceof MiniBoss mini) {
                    mini.miniBoss().wake(level, null);
                }
            }));
            steps.add(RulerShowcase.at(stage, 1.5, 2.6, 8.0, 0.5, 1.6, -0.5));
            for (boolean lizards : new boolean[] {false, true}) {
                WildSpiderShowcase.look(steps, lizards);
                steps.add(Step.waitTicks(70));
                steps.add(Step.once(minecraft -> minecraft.gui.hud.getChat().clearMessages(false)));
                steps.add(Step.screenshot((lizards ? "leiste_echse_" : "leiste_spinne_") + name));
            }
        }
        steps.add(Step.hud(false));
    }

    /** Ein Bild; {@code turn}: Blickrichtung um sie herum (Grad, 0 = von vorn), {@code up}: wie steil von oben, {@code far}: Abstand in Breiten. */
    private static void shot(Deque<Step> steps, Stage stage, Mob[] mob, Actor actor, String name, double turn, double up, double far) {
        steps.add(Step.once(minecraft -> {
            double wide = Math.max(0.6, mob[0].getBbWidth()) * far;
            double w = Math.toRadians(turn);
            Vec3 to = mob[0].position().add(0.0, mob[0].getBbHeight() * actor.high(), 0.0);
            RulerShowcase.look(minecraft, to.add(Math.sin(w) * wide, wide * up, Math.cos(w) * wide), to);
        }));
        steps.add(Step.waitTicks(16));
        steps.add(Step.screenshot(name));
    }

    /** Eine Kunst im Film: {@code id}, so viele Bilder, so weit steht der Ritter weg. */
    private record Act(String id, int frames, double gap) {}

    static void film(Deque<Step> steps, String film) {
        Stage stage = new Stage();
        RulerShowcase.prepare(steps, stage);
        WildSpiderShowcase.look(steps, film.startsWith("film_nestechse_"));
        String name = film.substring(film.lastIndexOf('_') + 1);
        List<Act> acts = switch (name) {
            case "koenigin" -> List.of(new Act("wake", 60, 6.0), new Act("web_prison", 60, 6.5), new Act("venom_fountains", 74, 7.0), new Act("silk_drop", 84, 5.0));
            case "ritter" -> List.of(new Act("wake", 60, 5.0), new Act("venom_thrust", 46, 3.6), new Act("web_throw", 60, 6.5), new Act("rappel", 46, 6.5));
            case "brutmutter" -> List.of(new Act("wake", 60, 6.0), new Act("web", 60, 6.5), new Act("pounce", 50, 6.5), new Act("brood", 70, 6.0));
            case "sternweberin" -> List.of(new Act("CONSTELLATION", 90, 7.0), new Act("COCOON", 70, 5.5), new Act("DROP", 100, 6.0));
            case "dungeon" -> List.of(new Act("eis", 70, 6.5), new Act("weberin", 70, 6.5), new Act("spinnling", 50, 4.2));
            default -> throw new IllegalArgumentException(film);
        };
        boolean dungeon = name.equals("dungeon");
        String home = dungeon ? "nest" : actor(name).home();
        List<Mob> mobs = new ArrayList<>();
        List<LivingEntity> targets = new ArrayList<>();
        steps.add(Step.server(level -> {
            RulerShowcase.clear(level, stage);
            SpiderStage.nest(level, stage.y, home, 11, 9);
            cast(level, stage, dungeon ? actor(acts.getFirst().id()) : actor(name), acts.getFirst(), mobs, targets);
        }));
        steps.add(RulerShowcase.at(stage, 0.0, 2.6, 8.5, 0.0, 1.3, 0.0));
        List<Cue> cues = new ArrayList<>();
        int at = 0;
        int[] starts = new int[acts.size()];
        for (int i = 0; i < acts.size(); i++) {
            Act act = acts.get(i);
            int index = i;
            starts[i] = at;
            if (i > 0) {
                cues.add(new Cue(at, level -> cast(level, stage, dungeon ? actor(act.id()) : actor(name), act, mobs, targets)));
            }
            cues.add(new Cue(at + 10, level -> start(level, mobs.get(index), targets.get(index), act)));
            at += act.frames();
        }
        int[] frame = {0};
        int[] seen = {-1};
        Rig[] rig = new Rig[1];
        WildSpiderShowcase.film(steps, film, at, cues, minecraft -> {
            int now = frame[0]++;
            int i = starts.length - 1;
            while (i > 0 && now < starts[i] + 2) {
                i--;
            }
            if (i != seen[0]) {
                rig[0] = new Rig();
                seen[0] = i;
            }
            int cast = Math.min(i, mobs.size() - 1);
            Mob mob = mobs.get(cast);
            LivingEntity target = targets.get(cast);
            double big = mob.getBbWidth();
            double x = (mob.getX() + target.getX()) / 2.0;
            double gap = Math.abs(mob.getX() - target.getX());
            double air = Math.max(0.0, mob.getY() - stage.y);
            double far = 1.5 + big * 0.85 + Math.min(gap, 9.0) * 0.42 + air * 0.75;
            double high = 0.75 + mob.getBbHeight() * 0.30 + air * 0.55;
            rig[0].follow(minecraft, new Vec3(x + 1.1, stage.y + high + far * 0.12, OZ + far), new Vec3(x - 0.15, stage.y + high, OZ), 0.12);
        });
    }

    /** Neuer Auftritt: Alles vom letzten geht, sie und ihr Ritter stehen sich gegenüber. */
    private static void cast(ServerLevel level, Stage stage, Actor actor, Act act, List<Mob> mobs, List<LivingEntity> targets) {
        for (Entity e : level.getEntitiesOfClass(Entity.class, new AABB(OX - 40, stage.y - 6, OZ - 40, OX + 40, stage.y + 40, OZ + 40), e -> !(e instanceof Player))) {
            e.discard();
        }
        Mob mob = put(level, stage, actor, -act.gap() / 2.0, 0.0, -90.0f, false);
        mob.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.0);
        mob.removeAllGoals(goal -> goal.getClass().getName().contains("CrawlGoals") || goal.getClass().getName().contains("MeleeAttack"));
        if (mob instanceof MiniBoss mini && !act.id().equals("wake")) {
            mini.setAwake(true);
        }
        mobs.add(mob);
        targets.add(WildSpiderShowcase.dummy(level, stage, act.gap() / 2.0, 0.0, 90.0f));
    }

    private static void start(ServerLevel level, Mob mob, LivingEntity target, Act act) {
        mob.setTarget(target);
        if (mob instanceof MiniBoss mini) {
            if (act.id().equals("wake")) {
                mini.miniBoss().wake(level, null);
            } else {
                mini.miniBoss().force(level, act.id(), target);
            }
            mini.miniBoss().hold(100000);
        } else if (mob instanceof StarWeaverEntity weaver) {
            weaver.forceAttack(StarWeaverEntity.Attack.valueOf(act.id()));
        } else if (mob instanceof DungeonMonster monster) {
            monster.force(0, target);
        }
    }
}
