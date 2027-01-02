package io.github.sirschrolli.kingdomsatwar.entity.realm.troop;

import io.github.sirschrolli.kingdomsatwar.entity.mind.Minds;
import io.github.sirschrolli.kingdomsatwar.entity.mind.Stones;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmEnvoyEntity;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity;
import io.github.sirschrolli.kingdomsatwar.entity.realm.ruler.RulerTimes;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import io.github.sirschrolli.kingdomsatwar.war.Reign;
import io.github.sirschrolli.kingdomsatwar.war.WarriorRole;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BlocksAttacks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Der Kampf eines einzelnen Kriegers der Reiche (seit 2.0): Er führt seine Waffe in Bewegungen, die man kommen sieht, und trifft genau dann,
 * wenn die Klinge ankommt ({@link TroopAct}, {@link TroopTimes}). Er fängt Schläge ab und antwortet, hält den Abstand, den seine Waffe
 * braucht, sucht sich mit den anderen einen Platz rings um den Gegner ({@link Engagement}) und wartet, bis er an der Reihe ist.
 *
 * <p>Was er kann, steht in {@link TroopArts}; was er im Kampf will (heran, Abstand halten, helfen, sich anschleichen, anreiten), in
 * {@link TroopStyle}. Die Schützen, Helfer und Reiter haben ihre eigenen Wege in {@link TroopWays}.
 */
public final class TroopFighter {
    /** So schnell läuft im Sturm die ganze Reihe, der Ritter wie der Knecht. */
    private static final double STORM_PACE = 0.46;
    /** Wer den Schild erst so kurz (Ticks) vor dem Hieb gehoben hat, lenkt ihn ab. */
    private static final int PARRY_WINDOW = 10;
    /** So lange (Ticks) nach einem abgefangenen Schlag gelingt ihm keiner mehr. */
    private static final int GUARD_REST = 44;
    /** Einen so wuchtigen Treffer (Schaden) fängt kein Schild mehr ab. */
    private static final float SMASH = 45.0f;
    private static final int FLINCH_REST = 20;
    /** Taumelt er, trifft es ihn so viel härter. */
    private static final float WEAKNESS = 1.35f;
    /** So oft (Ticks) überlegt er, was er als Nächstes tut. */
    private static final int THINK = 3;

    final RealmWarriorEntity me;
    final TroopStyle style;
    private final RulerTimes.Table moves;
    private final List<TroopAct> acts;
    /** Ab wann (Spielzeit) er jede wieder wählt. */
    private final long[] ready;
    private final IntOpenHashSet struck = new IntOpenHashSet();

    private int sequence;
    private RulerTimes.@Nullable Move move;
    private @Nullable TroopAct act;
    private int tick;
    /** Bis zu diesem Tick hält er eine Dauerbewegung (oder die letzte Haltung). */
    private int until;
    private boolean soft;
    private boolean steered;
    private String last = "";
    int pause = 10;

    private float poise;
    private int poiseRest;
    private int lastGuard = -1000;
    private int lastFlinch = -1000;
    private int lastHit = -1000;
    private int hits;

    private int strafe = 1;
    private int strafeTicks;
    private int repath;
    /** Seit so vielen Ticks sieht er sein Ziel ununterbrochen (0: gerade nicht). */
    int seen;
    /** In so vielen Ticks fliegt der Stein, zu dem er ausholt (0: keiner). */
    private int stone;

    // Sprung
    private Vec3 leapFrom = Vec3.ZERO;
    private Vec3 leapTo = Vec3.ZERO;
    private double leapHeight;
    private int leapTicks;
    private int leapTick;
    /** Merker der laufenden Bewegung: Richtung eines Satzes, eine Stelle am Boden. */
    public Vec3 heading = Vec3.ZERO;
    public Vec3 mark = Vec3.ZERO;

    /** Bis dahin (Spielzeit) treibt ihn die Trommel, macht ihm das Banner Mut, stärkt ihn ein Kampfschrei. */
    private long drum;
    private long banner;
    private long roused;
    final TroopWays ways;
    /** Der Kopf eines Hauptmanns ({@code null}: er führt niemanden) und der Befehl, dem er selbst folgt. */
    private final @Nullable TroopCommand command;
    private @Nullable TroopOrder order;
    private long flankedAt = Long.MIN_VALUE / 2;

    public TroopFighter(RealmWarriorEntity me) {
        this(me, TroopStyle.of(me.role()), TroopArts.arts(me.role()));
    }

    /** Ein Hauptmann mit Namen (Teil 10) kämpft mit der Waffe, die zu ihm gehört. */
    public TroopFighter(RealmWarriorEntity me, io.github.sirschrolli.kingdomsatwar.war.captain.CaptainKit kit) {
        this(me, TroopStyle.captain(kit), TroopArts.captain(kit));
    }

    private TroopFighter(RealmWarriorEntity me, TroopStyle style, List<TroopAct> acts) {
        this.me = me;
        this.style = style;
        this.moves = TroopTimes.of(this.style.kind());
        this.acts = acts;
        this.ready = new long[this.acts.size()];
        this.poise = this.style.poise();
        this.ways = new TroopWays(this);
        this.command = me.role() == WarriorRole.CAPTAIN ? new TroopCommand(this) : null;
    }

    public @Nullable TroopCommand command() {
        return this.command;
    }

    // =====================================================================================
    // Befehle
    // =====================================================================================

    public @Nullable TroopOrder order() {
        return this.order;
    }

    /** Der Hauptmann befiehlt ({@code null}: Jeder kämpft, wie er will). */
    public void order(@Nullable TroopOrder order) {
        if (order != null && this.me.aboard()) {
            return;                                                                          // wer auf dem Streitwagen steht, bleibt dort
        }
        if (order == null && this.plays("schildwall")) {
            this.rest();
        }
        if (this.order != null && this.order.kind() == TroopOrder.Kind.FLANK && order == null) {
            this.flankedAt = this.me.level().getGameTime();
        }
        this.order = order;
    }

    /** Ist er gerade erst von der Seite angeritten (oder angeschlichen)? Dann schickt ihn der Hauptmann nicht gleich noch einmal. */
    boolean flanked() {
        return this.me.level().getGameTime() - this.flankedAt < 300;
    }

