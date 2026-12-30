package io.github.sirschrolli.kingdomsatwar.entity.mind;

import io.github.sirschrolli.kingdomsatwar.entity.combat.Combat;

import io.github.sirschrolli.kingdomsatwar.registry.ModParticles;
import java.util.EnumSet;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BlocksAttacks;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Wie sich ein Monster im Kampf auf den Spieler einstellt (seit 2.0). Für eine Weile übernimmt es das Laufen vom gewohnten Zuschlagen: Es hält den Kreis und
 * wartet, bis es an der Reihe ist; es geht um einen erhobenen Schild herum (oder schlägt ihn beiseite, wenn es ihn schon kennt); es schneidet einem
 * Fliehenden den Weg ab; es läuft im Zickzack auf einen Schützen zu; und kommt es nicht an ihn heran, wirft es Steine oder geht in Deckung und lauert.
 * Die besonderen Angriffe ({@link Combat}) gehen immer vor.
 */
public final class PressGoal extends Goal {
    /** Was es gerade tut. */
    public enum Step {
        RING, ARC, FLANK, BASH, CUT, WEAVE, STONE, COVER
    }

    /** Näher als das (Blöcke) hält es den Kreis; sind es genug, fächern sie schon von so weit auf. */
    private static final double RING_FROM = 7.5;
    private static final double FAN_FROM = 15.0;
    /** So lange (Ticks) schwenkt es höchstens zu seiner Seite, bevor es angreift. */
    private static final int ARC_FOR = 60;
    /** So lange (Ticks) versucht es, um den Schild herumzukommen. */
    private static final int FLANK_FOR = 76;
    /** So lange (Ticks) holt es aus, bis es den Schild beiseiteschlägt; so lange (Sekunden) ist er dann unten. */
    static final int BASH_WINDUP = 14;
    static final float BASH_SECONDS = 1.6f;
    /** So lange hat er danach Ruhe davor. */
    static final int BASH_REST = 160;


    private final Mind mind;
    private final Mob mob;
    private @Nullable Step step;
    private int t;
    private int side = 1;
    private int sideTicks;
    private int repath;
    private int windup;
    private boolean done;
    private @Nullable Vec3 to;

    PressGoal(Mind mind) {
        this.mind = mind;
        this.mob = mind.mob();
        this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
    }

    /** Was es gerade tut (für Tests und Vorführungen). */
    public @Nullable Step step() {
        return this.step;
    }

    // =====================================================================================
    // Was jetzt?
    // =====================================================================================

    private @Nullable ServerPlayer player() {
        return this.mob.getTarget() instanceof ServerPlayer player && player == this.mind.hunted() ? player : null;
    }

    private boolean able() {
        return this.mob.isAlive() && !this.mob.isPassenger() && !this.mob.isNoAi() && !this.mind.busy() && this.mind.wits().walks();
    }

    @Override
    public boolean canUse() {
        ServerPlayer player = this.player();
        if (player == null || !this.able()) {
            return false;
        }
        this.step = this.decide(player);
        if (this.step != null && !Combat.free(this.mob, this)) {
            this.step = null;
        }
        return this.step != null;
    }

    private @Nullable Step decide(ServerPlayer player) {
        Wits can = this.mind.wits();
        if (!can.melee()) {
            return null;
        }
        long now = player.level().getGameTime();
        Prey prey = Prey.of(player);
        double far = Mind.flat(this.mob, player);
        boolean sees = this.mob.getSensing().hasLineOfSight(player);
        if (this.mind.stuck >= Mind.STUCK) {
            if (can.hands() && sees && far < 17.0) {
                return Step.STONE;
            }
            return can.climbs() && sees || now < this.mind.coverRest || !Senses.open(player.level()) ? null : Step.COVER;
        }
        if (this.waits(player, prey, far, now)) {
            return Step.RING;
        }
        if (sees && far > 3.6 && far < 12.0 && now >= this.mind.arcRest && this.mind.ringed() && prey.opening <= now && prey.ring.size() > 1
                && Math.abs(this.off(player, prey)) > 0.9) {
            return Step.ARC;
        }
        if (sees && far < 5.5 && player.isBlocking() && faces(player, this.mob)) {
            if (this.bashes(prey, now)) {
                return far < 3.4 ? Step.BASH : null;         // es kennt den Schild und ist an der Reihe: geradewegs heran
            }
            if (now >= this.mind.flankRest) {
                return Step.FLANK;
            }
        }
        if (sees && far > 5.0 && far < 22.0 && this.cuts(player, prey)) {
            return Step.CUT;
        }
        return sees && far > 6.0 && far < 26.0 && prey.habits.knows(Habits.Trick.ARROWS, now) ? Step.WEAVE : null;
    }

