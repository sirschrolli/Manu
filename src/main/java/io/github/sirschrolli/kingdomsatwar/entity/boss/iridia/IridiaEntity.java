package io.github.sirschrolli.kingdomsatwar.entity.boss.iridia;

import io.github.sirschrolli.kingdomsatwar.arena.BossArenas;
import io.github.sirschrolli.kingdomsatwar.arena.BossLair;
import io.github.sirschrolli.kingdomsatwar.arena.GiantMeadow;
import io.github.sirschrolli.kingdomsatwar.arena.GiantMeadowPlan;
import io.github.sirschrolli.kingdomsatwar.entity.boss.BossBars;
import io.github.sirschrolli.kingdomsatwar.entity.creature.spider.Webbing;
import io.github.sirschrolli.kingdomsatwar.network.ModNetwork;
import io.github.sirschrolli.kingdomsatwar.network.ScreenShakePayload;
import io.github.sirschrolli.kingdomsatwar.registry.Iridia;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.ai.control.LookControl;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.PartEntity;
import org.jspecify.annotations.Nullable;

/**
 * Iridia, der Schmetterlings-Boss (2.0, sein Wunsch vom 2.1.2027): Wer einen Schmetterling tötet, den holt sie – einmal unter hundert – auf die Riesenwiese
 * ({@link io.github.sirschrolli.kingdomsatwar.iridia.IridiaCall}). Dort kämpft er allein gegen ihre drei Gestalten:
 *
 * <ul>
 *     <li>die <b>Raupe</b> ({@link CaterpillarMind}): beißt, spuckt Seide, schleudert ihre Dornen, rollt als Rad über den Platz – prallt sie gegen etwas Hartes, liegt sie
 *     benommen auf dem Rücken;</li>
 *     <li>die <b>Puppe</b> ({@link ChrysalisMind}) am Faden unter der Glockenblume: Falter stürzen sich auf den Angreifer, Lichtschläge stoßen ihn fort; wer die Hülle rechtzeitig
 *     aufbricht, hat einen erschöpften Falter vor sich;</li>
 *     <li>der <b>Falter</b> ({@link ButterflyMind}): die Augen auf den Flügeln, der Flügelsturm, die Seide, der Schwarm, der Sturzflug.</li>
 * </ul>
 * Jede Gestalt hat ihren Anteil an ihrer Lebenskraft ({@link IridiaForm}) und eine eigene Leiste; mit einem Schlag lässt sich keine überspringen.
 */
public class IridiaEntity extends Monster implements BossLair.Bound {
    /** Mit der Härte der Mod (Bosse haben ein Viertel mehr) sind es 900. */
    public static final float MAX_HEALTH = 720.0f;
    /** So lange vergeht sie; nach {@link #SHATTERS} Ticks zerspringt sie. */
    public static final int DEATH_TICKS = 156;
    public static final int SHATTERS = 98;
    /** So hoch über ihren Füßen (dem unteren Rand ihrer Trefferzone) schwebt der Leib des Falters: Die Hinterflügel hängen tief. */
    public static final double FLOATS = 5.0;
    /** Unter diesem Anteil ihrer ganzen Kraft wird der Falter rasend. */
    public static final float FURY = 0.22f;
    private static final int[] PETALS = {0xFF9AC8, 0xFFFFFF, 0x8AB8FF, 0xFFD35A, 0xC89AFF};

