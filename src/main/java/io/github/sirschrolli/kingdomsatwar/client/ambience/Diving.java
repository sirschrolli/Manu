package io.github.sirschrolli.kingdomsatwar.client.ambience;

import io.github.sirschrolli.kingdomsatwar.client.sound.Trace;
import io.github.sirschrolli.kingdomsatwar.world.ambience.Landmark;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Unter Wasser (seit 2.0): die eigenen Schwimmzüge links und rechts, Blasen, die von einem weg nach oben steigen, Regen auf der Oberfläche über einem,
 * Boote, die darüber fahren, Riffe, die genau dort knistern, wo Korallen stehen, und leiser Gesang aus versunkenen Mauern. Was im Gewässer selbst lebt,
 * steht in {@link io.github.sirschrolli.kingdomsatwar.world.ambience.Waters}.
 */
final class Diving {
    private static final float LOUD = 1.25f;
    /** Nach so vielen Blöcken kommt der nächste Schwimmzug (wer schneller schwimmt, zieht weiter durch). */
    private static final double STROKE = 1.9;
    private static final Surround.Ring RAIN = new Surround.Ring();
    private static final Surround.Side[] ABOVE = {new Surround.Side(), new Surround.Side(), new Surround.Side(), new Surround.Side()};
    private static final List<Hull> HULLS = new ArrayList<>();
    private static @Nullable LoopVoice reef;
    private static Vec3 last = Vec3.ZERO;
    private static double swum;
    private static boolean right;
    private static int breath;
    private static int song;

    /** Ein Boot über einem, mit dem Rauschen seines Rumpfs. */
    private static final class Hull {
        private final AbstractBoat boat;
        private Vec3 at;
        private double speed;
        private @Nullable LoopVoice voice;

        private Hull(AbstractBoat boat) {
            this.boat = boat;
            this.at = boat.position();
        }
    }

    private Diving() {}

    static void reset() {
        HULLS.clear();
        reef = null;
        song = 0;
        breath = 0;
        swum = 0.0;
    }

    static void tick(Scene scene) {
        reef(scene);
        rain(scene);
        boats(scene);
        if (scene.water() < 0.5f) {
            last = scene.ear();
            return;
        }
        RandomSource random = scene.level().getRandom();
        strokes(scene, random);
        if (--breath <= 0) {
            // ausatmen: Die Blasen steigen von einem weg nach oben
            breath = 70 + random.nextInt(60);
            Vec3 look = scene.player().getViewVector(1.0f);
            SpotVoice.fly("dive_bubbles", false, scene.ear().add(look.scale(0.6)), new Vec3(look.x * 0.01, 0.085, look.z * 0.01), 0.42f * scene.master(), 1.12f);
        }
        if (song == 0) {
            song = scene.ticks() + 60 + random.nextInt(160);
        } else if (scene.ticks() >= song) {
            song = scene.ticks() + 260 + random.nextInt(360);
            Vec3 wall = CaveAmbience.eerie() && scene.marks().strength(Landmark.RUIN) > 0.05f && BiomeAmbience.fight() < 0.2f
                    ? scene.marks().spot(Landmark.RUIN, scene.ear(), false, random) : null;
            if (wall != null) {
                SpotVoice.play("ruin_song", wall, 0.8f * scene.master() * LOUD, 1.0f);
            }
        }
    }

    /** Alle paar Blöcke ein Zug, abwechselnd links und rechts. */
    private static void strokes(Scene scene, RandomSource random) {
        double moved = scene.ear().distanceTo(last);
        last = scene.ear();
        if (moved > 3.0) {
            return;     // hingesetzt, nicht geschwommen
        }
        swum += moved;
        if (swum < STROKE + moved * 7.0) {
            return;
        }
        swum = 0.0;
        right = !right;
        Vec3 look = scene.player().getViewVector(1.0f);
        Vec3 side = new Vec3(-look.z, 0.0, look.x).normalize().scale(right ? 1.0 : -1.0);
        SpotVoice.exactly("swim_stroke", scene.ear().add(side).add(look.scale(0.5)).add(0.0, -0.4, 0.0), (0.4f + random.nextFloat() * 0.12f) * scene.master() * LOUD,
                (float) Mth.clamp(0.85 + moved * 0.8, 0.85, 1.2));
    }

