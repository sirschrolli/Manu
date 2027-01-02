package io.github.sirschrolli.kingdomsatwar.entity.creature.spider;

import io.github.sirschrolli.kingdomsatwar.entity.creature.creeper.Aftermath;
import io.github.sirschrolli.kingdomsatwar.registry.SpiderEntities;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Ein klebriger Fleck Seide am Boden (seit 2.0): Wer hineintritt, kommt kaum voran; kalte Seide friert dazu. Nach ein paar Sekunden zerfällt er. */
public class WebPatch extends Entity {
    private static final EntityDataAccessor<Boolean> DATA_COLD = SynchedEntityData.defineId(WebPatch.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Float> DATA_SIZE = SynchedEntityData.defineId(WebPatch.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DATA_LIFE = SynchedEntityData.defineId(WebPatch.class, EntityDataSerializers.INT);

    public WebPatch(EntityType<? extends WebPatch> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    /** Legt einen Fleck auf den Boden unter {@code at} ({@code size}: Umkreis in Blöcken). */
    public static WebPatch lay(ServerLevel level, Vec3 at, boolean cold, float size, int life) {
        WebPatch patch = new WebPatch(SpiderEntities.WEB_PATCH.get(), level);
        Vec3 ground = Aftermath.floor(level, at);
        patch.snapTo(ground.x, ground.y, ground.z, level.getRandom().nextFloat() * 360.0f, 0.0f);
        patch.entityData.set(DATA_COLD, cold);
        patch.entityData.set(DATA_SIZE, size);
        patch.entityData.set(DATA_LIFE, life);
        level.addFreshEntity(patch);
        return patch;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_COLD, false);
        builder.define(DATA_SIZE, 1.0f);
        builder.define(DATA_LIFE, 140);
    }

    public boolean cold() {
        return this.entityData.get(DATA_COLD);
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
        // (auch auf dem Bildschirm: Der eigene Spieler bremst sich selbst)
        double reach = this.size();
        for (LivingEntity victim : this.level().getEntitiesOfClass(LivingEntity.class, new AABB(this.position(), this.position()).inflate(reach, 0.6, reach),
                e -> e.isAlive() && !(e instanceof SilkWalker) && !(e instanceof net.minecraft.world.entity.player.Player player && (player.getAbilities().flying || player.isSpectator())))) {
            double dx = victim.getX() - this.getX();
            double dz = victim.getZ() - this.getZ();
            if (dx * dx + dz * dz <= reach * reach && victim.getY() - this.getY() < 0.5) {
                victim.makeStuckInBlock(Blocks.COBWEB.defaultBlockState(), new Vec3(0.42, 0.6, 0.42));
                if (this.cold() && this.level() instanceof ServerLevel && victim.canFreeze()) {
                    victim.setTicksFrozen(Math.min(victim.getTicksRequiredToFreeze() + 40, victim.getTicksFrozen() + 4));
                }
            }
        }
        if (this.level() instanceof ServerLevel && this.tickCount >= this.life()) {
            this.discard();
        }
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
