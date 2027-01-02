package io.github.sirschrolli.kingdomsatwar.embassy;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * Die Prunktruhe, in der Geschenke von Reich zu Reich getragen werden (seit 2.0): Zwei Träger bringen sie an Stangen ({@link Convoy}), dann steht sie da, der Deckel geht auf, und darüber
 * schwebt, was man bekommt. Nicht gespeichert: Wer sie hingestellt hat, räumt sie auch weg ({@link Embassies}, {@link Gifts}). Die lange Seite liegt in der Richtung, in die sie schaut.
 */
public class GiftChestEntity extends Entity {
    /** Hat sie ihre beiden Tragstangen? */
    private static final EntityDataAccessor<Boolean> DATA_POLES = SynchedEntityData.defineId(GiftChestEntity.class, EntityDataSerializers.BOOLEAN);
    /** Seit wann der Deckel offen ist (Spielzeit der Welt; −1: zu), und seit wann er wieder zu ist. */
    private static final EntityDataAccessor<Long> DATA_OPEN = SynchedEntityData.defineId(GiftChestEntity.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Long> DATA_SHUT = SynchedEntityData.defineId(GiftChestEntity.class, EntityDataSerializers.LONG);
    /** Was über ihr schwebt (leer: nichts). */
    private static final EntityDataAccessor<ItemStack> DATA_GIFT = SynchedEntityData.defineId(GiftChestEntity.class, EntityDataSerializers.ITEM_STACK);
    /** Keine Truhe, sondern die Kiste von {@link Smugglers Schmugglern}: Sie hat keinen Deckel, und niemand verschenkt daraus etwas. */
    private static final EntityDataAccessor<Boolean> DATA_CRATE = SynchedEntityData.defineId(GiftChestEntity.class, EntityDataSerializers.BOOLEAN);
    /** So viel größer als ihr Modell steht sie in der Welt; so hoch über ihrem Boden laufen die Stangen (tools/kueche/gaben.py), und so hoch hält ein Träger die Fäuste (Bewegung „trage“). */
    public static final float SCALE = 1.05f;
    public static final double POLES = 8.0 / 16.0 * SCALE;
    public static final double HANDS = 0.75;
    /** So lange geht der Deckel auf und zu. */
    public static final float LID = 16.0f;

    public GiftChestEntity(EntityType<? extends GiftChestEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_POLES, false);
        builder.define(DATA_OPEN, -1L);
        builder.define(DATA_SHUT, -1L);
        builder.define(DATA_GIFT, ItemStack.EMPTY);
        builder.define(DATA_CRATE, false);
    }

    public boolean crate() {
        return this.entityData.get(DATA_CRATE);
    }

    void crate(boolean crate) {
        this.entityData.set(DATA_CRATE, crate);
    }

    public boolean poles() {
        return this.entityData.get(DATA_POLES);
    }

    void poles(boolean poles) {
        this.entityData.set(DATA_POLES, poles);
    }

    public ItemStack gift() {
        return this.entityData.get(DATA_GIFT);
    }

    void show(ItemStack gift) {
        this.entityData.set(DATA_GIFT, gift.copy());
    }

    public boolean open() {
        return this.entityData.get(DATA_OPEN) >= 0L;
    }

    /** Der Deckel geht auf: Es klirrt und glänzt. */
    void open(ServerLevel level) {
        this.entityData.set(DATA_OPEN, level.getGameTime());
        level.playSound(null, this.blockPosition(), SoundEvents.CHEST_OPEN, SoundSource.NEUTRAL, 0.8f, 0.85f);
        level.playSound(null, this.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.NEUTRAL, 1.0f, 1.25f);
    }

    void shut(ServerLevel level) {
        if (this.open()) {
            this.entityData.set(DATA_OPEN, -1L);
            this.entityData.set(DATA_SHUT, level.getGameTime());
            this.entityData.set(DATA_GIFT, ItemStack.EMPTY);
            level.playSound(null, this.blockPosition(), SoundEvents.CHEST_CLOSE, SoundSource.NEUTRAL, 0.8f, 0.8f);
        }
    }

    /** Wie weit der Deckel offen ist (0 bis 1; beim Aufgehen federt er ein wenig nach). */
    public float lid(float partialTicks) {
        double now = this.level().getGameTime() + (double) partialTicks;
        long open = this.entityData.get(DATA_OPEN);
        if (open >= 0L) {
            float t = (float) Math.max(0.0, now - open) / LID;
            return t < 1.0f ? t * t * (3.0f - 2.0f * t) * 1.04f : 1.0f + 0.04f * Mth.cos((t - 1.0f) * 9.0f) * (float) Math.exp(-(t - 1.0f) * 3.0f);
        }
        long shut = this.entityData.get(DATA_SHUT);
        float t = shut < 0L ? 1.0f : Math.min(1.0f, (float) Math.max(0.0, now - shut) / (LID * 0.7f));
        return 1.0f - t * t;
    }

    /** Wie lange der Deckel schon offen ist (Ticks; 0: zu). */
    public float openFor(float partialTicks) {
        long open = this.entityData.get(DATA_OPEN);
        return open < 0L ? 0.0f : (float) Math.max(0.0, this.level().getGameTime() - open + (double) partialTicks);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level() instanceof ServerLevel) {
            if (this.tickCount % 40 == 23 && !Embassies.knows(this) && !Gifts.knows(this) && !Smugglers.knows(this)) {
                this.discard();
            }
        } else if (this.open() && this.random.nextInt(3) == 0) {
            Vec3 along = Vec3.directionFromRotation(0.0f, this.getYRot());
            Vec3 at = this.position().add(along.scale((this.random.nextDouble() - 0.5) * 1.1)).add((this.random.nextDouble() - 0.5) * 0.5, 0.75 + this.random.nextDouble() * 0.5, (this.random.nextDouble() - 0.5) * 0.5);
            this.level().addParticle(new DustParticleOptions(this.random.nextInt(3) == 0 ? 0xFFF3C4 : 0xFFC94A, 0.55f + this.random.nextFloat() * 0.35f), at.x, at.y, at.z, 0.0, 0.12, 0.0);
        }
    }

    @Override
    public boolean isPickable() {
        return true;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    /** Durch eine Truhe, die dasteht, läuft man nicht hindurch. */
    @Override
    public boolean canBeCollidedWith(@org.jspecify.annotations.Nullable Entity other) {
        return other instanceof Player && !this.poles();
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand, Vec3 at) {
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer server && !Smugglers.talk(server, this)) {
            Embassies.click(server, this);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public boolean skipAttackInteraction(Entity attacker) {
        return true;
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
