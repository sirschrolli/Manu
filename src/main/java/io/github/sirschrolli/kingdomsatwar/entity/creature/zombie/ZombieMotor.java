package io.github.sirschrolli.kingdomsatwar.entity.creature.zombie;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.entity.combat.Combat;
import io.github.sirschrolli.kingdomsatwar.entity.combat.Family;
import io.github.sirschrolli.kingdomsatwar.entity.combat.MoveKind;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import org.jspecify.annotations.Nullable;

/**
 * Was alle Zombies gemeinsam haben (seit 2.0): Sie holen aus, bevor sie treffen, taumeln unter harten Schlägen, verlieren Arme und Beine, kriechen
 * ohne Beine weiter und fallen auf verschiedene Arten. Jeder Zombie trägt einen solchen Motor; die Bewegungen selbst sieht man nur
 * ({@link ZombieClip}, gespielt vom {@code ZombieAnimator}), hier steht, was dabei geschieht.
 *
 * <p>Zombies gehen drei Viertel so schnell wie bis 1.1 und haben doppelt so viel Leben (im Spiel achtzig, weil die Härte es noch einmal
 * verdoppelt). Kinder sind flink geblieben und haben halb so viel; ihnen fällt auch nichts ab.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class ZombieMotor {
    /** Leben eines Erwachsenen, bevor die Härte es verdoppelt. */
    public static final double HEALTH = 40.0;
    /** Tempo eines Erwachsenen. Am Boden wächst der Weg mit dem Quadrat: 0,866 mal der alte Wert gibt drei Viertel des alten Tempos. */
    public static final double SPEED = 0.1992;
    private static final double OLD_HEALTH = 20.0;
    private static final double OLD_SPEED = 0.23000000417232513;
    /** Unter diesem Anteil seines Lebens kann er einen Arm verlieren, darunter die Beine. */
    public static final float ARM_BELOW = 0.6f;
    public static final float LEGS_BELOW = 0.35f;
    /** Ab so viel Schaden taumelt er, höchstens alle so viele Ticks. */
    public static final float STAGGER_AT = 3.0f;
    public static final int STAGGER_REST = 64;
    /** So lange steht er dabei still. */
    private static final int STAGGER_STIFF = 13;
    /** So lange bleibt er nach dem Fallen liegen. */
    private static final int LIES = 14;
    /** Kriechend kommt er etwa halb so schnell voran wie zu Fuß. */
    private static final double CRAWL_SPEED = -0.28;

    static final Identifier CHILD = KingdomsAtWar.id("zombie_child");
    static final Identifier LEADER = KingdomsAtWar.id("zombie_leader");
    static final Identifier CRAWL = KingdomsAtWar.id("zombie_crawl");
    static final Identifier STAGGER = KingdomsAtWar.id("zombie_stagger");
    static final Identifier BLOW = KingdomsAtWar.id("zombie_blow");
    static final Identifier CALLED = KingdomsAtWar.id("zombie_called");
    private static final Identifier VANILLA_LEADER = Identifier.withDefaultNamespace("leader_zombie_bonus");

    /** Wie er gerade Platz braucht. */
    private enum Posture {
        STANDS, CRAWLS, LIES
    }

    private final Zombie mob;
    private Posture posture = Posture.STANDS;
    private @Nullable ZombieClip clip;
    /** Ticks seit ihrem Beginn. */
    private int time;
    /** Wen der laufende Schlag treffen soll. */
    private @Nullable Entity prey;
    private float force = 1.0f;
    /** Zwischen dem Ausholen und dem Schlag, den Minecraft gleich danach ausführen will. */
    private boolean awaiting;
    private int rest;
    private int stiff;
    /** So lange (Ticks) eilt er noch einem Ruf nach. */
    private int called;

    public ZombieMotor(Zombie mob) {
        this.mob = mob;
    }

    // =====================================================================================
    // Werte
    // =====================================================================================

    /** Die Werte einer Art mit dem Leben und dem Tempo von 2.0. */
    public static AttributeSupplier.Builder attributes(AttributeSupplier.Builder vanilla) {
        return vanilla.add(Attributes.MAX_HEALTH, HEALTH).add(Attributes.MOVEMENT_SPEED, SPEED);
    }

    @SubscribeEvent
    static void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel() instanceof ServerLevel && event.getEntity() instanceof Zombie zombie && zombie instanceof Shambler) {
            settle(zombie);
        }
    }

    /**
     * Wer aus einem älteren Spielstand kommt, trägt noch die alten Grundwerte in sich: Er bekommt die neuen, mit demselben Anteil an Leben. Kinder
     * haben halb so viel Leben wie Erwachsene, und ein Anführer (bei Minecraft bis zum Fünffachen) höchstens das Zweieinhalbfache.
     */
    static void settle(Zombie mob) {
        float share = mob.getHealth() / Math.max(1.0f, mob.getMaxHealth());
        boolean changed = rebase(mob, Attributes.MAX_HEALTH, OLD_HEALTH, HEALTH);
        rebase(mob, Attributes.MOVEMENT_SPEED, OLD_SPEED, SPEED);
        AttributeInstance health = mob.getAttribute(Attributes.MAX_HEALTH);
        if (health != null) {
            AttributeModifier leader = health.getModifier(VANILLA_LEADER);
            if (leader != null) {
                health.removeModifier(VANILLA_LEADER);
                health.addOrReplacePermanentModifier(new AttributeModifier(LEADER, 0.5 + Mth.clamp((leader.amount() - 1.0) / 3.0, 0.0, 1.0),
                        AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
                changed = true;
            }
            if (mob.isBaby() && health.getModifier(CHILD) == null) {
                health.addPermanentModifier(new AttributeModifier(CHILD, -0.5, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
                changed = true;
            }
        }
        if (changed) {
            mob.setHealth(share >= 0.999f ? mob.getMaxHealth() : Math.max(1.0f, share * mob.getMaxHealth()));
        }
        // Ungestüme waren bis 1.1 so flink wie andere Monster ihrer Art: Zombies bleiben langsam
        AttributeInstance speed = mob.getAttribute(Attributes.MOVEMENT_SPEED);
        AttributeModifier temper = speed == null ? null : speed.getModifier(Combat.TEMPER_SPEED);
        if (temper != null && temper.amount() > 0.1) {
            speed.addOrReplacePermanentModifier(new AttributeModifier(Combat.TEMPER_SPEED, temper.amount() * Family.pace(mob), temper.operation()));
        }
        // alle Zombies sind Rechtshänder: Die Waffe ist rechts, abreißen kann er sich nur den linken Arm
        if (mob.isLeftHanded()) {
            mob.setLeftHanded(false);
        }
    }

    private static boolean rebase(Zombie mob, Holder<Attribute> attribute, double old, double now) {
        AttributeInstance instance = mob.getAttribute(attribute);
        if (instance == null || Math.abs(instance.getBaseValue() - old) > 1.0e-4) {
            return false;
        }
        instance.setBaseValue(now);
        return true;
    }

    private void modify(Holder<Attribute> attribute, Identifier id, double amount, boolean lasting) {
        AttributeInstance instance = this.mob.getAttribute(attribute);
        if (instance == null) {
            return;
        }
        instance.removeModifier(id);
        if (amount != 0.0) {
            AttributeModifier modifier = new AttributeModifier(id, amount, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
            if (lasting) {
                instance.addPermanentModifier(modifier);
            } else {
                instance.addTransientModifier(modifier);
            }
        }
    }

    // =====================================================================================
    // Zustand
    // =====================================================================================

    public static ZombieBody body(LivingEntity mob) {
        return mob.hasData(ModAttachments.ZOMBIE_BODY.get()) ? mob.getData(ModAttachments.ZOMBIE_BODY.get()) : ZombieBody.WHOLE;
    }

    public static ZombieAct act(LivingEntity mob) {
        return mob.hasData(ModAttachments.ZOMBIE_ACT.get()) ? mob.getData(ModAttachments.ZOMBIE_ACT.get()) : ZombieAct.NONE;
    }

    /** Kriecht er (ohne Beine)? */
    public static boolean crawls(LivingEntity mob) {
        return body(mob).lacks(ZombieBody.LEGS);
    }

    /** Die Bewegung, die er gerade macht (auf dem Server). */
    public @Nullable ZombieClip clip() {
        return this.clip;
    }

    /** Steht er auf eigenen Beinen am Boden und hat die Hände frei für eine seiner Attacken? */
    public boolean ready() {
        return !this.mob.isBaby() && !crawls(this.mob) && !this.mob.isPassenger() && this.mob.onGround() && !this.mob.isInWater() && this.stiff <= 0;
    }

    private static final java.util.Set<ZombieClip> BLOWS = java.util.EnumSet.of(ZombieClip.HIEB, ZombieClip.HIEB_L, ZombieClip.DOPPELHIEB, ZombieClip.BISS,
            ZombieClip.KRIECHT_HIEB, ZombieClip.KRIECHT_HIEB_L);

    /** Tut er gerade etwas, bei dem er bleiben muss, wo er ist? Bei einem Schlag nur, bis er getroffen hat; im Nachschwung darf er schon wieder gehen. */
    public boolean occupied() {
        return this.clip != null && (this.prey != null || !BLOWS.contains(this.clip));
    }

    /** Hat er noch beide Arme? */
    public boolean bothArms() {
        return !body(this.mob).lacks(ZombieBody.LEFT_ARM | ZombieBody.RIGHT_ARM);
    }

    /** Beginnt eine Bewegung. */
    public void play(ZombieClip clip) {
        this.clip = clip;
        this.time = 0;
        this.prey = null;
        this.mob.setData(ModAttachments.ZOMBIE_ACT.get(), new ZombieAct(clip.ordinal(), this.mob.level().getGameTime()));
    }

    /** Bricht sie ab (die Zuschauer blenden zurück in Stehen und Gehen). */
    public void halt() {
        if (this.clip != null) {
            this.clip = null;
            this.prey = null;
            this.mob.setData(ModAttachments.ZOMBIE_ACT.get(), ZombieAct.NONE);
        }
    }

    // =====================================================================================
    // Jeder Tick
    // =====================================================================================

    /** Am Ende jedes Ticks, auf beiden Seiten. */
    public void tick() {
        Posture now = this.look();
        if (now != this.posture) {
            this.posture = now;
            this.mob.refreshDimensions();
        }
        if (!(this.mob.level() instanceof ServerLevel level)) {
            return;
        }
        this.awaiting = false;
        if (this.rest > 0) {
            this.rest--;
        }
        if (this.stiff > 0 && --this.stiff == 0) {
            this.modify(Attributes.MOVEMENT_SPEED, STAGGER, 0.0, false);
        }
        if (this.called > 0) {
            if (--this.called == 0) {
                this.modify(Attributes.MOVEMENT_SPEED, CALLED, 0.0, false);
            } else if (this.called % 9 == 0) {
                level.sendParticles(ParticleTypes.ANGRY_VILLAGER, this.mob.getX(), this.mob.getY() + this.mob.getBbHeight() + 0.2, this.mob.getZ(), 1, 0.2, 0.1, 0.2, 0.0);
            }
        }
        if (this.clip == null) {
            return;
        }
        this.time++;
        for (float at : this.clip.at("fall")) {
            if (Math.round(at) == this.time) {
                this.thud(level);
            }
        }
        if (this.prey != null) {
            this.strike(level);
        }
        if (this.clip != null && this.time >= this.clip.length() && this.mob.isAlive()) {
            this.clip = null;
        }
    }

    private Posture look() {
        if (crawls(this.mob)) {
            return Posture.CRAWLS;
        }
        ZombieAct act = act(this.mob);
        if (act.clip() == ZombieClip.UMWERFEN) {
            long since = this.mob.level().getGameTime() - act.start();
            if (since >= ZombieClip.UMWERFEN.first("hit") && since < 46) {
                return Posture.LIES;
            }
        }
        return Posture.STANDS;
    }

    /** Wer kriecht oder liegt, ist flach. */
    public EntityDimensions dimensions(EntityDimensions standing) {
        return switch (this.posture) {
            case STANDS -> standing;
            case CRAWLS -> EntityDimensions.scalable(0.8f, 0.68f).withEyeHeight(0.5f);
            case LIES -> EntityDimensions.scalable(1.1f, 0.68f).withEyeHeight(0.4f);
        };
    }

    // =====================================================================================
    // Zuschlagen: erst ausholen, dann treffen
    // =====================================================================================

    /**
     * Minecraft lässt ihn zuschlagen: Er holt erst aus. Gibt zurück, ob er das selbst übernimmt – den Treffer, den Minecraft gleich danach
     * ausführt, hält {@link #holds} zurück.
     */
    public boolean swings() {
        if (!(this.mob.level() instanceof ServerLevel) || Combat.current(this.mob) != null) {
            return false;
        }
        this.awaiting = true;
        return true;
    }

    /** Der Schlag, zu dem er gerade ausholt: Er trifft erst in ein paar Ticks. */
    public boolean holds(Entity target) {
        if (!this.awaiting) {
            return false;
        }
        this.awaiting = false;
        if (this.stiff > 0 || this.prey != null) {
            return true;                                                          // er taumelt noch: Dieser Schlag fällt aus
        }
        ZombieClip blow = this.blow();
        this.play(blow);
        this.prey = target;
        this.force = blow == ZombieClip.DOPPELHIEB ? 1.25f : 1.0f;
        return true;
    }

    private ZombieClip blow() {
        ZombieBody body = body(this.mob);
        boolean right = !body.lacks(ZombieBody.RIGHT_ARM);
        boolean left = !body.lacks(ZombieBody.LEFT_ARM);
        boolean armed = !this.mob.getMainHandItem().isEmpty();
        RandomSource random = this.mob.getRandom();
        if (body.lacks(ZombieBody.LEGS)) {
            return right && (armed || !left || random.nextBoolean()) ? ZombieClip.KRIECHT_HIEB : ZombieClip.KRIECHT_HIEB_L;
        }
        if (armed && right) {
            return ZombieClip.HIEB;
        }
        float r = random.nextFloat();
        if (r < 0.24f) {
            return ZombieClip.BISS;
        }
        if (r < 0.44f && left && right && !this.mob.isPassenger()) {
            return ZombieClip.DOPPELHIEB;
        }
        return right && (!left || random.nextBoolean()) ? ZombieClip.HIEB : ZombieClip.HIEB_L;
    }

    private void strike(ServerLevel level) {
        Entity target = this.prey;
        ZombieClip blow = this.clip;
        if (blow == null || target == null || !target.isAlive() || !this.mob.isAlive()) {
            this.prey = null;
            return;
        }
        int hit = blow.first("hit");
        if (this.time < hit) {
            this.mob.getLookControl().setLookAt(target, 30.0f, 30.0f);
            if (this.time == hit - 4 && this.mob.onGround() && !this.mob.isPassenger() && this.mob.distanceToSqr(target) > 1.2) {
                // er wirft sich in den Schlag
                Vec3 to = target.position().subtract(this.mob.position()).multiply(1.0, 0.0, 1.0).normalize().scale(crawls(this.mob) ? 0.1 : 0.16);
                this.mob.setDeltaMovement(this.mob.getDeltaMovement().add(to.x, 0.0, to.z));
            }
            return;
        }
        this.prey = null;
        if (target instanceof LivingEntity victim && this.reaches(victim)) {
            AttributeInstance damage = this.mob.getAttribute(Attributes.ATTACK_DAMAGE);
            if (damage != null && this.force != 1.0f) {
                damage.addOrUpdateTransientModifier(new AttributeModifier(BLOW, this.force - 1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            }
            this.mob.doHurtTarget(level, victim);
            if (damage != null) {
                damage.removeModifier(BLOW);
            }
            if (blow == ZombieClip.BISS) {
                this.sound(SoundEvents.GENERIC_EAT.value(), 0.8f, 0.6f);
            }
        } else {
            this.sound(SoundEvents.PLAYER_ATTACK_NODAMAGE, 0.7f, 0.6f);
        }
    }

    /** Ist das Opfer noch da, wo der Schlag hingeht? */
    private boolean reaches(LivingEntity victim) {
        double dx = victim.getX() - this.mob.getX();
        double dz = victim.getZ() - this.mob.getZ();
        double flat = Math.sqrt(dx * dx + dz * dz);
        if (!this.mob.isWithinMeleeAttackRange(victim)
                && (flat > 1.35 + victim.getBbWidth() * 0.5 || Math.abs(victim.getY() - this.mob.getY()) > 1.4)) {
            return false;
        }
        if (flat < 0.7) {
            return true;
        }
        double angle = Math.abs(Mth.wrapDegrees(Math.toDegrees(Math.atan2(dz, dx)) - 90.0 - this.mob.yBodyRot));
        return angle < 85.0;
    }

    // =====================================================================================
    // Getroffen werden
    // =====================================================================================

    /** Er hat {@code loss} Leben verloren (und lebt noch oder nicht mehr). */
    public void struck(ServerLevel level, DamageSource source, float loss) {
        if (loss <= 0.0f || !this.mob.isAlive() || this.mob.isBaby()) {
            return;
        }
        if (this.sheds(level, source)) {
            return;
        }
        Vec3 from = source.getSourcePosition();
        if (loss < STAGGER_AT || from == null || this.rest > 0 || crawls(this.mob) || this.mob.isPassenger() || Combat.current(this.mob) != null) {
            return;
        }
        this.rest = STAGGER_REST;
        this.stiffen(STAGGER_STIFF);
        double side = this.side(from);
        this.play(Math.abs(side) < 50.0 ? ZombieClip.TAUMELT_VORN : Math.abs(side) > 130.0 ? ZombieClip.TAUMELT_HINTEN
                : side > 0.0 ? ZombieClip.TAUMELT_RECHTS : ZombieClip.TAUMELT_LINKS);
    }

    /** Er steht so viele Ticks still und schlägt nicht zu. */
    private void stiffen(int ticks) {
        this.stiff = Math.max(this.stiff, ticks);
        this.modify(Attributes.MOVEMENT_SPEED, STAGGER, -1.0, false);
        this.mob.getNavigation().stop();
        Combat.pause(this.mob, ticks + 8);
    }

    /** Aus welcher Richtung (Grad, 0: von vorn, positiv: von seiner Rechten) etwas kommt. */
    private double side(Vec3 from) {
        return Mth.wrapDegrees(Math.toDegrees(Math.atan2(from.z - this.mob.getZ(), from.x - this.mob.getX())) - 90.0 - this.mob.yBodyRot);
    }

    /**
     * Fällt etwas ab? Was ihm einmal abfällt, steht von Geburt an fest: jedem zweiten ein Arm, knapp jedem zweiten die Beine. Eine Explosion reißt
     * die Beine immer ab.
     */
    private boolean sheds(ServerLevel level, DamageSource source) {
        ZombieBody body = body(this.mob);
        float share = this.mob.getHealth() / this.mob.getMaxHealth();
        int fate = this.mob.getUUID().hashCode() * 0x9E3779B1;
        boolean blast = source.is(DamageTypeTags.IS_EXPLOSION);
        if (!body.lacks(ZombieBody.LEGS) && !this.mob.isPassenger() && (share < LEGS_BELOW && (fate >>> 16 & 255) < 118 || blast && share < 0.75f)) {
            if (Combat.current(this.mob) != null) {
                Combat.pause(this.mob, 40);
            }
            this.lose(level, ZombieBody.LEGS, source.getSourcePosition());
            return true;
        }
        if (this.bothArms() && Combat.current(this.mob) == null && (share < ARM_BELOW && (fate >>> 8 & 255) < 132 || blast)) {
            int arm = this.spareArm((fate & 64) != 0);
            if (arm != 0) {
                this.lose(level, arm, source.getSourcePosition());
                return true;
            }
        }
        return false;
    }

    /** Ein Arm, in dem er nichts hält (0: keiner). */
    private int spareArm(boolean right) {
        boolean rightFree = this.mob.getMainHandItem().isEmpty();
        boolean leftFree = this.mob.getOffhandItem().isEmpty();
        return rightFree && (right || !leftFree) ? ZombieBody.RIGHT_ARM : leftFree ? ZombieBody.LEFT_ARM : 0;
    }

    /** Ihm fällt etwas ab: ein Arm oder die Beine (dann kriecht er weiter). {@code from}: woher der Schlag kam. */
    public void lose(ServerLevel level, int part, @Nullable Vec3 from) {
        ZombieBody body = body(this.mob);
        if (body.lacks(part)) {
            return;
        }
        this.mob.setData(ModAttachments.ZOMBIE_BODY.get(), body.without(part));
        Vec3 away = from == null ? Vec3.ZERO : this.mob.position().subtract(from).multiply(1.0, 0.0, 1.0);
        away = away.lengthSqr() < 1.0e-4 ? Vec3.directionFromRotation(0.0f, this.mob.yBodyRot).scale(-1.0) : away.normalize();
        if (part == ZombieBody.LEGS) {
            this.mob.stopRiding();
            this.settleCrawl();
            this.play(ZombieClip.BEINE_AB);
            this.stiffen(ZombieClip.BEINE_AB.length());
            SeveredLimb.drop(level, this.mob, SeveredLimb.Part.RIGHT_LEG, away);
            SeveredLimb.drop(level, this.mob, SeveredLimb.Part.LEFT_LEG, away);
        } else {
            boolean right = part == ZombieBody.RIGHT_ARM;
            this.play(right ? ZombieClip.ARM_AB_R : ZombieClip.ARM_AB_L);
            this.stiffen(8);
            SeveredLimb.drop(level, this.mob, right ? SeveredLimb.Part.RIGHT_ARM : SeveredLimb.Part.LEFT_ARM, away);
            Combat.relearn(this.mob, MoveKind.ARM_THROW);
        }
        this.rest = STAGGER_REST;
        this.tear(level, this.mob.getBbHeight() * (part == ZombieBody.LEGS ? 0.35 : 0.72));
    }

    /** Er hat sich den linken Arm selbst ausgerissen und hält ihn in der Hand. */
    public void rip(ServerLevel level) {
        this.mob.setData(ModAttachments.ZOMBIE_BODY.get(), body(this.mob).without(ZombieBody.LEFT_ARM));
        this.tear(level, this.mob.getBbHeight() * 0.72);
    }

    /** Fetzen und das Geräusch dazu. */
    private void tear(ServerLevel level, double height) {
        level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, Items.ROTTEN_FLESH), this.mob.getX(), this.mob.getY() + height, this.mob.getZ(), 12, 0.2, 0.15, 0.2, 0.09);
        level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, Items.BONE), this.mob.getX(), this.mob.getY() + height, this.mob.getZ(), 4, 0.15, 0.1, 0.15, 0.07);
        this.sound(SoundEvents.BONE_BLOCK_BREAK, 1.1f, 0.75f);
        this.sound(SoundEvents.SLIME_SQUISH, 0.9f, 0.6f);
    }

    /** Knie oder Leib schlagen am Boden auf. */
    private void thud(ServerLevel level) {
        BlockState below = level.getBlockState(BlockPos.containing(this.mob.getX(), this.mob.getY() - 0.2, this.mob.getZ()));
        if (!below.isAir()) {
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, below), this.mob.getX(), this.mob.getY() + 0.1, this.mob.getZ(), 8, 0.35, 0.03, 0.35, 0.05);
        }
        this.sound(SoundEvents.PLAYER_SMALL_FALL, 0.5f, 0.7f);
    }

    /** Ohne Beine: langsamer, springt nicht mehr und zieht sich dafür über eine Stufe. */
    private void settleCrawl() {
        this.modify(Attributes.MOVEMENT_SPEED, CRAWL, CRAWL_SPEED, true);
        this.modify(Attributes.JUMP_STRENGTH, CRAWL, -1.0, true);
        AttributeInstance step = this.mob.getAttribute(Attributes.STEP_HEIGHT);
        if (step != null && step.getValue() < 1.0) {
            step.addOrReplacePermanentModifier(new AttributeModifier(CRAWL, 1.0 - step.getValue(), AttributeModifier.Operation.ADD_VALUE));
        }
        this.posture = Posture.CRAWLS;
        this.mob.refreshDimensions();
    }

    // =====================================================================================
    // Der Ruf der Horde
    // =====================================================================================

    /** Er hört den Ruf eines anderen: dasselbe Ziel, und eine Weile schneller. */
    public void answer(LivingEntity target, int ticks) {
        if (!this.mob.canAttack(target)) {
            return;
        }
        this.mob.setTarget(target);
        this.called = ticks;
        this.modify(Attributes.MOVEMENT_SPEED, CALLED, 0.2, false);
    }

    // =====================================================================================
    // Sterben
    // =====================================================================================

    /** Wie er fällt, hängt davon ab, woher der letzte Schlag kam. */
    public void dies(DamageSource source, float loss) {
        if (!(this.mob.level() instanceof ServerLevel level)) {
            return;
        }
        this.modify(Attributes.MOVEMENT_SPEED, STAGGER, 0.0, false);
        RandomSource random = this.mob.getRandom();
        Vec3 from = source.getSourcePosition();
        ZombieClip end;
        if (crawls(this.mob)) {
            end = ZombieClip.TOD_KRIECHT;
        } else {
            boolean heavy = loss >= 12.0f || source.is(DamageTypeTags.IS_EXPLOSION);
            float r = random.nextFloat();
            boolean headless = !this.mob.isBaby() && this.mob.getItemBySlot(EquipmentSlot.HEAD).isEmpty() && ((Shambler) this.mob).limbs().kind() != Shambler.Kind.VILLAGER;
            if (headless && r < (heavy ? 0.3f : 0.1f)) {
                end = ZombieClip.TOD_KOPF;
            } else {
                r = random.nextFloat();
                boolean behind = from != null && Math.abs(this.side(from)) > 100.0;
                if (source.is(DamageTypeTags.IS_PROJECTILE) && r < 0.4f) {
                    end = ZombieClip.TOD_DREH;
                } else if (behind) {
                    end = r < 0.65f ? ZombieClip.TOD_VORN : ZombieClip.TOD_KNIE;
                } else if (from != null) {
                    end = r < 0.45f ? ZombieClip.TOD_HINTEN : r < 0.72f ? ZombieClip.TOD_KNIE : r < 0.9f ? ZombieClip.TOD_DREH : ZombieClip.TOD_VORN;
                } else {
                    end = r < 0.35f ? ZombieClip.TOD_KNIE : r < 0.7f ? ZombieClip.TOD_VORN : ZombieClip.TOD_DREH;
                }
            }
        }
        this.fall(level, end);
    }

    /** Er fällt auf diese Art (beim Tod ohne Kopf fliegt der davon). */
    public void fall(ServerLevel level, ZombieClip end) {
        if (end == ZombieClip.TOD_KOPF && !body(this.mob).lacks(ZombieBody.HEAD)) {
            this.mob.setData(ModAttachments.ZOMBIE_BODY.get(), body(this.mob).without(ZombieBody.HEAD));
            SeveredLimb.drop(level, this.mob, SeveredLimb.Part.HEAD, Vec3.directionFromRotation(0.0f, this.mob.yBodyRot + 130.0f + this.mob.getRandom().nextFloat() * 100.0f));
            this.tear(level, this.mob.getBbHeight() * 0.85);
        }
        this.play(end);
    }

    /** So viele Ticks nach dem Tod verschwindet er. */
    public int corpseTicks() {
        ZombieClip clip = act(this.mob).clip();
        return (clip == null || clip.loop ? 28 : clip.length()) + LIES;
    }

    /** Jeder Tick nach dem Tod: Er fällt, liegt noch eine Weile und zerfällt. */
    public void decay() {
        this.mob.deathTime++;
        if (this.mob.deathTime >= this.corpseTicks() && !this.mob.level().isClientSide() && !this.mob.isRemoved()) {
            this.mob.level().broadcastEntityEvent(this.mob, (byte) 60);
            this.mob.remove(Entity.RemovalReason.KILLED);
        }
    }

    private void sound(SoundEvent sound, float volume, float pitch) {
        this.mob.level().playSound(null, this.mob.getX(), this.mob.getY(), this.mob.getZ(), sound, this.mob.getSoundSource(), volume,
                pitch * (0.92f + this.mob.getRandom().nextFloat() * 0.16f));
    }
}
