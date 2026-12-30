package io.github.sirschrolli.kingdomsatwar.client.ambience;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.sound.Hearing;
import io.github.sirschrolli.kingdomsatwar.client.sound.Trace;
import io.github.sirschrolli.kingdomsatwar.config.ModClientConfig;
import io.github.sirschrolli.kingdomsatwar.world.ambience.AirField;
import io.github.sirschrolli.kingdomsatwar.world.ambience.CaveFlavor;
import io.github.sirschrolli.kingdomsatwar.world.ambience.CaveFlavor.Kind;
import io.github.sirschrolli.kingdomsatwar.world.ambience.CaveFlavor.Sound;
import io.github.sirschrolli.kingdomsatwar.world.ambience.CaveFlavor.Where;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Die Höhlen (seit 2.0): Luft zieht aus dem weitesten Gang heran, Tropfen fallen von echten Decken, um die Ecke krabbelt etwas, Fledermäuse
 * flattern vorüber – und je tiefer man steigt, desto unheimlicher wird es: Klopfen im Fels, Flüstern dicht hinter einem, Schritte auf dem eigenen
 * Weg, in der Ferne stürzen Gänge ein und etwas brüllt. Welche Gegend darüber liegt, hört man mit ({@link CaveFlavor}). In gebauten Kellern
 * bleibt es still, und wer sich nicht gruseln mag, schaltet das Unheimliche ab.
 */
final class CaveAmbience {
    /** Wie viel öfter als angegeben (die Raten sind vorsichtig). */
    private static final float DENSITY = 1.15f;
    /** Wie die Rufe draußen: bei der üblichen Reglerstellung deutlich zu hören. */
    private static final float LOUD = 1.25f;
    private static final Map<String, Integer> LAST = new HashMap<>();
    /** Der eigene Weg: alle paar Schritte eine Stelle, die letzte zuerst. */
    private static final ArrayDeque<Vec3> TRAIL = new ArrayDeque<>();

    private static float cave;
    private static float scare;
    private static int next;
    private static int nextEerie;
    private static @Nullable LoopVoice draft;
    private static @Nullable LoopVoice deep;
    private static @Nullable LoopVoice dread;
    private static @Nullable LoopVoice region;
    private static Vec3 draftFrom = Vec3.ZERO;
    private static float draftPath = 20.0f;
    private static @Nullable Follower follower;

    /** Schritte auf dem eigenen Weg: Jemand folgt – bis man sich umdreht. */
    private static final class Follower {
        private int left;
        private int wait;
        private int behind;

        private Follower(int left, int behind) {
            this.left = left;
            this.behind = behind;
        }
    }

    private CaveAmbience() {}

    static void reset() {
        cave = 0.0f;
        scare = 0.0f;
        draft = null;
        deep = null;
        dread = null;
        region = null;
        follower = null;
        TRAIL.clear();
        LAST.clear();
    }

    /** Wie sehr man gerade in einer Höhle ist (0 bis 1). */
    static float cave() {
        return cave;
    }

    /** Wie unheimlich es gerade ist (0 bis 1). */
    static float scare() {
        return scare;
    }

    static boolean eerie() {
        try {
            return ModClientConfig.CAVE_SCARES.get();
        } catch (IllegalStateException e) {
            return true;
        }
    }

