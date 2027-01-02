package io.github.sirschrolli.kingdomsatwar.trade;

import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import io.github.sirschrolli.kingdomsatwar.registry.Trade;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.animal.equine.Llama;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Der Karawanenführer (seit 2.3.1): Er zieht mit zwei Packlamas – Kisten an den Flanken, bunte Decken auf dem Rücken – vom
 * Kartentisch fort in Richtung des Dorfs (und verschwindet in der Ferne), oder er kommt von dort zurück und bringt den Erlös an
 * den Tisch. Er wird nicht gespeichert: Wird sein Chunk entladen, ist er fort – die Fahrt selbst rechnet der Tisch. Er und seine
 * Lamas sind unverwundbar und lassen sich nicht anfassen ({@link TradeEvents}): Sie sind ein Bild der Fahrt, keine Beute.
 */
public class CaravanLeader extends PathfinderMob implements io.github.sirschrolli.kingdomsatwar.entity.villager.Townsfolk {
    private static final EntityDataAccessor<Byte> DATA_VARIANT = SynchedEntityData.defineId(CaravanLeader.class, EntityDataSerializers.BYTE);
    /** So viele Gesichter hat er (die Reisekleider des fahrenden Händlers). */
    public static final int VARIANTS = 3;
    /** Ein Schlagwort an den Lamas der Karawane: Sie gehören zu ihm und verschwinden mit ihm. */
    public static final String PACK_TAG = "kaw_caravan_pack";
    /** So lange (Ticks) ist er höchstens unterwegs, bevor er verschwindet. */
    static final int LIFETIME = 1400;
    /** So nah (Blöcke) muss er dem Ziel kommen. */
    static final double REACH = 2.5;
    /** Schritttempo (wie ein gemächlich wandernder Händler – die Lamas sollen mitkommen). */
    static final double SPEED = 0.4;

    private @Nullable Vec3 goal;
    private @Nullable BlockPos table;
    private boolean delivering;
    private int repath;
    private final List<Llama> pack = new ArrayList<>();

