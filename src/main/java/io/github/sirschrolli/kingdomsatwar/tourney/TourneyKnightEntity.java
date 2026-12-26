package io.github.sirschrolli.kingdomsatwar.tourney;

import io.github.sirschrolli.kingdomsatwar.entity.creature.farm.FarmHorse;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.Warhorse;
import io.github.sirschrolli.kingdomsatwar.knight.Bardings;
import io.github.sirschrolli.kingdomsatwar.knight.KnightLance;
import io.github.sirschrolli.kingdomsatwar.registry.Knights;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.registry.Tourneys;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.WarriorRole;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Ein Turnierritter (seit 3.0.5): ein Ritter eines Reichs im Wappenrock seines Reichs, auf einem Schlachtross mit Schabracke in den
 * Farben des Reichs, die Lanze mit dem Wimpel des Reichs und sein Schild mit dem Wappen. Er gehört zu einem Turnier an einer
 * {@link TourneyBoardBlockEntity Turniertafel} und reitet nur, wie {@link Joust} ihn führt – ohne eigenen Willen. Verletzen lässt er
 * sich nicht (die Lanzen sind stumpf, die Herolde zählen die Treffer); läuft sein Turnier nicht mehr, reitet er davon.
 */
@net.neoforged.fml.common.EventBusSubscriber(modid = io.github.sirschrolli.kingdomsatwar.KingdomsAtWar.MODID)
public class TourneyKnightEntity extends PathfinderMob {
    public static final byte EVENT_SALUTE = 112;
    public static final byte EVENT_CHEER = 113;
    public static final int GESTURE_TICKS = 40;
    /** Das Ross eines Turnierritters trägt diese Marke: Niemand außer ihm reitet, führt oder füttert es. */
    public static final String HORSE_TAG = "kingdomsatwar.tourney_horse";
    private static final EntityDataAccessor<String> DATA_REALM = SynchedEntityData.defineId(TourneyKnightEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Byte> DATA_VARIANT = SynchedEntityData.defineId(TourneyKnightEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Boolean> DATA_FALLEN = SynchedEntityData.defineId(TourneyKnightEntity.class, EntityDataSerializers.BOOLEAN);

    private @Nullable BlockPos board;
    private String key = "";
    private int saluteStart = -1000;
    private int cheerStart = -1000;
    private float kneel;
    private float kneelO;

    public TourneyKnightEntity(EntityType<? extends TourneyKnightEntity> type, Level level) {
        super(type, level);
        this.setPersistenceRequired();
        this.setCanPickUpLoot(false);
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            this.setDropChance(slot, 0.0f);
        }
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 40.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.ATTACK_DAMAGE, 1.0)
                .add(Attributes.ARMOR, 12.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.8);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_REALM, Realm.EISENMARK.id());
        builder.define(DATA_VARIANT, (byte) 0);
        builder.define(DATA_FALLEN, false);
    }

    // =====================================================================================
    // In die Schranken
    // =====================================================================================

    /**
     * Ein neuer Turnierritter für die Tafel {@code board}: {@code entry} aus der Rangliste, zu Ross bei {@code at}, mit Blick
     * {@code yaw}. Das Ross hat keinen eigenen Willen und lässt sich nicht verletzen.
     */
    public static @Nullable TourneyKnightEntity spawn(ServerLevel level, BlockPos board, Ranking.Entry entry, Vec3 at, float yaw) {
        Realm realm = entry.realm();
        if (realm == null) {
            return null;
        }
        TourneyKnightEntity knight = Tourneys.TOURNEY_KNIGHT.get().create(level, EntitySpawnReason.EVENT);
        Warhorse horse = ModEntities.WARHORSE.get().create(level, EntitySpawnReason.EVENT);
        if (knight == null || horse == null) {
            return null;
        }
        int hash = entry.key().hashCode();
        knight.board = board.immutable();
        knight.key = entry.key();
        knight.entityData.set(DATA_REALM, realm.id());
        knight.entityData.set(DATA_VARIANT, (byte) Math.floorMod(hash >> 3, WarriorRole.KNIGHT.variants()));
        knight.setCustomName(entry.displayName().copy().withStyle(ChatFormatting.WHITE));
        knight.setCustomNameVisible(true);
        knight.equip(realm);
        knight.snapTo(at.x, at.y, at.z, yaw, 0.0f);
        knight.setYHeadRot(yaw);
        knight.setYBodyRot(yaw);

        horse.snapTo(at.x, at.y, at.z, yaw, 0.0f);
        horse.setYHeadRot(yaw);
        horse.setYBodyRot(yaw);
        FarmHorse.Breed[] breeds = {FarmHorse.Breed.FRIESE, FarmHorse.Breed.SCHIMMEL, FarmHorse.Breed.BRAUNER, FarmHorse.Breed.FUCHS};
        horse.setBreed(breeds[Math.floorMod(hash >> 7, breeds.length)]);
        horse.setTamed(true);
        horse.setNoAi(true);
        horse.setPermanentlyInvulnerable(true);
        horse.setPersistenceRequired();
        horse.addTag(HORSE_TAG);
        horse.setItemSlot(EquipmentSlot.SADDLE, new ItemStack(Items.SADDLE));
        horse.setItemSlot(EquipmentSlot.BODY, Bardings.caparisoned(Knights.STEEL_BARDING.get(), realm.color()));
        horse.setDropChance(EquipmentSlot.SADDLE, 0.0f);
        horse.setDropChance(EquipmentSlot.BODY, 0.0f);
        level.addFreshEntity(horse);
        level.addFreshEntity(knight);
        knight.startRiding(horse, true, true);
        return knight;
    }

    /** Lanze mit dem Wimpel des Reichs, sein Schild mit dem Wappen. */
    private void equip(Realm realm) {
        this.setItemSlot(EquipmentSlot.MAINHAND, KnightLance.withPennant(realm.color()));
        ItemStack shield = new ItemStack(Items.SHIELD);
        shield.set(DataComponents.BASE_COLOR, realm.field());
        shield.set(DataComponents.BANNER_PATTERNS, realm.heraldry(this.registryAccess().lookupOrThrow(Registries.BANNER_PATTERN)));
        this.setItemSlot(EquipmentSlot.OFFHAND, shield);
    }

    // =====================================================================================
    // Was er ist
    // =====================================================================================

    public Realm realm() {
        return Realm.byId(this.entityData.get(DATA_REALM));
    }

    public int variant() {
        return this.entityData.get(DATA_VARIANT);
    }

    /** Sein Schlüssel in der Rangliste. */
    public String key() {
        return this.key;
    }

    public @Nullable BlockPos board() {
        return this.board;
    }

    /** Das Ross unter ihm (oder {@code null}, wenn er abgeworfen ist). */
    public @Nullable Warhorse horse() {
        return this.getVehicle() instanceof Warhorse horse ? horse : null;
    }

    /** Liegt er nach einem Sturz aus dem Sattel am Boden (auf einem Knie)? */
    public boolean fallen() {
        return this.entityData.get(DATA_FALLEN);
    }

    void setFallen(boolean fallen) {
        this.entityData.set(DATA_FALLEN, fallen);
    }

    // =====================================================================================
    // Gesten
    // =====================================================================================

    /** Er grüßt (die Hand an den Helm). */
    public void salute() {
        this.level().broadcastEntityEvent(this, EVENT_SALUTE);
    }

    /** Er jubelt (die Lanze hoch). */
    public void cheer() {
        this.level().broadcastEntityEvent(this, EVENT_CHEER);
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id == EVENT_SALUTE) {
            this.saluteStart = this.tickCount;
        } else if (id == EVENT_CHEER) {
            this.cheerStart = this.tickCount;
        } else {
            super.handleEntityEvent(id);
        }
    }

    public float saluteProgress(float partialTick) {
        return gesture(this.saluteStart, partialTick);
    }

    public float cheerProgress(float partialTick) {
        return gesture(this.cheerStart, partialTick);
    }

    private float gesture(int start, float partialTick) {
        float t = (this.tickCount - start + partialTick) / GESTURE_TICKS;
        return t > 0.0f && t < 1.0f ? t : 0.0f;
    }

    /** Wie weit er auf ein Knie gesunken ist (nach einem Sturz), 0 bis 1. */
    public float kneel(float partialTicks) {
        return Mth.lerp(partialTicks, this.kneelO, this.kneel);
    }

    // =====================================================================================
    // Ablauf
    // =====================================================================================

    @Override
    public void aiStep() {
        super.aiStep();
        this.kneelO = this.kneel;
        this.kneel = Mth.approach(this.kneel, this.fallen() && !this.isPassenger() ? 1.0f : 0.0f, 0.15f);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level() instanceof ServerLevel level && this.tickCount % 20 == 7 && !this.belongs(level)) {
            this.vanish(level);
        }
    }

    /** Gehört er noch zu einem laufenden Turnier? (Ohne Tafel – aufgestellt, nicht aus einem Turnier – bleibt er.) */
    private boolean belongs(ServerLevel level) {
        if (this.board == null || !level.isLoaded(this.board)) {
            return true; // ohne Tafel ein Schauritter; ist die Tafel nicht geladen, abwarten
        }
        return level.getBlockEntity(this.board) instanceof TourneyBoardBlockEntity entity && entity.tourney() != null
                && this.getUUID().equals(entity.tourney().knight);
    }

    /** Er reitet davon: Ritter und Ross verschwinden in einer Staubwolke. */
    public void vanish(ServerLevel level) {
        Entity horse = this.getVehicle();
        Vec3 at = this.position();
        level.sendParticles(ParticleTypes.POOF, at.x, at.y + 1.0, at.z, 18, 0.6, 0.8, 0.6, 0.02);
        this.stopRiding();
        if (horse != null) {
            horse.discard();
        }
        this.discard();
    }

    /** Verletzen lässt er sich nicht; einen Lanzenstoß des Turnierreiters wertet der Herold ({@link Joust#struck}). */
    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return super.hurtServer(level, source, amount);
        }
        if (this.board != null && level.getBlockEntity(this.board) instanceof TourneyBoardBlockEntity entity) {
            Joust.struck(level, entity, this, source);
        }
        return false;
    }

    /** Stumpfe Lanzen: Seine eingelegte Lanze trifft nicht wirklich – ob er trifft, entscheidet {@link Joust}. */
    @Override
    public boolean stabAttack(EquipmentSlot weaponSlot, Entity target, float baseDamage, boolean dealsDamage, boolean dealsKnockback, boolean dismounts) {
        return false;
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (!this.level().isClientSide()) {
            int line = Math.floorMod(this.getUUID().hashCode() + this.tickCount / 200, 4);
            player.sendOverlayMessage(Component.translatable("tourney.kingdomsatwar.knight_says." + line,
                    this.getDisplayName()).withStyle(ChatFormatting.GOLD));
        }
        return InteractionResult.SUCCESS;
    }

    /** Das Ross eines Turnierritters lässt sich weder besteigen noch anbinden oder füttern. */
    @net.neoforged.bus.api.SubscribeEvent
    static void onInteract(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.EntityInteract event) {
        if (event.getTarget().entityTags().contains(HORSE_TAG)) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.FAIL);
        }
    }

    @Override
    public HumanoidArm getMainArm() {
        return HumanoidArm.RIGHT;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void doPush(Entity entity) {
    }

    @Override
    public boolean removeWhenFarAway(double distSqr) {
        return false;
    }

    @Override
    public boolean canBeLeashed() {
        return false;
    }

    /** Seit 4.0.5 die Stimme der Soldaten (bis dahin das „Uff“ des Spielers): ein Grunzen unter dem Helm. */
    @Override
    protected net.minecraft.sounds.SoundEvent getHurtSound(DamageSource source) {
        return io.github.sirschrolli.kingdomsatwar.registry.ModSounds.SOLDIER_HURT.get();
    }

    @Override
    protected net.minecraft.sounds.SoundEvent getDeathSound() {
        return io.github.sirschrolli.kingdomsatwar.registry.ModSounds.SOLDIER_DEATH.get();
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.storeNullable("Board", BlockPos.CODEC, this.board);
        output.putString("Key", this.key);
        output.putString("Realm", this.entityData.get(DATA_REALM));
        output.putByte("Variant", this.entityData.get(DATA_VARIANT));
        output.putBoolean("Fallen", this.fallen());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.board = input.read("Board", BlockPos.CODEC).orElse(null);
        this.key = input.getStringOr("Key", "");
        this.entityData.set(DATA_REALM, input.getStringOr("Realm", Realm.EISENMARK.id()));
        this.entityData.set(DATA_VARIANT, input.getByteOr("Variant", (byte) 0));
        this.setFallen(input.getBooleanOr("Fallen", false));
    }
}
