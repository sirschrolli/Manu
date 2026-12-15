package io.github.sirschrolli.kingdomsatwar.entity.ghost;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.world.ghost.GhostStories;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Ein Geist des Geisterdorfs (seit 3.3.11): einer der fünf Bewohner von Nebelgrund, die in der Nacht des Nebels starben – der
 * Schultheiß, die Bäckerin, der Schmied, das Kind und der Pfarrer. Bei Tag unsichtbar und nicht zu greifen; nachts schwebt er bleich
 * und halb durchsichtig um seinen Platz im Dorf, sieht den Wanderer an und erzählt, wer ihm nahe kommt (oder ihn anspricht), seine
 * Geschichte – drei Sätze, einer nach dem anderen ({@link GhostStories} merkt sich, wen man gehört hat). Läutet jemand nachts die
 * Glocke des Dorfs, und einer in der Nähe hat alle fünf gehört, finden sie Ruhe: Jeder sagt Lebewohl, steigt auf und vergeht
 * ({@link #farewell()}).
 */
public class VillageGhost extends PathfinderMob {
    private static final EntityDataAccessor<Byte> DATA_ROLE = SynchedEntityData.defineId(VillageGhost.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Boolean> DATA_SHOWN = SynchedEntityData.defineId(VillageGhost.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_FAREWELL = SynchedEntityData.defineId(VillageGhost.class, EntityDataSerializers.INT);

    /** Die fünf Geister (in dieser Reihe stehen ihre Bilder, Namen und Sätze). */
    public static final int MAYOR = 0;
    public static final int BAKER = 1;
    public static final int SMITH = 2;
    public static final int CHILD = 3;
    public static final int PRIEST = 4;
    public static final int ROLES = 5;
    private static final String[] KEYS = {"mayor", "baker", "smith", "child", "priest"};
    /** Sätze je Geschichte. */
    public static final int LINES = 3;
    /** Zwischen zwei Sätzen (Ticks). */
    public static final int LINE_TICKS = 70;
    /** So lange dauert der Abschied, bis der Geist vergangen ist (Ticks). */
    public static final int FAREWELL_TICKS = 70;
    /** Kommt ein Spieler so nahe, beginnt der Geist zu erzählen. */
    private static final double TELL_RANGE = 5.0;
    /** So weit hört man ihn. */
    public static final double HEAR_RANGE = 16.0;
    /** Erst nach einer Minute erzählt er demselben Spieler von selbst noch einmal (ansprechen geht immer). */
    private static final long RETELL = 1200L;
    /** So weit schwebt er um seinen Platz. */
    private static final double DRIFT = 2.2;
    /** Was der Abschied an Erfahrung hinterlässt (je Geist). */
    private static final int FAREWELL_XP = 12;

    private @Nullable BlockPos home;
    /** Der nächste Satz (-1: er erzählt gerade nicht). */
    private int line = -1;
    private int lineTimer;
    private final Map<UUID, Long> told = new HashMap<>();
    private @Nullable Vec3 driftTarget;
    /** Nur für Spieltests und Vorführungen: Nacht oder Tag fest vorgegeben ({@code null}: wie es draußen ist). */
    private @Nullable Boolean forcedNight;

    public VillageGhost(EntityType<? extends VillageGhost> type, Level level) {
        super(type, level);
        this.setPersistenceRequired();
        this.setNoGravity(true);
        this.noPhysics = true;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, 20.0).add(Attributes.MOVEMENT_SPEED, 0.1)
                .add(Attributes.FOLLOW_RANGE, 16.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_ROLE, (byte) 0);
        builder.define(DATA_SHOWN, false);
        builder.define(DATA_FAREWELL, -1);
    }

    // =====================================================================================
    // Wer er ist
    // =====================================================================================

    public int role() {
        return Mth.clamp(this.entityData.get(DATA_ROLE), 0, ROLES - 1);
    }

    public static String key(int role) {
        return KEYS[Mth.clamp(role, 0, ROLES - 1)];
    }

    public static Identifier texture(int role) {
        return KingdomsAtWar.id("textures/entity/ghost/village_ghost_" + key(role) + ".png");
    }

    /** Sein Name („Der Schultheiß“). */
    public static Component title(int role) {
        return Component.translatable("entity.kingdomsatwar.village_ghost." + key(role));
    }

    public @Nullable BlockPos home() {
        return this.home;
    }

    /** Ist er gerade zu sehen (nachts, oder solange er Abschied nimmt)? */
    public boolean shown() {
        return this.entityData.get(DATA_SHOWN);
    }

    /** Wie weit sein Abschied ist (0 bis {@link #FAREWELL_TICKS}; -1: er nimmt keinen Abschied). */
    public int farewellTicks() {
        return this.entityData.get(DATA_FAREWELL);
    }

    /** Erzählt er gerade? */
    public boolean telling() {
        return this.line >= 0;
    }

    /** Ist es für ihn Nacht (draußen dunkel, oder für Tests vorgegeben)? Nur auf dem Server verlässlich. */
    public boolean night() {
        return this.forcedNight != null ? this.forcedNight : this.level().isDarkOutside();
    }

    /** Nur für Spieltests und Vorführungen: Nacht ({@code true}) oder Tag fest vorgeben; {@code null}: wie es draußen ist. */
    public void forceNight(@Nullable Boolean night) {
        this.forcedNight = night;
    }

    /** Stellt ihn auf: wer er ist und wo sein Platz ist (im Geisterdorf oder aus dem Spawn-Ei). */
    public void setup(int role, BlockPos home) {
        this.entityData.set(DATA_ROLE, (byte) Mth.clamp(role, 0, ROLES - 1));
        this.home = home.immutable();
        this.setCustomName(title(this.role()).copy().withStyle(ChatFormatting.AQUA, ChatFormatting.ITALIC));
        this.setCustomNameVisible(false);
    }

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason,
            @Nullable SpawnGroupData data) {
        if (this.home == null) {
            this.setup(this.random.nextInt(ROLES), this.blockPosition());
        }
        return super.finalizeSpawn(level, difficulty, reason, data);
    }

    // =====================================================================================
    // Bei Tag nicht da: unsichtbar, nicht zu greifen, nicht zu schieben
    // =====================================================================================

    @Override
    public boolean isInvisible() {
        return !this.shown() || super.isInvisible();
    }

    @Override
    public boolean isPickable() {
        return this.shown() && this.farewellTicks() < 0 && super.isPickable();
    }

    @Override
    public boolean canBeCollidedWith(@Nullable Entity other) {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void pushEntities() {}

    @Override
    protected void doPush(Entity entity) {}

    @Override
    public boolean isInvulnerableTo(ServerLevel level, DamageSource source) {
        return !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || super.isInvulnerableTo(level, source);
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    /** Er schwebt: kein Schritt, kein Schwingen der Beine. */
    @Override
    public void calculateEntityAnimation(boolean useY) {}

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        // seit 4.0.4 ein eigenes, leises Seufzen statt des Seelenhauchs
        return this.shown() ? io.github.sirschrolli.kingdomsatwar.registry.ModSounds.VILLAGE_GHOST_SIGH.get() : null;
    }

    @Override
    public int getAmbientSoundInterval() {
        return 320;
    }

    @Override
    protected float getSoundVolume() {
        return 0.6f;
    }

    @Override
    public float getVoicePitch() {
        return 0.92f + this.random.nextFloat() * 0.12f;
    }

    @Override
    protected @Nullable SoundEvent getHurtSound(DamageSource source) {
        return null;
    }

    @Override
    protected @Nullable SoundEvent getDeathSound() {
        return null;
    }

    // =====================================================================================
    // Ansprechen
    // =====================================================================================

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (!this.isAlive() || !this.shown() || this.farewellTicks() >= 0 || player.getItemInHand(hand).getItem() instanceof SpawnEggItem) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer server && !this.telling()) {
            this.begin(server);
        }
        return InteractionResult.SUCCESS;
    }

    /** Beginnt seine Geschichte (für alle, die in der Nähe sind; {@code player} hat ihn angesprochen oder ist herangekommen). */
    public void begin(ServerPlayer player) {
        this.line = 0;
        this.lineTimer = 0;
        this.told.put(player.getUUID(), this.level().getGameTime());
        this.lookAt(player);
    }

    // =====================================================================================
    // Jede Nacht
    // =====================================================================================

    @Override
    public void aiStep() {
        super.aiStep();
        if (this.level().isClientSide()) {
            this.particles();
            return;
        }
        ServerLevel level = (ServerLevel) this.level();
        if (this.farewellTicks() >= 0) {
            this.farewellStep(level);
            return;
        }
        boolean night = this.night();
        if (night != this.shown()) {
            this.entityData.set(DATA_SHOWN, night);
            this.setCustomNameVisible(night);
        }
        if (!night) {
            this.line = -1;
            // bei Tag wartet er an seinem Platz
            if (this.home != null && this.tickCount % 40 == 0 && this.distanceToSqr(Vec3.atBottomCenterOf(this.home)) > 1.0) {
                this.setPos(Vec3.atBottomCenterOf(this.home));
            }
            return;
        }
        Player near = level.getNearestPlayer(this.getX(), this.getY(), this.getZ(), 8.0, p -> !p.isSpectator() && p.isAlive());
        if (this.telling()) {
            if (near != null) {
                this.lookAt(near);
            }
            if (--this.lineTimer <= 0) {
                this.say(level, Component.translatable("ghost.kingdomsatwar." + key(this.role()) + "." + (this.line + 1)), 0.75f + 0.06f * this.line);
                this.line++;
                this.lineTimer = LINE_TICKS;
                if (this.line >= LINES) {
                    this.line = -1;
                    this.heard(level);
                }
            }
            return;
        }
        // wer nahe herankommt, dem erzählt er (nach einer Weile auch noch einmal)
        if (this.tickCount % 10 == 0) {
            Player close = level.getNearestPlayer(this.getX(), this.getY(), this.getZ(), TELL_RANGE, p -> !p.isSpectator() && p.isAlive());
            if (close instanceof ServerPlayer server) {
                Long last = this.told.get(server.getUUID());
                if (last == null || level.getGameTime() - last > RETELL) {
                    this.begin(server);
                    return;
                }
            }
        }
        if (near != null) {
            this.lookAt(near);
        }
        this.drift();
    }

    /** Langsam um seinen Platz schweben (durch Wände hindurch, wie Geister es tun). */
    private void drift() {
        if (this.home == null) {
            return;
        }
        Vec3 base = Vec3.atBottomCenterOf(this.home);
        if (this.driftTarget == null || this.tickCount % 120 == 0) {
            double angle = this.random.nextDouble() * Math.PI * 2.0;
            double r = this.random.nextDouble() * DRIFT;
            this.driftTarget = base.add(Math.cos(angle) * r, 0.0, Math.sin(angle) * r);
        }
        Vec3 to = this.driftTarget.subtract(this.position());
        double length = to.length();
        if (length > 0.05) {
            Vec3 step = to.scale(Math.min(0.025, length) / length);
            this.setPos(this.position().add(step));
            float yaw = (float) (Mth.atan2(step.z, step.x) * Mth.RAD_TO_DEG) - 90.0f;
            this.setYRot(Mth.approachDegrees(this.getYRot(), yaw, 4.0f));
            this.setYBodyRot(this.getYRot());
            this.setYHeadRot(this.getYRot());
        }
    }

    private void lookAt(Player player) {
        Vec3 d = player.getEyePosition().subtract(this.getEyePosition());
        float yaw = (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90.0f;
        float pitch = (float) -(Mth.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * Mth.RAD_TO_DEG);
        this.setYRot(Mth.approachDegrees(this.getYRot(), yaw, 10.0f));
        this.setYBodyRot(this.getYRot());
        this.setYHeadRot(Mth.approachDegrees(this.getYHeadRot(), yaw, 20.0f));
        this.setXRot(Mth.clamp(pitch, -30.0f, 30.0f));
    }

    /** Ein Satz an alle in Hörweite: „Der Schultheiß: „…““, leise ein Seufzen dazu. */
    private void say(ServerLevel level, Component text, float pitch) {
        Component message = Component.translatable("ghost.kingdomsatwar.says", title(this.role()), text)
                .withStyle(ChatFormatting.AQUA, ChatFormatting.ITALIC);
        for (ServerPlayer player : this.listeners(level, HEAR_RANGE)) {
            player.sendSystemMessage(message);
        }
        level.playSound(null, this.getX(), this.getY() + 1.0, this.getZ(), io.github.sirschrolli.kingdomsatwar.registry.ModSounds.VILLAGE_GHOST_SIGH.get(),
                SoundSource.NEUTRAL, 0.9f, 0.9f + (pitch - 0.7f) * 0.4f);
    }

    /** Wer seine Geschichte zu Ende gehört hat (wer noch in Hörweite ist), hat diesen Geist gehört. */
    private void heard(ServerLevel level) {
        for (ServerPlayer player : this.listeners(level, HEAR_RANGE)) {
            GhostStories.hear(player, this.role());
        }
    }

    private List<ServerPlayer> listeners(ServerLevel level, double range) {
        return level.getEntitiesOfClass(ServerPlayer.class, new AABB(this.blockPosition()).inflate(range), p -> !p.isSpectator() && p.isAlive());
    }

    /** Nachts ein Seelenfunke dann und wann; beim Abschied steigen viele auf. */
    private void particles() {
        int farewell = this.farewellTicks();
        if (farewell >= 0) {
            if (this.random.nextInt(2) == 0) {
                this.level().addParticle(ParticleTypes.SOUL, this.getRandomX(0.6), this.getRandomY(), this.getRandomZ(0.6), 0.0, 0.06, 0.0);
            }
            return;
        }
        if (this.shown() && this.random.nextInt(18) == 0) {
            this.level().addParticle(ParticleTypes.SOUL, this.getRandomX(0.5), this.getY() + 0.2 + this.random.nextDouble() * 1.6,
                    this.getRandomZ(0.5), 0.0, 0.02, 0.0);
        }
    }

    // =====================================================================================
    // Ruhe finden
    // =====================================================================================

    /** Die Glocke hat geläutet: Er sagt Lebewohl, steigt auf und vergeht. {@code false}, wenn er schon Abschied nimmt. */
    public boolean farewell() {
        if (this.farewellTicks() >= 0 || !(this.level() instanceof ServerLevel level)) {
            return false;
        }
        this.line = -1;
        this.entityData.set(DATA_SHOWN, true);
        this.entityData.set(DATA_FAREWELL, 0);
        this.setCustomNameVisible(true);
        this.say(level, Component.translatable("ghost.kingdomsatwar." + key(this.role()) + ".farewell"), 1.0f);
        return true;
    }

    /** Ein Satz des Pfarrers, wenn die Glocke zu früh läutet. */
    public void notYet() {
        if (this.level() instanceof ServerLevel level) {
            this.say(level, Component.translatable("ghost.kingdomsatwar.not_yet"), 0.7f);
        }
    }

    private void farewellStep(ServerLevel level) {
        int t = this.farewellTicks() + 1;
        this.entityData.set(DATA_FAREWELL, t);
        this.setPos(this.getX(), this.getY() + 0.02, this.getZ());
        if (t % 10 == 0) {
            level.sendParticles(ParticleTypes.SOUL, this.getX(), this.getY() + 1.0, this.getZ(), 4, 0.3, 0.6, 0.3, 0.02);
        }
        if (t >= FAREWELL_TICKS) {
            level.sendParticles(ParticleTypes.SOUL, this.getX(), this.getY() + 1.0, this.getZ(), 16, 0.35, 0.7, 0.35, 0.05);
            ExperienceOrb.award(level, this.position().add(0.0, 0.5, 0.0), FAREWELL_XP);
            this.discard();
        }
    }

    // =====================================================================================
    // Speichern
    // =====================================================================================

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("Role", this.role());
        if (this.home != null) {
            output.store("Home", BlockPos.CODEC, this.home);
        }
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        int role = Mth.clamp(input.getIntOr("Role", 0), 0, ROLES - 1);
        BlockPos home = input.read("Home", BlockPos.CODEC).orElse(null);
        if (home != null) {
            this.setup(role, home);
        } else {
            this.entityData.set(DATA_ROLE, (byte) role);
        }
    }
}