    private boolean waits(ServerPlayer player, Prey prey, double far, long now) {
        return this.mind.ringed() && far < (prey.ring.size() > Ring.LOOSE ? FAN_FROM : RING_FROM) && prey.opening <= now && !prey.ring.turn(this.mob, now);
    }

    /** Um wie viel (Bogenmaß) es neben seinem Platz im Kreis steht. */
    private double off(ServerPlayer player, Prey prey) {
        return Circle.wrap(prey.ring.place(this.mob, player) - Ring.angle(this.mob, player));
    }

    private boolean bashes(Prey prey, long now) {
        return this.mind.ringed() && prey.habits.knows(Habits.Trick.SHIELD, now) && now - prey.bashed > BASH_REST;
    }

    /** Sieht er dorthin, wo es steht (vor seinem Schild)? */
    static boolean faces(ServerPlayer player, Mob mob) {
        Vec3 to = mob.position().subtract(player.position()).multiply(1.0, 0.0, 1.0);
        Vec3 look = player.getViewVector(1.0f).multiply(1.0, 0.0, 1.0);
        return to.lengthSqr() < 1.0e-4 || look.lengthSqr() < 1.0e-4 || look.normalize().dot(to.normalize()) > -0.15;
    }

    /** Er läuft davon, und es steht so, dass es ihm den Weg abschneiden kann (nicht genau hinter ihm)? */
    private boolean cuts(ServerPlayer player, Prey prey) {
        Vec3 way = prey.speed().multiply(1.0, 0.0, 1.0);
        if (way.lengthSqr() < 0.12 * 0.12) {
            return false;
        }
        Vec3 to = player.position().subtract(this.mob.position()).multiply(1.0, 0.0, 1.0).normalize();
        double away = way.normalize().dot(to);
        return away > -0.2 && away < 0.9;
    }

