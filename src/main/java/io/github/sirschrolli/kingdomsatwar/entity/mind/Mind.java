package io.github.sirschrolli.kingdomsatwar.entity.mind;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.entity.combat.Combat;
import io.github.sirschrolli.kingdomsatwar.entity.crawl.Crawls;
import io.github.sirschrolli.kingdomsatwar.entity.combat.Dodge;
import io.github.sirschrolli.kingdomsatwar.entity.combat.Family;
import io.github.sirschrolli.kingdomsatwar.entity.combat.Style;
import io.github.sirschrolli.kingdomsatwar.entity.combat.Temper;
import io.github.sirschrolli.kingdomsatwar.entity.creature.monster.PlantCreeper;
import io.github.sirschrolli.kingdomsatwar.entity.creature.zombie.Shambler;
import io.github.sirschrolli.kingdomsatwar.entity.creature.zombie.ZombieMotor;
import io.github.sirschrolli.kingdomsatwar.entity.dungeon.monster.DungeonMonster;
import io.github.sirschrolli.kingdomsatwar.entity.monster.VampireEntity;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity;
import io.github.sirschrolli.kingdomsatwar.entity.realm.troop.TroopStyle;
import io.github.sirschrolli.kingdomsatwar.registry.ModParticles;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.behavior.BlockPosTracker;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enderman;
import net.minecraft.world.entity.monster.skeleton.AbstractSkeleton;
import net.minecraft.world.entity.monster.skeleton.Parched;
import net.minecraft.world.entity.monster.skeleton.WitherSkeleton;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.monster.zombie.ZombifiedPiglin;
import net.minecraft.world.entity.raid.Raider;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Der Kopf eines Monsters (seit 2.0). Ohne Ziel horcht es auf, sieht nach, folgt einer Spur, sucht die Umgebung ab und legt sich auf die Lauer; mit einem
 * Spieler als Ziel merkt es sich, wo es ihn zuletzt sah, ob es ihn überhaupt erreichen kann, ob er sich gerade heilt, und weicht aus, was es schon kennt.
 * Laufen und Blicken übernehmen dabei {@link SeekGoal} (ohne Ziel) und {@link PressGoal} (im Kampf); das gewohnte Zuschlagen bleibt, wie es ist. Lebt nur
 * auf dem Server und wird nicht gespeichert.
 */
public final class Mind {
    /** Was es umtreibt, solange es kein Ziel hat. */
    public enum Mood {
        /** Nichts: Es lebt sein gewohntes Leben. */
        CALM,
        /** Es horcht auf und sieht hin. */
        LISTENING,
        /** Es geht nachsehen. */
        CURIOUS,
        /** Es folgt einer Spur. */
        TRACKING,
        /** Es sucht die Umgebung ab. */
        SEARCHING,
        /** Es lauert, still und versteckt. */
        LURKING
    }

    private static final Identifier RUSH = KingdomsAtWar.id("mind_rush");
    /** So lange (Ticks) muss ein Spieler unerreichbar sein, bis es etwas anderes versucht. */
    static final int STUCK = 60;
    /** So nah (Blöcke) muss er einem Lauernden kommen. */
    static final double SPRING = 6.5;
    /** Höchstens so viele lauern zugleich auf denselben Spieler. */
    static final int MOST_LURKERS = 3;
    /** So schnell setzt es nach, wenn er sich heilt oder isst (Zuschlag aufs Tempo), und so schnell springt es aus dem Versteck. */
    static final double PRESS = 0.25;
    static final double AMBUSH = 0.35;
    /** Wer einen Spieler jagt oder sucht, sieht sich weiter nach einem Weg um (viele Monster fänden mit 12 bis 16 Blöcken nicht einmal um eine Mauer herum). */
    private static final float WAY = 32.0f;
    private static final float WAY_CALM = 16.0f;

    private final Mob mob;
    private Wits wits = Wits.NONE;
    private long read = -10000L;
    /** Tests: Nur dieser Spieler kümmert es. */
    @Nullable UUID only;
    /** Tests: Findet es ihn nicht, legt es sich auf jeden Fall auf die Lauer. */
    boolean sly;

    // ---- ohne Ziel
    private Mood mood = Mood.CALM;
    private int t;
    private int wait;
    private int idle;
    private int onWay;
    private int failed;
    private int repath;
    private int patience;
    private int stalled;
    private @Nullable UUID prey;
    private Vec3 place = Vec3.ZERO;
    private Vec3 heading = Vec3.ZERO;
    private @Nullable Vec3 walking;
    private long step;
    private final List<Vec3> spots = new ArrayList<>();
    private float scan;
    private float attention;
    /** So lange (Ticks) lässt seine Aufmerksamkeit nicht nach. */
    private int held;
    private boolean settled;
    /** So oft hat es sich schon ein anderes Versteck gesucht, weil es das erste nicht erreichte. */
    private int tries;
    private boolean eager;
    private boolean springs;
    private int watched;
    private long hides;
    private long signed = -10000L;
    /** Bis dahin schnuppert es keiner Spur mehr nach (es hat gerade erst vergeblich gesucht). */
    private long weary;
    private long pathed = -10000L;
    private boolean reachable;

