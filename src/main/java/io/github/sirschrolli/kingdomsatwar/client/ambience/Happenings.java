package io.github.sirschrolli.kingdomsatwar.client.ambience;

import io.github.sirschrolli.kingdomsatwar.client.sound.Hearing;
import io.github.sirschrolli.kingdomsatwar.world.ambience.AirField;
import io.github.sirschrolli.kingdomsatwar.world.ambience.Habitat;
import io.github.sirschrolli.kingdomsatwar.world.ambience.Happening;
import io.github.sirschrolli.kingdomsatwar.world.ambience.Realm;
import io.github.sirschrolli.kingdomsatwar.world.ambience.Surroundings;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/**
 * Spielt, was in einer Welt nur alle paar Minuten geschieht ({@link Happening}, seit 2.0): Jedes Mal ein kleiner Ablauf, der sich durch die Welt bewegt –
 * ein Riese stapft in fünfzig Blöcken Entfernung vorbei, die Welt reißt auf und verstummt danach, Feen singen reihum aus den Bäumen.
 */
final class Happenings {
    private static final float LOUD = 1.25f;

    /** Was als Nächstes dran ist. */
    private record Cue(int at, Consumer<Scene> act) {}

    private static final List<Cue> CUES = new ArrayList<>();
    private static int next;

    private Happenings() {}

    static void reset() {
        CUES.clear();
        next = 0;
    }

    static void tick(Scene scene) {
        if (!CUES.isEmpty()) {
            List<Cue> due = new ArrayList<>();
            CUES.removeIf(cue -> cue.at() <= scene.ticks() && due.add(cue));
            due.forEach(cue -> cue.act().accept(scene));
            return;
        }
        if (scene.ticks() % 20 != 0) {
            return;
        }
        if (next == 0) {
            next = scene.ticks() + 500;     // erst einmal ankommen
        }
        // mitten im Kampf nicht: Da soll man hören, was wirklich da ist
        if (scene.ticks() < next || BiomeAmbience.fight() > 0.2f || BiomeAmbience.stillness() > 0.05f) {
            return;
        }
        RandomSource random = scene.level().getRandom();
        for (Map.Entry<Happening, Float> entry : scene.realm().happenings().entrySet()) {
            Happening what = entry.getKey();
            if (what.eerie() && !CaveAmbience.eerie() || random.nextFloat() >= entry.getValue() / 60.0f * fits(scene, what)) {
                continue;
            }
            if (begin(scene, what, random)) {
                next = scene.ticks() + 800 + random.nextInt(900);
                return;
            }
        }
    }

    /** Wie gut es gerade passt (0: gar nicht). */
    private static float fits(Scene scene, Happening what) {
        boolean diving = scene.water() > 0.5f;
        return switch (what) {
            case DEEP_GIANT -> diving ? Mth.clamp(scene.room() / 14.0f, 0.0f, 1.0f) : scene.realm() == Realm.SEA && scene.land().water() > 0.7f ? 0.7f : 0.0f;
            case FAE_CHOIR -> diving ? 0.0f : scene.moment().night() * 1.4f;
            case QUAKE -> 1.0f;
            // tief im Fels hört man keinen Riesen und keine Insel, die zerbricht
            case GIANT, BOULDER, BREAK -> diving ? 0.0f : 1.0f - 0.7f * scene.buried();
            default -> diving ? 0.0f : 1.0f;
        };
    }

