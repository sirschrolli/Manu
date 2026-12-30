package io.github.sirschrolli.kingdomsatwar.client.ambience;

import io.github.sirschrolli.kingdomsatwar.client.sound.Hearing;
import io.github.sirschrolli.kingdomsatwar.registry.AmbientSounds;
import io.github.sirschrolli.kingdomsatwar.world.ambience.AirField;
import io.github.sirschrolli.kingdomsatwar.world.ambience.AmbienceProfile;
import io.github.sirschrolli.kingdomsatwar.world.ambience.CaveFlavor;
import io.github.sirschrolli.kingdomsatwar.world.ambience.Chorus;
import io.github.sirschrolli.kingdomsatwar.world.ambience.Habitat;
import io.github.sirschrolli.kingdomsatwar.world.ambience.Voice;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Wer sich in der Landschaft meldet (seit 2.0): Eine Amsel setzt sich in einen echten Baum und singt von dort ein paar Strophen, eine zweite
 * antwortet aus einem anderen; geht man hin, wird sie lauter, und kommt man zu nahe, fliegt sie auf. Frösche sitzen am echten Ufer, Bienen
 * fliegen von Blume zu Blume, Gänse ziehen im Herbst über einen hinweg.
 */
final class Singers {
    /** „Deutlich“ war sein Wunsch: Bei der üblichen Reglerstellung (70 %) sind die Rufe damit gut zu hören. */
    private static final float LOUD = 1.3f;
    /** Wer als Nächstes drankommt: sorgt für Abwechslung. */
    private static final Chorus CHORUS = new Chorus();
    private static final List<Singer> ACTIVE = new ArrayList<>();
    private static final List<Passer> PASSING = new ArrayList<>();
    private static int nextStart;
    private static boolean welcome;

    /** Einer, der von einer Stelle aus ein paar Strophen singt. */
    private static final class Singer {
        private final Voice voice;
        private final Vec3 at;
        private final float loud;
        private final float tone;
        private int left;
        private int wait;
        /** Hat ihm schon einer geantwortet, oder ist er selbst die Antwort? */
        private boolean answered;
        private @Nullable SpotVoice last;

        private Singer(Voice voice, Vec3 at, int phrases, int wait, RandomSource random) {
            this.voice = voice;
            this.at = at;
            this.left = phrases;
            this.wait = wait;
            this.loud = 0.8f + random.nextFloat() * 0.2f;
            // jeder klingt ein wenig anders, bleibt aber bei seiner Stimme
            this.tone = voice.pitch() * (0.95f + random.nextFloat() * 0.1f);
        }
    }

    /** Einer, der vorbeizieht. */
    private static final class Passer {
        private final Voice voice;
        private Vec3 at;
        private Vec3 speed;
        private int ticks;
        private int calls;
        private int wait;
        private final float bend;
        private @Nullable SpotVoice sound;

        private Passer(Voice voice, Vec3 at, Vec3 speed, int ticks, int calls, float bend) {
            this.voice = voice;
            this.at = at;
            this.speed = speed;
            this.ticks = ticks;
            this.calls = calls;
            this.bend = bend;
        }
    }

    private Singers() {}

    static void reset() {
        ACTIVE.clear();
        PASSING.forEach(Singers::end);
        PASSING.clear();
        CHORUS.clear();
    }

    /** Ein neues Biom: Es grüßt sofort mit einer seiner Stimmen. */
    static void greet() {
        welcome = true;
    }

    /** Wie viele gerade singen (für die Vorführung). */
    static int singing() {
        return ACTIVE.size();
    }

