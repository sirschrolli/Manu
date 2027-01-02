package io.github.sirschrolli.kingdomsatwar.client.ambience;

import io.github.sirschrolli.kingdomsatwar.client.sound.Hearing;
import io.github.sirschrolli.kingdomsatwar.client.sound.Trace;
import io.github.sirschrolli.kingdomsatwar.registry.AmbientSounds;
import io.github.sirschrolli.kingdomsatwar.world.ambience.AirField;
import io.github.sirschrolli.kingdomsatwar.world.ambience.AirField.Opening;
import io.github.sirschrolli.kingdomsatwar.world.ambience.AmbienceProfile;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Was ringsum weht und zirpt (seit 2.0): Jeder Teppich besteht aus vier Schleifen, die in vier Himmelsrichtungen stehen – dreht man den Kopf,
 * bleibt der Wind, wo er war, und Böen ziehen von einer Seite zur anderen. Unter einem Dach rücken die vier dorthin, wo es offen ist: Der
 * Wind kommt durch die Tür, die Grillen durchs Fenster; ist alles zu, bleibt nur ein dumpfer Hauch.
 *
 * <p>Was in fremden Welten überall in der Luft liegt (das Dröhnen der Leere, der Atem einer Gruft), kommt drinnen aus den vier Richtungen, in die es am
 * weitesten geht: Man hört, wohin der Gang führt.
 */
final class Surround {
    private static final double AWAY = 14.0;
    /** Der Teppich bleibt Teppich: Einzelne Rufe stehen davor (im Spiel gemessen: ruhiger Wald am Tag etwa −34 LUFS, Rufe gut 12 dB darüber). */
    private static final float BACKGROUND = 1.0f;
    private static final Map<String, Ring> RINGS = new HashMap<>();
    /** Von draußen. */
    private static final Side[] SIDES = {new Side(), new Side(), new Side(), new Side()};
    /** Aus den Gängen. */
    private static final Side[] INNER = {new Side(), new Side(), new Side(), new Side()};

    /** Eine der vier Richtungen: von wo, wie viel, wie dumpf. */
    static final class Side {
        Vec3 at = Vec3.ZERO;
        float gain;
        float dull;
    }

    /** Ein Teppich ringsum. */
    static final class Ring {
        private final LoopVoice[] voices = new LoopVoice[4];

        /** Führt die vier Schleifen nach; {@code loops}: je Richtung eine eigene (Regen auf Laub hier, auf Stein dort). */
        void tick(int ticks, SoundSource source, String[] loops, float volume, float gust, Side[] sides) {
            for (int i = 0; i < 4; i++) {
                Side side = sides[i];
                String loop = loops[loops.length == 1 ? 0 : i];
                float loud = loop == null ? 0.0f : volume * side.gain * 0.5f * (gust <= 0.0f ? 1.0f : blow(ticks, i, gust));
                LoopVoice voice = this.voices[i];
                if (voice != null && (voice.over() || loop != null && !voice.name().equals(loop))) {
                    voice = null;       // die alte verstummt von selbst
                    this.voices[i] = null;
                }
                if (voice == null && loud > 0.004f && AmbientSounds.has("ambient.loop." + loop)) {
                    voice = LoopVoice.play(loop, source, side.at, (i * 0.25f + (ticks % 97) / 97.0f * 0.2f + 0.02f) % 1.0f);
                    this.voices[i] = voice;
                }
                if (voice != null) {
                    voice.aim(side.at, loud, side.dull);
                }
            }
        }
    }

    /** Alles, was von einem Teppich gerade verlangt wird (zwei Biome gehen ineinander über, ein Ort tut etwas dazu). */
    private static final class Layer {
        private float volume;
        private float gust;
        private float indoor;
    }

    private Surround() {}

    static void reset() {
        RINGS.clear();
    }

    /** Die vier Richtungen in diesem Tick (auch der Regen fragt danach). */
    static Side[] sides() {
        return SIDES;
    }