    // ---- mit einem Spieler als Ziel
    private @Nullable ServerPlayer hunted;
    private Vec3 lastSeen = Vec3.ZERO;
    private Vec3 lastWay = Vec3.ZERO;
    private long seenAt;
    int stuck;
    private int dim;
    private int hop;
    private int dodge;
    private long rushEnds;
    long flankRest;
    long stoneRest;
    long coverRest;
    long arcRest;

    Mind(Mob mob) {
        this.mob = mob;
    }

    public Mob mob() {
        return this.mob;
    }

    public Mood mood() {
        return this.mood;
    }

    ServerLevel level() {
        return (ServerLevel) this.mob.level();
    }

    Wits wits() {
        long now = this.level().getGameTime();
        if (now - this.read >= 100L || now < this.read) {
            this.read = now;
            this.wits = Wits.read(this.mob);
        }
        return this.wits;
    }

    /** Tut es gerade etwas Eigenes, bei dem man es nicht stört (ein besonderer Angriff, eine Kunst, eine Bewegung der Zombies)? */
    boolean busy() {
        return Combat.current(this.mob) != null || this.mob instanceof DungeonMonster dungeon && dungeon.busy()
                || this.mob instanceof Shambler shambler && shambler.motor().occupied()
                || this.mob instanceof PlantCreeper creeper && (creeper.motor().busy() || creeper.getSwelling(1.0f) > 0.0f)
                || this.mob instanceof Crawls crawls && crawls.crawler() != null && (crawls.crawler().busy() || crawls.crawler().act().own())
                || this.mob instanceof RealmWarriorEntity warrior && warrior.fighter() != null && warrior.fighter().busy();
    }

    // =====================================================================================
    // Jeder Tick
    // =====================================================================================

    void tick() {
        ServerLevel level = this.level();
        long now = level.getGameTime();
        if (this.held > 0) {
            this.held--;
        } else if (this.attention > 0.0f) {
            this.attention -= 0.02f;
        }
        if (this.hop > 0) {
            this.hop--;
        }
        if (this.dodge > 0) {
            this.dodge--;
        }
        if (this.rushEnds > 0L && now >= this.rushEnds) {
            this.rushEnds = 0L;
            this.pace(0.0);
        }
        if (!this.mob.isAlive() || this.mob.isNoAi()) {
            return;
        }
        if (!Minds.awake(level)) {
            // eben abgeschaltet: Es ist wieder ein Monster wie eh und je
            if (this.mood != Mood.CALM || this.hunted != null) {
                this.hunted = null;
                this.stuck = 0;
                this.forget();
            }
            return;
        }
        LivingEntity target = this.mob.getTarget();
        if (target instanceof ServerPlayer player && Prey.fair(player)) {
            if (this.hunted != player) {
                this.spotted(level, player, now);
            }
            this.hunt(level, player, now);
            return;
        }
        if (this.hunted != null) {
            ServerPlayer was = this.hunted;
            this.hunted = null;
            this.mob.getNavigation().setRequiredPathLength(WAY_CALM);
            Prey.of(was).ring.leave(this.mob);
            if (target == null) {
                this.lost(level, was, now);
            }
        }
        if (target != null) {
            this.mood = Mood.CALM;
            return;
        }
        if (this.mood == Mood.CALM) {
            if ((this.mob.tickCount + this.mob.getId()) % 30 == 0 && now >= this.weary && this.wits().walks() && this.wits().hunts() && Senses.open(level)) {
                this.sniff(level, now);
            }
        } else if (++this.stalled > 100) {
            // etwas anderes hält es fest (es flieht vor der Sonne, sitzt im Boot …): Dann vergisst es die Sache
            this.forget();
        }
    }

    // =====================================================================================
    // Ohne Ziel: aufhorchen, nachsehen, spüren
    // =====================================================================================

    /** Kümmert es, was dieser Spieler gerade tut? (Es hat kein Ziel, streift frei umher, und es würde ihn angreifen, wenn es ihn sähe.) */
    boolean listens(ServerLevel level, ServerPlayer player) {
        if (this.only != null && !this.only.equals(player.getUUID())) {
            return false;
        }
        return this.mob.isAlive() && !this.mob.isNoAi() && this.mob.getTarget() == null && this.mood != Mood.LURKING && !this.mob.isPassenger() && !this.mob.isVehicle()
                && !this.mob.isSleeping() && !this.mob.isLeashed() && this.wits().walks() && this.wits().hunts()
                && !(this.mob instanceof Raider raider && raider.hasActiveRaid()) && Prey.of(player).room(this.mob) && Wits.wants(level, this.mob, player);
    }