    static void tick(Scene scene) {
        remember(scene);
        AirField field = Hearing.field();
        CaveFlavor flavor = scene.profile() == null ? CaveFlavor.NONE : scene.profile().cave();
        BlockPos at = BlockPos.containing(scene.ear());
        int surface = scene.level().getHeight(Heightmap.Types.MOTION_BLOCKING, at.getX(), at.getZ());
        float goal = 0.0f;
        if (field != null && flavor != CaveFlavor.NONE && scene.water() < 0.5f) {
            // gewachsener Fels ringsum und genug davon über dem Kopf
            float grown = Mth.clamp((field.natural() - 0.45f) / 0.25f, 0.0f, 1.0f);
            float deepEnough = Mth.clamp((surface - (float) scene.ear().y - 4.0f) / 7.0f, 0.0f, 1.0f);
            // ein Loch in der Erde ist noch keine Höhle
            float roomy = Mth.clamp((field.size() - 30.0f) / 60.0f, 0.0f, 1.0f);
            goal = grown * deepEnough * roomy;
        }
        cave += (goal - cave) * 0.04f;
        float fear = CaveFlavor.scare(scene.ear().y, surface, scene.level().getBrightness(LightLayer.BLOCK, at));
        scare += (fear - scare) * 0.03f;
        loops(scene, field, flavor);
        if (cave < 0.25f || field == null) {
            follower = null;
            return;
        }
        walk(scene);
        if (scene.ticks() < next) {
            return;
        }
        RandomSource random = scene.level().getRandom();
        for (Map.Entry<Sound, Float> entry : flavor.rates(scare, field.wet(), eerie()).entrySet()) {
            Sound sound = entry.getKey();
            if (random.nextFloat() >= entry.getValue() / 1200.0f * DENSITY * cave) {
                continue;
            }
            boolean grim = sound.kind() == Kind.EERIE || sound.kind() == Kind.DANGER;
            int pause = sound.where() == Where.CEILING ? 12 : grim ? 900 : 240;
            // mitten im Kampf spukt es nicht: Da soll man hören, was wirklich da ist
            if (grim && (scene.ticks() < nextEerie || BiomeAmbience.fight() > 0.25f) || scene.ticks() - LAST.getOrDefault(sound.sound(), -2000) < pause) {
                continue;
            }
            if (begin(scene, field, sound, random)) {
                LAST.put(sound.sound(), scene.ticks());
                next = scene.ticks() + (sound.where() == Where.CEILING ? 3 : 14) + random.nextInt(12);
                if (grim) {
                    // Stille macht mehr Angst als Lärm: zwischen zwei unheimlichen Lauten liegt immer Zeit – unten weniger
                    nextEerie = scene.ticks() + Math.round(Mth.lerp(scare, 500.0f, 190.0f)) + random.nextInt(240);
                }
                return;
            }
        }
    }

    // =====================================================================================
    // Was ständig da ist
    // =====================================================================================

    private static void loops(Scene scene, @Nullable AirField field, CaveFlavor flavor) {
        if (field != null && scene.ticks() % 20 == 0) {
            // am Ausgang zieht es von dort, sonst aus dem weitesten Gang
            AirField.Route from = field.openings().isEmpty() ? field.farthest(scene.level()) : null;
            if (from != null) {
                draftFrom = from.seen();
                draftPath = from.path();
            } else if (!field.openings().isEmpty()) {
                draftFrom = field.openings().getFirst().seen();
                draftPath = field.openings().getFirst().path();
            }
        }
        float master = scene.master() * cave * LOUD;
        Vec3 ear = scene.ear();
        Vec3 way = draftFrom.subtract(ear);
        Vec3 from = way.lengthSqr() < 1.0 ? ear.add(6.0, 1.0, 0.0) : ear.add(way.normalize().scale(9.0));
        float roomy = field == null ? 0.0f : Mth.clamp(field.size() / 1500.0f, 0.0f, 1.0f);
        float breath = 0.55f + 0.45f * Mth.sin(scene.ticks() / 71.0f) * Mth.sin(scene.ticks() / 173.0f + 1.0f);
        float pull = master * flavor.wind() * (0.28f + 0.42f * roomy) * breath * Mth.clamp(1.2f - draftPath / 60.0f, 0.4f, 1.0f);
        draft = drive(scene, draft, "cave_draft", from, pull, 0.05f);
        deep = drive(scene, deep, "cave_deep", ear.add(0.0, -10.0, 0.0), master * (0.18f + 0.55f * scare) * Math.min(1.4f, 0.6f + 0.4f * flavor.dread()), 0.0f);
        float dark = eerie() ? Mth.clamp((scare - 0.52f) / 0.4f, 0.0f, 1.0f) * Math.min(1.5f, flavor.dread()) : 0.0f;
        // das Grauen kommt von dort, wohin man nicht sieht: aus der Gegenrichtung des Luftzugs, langsam wandernd
        double turn = scene.ticks() / 900.0;
        Vec3 opposite = ear.add(-way.normalize().x * 8.0 + Math.cos(turn) * 4.0, -1.0, -way.normalize().z * 8.0 + Math.sin(turn) * 4.0);
        dread = drive(scene, dread, "cave_dread", opposite, master * dark * 0.5f, 0.1f);
        if (!flavor.loop().isEmpty()) {
            Vec3 drip = ear.add(Math.cos(turn * 0.7) * 6.0, 2.5, Math.sin(turn * 0.7) * 6.0);
            region = drive(scene, region, flavor.loop(), drip, master * flavor.volume(), 0.0f);
        }
    }