    /** Das Riff knistert dort, wo lebende Korallen stehen. */
    private static void reef(Scene scene) {
        if (reef != null && reef.over()) {
            reef = null;
        }
        float strength = scene.marks().strength(Landmark.REEF) * scene.water();
        Vec3 at = strength <= 0.01f ? null : scene.marks().spot(Landmark.REEF, scene.ear(), true, scene.level().getRandom());
        if (at == null) {
            return;     // die Schleife blendet von selbst aus
        }
        double away = at.distanceTo(scene.ear());
        float volume = 1.4f * (float) Math.sqrt(strength) * (float) Mth.clamp(1.15 - away / 18.0, 0.15, 1.0) * scene.master();
        // nicht näher als zwei Blöcke, sonst springt es zwischen den Ohren hin und her
        Vec3 way = at.subtract(scene.ear());
        Vec3 from = away < 2.5 ? scene.ear().add(away < 0.2 ? new Vec3(0.0, -2.5, 0.0) : way.scale(2.5 / away)) : at;
        if (reef == null && volume > 0.01f) {
            reef = LoopVoice.play("reef", BiomeAmbience.SOURCE, from, 0.3f);
        }
        if (reef != null) {
            reef.aim(from, volume, 0.0f);
            if (Trace.ON && scene.ticks() % 10 == 0) {
                Trace.steady("reef", from, volume);
            }
        }
    }

    /** Regen auf der Oberfläche über einem: je tiefer, desto ferner. */
    private static void rain(Scene scene) {
        float volume = scene.water() * BiomeAmbience.rain() * Mth.clamp(1.0f - scene.depth() / 26.0f, 0.0f, 1.0f) * scene.master();
        for (int i = 0; i < 4; i++) {
            double angle = i * Math.PI / 2.0 + 0.8;
            ABOVE[i].at = scene.ear().add(Math.cos(angle) * 6.0, Math.max(1.5, scene.depth()), Math.sin(angle) * 6.0);
            ABOVE[i].gain = 1.0f;
            ABOVE[i].dull = 0.0f;
        }
        RAIN.tick(scene.ticks(), SoundSource.WEATHER, new String[] {"rain_under"}, volume, 0.0f, ABOVE);
    }

    private static void boats(Scene scene) {
        if (scene.ticks() % 10 == 0 && scene.water() > 0.5f) {
            for (AbstractBoat boat : scene.level().getEntitiesOfClass(AbstractBoat.class, scene.player().getBoundingBox().inflate(36.0, 30.0, 36.0))) {
                if (HULLS.size() < 4 && HULLS.stream().noneMatch(hull -> hull.boat == boat)) {
                    HULLS.add(new Hull(boat));
                }
            }
        }
        Iterator<Hull> it = HULLS.iterator();
        while (it.hasNext()) {
            Hull hull = it.next();
            Vec3 now = hull.boat.position();
            hull.speed += (Math.min(1.0, now.distanceTo(hull.at)) - hull.speed) * 0.2;
            hull.at = now;
            double away = now.distanceTo(scene.ear());
            boolean gone = hull.boat.isRemoved() || away > 44.0;
            if (hull.voice != null && hull.voice.over()) {
                hull.voice = null;
            }
            if (gone && hull.voice == null) {
                it.remove();
                continue;
            }
            float near = (float) Mth.clamp(1.0 - away / 40.0, 0.0, 1.0);
            float volume = gone ? 0.0f : scene.water() * near * near * (float) Mth.clamp(0.12 + hull.speed * 3.0, 0.0, 1.0) * scene.master() * LOUD;
            if (hull.voice == null && volume > 0.01f) {
                hull.voice = LoopVoice.play("boat_wash", SoundSource.NEUTRAL, now, scene.level().getRandom().nextFloat() * 0.9f).speed(0.15f);
            }
            if (hull.voice != null) {
                hull.voice.aim(now, volume, 0.0f);
                if (Trace.ON && scene.ticks() % 10 == 0 && volume > 0.02f) {
                    Trace.steady("boat_wash", now, volume);
                }
            }
        }
    }
}