    static void tick(Scene scene) {
        sing(scene);
        pass(scene);
        AmbienceProfile profile = scene.profile();
        if (profile == null || scene.ticks() < nextStart && !welcome || BiomeAmbience.stillness() > 0.3f) {
            return;
        }
        RandomSource random = scene.level().getRandom();
        // was zum Biom dazukommt: das Gewässer, in dem man taucht, die Festung, in der man steht
        for (Map.Entry<AmbienceProfile, Float> extra : scene.extras().entrySet()) {
            for (AmbienceProfile.Spot spot : extra.getKey().spots()) {
                if (dares(scene, spot, extra.getValue(), random)) {
                    return;
                }
            }
        }
        if (scene.water() > 0.5f) {
            welcome = false;
            return;     // unter Wasser singt kein Vogel
        }
        // drinnen hört man nur, was durch eine Öffnung kommt – außer in Welten und Verliesen, die selbst drinnen liegen; im Haus und tief im Berg
        // raschelt kein Laub, und kein Fuchs bellt neben einem (für die Höhlen sorgt CaveAmbience)
        boolean audible = scene.exposure() > 0.06f;
        boolean enclosed = profile.cave() == CaveFlavor.NONE || profile.cave().walls() || scene.level().dimensionType().hasCeiling() || !scene.level().dimensionType().hasSkyLight();
        boolean cavern = CaveAmbience.cave() > 0.3f;
        // in den Kampfdimensionen wird es wilder, je weniger Leben der Boss noch hat
        float weight = Math.max(0.5f, scene.weights().getOrDefault(profile, 0.0f)) * (1.0f + 2.2f * scene.rage());
        if (welcome) {
            welcome = false;
            if (audible) {
                welcome(scene, profile, random);
            }
            return;
        }
        for (AmbienceProfile.Spot spot : profile.spots()) {
            Voice voice = spot.voice();
            if (!audible && !(voice.home().anywhere() && (enclosed || cavern && voice.home() == Habitat.ANY))) {
                continue;
            }
            if (dares(scene, spot, weight, random)) {
                return;
            }
        }
    }

    /** Fängt einer an? Wer lange nicht dran war, eher (siehe {@link Chorus}). */
    private static boolean dares(Scene scene, AmbienceProfile.Spot spot, float weight, RandomSource random) {
        Voice voice = spot.voice();
        float chance = spot.perMinute() / 1200.0f * voice.when().weight(scene.moment()) * weight * CHORUS.eager(voice, scene.ticks());
        if (chance <= 0.0f || random.nextFloat() >= chance || !begin(scene, voice, random)) {
            return false;
        }
        nextStart = scene.ticks() + 6 + random.nextInt(14);
        return true;
    }

    private static void welcome(Scene scene, AmbienceProfile profile, RandomSource random) {
        Voice best = null;
        float most = 0.0f;
        for (AmbienceProfile.Spot spot : profile.spots()) {
            float fit = spot.perMinute() * spot.voice().when().weight(scene.moment()) * (0.5f + random.nextFloat());
            if (fit > most && spot.voice().speed() <= 0.0f && CHORUS.room(spot.voice()) && CHORUS.since(spot.voice(), scene.ticks()) > 300) {
                most = fit;
                best = spot.voice();
            }
        }
        if (best != null && begin(scene, best, random)) {
            nextStart = scene.ticks() + 12;
        }
    }

    /** Sucht einen Platz und fängt an; {@code false}: Hier gibt es keinen. */
    private static boolean begin(Scene scene, Voice voice, RandomSource random) {
        if (voice.speed() > 0.0f) {
            if (!Hearing.outdoors() || !passBy(scene, voice, random)) {
                return false;
            }
            CHORUS.passes(voice, scene.ticks());
            return true;
        }
        Vec3 at = spot(scene, voice, random);
        if (at == null) {
            return false;
        }
        int phrases = voice.min() + random.nextInt(voice.max() - voice.min() + 1);
        ACTIVE.add(new Singer(voice, at, phrases, 0, random));
        CHORUS.begins(voice, scene.ticks());
        return true;
    }

