package io.github.sirschrolli.kingdomsatwar.fortune;

import io.github.sirschrolli.kingdomsatwar.registry.Fortune;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import java.util.EnumSet;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/**
 * Die Wahrsagerin (seit 3.6.1): sitzt in ihrem Zelt hinter der Kristallkugel und legt für drei Silbermünzen die Karten
 * ({@link Tarot}). Sie verlässt ihren Platz nicht; wer sie schlägt, den trifft ihr Fluch – verletzen lässt sie sich nicht. Nach einer
 * Lesung hält sie die gezogene Karte eine Weile hoch.
 * <p>Drei Gestalten ({@link #LOOKS}): Madame Zora, Madame Morgana und Mutter Sibylla.
 */
public class FortuneTellerEntity extends PathfinderMob implements Teller {
    /** Ihre Gestalten (Texturen und Namen). */
    public static final String[] LOOKS = {"zora", "morgana", "sibylla"};
    /** So lange hält sie die gezogene Karte hoch (Takte). */
    public static final int READING_TICKS = 70;
    /** So lange wirkt ihr Fluch auf den, der sie schlägt (Takte). */
    public static final int CURSE_TICKS = 2400;

    private static final EntityDataAccessor<Integer> DATA_LOOK = SynchedEntityData.defineId(FortuneTellerEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_READING = SynchedEntityData.defineId(FortuneTellerEntity.class, EntityDataSerializers.BOOLEAN);
    private static final TarotCard[] CURSES = {TarotCard.HANGED_MAN, TarotCard.DEATH, TarotCard.DEVIL, TarotCard.TOWER, TarotCard.MOON};

    private @Nullable BlockPos home;
    private int readingTicks;
    private @Nullable Player client;
    private int curseCooldown;

    public FortuneTellerEntity(EntityType<? extends FortuneTellerEntity> type, Level level) {
        super(type, level);
        this.setPersistenceRequired();
        this.setDropChance(EquipmentSlot.MAINHAND, 0.0f);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0)
                .add(Attributes.MOVEMENT_SPEED, 0.25)
                .add(Attributes.FOLLOW_RANGE, 12.0);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(2, new ReturnHomeGoal());
        this.goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 8.0f, 0.6f));
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_LOOK, 0);
        builder.define(DATA_READING, false);
    }

    // =====================================================================================
    // Gestalt und Platz
    // =====================================================================================

    public int look() {
        return Mth.clamp(this.entityData.get(DATA_LOOK), 0, LOOKS.length - 1);
    }

    public void setLook(int look) {
        this.entityData.set(DATA_LOOK, Mth.clamp(look, 0, LOOKS.length - 1));
    }

    /** „Madame Zora“, „Madame Morgana“, „Mutter Sibylla“. */
    @Override
    public MutableComponent title() {
        return Component.translatable("entity.kingdomsatwar.fortune_teller." + LOOKS[this.look()]);
    }

    /** Ihr Platz hinter der Kristallkugel (dorthin kehrt sie zurück). */
    public void setHome(BlockPos home) {
        this.home = home.immutable();
    }

    public @Nullable BlockPos home() {
        return this.home;
    }

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason,
            @Nullable SpawnGroupData groupData) {
        SpawnGroupData data = super.finalizeSpawn(level, difficulty, reason, groupData);
        this.setLook(this.random.nextInt(LOOKS.length));
        if (this.home == null) {
            this.home = this.blockPosition();
        }
        return data;
    }

    // =====================================================================================
    // Die Lesung
    // =====================================================================================

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (stack.is(Items.NAME_TAG) || stack.getItem() instanceof SpawnEggItem || !this.isAlive()) {
            return InteractionResult.PASS;
        }
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer server) {
            Tarot.open(server, this);
        }
        return InteractionResult.SUCCESS;
    }

    /** Wer heute schon gezogen hat oder nicht zahlen kann: ein Kopfschütteln. */
    @Override
    public void refuse(Player player) {
        this.getLookControl().setLookAt(player);
        this.playSound(ModSounds.humanNo(true), 0.7f, this.getVoicePitch());
    }

    /** Sie legt die Karten aus. */
    @Override
    public void greet(Player player) {
        this.getLookControl().setLookAt(player);
        this.playSound(ModSounds.humanYes(true), 0.7f, this.getVoicePitch());
    }

    /** Die Karte ist gezogen: sie hält sie eine Weile hoch und schaut den Spieler an. */
    @Override
    public void reading(Player player, TarotCard card) {
        this.client = player;
        this.readingTicks = READING_TICKS;
        this.entityData.set(DATA_READING, true);
        this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Fortune.card(card).get()));
        this.getLookControl().setLookAt(player);
    }

    /** Hält sie gerade eine gezogene Karte hoch? (für das Modell) */
    public boolean isReading() {
        return this.entityData.get(DATA_READING);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide()) {
            // ein leiser Zauber um sie: Zeichen schweben zu ihren Händen
            if (this.random.nextInt(this.isReading() ? 2 : 9) == 0) {
                double a = this.random.nextDouble() * Math.PI * 2.0;
                double r = 0.6 + this.random.nextDouble() * 0.5;
                this.level().addParticle(ParticleTypes.ENCHANT, this.getX() + Math.cos(a) * r, this.getY() + 1.6 + this.random.nextDouble() * 0.6,
                        this.getZ() + Math.sin(a) * r, -Math.cos(a) * r, -0.6, -Math.sin(a) * r);
            }
            return;
        }
        if (this.curseCooldown > 0) {
            this.curseCooldown--;
        }
        if (this.readingTicks > 0) {
            this.readingTicks--;
            if (this.client != null && this.client.isAlive()) {
                this.getLookControl().setLookAt(this.client);
            }
            if (this.readingTicks == 0) {
                this.entityData.set(DATA_READING, false);
                this.client = null;
            }
        } else if (!this.getMainHandItem().isEmpty()) {
            this.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        }
    }

    // =====================================================================================
    // Schaden: sie lässt sich nicht verletzen – sie verflucht
    // =====================================================================================

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (source.isCreativePlayer() || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return super.hurtServer(level, source, amount);
        }
        if (source.getEntity() instanceof ServerPlayer player && this.curseCooldown <= 0) {
            this.curse(level, player);
        }
        return false;
    }

    /** Ihr Fluch: eine der fünf dunklen Karten, zwei Minuten lang. */
    public TarotCard curse(ServerLevel level, ServerPlayer player) {
        TarotCard card = CURSES[this.random.nextInt(CURSES.length)];
        this.curseCooldown = 40;
        if (card.effect() != null) {
            player.addEffect(new MobEffectInstance(card.effect(), CURSE_TICKS, 0, false, true, true));
        }
        player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.tarot.curse", this.title(), card.displayName())
                .withStyle(ChatFormatting.DARK_PURPLE));
        this.getLookControl().setLookAt(player);
        this.playSound(ModSounds.humanNo(true), 0.9f, this.getVoicePitch() * 0.85f);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ELDER_GUARDIAN_CURSE, SoundSource.HOSTILE, 0.3f, 1.4f);
        level.sendParticles(ParticleTypes.WITCH, player.getX(), player.getY() + 1.0, player.getZ(), 20, 0.4, 0.6, 0.4, 0.05);
        return card;
    }

    @Override
    public boolean removeWhenFarAway(double distanceSquared) {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean canBeLeashed() {
        return false;
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return ModSounds.HUMAN_FEMALE.ambient().get();
    }

    @Override
    public int getAmbientSoundInterval() {
        return 360;
    }

    @Override
    protected @Nullable SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.HUMAN_FEMALE.hurt().get();
    }

    @Override
    protected @Nullable SoundEvent getDeathSound() {
        return ModSounds.HUMAN_FEMALE.death().get();
    }

    /** Eine helle, raunende Stimme (seit 4.0.4 eine eigene Frauenstimme statt der des fahrenden Händlers). */
    @Override
    public float getVoicePitch() {
        return 1.0f + this.random.nextFloat() * 0.08f;
    }

    // =====================================================================================
    // Speichern
    // =====================================================================================

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("Look", this.look());
        if (this.home != null) {
            output.store("Home", BlockPos.CODEC, this.home);
        }
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.setLook(input.getIntOr("Look", 0));
        this.home = input.read("Home", BlockPos.CODEC).orElse(null);
    }

    /** Zurück an ihren Platz, wenn sie jemand fortgelockt hat. */
    private final class ReturnHomeGoal extends Goal {
        ReturnHomeGoal() {
            this.setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            BlockPos home = FortuneTellerEntity.this.home;
            return home != null && !FortuneTellerEntity.this.blockPosition().closerThan(home, 1.2);
        }

        @Override
        public boolean canContinueToUse() {
            return !FortuneTellerEntity.this.navigation.isDone();
        }

        @Override
        public void start() {
            BlockPos home = FortuneTellerEntity.this.home;
            if (home != null) {
                FortuneTellerEntity.this.navigation.moveTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5, 0.8);
            }
        }
    }
}