    private static @Nullable LoopVoice drive(Scene scene, @Nullable LoopVoice voice, String loop, Vec3 at, float volume, float dull) {
        if (voice != null && (voice.over() || !voice.name().equals(loop))) {
            voice = null;
        }
        if (voice == null && volume > 0.006f) {
            voice = LoopVoice.play(loop, BiomeAmbience.SOURCE, at, scene.level().getRandom().nextFloat() * 0.9f).speed(0.03f);
        }
        if (voice != null) {
            voice.aim(at, volume, dull);
        }
        return voice;
    }

    // =====================================================================================
    // Einzelne Laute
    // =====================================================================================

    static boolean begin(Scene scene, AirField field, Sound sound, RandomSource random) {
        float volume = sound.volume() * scene.master() * LOUD * Mth.lerp(cave, 0.5f, 1.0f);
        Vec3 ear = scene.ear();
        switch (sound.where()) {
            case CEILING -> {
                Vec3 at = field.underCeiling(scene.level(), 3, 16, random);
                return at != null && SpotVoice.play(sound.sound(), at, volume, 1.0f) != null;
            }
            case AIR -> {
                Vec3 at = field.somewhere(scene.level(), 4, 16, false, random);
                return at != null && SpotVoice.play(sound.sound(), at, volume, 1.0f) != null;
            }
            case HIDDEN -> {
                Vec3 at = field.somewhere(scene.level(), 8, 24, true, random);
                if (at == null) {
                    at = field.somewhere(scene.level(), 9, 24, false, random);
                }
                return at != null && SpotVoice.play(sound.sound(), at, volume, 1.0f) != null;
            }
            case FAR -> {
                // hinten im weitesten Gang, noch ein gutes Stück weiter
                Vec3 at = field.somewhere(scene.level(), 14, 32, true, random);
                AirField.Route route = at == null ? field.farthest(scene.level()) : field.route(scene.level(), at);
                if (route == null) {
                    return false;
                }
                Vec3 way = route.seen().subtract(ear).normalize();
                float far = route.path() + 10.0f + random.nextInt(18);
                SpotVoice.playAt(sound.sound(), ear.add(way.scale(far)), volume, 1.0f, Math.min(0.55f, route.dull() + 0.12f));
                if (sound.sound().equals("cave_collapse") || sound.sound().equals("cave_rockfall")) {
                    dust(scene, random, sound.sound().equals("cave_collapse") ? 26 : 9);
                }
                return true;
            }
            case ROCK -> {
                // hinter der Wand: geradewegs hinein, ein paar Blöcke tief
                double angle = random.nextDouble() * Math.PI * 2.0;
                Vec3 at = ear.add(Math.cos(angle) * (6.0 + random.nextInt(6)), random.nextDouble() * 5.0 - 2.0, Math.sin(angle) * (6.0 + random.nextInt(6)));
                return SpotVoice.playAt(sound.sound(), at, volume, 1.0f, 0.35f) != null;
            }
            case BELOW -> {
                SpotVoice.playAt(sound.sound(), ear.add(random.nextDouble() * 12.0 - 6.0, -14.0, random.nextDouble() * 12.0 - 6.0), volume, 1.0f, 0.15f);
                if (sound.sound().equals("cave_rumble")) {
                    dust(scene, random, 18);
                }
                return true;
            }
            case BEHIND -> {
                // dicht hinter der Schulter, mal links, mal rechts
                Vec3 look = scene.player().getViewVector(1.0f);
                Vec3 back = new Vec3(-look.x, 0.0, -look.z).normalize().yRot((random.nextBoolean() ? 1.0f : -1.0f) * (0.35f + random.nextFloat() * 0.6f));
                return SpotVoice.playAt(sound.sound(), ear.add(back.scale(2.2 + random.nextDouble() * 1.4)), volume * 0.85f, 1.0f, 0.0f) != null;
            }
            case TRAIL -> {
                if (follower != null || TRAIL.size() < 7) {
                    return false;
                }
                follower = new Follower(4 + random.nextInt(4), Math.min(TRAIL.size() - 1, 7 + random.nextInt(3)));
                return true;
            }
            case PASS -> {
                AirField.Route route = field.farthest(scene.level());
                if (route == null) {
                    return false;
                }
                // aus dem Gang heran, am Kopf vorbei
                Vec3 way = ear.subtract(route.seen()).multiply(1.0, 0.25, 1.0).normalize();
                Vec3 aside = new Vec3(-way.z, 0.25, way.x).scale(random.nextBoolean() ? 1.3 : -1.3);
                SpotVoice.fly(sound.sound(), false, ear.subtract(way.scale(6.5)).add(aside), way.scale(0.42), volume, 1.0f);
                if (random.nextFloat() < 0.6f) {
                    SpotVoice.fly("bat_squeak", false, ear.subtract(way.scale(6.0)).add(aside), way.scale(0.42), volume * 0.6f, 1.05f);
                }
                return true;
            }
            default -> {
                return false;
            }
        }
    }