    private static @Nullable Vec3 spot(Scene scene, Voice voice, RandomSource random) {
        Habitat home = voice.home();
        if (scene.water() > 0.5f) {
            Vec3 at = home.find(scene.level(), scene.ear(), voice.near(), voice.far(), random);
            // nicht über der Oberfläche
            return at == null || home != Habitat.ANY ? at : new Vec3(at.x, Math.min(at.y, scene.ear().y + scene.depth() - 0.8), at.z);
        }
        if (scene.level().dimensionType().hasCeiling() && home != Habitat.HORIZON && home != Habitat.BELOW) {
            // in Gängen und Hallen dorthin, wo man auch hinkäme
            AirField air = Hearing.field();
            Vec3 there = air == null || home != Habitat.ANY ? null : air.somewhere(scene.level(), Math.min(voice.near(), 14), voice.far(), false, random);
            if (there != null) {
                return there;
            }
            Vec3 floor = Habitat.floor(scene.level(), scene.ear(), voice.near(), voice.far(), random);
            return floor != null || home != Habitat.ANY ? floor : home.find(scene.level(), scene.ear(), voice.near(), voice.far(), random);
        }
        AirField field = Hearing.field();
        if (scene.exposure() < 0.06f || !Hearing.outdoors() && home == Habitat.ANY) {
            // im Raum: irgendwo in der Luft, die man auch erreicht
            if (home == Habitat.ANY || home == Habitat.GROUND) {
                return field == null ? null : field.somewhere(scene.level(), Math.min(voice.near(), 8), Math.min(voice.far(), 24), false, random);
            }
            return home.anywhere() ? home.find(scene.level(), scene.ear(), voice.near(), voice.far(), random) : null;
        }
        Vec3 at = home.find(scene.level(), scene.ear(), voice.near(), voice.far(), random);
        // unten im Schacht zählt auch der Weg nach oben: Der Baum fünfzig Blöcke über einem ist zu weit
        return at == null || home == Habitat.HORIZON || home == Habitat.BELOW || at.distanceTo(scene.ear()) < voice.far() + 14.0 ? at : null;
    }

    private static void sing(Scene scene) {
        Minecraft minecraft = Minecraft.getInstance();
        RandomSource random = scene.level().getRandom();
        List<Singer> more = new ArrayList<>();
        Iterator<Singer> it = ACTIVE.iterator();
        while (it.hasNext()) {
            Singer singer = it.next();
            boolean busy = singer.last != null && minecraft.getSoundManager().isActive(singer.last);
            double distance = singer.at.distanceTo(scene.ear());
            if (singer.voice.home().shy() && distance < 4.5) {
                it.remove();
                CHORUS.ends(singer.voice);
                if (flies(singer.voice.sound())) {
                    flush(scene, singer.at, random);
                }
                continue;
            }
            if (busy) {
                CHORUS.heard(scene.ticks());
                continue;
            }
            if (singer.left <= 0 || distance > singer.voice.far() + 40.0) {
                it.remove();
                CHORUS.ends(singer.voice);
                continue;
            }
            // schlägt das Wetter um oder wird es Nacht, hört er mittendrin auf
            if (--singer.wait > 0) {
                continue;
            }
            if (singer.voice.when().weight(scene.moment()) <= 0.03f) {
                it.remove();
                CHORUS.ends(singer.voice);
                continue;
            }
            float inside = Hearing.outdoors() ? 1.0f : 0.9f;
            singer.last = SpotVoice.play(singer.voice.sound(), singer.at, singer.voice.volume() * singer.loud * scene.master() * inside * LOUD, singer.tone);
            singer.left--;
            singer.wait = Math.round((singer.voice.pause() + random.nextFloat() * (singer.voice.rest() - singer.voice.pause())) * 20.0f);
            // einer antwortet – und dabei bleibt es, sonst ruft bald der ganze Wald dasselbe
            if (!singer.answered && random.nextFloat() < singer.voice.answer() * 0.5f && CHORUS.room(singer.voice)) {
                Vec3 other = spot(scene, singer.voice, random);
                if (other != null && other.distanceTo(singer.at) > 10.0) {
                    singer.answered = true;
                    Singer second = new Singer(singer.voice, other, 1 + random.nextInt(Math.max(1, singer.voice.max() - 1)), 20 + random.nextInt(30), random);
                    second.answered = true;
                    more.add(second);
                    CHORUS.begins(singer.voice, scene.ticks());
                }
            }
        }
        ACTIVE.addAll(more);
    }

    private static boolean flies(String sound) {
        return sound.startsWith("bird_") || sound.equals("woodpecker");
    }

    /** Aufgescheucht: Er flattert davon. */
    private static void flush(Scene scene, Vec3 at, RandomSource random) {
        Vec3 away = at.subtract(scene.ear());
        Vec3 way = new Vec3(away.x, 0.0, away.z).normalize().add(0.0, 0.45, 0.0).yRot((random.nextFloat() - 0.5f) * 1.2f).normalize();
        SpotVoice.fly("wing_small", false, at, way.scale(0.32), 0.9f * scene.master() * LOUD, 0.95f);
    }