    /** Es hört etwas von ihm. {@code clarity}: 0 (gerade noch) bis 1 (gleich daneben). */
    void hear(ServerLevel level, ServerPlayer player, Vec3 at, float clarity) {
        double off = (1.0 - clarity) * 3.0;
        Vec3 there = at.add((this.mob.getRandom().nextDouble() - 0.5) * 2.0 * off, 0.0, (this.mob.getRandom().nextDouble() - 0.5) * 2.0 * off);
        this.notice(level, player, there, 0.2f + 0.7f * clarity);
    }

    /** Etwas weht nur alle zwei Sekunden herüber (Blut, ein Licht in der Nacht): Bis zum nächsten Mal vergisst es das nicht. */
    void sense(ServerLevel level, ServerPlayer player, float weight) {
        this.held = 70;
        this.notice(level, player, player.position(), weight);
    }

    /** Es bemerkt etwas; erst wenn es sich häuft (oder deutlich genug ist), geht es nachsehen. */
    void notice(ServerLevel level, ServerPlayer player, Vec3 at, float weight) {
        this.attention = Math.min(1.6f, this.attention + weight);
        if (this.attention < 1.0f) {
            if (this.mood == Mood.CALM) {
                this.enter(Mood.LISTENING, player);
                this.place = at;
            }
            return;
        }
        if (this.stays(level, at)) {
            if (this.mood == Mood.CALM) {
                this.enter(Mood.LISTENING, player);
            }
            this.place = at;
            return;
        }
        this.go(level, player, at, 6 + this.mob.getRandom().nextInt(8));
    }

    /** Wer Wache steht, an seinen Platz gebunden ist oder in der Sonne verbrennen würde, sieht nur hin. */
    private boolean stays(ServerLevel level, Vec3 at) {
        return this.mob instanceof RealmWarriorEntity warrior && warrior.holdsPost() || this.mob.hasHome() && !this.mob.isWithinHome(at)
                || this.burns() && level.isBrightOutside() && level.canSeeSky(BlockPos.containing(at).above());
    }

    /** Verbrennt es in der Sonne? */
    private boolean burns() {
        boolean undead = this.mob instanceof Zombie && !(this.mob instanceof Husk) && !(this.mob instanceof ZombifiedPiglin)
                || this.mob instanceof AbstractSkeleton && !(this.mob instanceof WitherSkeleton) && !(this.mob instanceof Parched);
        return this.mob instanceof VampireEntity || undead && this.mob.getItemBySlot(EquipmentSlot.HEAD).isEmpty();
    }

    private void go(ServerLevel level, ServerPlayer player, Vec3 at, int delay) {
        boolean fresh = this.mood == Mood.CALM || this.mood == Mood.LISTENING;
        if (this.mood != Mood.CURIOUS) {
            this.enter(Mood.CURIOUS, player);
            this.wait = delay;
        } else {
            this.t = Math.min(this.t, this.wait + 1);
        }
        this.place = at;
        if (fresh) {
            this.sign(level, player, true);
            if (this.mob.getRandom().nextBoolean()) {
                this.mob.playAmbientSound();
            }
        }
    }

    private void enter(Mood next, ServerPlayer player) {
        this.mood = next;
        this.prey = player.getUUID();
        this.t = 0;
        this.idle = 0;
        this.onWay = 0;
        this.failed = 0;
        this.repath = 0;
        this.stalled = 0;
        this.walking = null;
        this.settled = false;
        this.watched = 0;
        this.mob.getNavigation().setRequiredPathLength(WAY);
        if (next == Mood.CURIOUS || next == Mood.TRACKING || next == Mood.SEARCHING) {
            Prey.of(player).seeks(this.mob);
        }
    }

    /** Es lässt es gut sein und bleibt stehen. */
    private void calm() {
        this.forget();
        this.mob.getNavigation().stop();
    }

    private void forget() {
        this.mob.getNavigation().setRequiredPathLength(WAY_CALM);
        this.mood = Mood.CALM;
        this.prey = null;
        this.spots.clear();
        this.attention = 0.0f;
        this.stalled = 0;
    }

    private void sign(ServerLevel level, ServerPlayer player, boolean wonders) {
        long now = level.getGameTime();
        if (now - this.signed < (wonders ? 100L : 240L)) {
            return;
        }
        this.signed = now;
        Signs.show(level, this.mob, Prey.of(player), wonders ? ModParticles.SIGN_WONDER.get() : ModParticles.SIGN_ALERT.get());
    }

    /** Für die Tests: warum es seine Spur (nicht) aufnimmt. */
    String nose(ServerPlayer player) {
        long now = this.level().getGameTime();
        Prey its = Prey.of(player);
        return this.mood + ", Punkt " + its.find(this.mob.position(), 4.5, now - Prey.BLOOD_SCENT) + " von " + its.trailLength() + ", müde " + Math.max(0L, this.weary - now)
                + ", horcht " + this.listens(this.level(), player) + ", bleibt " + this.stays(this.level(), this.mob.position()) + ", geht " + this.wits().walks() + ", Platz "
                + its.room(this.mob) + ", will " + Wits.wants(this.level(), this.mob, player);
    }

