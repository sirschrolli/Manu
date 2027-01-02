package io.github.sirschrolli.kingdomsatwar.campfire;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownNames;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Ein Wanderer (seit 3.7.9): Er schlägt nachts irgendwo draußen sein Lager auf – ein Lagerfeuer, ein Stamm als Bank, seine Decke – und
 * sitzt am Feuer. Wer zu ihm kommt, dem erzählt er eine Sage ({@link Sagas}), jedem nur eine. Am Morgen löscht er das Feuer, räumt sein
 * Lager und zieht weiter. Gesichter wie die Reisenden: drei, das letzte eine Frau (Gugel, langer Reisemantel, Tasche mit Kartenrolle).
 */
public class WandererEntity extends PathfinderMob implements io.github.sirschrolli.kingdomsatwar.entity.villager.Townsfolk {
    private static final EntityDataAccessor<Byte> DATA_VARIANT = SynchedEntityData.defineId(WandererEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Boolean> DATA_SITTING = SynchedEntityData.defineId(WandererEntity.class, EntityDataSerializers.BOOLEAN);

    /** Anzahl der Gesichter (das letzte ist eine Frau). */
    public static final int VARIANTS = 3;
    /** So nah muss man ihm kommen, damit er einen heranwinkt. */
    static final double GREET = 10.0;
    /** Ab dieser Tageszeit räumt er sein Lager (der Morgen) … */
    static final long DAWN = 23000L;
    /** … und vor dieser Tageszeit schlägt er keines auf. */
    static final long DUSK = 12000L;

    private @Nullable BlockPos fire;
    private @Nullable Vec3 seat;
    private final List<BlockPos> placed = new ArrayList<>();
    private final Set<UUID> told = new HashSet<>();
    private final Set<UUID> greeted = new HashSet<>();
    /** Für die Vorführung: von diesem Ort erzählt er zuerst (wenn es ihn ringsum gibt). */
    public @Nullable String prefer;

    public WandererEntity(EntityType<? extends WandererEntity> type, Level level) {
        super(type, level);
        this.setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, 20.0).add(Attributes.MOVEMENT_SPEED, 0.5)
                .add(Attributes.FOLLOW_RANGE, 16.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_VARIANT, (byte) 0);
        builder.define(DATA_SITTING, false);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new PanicGoal(this, 1.25));
        this.goalSelector.addGoal(2, new SeatGoal());
        this.goalSelector.addGoal(3, new LookAtPlayerGoal(this, Player.class, 10.0f, 1.0f));
        this.goalSelector.addGoal(4, new RandomLookAroundGoal(this));
    }

    /** Richtet einen Wanderer ein: Gesicht und Name. */
    public void setup(int variant, String name) {
        this.entityData.set(DATA_VARIANT, (byte) Mth.clamp(variant, 0, VARIANTS - 1));
        this.setCustomName(Component.literal(name));
    }

    /** Sein Lager: das Feuer, was er dafür hingestellt hat (das räumt er morgens wieder fort), und wo er sitzt. */
    public void camp(BlockPos fire, List<BlockPos> placed, Vec3 seat) {
        this.fire = fire.immutable();
        this.placed.clear();
        this.placed.addAll(placed);
        this.seat = seat;
        this.entityData.set(DATA_SITTING, true);
    }

    public int getVariant() {
        return this.entityData.get(DATA_VARIANT);
    }

    @Override
    public String trade() {
        return "wanderer";
    }

    /** Am Feuer sitzt er auf dem Boden, die Knie angezogen. */
    @Override
    public @Nullable String posture() {
        return this.isSitting() ? "sitzt_boden" : null;
    }

    @Override
    public boolean isFeminine() {
        return this.getVariant() == VARIANTS - 1;
    }

    /** Sitzt er am Feuer (dann zeigt das Modell ihn sitzend)? */
    public boolean isSitting() {
        return this.entityData.get(DATA_SITTING);
    }

    public @Nullable BlockPos fire() {
        return this.fire;
    }

    public List<BlockPos> placed() {
        return List.copyOf(this.placed);
    }

    public static Identifier texture(int variant) {
        return KingdomsAtWar.id("textures/entity/traveler/wanderer_" + (Mth.clamp(variant, 0, VARIANTS - 1) + 1) + ".png");
    }

    public Identifier texture() {
        return texture(this.getVariant());
    }

    // =====================================================================================
    // Erzählen
    // =====================================================================================

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer server) {
            this.listen(server);
        }
        return InteractionResult.SUCCESS;
    }

    /** Erzählt dem Spieler seine Sage – jedem nur eine. @return ob er erzählt hat */
    public boolean listen(ServerPlayer player) {
        this.getLookControl().setLookAt(player);
        if (!this.told.add(player.getUUID())) {
            player.sendSystemMessage(Component.translatable("message.kingdomsatwar.campfire.nothing", this.getName()).withStyle(ChatFormatting.GRAY));
            return false;
        }
        Sagas.tell(player, this.getName(), this.fire != null ? this.fire : this.blockPosition(), this.random, this.prefer);
        return true;
    }

    /** Hat er diesem Spieler schon erzählt? */
    public boolean told(Player player) {
        return this.told.contains(player.getUUID());
    }

    // =====================================================================================
    // Die Nacht
    // =====================================================================================

    @Override
    public void tick() {
        super.tick();
        if (!(this.level() instanceof ServerLevel level) || this.tickCount % 20 != 7) {
            return;
        }
        if (this.fire != null) {
            long time = Math.floorMod(level.getOverworldClockTime(), 24000L);
            if (time >= DAWN || time < DUSK) {
                this.packUp();
                return;
            }
        }
        boolean atSeat = this.seat != null && this.position().distanceToSqr(this.seat) < 0.4 && this.getLastHurtByMob() == null;
        this.entityData.set(DATA_SITTING, atSeat);
        for (Player player : level.getEntitiesOfClass(Player.class, this.getBoundingBox().inflate(GREET), p -> !p.isSpectator())) {
            if (player instanceof ServerPlayer server && this.greeted.add(player.getUUID()) && !this.told(player)) {
                server.sendOverlayMessage(Component.translatable("message.kingdomsatwar.campfire.greet", this.getName())
                        .withStyle(ChatFormatting.GOLD));
            }
        }
    }

    /** Am Morgen: Er löscht das Feuer, räumt sein Lager fort und zieht weiter. */
    public void packUp() {
        if (this.level() instanceof ServerLevel level) {
            for (BlockPos pos : this.placed) {
                BlockState state = level.getBlockState(pos);
                if (state.is(Blocks.CAMPFIRE) || state.is(BlockTags.LOGS) || state.is(BlockTags.WOOL_CARPETS)) {
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                }
            }
        }
        this.placed.clear();
        this.fire = null;
        this.discard();
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        this.entityData.set(DATA_SITTING, false);
        return super.hurtServer(level, source, amount);
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason,
            @Nullable SpawnGroupData data) {
        if (!this.hasCustomName()) {
            int variant = this.random.nextInt(VARIANTS);
            this.setup(variant, TownNames.citizen(this.random, variant == VARIANTS - 1));
        }
        return super.finalizeSpawn(level, difficulty, reason, data);
    }

    /** Seit 4.0.5 eine Menschenstimme (Mann oder Frau) statt des „Uff“ des Spielers – beim Erzählen ein „hm“ dann und wann. */
    @Override
    protected net.minecraft.sounds.@Nullable SoundEvent getAmbientSound() {
        return io.github.sirschrolli.kingdomsatwar.registry.ModSounds.human(this.isFeminine()).ambient().get();
    }

    @Override
    public int getAmbientSoundInterval() {
        return 600;
    }

    @Override
    protected net.minecraft.sounds.SoundEvent getHurtSound(DamageSource source) {
        return io.github.sirschrolli.kingdomsatwar.registry.ModSounds.human(this.isFeminine()).hurt().get();
    }

    @Override
    protected net.minecraft.sounds.SoundEvent getDeathSound() {
        return io.github.sirschrolli.kingdomsatwar.registry.ModSounds.human(this.isFeminine()).death().get();
    }

    @Override
    public float getVoicePitch() {
        return 0.94f + ((this.getUUID().hashCode() & 0xff) / 255.0f) * 0.12f;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("Variant", this.getVariant());
        output.storeNullable("Hearth", BlockPos.CODEC, this.fire);          // (nicht „Fire“: So heißt bei Minecraft, wie lange ein Wesen brennt)
        output.storeNullable("Seat", Vec3.CODEC, this.seat);
        output.store("Placed", BlockPos.CODEC.listOf(), List.copyOf(this.placed));
        output.store("Told", UUIDUtil.CODEC.listOf(), List.copyOf(this.told));
        output.putBoolean("Sitting", this.isSitting());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.entityData.set(DATA_VARIANT, (byte) Mth.clamp(input.getIntOr("Variant", 0), 0, VARIANTS - 1));
        this.seat = input.read("Seat", Vec3.CODEC).orElse(null);
        // bis zur Vorschau 36 stand sein Feuer unter „Fire“; wer schon an einem saß, findet es dort noch
        this.fire = input.read("Hearth", BlockPos.CODEC).or(() -> this.seat == null ? java.util.Optional.empty() : input.read("Fire", BlockPos.CODEC)).orElse(null);
        this.placed.clear();
        this.placed.addAll(input.read("Placed", BlockPos.CODEC.listOf()).orElse(List.of()));
        this.told.clear();
        this.told.addAll(input.read("Told", UUIDUtil.CODEC.listOf()).orElse(List.of()));
        this.entityData.set(DATA_SITTING, input.getBooleanOr("Sitting", false));
    }

    /** Zurück an seinen Platz am Feuer (nach einem Schreck). */
    final class SeatGoal extends Goal {
        SeatGoal() {
            this.setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            Vec3 seat = WandererEntity.this.seat;
            return seat != null && WandererEntity.this.position().distanceToSqr(seat) > 0.4;
        }

        @Override
        public void start() {
            Vec3 seat = WandererEntity.this.seat;
            if (seat != null) {
                WandererEntity.this.getNavigation().moveTo(seat.x, seat.y, seat.z, 0.6);
            }
        }

        @Override
        public boolean canContinueToUse() {
            return !WandererEntity.this.getNavigation().isDone();
        }

        @Override
        public void stop() {
            Vec3 seat = WandererEntity.this.seat;
            if (seat != null && WandererEntity.this.position().distanceToSqr(seat) < 2.5) {
                // die letzten Schritte: genau auf seinen Platz
                WandererEntity.this.snapTo(seat.x, seat.y, seat.z, WandererEntity.this.getYRot(), WandererEntity.this.getXRot());
            }
        }
    }
}
