package io.github.sirschrolli.kingdomsatwar.client.ambience;

import io.github.sirschrolli.kingdomsatwar.client.sound.Hearing;
import io.github.sirschrolli.kingdomsatwar.client.sound.Trace;
import io.github.sirschrolli.kingdomsatwar.registry.AmbientSounds;
import io.github.sirschrolli.kingdomsatwar.world.ambience.AirField.Opening;
import io.github.sirschrolli.kingdomsatwar.world.ambience.AmbienceProfile;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Was ringsum weht und zirpt (seit 2.0): Jeder Teppich besteht aus vier Schleifen, die in vier Himmelsrichtungen stehen – dreht man den Kopf,
 * bleibt der Wind, wo er war, und Böen ziehen von einer Seite zur anderen. Unter einem Dach rücken die vier dorthin, wo es offen ist: Der
 * Wind kommt durch die Tür, die Grillen durchs Fenster; ist alles zu, bleibt nur ein dumpfer Hauch.
 *
 * <p>Die beidohrigen Teppiche fremder Welten (Leere, Schattenwelt …) laufen daneben wie bisher.
 */
final class Surround {
    private static final double AWAY = 14.0;
    /** Der Teppich bleibt Teppich: Einzelne Rufe stehen davor (im Spiel gemessen: ruhiger Wald am Tag etwa −34 LUFS, Rufe gut 12 dB darüber). */
    private static final float BACKGROUND = 1.0f;
    private static final Map<String, Ring> RINGS = new HashMap<>();
    private static final Map<String, BedSound> BEDS = new HashMap<>();
    private static final Side[] SIDES = {new Side(), new Side(), new Side(), new Side()};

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

    private Surround() {}

    static void reset() {
        RINGS.clear();
        Minecraft minecraft = Minecraft.getInstance();
        for (BedSound bed : BEDS.values()) {
            minecraft.getSoundManager().stop(bed);
        }
        BEDS.clear();
    }

    /** Die vier Richtungen in diesem Tick (auch der Regen fragt danach). */
    static Side[] sides() {
        return SIDES;
    }

    static void tick(Scene scene) {
        place(scene);
        Map<String, Float> around = new HashMap<>();
        Map<String, Float> gusts = new HashMap<>();
        Map<String, Float> everywhere = new HashMap<>();
        float under = Mth.lerp(scene.water(), 1.0f, 0.1f);
        for (Map.Entry<AmbienceProfile, Float> entry : scene.weights().entrySet()) {
            for (AmbienceProfile.Bed bed : entry.getKey().beds()) {
                // zur besten Zeit singen mehr Vögel, aber der ferne Chor wird nicht lauter als alles andere
                float now = Math.min(1.15f, bed.when().weight(scene.moment()));
                float volume = bed.volume() * BACKGROUND * entry.getValue() * now * (1.0f + bed.high() * scene.altitude()) * under * scene.master();
                if (bed.around()) {
                    around.merge(bed.sound(), volume, Float::sum);
                    gusts.merge(bed.sound(), bed.gust(), Math::max);
                } else {
                    float shelter = bed.indoor() >= 0.99f ? 1.0f : Mth.lerp(scene.exposure(), bed.indoor(), 1.0f) * (1.0f - scene.buried());
                    everywhere.merge(bed.sound(), volume * shelter * 1.1f, Float::sum);
                }
            }
        }
        if (scene.storm() > 0.01f) {
            around.merge("wind_howl", scene.storm() * 1.4f * under * scene.master(), Float::sum);
            gusts.merge("wind_howl", 0.9f, Math::max);
        }
        // auf See schwappt es rings ums Boot
        if (scene.land().water() > 0.5f && scene.buried() < 0.1f) {
            around.merge("lapping", (scene.land().water() - 0.5f) * 1.1f * under * scene.master(), Float::sum);
        }
        for (Map.Entry<String, Float> entry : around.entrySet()) {
            RINGS.computeIfAbsent(entry.getKey(), k -> new Ring())
                    .tick(scene.ticks(), BiomeAmbience.SOURCE, new String[] {entry.getKey()}, Math.min(1.6f, entry.getValue()), gusts.getOrDefault(entry.getKey(), 0.0f), SIDES);
        }
        RINGS.entrySet().removeIf(entry -> !around.containsKey(entry.getKey()));
        beds(scene.ticks(), everywhere);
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
                int best = -1;
                for (int i = 0; i < 4; i++) {
                    if (!taken[i] && (best < 0 || SIDES[i].at.distanceToSqr(at) < SIDES[best].at.distanceToSqr(at))) {
                        best = i;
                    }
                }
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

    // ------------------------------------------------------------------ beidohrige Teppiche

    private static void beds(int ticks, Map<String, Float> targets) {
        Minecraft minecraft = Minecraft.getInstance();
        Iterator<Map.Entry<String, BedSound>> it = BEDS.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<String, BedSound> entry = it.next();
            BedSound sound = entry.getValue();
            if (sound.isStopped() || !minecraft.getSoundManager().isActive(sound) && ticks - sound.createdAt > 40) {
                it.remove();
                continue;
            }
            sound.target = Math.min(1.0f, targets.getOrDefault(entry.getKey(), 0.0f));
        }
        for (Map.Entry<String, Float> entry : targets.entrySet()) {
            if (entry.getValue() > 0.004f && !BEDS.containsKey(entry.getKey()) && AmbientSounds.has("ambient.bed." + entry.getKey())) {
                BedSound sound = new BedSound(AmbientSounds.bed(entry.getKey()));
                sound.target = Math.min(1.0f, entry.getValue());
                sound.createdAt = ticks;
                BEDS.put(entry.getKey(), sound);
                minecraft.getSoundManager().play(sound);
            }
        }
    }

    /** Nichts davon soll mehr klingen (abgeschaltet). */
    static void hush(int ticks) {
        beds(ticks, Map.of());
        RINGS.clear();
    }

    /** Ein beidohriger Teppich: läuft endlos und folgt sanft seiner Ziel-Lautstärke; verstummt er ganz, endet er. */
    static final class BedSound extends AbstractTickableSoundInstance {
        float target;
        int createdAt;
        private int silent;

        BedSound(SoundEvent event) {
            super(event, BiomeAmbience.SOURCE, SoundInstance.createUnseededRandom());
            this.looping = true;
            this.delay = 0;
            this.volume = 0.0f;
            this.relative = true;
            this.attenuation = SoundInstance.Attenuation.NONE;
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }

        @Override
        public void tick() {
            float diff = this.target - this.volume;
            float step = Math.max(Math.abs(diff) * 0.05f, 0.004f);
            this.volume = Math.abs(diff) <= step ? this.target : this.volume + Math.signum(diff) * step;
            if (this.target <= 0.0f && this.volume <= 0.001f) {
                if (++this.silent > 20) {
                    this.stop();
                }
            } else {
                this.silent = 0;
            }
        }
    }
}