    /** Liegt hier die Spur eines Spielers, den es jagen würde? */
    private void sniff(ServerLevel level, long now) {
        for (ServerPlayer player : level.players()) {
            double far = player.distanceToSqr(this.mob);
            if (far > 96.0 * 96.0 || !Prey.fair(player)) {
                continue;
            }
            Prey its = Prey.of(player);
            if (its.trailLength() == 0) {
                continue;
            }
            long found = its.find(this.mob.position(), 4.5, now - Prey.BLOOD_SCENT);
            if (found >= 0L && this.listens(level, player) && !this.stays(level, this.mob.position()) && this.mob.getRandom().nextFloat() < 0.6f) {
                this.enter(Mood.TRACKING, player);
                this.step = found;
                this.sign(level, player, true);
                Tip.TRACKED.tell(player);
                return;
            }
        }
    }

    // =====================================================================================
    // Ohne Ziel: was SeekGoal jeden Tick ausführt
    // =====================================================================================

    boolean seeking() {
        return this.mood != Mood.CALM && this.mob.getTarget() == null;
    }

    /** Sucht es (und zählt damit zu denen, die sich auf den Weg gemacht haben)? */
    boolean underway() {
        return this.mood == Mood.CURIOUS || this.mood == Mood.TRACKING || this.mood == Mood.SEARCHING;
    }

    void seek() {
        ServerLevel level = this.level();
        this.stalled = 0;
        this.t++;
        switch (this.mood) {
            case CALM -> {
            }
            case LISTENING -> {
                this.mob.getNavigation().stop();
                this.look(this.place);
                if (this.t > 30) {
                    this.mood = Mood.CALM;
                }
            }
            case CURIOUS -> this.investigate(level);
            case TRACKING -> this.track(level);
            case SEARCHING -> this.search(level);
            case LURKING -> this.lurk(level);
        }
    }

    private @Nullable ServerPlayer player(ServerLevel level) {
        return this.prey != null && level.getPlayerByUUID(this.prey) instanceof ServerPlayer player && Prey.fair(player) ? player : null;
    }

    private void investigate(ServerLevel level) {
        if (this.t <= this.wait) {
            this.mob.getNavigation().stop();
            this.look(this.place);
            return;
        }
        if (this.near(this.place, 2.4) || this.t > 420 || !this.walk(this.place, 1.0)) {
            this.look(level, this.near(this.place, 5.0) ? this.place : this.mob.position(), Vec3.ZERO, 2 + this.mob.getRandom().nextInt(2));
        }
    }

    /** Es folgt den Punkten der Spur der Reihe nach, bis zu ihrem Ende. */
    private void track(ServerLevel level) {
        ServerPlayer player = this.player(level);
        if (player == null || this.t > 1800) {
            this.calm();
            return;
        }
        Prey its = Prey.of(player);
        Prey.Step here = its.step(this.step);
        if (here == null) {
            this.look(level, this.mob.position(), this.heading, 3);
            return;
        }
        // Es überspringt, woran es schon vorbei ist
        for (long ahead = this.step + 5; ahead > this.step; ahead--) {
            Prey.Step next = its.step(ahead);
            if (next != null && next.part() == here.part() && this.near(next.pos(), 2.2)) {
                this.step = ahead;
                here = next;
                break;
            }
        }
        if (this.near(here.pos(), 2.0)) {
            Prey.Step next = its.step(this.step + 1);
            if (next != null) {
                this.heading = next.pos().subtract(here.pos());
            }
            if (next == null || next.part() != here.part() || here.faint() && this.mob.getRandom().nextFloat() < 0.3f) {
                // Hier hört sie auf: am Wasser, wo er geschlichen ist, oder weil er in der Nähe sein muss
                this.look(level, here.pos(), next == null ? its.speed() : this.heading, 3 + this.mob.getRandom().nextInt(2));
                return;
            }
            this.step++;
            here = next;
        }
        if (this.t % 70 == 30) {
            this.mob.playAmbientSound();
        }
        Prey.Step aim = its.step(this.step + 1);
        if (!this.walk(aim != null && aim.part() == here.part() ? aim.pos() : here.pos(), 1.05)) {
            this.look(level, this.mob.position(), this.heading, 3);
        }
    }

    /** Es beginnt, rings um diese Stelle nachzusehen. */
    private void look(ServerLevel level, Vec3 center, Vec3 way, int count) {
        ServerPlayer player = this.player(level);
        if (player == null) {
            this.calm();
            return;
        }
        this.enter(Mood.SEARCHING, player);
        this.place = center;
        this.spots.clear();
        this.spots.addAll(Spots.search(level, this.mob, center, way, count));
    }