    public CaravanLeader(EntityType<? extends CaravanLeader> type, Level level) {
        super(type, level);
        this.setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 20.0).add(Attributes.MOVEMENT_SPEED, 0.5).add(Attributes.FOLLOW_RANGE, 64.0);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_VARIANT, (byte) 0);
    }

    public int getVariant() {
        return Mth.clamp(this.entityData.get(DATA_VARIANT), 0, VARIANTS - 1);
    }

    @Override
    public String trade() {
        return "drover";
    }

    @Override
    public boolean isFeminine() {
        return this.getVariant() == VARIANTS - 1;
    }

    /** Ist er auf dem Heimweg (mit dem Erlös für einen Tisch)? */
    public boolean delivering() {
        return this.delivering;
    }

    public List<Llama> pack() {
        return List.copyOf(this.pack);
    }

    /** Er wird nie gespeichert: Die Fahrt rechnet der Kartentisch. */
    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    public boolean isInvulnerableTo(ServerLevel level, DamageSource source) {
        return !source.isCreativePlayer();
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public boolean canBeLeashed() {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    // =====================================================================================
    // Aufbruch und Ankunft
    // =====================================================================================

    /**
     * Schickt eine Karawane los: Sie erscheint bei {@code from}, zwei Packlamas am Strick hinter ihr, und zieht nach {@code goal}.
     * {@code table}: Kommt sie heim, bringt sie den Erlös dorthin (sonst {@code null}: sie zieht fort und verschwindet).
     */
    public static @Nullable CaravanLeader spawn(ServerLevel level, Vec3 from, Vec3 goal, @Nullable BlockPos table) {
        CaravanLeader leader = Trade.CARAVAN_LEADER.get().create(level, EntitySpawnReason.EVENT);
        if (leader == null) {
            return null;
        }
        leader.entityData.set(DATA_VARIANT, (byte) level.getRandom().nextInt(VARIANTS));
        Vec3 dir = new Vec3(goal.x - from.x, 0.0, goal.z - from.z);
        dir = dir.lengthSqr() < 1.0e-4 ? new Vec3(0.0, 0.0, 1.0) : dir.normalize();
        float yaw = (float) (Mth.atan2(dir.z, dir.x) * Mth.RAD_TO_DEG) - 90.0f;
        leader.snapTo(from.x, from.y, from.z, yaw, 0.0f);
        leader.setYHeadRot(yaw);
        leader.setYBodyRot(yaw);
        leader.goal = goal;
        leader.table = table;
        leader.delivering = table != null;
        level.addFreshEntity(leader);
        // zwei Packlamas: das erste am Strick hinter ihm, das zweite schräg daneben am Strick des ersten
        Vec3 side = new Vec3(-dir.z, 0.0, dir.x);
        Llama previous = null;
        for (int i = 0; i < 2; i++) {
            Llama llama = ModEntities.LLAMA.get().create(level, EntitySpawnReason.EVENT);
            if (llama == null) {
                continue;
            }
            Vec3 at = from.subtract(dir.scale(1.9)).add(side.scale(i * 1.4));
            double y = ground(level, at.x, at.z, from.y);
            llama.snapTo(at.x, y, at.z, yaw, 0.0f);
            llama.setYHeadRot(yaw);
            llama.setYBodyRot(yaw);
            llama.setComponent(DataComponents.LLAMA_VARIANT, i == 0 ? Llama.Variant.BROWN : Llama.Variant.CREAMY);
            llama.setTamed(true);
            llama.setChest(true);
            llama.setItemSlot(EquipmentSlot.BODY, new ItemStack(Items.CARPET.pick(i == 0 ? DyeColor.RED : DyeColor.YELLOW)));
            llama.setDropChance(EquipmentSlot.BODY, 0.0f);
            llama.setPermanentlyInvulnerable(true);
            llama.addTag(PACK_TAG);
            level.addFreshEntity(llama);
            llama.setLeashedTo(previous == null ? leader : previous, true);
            leader.pack.add(llama);
            previous = llama;
        }
        level.playSound(null, from.x, from.y, from.z, SoundEvents.LLAMA_AMBIENT, SoundSource.NEUTRAL, 0.8f, 1.0f);
        return leader;
    }

    /** Der Boden bei ({@code x}, {@code z}) in der Nähe der Höhe {@code nearY} (sonst die Oberfläche). */
    static double ground(ServerLevel level, double x, double z, double nearY) {
        int bx = Mth.floor(x);
        int bz = Mth.floor(z);
        int near = Mth.floor(nearY);
        for (int dy = 2; dy >= -4; dy--) {
            BlockPos p = new BlockPos(bx, near + dy, bz);
            if (level.getBlockState(p).getCollisionShape(level, p).isEmpty()
                    && level.getBlockState(p.above()).getCollisionShape(level, p.above()).isEmpty()
                    && level.getBlockState(p.below()).isFaceSturdy(level, p.below(), Direction.UP)) {
                return p.getY();
            }
        }
        return level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, bx, bz);
    }

    @Override
    public void tick() {
        super.tick();
        if (!(this.level() instanceof ServerLevel level)) {
            return;
        }
        if (this.goal == null || this.tickCount > LIFETIME) {
            this.leave(level);
            return;
        }
        if (this.position().distanceToSqr(this.goal.x, this.getY(), this.goal.z) < REACH * REACH) {
            this.getNavigation().stop();
            if (this.delivering && this.table != null) {
                // am Tisch: den Erlös abliefern, dann wieder fort – den Weg zurück, den er gekommen ist
                this.delivering = false;
                if (level.getBlockEntity(this.table) instanceof MapTableBlockEntity table) {
                    table.arrive(level);
                }
                Vec3 away = this.position().subtract(Vec3.atCenterOf(this.table));
                away = new Vec3(away.x, 0.0, away.z);
                away = away.lengthSqr() < 1.0e-4 ? new Vec3(1.0, 0.0, 0.0) : away.normalize();
                this.goal = this.position().add(away.scale(32.0));
                this.tickCount = Math.max(this.tickCount, LIFETIME - 700);
                this.repath = 0;
                return;
            }
            this.leave(level);
            return;
        }
        if (--this.repath <= 0 || this.getNavigation().isDone()) {
            this.repath = 40;
            if (!this.getNavigation().moveTo(this.goal.x, this.goal.y, this.goal.z, SPEED)) {
                // kein Weg dorthin: ein Stück in die Richtung
                Vec3 step = new Vec3(this.goal.x - this.getX(), 0.0, this.goal.z - this.getZ()).normalize().scale(8.0);
                this.getNavigation().moveTo(this.getX() + step.x, this.getY(), this.getZ() + step.z, SPEED);
            }
        }
    }

    /** Fort: er und seine Lamas – kam er mit dem Erlös und hat ihn noch nicht abgeliefert, landet der trotzdem am Tisch. */
    void leave(ServerLevel level) {
        if (this.delivering && this.table != null && level.getBlockEntity(this.table) instanceof MapTableBlockEntity table) {
            this.delivering = false;
            table.arrive(level);
        }
        for (Llama llama : this.pack) {
            llama.removeLeash();
            level.sendParticles(ParticleTypes.POOF, llama.getX(), llama.getY(0.5), llama.getZ(), 5, 0.4, 0.5, 0.4, 0.01);
            llama.discard();
        }
        this.pack.clear();
        level.sendParticles(ParticleTypes.POOF, this.getX(), this.getY(0.5), this.getZ(), 5, 0.3, 0.4, 0.3, 0.01);
        this.discard();
    }

    /** Seit 4.0.5 die Männerstimme der Menschen (bis dahin das „Uff“ des Spielers). */
    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.HUMAN_MALE.hurt().get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.HUMAN_MALE.death().get();
    }

    @Override
    public float getVoicePitch() {
        return 0.94f + ((this.getUUID().hashCode() & 0xff) / 255.0f) * 0.12f;
    }

    @Override
    public void remove(Entity.RemovalReason reason) {
        super.remove(reason);
        for (Llama llama : this.pack) {
            // nie einen Strick fallen lassen; beim Entladen bleiben die Lamas liegen (beim Laden verschwinden sie, siehe TradeEvents)
            llama.removeLeash();
            if (!reason.shouldSave() && !llama.isRemoved() && reason != Entity.RemovalReason.UNLOADED_WITH_PLAYER
                    && reason != Entity.RemovalReason.UNLOADED_TO_CHUNK) {
                llama.discard();
            }
        }
    }
}