    /** Folgt er gerade einem Befehl, der ihn an einen Ort schickt? */
    public boolean ordered() {
        return this.order != null;
    }

    /** Einmal je Tick, solange ein Befehl gilt. */
    public void obey(ServerLevel level) {
        TroopOrder order = this.order;
        LivingEntity target = this.target();
        if (order == null) {
            return;
        }
        if (this.pause > 0) {
            this.pause--;
        }
        double off = this.me.position().subtract(order.place()).horizontalDistance();
        boolean near = target != null && this.flat(target) < this.style.distance() + 1.0;
        switch (order.kind()) {
            case FLEE, GO -> {
                if (level.getGameTime() > order.until() || order.kind() == TroopOrder.Kind.FLEE && off < 1.2) {
                    this.order(null);
                    return;
                }
                if (!this.busy() && (--this.repath <= 0 || this.me.getNavigation().isDone())) {
                    this.repath = 8;
                    this.me.getNavigation().moveTo(order.place().x, order.place().y, order.place().z, order.kind() == TroopOrder.Kind.FLEE ? this.style.run() * 1.22 : this.style.run());
                }
            }
            case RING -> {
                if (level.getGameTime() > order.until()) {
                    this.order(null);
                    return;
                }
                if (off > 1.6) {
                    if (!this.busy() && (--this.repath <= 0 || this.me.getNavigation().isDone())) {
                        this.repath = 10;
                        this.me.getNavigation().moveTo(order.place().x, order.place().y, order.place().z, this.style.run());
                    }
                } else {
                    this.me.getNavigation().stop();
                    this.turnTo(this.me.position().add(facing(order.yaw())), 14.0f);
                    if (!this.acting() && this.knows("jubelt") && this.random().nextInt(150) == 0) {
                        this.gesture("jubelt");
                        this.sound(ModSounds.TROOP_SHIELDS.get(), 0.8f, 0.9f + this.random().nextFloat() * 0.2f);
                    }
                }
            }
            case FORM, VOLLEY -> {
                if (level.getGameTime() > order.until() + 20) {
                    this.order(null);
                    return;
                }
                if (this.busy() && !this.plays("schildwall")) {
                    return;
                }
                if (order.wall() && this.knows("schildwall") && !this.plays("schildwall") && off < 3.0 && this.pause <= 0) {
                    this.start(level, "schildwall");
                    if (this.random().nextInt(3) == 0) {
                        this.sound(ModSounds.TROOP_SHIELDS.get(), 0.9f, 0.92f + this.random().nextFloat() * 0.16f);
                    }
                }
                if (off > 2.3) {
                    if (--this.repath <= 0 || this.me.getNavigation().isDone()) {
                        this.repath = 7;
                        this.me.getNavigation().moveTo(order.place().x, order.place().y, order.place().z, off > 4.0 ? this.style.run() : 0.85);
                    }
                } else {
                    // die letzten Schritte ohne Wegfindung (die gibt sich schon mit dem Nachbarblock zufrieden), den Blick nach vorn
                    this.me.getNavigation().stop();
                    if (off > 0.18 && this.me.onGround() && !this.me.isPassenger()) {
                        Vec3 left = order.place().subtract(this.me.position()).multiply(1.0, 0.0, 1.0);
                        Vec3 step = left.scale(Math.min(0.15, off * 0.25) / Math.max(1.0e-3, left.length()));
                        this.me.setDeltaMovement(step.x, this.me.getDeltaMovement().y, step.z);
                    }
                }
                if (off < 2.3) {
                    this.turnTo(this.me.position().add(facing(order.yaw())), 14.0f);
                }
                if (near && this.pause <= 0 && this.seen > 0 && this.thinks()) {
                    // aus der Reihe heraus zustechen, ohne sie zu verlassen
                    String jab = this.plays("schildwall") ? "wallstich" : this.style.kind().equals("pike") ? "stoss" : null;
                    if (jab != null) {
                        this.start(level, jab);
                    } else if (this.style.way() == TroopStyle.Way.LINE) {
                        TroopAct next = this.choose(level, this.judge(level, target, this.flat(target)));
                        if (next != null) {
                            this.start(level, next);
                        }
                    }
                } else if (target != null && !this.busy() && off < 2.0) {
                    if (this.style.way() == TroopStyle.Way.SHOOTER) {
                        this.ways.shoot(level, target);
                    } else if (this.style.way() == TroopStyle.Way.THROWER && this.flat(target) < 18.0) {
                        this.ways.lob(level, target);
                    } else if (this.me.role() == WarriorRole.DRUMMER || this.me.role() == WarriorRole.BANNERMAN) {
                        this.ways.play(level);
                    }
                }
            }
            case STORM -> {
                if (level.getGameTime() > order.until() || off < 1.4 || target != null && this.flat(target) < this.style.distance() + 1.4) {
                    this.order(null);
                    return;
                }
                if (this.plays("schildwall")) {
                    this.rest();
                }
                if (!this.busy() && (--this.repath <= 0 || this.me.getNavigation().isDone())) {
                    this.repath = 24;
                    double pace = Mth.clamp(STORM_PACE / Math.max(0.1, this.me.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED)), 1.0, 2.1);
                    this.me.getNavigation().moveTo(order.place().x, order.place().y, order.place().z, this.me.isPassenger() ? this.style.run() * 1.2 : pace);
                }
            }
            case FLANK -> {
                if (target == null || level.getGameTime() > order.until() || off < 3.0 || this.flat(target) < 5.0 && this.angleTo(target) < 70.0f) {
                    this.order(null);
                    return;
                }
                if (!this.busy() && (--this.repath <= 0 || this.me.getNavigation().isDone())) {
                    this.repath = 10;
                    if (!this.me.getNavigation().moveTo(order.place().x, order.place().y, order.place().z, this.style.run() * 1.1)) {
                        this.order(null);
                    }
                }
            }
            case RETREAT -> {
                if (level.getGameTime() > order.until()) {
                    this.order(null);
                    return;
                }
                if (this.busy()) {
                    return;
                }
                if (off > 1.6) {
                    if (--this.repath <= 0 || this.me.getNavigation().isDone()) {
                        this.repath = 10;
                        this.me.getNavigation().moveTo(order.place().x, order.place().y, order.place().z, this.style.run() * 1.12);
                    }
                } else {
                    this.me.getNavigation().stop();
                    this.turnTo(this.me.position().add(facing(order.yaw())), 12.0f);
                    if (this.me.role() == WarriorRole.HEALER) {
                        this.ways.tend(level, target);
                    }
                    if (near) {
                        this.order(null);                                                   // man lässt ihn nicht in Ruhe: Er wehrt sich
                    }
                }
            }
        }
    }

    private static Vec3 facing(float yaw) {
        float a = yaw * Mth.DEG_TO_RAD;
        return new Vec3(-Mth.sin(a) * 4.0, 0.0, Mth.cos(a) * 4.0);
    }

    public RealmWarriorEntity warrior() {
        return this.me;
    }

    public TroopStyle style() {
        return this.style;
    }

    public RandomSource random() {
        return this.me.getRandom();
    }

    // =====================================================================================
    // Bewegungen
    // =====================================================================================

    /** Führt er gerade etwas aus, das er zu Ende bringen muss? */
    public boolean busy() {
        return this.move != null && !this.soft;
    }

    public boolean acting() {
        return this.move != null;
    }

    /** Steht er dabei fest (dann trägt ihn nur die Bewegung selbst)? */
    public boolean rooted() {
        return this.move != null && (this.act == null || !this.act.mobile);
    }

    public @Nullable String moveName() {
        return this.move == null ? null : this.move.name();
    }

    public int moveTick() {
        return this.tick;
    }

    public boolean plays(String clip) {
        return this.move != null && this.move.name().equals(clip);
    }

    public boolean knows(String clip) {
        return this.moves.has(clip);
    }

    private void show(String clip) {
        this.move = this.moves.get(clip);
        this.tick = 0;
        this.until = 0;
        this.soft = false;
        this.steered = false;
        this.sequence = this.sequence + 1 & 0xFFFF;
        this.me.showAct(this.sequence << 8 | this.moves.number(clip) + 1);
    }

    /** Spielt eine Bewegung, die kein Angriff ist (kniet nieder, jubelt …). Eine Dauerbewegung hält er {@code ticks} lang (0: bis etwas anderes kommt). */
    public void perform(String clip, int ticks) {
        if (!this.moves.has(clip)) {
            return;
        }
        this.me.getNavigation().stop();
        this.act = null;
        this.show(clip);
        this.until = ticks > 0 ? ticks : Integer.MAX_VALUE;
    }

    /** Eine Bewegung, aus der heraus er jederzeit etwas anderes tun kann (zusammenzucken, jubeln). */
    public void gesture(String clip) {
        if (this.moves.has(clip)) {
            this.perform(clip, 1);
            this.soft = true;
        }
    }

    /** Die Bewegung ist zu Ende: Er steht wieder in seiner Haltung. */
    public void rest() {
        if (this.move == null) {
            return;
        }
        this.move = null;
        this.act = null;
        this.soft = false;
        this.leapTicks = 0;
        this.me.setNoGravity(false);
        this.sequence = this.sequence + 1 & 0xFFFF;
        this.me.showAct(this.sequence << 8);
        LivingEntity target = this.me.getTarget();
        if (target != null) {
            Engagement.of(target).done(this.me);
        }
    }

    // =====================================================================================
    // Jeder Tick
    // =====================================================================================

    public void tick(ServerLevel level) {
        LivingEntity target = this.target();
        this.seen = target != null && this.me.getSensing().hasLineOfSight(target) ? this.seen + 1 : 0;
        float full = this.style.poise();
        if (this.poiseRest > 0) {
            this.poiseRest--;
        } else if (this.poise < full) {
            this.poise = Math.min(full, this.poise + full / (this.inspired(level) ? 60.0f : 120.0f));
        }
        if (this.me.tickCount - this.lastHit > 60) {
            this.hits = 0;
        }
        if (target == null && this.order == null && this.pause > 0) {
            this.pause--;                                                                   // (im Kampf und auf Befehl zählen fight und obey)
        }
        this.ways.tick(level, target);
        if (this.command != null) {
            this.command.tick(level, target);
        }
        if (this.order != null && target == null && !io.github.sirschrolli.kingdomsatwar.war.feud.FieldBattle.isCamp(this.me.raid()) && this.order.kind() != TroopOrder.Kind.RETREAT && this.order.kind() != TroopOrder.Kind.FLEE && this.order.kind() != TroopOrder.Kind.GO
                && this.order.kind() != TroopOrder.Kind.RING) {
            this.order(null);
        }
        if (this.move != null) {
            this.tickLeap();
            this.tickMove(level, target);
        }
    }

    public @Nullable LivingEntity target() {
        LivingEntity target = this.me.getTarget();
        return target != null && target.isAlive() ? target : null;
    }

    /** Einmal je Tick, solange er einen Gegner hat und nichts tut, das er zu Ende bringen muss: Was jetzt? */
    public void fight(ServerLevel level, LivingEntity target) {
        if (this.busy()) {
            return;
        }
        if (this.pause > 0) {
            this.pause--;
        }
        switch (this.style.way()) {
            case LINE -> this.line(level, target);
            case SNEAK -> this.ways.sneak(level, target);
            case SHOOTER -> this.ways.shoot(level, target);
            case THROWER -> this.ways.lob(level, target);
            case SUPPORT -> this.ways.help(level, target);
            case RIDER -> this.ways.ride(level, target);
            case SKIRMISHER -> this.ways.skirmish(level, target);
            case SKY -> this.ways.soar(level, target);
        }
    }

    /** Mann gegen Mann: seinen Platz suchen, zuschlagen, wenn er an der Reihe ist. */
    void line(ServerLevel level, LivingEntity target) {
        Engagement ring = Engagement.of(target);
        double distance = this.flat(target);
        if (distance < 9.0) {
            ring.join(this.me, target);
        }
        if (this.pelts(level, target, distance)) {
            return;
        }
        if (this.pause <= 0 && this.thinks()) {
            TroopAct next = this.choose(level, this.judge(level, target, distance));
            if (next != null && this.start(level, next)) {
                return;
            }
        }
        if (!this.rooted()) {
            this.footwork(target, distance, ring);
        }
    }

    /** Er kommt nicht zu ihm hinauf: Statt unten in die Luft zu schlagen, tritt er zurück, hebt Steine auf und wirft. */
    private boolean pelts(ServerLevel level, LivingEntity target, double distance) {
        if (this.stone > 0 && --this.stone == 0 && target instanceof ServerPlayer player) {
            Stones.hurl(level, this.me, player);
        }
        if (!(target instanceof ServerPlayer player) || !Minds.stuck(this.me) || distance > 17.0) {
            return false;
        }
        if (this.stone == 0 && this.seen > 0 && distance > 2.0 && Stones.begin(level, this.me, player)) {
            this.gesture("jubelt");
            this.stone = 9;
        }
        this.me.getNavigation().stop();
        this.circle(target, distance, 6.5, 0.0);
        return true;
    }

    /** Er überlegt nicht in jedem Tick (und nicht alle im selben). */
    boolean thinks() {
        return (this.me.tickCount + this.me.getId()) % THINK == 0;
    }

    /** Wie es um den Kampf steht. */
    TroopAct.Scene judge(ServerLevel level, LivingEntity target, double distance) {
        int foes = 0;
        if (this.style.way() == TroopStyle.Way.LINE || this.style.way() == TroopStyle.Way.SNEAK) {
            for (LivingEntity other : level.getEntitiesOfClass(LivingEntity.class, this.me.getBoundingBox().inflate(2.6, 1.0, 2.6), this::canStrike)) {
                if (this.flat(other) < 3.2) {
                    foes++;
                }
            }
        }
        boolean blocking = target.isBlocking();
        boolean shooting = shoots(target);
        boolean busy = target.isUsingItem() && !blocking && !shooting;
        Vec3 speed = Engagement.of(target).speed(target);
        Vec3 to = this.me.position().subtract(target.position()).multiply(1.0, 0.0, 1.0);
        double closing = to.lengthSqr() < 1.0e-4 ? 0.0 : speed.dot(to.normalize());
        Vec3 look = target.getViewVector(1.0f).multiply(1.0, 0.0, 1.0);
        boolean behind = look.lengthSqr() > 1.0e-4 && to.lengthSqr() > 1.0e-4 && look.normalize().dot(to.normalize()) < -0.25;
        return new TroopAct.Scene(distance, this.angleTo(target), foes, Engagement.of(target).fighters(), blocking, busy, shooting, closing < -0.12, closing > 0.17,
                target.isPassenger(), behind, this.seen > 0, this.me.getHealth() / this.me.getMaxHealth(), this.hits, target.getHealth() / target.getMaxHealth());
    }

    static boolean shoots(LivingEntity target) {
        ItemStack held = target.getMainHandItem();
        return held.getItem() instanceof BowItem || held.getItem() instanceof CrossbowItem;
    }

    @Nullable TroopAct choose(ServerLevel level, TroopAct.Scene now) {
        long time = level.getGameTime();
        double sum = 0.0;
        TroopAct pick = null;
        // wer außer sich vor Wut ist (ein jähzorniger Hauptmann), ruft keine Befehle: Er rennt los
        boolean rages = this.me.mind() != null && this.me.mind().rages();
        for (int i = 0; i < this.acts.size(); i++) {
            TroopAct act = this.acts.get(i);
            if (this.ready[i] > time || !now.seen() || rages && act.free) {
                continue;
            }
            double wish = act.wish(now) * (act.clip.equals(this.last) ? 0.35 : 1.0);
            if (wish > 0.0) {
                sum += wish;
                if (this.random().nextDouble() * sum < wish) {
                    pick = act;
                }
            }
        }
        return pick;
    }

    /** Ist diese Bewegung wieder bereit? */
    boolean isReady(ServerLevel level, String clip) {
        for (int i = 0; i < this.acts.size(); i++) {
            if (this.acts.get(i).clip.equals(clip)) {
                return this.ready[i] <= level.getGameTime();
            }
        }
        return false;
    }

    /** Beginnt etwas. {@code false}: Am Gegner ist gerade kein Platz für ihn. */
    boolean start(ServerLevel level, TroopAct act) {
        LivingEntity target = this.target();
        RulerTimes.Move clip = this.moves.get(act.clip);
        if (!act.free && target != null && !Engagement.of(target).strike(this.me, target, Math.max(clip.length(), act.hold))) {
            return false;
        }
        if (!act.mobile) {
            this.me.getNavigation().stop();
            if (!this.me.isPassenger()) {
                this.me.setDeltaMovement(0.0, this.me.getDeltaMovement().y, 0.0);
            }
        }
        this.leapTicks = 0;
        this.me.setNoGravity(false);
        this.act = act;
        this.last = act.clip;
        for (int i = 0; i < this.acts.size(); i++) {
            if (this.acts.get(i) == act) {
                this.ready[i] = level.getGameTime() + Math.round(act.cooldown * this.tempo(level));
            }
        }
        this.struck.clear();
        this.show(act.clip);
        this.act = act;
        this.soft = act.soft;
        this.until = act.hold;
        this.heading = target == null ? this.forward() : this.toward(target.position());
        act.begin.run(this, level, 0);
        return true;
    }

    /** Beginnt etwas nach dem Namen (Folgen, Befehle, Tests und Vorführungen). {@code false}: Er kann es nicht oder ist nicht an der Reihe. */
    public boolean start(ServerLevel level, String clip) {
        for (TroopAct act : this.acts) {
            if (act.clip.equals(clip)) {
                return this.start(level, act);
            }
        }
        return false;
    }

    /** Wie rasch er ist: Trommel und Kampfrausch treiben ihn an. */
    float tempo(ServerLevel level) {
        float tempo = this.style.tempo();
        if (this.drum > level.getGameTime()) {
            tempo *= 0.82f;
        }
        if (this.roused > level.getGameTime()) {
            tempo *= 0.8f;
        }
        if (this.me.role() == WarriorRole.BERSERKER) {
            tempo *= 0.65f + 0.35f * this.me.getHealth() / this.me.getMaxHealth();      // verwundet kämpft er nur noch wilder
        }
        return tempo;
    }

    /** Die Trommel treibt ihn an, das Banner macht ihm Mut, ein Kampfschrei weckt ihn. */
    public void drummed(long until) {
        this.drum = Math.max(this.drum, until);
    }

    public void inspire(long until) {
        this.banner = Math.max(this.banner, until);
    }

    public void rouse(long until) {
        this.roused = Math.max(this.roused, until);
    }

    public boolean inspired(ServerLevel level) {
        return this.banner > level.getGameTime();
    }

    public boolean hurried(ServerLevel level) {
        return this.drum > level.getGameTime() || this.roused > level.getGameTime();
    }

    private void tickMove(ServerLevel level, @Nullable LivingEntity target) {
        RulerTimes.Move move = this.move;
        if (move == null) {
            return;
        }
        int t = this.tick++;
        TroopAct act = this.act;
        if (act != null) {
            if (target != null && t < act.track) {
                this.turnTo(target.position(), act.turn);
            }
            int at = move.loop() ? t % move.length() : t;
            for (float hit : move.at("hit")) {
                if (Math.round(hit) - 3 == at) {
                    this.sound(act.heavy ? ModSounds.TROOP_SWING_HEAVY.get() : ModSounds.TROOP_SWING.get(), 0.9f, 0.92f + this.random().nextFloat() * 0.16f);
                }
            }
            for (var mark : act.marks.entrySet()) {
                float[] times = move.at(mark.getKey());
                for (int i = 0; i < times.length; i++) {
                    if (Math.round(times[i]) == at) {
                        mark.getValue().run(this, level, i);
                        if (this.move != move) {
                            return;
                        }
                    }
                }
            }
            act.each.run(this, level, t);
            if (this.move != move) {
                return;
            }
            if (target != null) {
                for (TroopAct.Follow follow : act.follows) {
                    if (t == follow.at() && this.random().nextFloat() < follow.chance() && this.flat(target) < this.style.distance() + 1.2 && this.start(level, follow.clip())) {
                        return;
                    }
                }
            }
        }
        if (this.steered) {
            this.steered = false;
        } else if (!move.loop() && this.leapTicks == 0 && (act == null || !act.mobile) && !this.me.isPassenger() && this.me.tickCount - this.lastHit > 5) {
            // (gleich nach einem Treffer wirft es ihn zurück, auch mitten im Hieb)
            float step = move.step(t);
            Vec3 v = this.me.getDeltaMovement();
            if (Math.abs(step) > 1.0e-4f) {
                Vec3 f = this.forward();
                this.me.setDeltaMovement(f.x * step, v.y, f.z * step);
            } else {
                this.me.setDeltaMovement(v.x * 0.6, v.y, v.z * 0.6);
            }
        }
        if (t + 1 >= (move.loop() ? Math.max(1, this.until) : Math.max(move.length(), this.until))) {
            if (act != null) {
                this.pause = Math.round(act.pause * this.tempo(level)) + this.random().nextInt(6);
            }
            this.rest();
        }
    }

    // =====================================================================================
    // Schritte
    // =====================================================================================

    /** Heran, wenn er zu weit weg ist; sonst auf seinen Platz im Kreis um den Gegner, den Blick auf ihn. */
    private void footwork(LivingEntity target, double distance, Engagement ring) {
        double want = this.style.distance() + target.getBbWidth() * 0.5 - 0.3;
        boolean waits = ring.fighters() > Engagement.limit(target);
        double radius = waits ? want + 1.4 : want;
        if (distance > want + 4.0 || this.seen == 0) {
            if (--this.repath <= 0 || this.me.getNavigation().isDone()) {
                this.repath = 8;
                this.me.getNavigation().moveTo(target, this.style.run());
            }
            return;
        }
        double off = 0.0;
        if (ring.fighters() > 1) {
            double have = Math.atan2(this.me.getZ() - target.getZ(), this.me.getX() - target.getX());
            off = Mth.wrapDegrees((ring.angle(this.me, target) - have) * Mth.RAD_TO_DEG) * Mth.DEG_TO_RAD;
            if (Math.abs(off) > 0.95) {
                // um ihn herum, nicht durch ihn hindurch: Stück für Stück auf dem Kreis
                if (--this.repath <= 0 || this.me.getNavigation().isDone()) {
                    this.repath = 6;
                    double a = have + Mth.clamp(off, -0.85, 0.85);
                    double r = Math.max(radius + 0.4, Math.min(distance, radius + 1.6));
                    if (!this.me.getNavigation().moveTo(target.getX() + Math.cos(a) * r, target.getY(), target.getZ() + Math.sin(a) * r, this.style.run() * 0.95)) {
                        this.me.getNavigation().moveTo(target, this.style.run());
                    }
                }
                return;
            }
        }
        if (distance > radius + 1.1) {
            if (--this.repath <= 0 || this.me.getNavigation().isDone()) {
                this.repath = 6;
                this.me.getNavigation().moveTo(target, this.style.run() * 0.9);
            }
            return;
        }
        this.me.getNavigation().stop();
        this.circle(target, distance, radius, off);
    }

    /** Er steht dem Gegner gegenüber und bewegt sich seitwärts um ihn herum. */
    void circle(LivingEntity target, double distance, double radius, double off) {
        if (--this.strafeTicks <= 0) {
            this.strafeTicks = 24 + this.random().nextInt(40);
            this.strafe = this.random().nextInt(3) == 0 ? 0 : this.random().nextBoolean() ? 1 : -1;
        }
        float side = Math.abs(off) > 0.18 ? (float) Math.signum(off) * 0.5f : this.strafe * 0.3f;
        float ahead = distance > radius + 0.35 ? 0.5f : distance < radius - 0.6 ? -0.5f : 0.0f;
        this.turnTo(target.position(), 24.0f);
        this.me.getMoveControl().strafe(ahead, side);
    }

    /** Er dreht sich höchstens {@code max} Grad zu dieser Stelle. */
    public void turnTo(Vec3 to, float max) {
        double dx = to.x - this.me.getX();
        double dz = to.z - this.me.getZ();
        if (dx * dx + dz * dz < 1.0e-4) {
            return;
        }
        float want = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0f;
        float yaw = Mth.approachDegrees(this.me.getYRot(), want, max);
        this.me.setYRot(yaw);
        this.me.setYBodyRot(yaw);
        this.me.setYHeadRot(yaw);
    }

    public Vec3 forward() {
        float yaw = this.me.getYRot() * Mth.DEG_TO_RAD;
        return new Vec3(-Mth.sin(yaw), 0.0, Mth.cos(yaw));
    }

    public Vec3 toward(Vec3 to) {
        Vec3 dir = to.subtract(this.me.position()).multiply(1.0, 0.0, 1.0);
        return dir.lengthSqr() < 1.0e-4 ? this.forward() : dir.normalize();
    }

    /** Waagrechter Abstand (Mitte zu Mitte). */
    public double flat(Entity other) {
        double dx = other.getX() - this.me.getX();
        double dz = other.getZ() - this.me.getZ();
        return Math.sqrt(dx * dx + dz * dz);
    }

    /** Winkel zwischen seinem Blick und dem Wesen (0 bis 180 Grad). */
    public float angleTo(Entity other) {
        Vec3 f = this.forward();
        Vec3 d = this.toward(other.position());
        return (float) Math.toDegrees(Math.acos(Mth.clamp(f.x * d.x + f.z * d.z, -1.0, 1.0)));
    }

    /** Genau diesen Weg (Blöcke, waagrecht) geht er in diesem Tick – ohne dass die Bewegung selbst dazukommt. */
    public void steer(Vec3 step) {
        this.me.setDeltaMovement(step.x, this.me.getDeltaMovement().y, step.z);
        this.steered = true;
    }

    /** Ein Sprung im Bogen zu {@code to}, der so viele Ticks dauert. */
    public void leap(Vec3 to, int ticks, double height) {
        this.leapFrom = this.me.position();
        this.leapTo = to;
        this.leapTicks = ticks;
        this.leapTick = 0;
        this.leapHeight = height;
        this.me.setNoGravity(true);
    }

    private void tickLeap() {
        if (this.leapTicks <= 0) {
            return;
        }
        this.leapTick++;
        double u = this.leapTick / (double) this.leapTicks;
        Vec3 p = this.leapFrom.lerp(this.leapTo, u).add(0.0, 4.0 * this.leapHeight * u * (1.0 - u), 0.0);
        this.me.setDeltaMovement(p.subtract(this.me.position()));
        if (this.leapTick >= this.leapTicks) {
            this.leapTicks = 0;
            this.me.setNoGravity(false);
        }
    }

    /** Der Boden unter (oder knapp über) dieser Stelle. */
    public Vec3 ground(Vec3 at) {
        BlockPos.MutableBlockPos pos = BlockPos.containing(at.x, at.y + 1.5, at.z).mutable();
        for (int i = 0; i < 8; i++) {
            BlockState below = this.me.level().getBlockState(pos.below());
            if (!below.getCollisionShape(this.me.level(), pos.below()).isEmpty() && this.me.level().getBlockState(pos).getCollisionShape(this.me.level(), pos).isEmpty()) {
                double top = below.getCollisionShape(this.me.level(), pos.below()).max(Direction.Axis.Y);
                return new Vec3(at.x, pos.getY() - 1 + top, at.z);
            }
            pos.move(Direction.DOWN);
        }
        return at;
    }

    // =====================================================================================
    // Treffen
    // =====================================================================================

    /** Wen er trifft: seine Feinde – keine eigenen Leute, keine Unbeteiligten. */
    public boolean canStrike(LivingEntity entity) {
        if (entity == this.me || !entity.isAlive() || entity instanceof ArmorStand || entity instanceof RealmEnvoyEntity || entity == this.me.getVehicle()
                || !this.me.mayReach(entity)) {
            return false;
        }
        if (entity instanceof RealmWarriorEntity warrior) {
            return !this.me.sidesWith(warrior) && (warrior == this.me.getTarget() || warrior.getTarget() == this.me
                    || io.github.sirschrolli.kingdomsatwar.war.feud.FieldBattle.foes(this.me.raid(), warrior.raid()));
        }
        if (entity instanceof Player player) {
            return !player.isCreative() && !player.isSpectator() && (player == this.me.getTarget() || this.me.isIntruder(player));
        }
        if (entity instanceof SoldierEntity soldier) {
            return entity == this.me.getTarget() || soldier.getTarget() == this.me || this.me.isIntruder(entity);
        }
        if (entity == this.me.getTarget() || entity instanceof Enemy) {
            return !(entity.getVehicle() instanceof RealmWarriorEntity);
        }
        return entity instanceof Mob mob && mob.getTarget() == this.me || entity instanceof OwnableEntity owned && owned.getOwnerReference() != null && this.me.isIntruder(entity);
    }

    /** Wie weit die Waffe beim {@code index}-ten Treffer der laufenden Bewegung reicht (Blöcke). */
    public double reach(int index) {
        float[] reach = this.move == null ? new float[0] : this.move.at("reach");
        return (reach.length == 0 ? 1.6 : reach[Math.min(index, reach.length - 1)]) + 0.45;
    }

    /** Ein Hieb: trifft alles in Reichweite der Waffe, das höchstens {@code half} Grad seitlich steht. Gibt die Getroffenen zurück. */
    public List<LivingEntity> sweep(ServerLevel level, int index, float half, float factor, double knock, double lift) {
        double reach = this.reach(index);
        List<LivingEntity> out = new ArrayList<>();
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, this.me.getBoundingBox().inflate(reach + 0.6, 1.2, reach + 0.6), this::canStrike)) {
            double near = this.flat(victim) - victim.getBbWidth() * 0.5;
            if (near > reach || near > 0.7 && this.angleTo(victim) > half || !this.me.hasLineOfSight(victim)) {
                continue;
            }
            if (this.strike(level, victim, factor, this.toward(victim.position()), knock, lift)) {
                out.add(victim);
            }
            if (this.move == null || this.act == null) {
                break;                                                             // abgelenkt: der Hieb ist vorbei
            }
        }
        return out;
    }

    /** Ein Stoß: trifft in einer schmalen Bahn ({@code width} Blöcke) vor ihm, höchstens {@code most} hintereinander. */
    public List<LivingEntity> thrust(ServerLevel level, int index, double width, float factor, double knock, int most) {
        double reach = this.reach(index);
        Vec3 f = this.forward();
        List<LivingEntity> line = new ArrayList<>();
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, this.me.getBoundingBox().inflate(reach + 0.6, 1.2, reach + 0.6), this::canStrike)) {
            Vec3 d = victim.position().subtract(this.me.position());
            double along = d.x * f.x + d.z * f.z;
            double aside = Math.abs(d.x * f.z - d.z * f.x);
            double half = victim.getBbWidth() * 0.5;
            if (along > 0.0 && along - half <= reach && aside - half <= width && this.me.hasLineOfSight(victim)) {
                line.add(victim);
            }
        }
        line.sort(java.util.Comparator.comparingDouble(this::flat));
        List<LivingEntity> out = new ArrayList<>();
        for (LivingEntity victim : line) {
            if (most-- <= 0) {
                break;
            }
            if (this.strike(level, victim, factor, f, knock, 0.0)) {
                out.add(victim);
            }
            if (this.move == null || this.act == null) {
                break;
            }
        }
        return out;
    }

    /** Hat dieser Angriff das Wesen schon getroffen? (Merkt es sich.) */
    public boolean once(Entity victim) {
        return this.struck.add(victim.getId());
    }

    /** So viel richtet ein einfacher Hieb von ihm an. */
    public float might(ServerLevel level) {
        return (float) this.me.getAttributeValue(Attributes.ATTACK_DAMAGE) * Reign.sabotage(level, this.me.realm()) * (this.roused > level.getGameTime() ? 1.15f : 1.0f)
                * (this.me.mind() == null ? 1.0f : this.me.mind().might(level)) * (this.me.post() == null ? 1.0f : io.github.sirschrolli.kingdomsatwar.war.leaguer.Leaguers.strength(level, this.me.realm()));
    }

    /**
     * Trifft ein Wesen. Ein Schild fängt den Hieb wie immer ab – wuchtige Hiebe schlagen ihn beiseite, und wer ihn erst im letzten Augenblick
     * hebt, lenkt den Hieb ab und bringt den Krieger ins Taumeln.
     */
    public boolean strike(ServerLevel level, LivingEntity victim, float factor, Vec3 away, double knock, double lift) {
        TroopAct act = this.act;
        boolean heavy = act != null && act.heavy;
        float amount = this.might(level) * factor;
        if (victim instanceof Player player && player.isBlocking() && facedBy(player, this.me)) {
            if (player.getTicksUsingItem() <= PARRY_WINDOW) {
                this.parried(level, player);
                return false;
            }
            if (heavy) {
                ItemStack shield = player.getItemBlockingWith();
                BlocksAttacks blocks = shield == null ? null : shield.get(DataComponents.BLOCKS_ATTACKS);
                if (blocks != null) {
                    blocks.disable(level, player, 2.5f, shield);
                }
                amount *= 0.4f;
            }
        }
        if (act != null && act.flurry) {
            victim.damageCooldownTime = 0;
        }
        DamageSource source = this.me.damageSources().mobAttack(this.me);
        boolean hurt = victim.hurtServer(level, source, amount);
        if (hurt) {
            this.me.setLastHurtMob(victim);
            if (knock > 0.0) {
                victim.knockback(knock, -away.x, -away.z, source, amount);
            }
            if (lift > 0.0) {
                victim.push(0.0, lift, 0.0);
                victim.needsSync = true;
            }
            level.sendParticles(ParticleTypes.CRIT, victim.getX(), victim.getY(0.6), victim.getZ(), heavy ? 8 : 4, 0.2, 0.3, 0.2, 0.2);
        }
        return hurt;
    }

    /** Steht der Spieler {@code attacker} mit erhobenem Schild zugewandt? */
    private static boolean facedBy(Player player, Entity attacker) {
        Vec3 look = player.getViewVector(1.0f).multiply(1.0, 0.0, 1.0);
        Vec3 to = attacker.position().subtract(player.position()).multiply(1.0, 0.0, 1.0);
        return look.lengthSqr() > 1.0e-4 && to.lengthSqr() > 1.0e-4 && look.normalize().dot(to.normalize()) > 0.3;
    }

    /** Der Spieler hat den Hieb im letzten Augenblick abgelenkt. */
    private void parried(ServerLevel level, Player player) {
        Vec3 at = this.me.position().lerp(player.position(), 0.6).add(0.0, 1.2, 0.0);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 1.1f, 1.4f);
        level.playSound(null, at.x, at.y, at.z, ModSounds.TROOP_CLASH.get(), SoundSource.PLAYERS, 1.1f, 1.05f);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 12, 0.2, 0.3, 0.2, 0.4);
        this.poise -= this.style.poise() * 0.7f;
        this.poiseRest = 60;
        if (this.poise <= 0.0f) {
            this.stagger(level);
        } else {
            this.rest();
            this.gesture("getroffen_vorn");
            this.pause = 16;
        }
        this.me.knockback(0.35, player.getX() - this.me.getX(), player.getZ() - this.me.getZ(), this.me.damageSources().playerAttack(player), 1.0f);
    }

    // =====================================================================================
    // Getroffen werden
    // =====================================================================================

    /** Kommt der Schaden von vorn? Schaden ohne Ursprung (Gift, Feuer …) nie. */
    boolean fromFront(DamageSource source, double cos) {
        Vec3 from = source.getSourcePosition();
        if (from == null) {
            return false;
        }
        Vec3 to = from.subtract(this.me.position()).multiply(1.0, 0.0, 1.0);
        return to.lengthSqr() > 1.0e-4 && to.normalize().dot(this.forward()) > cos;
    }

    /** Hält er gerade den Schild (oder duckt sich hinter den Setzschild)? */
    public boolean shielded() {
        String clip = this.moveName();
        return clip != null && (clip.equals("wall") || clip.equals("schildwall") || clip.equals("duckt"));
    }

    /**
     * Fängt er den Schlag ab? Hinter dem erhobenen Schild immer (von vorn), sonst mit Glück und nie zweimal kurz hintereinander. Eine Axt
     * schlägt ihm den Schild herunter.
     */
    public boolean defends(ServerLevel level, DamageSource source, float amount) {
        Entity direct = source.getDirectEntity();
        if (direct == null || source.is(DamageTypeTags.BYPASSES_SHIELD) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || this.me.isPassenger()) {
            return false;
        }
        boolean arrow = direct instanceof Projectile;
        if (amount >= SMASH) {
            if (this.shielded()) {
                this.sound(SoundEvents.SHIELD_BREAK.value(), 1.0f, 0.8f);
                this.rest();
            }
            return false;
        }
        if (this.shielded() && this.fromFront(source, 0.1)) {
            if (!arrow && source.getEntity() instanceof LivingEntity attacker && attacker.getSecondsToDisableBlocking() > 0.0f && !this.plays("duckt")) {
                // die Axt reißt den Schild beiseite: Jetzt ist er offen
                this.sound(SoundEvents.SHIELD_BREAK.value(), 0.9f, 0.9f);
                this.lastGuard = this.me.tickCount + 60;
                this.rest();
                this.gesture("getroffen_vorn");
                this.pause = 20;
                return false;
            }
            this.clang(level, source, arrow);
            if (!arrow) {
                this.poise -= amount * 0.3f;
                this.poiseRest = 40;
                if (this.poise <= 0.0f) {
                    this.stagger(level);
                }
            }
            return true;
        }
        // (wer nichts Böses ahnt, hat die Waffe nicht oben: Der erste Hieb sitzt)
        if (this.target() == null || this.busy() || this.style.guard() <= 0.0f || this.me.tickCount - this.lastGuard < GUARD_REST || !(source.getEntity() instanceof LivingEntity attacker)
                || !this.fromFront(source, 0.3) || direct.distanceToSqr(this.me) > 40.0) {
            return false;
        }
        boolean shield = this.style.kind().equals("sword");
        if (arrow && !shield || this.random().nextFloat() >= this.style.guard() * (this.inspired(level) ? 1.15f : 1.0f)) {
            return false;
        }
        this.lastGuard = this.me.tickCount;
        this.turnTo(attacker.position(), 60.0f);
        this.clang(level, source, arrow);
        this.poise -= amount * 0.3f;
        this.poiseRest = 40;
        // aufgefangen – und gleich die Antwort
        String counter = arrow || this.flat(attacker) > this.style.distance() + 0.9 || attacker != this.target() ? null : TroopArts.counter(this.style.kind());
        if (counter != null && this.random().nextFloat() < 0.5f && this.start(level, counter)) {
            return true;
        }
        if (shield) {
            this.start(level, "wall");
        } else {
            this.gesture("blockt");
            this.pause = Math.max(this.pause, 6);
        }
        return true;
    }

    private void clang(ServerLevel level, DamageSource source, boolean arrow) {
        boolean shield = this.style.kind().equals("sword") || this.plays("duckt");
        this.sound(shield ? SoundEvents.SHIELD_BLOCK.value() : ModSounds.TROOP_CLASH.get(), 1.0f, (shield ? 0.85f : 0.94f) + this.random().nextFloat() * 0.15f);
        Vec3 at = this.me.position().add(this.forward().scale(0.6)).add(0.0, 1.2, 0.0);
        level.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 6, 0.12, 0.15, 0.12, 0.25);
        if (arrow && source.getDirectEntity() instanceof Projectile projectile) {
            projectile.setDeltaMovement(projectile.getDeltaMovement().scale(-0.12));
            projectile.needsSync = true;
        }
    }

    /** Es hat ihn erwischt: Er zuckt zusammen oder verliert den Stand. */
    public void wounded(ServerLevel level, DamageSource source, float amount) {
        this.hits = this.me.tickCount - this.lastHit > 45 ? 1 : this.hits + 1;
        this.lastHit = this.me.tickCount;
        if (this.plays("taumelt") || this.me.hasYielded()) {
            return;
        }
        this.poise -= amount * (source.getDirectEntity() instanceof Projectile ? 0.5f : 0.9f);
        this.poiseRest = 50;
        if (this.poise <= 0.0f) {
            this.stagger(level);
        } else if (!this.busy() && this.me.tickCount - this.lastFlinch > FLINCH_REST) {
            this.lastFlinch = this.me.tickCount;
            Vec3 from = source.getSourcePosition();
            float side = 0.0f;
            if (from != null) {
                Vec3 f = this.forward();
                Vec3 d = this.toward(from);
                side = (float) Math.toDegrees(Math.atan2(f.z * d.x - f.x * d.z, f.x * d.x + f.z * d.z));
            }
            this.gesture("getroffen_" + (Math.abs(side) <= 50.0f ? "vorn" : Math.abs(side) >= 130.0f ? "hinten" : side > 0.0f ? "links" : "rechts"));
            this.pause = Math.max(this.pause, 6);
        }
    }

    /** So viel härter trifft es ihn gerade. */
    public float exposed() {
        float exposed = this.plays("taumelt") ? WEAKNESS : 1.0f;
        return this.order != null && this.shelter > this.me.level().getGameTime() ? exposed * 0.7f : exposed;
    }

    /** Bis dahin (Spielzeit) deckt ihn die Reihe eines Hauptmanns, der „der Wall“ heißt. */
    private long shelter;

    void shelter(long until) {
        this.shelter = Math.max(this.shelter, until);
    }

    /** Er taumelt: eine Weile offen. */
    public void stagger(ServerLevel level) {
        this.poise = this.style.poise();
        this.poiseRest = 0;
        if (this.me.isPassenger()) {
            return;
        }
        this.rest();
        this.perform("taumelt", 1);
        this.sound(ModSounds.SOLDIER_HURT.get(), 1.1f, 0.8f);
        level.sendParticles(ParticleTypes.CRIT, this.me.getX(), this.me.getY(0.7), this.me.getZ(), 12, 0.3, 0.4, 0.3, 0.25);
    }

    /** Alle eigenen Leute höchstens so weit um ihn. */
    public List<RealmWarriorEntity> comrades(ServerLevel level, double radius) {
        return level.getEntitiesOfClass(RealmWarriorEntity.class, new AABB(this.me.blockPosition()).inflate(radius, 8.0, radius),
                w -> w.isAlive() && !w.hasYielded() && w.sidesWith(this.me) && w.distanceToSqr(this.me) <= radius * radius);
    }

    public void sound(SoundEvent sound, float volume, float pitch) {
        this.me.level().playSound(null, this.me.getX(), this.me.getY() + 1.0, this.me.getZ(), sound, this.me.getSoundSource(), volume, pitch);
    }
}
