package io.github.sirschrolli.kingdomsatwar.entity.creature.creeper;

import io.github.sirschrolli.kingdomsatwar.entity.combat.Fight;
import io.github.sirschrolli.kingdomsatwar.entity.combat.Motion;
import io.github.sirschrolli.kingdomsatwar.entity.creature.monster.PlantCreeper;
import io.github.sirschrolli.kingdomsatwar.registry.CreeperEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Was ein zerplatzter Kriecher am Boden zurücklässt (seit 2.0): Dornenranken, Stacheln, blankes Eis, Leuchtpilze voller Sporen, ätzender Saft, blubbernder
 * Morast, brennende Quallen, Geröll, Kristallspitzen, Glut oder ein Riss in die Leere – je Art etwas anderes, rund drei Blöcke im Umkreis, zehn Sekunden lang.
 * Kein Block ändert sich dabei; danach ist alles wieder wie vorher. Monstern macht es nichts aus.
 */
public class Aftermath extends Entity {
    /** Umkreis (Blöcke) bei gewöhnlicher Größe. */
    public static final float RADIUS = 3.0f;
    public static final int LIFE = 200;
    /** So lange (Ticks) wächst es, so lange vergeht es (wie die Bewegungen in tools/wesen/felder.py). */
    public static final int GROWS = 16;
    public static final int FADES = 20;

    private static final EntityDataAccessor<Integer> DATA_KIND = SynchedEntityData.defineId(Aftermath.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_SIZE = SynchedEntityData.defineId(Aftermath.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DATA_LIFE = SynchedEntityData.defineId(Aftermath.class, EntityDataSerializers.INT);

    public Aftermath(EntityType<? extends Aftermath> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    /** Nach einer Explosion. */
    public static Aftermath leave(ServerLevel level, Entity source, PlantCreeper.Look look, Vec3 at, float size) {
        return leave(level, look, at, size, LIFE);
    }

    /** Ein Feld dieser Art, hier, so groß (1: drei Blöcke im Umkreis), so lange (Ticks). */
    public static Aftermath leave(ServerLevel level, PlantCreeper.Look look, Vec3 at, float size, int life) {
        Aftermath field = new Aftermath(CreeperEntities.AFTERMATH.get(), level);
        Vec3 ground = floor(level, at);
        field.snapTo(ground.x, ground.y, ground.z, level.getRandom().nextFloat() * 360.0f, 0.0f);
        field.entityData.set(DATA_KIND, look.ordinal());
        field.entityData.set(DATA_SIZE, size);
        field.entityData.set(DATA_LIFE, life);
        level.addFreshEntity(field);
        return field;
    }

    /** Der Boden unter diesem Ort (höchstens fünf Blöcke tiefer). */
    public static Vec3 floor(Level level, Vec3 at) {
        BlockPos.MutableBlockPos pos = BlockPos.containing(at.x, at.y + 0.6, at.z).mutable();
        for (int i = 0; i < 6; i++) {
            BlockPos under = pos.below();
            BlockState below = level.getBlockState(under);
            if (!below.getCollisionShape(level, under).isEmpty()) {
                return new Vec3(at.x, under.getY() + below.getCollisionShape(level, under).max(Direction.Axis.Y), at.z);
            }
            pos.move(Direction.DOWN);
        }
        return at;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_KIND, 0);
        builder.define(DATA_SIZE, 1.0f);
        builder.define(DATA_LIFE, LIFE);
    }

    public PlantCreeper.Look look() {
        PlantCreeper.Look[] all = PlantCreeper.Look.values();
        return all[Mth.clamp(this.entityData.get(DATA_KIND), 0, all.length - 1)];
    }

    public float size() {
        return this.entityData.get(DATA_SIZE);
    }

    public int life() {
        return this.entityData.get(DATA_LIFE);
    }

    @Override
    public void tick() {
        super.tick();
        if (!(this.level() instanceof ServerLevel level)) {
            CreeperEffects.hang(this);
            return;
        }
        int age = this.tickCount;
        if (age >= this.life()) {
            this.discard();
            return;
        }
        if (age < GROWS / 2 || age % 5 != 0 || age > this.life() - FADES / 2) {
            return;
        }
        double reach = RADIUS * this.size();
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, new AABB(this.position(), this.position()).inflate(reach + 0.4, 1.0, reach + 0.4),
                e -> e.isAlive() && !(e instanceof Enemy) && Fight.valid(e) != null)) {
            double dx = victim.getX() - this.getX();
            double dz = victim.getZ() - this.getZ();
            if (dx * dx + dz * dz <= reach * reach && victim.getY() - this.getY() < 0.9) {
                this.touch(level, victim, age);
            }
        }
        if (this.look() == PlantCreeper.Look.SUMPF && this.size() > 0.6f && age % 45 == 0) {
            this.flare(level);
        }
    }

