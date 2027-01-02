package io.github.sirschrolli.kingdomsatwar.entity.boss.iridia;

import io.github.sirschrolli.kingdomsatwar.arena.GiantMeadow;
import io.github.sirschrolli.kingdomsatwar.registry.Iridia;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Was in der Puppe vorgeht: Sie hängt am Faden, ihr Auge folgt dem Angreifer, und aus den Blüten stürzen sich Falter auf ihn. Alle paar Sekunden sammelt sich Licht in der Hülle und
 * stößt alles fort, was zu nah ist. Bricht er die Hülle auf, bevor sie fertig ist, schlüpft ein erschöpfter Falter – lässt er ihr die Zeit, schlüpft er mit aller Kraft.
 */
final class ChrysalisMind {
    /** So lange braucht sie, bis sie von selbst schlüpft. */
    static final int RIPE = 900;
    static final int PULSE_AT = 32;
    private static final double PULSE_RANGE = 10.0;
    private static final int MOST_FLITTERS = 14;
    private static final net.minecraft.world.item.DyeColor[] GLASS = {net.minecraft.world.item.DyeColor.LIGHT_BLUE, net.minecraft.world.item.DyeColor.CYAN, net.minecraft.world.item.DyeColor.ORANGE,
            net.minecraft.world.item.DyeColor.YELLOW, net.minecraft.world.item.DyeColor.MAGENTA};
    /** So hoch über dem Boden hängt sie. */
    private static final double HANGS = 0.7;

    private final IridiaEntity iridia;
    private int age;
    private int wave = 30;
    private int pulse = 130;
    private boolean early;

    ChrysalisMind(IridiaEntity iridia) {
        this.iridia = iridia;
    }

    void tick(ServerLevel level, @Nullable LivingEntity prey) {
        IridiaEntity i = this.iridia;
        IridiaAct act = i.act();
        int t = i.actTicks;
        if (i.lairPos() != null) {
            Vec3 hook = GiantMeadow.hook(i.center());
            i.setPos(hook.x, i.middle().y + HANGS, hook.z);
        }
        if (prey != null && act != IridiaAct.TEAR) {
            float off = Mth.wrapDegrees(IridiaEntity.yawTo(i.position(), prey.position()) - i.getYRot());
            i.face(i.getYRot() + Mth.clamp(off * 0.12f, -3.5f, 3.5f));
        }
        if (act == IridiaAct.TEAR) {
            if (t % 9 == 1) {
                i.voice(Iridia.CRACK.get(), 2.0f + t * 0.03f, 0.9f + t * 0.008f);
            }
            if (t >= IridiaAct.TEAR.ticks) {
                this.hatch(level);
            }
            return;
        }
        this.age++;
        if (this.age % 24 == 0) {                                                        // ihr Herz, immer schneller
            i.voice(Iridia.HEARTBEAT.get(), 1.8f, 0.8f + 0.5f * this.age / RIPE);
        }
        if (act == IridiaAct.PULSE) {
            if (t == 2) {
                i.voice(Iridia.PULSE_WARN.get(), 2.4f, 1.0f);
            }
            if (t == PULSE_AT) {
                this.burst(level);
            }
            if (t >= act.ticks) {
                i.act(IridiaAct.HANG);
            }
        } else if (--this.pulse <= 0) {
            this.pulse = 130 + i.getRandom().nextInt(50);
            i.act(IridiaAct.PULSE);
        }
        if (--this.wave <= 0 && prey != null) {
            this.wave = 62 + i.getRandom().nextInt(24);
            flitters(level, i, 3 + this.age / 260);
        }
        if (this.age >= RIPE) {
            this.tear(false);
        }
    }

    /** Ein paar Falter lösen sich aus den Blüten ringsum (es sind nie zu viele auf einmal). */
    static void flitters(ServerLevel level, IridiaEntity i, int count) {
        int there = level.getEntitiesOfClass(GlassFlitterEntity.class, i.getBoundingBox().inflate(80.0)).size();
        for (int k = 0; k < Math.min(count, MOST_FLITTERS - there); k++) {
            double a = i.getRandom().nextDouble() * Math.PI * 2.0;
            double r = 16.0 + i.getRandom().nextDouble() * 14.0;
            Vec3 at = (i.lairPos() == null ? i.position() : i.middle()).add(Math.cos(a) * r, 9.0 + i.getRandom().nextDouble() * 9.0, Math.sin(a) * r);
            GlassFlitterEntity.release(level, i, at);
        }
    }

    private void burst(ServerLevel level) {
        IridiaEntity i = this.iridia;
        i.voice(Iridia.PULSE.get(), 3.2f, 1.0f);
        i.shake(level, 0.5f, 10, 30.0);
        Vec3 at = i.position().add(0.0, 2.0, 0.0);
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(PULSE_RANGE, 7.0, PULSE_RANGE), IridiaEntity::fair)) {
            double d = victim.position().subtract(at).horizontalDistance();
            if (d < PULSE_RANGE && !(victim instanceof GlassFlitterEntity)) {
                i.strike(level, victim, 7.0f, at, 1.5 - d * 0.06, 0.42);
            }
        }
        level.sendParticles(ParticleTypes.END_ROD, at.x, at.y + 4.0, at.z, 60, 1.6, 4.0, 1.6, 0.35);
    }

    /** Die Hülle ist zu früh aufgebrochen. */
    void broken(ServerLevel level) {
        if (this.iridia.act() != IridiaAct.TEAR) {
            this.tear(true);
        }
    }

    private void tear(boolean early) {
        this.early = early;
        this.iridia.act(IridiaAct.TEAR);
    }

    private void hatch(ServerLevel level) {
        IridiaEntity i = this.iridia;
        i.voice(Iridia.BURST.get(), 4.0f, 1.0f);
        i.shake(level, 1.0f, 18, 60.0);
        Vec3 at = i.position().add(0.0, 9.0, 0.0);
        level.sendParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, 90, 2.0, 4.5, 2.0, 0.25);
        for (net.minecraft.world.item.DyeColor dye : GLASS) {                                       // die bunten Scheiben der Hülle fliegen davon
            level.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, net.minecraft.world.level.block.Blocks.STAINED_GLASS.pick(dye).defaultBlockState()),
                    at.x, at.y, at.z, 60, 2.2, 5.0, 2.2, 0.6);
        }
        i.become(IridiaForm.BUTTERFLY);
        i.setPos(i.getX(), i.getY() + 9.2 - IridiaEntity.FLOATS, i.getZ());
        i.hatched(this.early);
    }
}
