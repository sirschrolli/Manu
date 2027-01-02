package io.github.sirschrolli.kingdomsatwar.client.ambience;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.sound.Hearing;
import io.github.sirschrolli.kingdomsatwar.client.sound.SpatialSound;
import io.github.sirschrolli.kingdomsatwar.client.sound.Trace;
import io.github.sirschrolli.kingdomsatwar.client.sound.Heard;
import io.github.sirschrolli.kingdomsatwar.registry.AmbientSounds;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Ein Einzelklang der Umgebung (seit 2.0): ein Ruf, ein Tropfen, ein Knacken. Er kommt auf dem Weg an, den der Schall nimmt ({@link Hearing}),
 * wiederholt keine der zuletzt gehörten Aufnahmen, solange es andere gibt, und kann sich bewegen (dann verschiebt sich die Tonhöhe, wie bei
 * allem, was vorüberfliegt).
 */
final class SpotVoice extends AbstractTickableSoundInstance implements Heard {
    /** Die zuletzt gespielten Aufnahmen je Klang. */
    private static final Map<Identifier, ArrayDeque<Identifier>> RECENT = new HashMap<>();

    private final float dull;
    private final float tone;
    /** Was beginnt, während man taucht, gehört zur Welt unter Wasser. */
    private final boolean sunk = SpatialSound.diving();
    private @Nullable Vec3 speed;
    private float fade = 1.0f;
    private boolean leaving;

    private SpotVoice(String spot, boolean loop, SoundSource source, Vec3 at, float volume, float pitch, float dull) {
        super(loop ? AmbientSounds.loop(spot) : AmbientSounds.spot(spot), source, SoundInstance.createUnseededRandom());
        this.looping = loop;
        this.delay = 0;
        this.volume = Mth.clamp(volume, 0.0f, 1.0f);
        this.pitch = pitch;
        this.tone = pitch;
        this.dull = dull;
        this.relative = false;
        this.attenuation = SoundInstance.Attenuation.LINEAR;
        this.x = at.x;
        this.y = at.y;
        this.z = at.z;
    }

    /** Spielt einen Laut an dieser Stelle der Welt; er kommt durch Türen und um Ecken. */
    static @Nullable SpotVoice play(String spot, Vec3 at, float volume, float pitch) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || volume <= 0.004f) {
            return null;
        }
        Hearing.Way way = Hearing.way(minecraft.level, Hearing.ear(minecraft), at);
        return start(new SpotVoice(spot, false, BiomeAmbience.SOURCE, way.from(), volume, pitch * wobble(minecraft.level.getRandom()), way.dull()));
    }

    /** Spielt einen Laut genau in dieser Tonhöhe (die Blumen des Feenreichs sind gestimmt). */
    static @Nullable SpotVoice exactly(String spot, Vec3 at, float volume, float pitch) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || volume <= 0.004f) {
            return null;
        }
        return start(new SpotVoice(spot, false, BiomeAmbience.SOURCE, at, volume, pitch, 0.0f));
    }

    /** Spielt einen Laut genau hier, so dumpf (wer den Weg schon kennt oder mitten im Fels klopft). */
    static @Nullable SpotVoice playAt(String spot, Vec3 at, float volume, float pitch, float dull) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || volume <= 0.004f) {
            return null;
        }
        return start(new SpotVoice(spot, false, BiomeAmbience.SOURCE, at, volume, pitch * wobble(minecraft.level.getRandom()), dull));
    }

    /** Etwas zieht vorbei: ab hier, mit dieser Geschwindigkeit (Blöcke je Tick); {@code loop}: eine Schleife (Bienen, Fliegen). */
    static @Nullable SpotVoice fly(String sound, boolean loop, Vec3 at, Vec3 speed, float volume, float pitch) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || volume <= 0.004f) {
            return null;
        }
        SpotVoice voice = new SpotVoice(sound, loop, BiomeAmbience.SOURCE, at, volume, pitch * wobble(minecraft.level.getRandom()), 0.0f);
        voice.speed = speed;
        voice.fade = loop ? 0.0f : 1.0f;
        voice.shift(Hearing.ear(minecraft));
        return start(voice);
    }

    private static SpotVoice start(SpotVoice voice) {
        Minecraft minecraft = Minecraft.getInstance();
        minecraft.getSoundManager().play(voice);
        if (BiomeAmbience.DEBUG) {
            Vec3 way = voice.at().subtract(Hearing.ear(minecraft));
            KingdomsAtWar.LOGGER.info("[Klang] + {} {} Blöcke, {} hoch, laut {}, dumpf {}", voice.identifier.getPath().replace("ambient.", ""), Math.round(way.length()), Math.round(way.y),
                    Math.round(voice.volume * 100.0f) / 100.0f, Math.round(voice.dull * 100.0f) / 100.0f);
            Trace.sound(voice.identifier.getPath().replace("ambient.", ""), voice.at(), voice.volume, voice.dull);
        }
        return voice;
    }

    private static float wobble(RandomSource random) {
        return 0.96f + random.nextFloat() * 0.08f;
    }

    @Override
    public @Nullable WeighedSoundEvents getOrResolve(SoundManager manager) {
        WeighedSoundEvents events = super.getOrResolve(manager);
        if (events == null || this.sound == null || this.looping) {
            return events;
        }
        ArrayDeque<Identifier> recent = RECENT.computeIfAbsent(this.identifier, k -> new ArrayDeque<>());
        for (int i = 0; i < 8 && recent.contains(this.sound.getLocation()); i++) {
            this.sound = events.getSound(this.random);
        }
        recent.remove(this.sound.getLocation());
        recent.addLast(this.sound.getLocation());
        // bei sechs Aufnahmen kehrt frühestens nach vier anderen dieselbe wieder
        while (recent.size() > Math.max(1, events.getWeight() * 2 / 3)) {
            recent.removeFirst();
        }
        return events;
    }

    @Override
    public void tick() {
        if (this.speed == null) {
            return;
        }
        this.x += this.speed.x;
        this.y += this.speed.y;
        this.z += this.speed.z;
        this.shift(Hearing.ear(Minecraft.getInstance()));
        if (Trace.ON) {
            Trace.flies(System.identityHashCode(this), this.identifier.getPath().replace("ambient.", ""), this.at());
        }
        if (this.looping && !this.leaving) {
            this.fade = Math.min(1.0f, this.fade + 0.08f);
        }
    }

    /** Doppler: Was näher kommt, klingt höher, was sich entfernt, tiefer (etwas deutlicher als in Wirklichkeit). */
    private void shift(Vec3 ear) {
        if (this.speed == null) {
            return;
        }
        Vec3 way = new Vec3(this.x, this.y, this.z).subtract(ear);
        double away = way.normalize().dot(this.speed) * 20.0;
        this.pitch = this.tone * (float) Mth.clamp(1.0 - away * 3.0 / 343.0, 0.8, 1.25);
    }

    @Override
    public float getVolume() {
        return super.getVolume() * this.fade;
    }

    @Override
    public boolean canStartSilent() {
        return true;
    }

    /** Neue Richtung; {@code near}: gegen Ende blendet sie aus. */
    void steer(Vec3 next, float near) {
        this.speed = next;
        this.leaving |= near < 1.0f;
        this.fade = Math.min(this.fade, Math.max(0.0f, near));
    }

    /** Hier ist Schluss (die Biene ist weg). */
    void finish() {
        this.stop();
    }

    Vec3 at() {
        return new Vec3(this.x, this.y, this.z);
    }

    @Override
    public float dull() {
        return this.dull;
    }

    @Override
    public boolean sunk() {
        return this.sunk;
    }
}
