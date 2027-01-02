package io.github.sirschrolli.kingdomsatwar.client.ambience;

import io.github.sirschrolli.kingdomsatwar.client.sound.Hearing;
import io.github.sirschrolli.kingdomsatwar.client.sound.Trace;
import io.github.sirschrolli.kingdomsatwar.world.ambience.AirField;
import io.github.sirschrolli.kingdomsatwar.world.ambience.Surroundings.Kind;
import io.github.sirschrolli.kingdomsatwar.world.ambience.Surroundings.Place;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.phys.Vec3;

/**
 * Wasserfälle, Bäche, Brandung, Lava und Feuer klingen von dort, wo sie sind (seit 2.0). Welche es in der Nähe gibt, weiß
 * {@link io.github.sirschrolli.kingdomsatwar.world.ambience.Surroundings} (draußen) und {@link AirField} (in Höhlen und Häusern); hier bekommt
 * jeder eine Schleife, die lauter wird, wenn man näher kommt, und durch Türen und um Ecken klingt.
 */
final class Places {
    /** So viele zugleich. */
    private static final int MOST = 7;
    private static final List<Source> SOURCES = new ArrayList<>();

    /** Ein Ort mit seiner Schleife. */
    private static final class Source {
        private final Kind kind;
        private Vec3 at;
        private int size;
        private int seen;
        private int next;
        private LoopVoice voice;
        private Hearing.Way way = new Hearing.Way(Vec3.ZERO, 100.0f, 0.0f);

        private Source(Kind kind, Vec3 at, int size, int now) {
            this.kind = kind;
            this.at = at;
            this.size = size;
            this.seen = now;
        }
    }

    private Places() {}

    static void reset() {
        SOURCES.clear();
    }

    /** So weit hört man es. */
    private static float range(Kind kind) {
        return switch (kind) {
            case WATERFALL -> 46.0f;
            case SURF -> 52.0f;
            case STREAM -> 26.0f;
            case POND -> 13.0f;
            case LAVA -> 26.0f;
            case FIRE -> 14.0f;
            case VOID -> 34.0f;
        };
    }

    private static float loudness(Kind kind, int size) {
        return switch (kind) {
            case WATERFALL -> 0.45f + Math.min(0.45f, size * 0.09f);
            case SURF -> 0.8f;
            case STREAM -> 0.14f + Math.min(0.36f, size * 0.03f);
            case POND -> 0.3f;
            case LAVA -> 0.35f + Math.min(0.55f, size * 0.04f);
            case FIRE -> 0.45f + Math.min(0.4f, size * 0.1f);
            // der Sog der Leere: am Rand deutlich, auf der Insel nur ein Hauch
            case VOID -> 0.5f + Math.min(0.35f, size * 0.02f);
        };
    }

    private static String loop(Scene scene, Kind kind, int size) {
        return switch (kind) {
            case WATERFALL -> "waterfall";
            case SURF -> rough(scene) ? "surf_heavy" : "surf_gentle";
            case STREAM -> size > 14 ? "river" : "stream";
            case POND -> "lapping";
            case LAVA -> "lava";
            case FIRE -> "fire";
            case VOID -> "void_pull";
        };
    }

    /** Bricht die See an Felsen (Steinküste, Sturmküste) oder geht gerade ein Gewitter? */
    private static boolean rough(Scene scene) {
        var biome = scene.level().getBiome(scene.player().blockPosition());
        return biome.is(Biomes.STONY_SHORE) || scene.level().isThundering() || biome.unwrapKey().map(key -> {
            String name = key.identifier().getPath();
            return name.contains("storm") || name.contains("isles");
        }).orElse(false);
    }

    static void tick(Scene scene) {
        if (scene.ticks() % 10 == 0) {
            collect(scene);
        }
        Vec3 ear = scene.ear();
        float under = Mth.lerp(scene.water(), 1.0f, 0.25f);
        int searches = 0;
        Iterator<Source> it = SOURCES.iterator();
        while (it.hasNext()) {
            Source source = it.next();
            boolean gone = scene.ticks() - source.seen > 90;
            if (gone && (source.voice == null || source.voice.over())) {
                it.remove();
                continue;
            }
            if (scene.ticks() >= source.next && searches < 2) {
                searches++;
                source.next = scene.ticks() + 9;
                source.way = Hearing.way(scene.level(), ear, source.at);
            }
            float near = Mth.clamp(1.0f - source.way.path() / range(source.kind), 0.0f, 1.0f);
            float volume = gone ? 0.0f : loudness(source.kind, source.size) * near * (0.3f + 0.7f * near) * scene.master() * 1.1f * under;
            if (source.voice != null && source.voice.over()) {
                source.voice = null;
            }
            if (source.voice == null && volume > 0.006f) {
                source.voice = LoopVoice.play(loop(scene, source.kind, source.size), BiomeAmbience.SOURCE, source.way.from(), scene.level().getRandom().nextFloat() * 0.9f);
            }
            if (source.voice != null) {
                source.voice.aim(source.way.from(), volume, source.way.dull());
            }
            if (Trace.ON && scene.ticks() % 10 == 0 && volume > 0.03f) {
                Trace.steady(loop(scene, source.kind, source.size), source.way.from(), volume);
            }
        }
    }

    private static void collect(Scene scene) {
        Map<Kind, Integer> counts = new HashMap<>();
        for (Place place : scene.land().places()) {
            // in Höhlen zählt nur, was dort ist
            if (scene.buried() < 0.5f) {
                add(scene, place.kind(), place.at(), place.size(), counts);
            }
        }
        AirField field = Hearing.field();
        if (field != null) {
            for (BlockPos pos : field.lava()) {
                add(scene, Kind.LAVA, Vec3.atCenterOf(pos), 4, counts);
            }
            for (BlockPos pos : field.falls()) {
                add(scene, Kind.STREAM, Vec3.atCenterOf(pos), 1, counts);
            }
            for (BlockPos pos : field.fires()) {
                add(scene, Kind.FIRE, Vec3.atCenterOf(pos), 2, counts);
            }
        }
    }

    private static void add(Scene scene, Kind kind, Vec3 at, int size, Map<Kind, Integer> counts) {
        double distance = at.distanceTo(scene.ear());
        if (distance > range(kind) || counts.getOrDefault(kind, 0) >= (kind == Kind.SURF ? 3 : 2)) {
            return;
        }
        for (Source source : SOURCES) {
            if (source.kind == kind && source.at.closerThan(at, kind == Kind.VOID ? 18.0 : kind == Kind.SURF || kind == Kind.STREAM ? 11.0 : 7.0)) {
                source.seen = scene.ticks();
                source.size = size;
                // das Ufer läuft mit, wenn man daran entlanggeht (und der Rand der Insel, wenn man springt oder klettert)
                if (distance < source.at.distanceTo(scene.ear()) - 1.0 || kind == Kind.VOID && Math.abs(at.y - source.at.y) > 2.0) {
                    source.at = at;
                }
                counts.merge(kind, 1, Integer::sum);
                return;
            }
        }
        if (SOURCES.size() < MOST) {
            SOURCES.add(new Source(kind, at, size, scene.ticks()));
            counts.merge(kind, 1, Integer::sum);
        }
    }

    /** Was gerade klingt (für die Vorführung). */
    static List<String> sounding() {
        List<String> all = new ArrayList<>();
        for (Source source : SOURCES) {
            if (source.voice != null && source.voice.goal() > 0.01f) {
                all.add(source.voice.name());
            }
        }
        return all;
    }
}
