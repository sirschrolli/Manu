package io.github.sirschrolli.kingdomsatwar.entity.creature.spider;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.entity.ReplacesVanilla;
import io.github.sirschrolli.kingdomsatwar.entity.combat.Combat;
import io.github.sirschrolli.kingdomsatwar.entity.crawl.CrawlGoals;
import io.github.sirschrolli.kingdomsatwar.entity.crawl.Crawler;
import io.github.sirschrolli.kingdomsatwar.entity.crawl.Crawls;
import io.github.sirschrolli.kingdomsatwar.entity.crawl.SpiderAct;
import net.minecraft.core.Holder;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.spider.Spider;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * Was alle wilden Spinnen gemeinsam haben (seit 2.0): Sie krabbeln über Wände und Decken ({@link Crawler}), lauern dort, seilen sich ab oder lassen sich fallen,
 * und jede Art hat ihre eigenen Werte, ihre Größe und ihren Angriff ({@link SpiderKind}).
 */
public abstract class CrawlingSpider extends Spider implements ReplacesVanilla, Crawls, SilkWalker {
    private static final Identifier KIND_ARMOR = KingdomsAtWar.id("spider_kind");
    /** Was an ihr anders ist: 1 ohne Brut, 2 der Deckel ihrer Röhre ist aus Erde und Moos, ab 256 verlorene Beine. */
    private static final EntityDataAccessor<Integer> DATA_BODY = SynchedEntityData.defineId(CrawlingSpider.class, EntityDataSerializers.INT);
    private static final int BARE = 1;
    private static final int MOSSY = 2;
    private static final EntityDimensions BURIED = EntityDimensions.scalable(1.2f, 0.28f).withEyeHeight(0.2f);

    // (ohne Anfangswert: Die Ziele entstehen schon, während Minecraft das Wesen baut)
    private @Nullable Crawler crawler;
    private @Nullable SpiderMotor motor;
    private int shape;
    /** Beim ersten Tick schon verborgen? */
    protected boolean lurks;

    protected CrawlingSpider(EntityType<? extends CrawlingSpider> type, Level level) {
        super(type, level);
    }