    /** Beginnt den Ablauf; {@code false}: Hier ist gerade kein Platz dafür. */
    static boolean begin(Scene scene, Happening what, RandomSource random) {
        int now = scene.ticks();
        double angle = random.nextDouble() * Math.PI * 2.0;
        Vec3 way = new Vec3(Math.cos(angle), 0.0, Math.sin(angle));
        Vec3 ear = scene.ear();
        switch (what) {
            case QUAKE -> quake(scene, now, way, random);
            case BOULDER -> {
                Vec3 at = ear.add(way.scale(20.0 + random.nextInt(22))).add(0.0, random.nextInt(9) - 3, 0.0);
                // am liebsten dort, wo die Insel wirklich aufhört
                for (Surroundings.Place place : scene.land().places()) {
                    if (place.kind() == Surroundings.Kind.VOID && place.at().distanceTo(ear) > 9.0) {
                        at = place.at().add(0.0, 4.0, 0.0);
                        break;
                    }
                }
                Vec3 edge = at;
                spot(now, "rock_grind", edge, 0.9f, 0.9f);
                later(now + 46, s -> SpotVoice.fly("void_fall", false, edge, new Vec3(0.0, -0.5, 0.0), 0.95f * s.master() * LOUD, 1.0f));
            }
            case ENDERMEN -> {
                Vec3 first = ear.add(way.scale(26.0 + random.nextInt(20)));
                Vec3 second = ear.add(way.yRot((random.nextBoolean() ? 1.0f : -1.0f) * (1.2f + random.nextFloat())).scale(12.0 + random.nextInt(12)));
                spot(now, "end_chatter", first, 0.95f, 1.0f);
                spot(now + 84, "end_blink", first, 0.8f, 1.0f);
                spot(now + 98, "end_blink", second, 0.8f, 1.08f);
                spot(now + 132, "end_chatter", second, 0.7f, 1.06f);
            }
            case STALKER -> {
                return Stalker.begin(random, true);
            }
            case GIANT -> giant(scene, now, way, random);
            case BREAK -> {
                Vec3 at = ear.add(way.scale(38.0)).add(0.0, 10.0, 0.0);
                through(now, "world_swell", at, 0.85f, 1.0f, 0.15f);
                through(now + 50, "world_crack", at, 1.0f, 1.0f, 0.12f);
                later(now + 54, s -> SpotVoice.playAt("cave_rumble", s.ear().add(0.0, -14.0, 0.0), 0.8f * s.master() * LOUD, 0.9f, 0.1f));
                later(now + 60, s -> CaveAmbience.dust(s, s.level().getRandom(), 20));
                // und dann: nichts mehr
                later(now + 150, s -> BiomeAmbience.still(190 + s.level().getRandom().nextInt(80)));
            }
            case CALLING -> {
                spot(now, "reverse_song", ear.add(way.scale(34.0)).add(0.0, 4.0, 0.0), 0.8f, 1.0f);
                float side = random.nextBoolean() ? 1.0f : -1.0f;
                later(now + 110, s -> whisper(s, side * 1.5f, 3.4));
                later(now + 170, s -> whisper(s, side * -1.5f, 2.8));
                later(now + 236, s -> whisper(s, (float) Math.PI, 2.0));
            }
            case FAE_CHOIR -> {
                return choir(scene, now, random);
            }
            case DEEP_GIANT -> {
                // unter einem durch: kommt von vorn oder der Seite, taucht unter einem hindurch und verliert sich dahinter
                double below = scene.water() > 0.5f ? Mth.clamp(scene.room() * 0.8, 7.0, 20.0) : 20.0;
                Vec3 speed = way.scale(0.34);
                Vec3 start = ear.subtract(way.scale(26.0)).add(-way.z * 5.0, -below, way.x * 5.0);
                later(now, s -> SpotVoice.fly("deep_giant", false, start, speed, 0.95f * s.master() * LOUD, 1.0f));
                later(now + 150, s -> SpotVoice.fly("deep_giant", false, start.add(speed.scale(150.0)), speed, 0.8f * s.master() * LOUD, 0.9f));
                spot(now + 210, "sub_creak", ear.add(0.0, -below, 0.0), 0.8f, 0.9f);
            }
        }
        return true;
    }

    /** Der Fels bebt: Grollen von unten, dann reißt es an zwei Stellen, und von der Decke kommen Glut und Steine. */
    private static void quake(Scene scene, int now, Vec3 way, RandomSource random) {
        Vec3 ear = scene.ear();
        through(now, "cave_rumble", ear.add(way.scale(6.0)).add(0.0, -14.0, 0.0), 1.0f, 0.92f, 0.2f);
        through(now + 16, "nether_crack", ear.add(way.scale(17.0)).add(0.0, 3.0, 0.0), 0.95f, 1.0f, 0.25f);
        through(now + 58, "nether_crack", ear.add(way.yRot(2.2f).scale(30.0)), 0.9f, 0.86f, 0.4f);
        for (int i = 0; i < 6; i++) {
            int at = now + 22 + i * 13 + random.nextInt(8);
            String sound = i % 3 == 2 ? "cave_pebble" : "ember_fall";
            later(at, s -> {
                AirField field = Hearing.field();
                RandomSource dice = s.level().getRandom();
                Vec3 spot = field == null ? Habitat.floor(s.level(), s.ear(), 3, 14, dice) : field.underCeiling(s.level(), 3, 14, dice);
                if (spot != null) {
                    SpotVoice.play(sound, spot, 0.85f * s.master() * LOUD, 1.0f);
                }
                CaveAmbience.dust(s, dice, 14);
            });
        }
    }