    private void search(ServerLevel level) {
        if (this.spots.isEmpty() || this.t > 700) {
            this.giveUp(level);
            return;
        }
        Vec3 spot = this.spots.getFirst();
        if (this.idle > 0) {
            // Es steht und sieht sich nach beiden Seiten um
            this.mob.getNavigation().stop();
            float yaw = this.scan + 75.0f * Mth.sin(this.idle * 0.28f);
            this.look(this.mob.getEyePosition().add(Vec3.directionFromRotation(0.0f, yaw).scale(6.0)));
            if (--this.idle == 0) {
                this.spots.removeFirst();
                this.onWay = 0;
                this.walking = null;
            }
            return;
        }
        if (this.near(spot, 1.8)) {
            this.idle = 18 + this.mob.getRandom().nextInt(14);
            this.scan = this.mob.getYRot();
        } else if (++this.onWay > 160 || !this.walk(spot, 1.05)) {
            this.spots.removeFirst();
            this.onWay = 0;
            this.failed = 0;
            this.walking = null;
        }
    }

    /** Es hat ihn nicht gefunden: Manche legen sich auf die Lauer, die anderen gehen wieder ihrer Wege. */
    private void giveUp(ServerLevel level) {
        ServerPlayer player = this.player(level);
        Style style = Combat.style(this.mob);
        boolean sly = this.sly || style != null && style.temper() == Temper.LAUERND || this.mob.getRandom().nextFloat() < 0.35f;
        // (ein Creeper neben der Haustür kostete die halbe Wand: Der zieht weiter)
        if (player == null || !sly || Wits.brain(this.mob) || this.mob instanceof Creeper || !this.lie(level, player)) {
            this.weary = level.getGameTime() + 240L + this.mob.getRandom().nextInt(200);
            this.calm();
        }
    }

    /** Es sucht sich ein Versteck in seiner Nähe: neben der Tür, durch die er ging, oder hinter der nächsten Ecke. */
    boolean lie(ServerLevel level, ServerPlayer player) {
        if (Prey.of(player).home() || player.distanceToSqr(this.mob) > 40.0 * 40.0 || Minds.lurkers(player) >= MOST_LURKERS || !Senses.open(level)) {
            return false;
        }
        Vec3 lost = this.lastSeen.distanceToSqr(this.mob.position()) < 24.0 * 24.0 ? this.lastSeen : this.place;
        Vec3 spot = Spots.besideDoor(level, this.mob, lost);
        if (spot == null) {
            spot = Spots.hide(level, this.mob, player.getEyePosition(), 3.0, 30.0);
        }
        if (spot == null || this.stays(level, spot)) {
            return false;
        }
        this.lurkAt(player, spot, lost, false);
        return true;
    }

    /**
     * Es legt sich dort auf die Lauer und sieht dorthin, woher er kommen müsste. {@code eager}: Es wartet nur, bis es wieder an ihn herankommt (er war auf einem
     * Pfeiler) – dann muss er ihm nicht erst vor die Füße laufen.
     */
    void lurkAt(ServerPlayer player, Vec3 spot, Vec3 watch, boolean eager) {
        this.enter(Mood.LURKING, player);
        this.tries = 0;
        this.eager = eager;
        this.place = spot;
        this.heading = watch;
        this.patience = 1200 + this.mob.getRandom().nextInt(600);
    }

    private void lurk(ServerLevel level) {
        ServerPlayer player = this.player(level);
        if (player == null || this.t > this.patience || player.distanceToSqr(this.mob) > 56.0 * 56.0) {
            this.calm();
            return;
        }
        if (this.t % 20 == 1) {
            this.mob.ambientSoundTime = -this.mob.getAmbientSoundInterval();      // kein Laut
        }
        if (!this.settled) {
            this.settled = this.there(this.place) || (++this.onWay > 240 || !this.walk(this.place, 1.1, 0)) && !this.elsewhere(level, player);
        } else {
            this.mob.getNavigation().stop();
            this.look(this.heading.add(0.0, 1.0, 0.0));
        }
        double far = this.mob.distanceTo(player);
        if (this.eager && this.t > 60 && this.t % 40 == 0 && far < 32.0 && this.canReach(player)) {
            this.spring(level, player);
            return;
        }
        if (this.t % 5 != 0) {
            return;
        }
        boolean sees = this.mob.getSensing().hasLineOfSight(player);
        boolean shoots = !this.wits().melee();              // (wer schießt oder zaubert, muss nicht erst zu ihm hin)
        if (far < (shoots ? SPRING * 2.0 : SPRING) && (far < 2.5 || sees) && (shoots || this.canReach(player))) {
            this.spring(level, player);
        } else if (this.settled && sees && far < 28.0) {
            // Sieht er es dort eine gute Sekunde lang an, ist es entdeckt
            this.watched = looksAt(player, this.mob) ? this.watched + 5 : Math.max(0, this.watched - 5);
            if (this.watched >= 25 && (shoots || this.canReach(player))) {
                this.spring(level, player);
            } else if (this.watched >= 25 || this.eager) {
                this.rehide(level, player);
            }
        } else {
            this.watched = 0;
        }
    }

