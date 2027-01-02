package io.github.sirschrolli.kingdomsatwar.entity.realm.ruler;

import io.github.sirschrolli.kingdomsatwar.entity.boss.BossBars;
import io.github.sirschrolli.kingdomsatwar.entity.mind.Lessons;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmEnvoyEntity;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity;
import io.github.sirschrolli.kingdomsatwar.network.ModNetwork;
import io.github.sirschrolli.kingdomsatwar.network.ScreenShakePayload;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import io.github.sirschrolli.kingdomsatwar.war.Dynasty;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.RealmWar;
import io.github.sirschrolli.kingdomsatwar.war.Reign;
import io.github.sirschrolli.kingdomsatwar.war.RulerHead;
import io.github.sirschrolli.kingdomsatwar.war.WarriorRole;
import io.github.sirschrolli.kingdomsatwar.worldgen.realm.RealmCastlePiece;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BlocksAttacks;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Der Herrscher eines Reichs (seit 2.0 mit eigener Gestalt und eigener Kampfkunst): Er sitzt auf seinem Thron, bis ein Feind den Saal
 * betritt, erhebt sich und kämpft – jeder mit seiner Waffe und seinen Bewegungen ({@link RulerLook}, {@link RulerAttacks}). Er hält den
 * Abstand, den seine Waffe braucht, umkreist seinen Gegner, bestraft, wer im Kampf isst oder trinkt, durchbricht Schilde, hebt gegen
 * Schützen die Deckung und ruft seine Leute.
 *
 * <p><b>Standfestigkeit:</b> Jeder Treffer rüttelt an ihm; ist sie aufgebraucht, taumelt er und ist eine Weile offen. Wer den Schild
 * genau im letzten Augenblick hebt, lenkt den Hieb ab – das bringt ihn am schnellsten ins Wanken.
 *
 * <p><b>Zweite Phase:</b> Unter halber Kraft bricht seine Rüstung: Er hält weniger aus, schlägt aber schneller und mit neuen Attacken zu.
 */
public class RealmLordEntity extends RealmWarriorEntity {
    /** Laufende Bewegung: unten ihre Nummer + 1 (0: keine), darüber ein Zähler, damit auch dieselbe Bewegung neu beginnt. */
    private static final EntityDataAccessor<Integer> DATA_MOVE = SynchedEntityData.defineId(RealmLordEntity.class, EntityDataSerializers.INT);
    /** 1: heil, 2: die Rüstung ist gebrochen. */
    private static final EntityDataAccessor<Byte> DATA_PHASE = SynchedEntityData.defineId(RealmLordEntity.class, EntityDataSerializers.BYTE);
    /** Standfestigkeit in Hundertsteln (für die Bossleiste). */
    private static final EntityDataAccessor<Byte> DATA_POISE = SynchedEntityData.defineId(RealmLordEntity.class, EntityDataSerializers.BYTE);
    /** Der wievielte seiner Familie er ist (0: der erste). */
    private static final EntityDataAccessor<Byte> DATA_REIGN = SynchedEntityData.defineId(RealmLordEntity.class, EntityDataSerializers.BYTE);
    /** Wie es um ihn steht: {@link #FREE} … {@link #JAILED}. */
    private static final EntityDataAccessor<Byte> DATA_FATE = SynchedEntityData.defineId(RealmLordEntity.class, EntityDataSerializers.BYTE);
    /** Er herrscht und kämpft. */
    public static final int FREE = 0;
    /** Besiegt: Er kniet und wartet auf sein Urteil. */
    public static final int KNEELS = 1;
    /** Begnadigt: Er steht auf und verneigt sich. */
    public static final int SPARED = 2;
    /** Abgesetzt: Er steht auf und geht fort. */
    public static final int LEAVES = 3;
    /** Gefesselt, an der Kette dessen, der ihn führt. */
    public static final int BOUND = 4;
    /** Im Kerker, auf seiner Pritsche. */
    public static final int JAILED = 5;
    /** Statthalter in seiner eigenen, eroberten Burg (seit Teil 10): Er steht neben dem Thron und wartet auf Befehle. */
    public static final int SERVES = 6;
    /** So lange (Ticks) wartet er auf sein Urteil, ehe er sich davonmacht. */
    public static final int PATIENCE = 3600;
    /** So lange (Ticks) bleibt ein Gefesselter ohne Kette stehen. */
    private static final int LOOSE = 2400;
    /** Kehrt er zurück, hat er so viel mehr Leben und schlägt so viel härter zu (je Rückkehr, höchstens dreimal). */
    private static final double GRUDGE_LIFE = 0.15;
    private static final float GRUDGE_MIGHT = 0.08f;
    public static final int MAX_GRUDGE = 3;
    /** Unter diesem Anteil der Lebenskraft bricht die Rüstung. */
    public static final float BREAK_AT = 0.5f;
    /** So lange (Ticks) dauert sein Sterben. */
    public static final int DEATH_TICKS = 62;
    /** Rüstung, solange sie hält – und danach. */
    private static final double ARMOR = 12.0;
    private static final double TOUGHNESS = 4.0;
    private static final double ARMOR_BROKEN = 4.0;
    /** Taumelt er, trifft es ihn so viel härter. */
    public static final float STAGGER_WEAKNESS = 1.5f;
    /** So lange ohne Gegner, dann setzt er sich – und dann ist er wieder ganz der Alte. */
    private static final int SIT_AFTER = 80;
    private static final int RECOVER_AFTER = 700;
    /** Wer den Schild erst so kurz (Ticks) vor dem Hieb gehoben hat, lenkt ihn ab. */
    private static final int PARRY_WINDOW = 10;
    /** So lange (Ticks) nach einer abgefangenen Klinge oder einem Ausweichschritt gelingt ihm keiner mehr. */
    private static final int GUARD_REST = 44;
    private static final int EVADE_REST = 95;
    /** So selten zuckt er sichtbar zusammen, so selten droht er. */
    private static final int FLINCH_REST = 24;
    private static final int TAUNT_REST = 460;

    private final ServerBossEvent bar = new ServerBossEvent(Mth.createInsecureUUID(this.random), Component.empty(), BossEvent.BossBarColor.RED,
            BossEvent.BossBarOverlay.PROGRESS);
    private int sequence;
    private RulerTimes.@Nullable Move move;
    private @Nullable RulerAttack attack;
    private int moveTick;
    /** Eine Bewegung, die ihn zu nichts verpflichtet (zusammenzucken, drohen, mit der Waffe spielen): Er kann jederzeit zuschlagen. */
    private boolean soft;
    /** In diesem Tick bestimmt die Attacke seinen Weg ganz genau. */
    private boolean steered;
    private int lastGuard = -1000;
    private int lastEvade = -1000;
    private int lastFlinch = -1000;
    private int lastTaunt = -200;
    private final Set<UUID> struck = new HashSet<>();
    private final Map<String, Long> ready = new HashMap<>();
    private String lastAttack = "";
    private int pause = 10;
    private float poise = -1.0f;
    private int poiseRest;
    // was er in diesem Kampf über seinen Gegner lernt
    private int hits;
    private int lastHit = -1000;
    private int arrows;
    private int lastArrow = -1000;
    // Schritte
    private int strafe = 1;
    private int strafeTicks;
    private int repath;
    // Sprung
    private Vec3 leapFrom = Vec3.ZERO;
    private Vec3 leapTo = Vec3.ZERO;
    private double leapHeight;
    private int leapTicks;
    private int leapTick;
    /** Merker der laufenden Attacke: Richtung eines Satzes, abgewehrte Schläge, eine Stelle am Boden. */
    public Vec3 heading = Vec3.ZERO;
    public Vec3 mark = Vec3.ZERO;
    public int blocked;
    /** Wer an seiner Klinge hängt. */
    public @Nullable UUID caught;
    // Thron
    private boolean seated;
    private int calm;
    private long seatTried = Long.MIN_VALUE / 2;
    // Befehle
    private long orderAt;
    private int guardsCalled;
    // wer er ist (gemerkt; ohne Anfangswert, weil schon der Bau des Wesens danach fragt)
    private @Nullable RulerHead head;
    private RulerLook look;
    // besiegt (siehe Dynasty)
    private int fateTicks;
    private int alone;
    private int grudge;
    private @Nullable UUID victor;
    private @Nullable BlockPos ledger;
    private long jailedAt;
    /** Für Tests: nur wer so nah ist, wird getroffen. */
    private double confine = Double.MAX_VALUE;
    private int clientMoveStart;

    public RealmLordEntity(EntityType<? extends RealmWarriorEntity> type, Level level) {
        super(type, level, WarriorRole.LORD);
        this.goalSelector.addGoal(0, new FateGoal());
        this.rank();
        this.setHealth(this.getMaxHealth());
    }