    @Override
    public boolean canContinueToUse() {
        ServerPlayer player = this.player();
        if (player == null || this.step == null || this.done || !this.able()) {
            return false;
        }
        long now = player.level().getGameTime();
        Prey prey = Prey.of(player);
        double far = Mind.flat(this.mob, player);
        return switch (this.step) {
            case RING -> this.mind.stuck < Mind.STUCK && far < FAN_FROM + 2.0 && this.waits(player, prey, Math.min(far, 5.0), now);
            case ARC -> this.t < ARC_FOR && far > 2.4 && far < 14.0 && prey.opening <= now && Math.abs(this.off(player, prey)) > 0.4;
            case FLANK -> this.t < this.flankFor() && far < 7.0 && player.isBlocking() && faces(player, this.mob) && !this.bashes(prey, now);
            case BASH -> this.t < BASH_WINDUP + 14;
            case CUT -> this.t < 60 && far > 3.6 && this.cuts(player, prey);
            case WEAVE -> this.t < 200 && far > 4.4 && prey.habits.knows(Habits.Trick.ARROWS, now) && this.mob.getSensing().hasLineOfSight(player);
            case STONE -> this.mind.stuck >= Mind.STUCK && (this.windup > 0 || this.mob.getSensing().hasLineOfSight(player)) && far < 19.0;
            case COVER -> this.t < 160;
        };
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void start() {
        this.t = 0;
        this.repath = 0;
        this.windup = 0;
        this.sideTicks = 0;
        this.done = false;
        this.to = null;
        this.mob.setAggressive(true);
    }

    @Override
    public void stop() {
        ServerPlayer player = this.player();
        if (this.step == Step.ARC) {
            this.mind.arcRest = this.mob.level().getGameTime() + 160L;
        }
        if (this.step == Step.FLANK && this.t >= this.flankFor()) {
            this.mind.flankRest = this.mob.level().getGameTime() + 60L;        // er dreht sich immer mit: Dann eben von vorn
        }
        this.step = null;
        this.mob.setXxa(0.0f);
        this.mob.getNavigation().stop();
        if (player == null) {
            this.mob.setAggressive(false);
        }
    }

    @Override
    public void tick() {
        ServerPlayer player = this.player();
        if (player == null || this.step == null || !(this.mob.level() instanceof ServerLevel level)) {
            return;
        }
        this.t++;
        double far = Mind.flat(this.mob, player);
        this.mob.getLookControl().setLookAt(player, 30.0f, 30.0f);
        switch (this.step) {
            case RING -> this.ring(player, far, 2.6 + this.mob.getId() % 3 * 0.25);
            case ARC -> this.ring(player, far, 1.4);
            case FLANK -> this.flank(player);
            case BASH -> this.bash(level, player, far);
            case CUT -> this.cut(level, player, far);
            case WEAVE -> this.weave(player, far);
            case STONE -> this.stone(level, player, far);
            case COVER -> this.cover(level, player);
        }
    }

    // =====================================================================================
    // Schritte
    // =====================================================================================

    /** Es hält den Kreis: auf seinen Platz, dann seitwärts um ihn herum, den Blick auf ihm. (Wer nur zu seiner Seite schwenkt, bleibt dabei näher dran.) */
    private void ring(ServerPlayer player, double far, double gap) {
        double radius = gap + (this.mob.getBbWidth() + player.getBbWidth()) * 0.5;
        double have = Ring.angle(this.mob, player);
        double off = this.off(player, Prey.of(player));
        if (Math.abs(off) > 0.7 || far > radius + 2.0) {
            // in einem Bogen heran: Je weiter außen, desto weiter schwenkt es schon zu seinem Platz
            double a = have + Mth.clamp(off, -0.8, 0.8);
            double r = Math.max(radius + 0.4, Math.min(far - 1.5, radius + 3.0));
            this.walk(player.position().add(Math.cos(a) * r, 0.0, Math.sin(a) * r), Math.abs(off) > 0.7 ? 1.12 : 1.0, 6);
            return;
        }
        this.mob.getNavigation().stop();
        if (--this.sideTicks <= 0) {
            this.sideTicks = 26 + this.mob.getRandom().nextInt(40);
            this.side = this.mob.getRandom().nextInt(3) - 1;
        }
        float pace = this.stride();
        this.strafe(player, far > radius + 0.4 ? pace : far < radius - 0.5 ? -pace : 0.0f, Math.abs(off) > 0.18 ? (float) Math.signum(off) * pace : this.side * pace * 0.6f);
    }

    /** Seitwärts geht es etwas langsamer als vorwärts, ob es nun flink ist oder schlurft. */
    private float stride() {
        return (float) Mth.clamp(this.mob.getAttributeValue(Attributes.MOVEMENT_SPEED) * 2.4, 0.2, 0.9);
    }

    private void strafe(ServerPlayer player, float ahead, float sideways) {
        this.mob.lookAt(player, 30.0f, 30.0f);
        this.mob.getMoveControl().strafe(ahead, sideways);
    }

    private void walk(Vec3 at, double speed, int every) {
        if (--this.repath <= 0 || this.mob.getNavigation().isDone()) {
            this.repath = every;
            this.mob.getNavigation().moveTo(at.x, at.y, at.z, speed);
        }
    }

    /** So lange versucht es, um ihn herumzukommen (wer langsam ist, braucht länger). */
    private int flankFor() {
        return (int) (FLANK_FOR * Mth.clamp(0.26 / Math.max(this.mob.getAttributeValue(Attributes.MOVEMENT_SPEED), 0.05), 1.0, 1.7));
    }

    /** Um den Schild herum, auf der Seite, die näher an seinem Rücken liegt. */
    private void flank(ServerPlayer player) {
        Vec3 look = player.getViewVector(1.0f);
        double have = Ring.angle(this.mob, player);
        double off = Circle.wrap(Math.atan2(look.z, look.x) + Math.PI - have);
        if (this.t == 1) {
            this.side = off >= 0.0 ? 1 : -1;
        }
        double a = have + this.side * 0.85;
        double r = 1.5 + (this.mob.getBbWidth() + player.getBbWidth()) * 0.5;
        this.walk(player.position().add(Math.cos(a) * r, 0.0, Math.sin(a) * r), 1.15, 4);
    }

    /** Es kennt den Schild schon: Es holt sichtbar aus und schlägt ihn beiseite – er ist nur kurz unten, und es tut nicht weh. */
    private void bash(ServerLevel level, ServerPlayer player, double far) {
        this.mob.getNavigation().stop();
        this.mob.lookAt(player, 30.0f, 30.0f);
        Vec3 toward = player.position().subtract(this.mob.position()).multiply(1.0, 0.0, 1.0);
        toward = toward.lengthSqr() < 1.0e-4 ? Vec3.directionFromRotation(0.0f, this.mob.getYRot()) : toward.normalize();
        if (this.t == 1) {
            Prey.of(player).bashed = level.getGameTime();
            Signs.show(level, this.mob, Prey.of(player), ModParticles.SIGN_LEARNED.get());
            level.playSound(null, this.mob.getX(), this.mob.getY(), this.mob.getZ(), SoundEvents.ARMOR_EQUIP_IRON.value(), SoundSource.HOSTILE, 1.0f, 0.6f);
        }
        if (this.t < BASH_WINDUP) {
            if (this.t % 3 == 0) {
                Vec3 hand = this.mob.position().add(toward.scale(-0.2)).add(0.0, this.mob.getBbHeight() * 0.9, 0.0);
                level.sendParticles(ParticleTypes.CRIT, hand.x, hand.y, hand.z, 3, 0.15, 0.1, 0.15, 0.05);
            }
        } else if (this.t == BASH_WINDUP) {
            this.mob.swingForAttack(InteractionHand.MAIN_HAND);
            if (far > 1.6) {
                this.mob.setDeltaMovement(toward.x * 0.5, 0.12, toward.z * 0.5);
                this.mob.needsSync = true;
            }
        } else if (this.t == BASH_WINDUP + 3) {
            this.done = true;
            if (far > 2.6 + this.mob.getBbWidth() * 0.5) {
                return;
            }
            if (!player.isBlocking() || !faces(player, this.mob)) {
                this.mob.doHurtTarget(level, player);
                return;
            }
            ItemStack shield = player.getItemBlockingWith();
            BlocksAttacks blocks = shield == null ? null : shield.get(DataComponents.BLOCKS_ATTACKS);
            if (blocks != null) {
                blocks.disable(level, player, BASH_SECONDS, shield);
            }
            player.push(toward.x * 0.28, 0.08, toward.z * 0.28);
            player.needsSync = true;
            level.sendParticles(ParticleTypes.CRIT, player.getX() - toward.x * 0.5, player.getY() + 1.1, player.getZ() - toward.z * 0.5, 14, 0.2, 0.3, 0.2, 0.3);
        }
    }

    /** Nicht ihm hinterher, sondern dorthin, wo er gleich ist. */
    private void cut(ServerLevel level, ServerPlayer player, double far) {
        if (this.t % 8 == 1) {
            Vec3 way = Prey.of(player).speed().multiply(1.0, 0.0, 1.0).normalize();
            Vec3 there = player.position().add(way.scale(Mth.clamp(far * 0.8, 3.0, 11.0)));
            Vec3 stand = Spots.stand(level, this.mob, there.x, there.y, there.z, 4);
            this.to = stand == null ? player.position() : stand;
            this.repath = 0;
        }
        if (this.to != null) {
            this.walk(this.to, 1.15, 8);
        }
    }

    /** Im Zickzack auf ihn zu, damit seine Pfeile danebengehen. */
    private void weave(ServerPlayer player, double far) {
        if (--this.sideTicks <= 0 || this.to == null) {
            this.sideTicks = 13 + this.mob.getRandom().nextInt(7);
            this.side = this.t == 1 && this.mob.getRandom().nextBoolean() ? this.side : -this.side;
            if (this.side == 0) {
                this.side = 1;
            }
            Vec3 toward = player.position().subtract(this.mob.position()).multiply(1.0, 0.0, 1.0).normalize();
            this.to = this.mob.position().add(toward.scale(Math.min(4.5, far))).add(new Vec3(-toward.z, 0.0, toward.x).scale(this.side * 2.8));
            this.repath = 0;
        }
        this.walk(this.to, 1.08, 10);
    }

    /** Es kommt nicht zu ihm hinauf: Es hebt Steine auf und wirft (sie tun weniger weh als sein Schlag, und nicht alle werfen zugleich). */
    private void stone(ServerLevel level, ServerPlayer player, double far) {
        this.mob.lookAt(player, 30.0f, 30.0f);
        if (this.windup > 0) {
            this.mob.getNavigation().stop();
            if (this.windup % 4 == 1) {
                Stones.raise(level, this.mob);
            }
            if (++this.windup > Stones.WINDUP) {
                this.windup = 0;
                this.mob.swingForAttack(InteractionHand.MAIN_HAND);
                Stones.hurl(level, this.mob, player);
            }
            return;
        }
        if (far > 2.0 && Stones.begin(level, this.mob, player)) {
            this.windup = 1;
            return;
        }
        // dazwischen: ein Stück weg von ihm, seitwärts, damit er nicht in Ruhe zielt
        if (--this.sideTicks <= 0) {
            this.sideTicks = 22 + this.mob.getRandom().nextInt(26);
            this.side = this.mob.getRandom().nextBoolean() ? 1 : -1;
        }
        if (far > 12.0) {
            this.walk(player.position(), 1.0, 12);
            return;
        }
        this.mob.getNavigation().stop();
        float pace = this.stride();
        this.strafe(player, far < 5.0 ? -pace : 0.0f, this.side * pace * 0.8f);
    }

    /** Es kommt nicht an ihn heran und kann nicht werfen: Es verschwindet hinter der nächsten Ecke und lauert, bis er herunterkommt. */
    private void cover(ServerLevel level, ServerPlayer player) {
        if (this.t == 1) {
            this.to = Spots.hide(level, this.mob, player.getEyePosition(), 6.0, 34.0);
            if (this.to == null && this.mob instanceof PathfinderMob walker) {
                this.to = DefaultRandomPos.getPosAway(walker, 14, 6, player.position());
            }
            if (this.to == null) {
                this.done = true;
                this.mind.coverRest = level.getGameTime() + 100L;
                return;
            }
        }
        if (this.to == null) {
            return;
        }
        if (--this.repath <= 0 || this.mob.getNavigation().isDone()) {
            this.repath = 14;
            this.mob.getNavigation().moveTo(this.to.x, this.to.y, this.to.z, 0, 1.15);      // (genau dorthin: Einen Block davor stünde es vielleicht noch zu sehen)
        }
        if (this.mind.there(this.to) || this.t >= 150) {
            this.done = true;
            this.mind.coverRest = level.getGameTime() + 100L;
            this.mind.drop();
            this.mind.lurkAt(player, this.to, player.position(), true);       // (ist es noch nicht da, geht es von selbst weiter)
        }
    }
}