    private static final EntityDataAccessor<Integer> DATA_FORM = SynchedEntityData.defineId(IridiaEntity.class, EntityDataSerializers.INT);
    /** Unten die Handlung, darüber ein Zähler (damit dieselbe zweimal hintereinander neu beginnt). */
    private static final EntityDataAccessor<Integer> DATA_ACT = SynchedEntityData.defineId(IridiaEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<BlockPos> DATA_CENTER = SynchedEntityData.defineId(IridiaEntity.class, EntityDataSerializers.BLOCK_POS);
    private static final EntityDataAccessor<Boolean> DATA_FURY = SynchedEntityData.defineId(IridiaEntity.class, EntityDataSerializers.BOOLEAN);

    private final ServerBossEvent bossBar = new ServerBossEvent(UUID.randomUUID(), Component.translatable("boss.kingdomsatwar." + IridiaForm.CATERPILLAR.bar),
            BossEvent.BossBarColor.GREEN, BossEvent.BossBarOverlay.PROGRESS);
    /** Ihr Leib als Raupe (auf beiden Seiten gerechnet). */
    public final CaterpillarBody body = new CaterpillarBody();
    private final IridiaPart[] parts = new IridiaPart[CaterpillarBody.SEGMENTS + 1];

    // ---- Server
    private final CaterpillarMind caterpillar = new CaterpillarMind(this);
    private final ChrysalisMind chrysalis = new ChrysalisMind(this);
    private final ButterflyMind butterfly = new ButterflyMind(this);
    /** Ist sie an eine Arena gebunden (sonst lebt sie, wo man sie hinstellt)? */
    private boolean bound;
    private boolean dying;
    private @Nullable DamageSource fell;
    int actTicks;
    /** Wen sie jagt. */
    private @Nullable LivingEntity quarry;
    /** Welche Tautropfen schon zerplatzt sind (je Nummer in der Liste ein Bit). */
    private long burst;

    // ---- Client
    private int actStart;
    private int formStart;

    public IridiaEntity(EntityType<? extends IridiaEntity> type, Level level) {
        super(type, level);
        this.parts[0] = new IridiaPart(this, -1, 2.8f, 2.6f);
        for (int i = 0; i < CaterpillarBody.SEGMENTS; i++) {
            float slim = i < 9 ? 1.0f : i == 9 ? 0.82f : 0.66f;
            this.parts[i + 1] = new IridiaPart(this, i, 3.5f * slim, 3.7f * slim);
        }
        this.noPhysics = true;
        this.setNoGravity(true);
        this.setPersistenceRequired();
        this.xpReward = 600;
        // wohin sie schaut und sich dreht, entscheidet sie selbst
        this.lookControl = new LookControl(this) {
            @Override
            public void tick() {
            }
        };
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, MAX_HEALTH).add(Attributes.ARMOR, 8.0).add(Attributes.ATTACK_DAMAGE, 14.0).add(Attributes.FOLLOW_RANGE, 96.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0).add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.STEP_HEIGHT, 2.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_FORM, 0);
        builder.define(DATA_ACT, 0);
        builder.define(DATA_CENTER, BlockPos.ZERO);
        builder.define(DATA_FURY, false);
    }

    @Override
    protected BodyRotationControl createBodyControl() {
        return new BodyRotationControl(this) {
            @Override
            public void clientTick() {
            }
        };
    }

    // =====================================================================================
    // Gestalt, Handlung, Ort
    // =====================================================================================

    public IridiaForm form() {
        return IridiaForm.of(this.entityData.get(DATA_FORM));
    }

    /** Sie nimmt die nächste Gestalt an. */
    public void become(IridiaForm form) {
        this.entityData.set(DATA_FORM, form.ordinal());
        this.refreshDimensions();
        this.bossBar.setName(Component.translatable("boss.kingdomsatwar." + form.bar));
        this.bossBar.setColor(form == IridiaForm.CATERPILLAR ? BossEvent.BossBarColor.GREEN : form == IridiaForm.CHRYSALIS ? BossEvent.BossBarColor.WHITE : BossEvent.BossBarColor.PINK);
        this.fill();
    }

    public IridiaAct act() {
        return IridiaAct.of(this.entityData.get(DATA_ACT) & 255);
    }

    /** Beginnt sofort etwas (auch für Prüfung und Vorführung). */
    public void act(IridiaAct act) {
        int count = this.entityData.get(DATA_ACT) >> 8;
        this.entityData.set(DATA_ACT, act.ordinal() | (count + 1 & 0xFFFF) << 8);
        this.actTicks = 0;
    }

    /** Ticks seit dem Beginn der Handlung (auf dem Server). */
    public int actTicksNow() {
        return this.actTicks;
    }

    /** Ticks seit dem Beginn der Handlung (für den Zeichner). */
    public float actTime(float partialTick) {
        return this.tickCount - this.actStart + partialTick;
    }

    /** Ticks, seit sie diese Gestalt hat (für den Zeichner). */
    public float formTime(float partialTick) {
        return this.tickCount - this.formStart + partialTick;
    }

    public boolean furious() {
        return this.entityData.get(DATA_FURY);
    }

    void fury(boolean furious) {
        this.entityData.set(DATA_FURY, furious);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (DATA_ACT.equals(key)) {
            this.actStart = this.tickCount;
        } else if (DATA_FORM.equals(key)) {
            this.formStart = this.tickCount;
            this.refreshDimensions();
        }
    }

    /** Bindet sie an die Wiese um {@code center}. */
    public void bind(BlockPos center) {
        this.bound = true;
        this.entityData.set(DATA_CENTER, center.immutable());
        this.act(IridiaAct.ENTER);
    }

    /** Die Mitte ihres Kampfplatzes (ein Block über dem Boden). */
    public BlockPos center() {
        return this.entityData.get(DATA_CENTER);
    }

    public Vec3 middle() {
        return Vec3.atBottomCenterOf(this.center());
    }

    /** Ist sie auf ihrer Wiese (auch der Zeichner weiß es)? */
    public boolean onMeadow() {
        return !this.center().equals(BlockPos.ZERO);
    }

    @Override
    public @Nullable BlockPos lairPos() {
        return this.bound ? this.center() : null;
    }

    @Override
    protected EntityDimensions getDefaultDimensions(Pose pose) {
        IridiaForm form = this.form();
        return EntityDimensions.scalable(form.width, form.height).withEyeHeight(form.height * 0.6f);
    }

    // =====================================================================================
    // Trefferzonen
    // =====================================================================================

    @Override
    public boolean isMultipartEntity() {
        return true;
    }

    @Override
    public PartEntity<?>[] getParts() {
        return this.parts;
    }

    @Override
    public void recreateFromPacket(ClientboundAddEntityPacket packet) {
        super.recreateFromPacket(packet);
        for (int i = 0; i < this.parts.length; i++) {
            this.parts[i].setId(i + packet.getId() + 1);
        }
    }

    /** Wie steil sich das Vorderteil gerade aufrichtet (Grad; wie in den Bewegungen). */
    private float raised() {
        IridiaAct act = this.act();
        float t = this.level().isClientSide() ? this.actTime(0.0f) : this.actTicks;
        return switch (act) {
            case THREATEN -> t < 44.0f ? 58.0f : 34.0f;
            case BITE -> t < 15.0f ? 60.0f : t < 24.0f ? -6.0f : 22.0f;
            case SPIT -> 44.0f;
            case BRISTLES -> 4.0f;
            case DAZED -> 0.0f;
            case SPIN -> 84.0f;
            default -> 28.0f;
        };
    }

    private void placeParts() {
        for (IridiaPart part : this.parts) {
            part.setOldPosAndRot();
        }
        if (this.form() != IridiaForm.CATERPILLAR) {
            for (IridiaPart part : this.parts) {
                part.setPos(this.getX(), this.getY() + 1.0, this.getZ());
            }
            return;
        }
        double base = this.getY() - this.body.lift(CaterpillarBody.ROOT, 1.0f);
        IridiaAct act = this.act();
        if (act == IridiaAct.ROLL || act == IridiaAct.SPIN && this.actTicks > 20) {
            // das Rad (oder der Leib am Faden): alle Glieder rings um die Mitte
            Vec3 f = this.ahead();
            boolean wheel = act == IridiaAct.ROLL;
            for (int i = 0; i < this.parts.length; i++) {
                double a = Math.PI * 2.0 * i / this.parts.length;
                double out = wheel ? Math.sin(a) * 2.7 : 0.0;
                double up = wheel ? 4.6 + Math.cos(a) * 2.7 : 1.0 + i * 0.9;
                this.parts[i].setPos(this.getX() + f.x * out, base + up - this.parts[i].getBbHeight() * 0.5, this.getZ() + f.z * out);
            }
            return;
        }
        for (int i = CaterpillarBody.ROOT; i < CaterpillarBody.SEGMENTS; i++) {
            Vec3 p = this.body.foot(i);
            this.parts[i + 1].setPos(p.x, base + p.y + 0.1, p.z);
        }
        float[] share = {0.24f, 0.32f, 0.28f, 0.16f};
        float raise = this.raised();
        float pitch = 0.0f;
        Vec3 at = new Vec3(this.getX(), base + this.body.lift(CaterpillarBody.ROOT, 1.0f) + 1.95, this.getZ());
        for (int i = CaterpillarBody.ROOT - 1; i >= 0; i--) {
            pitch += raise * share[CaterpillarBody.ROOT - 1 - i];
            at = at.add(Vec3.directionFromRotation(-pitch, this.body.yaw(i, 1.0f)).scale(CaterpillarBody.SPACING));
            this.parts[i + 1].setPos(at.x, at.y - this.parts[i + 1].getBbHeight() * 0.5, at.z);
        }
        at = at.add(Vec3.directionFromRotation(-pitch * 0.5f, this.body.yaw(0, 1.0f)).scale(1.9));
        this.parts[0].setPos(at.x, at.y - this.parts[0].getBbHeight() * 0.45, at.z);
    }

    /** Die Mitte ihres Kopfs. */
    public Vec3 head() {
        return switch (this.form()) {
            case CATERPILLAR -> this.parts[0].position().add(0.0, this.parts[0].getBbHeight() * 0.5, 0.0);
            case CHRYSALIS -> this.position().add(0.0, 9.6, 0.0);
            case BUTTERFLY -> this.position().add(0.0, FLOATS + 1.4, 0.0).add(this.ahead().scale(1.2));
        };
    }

    /** Wohin sie zeigt (waagerecht). */
    public Vec3 ahead() {
        return Vec3.directionFromRotation(0.0f, this.getYRot());
    }

    /** Dreht sie (und alles an ihr). */
    void face(float yaw) {
        this.setYRot(yaw);
        this.yBodyRot = yaw;
        this.yHeadRot = yaw;
    }

    static float yawTo(Vec3 from, Vec3 to) {
        return (float) (-Mth.atan2(to.x - from.x, to.z - from.z) * Mth.RAD_TO_DEG);
    }

    // =====================================================================================
    // Jeder Tick
    // =====================================================================================

    @Override
    public void tick() {
        super.tick();
        this.yBodyRotO = this.yRotO;
        this.yBodyRot = this.getYRot();
        this.yHeadRotO = this.yRotO;
        this.yHeadRot = this.getYRot();
        if (this.form() == IridiaForm.CATERPILLAR) {
            this.body.tick(this.position(), this.getYRot(), this.center());
        }
        this.placeParts();
    }

    /** Sie bewegt sich nur, wie sie selbst es will (siehe die drei {@code Mind}s). */
    @Override
    public void travel(Vec3 input) {
        this.calculateEntityAnimation(false);
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (this.dying) {
            return;
        }
        this.actTicks++;
        LivingEntity prey = this.prey(level);
        switch (this.form()) {
            case CATERPILLAR -> this.caterpillar.tick(level, prey);
            case CHRYSALIS -> this.chrysalis.tick(level, prey);
            case BUTTERFLY -> this.butterfly.tick(level, prey);
        }
        this.fill();
        if (this.bound && this.tickCount % 2 == 0) {
            this.dew(level);
        }
    }

    private void fill() {
        this.bossBar.setProgress(this.form().share(this.getHealth() / this.getMaxHealth()));
    }

    /** Wen sie jagt: den nächsten Spieler auf der Wiese. */
    private @Nullable LivingEntity prey(ServerLevel level) {
        LivingEntity now = this.quarry;
        if (now != null && this.tickCount % 20 != 0 && fair(now) && !now.isRemoved() && now.level() == level) {
            return now;
        }
        ServerPlayer best = null;
        for (ServerPlayer player : level.players()) {
            if (fair(player) && player.distanceToSqr(this) < 110.0 * 110.0 && (best == null || player.distanceToSqr(this) < best.distanceToSqr(this))) {
                best = player;
            }
        }
        this.quarry = best;
        this.setTarget(best);
        return best;
    }

    static boolean fair(LivingEntity e) {
        return e.isAlive() && !e.isInvulnerable() && !(e instanceof Player p && (p.isCreative() || p.isSpectator()));
    }

    /** Die Tautropfen auf der Wiese: Wer hineinläuft, wird erfrischt und von Seide frei – dann ist der Tropfen fort. */
    private void dew(ServerLevel level) {
        for (ServerPlayer player : level.players()) {
            Vec3 from = player.position().subtract(this.middle());
            int i = player.isAlive() && !player.isSpectator() && from.horizontalDistanceSqr() < 80.0 * 80.0 ? GiantMeadow.dew(from) : -1;
            if (i < 0 || (this.burst >> i & 1L) != 0L) {
                continue;
            }
            this.burst |= 1L << i;
            GiantMeadowPlan.Thing drop = GiantMeadowPlan.THINGS.get(i);
            GiantMeadow.burst(level, this.center(), drop);
            player.heal(Math.max(8.0f, player.getMaxHealth() * 0.3f));
            player.clearFire();
            Webbing.free(player);
            Vec3 at = this.middle().add(drop.x(), drop.radius() * 0.8, drop.z());
            level.sendParticles(ParticleTypes.SPLASH, at.x, at.y, at.z, 260, drop.radius() * 0.5, drop.radius() * 0.5, drop.radius() * 0.5, 0.3);
            level.sendParticles(ParticleTypes.FALLING_WATER, at.x, at.y + drop.radius() * 0.5, at.z, 90, drop.radius() * 0.5, drop.radius() * 0.3, drop.radius() * 0.5, 0.0);
            level.sendParticles(ParticleTypes.HEART, player.getX(), player.getY() + 1.6, player.getZ(), 6, 0.5, 0.3, 0.5, 0.0);
            this.soundAt(level, at, Iridia.DEW.get(), 1.6f, 1.0f);
        }
    }

    // =====================================================================================
    // Treffer
    // =====================================================================================

    /** In diesen Augenblicken perlt alles an ihr ab. */
    public boolean untouchable() {
        return switch (this.act()) {
            case ENTER, LEAVE, SPIN, TEAR -> true;
            case HATCH -> this.actTicks < 60;
            default -> false;
        };
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        boolean absolute = source.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
        if (!absolute && (source.is(DamageTypeTags.IS_FALL) || source.is(net.minecraft.world.damagesource.DamageTypes.IN_WALL) || source.is(DamageTypeTags.IS_DROWNING)
                || source.getEntity() == this)) {
            return false;
        }
        if (!absolute && this.untouchable()) {
            if (source.getEntity() instanceof Player && this.tickCount % 4 == 0) {
                Vec3 h = this.head();
                level.sendParticles(ParticleTypes.ENCHANTED_HIT, h.x, h.y, h.z, 6, 0.8, 0.8, 0.8, 0.1);
            }
            return false;
        }
        IridiaAct act = this.act();
        if (act == IridiaAct.DAZED || act == IridiaAct.STUCK || act == IridiaAct.WEARY) {
            amount *= 1.5f;
        }
        boolean hit = super.hurtServer(level, source, amount);
        if (hit && !this.isDeadOrDying()) {
            float left = this.getHealth() / this.getMaxHealth();
            IridiaForm form = this.form();
            if (form == IridiaForm.CATERPILLAR && left <= form.to + 1.0e-4f) {
                this.caterpillar.leave(level);
            } else if (form == IridiaForm.CHRYSALIS && left <= form.to + 1.0e-4f) {
                this.chrysalis.broken(level);
            } else if (form == IridiaForm.BUTTERFLY) {
                this.butterfly.hurt(level, left);
            }
        }
        return hit;
    }

    /** Keine Gestalt lässt sich mit einem Schlag überspringen: Solange sie nicht an der Reihe ist, bleibt die Kraft der nächsten unberührt. */
    @Override
    public void setHealth(float health) {
        if (this.level() != null && !this.level().isClientSide() && this.parts != null && health < this.getHealth() && !this.lethal) {
            health = Math.max(health, this.form().to * this.getMaxHealth());
        }
        super.setHealth(health);
    }

    /** Der Falter ist aus der Hülle: zu früh ({@code early}) oder mit aller Kraft. */
    void hatched(boolean early) {
        this.butterfly.hatched(early);
    }

    /** Sofort in dieser Gestalt (für Prüfung und Vorführung). */
    public void leap(IridiaForm form) {
        if (this.form() != form) {
            this.become(form);
        }
        this.setHealth(Math.min(this.getHealth(), form.from * this.getMaxHealth()));
        this.showBar(true);
        this.act(form == IridiaForm.CHRYSALIS ? IridiaAct.HANG : IridiaAct.NONE);
    }

    /** Der Befehl /kill gilt auch für sie. */
    private boolean lethal;

    @Override
    public void kill(ServerLevel level) {
        this.lethal = true;
        super.kill(level);
    }

    // =====================================================================================
    // Ihr Ende
    // =====================================================================================

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (!this.dying && this.level() instanceof ServerLevel level) {
            this.dying = true;
            this.entityData.set(DATA_ACT, 0);
            this.bossBar.setProgress(0.0f);
            this.butterfly.end(level);
            level.getEntitiesOfClass(GlassFlitterEntity.class, this.getBoundingBox().inflate(90.0)).forEach(f -> f.scatter(level));
            this.voice(Iridia.DEATH.get(), 4.0f, 1.0f);
            if (this.getLastHurtByPlayer() != null) {
                this.setLastHurtByPlayer(this.getLastHurtByPlayer(), SHATTERS + 20);               // (sonst wäre vergessen, wer sie besiegt hat, bis ihre Beute fällt)
            }
            if (this.bound) {
                BossArenas.fallen(level, this.center());
            }
        }
    }

    /** Ihre Beute fällt erst aus den Scherben. */
    @Override
    protected void dropAllDeathLoot(ServerLevel level, DamageSource source) {
        this.fell = source;
    }

    /** Das Licht in ihren Flügeln flackert, sie sinkt – und zerspringt in tausend bunte Scherben. */
    @Override
    protected void tickDeath() {
        this.deathTime++;
        if (!(this.level() instanceof ServerLevel level)) {
            return;
        }
        double ground = this.bound ? this.middle().y + GiantMeadow.ground(this.getX() - this.middle().x, this.getZ() - this.middle().z) : this.getY();
        if (this.deathTime > 50 && this.deathTime < SHATTERS && this.form() == IridiaForm.BUTTERFLY) {
            this.setPos(this.getX(), Math.max(ground - 0.6, this.getY() - 0.07), this.getZ());
        }
        if (this.deathTime % 4 == 0) {
            Vec3 at = this.position().add(0.0, FLOATS, 0.0);
            level.sendParticles(this.petal(), at.x, at.y, at.z, 10, 3.0, 2.0, 3.0, 0.1);
        }
        if (this.deathTime == SHATTERS) {
            this.voice(Iridia.SHATTER.get(), 4.0f, 1.0f);
            this.shake(level, 1.2f, 24, 60.0);
            level.sendParticles(ParticleTypes.END_ROD, this.getX(), this.getY() + FLOATS, this.getZ(), 70, 1.5, 1.5, 1.5, 0.35);
            if (this.fell != null) {
                super.dropAllDeathLoot(level, this.fell);
                this.fell = null;
            }
        }
        if (this.deathTime >= DEATH_TICKS && !this.isRemoved()) {
            this.bossBar.removeAllPlayers();
            this.remove(RemovalReason.KILLED);
        }
    }

    @Override
    public void remove(RemovalReason reason) {
        super.remove(reason);
        this.bossBar.removeAllPlayers();
    }

    // =====================================================================================
    // Kleinigkeiten
    // =====================================================================================

    /** Ein Blütenblatt in einer der Farben der Wiese. */
    ParticleOptions petal() {
        return ColorParticleOption.create(ParticleTypes.TINTED_LEAVES, 0xFF000000 | PETALS[this.random.nextInt(PETALS.length)]);
    }

    void voice(SoundEvent sound, float volume, float pitch) {
        if (this.level() instanceof ServerLevel level) {
            this.soundAt(level, this.head(), sound, volume, pitch);
        }
    }

    void soundAt(ServerLevel level, Vec3 at, SoundEvent sound, float volume, float pitch) {
        level.playSound(null, at.x, at.y, at.z, sound, SoundSource.HOSTILE, volume, pitch);
    }

    void shake(ServerLevel level, float strength, int ticks, double range) {
        for (ServerPlayer player : level.players()) {
            double d = player.distanceTo(this);
            if (d < range) {
                ModNetwork.send(player, new ScreenShakePayload(strength * (float) (1.0 - d / range), ticks));
            }
        }
    }

    /** Trifft jemanden: Schaden, Stoß von {@code from} weg (waagerecht und nach oben). */
    boolean strike(ServerLevel level, LivingEntity victim, float damage, Vec3 from, double push, double up) {
        if (!fair(victim) || victim == this) {
            return false;
        }
        boolean hit = victim.hurtServer(level, this.damageSources().mobAttack(this), damage);
        if (hit) {
            Vec3 d = victim.position().subtract(from).multiply(1.0, 0.0, 1.0);
            d = d.lengthSqr() < 1.0e-4 ? this.ahead() : d.normalize();
            victim.setDeltaMovement(victim.getDeltaMovement().scale(0.3).add(d.x * push, up, d.z * push));
            victim.needsSync = true;
        }
        return hit;
    }

    /** Verdeckt etwas Hartes die Sicht von {@code from} auf ihn? */
    boolean covered(LivingEntity victim, Vec3 from) {
        Vec3 to = victim.getEyePosition();
        return this.level().clip(new net.minecraft.world.level.ClipContext(from, to, net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, this))
                .getType() != net.minecraft.world.phys.HitResult.Type.MISS;
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        BossBars.seen(this.bossBar, this, player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        this.bossBar.removePlayer(player);
    }

    /** Die Leiste erscheint erst, wenn der Kampf beginnt. */
    void showBar(boolean visible) {
        this.bossBar.setVisible(visible);
    }

    @Override
    public void checkDespawn() {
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
    protected void doPush(Entity entity) {
    }

    @Override
    protected void pushEntities() {
    }

    @Override
    public boolean canBeLeashed() {
        return false;
    }

    @Override
    protected boolean canRide(Entity vehicle) {
        return false;
    }

    @Override
    public boolean canUsePortal(boolean ignorePassenger) {
        return false;
    }

    @Override
    public boolean isPushedByFluid() {
        return false;
    }

    @Override
    public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    protected void checkFallDamage(double ya, boolean onGround, BlockState onState, BlockPos pos) {
    }

    @Override
    public boolean isIgnoringBlockTriggers() {
        return true;
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return switch (this.form()) {
            case CATERPILLAR -> this.act() == IridiaAct.NONE ? Iridia.CATERPILLAR_AMBIENT.get() : null;
            case CHRYSALIS -> null;
            case BUTTERFLY -> this.act() == IridiaAct.NONE ? Iridia.BUTTERFLY_AMBIENT.get() : null;
        };
    }

    @Override
    public int getAmbientSoundInterval() {
        return 110;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return switch (this.form()) {
            case CATERPILLAR -> Iridia.CATERPILLAR_HURT.get();
            case CHRYSALIS -> Iridia.CHRYSALIS_HURT.get();
            case BUTTERFLY -> Iridia.BUTTERFLY_HURT.get();
        };
    }

    @Override
    protected @Nullable SoundEvent getDeathSound() {
        return null;
    }

    @Override
    protected float getSoundVolume() {
        return 2.6f;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("Form", this.form().ordinal());
        output.putBoolean("Bound", this.bound);
        output.putLong("Center", this.center().asLong());
        output.putLong("Dew", this.burst);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.entityData.set(DATA_CENTER, BlockPos.of(input.getLongOr("Center", 0L)));
        this.bound = input.getBooleanOr("Bound", false);
        this.burst = input.getLongOr("Dew", 0L);
        IridiaForm form = IridiaForm.of(input.getIntOr("Form", 0));
        if (form != this.form()) {
            this.become(form);
        }
        if (form == IridiaForm.CHRYSALIS) {
            this.act(IridiaAct.HANG);
        }
    }
}