    /** Es ist nicht bis zu seinem Versteck gekommen: Es sucht sich von hier aus noch einmal eines ({@code false}: Dann bleibt es eben, wo es ist). */
    private boolean elsewhere(ServerLevel level, ServerPlayer player) {
        if (this.tries++ >= 3) {
            return false;
        }
        Vec3 spot = this.eager ? null : Spots.besideDoor(level, this.mob, this.heading);
        if (spot == null) {
            spot = Spots.hide(level, this.mob, player.getEyePosition(), 3.0, 30.0);
        }
        if (spot == null || this.stays(level, spot)) {
            return false;
        }
        this.place = spot;
        this.onWay = 0;
        this.walking = null;
        return true;
    }

    /** Man sieht es dort, und es kommt nicht an ihn heran: Es sucht sich ein besseres Versteck. */
    private void rehide(ServerLevel level, ServerPlayer player) {
        long now = level.getGameTime();
        this.watched = 0;
        if (now < this.hides) {
            return;
        }
        this.hides = now + 100L;
        Vec3 spot = Spots.hide(level, this.mob, player.getEyePosition(), 5.0, 36.0);
        if (spot != null && !this.stays(level, spot)) {
            this.place = spot;
            this.settled = false;
            this.onWay = 0;
        }
    }

    /** Sieht er genau dorthin? */
    private static boolean looksAt(ServerPlayer player, Mob mob) {
        Vec3 to = mob.getBoundingBox().getCenter().subtract(player.getEyePosition());
        return to.lengthSqr() < 1.0 || player.getViewVector(1.0f).dot(to.normalize()) > 0.965;
    }

    /** Er ist nahe genug: Es bricht aus dem Versteck. */
    private void spring(ServerLevel level, ServerPlayer player) {
        this.springs = true;
        this.mob.setTarget(player);
        this.springs = false;
        if (this.mob.getTarget() != player) {
            return;
        }
        this.mood = Mood.CALM;
        this.signed = -10000L;
        this.rush(AMBUSH, 30);
        this.mob.playAmbientSound();
    }

    /** Lauert es gerade auf ihn und ist noch nicht so weit? Dann verrät es sich nicht (es sei denn, er hat es getroffen). */
    boolean holdsBack(ServerPlayer player) {
        return this.mood == Mood.LURKING && !this.springs && player.getUUID().equals(this.prey)
                && !(this.mob.getLastHurtByMob() == player && this.mob.tickCount - this.mob.getLastHurtByMobTimestamp() < 60);
    }

    private boolean canReach(ServerPlayer player) {
        long now = this.level().getGameTime();
        if (now - this.pathed >= 20L || now < this.pathed) {
            this.pathed = now;
            Path path = this.mob.getNavigation().createPath(player, 1);
            this.reachable = path != null && path.canReach() || this.mob.isWithinMeleeAttackRange(player);
        }
        return this.reachable;
    }

    private void look(Vec3 at) {
        if (Wits.brain(this.mob)) {
            this.mob.getBrain().setMemory(MemoryModuleType.LOOK_TARGET, new BlockPosTracker(BlockPos.containing(at)));
        }
        this.mob.getLookControl().setLookAt(at.x, at.y, at.z, 20.0f, this.mob.getMaxHeadXRot());
    }

    boolean near(Vec3 to, double by) {
        double dx = to.x - this.mob.getX();
        double dz = to.z - this.mob.getZ();
        return dx * dx + dz * dz < by * by && Math.abs(to.y - this.mob.getY()) < 3.0;
    }

    /** Steht es genau dort (die Breiten kommen nicht ganz bis zur Mitte)? */
    boolean there(Vec3 to) {
        return this.near(to, 0.8 + Math.max(0.0, this.mob.getBbWidth() - 0.9));
    }

    private boolean walk(Vec3 to, double speed) {
        return this.walk(to, speed, 1);
    }

