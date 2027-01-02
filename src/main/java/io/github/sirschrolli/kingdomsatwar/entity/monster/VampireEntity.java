package io.github.sirschrolli.kingdomsatwar.entity.monster;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.economy.citizen.CoinTrader;
import io.github.sirschrolli.kingdomsatwar.economy.citizen.TradeFace;
import io.github.sirschrolli.kingdomsatwar.economy.citizen.Trading;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity;
import io.github.sirschrolli.kingdomsatwar.entity.villager.VillagerEntity;
import io.github.sirschrolli.kingdomsatwar.rules.WorldModes;
import io.github.sirschrolli.kingdomsatwar.vampire.VampireTrades;
import io.github.sirschrolli.kingdomsatwar.vampire.Vampirism;
import java.util.EnumSet;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.FleeSunGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RestrictSunGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Vampir (seit 2.0, nur im Vampir-Modus): ein bleicher Edelmann in schwarzem Mantel mit hohem, blutrot gefüttertem Kragen,
 * glühend roten Augen und Fangzähnen. Er jagt nachts – Spieler, Dorfbewohner und Soldaten, nie aber seinesgleichen (einen
 * Spieler, der selbst Vampir ist, lässt er in Ruhe). Er beißt: jeder Biss stillt die Hälfte des Schadens als Leben. Ist sein
 * Opfer einige Schritte entfernt, löst er sich in Schatten und Fledermausflügel auf und taucht <b>hinter</b> ihm wieder auf
 * (Schattenschritt) – und beißt sofort zu. Die Sonne verbrennt ihn, also meidet er sie; Bann (Smite) trifft ihn wie alle
 * Untoten. Wen er tötet, der kehrt als Vampir zurück (siehe {@link Vampirism}).
 *
 * <p>Seit 2.1 handelt er mit seinesgleichen: Wer selbst Vampir ist, kauft bei ihm Blut, Kerzen und Tränke und verkauft ihm
 * Gold und Edelsteine (siehe {@link VampireTrades}) – mitten in der Jagd allerdings nicht.
 *
 * <p>Seit 2.3.3 schläft er am Tag im <b>Sarg</b>: In der Morgendämmerung geht er zu seinem Sarg (die Vampire der Gruftkapelle
 * haben dort ihren eigenen; wer in der Nacht kam, sucht sich einen freien, der keinem Bewohner gehört), legt sich hinein, und
 * der Deckel schließt sich über ihm. Erst in der Abenddämmerung steht er wieder auf – oder wenn ihn jemand weckt, mit einem
 * Hieb. Wer einen Sarg hat, bleibt im Dorf (er verschwindet nicht, wenn niemand in der Nähe ist).
 */
public class VampireEntity extends Monster implements CoinTrader {
    public static final byte EVENT_BITE = 70;
    public static final byte EVENT_VANISH = 71;
    public static final byte EVENT_APPEAR = 72;
    /** So viel des Schadens stillt ein Biss als Leben. */
    public static final float BITE_HEAL = 0.5f;
    /** So lange (Ticks) dauert das Verschwinden vor dem Schattenschritt. */
    public static final int VANISH_TICKS = 8;
    /** Das Gesicht im Handelsfenster (Haut 128 × 128, Gesicht bei 8/8). */
    private static final TradeFace FACE = new TradeFace(8, 8, 8, 128, 128, -1, -1, 16);
    /** So lange (Ticks) bleibt er bei einem Kunden stehen, der nichts mehr tut. */
    private static final int CUSTOMER_TICKS = 400;