    // ------------------------------------------------------------------ was vorbeizieht

    private static boolean passBy(Scene scene, Voice voice, RandomSource random) {
        double angle = random.nextDouble() * Math.PI * 2.0;
        Vec3 way = new Vec3(Math.cos(angle), 0.0, Math.sin(angle));
        Vec3 aside = new Vec3(-way.z, 0.0, way.x).scale((random.nextBoolean() ? 1.0 : -1.0) * (1.5 + random.nextDouble() * voice.near() * 0.5));
        Vec3 middle;
        if (voice.home() == Habitat.FLOWER) {
            // von Blume zu Blume: ohne Blumen keine Biene
            Vec3 flower = Habitat.FLOWER.find(scene.level(), scene.ear(), 1, voice.near(), random);
            if (flower == null) {
                return false;
            }
            middle = flower.add(0.0, 0.5, 0.0);
        } else {
            double height = scene.water() > 0.5f ? random.nextDouble() * 6.0 - 3.5 : voice.home() == Habitat.SKY ? 9.0 + random.nextDouble() * 14.0 : 0.6 + random.nextDouble() * 3.0;
            middle = scene.ear().add(aside).add(0.0, height, 0.0);
        }
        boolean loop = AmbientSounds.has("ambient.loop." + voice.sound());
        // ein kurzer Laut (Flügelschlagen) beginnt so, dass er am nächsten Punkt gerade in der Mitte ist
        double before = loop || voice.max() > 1 ? voice.far() : voice.speed() * 1.2;
        Vec3 speed = way.scale(voice.speed() / 20.0);
        int ticks = (int) Math.round(before * 2.0 / voice.speed() * 20.0);
        int calls = voice.min() + random.nextInt(voice.max() - voice.min() + 1);
        PASSING.add(new Passer(voice, middle.subtract(way.scale(before)), speed, ticks, calls, (random.nextFloat() - 0.5f) * (loop ? 0.09f : 0.004f)));
        return true;
    }

    private static void pass(Scene scene) {
        RandomSource random = scene.level().getRandom();
        Iterator<Passer> it = PASSING.iterator();
        while (it.hasNext()) {
            Passer passer = it.next();
            Voice voice = passer.voice;
            boolean loop = AmbientSounds.has("ambient.loop." + voice.sound());
            if (--passer.ticks <= 0 || passer.calls <= 0 && !loop && (passer.sound == null || !Minecraft.getInstance().getSoundManager().isActive(passer.sound))) {
                end(passer);
                it.remove();
                continue;
            }
            // Insekten fliegen in Bögen, Vögel fast geradeaus
            if (passer.bend != 0.0f) {
                passer.speed = passer.speed.yRot(passer.bend * (loop ? Mth.sin(passer.ticks / 9.0f) : 1.0f));
            }
            passer.at = passer.at.add(passer.speed);
            float volume = voice.volume() * scene.master() * LOUD * (Hearing.outdoors() ? 1.0f : 0.3f);
            if (loop) {
                if (passer.sound == null) {
                    passer.sound = SpotVoice.fly(voice.sound(), true, passer.at, passer.speed, volume, voice.pitch());
                } else {
                    passer.sound.steer(passer.speed, Math.min(1.0f, passer.ticks / 12.0f));
                }
            } else if (passer.calls > 0 && --passer.wait <= 0 && (passer.sound == null || !Minecraft.getInstance().getSoundManager().isActive(passer.sound))) {
                passer.sound = SpotVoice.fly(voice.sound(), false, passer.at, passer.speed, volume, voice.pitch());
                passer.calls--;
                passer.wait = Math.round((voice.pause() + random.nextFloat() * (voice.rest() - voice.pause())) * 20.0f);
            }
        }
    }

    private static void end(Passer passer) {
        if (passer.sound != null && passer.sound.isLooping()) {
            passer.sound.finish();
        }
    }

    /** Für die Vorführung und Tests am laufenden Spiel: diese Stimme jetzt. */
    static boolean now(Scene scene, Voice voice) {
        return begin(scene, voice, scene.level().getRandom());
    }
}