    static void tick(Scene scene) {
        place(scene);
        inner(scene);
        Map<String, Layer> layers = new HashMap<>();
        // unter Wasser ist von der Luft darüber fast nichts mehr zu hören
        float under = Mth.lerp(scene.water(), 1.0f, 0.06f);
        scene.weights().forEach((profile, weight) -> add(scene, layers, profile, weight * under));
        scene.extras().forEach((profile, weight) -> add(scene, layers, profile, weight));
        if (scene.storm() > 0.01f) {
            more(layers, "wind_howl", scene.storm() * 1.4f * under * scene.master(), 0.9f, 0.0f);
        }
        // auf See schwappt es rings ums Boot
        if (scene.land().water() > 0.5f && scene.buried() < 0.1f) {
            more(layers, "lapping", (scene.land().water() - 0.5f) * 1.1f * under * scene.master(), 0.0f, 0.0f);
        }
        layers.forEach((loop, layer) -> {
            // was überall in der Luft liegt, bleibt auch drinnen – und kommt dann aus den Gängen
            boolean within = layer.indoor >= 0.3f;
            float shelter = !within ? 1.0f : layer.indoor >= 0.99f ? 1.0f : Mth.lerp(scene.exposure(), layer.indoor, 1.0f) * (1.0f - scene.buried() * (1.0f - layer.indoor));
            RINGS.computeIfAbsent(loop, k -> new Ring())
                    .tick(scene.ticks(), BiomeAmbience.SOURCE, new String[] {loop}, Math.min(1.6f, layer.volume) * shelter, layer.gust, within ? INNER : SIDES);
        });
        RINGS.keySet().removeIf(loop -> !layers.containsKey(loop));
    }

    private static void add(Scene scene, Map<String, Layer> layers, AmbienceProfile profile, float weight) {
        for (AmbienceProfile.Bed bed : profile.beds()) {
            // zur besten Zeit singen mehr Vögel, aber der ferne Chor wird nicht lauter als alles andere
            float now = Math.min(1.15f, bed.when().weight(scene.moment()));
            more(layers, bed.sound(), bed.volume() * BACKGROUND * weight * now * (1.0f + bed.high() * scene.altitude()) * scene.master(), bed.gust(), bed.indoor());
        }
    }

    private static void more(Map<String, Layer> layers, String loop, float volume, float gust, float indoor) {
        Layer layer = layers.computeIfAbsent(loop, k -> new Layer());
        layer.volume += volume;
        layer.gust = Math.max(layer.gust, gust);
        layer.indoor = Math.max(layer.indoor, indoor);
    }

    /** Stellt die vier Richtungen auf: im Freien ringsum, unter Dach an die Öffnungen. */
    private static void place(Scene scene) {
        Vec3 ear = scene.ear();
        List<Opening> openings = Hearing.openings();
        boolean[] taken = new boolean[4];
        if (!Hearing.outdoors()) {
            for (Opening opening : openings) {
                if (Trace.ON && scene.ticks() % 10 == 0) {
                    Trace.steady(opening.dull() < 0.2f ? "opening" : "window", opening.seen(), Math.max(0.1f, opening.gain()));
                }
                Vec3 way = opening.seen().subtract(ear);
                double length = way.length();
                Vec3 at = length < 0.5 ? opening.at() : ear.add(way.scale(Math.max(3.0, Math.min(length, AWAY)) / length));
                int best = nearest(SIDES, taken, at);
                if (best >= 0) {
                    taken[best] = true;
                    SIDES[best].at = at;
                    // im Freien stehen vier Seiten ringsum, hier trägt oft eine einzige alles: nahe an der offenen Tür ist es fast so laut wie draußen
                    SIDES[best].gain = Math.min(1.8f, opening.gain() * 2.7f);
                    SIDES[best].dull = opening.dull();
                }
            }
        }
        for (int i = 0; i < 4; i++) {
            if (taken[i]) {
                continue;
            }
            Vec3 compass = compass(i);
            SIDES[i].at = ear.add(compass.x * AWAY, 3.0, compass.z * AWAY);
            if (Hearing.outdoors()) {
                SIDES[i].gain = 1.0f;
                SIDES[i].dull = 0.0f;
            } else {
                // durch Wände und Dach nur ein Hauch, tief im Berg nichts
                SIDES[i].gain = 0.2f * (1.0f - scene.buried());
                SIDES[i].dull = 0.88f;
            }
        }
        // unter einem Vordach ist es nach allen Seiten offen – aber nie lauter als draußen
        float all = 0.0f;
        for (Side side : SIDES) {
            all += side.gain * side.gain;
        }
        if (all > 3.4f) {
            float less = (float) Math.sqrt(3.4f / all);
            for (Side side : SIDES) {
                side.gain *= Hearing.outdoors() ? 1.0f : less;
            }
        }
    }

