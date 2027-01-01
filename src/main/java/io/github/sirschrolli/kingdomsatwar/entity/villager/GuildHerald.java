package io.github.sirschrolli.kingdomsatwar.entity.villager;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownNames;
import io.github.sirschrolli.kingdomsatwar.quest.Quests;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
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
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/**
 * Der Gildenherold (seit 2.0): ein Bote der Abenteurergilde auf dem Dorfplatz – blauer Wappenrock mit goldener Raute, Kappe mit
 * weißer Feder, eine Tasche voller Aushänge. Er bleibt in der Nähe seines Platzes, schaut Spielern nach, und ein Rechtsklick
 * öffnet die Auftragstafel (siehe {@link Quests}). Über ihm steht sein Name in Gold, damit man ihn im Dorf findet. Er ist
 * unverwundbar (nur /kill und die Leere erreichen ihn) und verschwindet nie.
 *
 * <p>Drei Gesichter: ein Mann mit Schnurrbart, ein junger Bote und eine Heroldin.
 */
public class GuildHerald extends PathfinderMob implements Townsfolk {
    private static final EntityDataAccessor<Byte> DATA_VARIANT = SynchedEntityData.defineId(GuildHerald.class, EntityDataSerializers.BYTE);

    /** Anzahl der Gesichter (das letzte ist eine Frau). */
    public static final int VARIANTS = 3;
    /** Wie weit er sich von seinem Platz entfernt. */
    public static final int HOME_RADIUS = 6;

    private String personName = "";
    private @Nullable BlockPos home;

    public GuildHerald(EntityType<? extends GuildHerald> type, Level level) {
        super(type, level);
        if (this.getNavigation() instanceof GroundPathNavigation navigation) {
            navigation.setCanOpenDoors(true);
        }
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, 20.0).add(Attributes.MOVEMENT_SPEED, 0.5)
                .add(Attributes.FOLLOW_RANGE, 16.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_VARIANT, (byte) 0);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new LookAtPlayerGoal(this, Player.class, 8.0f, 0.6f));
        this.goalSelector.addGoal(2, new OpenDoorGoal(this, true));
        this.goalSelector.addGoal(3, new MoveTowardsRestrictionGoal(this, 0.5));
        this.goalSelector.addGoal(4, new WaterAvoidingRandomStrollGoal(this, 0.4, 0.002f));
        this.goalSelector.addGoal(5, new RandomLookAroundGoal(this));
    }

    // =====================================================================================
    // Aussehen und Name
    // =====================================================================================

    public int getVariant() {
        return Mth.clamp(this.entityData.get(DATA_VARIANT), 0, VARIANTS - 1);
    }

    @Override
    public String trade() {
        return "herald";
    }

    @Override
    public boolean isFeminine() {
        return this.getVariant() == VARIANTS - 1;
    }

    public static Identifier texture(int variant) {
        return KingdomsAtWar.id("textures/entity/villager/herald_" + (Mth.clamp(variant, 0, VARIANTS - 1) + 1) + ".png");
    }

    public Identifier texture() {
        return texture(this.getVariant());
    }

    /** Sein Name mit Titel ("Gildenherold Konrad"). */
    public Component title() {
        return Component.translatable(this.isFeminine() ? "entity.kingdomsatwar.guild_herald.titled_female" : "entity.kingdomsatwar.guild_herald.titled",
                this.personName.isEmpty() ? "?" : this.personName);
    }

    /** Stellt ihn auf (Gesicht, Name, Platz) – beim Erzeugen eines Dorfs oder aus dem Spawn-Ei. */
    public void setup(int variant, String name, BlockPos home) {
        this.entityData.set(DATA_VARIANT, (byte) Mth.clamp(variant, 0, VARIANTS - 1));
        this.personName = name;
        this.home = home.immutable();
        this.setHomeTo(this.home, HOME_RADIUS);
        this.updateName();
    }

    private void updateName() {
        this.setCustomName(this.title().copy().withStyle(ChatFormatting.GOLD));
        this.setCustomNameVisible(true);
    }

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason,
                                                  @Nullable SpawnGroupData data) {
        if (this.personName.isEmpty()) {
            int variant = this.random.nextInt(VARIANTS);
            this.setup(variant, TownNames.citizen(this.random, variant == VARIANTS - 1), this.blockPosition());
        }
        this.setPersistenceRequired();
        return super.finalizeSpawn(level, difficulty, reason, data);
    }

    // =====================================================================================
    // Aufträge
    // =====================================================================================

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (!this.isAlive() || player.isSecondaryUseActive() && !player.getItemInHand(hand).isEmpty()) {
            return super.mobInteract(player, hand);
        }
        if (player instanceof ServerPlayer server) {
            this.getLookControl().setLookAt(player, 30.0f, 30.0f);
            if (io.github.sirschrolli.kingdomsatwar.vampire.Vampirism.shunned(player)) {
                // für Vampire hat der Herold keine Aufträge (seit 2.1)
                server.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("message.kingdomsatwar.herald.vampire", this.getName())
                        .withStyle(net.minecraft.ChatFormatting.DARK_RED));
                this.playSound(ModSounds.humanNo(this.isFeminine()), 1.0f, this.getVoicePitch());
                return InteractionResult.SUCCESS;
            }
            this.playSound(SoundEvents.BOOK_PAGE_TURN, 0.8f, 1.0f);
            Quests.open(server, this);
        }
        return InteractionResult.SUCCESS;
    }

    // =====================================================================================
    // Unverwundbar, bleibt
    // =====================================================================================

    @Override
    public boolean isInvulnerableTo(ServerLevel level, DamageSource source) {
        return !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || super.isInvulnerableTo(level, source);
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return null;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.human(this.isFeminine()).hurt().get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.human(this.isFeminine()).death().get();
    }

    /** Seit 4.0.4 eine eigene Menschenstimme (Herold oder Heroldin). */
    @Override
    public float getVoicePitch() {
        return 0.94f + ((this.getUUID().hashCode() & 0xff) / 255.0f) * 0.12f;
    }

    // =====================================================================================
    // Speichern
    // =====================================================================================

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("Variant", this.getVariant());
        output.putString("PersonName", this.personName);
        if (this.home != null) {
            output.store("Home", BlockPos.CODEC, this.home);
        }
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.entityData.set(DATA_VARIANT, (byte) Mth.clamp(input.getIntOr("Variant", 0), 0, VARIANTS - 1));
        this.personName = input.getStringOr("PersonName", "");
        this.home = input.read("Home", BlockPos.CODEC).orElse(null);
        if (this.home != null) {
            this.setHomeTo(this.home, HOME_RADIUS);
        }
        if (!this.personName.isEmpty()) {
            this.updateName();
        }
    }
}