    /** Geht dorthin, bis auf {@code by} Blöcke heran (der Weg wird nur alle paar Ticks neu gesucht). {@code false}: Es kommt nicht hin. */
    private boolean walk(Vec3 to, double speed, int by) {
        if (this.walking == null || this.walking.distanceToSqr(to) > 1.0) {
            this.walking = to;
            this.failed = 0;
            this.repath = 0;
        } else if (!this.mob.getNavigation().isDone()) {
            return true;
        }
        if (--this.repath > 0) {
            return true;
        }
        this.repath = 8;
        if (Wits.brain(this.mob)) {
            // Borstlinge und Keiler laufen nur, wohin ihr Gedächtnis sie schickt
            this.mob.getBrain().setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(to, (float) speed, by));
            return ++this.failed < 10;
        }
        if (!this.mob.getNavigation().moveTo(to.x, to.y, to.z, by, speed) || this.mob.getNavigation().isDone()) {
            this.failed++;
        }
        return ++this.failed < 6;
    }

    // =====================================================================================
    // Mit einem Spieler als Ziel
    // =====================================================================================

    private void spotted(ServerLevel level, ServerPlayer player, long now) {
        this.hunted = player;
        this.mood = Mood.CALM;
        this.lastSeen = player.position();
        this.lastWay = Vec3.ZERO;
        this.seenAt = now;
        this.stuck = 0;
        this.dim = 0;
        this.mob.getNavigation().setRequiredPathLength(WAY);
        if (this.wits().walks()) {
            this.sign(level, player, false);
        }
    }

    private void hunt(ServerLevel level, ServerPlayer player, long now) {
        Prey its = Prey.of(player);
        its.hunted = now;
        Wits can = this.wits();
        if (can == Wits.NONE) {
            return;
        }
        boolean sees = this.mob.getSensing().hasLineOfSight(player);
        if (sees) {
            this.lastSeen = player.position();
            this.lastWay = its.speed();
            this.seenAt = now;
        }
        if (!can.walks() || this.mob.isPassenger()) {
            return;
        }
        double far = flat(this.mob, player);
        int beat = this.mob.tickCount + this.mob.getId();
        if (beat % 4 == 0 && heals(player)) {
            its.opening = Math.max(its.opening, now + 24L);
        }
        boolean opening = its.opening > now;
        if (can.melee() && far < 16.0 && this.ringed()) {
            its.ring.join(this.mob, player, now, opening);
        }
        if (can.melee() || this.brawls()) {
            if (opening && far > 2.4 && far < 14.0 && sees) {
                this.rush(PRESS, 8);
            }
            if (beat % 20 == 0) {
                this.reach(player, sees, far);
            }
        }
        if (beat % 10 == 0) {
            this.lose(player, its, sees, now);
        }
        if (beat % 3 == 0) {
            this.evade(level, player, its, now, far);
        }
    }

    /**
     * Mittelgroße Nahkämpfer stellen sich im Kreis auf. Das Kleinzeug wimmelt, die Kolosse warten auf niemanden, Kriecher und Leerwandler haben ihre eigene Art, und
     * die Truppen der Reiche ihr eigenes Gefecht.
     */
    boolean ringed() {
        return this.mob.getBbWidth() >= 0.5f && this.mob.getBbWidth() <= 1.6f && !(this.mob instanceof RealmWarriorEntity) && !(this.mob instanceof Creeper)
                && !(this.mob instanceof Enderman);
    }

    /** Schlägt es zu, ohne dass es an seinen Zielen abzulesen wäre: die Krieger der Reiche, die Borstlinge und Keiler ohne Fernwaffe. */
    private boolean brawls() {
        if (this.mob instanceof RealmWarriorEntity warrior) {
            return warrior.fighter() != null && warrior.fighter().style().way() == TroopStyle.Way.LINE;
        }
        Family family = Family.of(this.mob);
        return family != null && family.brain() && !Family.ranged(this.mob, family);
    }

    static double flat(Mob mob, LivingEntity target) {
        double dx = target.getX() - mob.getX();
        double dz = target.getZ() - mob.getZ();
        return Math.sqrt(dx * dx + dz * dz);
    }

    /** Isst oder trinkt er gerade? */
    static boolean heals(ServerPlayer player) {
        if (!player.isUsingItem()) {
            return false;
        }
        ItemUseAnimation use = player.getUseItem().getUseAnimation();
        return use == ItemUseAnimation.EAT || use == ItemUseAnimation.DRINK;
    }

    /** Kommt es überhaupt zu ihm (er steht auf einem Pfeiler, hat sich eingemauert)? Einen Weg sucht es dafür nur, wenn es verdächtig aussieht. */
    private void reach(ServerPlayer player, boolean sees, double far) {
        boolean close = this.mob.isWithinMeleeAttackRange(player);
        double up = player.getY() - this.mob.getY();
        boolean odd = !close && far < 24.0 && (up > 1.3 || up < -3.0 || far < 3.0 || !sees);
        if (odd && !player.isPassenger() && !player.isFallFlying() && !this.busy()) {
            Path path = this.mob.getNavigation().createPath(player, 1);
            odd = path == null || !path.canReach();
        } else {
            odd = false;
        }
        this.stuck = odd ? this.stuck + 20 : Math.max(0, this.stuck - 40);
    }

    /** Im Dunkeln oder im hohen Gras verliert es ihn auch dann, wenn nichts dazwischensteht. */
    private void lose(ServerPlayer player, Prey its, boolean sees, long now) {
        double range = this.mob.getAttributeValue(Attributes.FOLLOW_RANGE) * its.visibility() * 1.15;
        boolean hit = this.mob.getLastHurtByMob() == player && this.mob.tickCount - this.mob.getLastHurtByMobTimestamp() < 100;
        this.dim = !hit && this.mob.distanceTo(player) > Math.max(range, 5.0) ? this.dim + 10 : 0;
        boolean unseen = !sees && now - this.seenAt > 120L && this.mob.targetSelector.getAvailableGoals().stream().noneMatch(WrappedGoal::isRunning);
        if (this.dim >= 70 || unseen) {
            this.drop();
        }
    }

    /** Es lässt von seinem Ziel ab (auch die Ziele, die es ihm gleich wieder setzen würden). */
    void drop() {
        for (WrappedGoal goal : List.copyOf(this.mob.targetSelector.getAvailableGoals())) {
            if (goal.isRunning()) {
                goal.stop();
            }
        }
        this.mob.setTarget(null);
    }

    /** Es kennt seine Kniffe schon: Vor Geschossen springt es zur Seite, vor Sprungschlägen zurück. */
    private void evade(ServerLevel level, ServerPlayer player, Prey its, long now, double far) {
        if (!this.mob.onGround() || this.busy() || this.mob.isBaby() || this.mob instanceof Shambler && ZombieMotor.crawls(this.mob)) {
            return;
        }
        boolean slow = this.mob instanceof Shambler;
        if (this.dodge <= 0 && (its.habits.knows(Habits.Trick.ARROWS, now) || its.habits.knows(Habits.Trick.SPELLS, now))) {
            Vec3 side = Dodge.side(level, this.mob, slow ? 5.0 : 8.0);
            if (side != null) {
                this.dodge = 36;
                if (this.mob.getRandom().nextFloat() < 0.65f) {
                    Dodge.jump(level, this.mob, side, slow ? 0.42 : 0.72, slow ? 0.18 : 0.3);
                    return;
                }
            }
        }
        if (this.hop <= 0 && far < 3.8 && its.habits.knows(Habits.Trick.LEAPS, now) && !player.onGround() && player.getDeltaMovement().y < 0.12 && !player.isInWater()
                && !player.onClimbable() && !player.getAbilities().flying) {
            this.hop = 44;
            Vec3 away = this.mob.position().subtract(player.position()).multiply(1.0, 0.0, 1.0);
            if (away.lengthSqr() > 1.0e-4 && this.mob.getRandom().nextFloat() < 0.6f) {
                Dodge.jump(level, this.mob, away.normalize(), slow ? 0.36 : 0.62, slow ? 0.16 : 0.27);
            }
        }
    }

    // =====================================================================================
    // Er ist weg
    // =====================================================================================

    private void lost(ServerLevel level, ServerPlayer player, long now) {
        if (this.mood == Mood.LURKING || !this.wits().walks() || !this.wits().hunts() || !Senses.open(level) || player.level() != level || !Prey.fair(player)
                || this.mob.isPassenger() || this.mob.isLeashed() || this.stays(level, this.lastSeen) || this.mob instanceof Raider raider && raider.hasActiveRaid()) {
            return;
        }
        Prey its = Prey.of(player);
        if (its.home() || !its.room(this.mob)) {
            return;
        }
        this.alarm(level, player);
        long found = its.find(this.lastSeen, 6.0, this.seenAt - 60L);
        this.enter(found >= 0L ? Mood.TRACKING : Mood.SEARCHING, player);
        this.heading = this.lastWay;
        if (found >= 0L) {
            this.step = found;
            return;
        }
        this.place = this.lastSeen;
        this.spots.clear();
        this.spots.add(this.lastSeen);
        this.spots.addAll(Spots.search(level, this.mob, this.lastSeen, this.lastWay, 4));
    }

    /** Es ruft ein paar andere herbei: Sie helfen suchen. */
    private void alarm(ServerLevel level, ServerPlayer player) {
        int called = 0;
        for (Mind other : Minds.around(level, this.mob.position(), 20.0)) {
            if (other == this || other.mood != Mood.CALM && other.mood != Mood.LISTENING || !other.listens(level, player) || other.stays(level, this.lastSeen)) {
                continue;
            }
            Vec3 there = this.lastSeen.add((this.mob.getRandom().nextDouble() - 0.5) * 9.0, 0.0, (this.mob.getRandom().nextDouble() - 0.5) * 9.0);
            other.go(level, player, there, 12 + this.mob.getRandom().nextInt(16));
            if (++called >= 4) {
                break;
            }
        }
        if (called > 0) {
            this.mob.playAmbientSound();
        }
    }

    // =====================================================================================
    // Tempo
    // =====================================================================================

    /** Für so viele Ticks schneller (Zombies nur halb so sehr: Sie sollen langsam bleiben). */
    void rush(double power, int ticks) {
        long until = this.level().getGameTime() + ticks;
        if (this.rushEnds == 0L) {
            this.pace(power * Family.pace(this.mob));
        }
        this.rushEnds = Math.max(this.rushEnds, until);
    }

    private void pace(double amount) {
        AttributeInstance speed = this.mob.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) {
            speed.removeModifier(RUSH);
            if (amount != 0.0) {
                speed.addTransientModifier(new AttributeModifier(RUSH, amount, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            }
        }
    }

    public boolean rushing() {
        return this.rushEnds > 0L;
    }

    @Nullable ServerPlayer hunted() {
        return this.hunted;
    }
}