    /** Stellt auf, was überall in der Luft liegt: im Freien ringsum, in Gängen und Hallen dorthin, wo es am weitesten hineingeht. */
    private static void inner(Scene scene) {
        Vec3 ear = scene.ear();
        AirField field = Hearing.field();
        boolean[] taken = new boolean[4];
        if (field != null) {
            for (AirField.Route reach : field.reaches()) {
                Vec3 way = reach.seen().subtract(ear);
                double length = way.length();
                if (length < 0.5) {
                    continue;
                }
                Vec3 at = ear.add(way.scale(Mth.clamp(length, 4.0, AWAY) / length));
                int best = nearest(INNER, taken, at);
                if (best >= 0) {
                    taken[best] = true;
                    INNER[best].at = at;
                    INNER[best].gain = 0.5f + 0.6f * Math.min(1.0f, reach.path() / 22.0f);
                    INNER[best].dull = Math.min(0.5f, reach.dull() * 0.6f);
                }
            }
        }
        for (int i = 0; i < 4; i++) {
            if (!taken[i]) {
                Vec3 compass = compass(i);
                INNER[i].at = ear.add(compass.x * AWAY, 2.0, compass.z * AWAY);
                INNER[i].gain = field == null ? 1.0f : 0.3f;
                INNER[i].dull = field == null ? 0.0f : 0.6f;
            }
        }
    }

    private static int nearest(Side[] sides, boolean[] taken, Vec3 at) {
        int best = -1;
        for (int i = 0; i < 4; i++) {
            if (!taken[i] && (best < 0 || sides[i].at.distanceToSqr(at) < sides[best].at.distanceToSqr(at))) {
                best = i;
            }
        }
        return best;
    }

    private static Vec3 compass(int side) {
        double angle = side * Math.PI / 2.0 + 0.35;
        return new Vec3(Math.cos(angle), 0.0, Math.sin(angle));
    }

    /** Wie stark es aus dieser Richtung gerade bläst: Der Wind dreht langsam, und die Böen wandern um einen herum. */
    static float blow(int ticks, int side, float gust) {
        double from = ticks / 2900.0 * Math.PI * 2.0;
        double facing = 0.5 + 0.5 * Math.cos(side * Math.PI / 2.0 + 0.35 - from);
        double late = ticks - facing * 26.0;
        double wave = 0.5 + 0.27 * Math.sin(late / 67.0) + 0.16 * Math.sin(late / 23.0 + 1.3) + 0.12 * Math.sin(late / 151.0 + side * 0.6);
        return (float) Mth.lerp(gust, 1.0, Mth.clamp(wave, 0.0, 1.0) * (0.75 + 0.85 * facing));
    }

    /** Nichts davon soll mehr klingen (abgeschaltet): Die Schleifen blenden von selbst aus. */
    static void hush() {
        RINGS.clear();
    }
}