    /** Ein Riese zieht vorbei: ein weiter Bogen, jeder Schritt ein Schlag; über dem Nichts trägt ihn der Flügelschlag. */
    private static void giant(Scene scene, int now, Vec3 way, RandomSource random) {
        Vec3 aside = new Vec3(-way.z, 0.0, way.x).scale((random.nextBoolean() ? 1.0 : -1.0) * (40.0 + random.nextInt(14)));
        Vec3 from = scene.ear().add(aside).subtract(way.scale(44.0));
        boolean flies = scene.realm() == Realm.VOID || scene.land().hollow() > 0.45f;
        int steps = 12;
        int pace = 27 + random.nextInt(5);
        for (int i = 0; i < steps; i++) {
            Vec3 at = from.add(way.scale(88.0 * i / (steps - 1)));
            if (!flies) {
                through(now + i * pace, "giant_step", at.add(0.0, -3.0, 0.0), 0.95f, i % 2 == 0 ? 1.0f : 0.94f, 0.4f);
            } else if (i % 3 == 0) {
                Vec3 high = at.add(0.0, 14.0, 0.0);
                later(now + i * pace, s -> SpotVoice.fly("dragon_wings", false, high, way.scale(88.0 / (steps - 1) / pace), s.master() * LOUD, 0.72f));
            }
            if (i == 3 || i == 8) {
                through(now + i * pace + 12, "giant_breath", at.add(0.0, 9.0, 0.0), 0.9f, 1.0f, 0.4f);
            }
        }
    }

    private static void whisper(Scene scene, float turn, double away) {
        Vec3 look = scene.player().getViewVector(1.0f);
        Vec3 way = new Vec3(look.x, 0.0, look.z).normalize().yRot(turn);
        SpotVoice.playAt("cave_whisper", scene.ear().add(way.scale(away)), 0.85f * scene.master(), 0.96f, 0.0f);
    }

    /** Drei bis fünf Feen in verschiedenen Bäumen; jede setzt ein Stück nach der vorigen ein, zusammen ein Akkord, der wandert. */
    private static boolean choir(Scene scene, int now, RandomSource random) {
        int[][] chords = {{0, 7, 4, 12}, {5, 9, 0, 12}, {-5, 7, 2, 11}, {0, 4, 7, 16}};
        List<Vec3> seats = new ArrayList<>();
        for (int i = 0; i < 16 && seats.size() < 4; i++) {
            Vec3 at = Habitat.TREE.find(scene.level(), scene.ear(), 9, 32, random);
            if (at == null) {
                at = Habitat.GROUND.find(scene.level(), scene.ear(), 12, 30, random);
            }
            // eine Insel tiefer ist zu weit für ein gemeinsames Lied
            if (at != null && Math.abs(at.y - scene.ear().y) < 17.0) {
                Vec3 seat = at;
                if (seats.stream().noneMatch(other -> other.distanceToSqr(seat) < 64.0)) {
                    seats.add(seat);
                }
            }
        }
        if (seats.size() < 2) {
            return false;
        }
        for (int verse = 0; verse < chords.length; verse++) {
            for (int i = 0; i < seats.size(); i++) {
                float tone = (float) Math.pow(2.0, chords[verse][i] / 12.0);
                spot(now + verse * 78 + i * 13, "fae_choir", seats.get(i), 0.62f, tone);
            }
        }
        return true;
    }

    private static void spot(int at, String sound, Vec3 place, float volume, float tone) {
        later(at, scene -> SpotVoice.play(sound, place, volume * scene.master() * LOUD, tone));
    }

    /** Was so gewaltig ist, geht durch Berge hindurch: höchstens so dumpf ({@code most}). */
    private static void through(int at, String sound, Vec3 place, float volume, float tone, float most) {
        later(at, scene -> {
            Hearing.Way way = Hearing.way(scene.level(), scene.ear(), place);
            SpotVoice.playAt(sound, way.from(), volume * scene.master() * LOUD, tone, Math.min(most, way.dull()));
        });
    }

    private static void later(int at, Consumer<Scene> act) {
        CUES.add(new Cue(at, act));
    }
}