    // =====================================================================================
    // Gestalt und Rang
    // =====================================================================================

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_MOVE, 0);
        builder.define(DATA_PHASE, (byte) 1);
        builder.define(DATA_POISE, (byte) 100);
        builder.define(DATA_REIGN, (byte) 0);
        builder.define(DATA_FATE, (byte) FREE);
    }

    /** Wer er ist: der erste Herrscher seines Reichs oder ein Erbe. */
    public RulerHead head() {
        Realm realm = this.realm();
        int reign = this.entityData.get(DATA_REIGN);
        if (this.head == null || this.head.realm() != realm || this.head.reign() != reign) {
            this.head = new RulerHead(realm, reign);
            this.look = this.head.look();
        }
        return this.head;
    }

    public RulerLook look() {
        this.head();
        return this.look;
    }

    @Override
    public Component rulerName() {
        return this.head().name();
    }

    /** Der wievielte Herrscher er ist und wie oft er schon stärker zurückkam. */
    public void setHead(int reign, int grudge) {
        this.entityData.set(DATA_REIGN, (byte) Mth.clamp(reign, 0, RulerHead.LAST));
        this.grudge = Mth.clamp(grudge, 0, MAX_GRUDGE);
        this.rank();
    }

    public int grudge() {
        return this.grudge;
    }

    @Override
    public void setRealm(Realm realm) {
        super.setRealm(realm);
        this.rank();
    }

    /** Leben, Rüstung und Standfestigkeit nach seinem Rang (verwundet bleibt verwundet). */
    private void rank() {
        AttributeInstance health = this.getAttribute(Attributes.MAX_HEALTH);
        double life = RulerLook.life(this.realm().kind()) * (1.0 + GRUDGE_LIFE * this.grudge);
        if (health != null && health.getBaseValue() != life) {
            float share = this.getHealth() / Math.max(1.0f, this.getMaxHealth());
            health.setBaseValue(life);
            this.setHealth(share >= 0.999f ? this.getMaxHealth() : Math.max(1.0f, share * this.getMaxHealth()));
        }
        boolean whole = this.phase() == 1;
        this.base(Attributes.ARMOR, whole ? ARMOR : ARMOR_BROKEN);
        this.base(Attributes.ARMOR_TOUGHNESS, whole ? TOUGHNESS : 0.0);
        this.base(Attributes.KNOCKBACK_RESISTANCE, 0.95);
        if (this.bar != null) {
            RulerHead head = this.head();
            this.bar.setName(head.great() ? Component.translatable("boss.kingdomsatwar.ruler_" + head.look().id())
                    : Component.translatable("boss.kingdomsatwar.ruler_" + this.realm().kind().id() + ".named", head.name()));
            this.bar.setColor(this.realm().barColor());
        }
    }

    private void base(net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attribute, double value) {
        AttributeInstance instance = this.getAttribute(attribute);
        if (instance != null) {
            instance.setBaseValue(value);
        }
    }

    /** 1: seine Rüstung hält, 2: sie ist gebrochen. */
    public int phase() {
        return this.entityData.get(DATA_PHASE);
    }

    public boolean isBroken() {
        return this.phase() == 2;
    }

    /** Wie viel Standfestigkeit er noch hat (0 bis 1). */
    public float poiseShare() {
        return this.entityData.get(DATA_POISE) / 100.0f;
    }

    /** Taumelt er gerade? (Auch der Zuschauer weiß es.) */
    public boolean isReeling() {
        return this.moveNumber() >= 0 && this.moveNumber() == this.look().moves().number("taumelt");
    }

    // =====================================================================================
    // Bewegungen (auch für das Bild)
    // =====================================================================================

    /** Nummer der laufenden Bewegung (−1: keine) und ihr Beginn (nur zum Unterscheiden zweier gleicher). */
    public int moveNumber() {
        return (this.entityData.get(DATA_MOVE) & 0xFF) - 1;
    }

    public int moveSequence() {
        return this.entityData.get(DATA_MOVE) >> 8;
    }

    public float moveTime(float partialTicks) {
        return this.tickCount - this.clientMoveStart + partialTicks;
    }

    /** Führt er eine Bewegung aus (oder sitzt), steht der Leib so, wie er es will – sonst drehte ihn Minecraft langsam seinem Kopf nach. */
    @Override
    protected BodyRotationControl createBodyControl() {
        return new BodyRotationControl(this) {
            @Override
            public void clientTick() {
                RealmLordEntity lord = RealmLordEntity.this;
                if (lord.moveNumber() >= 0) {
                    lord.yBodyRot = lord.getYRot();
                    lord.yHeadRot = Mth.rotateIfNecessary(lord.yHeadRot, lord.yBodyRot, 65.0f);
                } else {
                    super.clientTick();
                }
            }
        };
    }

    /** Während einer Bewegung trägt ihn nur die Bewegung selbst (kein Schritt aus der Wegfindung dazwischen); sitzend gar nichts. */
    @Override
    public void travel(Vec3 input) {
        if (this.seated && this.plays("sitzt")) {
            this.setDeltaMovement(Vec3.ZERO);
            return;
        }
        super.travel(this.move != null && this.fate() != BOUND ? Vec3.ZERO : input);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (DATA_MOVE.equals(key)) {
            this.clientMoveStart = this.tickCount;
        }
    }

    private void play(String clip) {
        RulerTimes.Table table = this.look().moves();
        this.move = table.get(clip);
        this.moveTick = 0;
        this.soft = false;
        this.steered = false;
        this.sequence = this.sequence + 1 & 0xFFFF;
        this.entityData.set(DATA_MOVE, this.sequence << 8 | table.number(clip) + 1);
    }

    /** Er reckt die Waffe in die Höhe (wenn er siegreich in seine Burg einzieht, {@link io.github.sirschrolli.kingdomsatwar.war.fall.Takeover}). */
    public void exults() {
        this.gesture("siegt");
    }

    /** Spielt eine Bewegung, aus der heraus er jederzeit zuschlagen kann; {@code clip} ohne die 2 der zweiten Phase. */
    private void gesture(String clip) {
        String name = this.isBroken() && this.look().moves().has(clip + "2") ? clip + "2" : clip;
        if (!this.look().moves().has(name)) {
            return;
        }
        this.navigation.stop();
        this.attack = null;
        this.play(name);
        this.soft = true;
    }

    private void rest() {
        this.move = null;
        this.attack = null;
        this.soft = false;
        this.caught = null;
        this.sequence = this.sequence + 1 & 0xFFFF;
        this.entityData.set(DATA_MOVE, this.sequence << 8);
        this.leapTicks = 0;
        this.setNoGravity(false);
    }

    public @Nullable String moveName() {
        return this.move == null ? null : this.move.name();
    }

    private boolean plays(String clip) {
        return this.move != null && this.move.name().equals(clip);
    }

    public int moveTick() {
        return this.moveTick;
    }

    // =====================================================================================
    // Jeder Tick
    // =====================================================================================

    @Override
    protected void lordTick(ServerLevel level) {
        this.tickBar(level);
        this.tickPoise();
        LivingEntity target = this.getTarget();
        if (this.seated) {
            this.tickSeat(level, target);
            return;
        }
        if (this.move != null) {
            this.tickLeap();
            this.tickMove(level);
            // droht oder zuckt er nur, kann der nächste Hieb schon kommen
            if (this.move != null && this.soft && target != null && target.isAlive() && --this.pause <= 0 && !this.plays("siegt")) {
                RulerAttack next = this.choose(level, this.judge(level, target, this.flat(target)));
                if (next != null) {
                    this.start(level, next);
                }
            }
            return;
        }
        if (target == null || !target.isAlive()) {
            this.calmDown(level);
            return;
        }
        this.calm = 0;
        if (this.phase() == 1 && this.getHealth() < this.getMaxHealth() * BREAK_AT) {
            this.shatter();
            return;
        }
        this.fight(level, target);
    }

    private void tickBar(ServerLevel level) {
        this.bar.setProgress(Mth.clamp(this.getHealth() / this.getMaxHealth(), 0.0f, 1.0f));
        if (this.tickCount % 10 != 0) {
            return;
        }
        boolean fighting = this.getTarget() != null || this.move != null && this.attack != null;
        for (ServerPlayer player : level.players()) {
            boolean close = fighting && BossBars.near(this, player) && player.distanceToSqr(this) < 40.0 * 40.0;
            if (close) {
                BossBars.seen(this.bar, this, player);
            } else if (this.calm > 40) {
                this.bar.removePlayer(player);
            }
        }
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        this.bar.removePlayer(player);
    }

    @Override
    public void remove(RemovalReason reason) {
        super.remove(reason);
        this.bar.removeAllPlayers();
    }

    private void tickPoise() {
        float full = this.look().poise() * (this.isBroken() ? 1.25f : 1.0f);
        if (this.poise < 0.0f) {
            this.poise = full;
        }
        if (this.poiseRest > 0) {
            this.poiseRest--;
        } else if (this.poise < full) {
            this.poise = Math.min(full, this.poise + full / 160.0f);
        }
        int share = this.isStaggered() ? 0 : Mth.clamp(Math.round(100.0f * this.poise / full), 0, 100);
        int told = this.entityData.get(DATA_POISE);
        if (share != told && (Math.abs(share - told) > 1 || share == 0 || share == 100)) {
            this.entityData.set(DATA_POISE, (byte) share);
        }
        if (this.tickCount - this.lastHit > 70) {
            this.hits = 0;
        }
        if (this.tickCount - this.lastArrow > 200) {
            this.arrows = 0;
        }
    }

    /** Kein Feind mehr: zurück zum Thron; nach einer Weile sind Wunden versorgt und die Rüstung gerichtet. */
    private void calmDown(ServerLevel level) {
        this.calm++;
        if (this.calm == RECOVER_AFTER && !level.isClientSide()) {
            this.setHealth(this.getMaxHealth());
            this.guardsCalled = 0;
            if (this.phase() != 1) {
                this.entityData.set(DATA_PHASE, (byte) 1);
                this.rank();
            }
        }
        // (wer gerade erst geladen wurde, sitzt fast sofort: So findet ihn, wer in den Saal kommt, auf dem Thron)
        boolean rested = this.calm > SIT_AFTER || this.tickCount < 1200 && this.calm > 20;
        if (rested && this.raid() == null && this.castle() != null && level.getGameTime() - this.seatTried > 60) {
            this.seatTried = level.getGameTime();
            if (this.sitDown(level)) {
                return;
            }
        }
        // steht er nur herum, lässt er die Waffe spielen
        if (this.calm > 60 && this.navigation.isDone() && this.getDeltaMovement().horizontalDistanceSqr() < 1.0e-3 && this.random.nextInt(240) == 0) {
            this.gesture("waffenspiel");
        }
    }

    // =====================================================================================
    // Der Thron
    // =====================================================================================

    /** Setzt sich auf seinen Thron, wenn er nah genug steht und der Thron noch da ist. */
    public boolean sitDown(ServerLevel level) {
        RealmCastlePiece piece = RealmWar.castleAt(level, this.blockPosition());
        if (piece == null || piece.realm() != this.realm()) {
            return false;
        }
        BlockPos throne = piece.world(piece.plan().throne());
        return this.sitOn(level, throne, piece.rotation().rotate(Direction.SOUTH));
    }

    /** Setzt sich auf die Treppe {@code throne}, mit Blick nach {@code facing}. */
    public boolean sitOn(ServerLevel level, BlockPos throne, Direction facing) {
        if (!(level.getBlockState(throne).getBlock() instanceof StairBlock) || this.distanceToSqr(Vec3.atCenterOf(throne)) > 5.0 * 5.0) {
            return false;
        }
        Vec3 seat = Vec3.atBottomCenterOf(throne).add(facing.getStepX() * 0.36, 0.5, facing.getStepZ() * 0.36);
        float yaw = facing.toYRot();
        this.navigation.stop();
        this.snapTo(seat.x, seat.y, seat.z, yaw, 0.0f);
        this.setYBodyRot(yaw);
        this.setYHeadRot(yaw);
        this.setDeltaMovement(Vec3.ZERO);
        this.setNoGravity(true);
        this.seated = true;
        this.play("sitzt");
        return true;
    }

    public boolean isSeated() {
        return this.seated;
    }

    private void tickSeat(ServerLevel level, @Nullable LivingEntity target) {
        this.navigation.stop();
        this.setDeltaMovement(Vec3.ZERO);
        if (this.plays("sitzt")) {
            this.calm++;
            if (this.calm == RECOVER_AFTER) {
                this.setHealth(this.getMaxHealth());
                this.guardsCalled = 0;
                if (this.phase() != 1) {
                    this.entityData.set(DATA_PHASE, (byte) 1);
                    this.rank();
                }
            }
            if (target != null && target.isAlive()) {
                this.calm = 0;
                this.play("erhebt");
                this.sound(ModSounds.SOLDIER_WARCRY.get(), 1.2f, 0.8f * this.look().pitch());
            }
            return;
        }
        // er erhebt sich: ein Schritt vom Thron herunter
        int t = this.moveTick++;
        RulerTimes.Move rise = this.move;
        if (rise == null) {
            this.seated = false;
            this.setNoGravity(false);
            return;
        }
        float[] at = rise.at("rise");
        if (at.length > 0 && t >= at[0]) {
            this.setNoGravity(false);
            float step = rise.step(t) * this.look().scale();
            Vec3 f = this.forward();
            this.setDeltaMovement(f.x * step, Math.min(0.0, this.getDeltaMovement().y) - 0.08, f.z * step);
        }
        if (t + 1 >= rise.length()) {
            this.seated = false;
            this.setNoGravity(false);
            this.pause = 6;
            this.rest();
        }
    }

    // =====================================================================================
    // Kämpfen: wählen, führen, treffen
    // =====================================================================================

    private void fight(ServerLevel level, LivingEntity target) {
        double distance = this.flat(target);
        if (this.pause > 0 && !Lessons.pounces(this, target)) {
            this.pause--;
            this.footwork(target, distance);
            return;
        }
        RulerAttack.Situation now = this.judge(level, target, distance);
        if (level.getGameTime() > this.orderAt && distance < 26.0 && RulerOrders.give(this, level, target, now)) {
            this.orderAt = level.getGameTime() + 520 + this.random.nextInt(260);
            return;
        }
        RulerAttack next = this.choose(level, now);
        if (next != null) {
            this.start(level, next);
        } else if (distance > 7.0 && distance < 22.0 && now.seen() && this.tickCount - this.lastTaunt > TAUNT_REST && this.random.nextInt(24) == 0) {
            this.lastTaunt = this.tickCount;
            this.turnTo(target.position(), 90.0f);
            this.pause = 16;
            this.gesture("droht");
            this.sound(ModSounds.SOLDIER_WARCRY.get(), 1.5f, 0.72f * this.look().pitch());
        } else {
            this.footwork(target, distance);
        }
    }

    /** Wie es um den Kampf steht. */
    private RulerAttack.Situation judge(ServerLevel level, LivingEntity target, double distance) {
        int foes = 0;
        for (LivingEntity other : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(4.5, 2.0, 4.5), this::canStrike)) {
            if (this.flat(other) < 4.8) {
                foes++;
            }
        }
        boolean blocking = target.isBlocking();
        ItemStack held = target.getMainHandItem();
        boolean shooting = held.getItem() instanceof BowItem || held.getItem() instanceof CrossbowItem;
        boolean busy = target.isUsingItem() && !blocking && !shooting;
        Vec3 away = target.getDeltaMovement();
        Vec3 to = target.position().subtract(this.position());
        boolean fleeing = distance > 4.0 && away.x * to.x + away.z * to.z > 0.12 * distance;
        return new RulerAttack.Situation(distance, this.angleTo(target), target.getY() - this.getY(), foes, blocking, busy, shooting, fleeing, this.hits,
                this.arrows, level.canSeeSky(this.blockPosition().above(2)), this.hasLineOfSight(target));
    }

    private @Nullable RulerAttack choose(ServerLevel level, RulerAttack.Situation now) {
        long time = level.getGameTime();
        double sum = 0.0;
        List<RulerAttack> pool = RulerAttacks.of(this.look());
        double[] wish = new double[pool.size()];
        for (int i = 0; i < wish.length; i++) {
            RulerAttack attack = pool.get(i);
            if (this.ready.getOrDefault(attack.clip(), 0L) > time || !now.seen()) {
                continue;
            }
            wish[i] = attack.wish(now, this.phase()) * (attack.clip().equals(this.lastAttack) ? 0.3 : 1.0) * Lessons.liking(this, attack.clip());
            sum += wish[i];
        }
        if (sum <= 0.0) {
            return null;
        }
        double pick = this.random.nextDouble() * sum;
        for (int i = 0; i < wish.length; i++) {
            pick -= wish[i];
            if (wish[i] > 0.0 && pick <= 0.0) {
                return pool.get(i);
            }
        }
        return null;
    }

    /** Beginnt eine Attacke. */
    public void start(ServerLevel level, RulerAttack attack) {
        this.navigation.stop();
        this.setDeltaMovement(0.0, this.getDeltaMovement().y, 0.0);
        this.leapTicks = 0;
        this.setNoGravity(false);
        Lessons.begin(this, attack.clip());
        this.attack = attack;
        this.lastAttack = attack.clip();
        this.ready.put(attack.clip(), level.getGameTime() + Math.round(attack.cooldown() * (this.isBroken() ? 0.7f : 1.0f)));
        this.struck.clear();
        this.blocked = 0;
        this.play(attack.clip());
        LivingEntity target = this.getTarget();
        this.heading = target == null ? this.forward() : this.toward(target.position());
        attack.begin().run(this, level, 0);
    }

    /** Beginnt eine Attacke nach ihrem Namen (für Folgen, Tests und Vorführungen). Gibt es sie nicht: {@code false}. */
    public boolean start(ServerLevel level, String clip) {
        for (RulerAttack attack : RulerAttacks.of(this.look())) {
            if (attack.clip().equals(clip)) {
                if (this.seated) {
                    this.seated = false;
                    this.setNoGravity(false);
                }
                this.start(level, attack);
                return true;
            }
        }
        return false;
    }

    /** Kennt er diese Attacke in seiner jetzigen Phase? */
    private boolean may(String clip) {
        for (RulerAttack attack : RulerAttacks.of(this.look())) {
            if (attack.clip().equals(clip)) {
                return attack.in(this.phase());
            }
        }
        return false;
    }

    private void tickMove(ServerLevel level) {
        RulerTimes.Move move = this.move;
        if (move == null) {
            return;
        }
        int t = this.moveTick++;
        LivingEntity target = this.getTarget();
        RulerAttack attack = this.attack;
        if (attack != null) {
            if (target != null && t < attack.track()) {
                this.turnTo(target.position(), attack.turn() * (this.isBroken() ? 1.15f : 1.0f));
            }
            for (float hit : move.at("hit")) {
                if (Math.round(hit) - 3 == t) {
                    this.sound(this.look().swing(), 1.5f, this.look().pitch() * (0.94f + this.random.nextFloat() * 0.12f));
                }
            }
            for (String mark : attack.marks()) {
                float[] at = move.at(mark);
                RulerAttack.Effect effect = attack.effect(mark);
                for (int i = 0; i < at.length; i++) {
                    if (Math.round(at[i]) == t && effect != null) {
                        effect.run(this, level, i);
                        if (this.move != move) {
                            return;
                        }
                    }
                }
            }
            attack.each().run(this, level, t);
            if (this.move != move) {
                return;
            }
            if (target != null && target.isAlive()) {
                for (RulerAttack.Follow follow : attack.follows()) {
                    if (t == follow.at() && this.may(follow.clip()) && this.random.nextFloat() < follow.chance() && this.flat(target) < 6.0
                            && this.start(level, follow.clip())) {
                        return;
                    }
                }
            }
        } else if (this.special(level, move, t)) {
            return;
        }
        if (move.loop()) {
            return;
        }
        if (this.steered) {
            this.steered = false;
        } else if (this.leapTicks == 0) {
            float step = move.step(t) * this.look().scale();
            Vec3 v = this.getDeltaMovement();
            if (Math.abs(step) > 1.0e-4f) {
                Vec3 f = this.forward();
                this.setDeltaMovement(f.x * step, v.y, f.z * step);
            } else {
                this.setDeltaMovement(v.x * 0.6, v.y, v.z * 0.6);
            }
        }
        if (t + 1 >= move.length()) {
            this.pause = attack == null ? Math.min(4, Math.max(0, this.pause)) : Math.round(attack.pause() * (this.isBroken() ? 0.55f : 1.0f)) + this.random.nextInt(5);
            this.rest();
        }
    }

    /** Bewegungen, die keine Attacken sind: Rüstungsbruch, Taumeln, Abwehr. Gibt {@code true} zurück, wenn schon alles getan ist. */
    private boolean special(ServerLevel level, RulerTimes.Move move, int t) {
        if (move.name().equals("bruch")) {
            float[] at = move.at("break");
            if (at.length > 0 && Math.round(at[0]) == t) {
                this.entityData.set(DATA_PHASE, (byte) 2);
                this.rank();
                RulerAttacks.shattered(this, level);
            }
        } else if (move.name().startsWith("ausweichen_")) {
            if (t < 6) {
                Vec3 f = this.forward();
                double push = 0.46 - 0.05 * t;
                this.steer(switch (move.name().charAt(11)) {
                    case 'l' -> new Vec3(f.z * push, 0.0, -f.x * push);
                    case 'r' -> new Vec3(-f.z * push, 0.0, f.x * push);
                    default -> f.scale(-push);
                });
            }
            if (this.getTarget() != null) {
                this.turnTo(this.getTarget().position(), 14.0f);
            }
        }
        for (float clang : move.at("clang")) {
            if (Math.round(clang) == t) {
                this.sound(this.look().shielded() ? SoundEvents.SHIELD_BLOCK.value() : ModSounds.PHASMOR_SWING.get(), 1.6f, this.look().shielded() ? 0.6f : 1.5f);
                RulerAttacks.sparks(this, level, 0.9);
            }
        }
        for (float thump : move.at("thump")) {
            if (Math.round(thump) == t) {
                this.sound(SoundEvents.PLAYER_ATTACK_STRONG, 1.4f, 0.6f);
            }
        }
        for (float roar : move.at("roar")) {
            if (Math.round(roar) == t) {
                this.cry(2.4f, 0.7f);
            }
        }
        return false;
    }

    /** Weicht er gerade aus (rollt er unter dem Hieb hindurch, steht er mitten in seinem Rauch), trifft ihn nichts. */
    private boolean untouchable() {
        String clip = this.moveName();
        return clip != null && (clip.startsWith("ausweichen_") && this.moveTick < 7 || clip.equals("rolle") && this.moveTick < 11
                || clip.startsWith("rauch") && this.moveTick > 5);
    }

    /**
     * Fängt er einen Schlag von vorn im letzten Augenblick ab, oder ist er schon nicht mehr da? Nur wenn er gerade nichts anderes tut, und
     * nie zweimal kurz hintereinander: Harald hält den Schild dagegen, die anderen treten eher zur Seite.
     */
    private boolean avoids(ServerLevel level, DamageSource source, boolean arrow, float amount) {
        if (this.move != null && !this.soft || this.seated || source.getDirectEntity() == null || !(source.getEntity() instanceof LivingEntity attacker) || attacker == this
                || !this.canStrike(attacker) || source.getDirectEntity().distanceToSqr(this) > 100.0 || !this.fromFront(source, 0.25)) {
            return false;
        }
        RulerLook look = this.look();
        if (this.tickCount - this.lastEvade > EVADE_REST && this.random.nextFloat() < look.evade()) {
            this.lastEvade = this.tickCount;
            String way = arrow || this.random.nextInt(4) > 0 ? this.random.nextBoolean() ? "ausweichen_l" : "ausweichen_r" : "ausweichen_h";
            this.gesture(way);
            this.pause = 7;
            this.sound(SoundEvents.PLAYER_ATTACK_SWEEP, 0.9f, 0.7f);
            return true;
        }
        if (this.tickCount - this.lastGuard > GUARD_REST && this.random.nextFloat() < look.guard()) {
            this.lastGuard = this.tickCount;
            this.gesture("blockt");
            this.pause = 5;
            if (this.look().shielded() && !this.isBroken()) {
                this.sound(SoundEvents.SHIELD_BLOCK.value(), 1.4f, 0.7f);
            } else {
                this.sound(SoundEvents.ANVIL_LAND, 0.35f, 1.8f);
                this.sound(ModSounds.PHASMOR_SWING.get(), 1.0f, 1.4f);
            }
            RulerAttacks.sparks(this, level, 0.95);
            RulerAttacks.bounce(source, arrow);
            this.poise -= Math.min(26.0f, amount) * 0.35f;
            this.poiseRest = 60;
            if (this.poise <= 0.0f) {
                this.stagger();
            }
            return true;
        }
        return false;
    }

    /** Er zuckt zusammen – in die Richtung, aus der es ihn traf (nur zu sehen, es hält ihn nicht auf). */
    private void flinch(DamageSource source, float amount) {
        Vec3 from = source.getSourcePosition();
        if (this.move != null || amount < 3.0f || this.tickCount - this.lastFlinch < FLINCH_REST) {
            return;
        }
        this.lastFlinch = this.tickCount;
        float side = from == null ? 0.0f : this.sideOf(from);
        this.gesture("getroffen_" + (Math.abs(side) <= 50.0f ? "vorn" : Math.abs(side) >= 130.0f ? "hinten" : side > 0.0f ? "links" : "rechts"));
        this.pause = Math.min(this.pause, 5);
    }

    /** Sein Gegner liegt am Boden: Er hebt die Waffe. */
    @Override
    public boolean killedEntity(ServerLevel level, LivingEntity entity, DamageSource source) {
        boolean result = super.killedEntity(level, entity, source);
        if (entity instanceof Player && this.isAlive() && !this.seated) {
            this.attack = null;
            this.leapTicks = 0;
            this.setNoGravity(false);
            this.gesture("siegt");
            this.sound(ModSounds.SOLDIER_WARCRY.get(), 2.0f, 0.7f * this.look().pitch());
        }
        return result;
    }

    /** Die Rüstung bricht: die zweite Phase beginnt. */
    public void shatter() {
        this.navigation.stop();
        this.attack = null;
        this.poise = -1.0f;
        this.play("bruch");
        this.sound(ModSounds.ROBBER_KNIGHT_HURT.get(), 2.0f, 0.8f * this.look().pitch());
    }

    /** Für Tests und Vorführungen: gleich die zweite Phase (ohne den Bruch). */
    public void forcePhase(int phase) {
        this.entityData.set(DATA_PHASE, (byte) Mth.clamp(phase, 1, 2));
        this.rank();
    }

    /** Für Vorführungen: spielt eine Bewegung, die keine Attacke ist. */
    public void perform(String clip) {
        this.attack = null;
        this.seated = false;
        this.setNoGravity(false);
        this.play(clip);
    }

    /** Er taumelt: eine Weile offen, jeder Treffer zählt mehr. */
    public void stagger() {
        this.navigation.stop();
        this.attack = null;
        this.leapTicks = 0;
        this.setNoGravity(false);
        this.poise = -1.0f;
        this.play("taumelt");
        this.sound(ModSounds.ROBBER_KNIGHT_HURT.get(), 1.8f, 0.9f * this.look().pitch());
        if (this.level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.CRIT, this.getX(), this.getY(0.7), this.getZ(), 24, 0.5, 0.6, 0.5, 0.3);
        }
    }

    public boolean isStaggered() {
        return this.plays("taumelt");
    }

    /** Seine Attacke wird abgebrochen (abgelenkt), er fängt sich. */
    public void interrupt(int pause) {
        this.pause = pause;
        this.rest();
    }

    // =====================================================================================
    // Schritte
    // =====================================================================================

    /** Heran, wenn er zu weit weg ist; sonst umkreist er den Gegner in dem Abstand, den seine Waffe braucht. */
    private void footwork(LivingEntity target, double distance) {
        RulerLook look = this.look();
        double want = look.distance();
        if (distance > want + 0.9 || !this.hasLineOfSight(target)) {
            boolean run = distance > (this.isBroken() ? 4.5 : 6.5);
            double speed = this.speed(run ? look.run() : look.walk());
            if (--this.repath <= 0 || this.navigation.isDone()) {
                this.repath = 6;
                this.navigation.moveTo(target, speed);
            } else {
                this.navigation.setSpeedModifier(speed);
            }
            return;
        }
        this.navigation.stop();
        if (--this.strafeTicks <= 0) {
            this.strafeTicks = 25 + this.random.nextInt(45);
            this.strafe = this.random.nextBoolean() ? 1 : -1;
        }
        float ahead = distance > want + 0.3 ? 0.45f : distance < want - 0.7 ? -0.5f : 0.0f;
        this.getMoveControl().strafe(ahead, this.strafe * 0.5f);
        this.turnTo(target.position(), look.turn());
    }

    /** Der Faktor für die Wegfindung, mit dem er so schnell geht (Blöcke je Tick). */
    public double speed(double blocksPerTick) {
        double base = Math.max(0.05, this.getAttributeValue(Attributes.MOVEMENT_SPEED));
        return Math.sqrt(blocksPerTick * (this.isBroken() ? 1.12 : 1.0) / 2.16) / base;
    }

    /** Er dreht sich höchstens {@code max} Grad zu dieser Stelle. */
    public void turnTo(Vec3 to, float max) {
        double dx = to.x - this.getX();
        double dz = to.z - this.getZ();
        if (dx * dx + dz * dz < 1.0e-4) {
            return;
        }
        float want = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0f;
        float yaw = Mth.approachDegrees(this.getYRot(), want, max);
        this.setYRot(yaw);
        this.setYBodyRot(yaw);
        this.setYHeadRot(yaw);
    }

    public Vec3 forward() {
        float yaw = this.getYRot() * Mth.DEG_TO_RAD;
        return new Vec3(-Mth.sin(yaw), 0.0, Mth.cos(yaw));
    }

    public Vec3 toward(Vec3 to) {
        Vec3 dir = to.subtract(this.position()).multiply(1.0, 0.0, 1.0);
        return dir.lengthSqr() < 1.0e-4 ? this.forward() : dir.normalize();
    }

    /** Waagrechter Abstand (Mitte zu Mitte). */
    public double flat(Entity other) {
        double dx = other.getX() - this.getX();
        double dz = other.getZ() - this.getZ();
        return Math.sqrt(dx * dx + dz * dz);
    }

    /** Winkel zwischen seinem Blick und dem Wesen (0 bis 180 Grad). */
    public float angleTo(Entity other) {
        Vec3 f = this.forward();
        Vec3 d = this.toward(other.position());
        return (float) Math.toDegrees(Math.acos(Mth.clamp(f.x * d.x + f.z * d.z, -1.0, 1.0)));
    }

    /** Auf welcher Seite das Wesen steht: 0 vor ihm, +90 zu seiner Linken, −90 zu seiner Rechten, ±180 hinter ihm. */
    public float sideOf(Entity other) {
        return this.sideOf(other.position());
    }

    private float sideOf(Vec3 at) {
        Vec3 f = this.forward();
        Vec3 d = this.toward(at);
        return (float) Math.toDegrees(Math.atan2(f.z * d.x - f.x * d.z, f.x * d.x + f.z * d.z));
    }

    /** Wer an seiner Klinge hängt (oder {@code null}). */
    public @Nullable LivingEntity caughtVictim(ServerLevel level) {
        return this.caught != null && level.getEntity(this.caught) instanceof LivingEntity living && living.isAlive() ? living : null;
    }

    /** Genau diesen Weg (Blöcke, waagrecht) geht er in diesem Tick – ohne dass die Bewegung selbst dazukommt. */
    public void steer(Vec3 step) {
        this.setDeltaMovement(step.x, this.getDeltaMovement().y, step.z);
        this.steered = true;
    }

    /** Ein Satz in Richtung {@code dir} (Blöcke in diesem Tick). */
    public void slide(Vec3 dir, double speed) {
        this.setDeltaMovement(dir.x * speed, this.getDeltaMovement().y, dir.z * speed);
    }

    /** Ein Sprung im Bogen zu {@code to}, der so viele Ticks dauert. */
    public void leap(Vec3 to, int ticks, double height) {
        this.leapFrom = this.position();
        this.leapTo = to;
        this.leapTicks = ticks;
        this.leapTick = 0;
        this.leapHeight = height;
        this.setNoGravity(true);
    }

    private void tickLeap() {
        if (this.leapTicks <= 0) {
            return;
        }
        this.leapTick++;
        double u = this.leapTick / (double) this.leapTicks;
        Vec3 p = this.leapFrom.lerp(this.leapTo, u).add(0.0, 4.0 * this.leapHeight * u * (1.0 - u), 0.0);
        this.setDeltaMovement(p.subtract(this.position()));
        if (this.leapTick >= this.leapTicks) {
            this.leapTicks = 0;
            this.setNoGravity(false);
        }
    }

    /** Der Boden unter (oder knapp über) dieser Stelle. */
    public Vec3 ground(Vec3 at) {
        BlockPos.MutableBlockPos pos = BlockPos.containing(at.x, at.y + 1.5, at.z).mutable();
        for (int i = 0; i < 8; i++) {
            BlockState below = this.level().getBlockState(pos.below());
            if (!below.getCollisionShape(this.level(), pos.below()).isEmpty() && this.level().getBlockState(pos).getCollisionShape(this.level(), pos).isEmpty()) {
                double top = below.getCollisionShape(this.level(), pos.below()).max(Direction.Axis.Y);
                return new Vec3(at.x, pos.getY() - 1 + top, at.z);
            }
            pos.move(Direction.DOWN);
        }
        return at;
    }

    @Override
    public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
        return false;
    }

    // =====================================================================================
    // Treffen
    // =====================================================================================

    /** Wen er trifft: seine Feinde – keine eigenen Leute, keine Unbeteiligten. */
    public boolean canStrike(LivingEntity entity) {
        if (entity == this || !entity.isAlive() || entity instanceof ArmorStand || entity instanceof RealmEnvoyEntity
                || entity.distanceToSqr(this.getX(), entity.getY(), this.getZ()) > this.confine * this.confine) {
            return false;
        }
        if (entity instanceof RealmWarriorEntity warrior) {
            return !this.sidesWith(warrior);
        }
        if (entity instanceof Player player) {
            return !player.isCreative() && !player.isSpectator()
                    && (player == this.getTarget() || !(player instanceof ServerPlayer server) || this.isIntruder(server) || this.raid() != null);
        }
        if (entity == this.getTarget() || entity instanceof SoldierEntity || entity instanceof Enemy) {
            return true;
        }
        return entity instanceof Mob mob && mob.getTarget() == this || entity instanceof OwnableEntity owned && owned.getOwnerReference() != null;
    }

    /** Für Tests: Seine Attacken treffen nur, wer so nah bei ihm ist – sonst träfen sie die Nachbartests. */
    public void confine(double radius) {
        this.confine = radius;
    }

    /** Wie weit die Klinge beim {@code index}-ten Treffer der laufenden Bewegung reicht (Blöcke). */
    public double reach(int index) {
        float[] reach = this.move == null ? new float[0] : this.move.at("reach");
        double blade = reach.length == 0 ? 2.0 : reach[Math.min(index, reach.length - 1)];
        return blade * this.look().scale() + 0.45;
    }

    /** Ein Hieb: trifft alles in Reichweite der Klinge, das höchstens {@code half} Grad seitlich steht. Gibt die Getroffenen zurück. */
    public List<LivingEntity> sweep(ServerLevel level, int index, float half, float damage, double knock, double lift) {
        return this.sweep(level, this.reach(index), half, damage, knock, lift);
    }

    public List<LivingEntity> sweep(ServerLevel level, double reach, float half, float damage, double knock, double lift) {
        List<LivingEntity> out = new ArrayList<>();
        for (LivingEntity victim : this.around(level, reach)) {
            if (this.flat(victim) - victim.getBbWidth() * 0.5 > 0.9 && this.angleTo(victim) > half) {
                continue;
            }
            Vec3 away = this.toward(victim.position());
            if (this.strike(level, victim, damage, away, knock, lift)) {
                out.add(victim);
            }
            if (this.move == null || this.attack == null) {
                break;                                                             // abgelenkt: der Hieb ist vorbei
            }
        }
        return out;
    }

    /** Alle Feinde höchstens so weit um ihn, die er sehen kann. */
    public List<LivingEntity> around(ServerLevel level, double reach) {
        List<LivingEntity> out = new ArrayList<>();
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(reach + 1.0, 1.6, reach + 1.0), this::canStrike)) {
            if (this.flat(victim) - victim.getBbWidth() * 0.5 <= reach && this.hasLineOfSight(victim)) {
                out.add(victim);
            }
        }
        return out;
    }

    /** Feinde um eine Stelle am Boden. */
    public List<LivingEntity> near(ServerLevel level, Vec3 at, double radius, double height) {
        return level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(radius + 1.0, height, radius + 1.0), e -> {
            double dx = e.getX() - at.x;
            double dz = e.getZ() - at.z;
            return this.canStrike(e) && Math.sqrt(dx * dx + dz * dz) - e.getBbWidth() * 0.5 <= radius;
        });
    }

    /** Hat dieser Hieb das Wesen schon getroffen? (Merkt es sich; {@link #fresh()} vergisst alle.) */
    public boolean once(LivingEntity victim) {
        return this.struck.add(victim.getUUID());
    }

    public void fresh() {
        this.struck.clear();
    }

    /**
     * Trifft ein Wesen. Ein Schild fängt den Hieb wie immer ab – wuchtige Hiebe schlagen ihn beiseite, und wer ihn erst im letzten
     * Augenblick hebt, lenkt den Hieb ab und bringt den Herrscher ins Wanken.
     */
    public boolean strike(ServerLevel level, LivingEntity victim, float damage, Vec3 away, double knock, double lift) {
        boolean heavy = this.attack != null && this.attack.isHeavy();
        float amount = damage * RulerLook.might(this.realm().kind()) * (1.0f + GRUDGE_MIGHT * this.grudge) * Reign.sabotage(level, this.realm());
        if (victim instanceof Player player && player.isBlocking() && this.facedBy(player)) {
            if (player.getTicksUsingItem() <= PARRY_WINDOW) {
                this.parried(level, player);
                return false;
            }
            this.poise -= damage * 0.6f;
            this.poiseRest = 60;
            if (heavy) {
                ItemStack shield = player.getItemBlockingWith();
                BlocksAttacks blocks = shield == null ? null : shield.get(DataComponents.BLOCKS_ATTACKS);
                if (blocks != null) {
                    blocks.disable(level, player, 3.0f, shield);
                }
                amount *= 0.45f;
            }
        }
        victim.damageCooldownTime = 0;
        boolean hurt = victim.hurtServer(level, this.damageSources().mobAttack(this), amount);
        if (hurt || heavy) {
            victim.push(away.x * knock, lift, away.z * knock);
            victim.needsSync = true;
            level.sendParticles(ParticleTypes.CRIT, victim.getX(), victim.getY(0.6), victim.getZ(), 8, 0.25, 0.35, 0.25, 0.25);
        }
        return hurt;
    }

    /** Steht der Spieler ihm mit erhobenem Schild zugewandt? */
    private boolean facedBy(Player player) {
        Vec3 look = player.getViewVector(1.0f).multiply(1.0, 0.0, 1.0);
        Vec3 to = this.position().subtract(player.position()).multiply(1.0, 0.0, 1.0);
        return look.lengthSqr() > 1.0e-4 && to.lengthSqr() > 1.0e-4 && look.normalize().dot(to.normalize()) > 0.3;
    }

    /** Der Spieler hat den Hieb im letzten Augenblick abgelenkt. */
    private void parried(ServerLevel level, Player player) {
        Vec3 at = this.position().lerp(player.position(), 0.6).add(0.0, 1.3, 0.0);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 1.2f, 1.4f);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.5f, 1.9f);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 16, 0.2, 0.3, 0.2, 0.4);
        this.poise -= this.look().poise() * 0.42f;
        this.poiseRest = 80;
        if (this.poise <= 0.0f) {
            this.stagger();
        } else {
            Vec3 back = this.toward(player.position()).scale(-0.35);
            this.setDeltaMovement(back.x, 0.1, back.z);
            this.interrupt(16);
        }
    }

    // =====================================================================================
    // Getroffen werden
    // =====================================================================================

    /** Kommt der Schaden von vorn? Schaden ohne Ursprung (Gift, Feuer …) nie. */
    private boolean fromFront(DamageSource source, double cos) {
        Vec3 from = source.getSourcePosition();
        if (from == null) {
            return false;
        }
        Vec3 to = from.subtract(this.position()).multiply(1.0, 0.0, 1.0);
        return to.lengthSqr() > 1.0e-4 && to.normalize().dot(this.forward()) > cos;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return super.hurtServer(level, source, amount);
        }
        if (this.fate() != FREE || this.plays("bruch") || this.plays("erhebt") && this.moveTick < 20 || source.is(DamageTypes.IN_WALL) || source.is(DamageTypes.FALL)) {
            return false;
        }
        boolean arrow = source.getDirectEntity() instanceof Projectile;
        if (this.untouchable()) {
            return false;
        }
        if (this.attack != null && RulerAttacks.deflects(this, level, source, arrow, this.fromFront(source, 0.2)) || this.avoids(level, source, arrow, amount)) {
            return false;
        }
        if (this.isStaggered()) {
            amount *= STAGGER_WEAKNESS;
        }
        boolean hurt = super.hurtServer(level, source, amount);
        if (hurt && !this.isDeadOrDying() && this.fate() == FREE) {
            this.hits = this.tickCount - this.lastHit > 45 ? 1 : this.hits + 1;
            this.lastHit = this.tickCount;
            if (arrow) {
                this.arrows++;
                this.lastArrow = this.tickCount;
            }
            if (source.getEntity() instanceof LivingEntity attacker && this.getTarget() == null && this.canStrike(attacker)) {
                this.setTarget(attacker);
            }
            if (!this.isStaggered() && !this.seated) {
                this.poise -= Math.min(26.0f, amount) * (arrow ? 0.45f : 0.9f);
                this.poiseRest = 60;
                if (this.poise <= 0.0f) {
                    this.stagger();
                } else {
                    this.flinch(source, amount);
                }
            }
        }
        return hurt;
    }

    /** So oft wurde er zuletzt rasch hintereinander getroffen. */
    public int recentHits() {
        return this.hits;
    }

    public int guardsCalled() {
        return this.guardsCalled;
    }

    public void guardsCalled(int count) {
        this.guardsCalled = count;
    }

    // =====================================================================================
    // Besiegt (seit 2.0): Er kniet und wartet auf sein Urteil
    // =====================================================================================

    /** Wie es um ihn steht: {@link #FREE} … {@link #JAILED}. */
    public int fate() {
        return this.entityData.get(DATA_FATE);
    }

    private void fate(int fate) {
        this.entityData.set(DATA_FATE, (byte) fate);
        this.fateTicks = 0;
        this.alone = 0;
    }

    /** Wer ihn besiegt hat (oder {@code null}). */
    public @Nullable UUID victor() {
        return this.victor;
    }

    public long jailedAt() {
        return this.jailedAt;
    }

    /** Für Tests: wann er eingekerkert wurde (Spielzeit). */
    public void devJailedAt(long time) {
        this.jailedAt = time;
    }

    /**
     * Wer ihm den letzten Hieb versetzt, tötet ihn nicht: Er sinkt in die Knie und überlässt dem Sieger das Urteil – wenn ein Spieler (oder
     * seine Leute) ihn besiegt hat. Fällt er anders, ist er tot, und seine Familie weiß, wen sie dafür hasst.
     */
    @Override
    public void die(DamageSource source) {
        if (this.level() instanceof ServerLevel level && !this.isRemoved() && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            ServerPlayer player = Dynasty.victor(level, this, source);
            if (player != null) {
                this.kneel(level, player, source);
                return;
            }
        }
        super.die(source);
        if (this.level() instanceof ServerLevel level) {
            Dynasty.slain(level, this);
        }
    }

    /** Er gibt sich geschlagen: Beute und Ruhm wie bei einem Gefallenen, aber er lebt. */
    public void kneel(ServerLevel level, ServerPlayer player, @Nullable DamageSource source) {
        this.setHealth(Math.max(1.0f, this.getMaxHealth() * 0.02f));
        if (this.seated) {
            this.seated = false;
        }
        this.setNoGravity(false);
        this.navigation.stop();
        this.setDeltaMovement(0.0, Math.min(0.0, this.getDeltaMovement().y), 0.0);
        this.victor = player.getUUID();
        if (source != null) {
            // alles, was sonst am Tod eines Gegners hängt: Ansehen, Fortschritte, Gruppen, Heldenerfahrung – und die Beute
            net.neoforged.neoforge.common.CommonHooks.onLivingDeath(this, source);
            LivingEntity killer = this.getKillCredit();
            if (killer != null) {
                killer.awardKillScore(this, source);
            }
            // (zählt den Sieg in der Statistik – daran hängen auch die Fortschritte und die Beute des ersten Siegs)
            if (source.getEntity() != null) {
                source.getEntity().killedEntity(level, this, source);
            }
            this.dropAllDeathLoot(level, source);
        }
        this.fate(KNEELS);
        super.setTarget(null);
        this.setPersistenceRequired();
        this.extinguishFire();
        this.removeAllEffects();
        this.bar.removeAllPlayers();
        this.rest();
        this.play(this.isBroken() ? "kniet_nieder" : "taumelt");
        this.sound(ModSounds.ROBBER_KNIGHT_FALL.get(), 1.6f, 1.05f);
        Dynasty.beaten(level, this, player);
    }

    /** Das Urteil ist gesprochen (siehe {@link Dynasty#judge}). */
    public void spared() {
        this.fate(SPARED);
        this.play("steht_auf");
    }

    public void dismissed() {
        this.fate(LEAVES);
        this.play("steht_auf");
    }

    /** Er dient dem Eroberer seiner Burg (siehe {@code war.holding.Holdings}). */
    public void serves() {
        this.fate(SERVES);
        super.setTarget(null);
        this.bar.removeAllPlayers();
        this.rest();
        this.setHealth(this.getMaxHealth());
    }

    /** Er bricht seinen Schwur und greift zur Waffe. */
    public void betrays() {
        this.fate(FREE);
        this.setHealth(this.getMaxHealth());
        this.pause = 30;
        this.gesture("droht");
        this.sound(ModSounds.SOLDIER_WARCRY.get(), 1.8f, 0.68f * this.look().pitch());
    }

    /** Er wird gefesselt und an die Kette von {@code player} gelegt. */
    public void bind(ServerLevel level, ServerPlayer player) {
        this.victor = player.getUUID();
        this.fate(BOUND);
        this.play("gebunden");
        this.setLeashedTo(player, true);
        this.sound(SoundEvents.CHAIN_PLACE, 1.2f, 0.9f);
    }

    /** Er kommt in den Kerker (die Kette ab); wo, bestimmt {@link io.github.sirschrolli.kingdomsatwar.bounty.Jail}. */
    public void imprison(ServerLevel level, BlockPos ledger) {
        this.fate(JAILED);
        this.ledger = ledger.immutable();
        this.jailedAt = level.getGameTime();
        this.removeLeash();
        this.navigation.stop();
        this.play("gebunden_sitzt");
    }

    /** Er ist fort: Staub, sonst nichts. */
    public void leave(ServerLevel level) {
        this.stopRiding();
        level.sendParticles(ParticleTypes.POOF, this.getX(), this.getY() + 1.0, this.getZ(), 24, 0.4, 0.8, 0.4, 0.02);
        this.discard();
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        if (this.fate() == FREE) {
            super.customServerAiStep(level);
        } else {
            this.tickFate(level);
        }
    }

    private void tickFate(ServerLevel level) {
        int t = this.fateTicks++;
        super.setTarget(null);
        if (this.tickCount % 20 == 0) {
            this.bar.removeAllPlayers();
        }
        if (this.move != null) {
            boolean over = !this.move.loop() && ++this.moveTick >= this.move.length();
            if (!over && !this.move.loop()) {
                this.navigation.stop();
                return;
            }
        }
        switch (this.fate()) {
            case KNEELS -> {
                this.navigation.stop();
                if (this.plays("taumelt")) {
                    this.play("kniet_nieder");
                } else if (!this.plays("kniet")) {
                    this.play("kniet");
                }
                ServerPlayer watcher = (ServerPlayer) level.getNearestPlayer(this.getX(), this.getY(), this.getZ(), 48.0, p -> !p.isSpectator() && p.isAlive());
                this.alone = watcher == null ? this.alone + 1 : 0;
                if (watcher != null) {
                    this.turnTo(watcher.position(), 2.0f);
                }
                if (t > PATIENCE || this.alone > 400) {
                    Dynasty.escaped(level, this);
                }
            }
            case SPARED -> {
                if (this.plays("steht_auf")) {
                    this.play("verneigt");
                } else {
                    this.fate(FREE);
                    this.rest();
                    this.pause = 40;
                    this.setHealth(this.getMaxHealth() * 0.5f);
                    if (this.post() == null || this.raid() != null || io.github.sirschrolli.kingdomsatwar.war.RealmState.of(level).isConquered(this.realm())) {
                        this.leave(level);                                                  // er kam mit einem Heer (oder die Burg gehört ihm nicht mehr): Er zieht fort
                    }
                }
            }
            case LEAVES -> {
                if (this.move != null) {
                    this.rest();
                }
                ServerPlayer near = (ServerPlayer) level.getNearestPlayer(this, 24.0);
                if (this.navigation.isDone() && near != null) {
                    Vec3 away = this.position().add(this.position().subtract(near.position()).multiply(1.0, 0.0, 1.0).normalize().scale(10.0));
                    this.navigation.moveTo(away.x, away.y, away.z, 0.75);
                }
                if (t > 130) {
                    this.leave(level);
                }
            }
            case SERVES -> {
                ServerPlayer near = (ServerPlayer) level.getNearestPlayer(this.getX(), this.getY(), this.getZ(), 9.0, p -> !p.isSpectator() && p.isAlive());
                if (near != null) {
                    this.turnTo(near.position(), 3.0f);
                }
                if (this.move != null && this.move.loop()) {
                    this.rest();
                }
                if (t % 100 == 60 && !(level.getServer() instanceof net.minecraft.gametest.framework.GameTestServer)) {
                    var holding = io.github.sirschrolli.kingdomsatwar.war.holding.Holdings.of(level, this.realm());
                    if (holding != null && holding.led()) {
                        this.betrays();                                                     // (es begann, als er gerade nicht geladen war)
                    } else if (holding == null || holding.steward() == null || holding.steward().kind() != io.github.sirschrolli.kingdomsatwar.war.holding.StewardKind.LORD) {
                        this.leave(level);
                    }
                }
            }
            case BOUND -> {
                boolean walks = Mth.square(this.getX() - this.xo) + Mth.square(this.getZ() - this.zo) > 4.0e-4;
                String clip = walks ? "gebunden_geht" : "gebunden";
                if (!this.plays(clip) && t % 5 == 0) {
                    this.play(clip);
                }
                if (this.isLeashed()) {
                    this.alone = 0;
                } else {
                    this.navigation.stop();
                    if (++this.alone > LOOSE) {
                        Dynasty.escaped(level, this);
                    }
                }
                this.released(level, t);
            }
            case JAILED -> {
                this.navigation.stop();
                if (!this.plays("gebunden_sitzt")) {
                    this.play("gebunden_sitzt");
                }
                if (!this.isPassenger() && t % 20 == 5) {
                    io.github.sirschrolli.kingdomsatwar.bounty.Jail.reseat(level, this);
                }
                this.released(level, t);
            }
            default -> this.fate(FREE);
        }
    }

    /** Sein Herr hat ihn aus der Haft geholt, damit er ihm als Statthalter dient: Hier ist er nicht mehr. */
    private void released(ServerLevel level, int t) {
        if (t % 40 == 30 && !this.isRemoved()) {
            var holding = io.github.sirschrolli.kingdomsatwar.war.holding.Holdings.of(level, this.realm());
            if (holding != null && (holding.led() || holding.steward() != null && holding.steward().kind() == io.github.sirschrolli.kingdomsatwar.war.holding.StewardKind.LORD)) {
                this.leave(level);
            }
        }
    }

    /** Solange über ihn entschieden wird (oder er gefangen ist), tut er nichts von selbst. */
    private final class FateGoal extends net.minecraft.world.entity.ai.goal.Goal {
        FateGoal() {
            this.setFlags(java.util.EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
        }

        @Override
        public boolean canUse() {
            return RealmLordEntity.this.fate() != FREE;
        }
    }

    @Override
    public void setTarget(@Nullable LivingEntity target) {
        super.setTarget(this.fate() == FREE ? target : null);
    }

    /** Ein Besiegter ist für niemanden mehr ein Gegner. */
    @Override
    public boolean canBeSeenAsEnemy() {
        return this.fate() == FREE && super.canBeSeenAsEnemy();
    }

    @Override
    public boolean canBeLeashed() {
        return this.fate() == BOUND;
    }

    @Override
    public Vec3 getLeashOffset() {
        return new Vec3(0.0, this.getEyeHeight() * 0.55, this.getBbWidth() * 0.5);
    }

    @Override
    public void dropLeash() {
        if (this.fate() == BOUND) {
            this.removeLeash();
        } else {
            super.dropLeash();
        }
    }

    /** Kniet er, öffnet ein Klick das Urteil; einen Gefesselten nimmt man mit einem Klick (ohne Leine) wieder an die Kette. */
    @Override
    public net.minecraft.world.InteractionResult interact(Player player, InteractionHand hand, Vec3 location) {
        if (this.fate() == KNEELS && this.isAlive()) {
            if (hand == InteractionHand.MAIN_HAND && player instanceof ServerPlayer server) {
                Dynasty.ask(server, this);
            }
            return net.minecraft.world.InteractionResult.SUCCESS;
        }
        if (this.fate() == BOUND && this.isAlive() && !this.isLeashed()) {
            if (this.level() instanceof ServerLevel) {
                this.setLeashedTo(player, true);
                this.sound(SoundEvents.CHAIN_HIT, 0.8f, 1.2f);
            }
            return net.minecraft.world.InteractionResult.SUCCESS;
        }
        if (this.fate() == SERVES) {
            if (hand == InteractionHand.MAIN_HAND && player instanceof ServerPlayer server
                    && !io.github.sirschrolli.kingdomsatwar.war.holding.Holdings.open(server, this.realm())) {
                server.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("holding.kingdomsatwar.steward.stranger", this.rulerName()));
            }
            return net.minecraft.world.InteractionResult.SUCCESS;
        }
        if (this.fate() != FREE) {
            return net.minecraft.world.InteractionResult.PASS;
        }
        return super.interact(player, hand, location);
    }

    // =====================================================================================
    // Sterben
    // =====================================================================================

    /** Er sinkt in die Knie und fällt vornüber (die Bewegung „faellt“); dann bleibt nur Staub und seine Beute. */
    @Override
    protected void tickDeath() {
        this.deathTime++;
        if (!(this.level() instanceof ServerLevel level)) {
            return;
        }
        this.setDeltaMovement(this.getDeltaMovement().multiply(0.6, 1.0, 0.6));
        if (this.deathTime == 34) {
            this.sound(ModSounds.ROBBER_KNIGHT_FALL.get(), 2.0f, 0.85f);
            this.dust(level, this.position().add(this.forward()), 24, 0.7);
        }
        if (this.deathTime >= DEATH_TICKS && !this.isRemoved()) {
            level.sendParticles(ParticleTypes.POOF, this.getX() + this.forward().x, this.getY() + 0.4, this.getZ() + this.forward().z, 30, 0.7, 0.3, 0.7, 0.03);
            this.bar.removeAllPlayers();
            this.remove(RemovalReason.KILLED);
        }
    }

    // =====================================================================================
    // Klang, Staub, Beben
    // =====================================================================================

    public void sound(SoundEvent sound, float volume, float pitch) {
        this.level().playSound(null, this.getX(), this.getY() + 1.0, this.getZ(), sound, SoundSource.HOSTILE, volume, pitch);
    }

    /** Ein Ruf: bei einer Herrscherin höher als bei einem Herrscher. */
    public void cry(float volume, float pitch) {
        this.sound(ModSounds.SOLDIER_WARCRY.get(), volume, this.realm().femaleRuler() ? Math.min(2.0f, pitch * 1.55f) : pitch);
    }

    /** Darf er dorthin versetzt werden? Nicht weit fort von seinem Platz (und in Prüfungen nicht aus dem Feld). */
    public boolean mayStand(Vec3 to) {
        BlockPos post = this.post();
        return (post == null || to.distanceToSqr(Vec3.atCenterOf(post)) < 40.0 * 40.0) && to.distanceToSqr(this.position()) < Math.min(400.0, this.confine * this.confine);
    }

    /** Staub und Brocken des Bodens an dieser Stelle. */
    public void dust(ServerLevel level, Vec3 at, int count, double spread) {
        BlockState ground = level.getBlockState(BlockPos.containing(at.x, at.y - 0.2, at.z));
        if (ground.isAir()) {
            ground = Blocks.STONE.defaultBlockState();
        }
        ParticleOptions chips = new BlockParticleOption(ParticleTypes.BLOCK, ground);
        level.sendParticles(chips, at.x, at.y + 0.15, at.z, count, spread, 0.1, spread, 0.15);
        // Erde, die aufspritzt (in der Farbe des Bodens)
        level.sendParticles(new BlockParticleOption(ParticleTypes.DUST_PILLAR, ground), at.x, at.y + 0.1, at.z, Math.max(1, count / 3), spread * 0.8, 0.05, spread * 0.8, 0.12);
    }

    /** Der Boden bebt für alle in der Nähe. */
    public void quake(ServerLevel level, double range, float strength, int ticks) {
        for (ServerPlayer player : level.players()) {
            double d = player.distanceTo(this);
            if (d < range) {
                ModNetwork.send(player, new ScreenShakePayload(strength * (float) (1.0 - d / range), ticks));
            }
        }
    }

    // =====================================================================================
    // Speichern
    // =====================================================================================

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("RulerPhase", this.phase());
        output.putInt("GuardsCalled", this.guardsCalled);
        output.putInt("Reign", this.entityData.get(DATA_REIGN));
        output.putInt("Grudge", this.grudge);
        int fate = this.fate();
        output.putInt("Fate", fate == SPARED ? FREE : fate);                                // wer gerade begnadigt aufsteht, ist nach dem Laden wieder der Alte
        if (fate != FREE) {
            output.putInt("FateTicks", this.fateTicks);
            output.putLong("JailedAt", this.jailedAt);
            output.storeNullable("Victor", net.minecraft.core.UUIDUtil.CODEC, this.victor);
            output.storeNullable("Ledger", BlockPos.CODEC, this.ledger);
        }
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.entityData.set(DATA_PHASE, (byte) Mth.clamp(input.getIntOr("RulerPhase", 1), 1, 2));
        this.guardsCalled = input.getIntOr("GuardsCalled", 0);
        this.setNoGravity(false);
        this.setHead(input.getIntOr("Reign", 0), input.getIntOr("Grudge", 0));
        int fate = Mth.clamp(input.getIntOr("Fate", FREE), FREE, SERVES);
        if (fate != FREE) {
            this.fate(fate);
            this.fateTicks = input.getIntOr("FateTicks", 0);
            this.jailedAt = input.getLongOr("JailedAt", 0L);
            this.victor = input.read("Victor", net.minecraft.core.UUIDUtil.CODEC).orElse(null);
            this.ledger = input.read("Ledger", BlockPos.CODEC).orElse(null);
        }
    }
}
