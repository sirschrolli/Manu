package io.github.sirschrolli.kingdomsatwar.client.ambience;

import io.github.sirschrolli.kingdomsatwar.client.sound.Heard;
import io.github.sirschrolli.kingdomsatwar.client.sound.SpatialSound;
import io.github.sirschrolli.kingdomsatwar.registry.AmbientSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.phys.Vec3;

/**
 * Eine Schleife mit einem Ort in der Welt (seit 2.0): Wind von Westen, der Bach dort drüben, Regen auf dem Dach. Wohin, wie laut und wie dumpf
 * sagt ihr jeden Tick jemand mit {@link #aim}; sie folgt weich und verstummt von selbst, wenn sie niemand mehr braucht.
 */
final class LoopVoice extends AbstractTickableSoundInstance implements Heard {
    private final String name;
    private final float start;
    private final long born = Util.getMillis();
    /** Was beginnt, während man taucht, gehört zur Welt unter Wasser. */
    private final boolean sunk = SpatialSound.diving();
    private float speed = 0.06f;
    private Vec3 at;
    private Vec3 aim;
    private float goal;
    private float dull;
    private float dullGoal;
    private float echo = 1.0f;
    private int silent;
    private int forgotten;

    LoopVoice(String loop, SoundSource source, Vec3 at, float start) {
        super(AmbientSounds.loop(loop), source, SoundInstance.createUnseededRandom());
        this.name = loop;
        this.start = start;
        this.looping = true;
        this.delay = 0;
        this.volume = 0.0f;
        this.relative = false;
        this.attenuation = SoundInstance.Attenuation.NONE;
        this.at = at;
        this.aim = at;
        this.x = at.x;
        this.y = at.y;
        this.z = at.z;
    }

    static LoopVoice play(String loop, SoundSource source, Vec3 at, float start) {
        LoopVoice voice = new LoopVoice(loop, source, at, start);
        Minecraft.getInstance().getSoundManager().play(voice);
        return voice;
    }

    String name() {
        return this.name;
    }

    /** Dorthin, so laut (0 bis 1), so dumpf (0 bis 1). */
    void aim(Vec3 to, float volume, float muffled) {
        this.aim = to;
        this.goal = Mth.clamp(volume, 0.0f, 1.0f);
        this.dullGoal = Mth.clamp(muffled, 0.0f, 1.0f);
        this.forgotten = 0;
    }

    /** Wie rasch sie folgt (Anteil je Tick). */
    LoopVoice speed(float next) {
        this.speed = next;
        return this;
    }

    LoopVoice echo(float share) {
        this.echo = share;
        return this;
    }

    float goal() {
        return this.goal;
    }

    @Override
    public boolean canStartSilent() {
        return true;
    }

    @Override
    public float dull() {
        return this.dull;
    }

    @Override
    public float echo() {
        return this.echo;
    }

    @Override
    public boolean sunk() {
        return this.sunk;
    }

    @Override
    public float start() {
        return this.start;
    }

    @Override
    public void tick() {
        // wird sie nicht mehr gerufen (andere Welt, abgeschaltet), blendet sie aus
        if (++this.forgotten > 4) {
            this.goal = 0.0f;
        }
        float change = this.goal - this.volume;
        float step = Math.max(Math.abs(change) * this.speed, 0.0025f);
        this.volume = Math.abs(change) <= step ? this.goal : this.volume + Math.signum(change) * step;
        this.dull += (this.dullGoal - this.dull) * 0.12f;
        // weite Sprünge (Teleport) sofort, sonst weich
        double apart = this.at.distanceToSqr(this.aim);
        this.at = apart > 4000.0 ? this.aim : this.at.lerp(this.aim, 0.14);
        this.x = this.at.x;
        this.y = this.at.y;
        this.z = this.at.z;
        if (this.goal <= 0.0f && this.volume <= 0.002f) {
            if (++this.silent > 30) {
                this.stop();
            }
        } else {
            this.silent = 0;
        }
    }

    /** Verstummt – oder vom Spiel beendet (Klanggerät gewechselt, Ressourcen neu geladen)? */
    boolean over() {
        return this.isStopped() || Util.getMillis() - this.born > 3000L && !Minecraft.getInstance().getSoundManager().isActive(this);
    }
}