    /** Von der Decke rieselt Staub, wenn der Berg sich rührt. */
    private static void dust(Scene scene, RandomSource random, int grains) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int i = 0; i < grains; i++) {
            int x = Mth.floor(scene.ear().x) + random.nextInt(17) - 8;
            int z = Mth.floor(scene.ear().z) + random.nextInt(17) - 8;
            for (int up = 0; up < 9; up++) {
                pos.set(x, Mth.floor(scene.ear().y) + up, z);
                BlockState state = scene.level().getBlockState(pos);
                if (!state.isAir()) {
                    if (up > 0 && state.isSolid()) {
                        scene.level().addParticle(new BlockParticleOption(ParticleTypes.FALLING_DUST, state), x + random.nextDouble(), pos.getY() - 0.05, z + random.nextDouble(),
                                0.0, 0.0, 0.0);
                    }
                    break;
                }
            }
        }
    }

    // =====================================================================================
    // Schritte hinter einem
    // =====================================================================================

    private static void remember(Scene scene) {
        Vec3 at = scene.player().position();
        if (scene.player().onGround() && (TRAIL.isEmpty() || TRAIL.getFirst().distanceToSqr(at) > 0.9)) {
            if (!TRAIL.isEmpty() && TRAIL.getFirst().distanceToSqr(at) > 100.0) {
                TRAIL.clear();
            }
            TRAIL.addFirst(at);
            while (TRAIL.size() > 24) {
                TRAIL.removeLast();
            }
        }
    }

    private static void walk(Scene scene) {
        if (follower == null || --follower.wait > 0) {
            return;
        }
        Vec3 at = null;
        int index = 0;
        Iterator<Vec3> it = TRAIL.iterator();
        while (it.hasNext() && index <= follower.behind) {
            at = it.next();
            index++;
        }
        if (at == null || follower.left <= 0 || index <= follower.behind) {
            follower = null;
            return;
        }
        Vec3 way = at.add(0.0, 1.2, 0.0).subtract(scene.ear());
        // umgedreht? Dann ist da niemand
        if (way.normalize().dot(scene.player().getViewVector(1.0f)) > 0.45 || way.length() > 16.0) {
            follower = null;
            return;
        }
        BlockPos ground = BlockPos.containing(at.x, at.y - 0.2, at.z);
        SoundType floor = scene.level().getBlockState(ground).getSoundType();
        RandomSource random = scene.level().getRandom();
        Hearing.Way heard = Hearing.way(scene.level(), scene.ear(), at.add(0.0, 0.3, 0.0));
        Minecraft.getInstance().getSoundManager().play(new SimpleSoundInstance(floor.getStepSound().location(), BiomeAmbience.SOURCE, 0.42f * scene.master() * floor.getVolume(),
                floor.getPitch() * (0.86f + random.nextFloat() * 0.08f), SoundInstance.createUnseededRandom(), false, 0, SoundInstance.Attenuation.LINEAR,
                heard.from().x, heard.from().y, heard.from().z, false));
        if (BiomeAmbience.DEBUG) {
            KingdomsAtWar.LOGGER.info("[Klang] + Schritt hinter dir, {} Blöcke", Math.round(way.length() * 10.0) / 10.0);
            Trace.sound("step", heard.from(), 0.42f, heard.dull());
        }
        follower.left--;
        // er kommt näher, aber nie ganz heran
        follower.behind = Math.max(3, follower.behind - (follower.left % 2 == 0 ? 1 : 0));
        follower.wait = 6 + random.nextInt(3) + (follower.left == 1 ? 14 : 0);
    }
}
