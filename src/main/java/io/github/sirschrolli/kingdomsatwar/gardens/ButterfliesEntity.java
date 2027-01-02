package io.github.sirschrolli.kingdomsatwar.gardens;

import io.github.sirschrolli.kingdomsatwar.architect.WonderSite;
import io.github.sirschrolli.kingdomsatwar.registry.HangingGardens;
import io.github.sirschrolli.kingdomsatwar.registry.ModParticles;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Was in den Hängenden Gärten fliegt (seit 2.0): bei Tag Falter, bei Nacht Glühwürmchen – je mehr Beete blühen, desto mehr. Ein einziges Wesen; gezeichnet wird der ganze Schwarm in
 * {@code client/renderer/gardens/ButterfliesRenderer}. Auf dem Bildschirm wehen von hier auch die Blütenblätter und der Dunst der Wasserfälle herüber.
 */
public class ButterfliesEntity extends Entity {
    private static final EntityDataAccessor<Byte> DATA_TURN = SynchedEntityData.defineId(ButterfliesEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Integer> DATA_BLOOMS = SynchedEntityData.defineId(ButterfliesEntity.class, EntityDataSerializers.INT);

    /** Auf dem Bildschirm: wie hell es über jedem Beet ist (reihum nachgesehen), zuletzt über der Hecke vorn. */
    private final int[] lights = new int[21];
    private int lit;
    private boolean seen;

    public ButterfliesEntity(EntityType<? extends ButterfliesEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_TURN, (byte) 0);
        builder.define(DATA_BLOOMS, 0);
    }

    static ButterfliesEntity gather(ServerLevel level, BlockPos middle, Rotation rotation) {
        ButterfliesEntity flock = new ButterfliesEntity(HangingGardens.BUTTERFLIES.get(), level);
        flock.snapTo(middle.getX() + 0.5, middle.getY(), middle.getZ() + 0.5, 0.0f, 0.0f);
        flock.entityData.set(DATA_TURN, (byte) WonderSite.quarters(rotation));
        level.addFreshEntity(flock);
        return flock;
    }

    /** Welche der zwanzig Blumen blühen (als Bits). */
    void bloom(int mask) {
        if (this.blooms() != mask) {
            this.entityData.set(DATA_BLOOMS, mask);
        }
    }

    public int blooms() {
        return this.entityData.get(DATA_BLOOMS);
    }

    public Rotation rotation() {
        return Rotation.values()[this.entityData.get(DATA_TURN) & 3];
    }

    // =====================================================================================
    // Auf dem Bildschirm
    // =====================================================================================

    /** Eine Stelle der Zeichnung, vom Schwarm aus. */
    public Vec3 off(Vec3 local) {
        return WonderSite.turn(this.rotation(), local.x, local.z).add(0.0, local.y, 0.0);
    }

    /** Wie sehr es Nacht ist (0 bis 1): Am Abend verschwinden die Falter, und die Glühwürmchen kommen. */
    public float night() {
        float time = Math.floorMod(this.level().getOverworldClockTime(), 24_000L);
        return Mth.clamp((time - 12_300.0f) / 900.0f, 0.0f, 1.0f) - Mth.clamp((time - 22_900.0f) / 700.0f, 0.0f, 1.0f);
    }

    public int light(int bed) {
        return this.lights[Mth.clamp(bed, 0, 20)];
    }

    private void look(int number) {
        Vec3 at = this.off(number < 20 ? GardenPlan.beds().get(number).middle() : GardenPlan.hedge(0.3));
        this.lights[number] = LightCoordsUtil.getLightCoords(this.level(), BlockPos.containing(this.position().add(at).add(0.0, 1.1, 0.0)));
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.level().isClientSide()) {
            return;
        }
        if (!this.seen) {
            this.seen = true;
            for (int i = 0; i < 21; i++) {
                this.look(i);
            }
        }
        this.lit = (this.lit + 1) % 21;
        this.look(this.lit);
        Player player = this.level().getNearestPlayer(this, 72.0);
        if (player == null) {
            return;
        }
        this.petals(player);
        this.mist(player);
    }

    /** Aus den Beeten weht hin und wieder ein Blütenblatt herüber. */
    private void petals(Player player) {
        int mask = this.blooms();
        if (mask == 0 || this.random.nextInt(3) != 0) {
            return;
        }
        int number = this.random.nextInt(20);
        if ((mask & 1 << number) == 0) {
            return;
        }
        GardenPlan.Bed bed = GardenPlan.beds().get(number);
        Bloom bloom = Bloom.ALL.get(number);
        Vec3 at = this.position().add(this.off(bed.middle().add((this.random.nextDouble() - 0.5) * bed.wide(), bloom.tall() ? 1.7 : 0.8, (this.random.nextDouble() - 0.5) * bed.deep())));
        if (player.distanceToSqr(at) < 34.0 * 34.0) {
            this.level().addParticle(ColorParticleOption.create(ParticleTypes.TINTED_LEAVES, 0xFF000000 | bloom.color), at.x, at.y, at.z, 0.0, 0.0, 0.0);
        }
    }

    /** Wo das Wasser aufschlägt, steht ein feiner Dunst. */
    private void mist(Player player) {
        List<Vec3> falls = GardenPlan.falls();
        for (int i = 0; i < falls.size(); i++) {
            Vec3 at = this.position().add(this.off(falls.get(i)));
            double far = player.distanceToSqr(at);
            if (far > 40.0 * 40.0 || this.random.nextInt(far < 18.0 * 18.0 ? 2 : 5) != 0) {
                continue;
            }
            Vec3 along = this.off(new Vec3((this.random.nextDouble() - 0.5) * 2.0, 0.0, -0.15 - this.random.nextDouble() * 0.6));
            this.level().addParticle(ParticleTypes.SPLASH, at.x + along.x, at.y + 0.1, at.z + along.z, along.x * 0.1, 0.1, along.z * 0.1);
            if (this.random.nextInt(4) == 0) {
                this.level().addParticle(ModParticles.SEA_MIST.get(), at.x + along.x, at.y + 0.15 + this.random.nextDouble() * 0.3, at.z + along.z, along.x * 0.02, 0.012, along.z * 0.02);
            }
        }
    }

    public AABB stands() {
        return new AABB(this.position(), this.position()).inflate(28.0, 0.0, 30.0).expandTowards(0.0, 24.0, 0.0);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 96.0 * 96.0;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        return false;
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean isAttackable() {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {}

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {}
}
