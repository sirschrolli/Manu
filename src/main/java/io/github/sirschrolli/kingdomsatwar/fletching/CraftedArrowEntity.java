package io.github.sirschrolli.kingdomsatwar.fletching;

import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.item.MoonsilverBladeItem;
import io.github.sirschrolli.kingdomsatwar.registry.Fletching;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Ein Pfeil des Pfeilmachers (seit 3.7.5) im Flug – welcher, sagt {@link #kind()}:
 * <ul>
 *   <li><b>Stahl</b> trifft härter (Grundschaden 3 statt 2).</li>
 *   <li><b>Silber</b> trifft Untote, Werwesen und Schattenwesen doppelt so hart (wie die Mondsilberklinge: {@link MoonsilverBladeItem#isBane});
 *   es funkelt im Flug, und getroffene leuchten drei Sekunden lang silbern auf (sie verbergen sich auch im Dunkeln nicht).</li>
 *   <li><b>Widerhaken</b>: Das Ziel blutet ({@link Bleeding}) – gut vier Sekunden lang jede Sekunde ein halbes Herz.</li>
 *   <li><b>Brandsatz</b>: Der Pfeil brennt im Flug (zündet Lagerfeuer, Kerzen und TNT wie ein Flammenpfeil), sein Ziel brennt acht
 *   Sekunden, und beim Aufprall fängt alles bis anderthalb Blöcke daneben Feuer (nicht der Schütze, nie ein Block). Im Boden glimmt er
 *   noch ein wenig; aufgehoben ist er ein gewöhnlicher Pfeil – der Brandsatz ist verbrannt.</li>
 * </ul>
 */
public class CraftedArrowEntity extends AbstractArrow {
    /** Silber gegen Untote, Werwesen und Schattenwesen: so viel mal so hart … */
    public static final double SILVER_BANE = 2.0;
    /** … und so lange (Takte) leuchtet der Getroffene danach. */
    public static final int SILVER_GLOW = 60;
    /** So lange (Takte) blutet, wen Widerhaken treffen: vier halbe Herzen, das erste, wenn der Treffer verklungen ist. */
    public static final int BLEED_TICKS = 95;
    /** So lange (Sekunden) brennt, wen ein Brandpfeil trifft … */
    public static final float FIRE_SECONDS = 8.0f;
    /** … und wer beim Aufprall danebensteht (bis so weit, Blöcke) – so lange. */
    public static final double BURST_RADIUS = 1.5;
    public static final float BURST_SECONDS = 4.0f;
    private static final EntityDataAccessor<Byte> DATA_KIND = SynchedEntityData.defineId(CraftedArrowEntity.class, EntityDataSerializers.BYTE);

    /** Ist der Brandsatz schon aufgeflammt? (nur einmal – beim ersten Aufprall) */
    private boolean burst;
    /** Der Grundschaden (Minecraft verrät ihn nicht – für den Treffer des Silbers gegen die Bösen merkt er ihn sich selbst). */
    private double damage = 2.0;

    public CraftedArrowEntity(EntityType<? extends CraftedArrowEntity> type, Level level) {
        super(type, level);
    }

    public CraftedArrowEntity(Level level, LivingEntity owner, ItemStack pickup, @Nullable ItemStack weapon, ArrowKind kind) {
        super(Fletching.CRAFTED_ARROW.get(), owner, level, pickup, weapon);
        this.setup(kind);
    }

    public CraftedArrowEntity(Level level, double x, double y, double z, ItemStack pickup, @Nullable ItemStack weapon, ArrowKind kind) {
        super(Fletching.CRAFTED_ARROW.get(), x, y, z, level, pickup, weapon);
        this.setup(kind);
    }

    private void setup(ArrowKind kind) {
        this.entityData.set(DATA_KIND, (byte) kind.ordinal());
        this.setBaseDamage(kind.damage());
        if (kind == ArrowKind.FIRE) {
            this.igniteForSeconds(100.0f);
        }
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_KIND, (byte) 0);
    }

    /** Welcher Pfeil das ist. */
    public ArrowKind kind() {
        return ArrowKind.of(this.entityData.get(DATA_KIND));
    }

    @Override
    public void setBaseDamage(double damage) {
        super.setBaseDamage(damage);
        this.damage = damage;
    }

    /** Der Grundschaden (ein gewöhnlicher Pfeil: 2, mit Stahlspitze 3). */
    public double baseDamage() {
        return this.damage;
    }

    /** Steckt er in einem Block? */
    public boolean stuck() {
        return this.isInGround();
    }

    @Override
    protected ItemStack getDefaultPickupItem() {
        return new ItemStack(this.kind().item());
    }

    @Override
    protected ItemStack getPickupItem() {
        // vom Brandpfeil bleibt ein gewöhnlicher Pfeil: der Brandsatz ist verbrannt
        return this.kind() == ArrowKind.FIRE ? new ItemStack(Items.ARROW) : super.getPickupItem();
    }

    @Override
    public void tick() {
        super.tick();
        Level level = this.level();
        if (!level.isClientSide() || this.isInGround()) {
            return;
        }
        Vec3 v = this.getDeltaMovement();
        switch (this.kind()) {
            case SILVER -> {
                if (this.random.nextInt(2) == 0) {
                    level.addParticle(new DustParticleOptions(0xE6EEFF, 0.7f), this.getX() - v.x * 0.5, this.getY() - v.y * 0.5,
                            this.getZ() - v.z * 0.5, 0.0, 0.0, 0.0);
                }
            }
            case FIRE -> {
                if (this.isOnFire()) {
                    level.addParticle(ParticleTypes.FLAME, this.getX() - v.x * 0.3, this.getY() - v.y * 0.3, this.getZ() - v.z * 0.3,
                            0.0, 0.01, 0.0);
                    if (this.random.nextInt(2) == 0) {
                        level.addParticle(ParticleTypes.SMOKE, this.getX() - v.x * 0.6, this.getY() - v.y * 0.6, this.getZ() - v.z * 0.6,
                                0.0, 0.02, 0.0);
                    }
                }
            }
            default -> {
            }
        }
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        Entity target = hit.getEntity();
        boolean bane = this.kind() == ArrowKind.SILVER && MoonsilverBladeItem.isBane(target);
        double base = this.damage;
        boolean burning = this.isOnFire();
        if (bane) {
            this.setBaseDamage(base * SILVER_BANE);
        }
        super.onHitEntity(hit);
        if (bane) {
            this.setBaseDamage(base);
        }
        if (this.kind() == ArrowKind.FIRE && burning && this.level() instanceof ServerLevel level) {
            this.burst(level, hit.getLocation(), target);
        }
    }

    @Override
    protected void doPostHurtEffects(LivingEntity target) {
        super.doPostHurtEffects(target);
        if (!(this.level() instanceof ServerLevel level)) {
            return;
        }
        switch (this.kind()) {
            case SILVER -> {
                if (MoonsilverBladeItem.isBane(target)) {
                    // es leuchtet silbern auf (wie unter der Mondsilberklinge: im Zwielicht verbirgt es sich nicht mehr)
                    target.addEffect(new MobEffectInstance(MobEffects.GLOWING, SILVER_GLOW, 0), this.getEffectSource());
                    level.sendParticles(ParticleTypes.END_ROD, target.getX(), target.getY(0.6), target.getZ(), 18, 0.3, 0.45, 0.3, 0.05);
                    level.sendParticles(new DustParticleOptions(0xE6EEFF, 1.3f), target.getX(), target.getY(0.6), target.getZ(), 10, 0.35, 0.5,
                            0.35, 0.0);
                    level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS,
                            1.2f, 1.5f);
                    if (target.isDeadOrDying() && this.getOwner() instanceof ServerPlayer player) {
                        Achievements.grant(player, "kingdoms/silver_hunt");
                    }
                }
            }
            case BARBED -> Bleeding.inflict(target, BLEED_TICKS, this.getEffectSource());
            case FIRE -> {
                if (this.isOnFire()) {
                    target.igniteForSeconds(FIRE_SECONDS);
                }
            }
            default -> {
            }
        }
    }

    @Override
    protected void onHitBlock(BlockHitResult hit) {
        boolean burning = this.isOnFire();
        super.onHitBlock(hit);
        if (this.kind() == ArrowKind.FIRE && burning && this.level() instanceof ServerLevel level) {
            this.burst(level, hit.getLocation(), null);
            // im Boden glimmt der Brandsatz nur noch ein paar Sekunden
            this.setRemainingFireTicks(Math.min(this.getRemainingFireTicks(), 80));
        }
    }

    /** Der Brandsatz flammt auf: Wer daneben steht, fängt Feuer (nicht der Schütze, nie ein Block). */
    private void burst(ServerLevel level, Vec3 at, @Nullable Entity hit) {
        if (this.burst) {
            return;
        }
        this.burst = true;
        Entity owner = this.getOwner();
        for (LivingEntity near : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(BURST_RADIUS),
                e -> e.isAlive() && e != hit && e != owner && !e.isSpectator())) {
            near.igniteForSeconds(BURST_SECONDS);
        }
        level.sendParticles(ParticleTypes.FLAME, at.x, at.y, at.z, 16, 0.35, 0.25, 0.35, 0.04);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y + 0.2, at.z, 4, 0.2, 0.1, 0.2, 0.02);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.FIRECHARGE_USE, SoundSource.NEUTRAL, 0.6f, 1.3f);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("Kind", this.kind().ordinal());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.entityData.set(DATA_KIND, (byte) input.getIntOr("Kind", 0));
        this.damage = input.getDoubleOr("damage", this.kind().damage());
    }
}
