package io.github.sirschrolli.kingdomsatwar.entity.miniboss;

import io.github.sirschrolli.kingdomsatwar.entity.creature.spider.WebPatch;
import io.github.sirschrolli.kingdomsatwar.entity.creature.spider.Webbed;
import io.github.sirschrolli.kingdomsatwar.entity.creature.spider.Webbing;
import io.github.sirschrolli.kingdomsatwar.magic.fx.SpellFxEntity;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Von der Decke (seit 2.0): Die Spinnenkönigin schießt an ihrem Faden in die Höhe, gleitet im Dunkeln über ihr Ziel und lässt sich darauf fallen. Ein Kreis am Boden
 * zeigt früh genug, wo; wer dort stehen bleibt, wird getroffen und hängt in ihrer Seide. Wo sie aufschlug, klebt der Boden noch eine Weile.
 */
final class SilkDrop extends MiniSpecial {
    /** Ab diesem Tick steigt sie auf … */
    static final int UP = 8;
    /** … ab diesem steht fest, wo sie landet … */
    private static final int MARK = 28;
    /** … und dann fällt sie. */
    static final int DROP = 46;
    private static final double HIGH = 9.0;
    private static final double RADIUS = 3.6;
    private static final float DAMAGE = 12.0f;

    private final Mob boss;
    private final int color;
    private final SoundEvent hiss;
    private Vec3 start = Vec3.ZERO;
    private Vec3 mark = Vec3.ZERO;
    private double top;
    private boolean landed;

    SilkDrop(String id, Mob boss, int color, SoundEvent hiss, int weight) {
        super(id, 64, weight);
        this.boss = boss;
        this.color = color;
        this.hiss = hiss;
    }

    private MiniBossCore core() {
        return ((MiniBoss) this.boss).miniBoss();
    }

    /** Wie weit es bis zur Decke ist (größer als {@code far}: So weit oben ist keine). */
    private double ceiling(double far) {
        Vec3 from = this.boss.position().add(0.0, this.boss.getBbHeight() * 0.9, 0.0);
        HitResult hit = this.boss.level().clip(new ClipContext(from, from.add(0.0, far, 0.0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this.boss));
        return hit.getType() == HitResult.Type.MISS ? far + 1.0 : hit.getLocation().y - from.y;
    }

    /** Wie viel Platz über ihr ist (höchstens {@link #HIGH}). */
    private double room() {
        return Math.min(HIGH, this.ceiling(HIGH));
    }

    /** Nur wo es eine Decke gibt, an der ihr Faden hält. */
    @Override
    public boolean ready(LivingEntity target, double distance) {
        if (distance <= 3.0 || distance >= 18.0 || !this.boss.onGround()) {
            return false;
        }
        double up = this.ceiling(18.0);
        return up > 3.0 && up <= 18.0;
    }

    @Override
    public void start(ServerLevel level, LivingEntity target) {
        this.landed = false;
        this.start = this.boss.position();
        this.mark = this.start;
        this.top = this.start.y + Math.max(1.5, this.room() - 0.4);
        this.core().sound(this.hiss, 2.6f, 0.7f);
    }

    @Override
    public void tick(ServerLevel level, LivingEntity target, int t) {
        Mob mob = this.boss;
        if (t < UP) {
            return;
        }
        if (t == UP) {
            mob.setNoGravity(true);
            this.core().sound(SoundEvents.WOOL_BREAK, 2.0f, 0.6f);
            level.sendParticles(ParticleTypes.ITEM_COBWEB, mob.getX(), mob.getY() + 0.3, mob.getZ(), 40, 1.4, 0.2, 1.4, 0.12);
        }
        if (t < DROP) {
            Vec3 aim = t < MARK ? target.position() : this.mark;
            Vec3 way = aim.subtract(mob.position()).multiply(1.0, 0.0, 1.0);
            double far = way.length();
            // erst hinauf, dann im Dunkeln hinüber
            double glide = t < UP + 8 ? 0.0 : Math.min(far, 0.85);
            Vec3 move = far < 1.0e-3 ? Vec3.ZERO : way.scale(glide / far);
            mob.setDeltaMovement(move.x, Mth.clamp((this.top - mob.getY()) * 0.3, -0.3, 0.85), move.z);
            mob.needsSync = true;
            mob.resetFallDistance();
            if (t == MARK) {
                this.mark = RealmArts.floor(level, target.position().add(0.0, 1.0, 0.0));
                if (this.mark == null) {
                    this.mark = target.position();
                }
                SpellFxEntity.create(level, SpellFxEntity.Kind.CIRCLE, this.mark.add(0.0, 0.04, 0.0), null, this.color, DROP - MARK + 6, (float) RADIUS).spawn();
            }
            if (t > MARK && t % 3 == 0) {
                // von oben rieselt Seide
                level.sendParticles(ParticleTypes.ITEM_COBWEB, this.mark.x, this.mark.y + 2.6, this.mark.z, 4, 0.8, 0.8, 0.8, 0.0);
            }
            return;
        }
        if (t == DROP) {
            mob.setNoGravity(false);
            this.core().sound(this.hiss, 2.6f, 1.1f);
        }
        if (this.landed) {
            return;
        }
        mob.setDeltaMovement(0.0, -1.6, 0.0);
        mob.needsSync = true;
        mob.resetFallDistance();
        if (t > DROP && (mob.onGround() || t >= DROP + 12)) {
            this.landed = true;
            this.land(level);
        }
    }

    private void land(ServerLevel level) {
        Mob mob = this.boss;
        Vec3 c = mob.position();
        BlockState ground = level.getBlockState(mob.getBlockPosBelowThatAffectsMyMovement());
        if (!ground.isAir()) {
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), c.x, c.y + 0.1, c.z, 70, 1.9, 0.1, 1.9, 0.25);
        }
        level.sendParticles(ParticleTypes.ITEM_COBWEB, c.x, c.y + 0.4, c.z, 50, 1.8, 0.3, 1.8, 0.15);
        SpellFxEntity.create(level, SpellFxEntity.Kind.SHOCKWAVE, c.add(0.0, 0.05, 0.0), null, this.color, 12, 0.9f).param(0.3f).spawn();
        this.core().sound(SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.6f, 0.7f);
        WebPatch.lay(level, c, false, 2.6f, 140);
        for (LivingEntity victim : this.core().foesAround(c, RADIUS, 1.5, 3.0)) {
            if (this.core().hurt(level, victim, DAMAGE)) {
                MiniBossCore.knock(victim, c, 0.7, 0.35);
                Webbing.wrap(victim, Webbed.Kind.NET, 45, mob);
            }
        }
    }

    @Override
    public void stop(ServerLevel level) {
        this.boss.setNoGravity(false);
        this.boss.resetFallDistance();
        if (!level.noCollision(this.boss)) {
            this.boss.teleportTo(this.start.x, this.start.y, this.start.z);
        }
    }

    @Override
    public int recharge(RandomSource random) {
        return 220 + random.nextInt(80);
    }
}