    public abstract SpiderKind kind();

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_BODY, 0);
    }

    private void body(int bit, boolean yes) {
        int body = this.entityData.get(DATA_BODY);
        this.entityData.set(DATA_BODY, yes ? body | bit : body & ~bit);
    }

    /** Ist ihre Brut fort? */
    public boolean bare() {
        return (this.entityData.get(DATA_BODY) & BARE) != 0;
    }

    void bare(boolean yes) {
        this.body(BARE, yes);
    }

    /** Ist der Deckel ihrer Röhre aus Erde und Moos (sonst aus Sand)? */
    public boolean mossy() {
        return (this.entityData.get(DATA_BODY) & MOSSY) != 0;
    }

    void mossy(boolean yes) {
        this.body(MOSSY, yes);
    }

    /** Welche Beine fehlen (Bit 0: links vorn, 1: rechts vorn, 2: links, zweites Paar …). */
    public int lostLegs() {
        return this.entityData.get(DATA_BODY) >> 8;
    }

    void lose(int leg) {
        this.body(256 << leg, true);
    }

    /** Was ihre Art Eigenes kann (nur auf dem Server). */
    public SpiderMotor motor() {
        if (this.motor == null) {
            if (this.level().isClientSide()) {
                throw new IllegalStateException("nur auf dem Server");
            }
            this.motor = new SpiderMotor(this, this.kind());
        }
        return this.motor;
    }

    /** Ihr Kasten passt zu dem, was sie gerade tut. */
    void reshape() {
        this.refreshDimensions();
    }

    /** Sitzt sie unter der Erde? */
    private boolean buried() {
        SpiderAct act = Crawls.act(this);
        return act == SpiderAct.UNDER || act == SpiderAct.HIDDEN && this.kind() == SpiderKind.WUESTE;
    }

    /** Die Grundwerte, bevor die Art feststeht. */
    public static AttributeSupplier.Builder attributes(SpiderKind kind) {
        return Spider.createAttributes().add(Attributes.MAX_HEALTH, kind.health).add(Attributes.MOVEMENT_SPEED, kind.speed).add(Attributes.ATTACK_DAMAGE, kind.damage)
                .add(Attributes.STEP_HEIGHT, 1.0);
    }

    /** Leben, Schaden, Tempo, Rüstung und Größe ihrer Art – mit demselben Anteil an Leben wie vorher (auch für alle aus älteren Spielständen). */
    protected void suit() {
        SpiderKind kind = this.kind();
        float share = this.getHealth() / Math.max(1.0f, this.getMaxHealth());
        this.base(Attributes.MAX_HEALTH, kind.health);
        this.base(Attributes.MOVEMENT_SPEED, kind.speed);
        this.base(Attributes.ATTACK_DAMAGE, kind.damage);
        this.base(Attributes.STEP_HEIGHT, 1.0);
        AttributeInstance armor = this.getAttribute(Attributes.ARMOR);
        if (armor != null) {
            armor.addOrReplacePermanentModifier(new AttributeModifier(KIND_ARMOR, kind.armor, AttributeModifier.Operation.ADD_VALUE));
        }
        if (this.isAlive()) {
            this.setHealth(Math.max(1.0f, share * this.getMaxHealth()));
        }
        this.setPathfindingMalus(PathType.WATER, this.floats() ? 0.0f : 8.0f);
        this.setPathfindingMalus(PathType.WATER_BORDER, this.floats() ? 0.0f : 8.0f);
        this.refreshDimensions();
    }

    // =====================================================================================
    // Auf dem Wasser
    // =====================================================================================

    /** Trägt sie das Wasser? Die Jagdspinne (und der Basilisk an ihrer Stelle) läuft darüber wie über festen Boden. */
    public boolean floats() {
        return this.kind() == SpiderKind.SUMPF;
    }

    @Override
    public boolean canStandOnFluid(FluidState fluid) {
        return this.floats() && fluid.is(FluidTags.WATER);
    }

    /** Sie steht genau auf dem Wasserspiegel. */
    @Override
    public VoxelShape getLiquidCollisionShape() {
        return this.floats() ? Block.column(16.0, 0.0, 14.0) : super.getLiquidCollisionShape();
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.floats() || !this.isInWater() || Crawls.holds(this)) {
            return;
        }
        if (CollisionContext.of(this).isAbove(this.getLiquidCollisionShape(), this.blockPosition(), true)
                && !this.level().getFluidState(this.blockPosition().above()).is(FluidTags.WATER)) {
            this.setOnGround(true);
            if (this.level().isClientSide() && this.isAlive()) {
                this.ripples();
            }
        } else {
            // untergetaucht: Sie treibt nach oben
            this.setDeltaMovement(this.getDeltaMovement().multiply(0.6, 0.5, 0.6).add(0.0, 0.08, 0.0));
        }
    }

    /** Wo ihre Füße das Wasser berühren, laufen kleine Ringe davon. */
    private void ripples() {
        double way = Mth.length(this.getX() - this.xo, this.getZ() - this.zo);
        if (way < 0.02 || this.random.nextFloat() > way * 5.0) {
            return;
        }
        double w = this.random.nextDouble() * Math.PI * 2.0;
        double far = this.getBbWidth() * (0.5 + this.random.nextDouble() * 0.35);
        double x = this.getX() + Math.cos(w) * far;
        double z = this.getZ() + Math.sin(w) * far;
        this.level().addParticle(this.random.nextInt(3) == 0 ? ParticleTypes.SPLASH : ParticleTypes.FISHING, x, this.getY() + 0.06, z, Math.cos(w) * 0.05, 0.01, Math.sin(w) * 0.05);
    }

    private void base(Holder<Attribute> attribute, double value) {
        AttributeInstance instance = this.getAttribute(attribute);
        if (instance != null) {
            instance.setBaseValue(value);
        }
    }

    /** Ihre Art hat sich geändert: Auch ihr Angriff ist ein anderer. */
    protected void retrain() {
        this.motor = null;
        if (this.level() instanceof ServerLevel) {
            Combat.reconsider(this);
        }
    }

    // =====================================================================================
    // Wände und Decken
    // =====================================================================================

    @Override
    public @Nullable Crawler crawler() {
        if (this.crawler == null && !this.level().isClientSide()) {
            this.crawler = new Crawler(this);
        }
        return this.crawler;
    }

    @Override
    public float climbs() {
        return this.kind().climbs;
    }

    @Override
    public float threads() {
        return this.kind().threads;
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        Crawler machine = this.crawler();
        this.goalSelector.addGoal(0, new CrawlGoals.Helpless(machine));
        this.goalSelector.addGoal(1, new SpiderGoals.Hide(this));
        this.goalSelector.addGoal(1, new SpiderGoals.Weave(this));
        this.goalSelector.addGoal(1, new CrawlGoals.Lurk(this, machine));
        this.goalSelector.addGoal(2, new CrawlGoals.Stalk(this, machine));
    }

    @Override
    public void aiStep() {
        Crawler machine = this.crawler();
        if (machine != null) {
            machine.before();
        }
        super.aiStep();
        if (machine != null) {
            machine.after();
            if (this.isAlive() && !this.isNoAi()) {
                if (this.lurks) {
                    this.lurks = false;
                    if (this.getTarget() == null && this.motor().canHide()) {
                        this.motor().hide(true);
                    }
                }
                this.motor().tick();
            }
        } else {
            int now = Crawls.holds(this) ? 1 : 2 + Crawls.act(this).ordinal();
            if (this.shape != now) {
                this.shape = now;
                this.refreshDimensions();
            }
        }
    }

    @Override
    public boolean onClimbable() {
        return !Crawls.holds(this) && (this.crawler == null || !this.crawler.busy()) && super.onClimbable();
    }

    @Override
    public boolean isNoGravity() {
        return Crawls.holds(this) || super.isNoGravity();
    }

    @Override
    public boolean isPushable() {
        return !Crawls.holds(this) && super.isPushable();
    }

    @Override
    protected EntityDimensions getDefaultDimensions(Pose pose) {
        EntityDimensions usual = this.kind().size;
        return Crawls.holds(this) ? Crawler.slim(usual) : this.buried() ? BURIED : usual;
    }

    /** Große zischen tief, kleine hoch. */
    @Override
    public float getVoicePitch() {
        float pitch = switch (this.kind()) {
            case WUESTE -> 0.68f;
            case TIEFE -> 0.74f;
            case SUMPF, DUNKEL -> 0.88f;
            case WALD, SCHNEE, WITWE, WIESE -> 1.0f;
            case DSCHUNGEL, BLUETE -> 1.22f;
            case HOEHLE -> 1.4f;
        };
        return pitch * (0.92f + this.random.nextFloat() * 0.16f);
    }

    /** Solange sie lauert, gibt sie keinen Laut von sich. */
    @Override
    public void playAmbientSound() {
        if (!Crawls.lurks(this)) {
            super.playAmbientSound();
        }
    }

    @Override
    public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
        return false;                                                                  // (sie fällt immer auf die Füße – oder wenigstens weich)
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (Crawls.act(this) == SpiderAct.UNDER && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return false;                                                              // unter der Erde trifft sie nichts
        }
        LivingEntity by = source.getEntity() instanceof LivingEntity living ? living : null;
        boolean hidden = this.motor != null && this.motor.hidden();
        boolean hurt = super.hurtServer(level, source, hidden ? amount * 0.5f : amount);
        if (hurt) {
            if (this.crawler != null) {
                this.crawler.struck(amount);
            }
            if (hidden) {
                this.motor.rise(by);
            }
            this.motor().hurt(by);
        }
        return hurt;
    }

    /** Stirbt die Wolfsspinne, springen ihre Jungen ab. */
    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (this.level() instanceof ServerLevel && this.isDeadOrDying() && this.motor().carries()) {
            this.motor().scatter(source.getEntity() instanceof LivingEntity living ? living : null, SpiderMotor.BROOD - 1);
        }
    }

    @Override
    protected boolean considersEntityAsAlly(Entity other) {
        return other instanceof SilkWalker && this.getTarget() != other || super.considersEntityAsAlly(other);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        if (this.lurks || this.motor != null && this.motor.hidden()) {
            output.putBoolean("Lurks", true);
        }
        if (this.lostLegs() != 0) {
            output.putInt("LostLegs", this.lostLegs());
        }
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.suit();
        this.lurks = input.getBooleanOr("Lurks", false);
        this.entityData.set(DATA_BODY, (input.getIntOr("LostLegs", 0) & 0xFF) << 8);
    }
}