    public final AnimationState biteAnimation = new AnimationState();
    public final AnimationState vanishAnimation = new AnimationState();
    public final AnimationState appearAnimation = new AnimationState();
    private int stepCooldown = 60;
    private int vanishTicks;
    private int ambushTicks;
    private @Nullable Vec3 stepTo;
    // Handel (seit 2.1)
    private int tradesUsed;
    private long closedUntil;
    private long tradeSeed;
    private int stock;
    private @Nullable Player customer;
    private int customerTicks;
    // der Sarg (seit 2.3.3): Kopfende; die Wartezeit bis zur nächsten Suche nach einem freien
    private @Nullable BlockPos coffin;
    private int coffinSearch;
    /** Für Tests: die Tageszeit, die er annimmt (−1: die der Welt). */
    public long timeOverride = -1;

    public VampireEntity(EntityType<? extends VampireEntity> type, Level level) {
        super(type, level);
        this.xpReward = 14;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 34.0)
                .add(Attributes.MOVEMENT_SPEED, 0.31)
                .add(Attributes.ATTACK_DAMAGE, 6.0)
                .add(Attributes.ARMOR, 3.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.2)
                .add(Attributes.FOLLOW_RANGE, 36.0);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        // er meidet die Sonne – und brennt er, flieht er in den Schatten
        this.goalSelector.addGoal(1, new RestrictSunGoal(this));
        this.goalSelector.addGoal(2, new FleeSunGoal(this, 1.2));
        // Knoblauchatem (seit 2.2) treibt ihn zurück – es sei denn, man greift ihn an
        this.goalSelector.addGoal(2, new AvoidEntityGoal<>(this, Player.class, 6.0f, 1.0, 1.25,
                target -> Vampirism.garlic(target) && this.getLastHurtByMob() != target));
        this.goalSelector.addGoal(3, new ShadowStepGoal(this));
        // am Tag in den Sarg (seit 2.3.3)
        this.goalSelector.addGoal(3, new CoffinGoal(this));
        this.goalSelector.addGoal(4, new MeleeAttackGoal(this, 1.15, false));
        this.goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.8));
        this.goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 12.0f));
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this, VampireEntity.class));
        // seinesgleichen jagt er nicht
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true,
                (target, level) -> !Vampirism.isVampire(target) && !Vampirism.garlic(target)));
        this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, AbstractVillager.class, false));
        // die Bewohner der Vampirdörfer sind seinesgleichen
        this.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, VillagerEntity.class, false,
                (target, level) -> !(target instanceof VillagerEntity villager && villager.isVampire())));
        this.targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(this, SoldierEntity.class, true));
    }

    @Override
    public @Nullable LivingEntity getTarget() {
        LivingEntity target = super.getTarget();
        // wer inzwischen selbst Vampir ist oder nach Knoblauch riecht, ist kein Opfer mehr (es sei denn, er hat ihn
        // angegriffen); solange er handelt, ruht die Jagd
        if (target != null && (this.customer != null || Vampirism.isVampire(target) && this.getLastHurtByMob() != target
                || Vampirism.garlic(target) && this.getLastHurtByMob() != target
                || target instanceof VillagerEntity villager && villager.isVampire() && this.getLastHurtByMob() != target)) {
            return null;
        }
        return target;
    }

    // =====================================================================================
    // Handel mit seinesgleichen (seit 2.1)
    // =====================================================================================

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (held.is(Items.NAME_TAG) || held.getItem() instanceof SpawnEggItem || !this.isAlive() || !Vampirism.isVampire(player)) {
            return super.mobInteract(player, hand);
        }
        if (player instanceof ServerPlayer serverPlayer) {
            LivingEntity prey = super.getTarget();
            if (prey != null && prey.isAlive() && prey != player && this.customer == null) {
                // mitten in der Jagd handelt er nicht
                serverPlayer.sendOverlayMessage(Component.translatable("message.kingdomsatwar.vampire.hunting", this.getName())
                        .withStyle(ChatFormatting.DARK_RED));
                return InteractionResult.CONSUME;
            }
            this.getNavigation().stop();
            Trading.open(serverPlayer, this);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public boolean canTrade() {
        return true;
    }

    @Override
    public List<Trading.Offer> baseOffers() {
        if (this.tradeSeed == 0L) {
            this.tradeSeed = this.random.nextLong() | 1L;
        }
        return VampireTrades.offers(null, this.registryAccess(), this.tradeSeed * 31L + this.stock);
    }

    @Override
    public int tradesUsed() {
        return this.tradesUsed;
    }

    @Override
    public long closedUntil() {
        return this.closedUntil;
    }

    /** Nach der Pause hat er wieder andere Waren bei sich. */
    @Override
    public boolean isClosed() {
        if (this.closedUntil > 0 && System.currentTimeMillis() >= this.closedUntil) {
            this.closedUntil = 0;
            this.tradesUsed = 0;
            this.stock++;
        }
        return this.closedUntil > 0;
    }

    @Override
    public void recordTrade(int limit, long pauseMillis) {
        this.tradesUsed++;
        if (this.tradesUsed >= limit) {
            this.closedUntil = System.currentTimeMillis() + pauseMillis;
        }
    }

    @Override
    public @Nullable Player getCustomer() {
        return this.customer;
    }

    /** Solange jemand mit ihm handelt, bleibt er stehen und schaut ihn an. */
    @Override
    public void setCustomer(@Nullable Player customer) {
        this.customer = customer;
        this.customerTicks = customer == null ? 0 : CUSTOMER_TICKS;
    }

    @Override
    public String skinTexture() {
        return KingdomsAtWar.id("textures/entity/vampire/vampire.png").toString();
    }

    @Override
    public TradeFace face() {
        return FACE;
    }

    @Override
    public SoundEvent openSound() {
        return io.github.sirschrolli.kingdomsatwar.registry.ModSounds.VAMPIRE.ambient().get();
    }

    @Override
    public SoundEvent refuseSound() {
        return io.github.sirschrolli.kingdomsatwar.registry.ModSounds.VAMPIRE.hurt().get();
    }

    @Override
    public SoundEvent agreeSound() {
        return SoundEvents.ARMOR_EQUIP_LEATHER.value();
    }

    @Override
    public String professionKey() {
        return "entity.kingdomsatwar.vampire.trader";
    }

    /** Im Handelsfenster: sein Name (Namensschild) oder „Vampir“. */
    @Override
    public Component traderName() {
        Component custom = this.getCustomName();
        return custom != null ? custom : Component.translatable(this.getType().getDescriptionId());
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("TradesUsed", this.tradesUsed);
        output.putLong("ClosedUntil", this.closedUntil);
        output.putLong("TradeSeed", this.tradeSeed);
        output.putInt("Stock", this.stock);
        if (this.coffin != null) {
            output.putLong("Coffin", this.coffin.asLong());
        }
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.tradesUsed = input.getIntOr("TradesUsed", 0);
        this.closedUntil = input.getLongOr("ClosedUntil", 0L);
        this.tradeSeed = input.getLongOr("TradeSeed", 0L);
        this.stock = input.getIntOr("Stock", 0);
        this.coffin = input.getLong("Coffin").map(BlockPos::of).orElse(null);
    }

    // =====================================================================================
    // Der Sarg (seit 2.3.3)
    // =====================================================================================

    /** Gibt ihm seinen Sarg (Kopf- oder Fußteil). */
    public void setCoffin(@Nullable BlockPos coffin) {
        this.coffin = coffin == null ? null : coffin.immutable();
    }

    /** Sein Sarg (Kopfteil) – oder {@code null}. */
    public @Nullable BlockPos coffin() {
        return this.coffin;
    }

    /** Zeit zum Schlafen? Von der Morgendämmerung bis zur Abenddämmerung (Tageszeit {@code time}, 0 bis 23999). */
    public static boolean bedtime(long time) {
        long t = Math.floorMod(time, 24000L);
        return t >= 22300L || t < 13000L;
    }

    /** Ist für ihn gerade Schlafenszeit (nicht dort, wo es keinen Tag gibt)? */
    public boolean bedtime() {
        if (this.timeOverride >= 0) {
            return bedtime(this.timeOverride);
        }
        return !this.level().dimensionType().hasFixedTime() && bedtime(this.level().getOverworldClockTime());
    }

    /** Das Kopfteil des Sargs bei {@code pos} (Kopf oder Fuß) – oder {@code null}, wenn dort keiner steht. */
    static @Nullable BlockPos coffinHead(Level level, @Nullable BlockPos pos) {
        if (pos == null) {
            return null;
        }
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof io.github.sirschrolli.kingdomsatwar.vampire.CoffinBlock)) {
            return null;
        }
        return state.getValue(net.minecraft.world.level.block.BedBlock.PART) == net.minecraft.world.level.block.state.properties.BedPart.HEAD ? pos
                : pos.relative(state.getValue(net.minecraft.world.level.block.BedBlock.FACING));
    }

    /**
     * Sein Sarg, wenn er noch steht – sonst ein freier in der Nähe (höchstens alle fünf Sekunden gesucht): keiner, in dem schon
     * jemand liegt, keiner, der einem Bewohner gehört oder einem anderen Vampir.
     */
    @Nullable BlockPos findCoffin(ServerLevel level) {
        BlockPos own = coffinHead(level, this.coffin);
        if (own != null) {
            this.coffin = own;
            return own;
        }
        this.coffin = null;
        if (this.coffinSearch > 0) {
            return null;
        }
        this.coffinSearch = 100 + this.random.nextInt(40);
        AABB area = this.getBoundingBox().inflate(40.0, 12.0, 40.0);
        java.util.Set<BlockPos> taken = new java.util.HashSet<>();
        for (VillagerEntity villager : level.getEntitiesOfClass(VillagerEntity.class, area)) {
            BlockPos bed = coffinHead(level, villager.getBed());
            if (bed != null) {
                taken.add(bed);
            }
        }
        for (VampireEntity other : level.getEntitiesOfClass(VampireEntity.class, area, other -> other != this && other.coffin != null)) {
            taken.add(other.coffin);
        }
        BlockPos best = null;
        double nearest = Double.MAX_VALUE;
        BlockPos here = this.blockPosition();
        for (BlockPos pos : BlockPos.betweenClosed(here.offset(-20, -6, -20), here.offset(20, 6, 20))) {
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof io.github.sirschrolli.kingdomsatwar.vampire.CoffinBlock
                    && state.getValue(net.minecraft.world.level.block.BedBlock.PART) == net.minecraft.world.level.block.state.properties.BedPart.HEAD
                    && !state.getValue(net.minecraft.world.level.block.BedBlock.OCCUPIED) && !taken.contains(pos)) {
                double d = pos.distSqr(here);
                if (d < nearest) {
                    nearest = d;
                    best = pos.immutable();
                }
            }
        }
        this.coffin = best;
        return best;
    }

    /** Im Schlaf hört er nichts – nur wer ihn schlägt, weckt ihn (und den nimmt er sich vor). */
    @Override
    public void setTarget(@Nullable LivingEntity target) {
        if (target != null && this.isSleeping() && target != this.getLastHurtByMob()) {
            return;
        }
        super.setTarget(target);
    }

    /** Wer einen Sarg hat, bleibt (er verschwindet nicht, wenn niemand in der Nähe ist). */
    @Override
    public boolean removeWhenFarAway(double distance) {
        return this.coffin == null && super.removeWhenFarAway(distance);
    }

    @Override
    public boolean isPushable() {
        return !this.isSleeping() && super.isPushable();
    }

    /** Verschwindet er im Schlaf (friedlich, getötet), öffnet sich der Sarg wieder. */
    @Override
    public void remove(Entity.RemovalReason reason) {
        if (reason.shouldDestroy() && this.isSleeping() && !this.level().isClientSide()) {
            this.stopSleeping();
        }
        super.remove(reason);
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return this.isSleeping() ? null : io.github.sirschrolli.kingdomsatwar.registry.ModSounds.VAMPIRE.ambient().get();
    }

    /** Seinesgleichen stört er nicht im Sarg. */
    @Override
    public boolean isPreventingPlayerRest(ServerLevel level, Player player) {
        return !Vampirism.isVampire(player) && super.isPreventingPlayerRest(level, player);
    }

    /** Verschwindet er gerade (vor dem Schattenschritt)? */
    public boolean isVanishing() {
        return this.vanishTicks > 0;
    }

    /** Für Tests und die Vorführung: sofort ein Schattenschritt hinter dieses Ziel. */
    public boolean forceShadowStep(LivingEntity target) {
        Vec3 spot = this.behind(target);
        if (spot == null) {
            return false;
        }
        this.stepTo = spot;
        this.vanishTicks = 1;
        this.level().broadcastEntityEvent(this, EVENT_VANISH);
        return true;
    }

    /** Für die Vorführung: das Beißen. */
    public void forceBite() {
        this.level().broadcastEntityEvent(this, EVENT_BITE);
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (this.stepCooldown > 0) {
            this.stepCooldown--;
        }
        if (this.coffinSearch > 0) {
            this.coffinSearch--;
        }
        // beim Handeln steht er still und schaut den Kunden an – bis der geht (oder nichts mehr tut)
        if (this.customer != null) {
            if (--this.customerTicks <= 0 || !this.customer.isAlive() || this.customer.distanceToSqr(this) > 64.0) {
                this.setCustomer(null);
            } else {
                this.getNavigation().stop();
                this.getLookControl().setLookAt(this.customer, 30.0f, 30.0f);
            }
        }
        // der Schattenschritt: erst löst er sich auf, dann steht er hinter dem Opfer
        if (this.vanishTicks > 0) {
            this.getNavigation().stop();
            this.vanishTicks--;
            if (this.random.nextInt(2) == 0) {
                level.sendParticles(ParticleTypes.SQUID_INK, this.getX(), this.getY(0.6), this.getZ(), 3, 0.3, 0.5, 0.3, 0.01);
            }
            if (this.vanishTicks == 0 && this.stepTo != null) {
                this.arrive(level, this.stepTo);
                this.stepTo = null;
            }
        }
        // gleich nach dem Schattenschritt beißt er zu
        if (this.ambushTicks > 0 && --this.ambushTicks == 0) {
            LivingEntity target = this.getTarget();
            if (target != null && target.isAlive() && this.distanceToSqr(target) < 6.25) {
                this.lookAt(target, 360.0f, 30.0f);
                this.doHurtTarget(level, target);
            }
        }
    }

    private void arrive(ServerLevel level, Vec3 to) {
        Vec3 from = this.position();
        smoke(level, from);
        level.playSound(null, from.x, from.y, from.z, SoundEvents.BAT_TAKEOFF, SoundSource.HOSTILE, 1.0f, 0.75f);
        this.teleportTo(to.x, to.y, to.z);
        LivingEntity target = this.getTarget();
        if (target != null) {
            this.lookAt(target, 360.0f, 90.0f);
            this.setYHeadRot(this.getYRot());
            this.setYBodyRot(this.getYRot());
        }
        smoke(level, to);
        level.playSound(null, to.x, to.y, to.z, SoundEvents.PHANTOM_FLAP, SoundSource.HOSTILE, 1.2f, 0.6f);
        level.broadcastEntityEvent(this, EVENT_APPEAR);
        this.ambushTicks = 6;
        this.stepCooldown = 140 + this.random.nextInt(100);
    }

    private static void smoke(ServerLevel level, Vec3 at) {
        level.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y + 1.0, at.z, 16, 0.35, 0.6, 0.35, 0.02);
        level.sendParticles(ParticleTypes.SQUID_INK, at.x, at.y + 1.0, at.z, 18, 0.4, 0.7, 0.4, 0.04);
        level.sendParticles(new DustParticleOptions(0x8A0A1A, 1.2f), at.x, at.y + 1.0, at.z, 14, 0.4, 0.7, 0.4, 0.0);
    }

    /** Ein freier Platz hinter dem Ziel (oder seitlich dahinter), auf festem Grund; {@code null}, wenn keiner frei ist. */
    @Nullable Vec3 behind(LivingEntity target) {
        Level level = this.level();
        float yaw = target.getYRot() * Mth.DEG_TO_RAD;
        Vec3 back = new Vec3(Mth.sin(yaw), 0.0, -Mth.cos(yaw));            // entgegen der Blickrichtung
        for (float turn : new float[] {0.0f, 0.6f, -0.6f, 1.2f, -1.2f}) {
            double cos = Math.cos(turn);
            double sin = Math.sin(turn);
            Vec3 dir = new Vec3(back.x * cos - back.z * sin, 0.0, back.x * sin + back.z * cos);
            for (double dist : new double[] {1.6, 2.4}) {
                double x = target.getX() + dir.x * dist;
                double z = target.getZ() + dir.z * dist;
                for (int dy : new int[] {0, 1, -1}) {
                    BlockPos feet = BlockPos.containing(x, target.getY() + dy, z);
                    BlockPos below = feet.below();
                    BlockState ground = level.getBlockState(below);
                    if (ground.getCollisionShape(level, below).isEmpty() || !ground.isFaceSturdy(level, below, Direction.UP)) {
                        continue;
                    }
                    Vec3 spot = new Vec3(x, feet.getY(), z);
                    AABB box = this.getDimensions(this.getPose()).makeBoundingBox(spot);
                    if (level.noCollision(this, box) && !level.containsAnyLiquid(box)) {
                        return spot;
                    }
                }
            }
        }
        return null;
    }

    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        level.broadcastEntityEvent(this, EVENT_BITE);
        float before = target instanceof LivingEntity living ? living.getHealth() : 0.0f;
        boolean hit = super.doHurtTarget(level, target);
        if (hit && target instanceof LivingEntity living) {
            // der Biss stillt seinen Durst
            float dealt = Math.max(0.0f, before - living.getHealth());
            this.heal(dealt * BITE_HEAL);
            level.sendParticles(new DustParticleOptions(0x9A0A1E, 1.0f), living.getX(), living.getY(0.75), living.getZ(), 8, 0.2, 0.25, 0.2, 0.0);
            this.playSound(SoundEvents.GENERIC_DRINK.value(), 0.6f, 0.7f);
        }
        return hit;
    }

    @Override
    public void handleEntityEvent(byte id) {
        switch (id) {
            case EVENT_BITE -> this.biteAnimation.start(this.tickCount);
            case EVENT_VANISH -> {
                this.vanishAnimation.start(this.tickCount);
                this.vanishTicks = VANISH_TICKS;
            }
            case EVENT_APPEAR -> {
                this.vanishAnimation.stop();
                this.vanishTicks = 0;
                this.appearAnimation.start(this.tickCount);
            }
            default -> super.handleEntityEvent(id);
        }
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (this.level().isClientSide()) {
            if (this.vanishTicks > 0) {
                this.vanishTicks--;
            }
            // nachts zieht ein feiner roter Dunst um ihn
            if (this.level().isDarkOutside() && this.random.nextInt(14) == 0) {
                this.level().addParticle(new DustParticleOptions(0x6A0A14, 0.6f), this.getRandomX(0.6), this.getRandomY(), this.getRandomZ(0.6), 0.0, 0.01, 0.0);
            }
        }
    }

    /**
     * Nur im Vampir-Modus, nachts (oder aus einem Spawner). In einem Vampirdorf (seit 2.1) erscheinen sie nachts auch im Licht
     * der Laternen – aber nie mehr als {@value #VILLAGE_WATCH} auf einmal.
     */
    public static boolean checkVampireSpawnRules(EntityType<? extends Monster> type, ServerLevelAccessor level, EntitySpawnReason reason,
            BlockPos pos, RandomSource random) {
        Level world = level.getLevel();
        if (!EntitySpawnReason.isSpawner(reason) && WorldModes.vampire(world) && world.isDarkOutside() && inVampireVillage(level, pos)) {
            return Monster.checkAnyLightMonsterSpawnRules(type, level, reason, pos, random)
                    && level.getEntitiesOfClass(VampireEntity.class, new AABB(pos).inflate(48.0, 24.0, 48.0)).size() < VILLAGE_WATCH;
        }
        if (!Monster.checkMonsterSpawnRules(type, level, reason, pos, random)) {
            return false;
        }
        if (EntitySpawnReason.isSpawner(reason)) {
            return true;
        }
        return WorldModes.vampire(world) && world.isDarkOutside();
    }

    /** So viele Vampire gehen nachts höchstens in einem Vampirdorf um. */
    public static final int VILLAGE_WATCH = 6;

    /** Liegt die Stelle in einem Vampirdorf (in einem seiner Bauteile)? */
    static boolean inVampireVillage(ServerLevelAccessor level, BlockPos pos) {
        return level.getLevel().structureManager()
                .getStructureWithPieceAt(pos, holder -> holder.is(io.github.sirschrolli.kingdomsatwar.worldgen.lair.ModStructures.VAMPIRE_VILLAGE))
                .isValid();
    }

    // ------------------------------------------------------------------ Geräusche (die eines Edelmanns, der keiner mehr ist)
    // seit 4.0.4 eine eigene Stimme: ein leises Lachen, ein Zischen, ein Raunen – statt der Stimmen der Illager

    @Override
    public float getVoicePitch() {
        return 0.95f + this.random.nextFloat() * 0.08f;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return io.github.sirschrolli.kingdomsatwar.registry.ModSounds.VAMPIRE.hurt().get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return io.github.sirschrolli.kingdomsatwar.registry.ModSounds.VAMPIRE.death().get();
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        this.playSound(SoundEvents.ARMOR_EQUIP_LEATHER.value(), 0.12f, 1.4f);
        super.playStepSound(pos, state);
    }

    // ------------------------------------------------------------------ Ziele

    /**
     * Am Tag in den Sarg (seit 2.3.3): von der Morgendämmerung an geht er zu seinem Sarg und legt sich hinein (der Deckel
     * schließt sich), in der Abenddämmerung steht er auf. Kommt er nicht voran, steigt er hinein, sobald es niemand sieht.
     */
    static final class CoffinGoal extends Goal {
        private final VampireEntity vampire;
        private @Nullable BlockPos coffin;
        private int repath;
        private int stuck;
        private double lastDist;

        CoffinGoal(VampireEntity vampire) {
            this.vampire = vampire;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK, Goal.Flag.JUMP));
        }

        private boolean awake() {
            return this.vampire.getTarget() == null && this.vampire.customer == null && this.vampire.vanishTicks == 0;
        }

        @Override
        public boolean canUse() {
            if (!(this.vampire.level() instanceof ServerLevel level) || !this.vampire.bedtime() || !this.awake()) {
                return false;
            }
            this.coffin = this.vampire.findCoffin(level);
            return this.coffin != null;
        }

        @Override
        public boolean canContinueToUse() {
            return this.coffin != null && this.vampire.bedtime() && this.awake() && coffinHead(this.vampire.level(), this.coffin) != null;
        }

        @Override
        public void start() {
            this.repath = 0;
            this.stuck = 0;
            this.lastDist = Double.MAX_VALUE;
        }

        @Override
        public void tick() {
            if (this.vampire.isSleeping() || this.coffin == null) {
                this.vampire.getNavigation().stop();
                return;
            }
            Level level = this.vampire.level();
            BlockState state = level.getBlockState(this.coffin);
            Direction facing = state.getValue(net.minecraft.world.level.block.BedBlock.FACING);
            Vec3 spot = net.minecraft.world.level.block.AbstractBedBlock.findStandUpPosition(this.vampire.getType(), level, this.coffin, facing,
                    this.vampire.getYRot()).orElse(Vec3.atBottomCenterOf(this.coffin.above()));
            double dist = this.vampire.position().distanceTo(spot);
            Vec3 center = Vec3.atBottomCenterOf(this.coffin);
            boolean beside = Math.abs(this.vampire.getY() - this.coffin.getY()) <= 1.0
                    && this.vampire.position().subtract(center).horizontalDistance() < 2.3;
            if (dist < 1.6 || beside) {
                this.vampire.getNavigation().stop();
                this.vampire.getLookControl().setLookAt(Vec3.atCenterOf(this.coffin));
                if (state.getValue(net.minecraft.world.level.block.BedBlock.OCCUPIED)) {
                    // da liegt schon einer: einen anderen suchen
                    this.vampire.coffin = null;
                    this.coffin = null;
                    return;
                }
                if (this.vampire.startSleeping(this.coffin)) {
                    level.playSound(null, this.coffin, SoundEvents.WOODEN_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.8f, 0.55f);
                    level.playSound(null, this.coffin, SoundEvents.CHEST_CLOSE, SoundSource.BLOCKS, 0.5f, 0.5f);
                }
                return;
            }
            if (--this.repath <= 0) {
                this.repath = 20;
                this.vampire.getNavigation().moveTo(spot.x, spot.y, spot.z, 1.0);
            }
            // kommt er nicht voran, steigt er hinein, sobald es niemand sieht
            if (dist < this.lastDist - 0.5) {
                this.lastDist = dist;
                this.stuck = 0;
            } else if (++this.stuck > 600 && dist < 48 && level.getNearestPlayer(this.vampire, 24.0) == null) {
                this.vampire.teleportTo(spot.x, spot.y, spot.z);
                this.stuck = 0;
            }
        }

        @Override
        public void stop() {
            if (this.vampire.isSleeping()) {
                // (der Sarg öffnet sich hörbar, siehe CoffinBlock#onStopSleeping)
                this.vampire.stopSleeping();
            }
            this.vampire.getNavigation().stop();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }
    }

    /** Ist das Opfer vier bis 16 Blöcke entfernt, löst er sich auf und tritt hinter ihm aus dem Schatten. */
    private static final class ShadowStepGoal extends Goal {
        private final VampireEntity vampire;

        ShadowStepGoal(VampireEntity vampire) {
            this.vampire = vampire;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK, Goal.Flag.JUMP));
        }

        @Override
        public boolean canUse() {
            LivingEntity target = this.vampire.getTarget();
            if (target == null || !target.isAlive() || this.vampire.stepCooldown > 0 || this.vampire.vanishTicks > 0) {
                return false;
            }
            double d = this.vampire.distanceToSqr(target);
            return d > 16.0 && d < 256.0 && this.vampire.hasLineOfSight(target) && this.vampire.random.nextInt(8) == 0;
        }

        @Override
        public void start() {
            LivingEntity target = this.vampire.getTarget();
            if (target == null) {
                return;
            }
            Vec3 spot = this.vampire.behind(target);
            if (spot == null) {
                this.vampire.stepCooldown = 40;
                return;
            }
            this.vampire.stepTo = spot;
            this.vampire.vanishTicks = VANISH_TICKS;
            this.vampire.level().broadcastEntityEvent(this.vampire, EVENT_VANISH);
            this.vampire.playSound(SoundEvents.ILLUSIONER_PREPARE_MIRROR, 1.0f, 0.7f);
        }

        @Override
        public boolean canContinueToUse() {
            return this.vampire.vanishTicks > 0;
        }

        @Override
        public void tick() {
            this.vampire.getNavigation().stop();
        }
    }
}
