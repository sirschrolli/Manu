package io.github.sirschrolli.kingdomsatwar.entity.creature.basilisk;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/**
 * Ein Steinbild (seit 3.4.0): jemand, der dem Blick des Basilisken begegnet ist und nicht mehr fortkam – ein Wanderer, ein Jäger, ein
 * Gelehrter, eine Archäologin, eine Schäferin, jeder in der Haltung, in der ihn der Stein fand ({@link #POSES}). Es steht fest wie ein
 * Block (man geht nicht hindurch, man schiebt es nicht), und ein Schlag lässt es zu Schutt zerfallen. Sonst kann ihm nichts etwas
 * anhaben.
 */
public class StoneStatue extends Mob {
    /** Haltungen: wehrt ab (eine Hand hoch), gestürzt (am Boden, die Hände erhoben), auf der Flucht (blickt zurück), verbirgt die Augen, erstarrt vor Schreck. */
    public static final int FENDING = 0;
    public static final int FALLEN = 1;
    public static final int FLEEING = 2;
    public static final int HIDING = 3;
    public static final int AGHAST = 4;
    public static final int POSES = 5;
    /** Wer es war (die Textur). */
    public static final String[] LOOKS = {"wanderer", "hunter", "scholar", "archaeologist", "shepherd"};
    private static final EntityDataAccessor<Byte> DATA_POSE = SynchedEntityData.defineId(StoneStatue.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Byte> DATA_LOOK = SynchedEntityData.defineId(StoneStatue.class, EntityDataSerializers.BYTE);
    private static final Identifier[] TEXTURES = new Identifier[LOOKS.length];

    static {
        for (int i = 0; i < LOOKS.length; i++) {
            TEXTURES[i] = KingdomsAtWar.id("textures/entity/statue/stone_statue_" + LOOKS[i] + ".png");
        }
    }

    public StoneStatue(EntityType<? extends StoneStatue> type, Level level) {
        super(type, level);
        this.setNoAi(true);
        this.setPersistenceRequired();
        this.setSilent(true);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 1.0).add(Attributes.KNOCKBACK_RESISTANCE, 1.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_POSE, (byte) 0);
        builder.define(DATA_LOOK, (byte) 0);
    }

    /** Stellt das Steinbild auf: Haltung, wer es war, Blickrichtung. */
    public void setup(int pose, int look, float yaw) {
        this.entityData.set(DATA_POSE, (byte) Mth.clamp(pose, 0, POSES - 1));
        this.entityData.set(DATA_LOOK, (byte) Mth.clamp(look, 0, LOOKS.length - 1));
        this.setYRot(yaw);
        this.setYHeadRot(yaw);
        this.yBodyRot = yaw;
        this.yBodyRotO = yaw;
        this.yHeadRotO = yaw;
    }

    public int statuePose() {
        return this.entityData.get(DATA_POSE);
    }

    public int look() {
        return this.entityData.get(DATA_LOOK);
    }

    public static Identifier texture(int look) {
        return TEXTURES[Mth.clamp(look, 0, TEXTURES.length - 1)];
    }

    /** Ein Schlag eines Spielers lässt es zerfallen (Schutt, im Überlebensmodus ein, zwei Bruchsteine); sonst trifft es nichts. */
    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (source.getEntity() instanceof Player player && source.getDirectEntity() == player && !player.isSpectator() && this.isAlive()) {
            this.crumble(level, !player.isCreative());
            return true;
        }
        return false;
    }

    /** Zerfällt zu Schutt. */
    public void crumble(ServerLevel level, boolean drops) {
        level.playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.STONE_CRUMBLE.get(), SoundSource.BLOCKS, 1.0f, 1.1f);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.STONE.defaultBlockState()), this.getX(), this.getY(0.5),
                this.getZ(), 50, 0.3, 0.6, 0.3, 0.1);
        if (drops) {
            this.spawnAtLocation(level, new ItemStack(Items.COBBLESTONE, 1 + this.random.nextInt(2)));
            if (this.random.nextInt(3) == 0) {
                this.spawnAtLocation(level, new ItemStack(Items.GRAVEL));
            }
        }
        this.discard();
    }

    @Override
    public boolean canBeCollidedWith(@Nullable Entity other) {
        return true;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void doPush(Entity entity) {
    }

    @Override
    public void push(Entity entity) {
    }

    @Override
    public boolean isPickable() {
        return true;
    }

    @Override
    public boolean canBeLeashed() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distSqr) {
        return false;
    }

    @Override
    public boolean requiresCustomPersistence() {
        return true;
    }

    @Override
    public boolean isAffectedByPotions() {
        return false;
    }

    @Override
    public boolean canBeAffected(MobEffectInstance effect) {
        return false;
    }

    @Override
    public boolean canUsePortal(boolean ignorePassenger) {
        return false;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("StatuePose", this.statuePose());
        output.putInt("Look", this.look());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.entityData.set(DATA_POSE, (byte) Mth.clamp(input.getIntOr("StatuePose", 0), 0, POSES - 1));
        this.entityData.set(DATA_LOOK, (byte) Mth.clamp(input.getIntOr("Look", 0), 0, LOOKS.length - 1));
        this.setNoAi(true);
    }
}