    /** Was es mit jemandem macht, der darin steht (alle fünf Ticks). */
    private void touch(ServerLevel level, LivingEntity victim, int age) {
        Vec3 way = Motion.of(victim);
        boolean moves = way.horizontalDistanceSqr() > 0.0009 && !victim.isSteppingCarefully();
        boolean second = age % 20 == 0;
        switch (this.look()) {
            case WALD -> {
                victim.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 25, 2, false, true));
                if (second) {
                    this.hurt(level, victim, 1.5f);
                }
            }
            case WUESTE -> {
                if (moves && age % 10 == 0) {
                    this.hurt(level, victim, 1.5f);
                }
            }
            case SCHNEE -> {
                if (victim.canFreeze()) {
                    victim.setTicksFrozen(Math.min(victim.getTicksRequiredToFreeze() + 60, victim.getTicksFrozen() + 22));
                }
                victim.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 25, 1, false, true));
                // blankes Eis: Wer läuft, rutscht weiter
                if (victim.onGround() && moves) {
                    victim.push(way.x * 0.9, 0.0, way.z * 0.9);
                    victim.needsSync = true;
                }
            }
            case HOEHLE -> {
                poison(victim);
                victim.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 90, 0, false, true));
            }
            case DSCHUNGEL -> {
                victim.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 60, 0, false, true));
                if (second) {
                    this.hurt(level, victim, 2.0f);
                }
            }
            case SUMPF -> {
                poison(victim);
                victim.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 25, 1, false, true));
            }
            case KUESTE -> {
                victim.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 25, 1, false, true));
                if (age % 15 == 0) {
                    this.hurt(level, victim, 1.5f);
                    level.sendParticles(ParticleTypes.ELECTRIC_SPARK, victim.getX(), victim.getY() + 0.3, victim.getZ(), 6, 0.2, 0.15, 0.2, 0.05);
                }
            }
            case BERG -> victim.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 25, 2, false, true));
            case TIEFE -> {
                if (age % 10 == 0 && (moves || second)) {
                    this.hurt(level, victim, moves ? 2.0f : 1.0f);
                }
            }
            case GLUT -> {
                if (!victim.fireImmune() && !victim.hasEffect(MobEffects.FIRE_RESISTANCE)) {
                    victim.igniteForSeconds(3.0f);
                    if (second) {
                        victim.hurtServer(level, this.damageSources().hotFloor(), 1.0f);
                    }
                }
            }
            case LEERE -> {
                Vec3 in = this.position().subtract(victim.position()).multiply(1.0, 0.0, 1.0);
                if (in.lengthSqr() > 0.2) {
                    Vec3 pull = in.normalize().scale(0.16);
                    victim.push(pull.x, 0.0, pull.z);
                    victim.needsSync = true;
                }
                if (second) {
                    this.hurt(level, victim, 2.0f);
                }
            }
        }
    }

    /** Gift tut nur alle 25 Ticks weh: Erst wenn es fast vorbei ist, kommt neues dazu – sonst käme es nie dazu. */
    private static void poison(LivingEntity victim) {
        MobEffectInstance now = victim.getEffect(MobEffects.POISON);
        if (now == null || !now.isInfiniteDuration() && now.getDuration() < 25) {
            victim.addEffect(new MobEffectInstance(MobEffects.POISON, 60, 0, false, true));
        }
    }

    private void hurt(ServerLevel level, LivingEntity victim, float amount) {
        DamageSource source = switch (this.look()) {
            case WUESTE, WALD -> this.damageSources().cactus();
            default -> this.damageSources().magic();
        };
        victim.hurtServer(level, source, amount);
    }

    /** Aus dem Morast schlägt eine Stichflamme. */
    private void flare(ServerLevel level) {
        double a = this.random.nextDouble() * Mth.TWO_PI;
        double r = Math.sqrt(this.random.nextDouble()) * RADIUS * this.size() * 0.8;
        Vec3 at = this.position().add(Math.cos(a) * r, 0.3, Math.sin(a) * r);
        level.sendParticles(ParticleTypes.FLAME, at.x, at.y + 0.5, at.z, 34, 0.35, 0.6, 0.35, 0.05);
        level.sendParticles(ParticleTypes.LAVA, at.x, at.y, at.z, 5, 0.2, 0.1, 0.2, 0.0);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.FIRECHARGE_USE, SoundSource.HOSTILE, 0.7f, 0.8f);
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(1.3), e -> e.isAlive() && !(e instanceof Enemy) && Fight.valid(e) != null)) {
            victim.igniteForSeconds(3.0f);
            victim.hurtServer(level, this.damageSources().inFire(), 2.0f);
        }
    }

    /** (für Tests) Wem es schadet. */
    public static @Nullable Aftermath near(ServerLevel level, Vec3 at, double reach) {
        return level.getEntitiesOfClass(Aftermath.class, new AABB(at, at).inflate(reach)).stream().findFirst().orElse(null);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {}

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {}
}
