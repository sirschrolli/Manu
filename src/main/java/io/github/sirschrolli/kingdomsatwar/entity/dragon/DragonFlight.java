package io.github.sirschrolli.kingdomsatwar.entity.dragon;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.entity.RiderInput;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import org.jspecify.annotations.Nullable;

/**
 * Wie ein Drache gerade fliegt: welches Kunststück er vorführt ({@link DragonStunt}), ob er sich beeilt und wie viel Puste er dafür noch hat.
 *
 * <p>Auf seinem Rücken: Strg + links oder rechts = Fassrolle (Geschosse gehen daneben), Strg + zurück = Kehre, Strg + Sprung = Looping, Strg + vor = Eilflug. Der Server und der
 * Bildschirm des Reiters kennen beide seine Tasten und rechnen dasselbe, jeder für sich; bewegt wird er auf dem Bildschirm des Reiters. Alle anderen erfahren nur, womit er beginnt.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class DragonFlight {
    public static final float FULL = 100.0f;
    /** So lange darf nach einem Kunststück keins mehr beginnen. */
    private static final int REST = 10;
    private static final float HURRY = 1.32f;

    private final DragonEntity dragon;
    private @Nullable DragonStunt stunt;
    private int since;
    private int rest;
    private float heading;
    private double speed;
    private float breath = FULL;
    private boolean hurries;
    /** Welche Richtung zuletzt mit Strg gedrückt war (damit ein gehaltener Knopf nur einmal zählt). */
    private int held;
    /** Welche er schon gezeigt hat, seit er in der Luft ist (Bits). */
    private int shown;

    DragonFlight(DragonEntity dragon) {
        this.dragon = dragon;
    }

    public @Nullable DragonStunt stunt() {
        return this.stunt;
    }

    /** Überschlägt er sich gerade (Looping, Kehre)? Dann hält er seine Richtung, wohin auch immer sein Reiter schaut. */
    public boolean loops() {
        return this.stunt != null && !this.stunt.roll();
    }

    public float heading() {
        return this.heading;
    }

    public float breath() {
        return this.breath;
    }

    public boolean hurries() {
        return this.hurries;
    }

    private float progress(float partial) {
        return this.stunt == null ? 0.0f : Mth.clamp((this.since + partial) / this.stunt.ticks(), 0.0f, 1.0f);
    }

    /** Drehung um die Längsachse und Überschlag in diesem Augenblick (Bogenmaß). */
    public float spin(float partial) {
        return this.stunt == null ? 0.0f : this.stunt.spin(this.progress(partial));
    }

    public float over(float partial) {
        return this.stunt == null ? 0.0f : this.stunt.over(this.progress(partial));
    }

    /** Weicht er gerade Geschossen aus? */
    public boolean dodges() {
        return this.stunt != null && this.stunt.roll() && this.since >= 1 && this.since <= this.stunt.ticks() - 3;
    }

    /** Wie viel schneller er im Eilflug ist. */
    float pace() {
        return this.hurries ? HURRY : 1.0f;
    }

    /** Beginnt ein Kunststück, wenn er in der Luft ist, Puste hat und genug Platz ist. */
    public boolean begin(DragonStunt wanted) {
        if (this.stunt != null || this.rest > 0 || !this.dragon.isFlying() || this.breath < wanted.cost() || this.dragon.isDeadOrDying()) {
            return false;
        }
        this.breath -= wanted.cost();
        this.start(wanted);
        if (this.dragon.level() instanceof ServerLevel level) {
            level.broadcastEntityEvent(this.dragon, (byte) (DragonEntity.EVENT_STUNT + wanted.ordinal()));
            this.dragon.playSound(ModSounds.DRAGON_FLAP.get(), 2.0f, this.dragon.getVoicePitch() * 1.25f);
            this.shown |= 1 << wanted.ordinal();
            if ((this.shown & 12) == 12 && (this.shown & 3) != 0 && this.dragon.getControllingPassenger() instanceof ServerPlayer rider) {
                io.github.sirschrolli.kingdomsatwar.advancement.Collector.give(rider, "dragons/stunts");
            }
        }
        return true;
    }

    private void start(DragonStunt wanted) {
        Vec3 v = this.dragon.getDeltaMovement();
        this.stunt = wanted;
        this.since = 0;
        this.heading = this.dragon.getYRot();
        Vec3 ahead = Vec3.directionFromRotation(0.0f, this.heading);
        this.speed = Mth.clamp(v.x * ahead.x + v.z * ahead.z, wanted.roll() ? 0.2 : 0.62, 1.05);
        this.hurries = false;
    }

    /** Die anderen erfahren vom Server, womit er beginnt (der Reiter weiß es schon). */
    void show(DragonStunt wanted) {
        if (this.stunt == null) {
            this.start(wanted);
        }
    }

    /** Er stößt an: Schluss mit der Vorführung. */
    void stop() {
        this.stunt = null;
        this.rest = REST;
    }

    /** Was sein Reiter drückt (auf dem Server und auf dem Bildschirm des Reiters). */
    void steer(Player rider) {
        Input keys = RiderInput.keys(rider);
        this.hurries = false;
        if (!this.dragon.isFlying() || !keys.sprint()) {
            this.held = 0;
            return;
        }
        int now = keys.jump() ? 4 : keys.left() && !keys.right() ? 1 : keys.right() && !keys.left() ? 2 : keys.backward() ? 3 : 0;
        if (now != 0 && now != this.held) {
            this.begin(switch (now) {
                case 1 -> DragonStunt.ROLL_LEFT;
                case 2 -> DragonStunt.ROLL_RIGHT;
                case 3 -> DragonStunt.TURN;
                default -> DragonStunt.LOOP;
            });
        }
        this.held = now;
        if (now == 0 && keys.forward() && this.stunt == null && this.breath > 0.0f) {
            this.hurries = true;
            this.breath = Math.max(0.0f, this.breath - 0.9f);
            if (this.breath <= 0.0f) {
                this.breath = -20.0f;                                                 // ganz außer Atem: Er muss erst verschnaufen
            }
        }
    }

    /** Jeden Tick, auf beiden Seiten. */
    void tick() {
        if (this.rest > 0) {
            this.rest--;
        }
        if (!this.hurries && this.stunt == null) {
            this.breath = Math.min(FULL, this.breath + (this.dragon.isFlying() ? 0.55f : 1.2f));
        }
        if (!this.dragon.isFlying()) {
            this.shown = 0;
            this.stunt = null;
            this.hurries = false;
            return;
        }
        if (this.stunt == null) {
            return;
        }
        this.since++;
        if (this.dragon.level().isClientSide()) {
            this.trail();
        }
        if (this.since >= this.stunt.ticks()) {
            boolean turned = this.stunt == DragonStunt.TURN;
            this.stop();
            if (turned) {
                // jetzt fliegt er wirklich in die andere Richtung
                float yaw = Mth.wrapDegrees(this.heading + 180.0f);
                this.dragon.face(yaw);
                this.dragon.setDeltaMovement(Vec3.directionFromRotation(0.0f, yaw).scale(this.speed));
            }
        }
    }

    /** Wohin er sich im Kunststück bewegt ({@code null}: er führt gerade keins vor). */
    @Nullable Vec3 way() {
        if (this.stunt == null) {
            return null;
        }
        Vec3 path = this.stunt.path(this.progress(0.5f), this.speed);
        float yaw = this.stunt.roll() ? this.dragon.getYRot() : this.heading;
        return path.yRot(-yaw * Mth.DEG_TO_RAD);
    }

    /** Wirbel an den Flügelspitzen. */
    private void trail() {
        DragonEntity d = this.dragon;
        double wide = 5.2 * d.size();
        float spin = this.spin(0.0f);
        Vec3 side = new Vec3(Math.cos(spin) * wide, Math.sin(spin) * wide, 0.0).yRot(-d.getYRot() * Mth.DEG_TO_RAD);
        Vec3 middle = d.position().add(0.0, 1.9 * d.size(), 0.0);
        for (int i = -1; i <= 1; i += 2) {
            Vec3 at = middle.add(side.scale(i));
            d.level().addParticle(ParticleTypes.CLOUD, at.x, at.y, at.z, 0.0, 0.0, 0.0);
        }
    }

    /** In der Fassrolle gehen Geschosse daneben – am Drachen und an allen, die auf ihm sitzen. */
    @SubscribeEvent
    static void onHurt(LivingIncomingDamageEvent event) {
        if (!(event.getSource().getDirectEntity() instanceof Projectile)) {
            return;
        }
        DragonEntity dragon = event.getEntity() instanceof DragonEntity d ? d : event.getEntity().getVehicle() instanceof DragonEntity d ? d : null;
        if (dragon == null) {
            return;
        }
        // ohne Reiter weicht er manchmal von selbst aus
        if (dragon.isFlying() && !(dragon.getControllingPassenger() instanceof Player) && dragon.flight().stunt == null && dragon.getStage().number() >= 3 && dragon.getRandom().nextInt(3) == 0) {
            dragon.flight().begin(dragon.getRandom().nextBoolean() ? DragonStunt.ROLL_LEFT : DragonStunt.ROLL_RIGHT);
            event.setCanceled(dragon.flight().stunt != null);
        } else if (dragon.flight().dodges()) {
            event.setCanceled(true);
        }
    }
}
