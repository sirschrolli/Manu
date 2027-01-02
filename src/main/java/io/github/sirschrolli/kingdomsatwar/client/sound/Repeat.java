package io.github.sirschrolli.kingdomsatwar.client.sound;

import net.minecraft.client.resources.sounds.AbstractSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Dasselbe Geräusch noch einmal, später und von woanders (seit 2.0): als Echo von einer Felswand – oder ein Donner, der erst ankommen muss. */
final class Repeat extends AbstractSoundInstance implements Heard {
    private final SoundInstance original;
    private final float gain;
    private final float dull;
    private final boolean titled;
    private boolean sunk;
    private float loud = 1.0f;
    private float tone = 1.0f;

    /** @param titled mit Untertitel (ein Echo hat keinen: Man hat das Geräusch ja schon gelesen) */
    Repeat(SoundInstance original, Vec3 at, float gain, float dull, boolean titled) {
        super(original.getIdentifier(), original.getSource(), SoundInstance.createUnseededRandom());
        this.original = original;
        this.gain = gain;
        this.dull = dull;
        this.titled = titled;
        this.attenuation = SoundInstance.Attenuation.NONE;
        this.x = at.x;
        this.y = at.y;
        this.z = at.z;
    }

    /** Es klingt unter Wasser (Blasen, Knarren); der Donner über einem nicht. */
    Repeat sunk(boolean below) {
        this.sunk = below;
        return this;
    }

    @Override
    public @Nullable WeighedSoundEvents getOrResolve(SoundManager manager) {
        // dieselbe Aufnahme wie das Original
        WeighedSoundEvents events = this.original.getSound() == null ? this.original.getOrResolve(manager) : this.original.getSoundEvent();
        this.sound = this.original.getSound();
        if (events == null || this.sound == null) {
            return events;
        }
        this.loud = Math.min(1.0f, this.original.getVolume());
        this.tone = this.original.getPitch();
        if (this.titled) {
            this.soundEvent = events;
        } else {
            this.soundEvent = new WeighedSoundEvents(this.identifier, null);
            this.soundEvent.addSound(this.sound);
        }
        return this.soundEvent;
    }

    @Override
    public float getVolume() {
        return this.loud * this.gain;
    }

    @Override
    public float getPitch() {
        return this.tone;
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
