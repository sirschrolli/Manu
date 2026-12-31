package io.github.sirschrolli.kingdomsatwar.entity.dragon;

import io.github.sirschrolli.kingdomsatwar.advancement.Collector;
import io.github.sirschrolli.kingdomsatwar.dragon.DragonBreed;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * Zwei Drachen verkrallen sich in der Luft (seit 2.0): Brust an Brust, ein Kreisel aus Flügeln, stürzen sie in die Tiefe und beißen sich dabei. Kurz über dem Boden
 * reißt sich der Stärkere los; der andere schlägt auf und liegt einen Augenblick benommen da. Wer dabei im Sattel sitzt, kann seinem Drachen helfen: Jeder Druck auf
 * die Sprungtaste gibt ihm Kraft.
 *
 * <p>Beide führen dasselbe Knäuel; bewegt wird es von dem, der es begonnen hat – nur auf dem Server.
 */
public final class DragonGrapple {
    /** So lange halten sie sich höchstens fest, und so lange muss danach Ruhe sein. */
    private static final int LASTS = 62;
    private static final int REST = 500;
    /** So hoch müssen sie sein, damit es beginnt, und so tief geht es höchstens hinab. */
    private static final double HIGH = 11.0;
    private static final double LOW = 3.5;
    /** So viele Drücke auf die Sprungtaste zählen voll. */
    private static final int PRESSES = 12;

    private final DragonEntity a;
    private final DragonEntity b;
    private final double apart;
    private Vec3 middle;
    private double angle;
    private double sinks;
    private int ticks;
    private final int[] presses = new int[2];
    private final boolean[] held = {true, true};

    private DragonGrapple(DragonEntity a, DragonEntity b) {
        this.a = a;
        this.b = b;
        this.apart = 1.55 * (a.size() + b.size());
        this.middle = a.position().add(b.position()).scale(0.5);
        Vec3 way = a.position().subtract(this.middle);
        this.angle = Math.atan2(way.z, way.x);
    }

    private static double above(DragonEntity d) {
        return d.getY() - d.groundAt(d.getX(), d.getZ());
    }

    /** Sind beide in der Luft, nah genug und ausgeruht, verkrallen sie sich. */
    public static boolean begin(DragonEntity a, DragonEntity b) {
        if (a.grapple != null || b.grapple != null || a.grappleRest > 0 || b.grappleRest > 0 || !a.isFlying() || !b.isFlying() || a.grips() || b.grips()
                || a.getBreed() == DragonBreed.PYGMY || b.getBreed() == DragonBreed.PYGMY || !a.isAlive() || !b.isAlive() || a.flight().stunt() != null || b.flight().stunt() != null) {
            return false;
        }
        double near = 2.6 * (a.size() + b.size()) + 1.0;
        if (a.position().distanceToSqr(b.position()) > near * near || Math.min(above(a), above(b)) < HIGH) {
            return false;
        }
        DragonGrapple grapple = new DragonGrapple(a, b);
        a.lock(grapple, b);
        b.lock(grapple, a);
        a.roar();
        for (DragonEntity d : new DragonEntity[] {a, b}) {
            if (d.getFirstPassenger() instanceof ServerPlayer rider) {
                rider.sendOverlayMessage(Component.translatable("message.kingdomsatwar.dragon_grapple", Component.keybind("key.jump")).withStyle(ChatFormatting.GOLD));
            }
        }
        return true;
    }

    DragonEntity other(DragonEntity one) {
        return one == this.a ? this.b : this.a;
    }

    /** Der, der es begonnen hat, führt: beide kreisen umeinander, sinken immer schneller, und abwechselnd beißt einer zu. */
    void tick(ServerLevel level, DragonEntity leader) {
        if (leader != this.a) {
            return;
        }
        if (!this.a.isAlive() || !this.b.isAlive() || this.a.level() != this.b.level() || this.a.isRemoved() || this.b.isRemoved()) {
            this.release();
            return;
        }
        this.ticks++;
        this.angle += 0.10 + Math.min(0.12, this.ticks * 0.004);
        this.sinks = Math.min(0.62, this.sinks + 0.016);
        this.middle = this.middle.add(0.0, -this.sinks, 0.0);
        this.place(this.a, this.angle);
        this.place(this.b, this.angle + Math.PI);
        this.help(0, this.a);
        this.help(1, this.b);
        if (this.ticks % 9 == 4) {
            DragonEntity bites = this.ticks % 18 == 4 ? this.a : this.b;
            DragonEntity bitten = this.other(bites);
            bites.snap(level, bitten);
            bitten.hurtServer(level, bites.damageSources().mobAttack(bites), spares(bitten, (float) bites.getAttributeValue(Attributes.ATTACK_DAMAGE) * 0.5f));
            Vec3 at = this.middle.add(0.0, 2.6 * this.a.size(), 0.0);
            level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(io.github.sirschrolli.kingdomsatwar.registry.ModItems.DRAGON_SCALES.get(bitten.getDragonType()).get()).getItem()),
                    at.x, at.y, at.z, 12, 0.6, 0.6, 0.6, 0.12);
        }
        double low = Math.min(above(this.a), above(this.b));
        if (this.ticks > 14 && (low < LOW || this.a.verticalCollision || this.b.verticalCollision) || this.ticks > LASTS) {
            this.end(level);
        }
    }

    private void place(DragonEntity d, double at) {
        Vec3 to = this.middle.add(Math.cos(at) * this.apart, 0.0, Math.sin(at) * this.apart);
        Vec3 way = to.subtract(d.position());
        double most = 1.6;
        d.setDeltaMovement(way.length() > most ? way.normalize().scale(most) : way);
        Vec3 face = this.middle.subtract(to);
        d.face((float) (Mth.atan2(face.z, face.x) * Mth.RAD_TO_DEG) - 90.0f);
    }

    /** Der Reiter drückt die Sprungtaste: Kraft für seinen Drachen. */
    private void help(int side, DragonEntity d) {
        if (!(d.getFirstPassenger() instanceof ServerPlayer rider)) {
            return;
        }
        boolean now = rider.getLastClientInput().jump();
        if (now && !this.held[side]) {
            this.presses[side] = Math.min(PRESSES, this.presses[side] + 1);
            MutableComponent bar = Component.empty();
            for (int i = 0; i < PRESSES; i++) {
                bar.append(Component.literal("▮").withStyle(i < this.presses[side] ? ChatFormatting.GOLD : ChatFormatting.DARK_GRAY));
            }
            rider.sendOverlayMessage(bar);
        }
        this.held[side] = now;
    }

    /** Wer gewinnt: Leben, Kraft, ein wenig Glück – und wie sehr sein Reiter mithilft. */
    private double strength(int side, DragonEntity d) {
        double own = d.getAttributeValue(Attributes.ATTACK_DAMAGE);
        double foe = this.other(d).getAttributeValue(Attributes.ATTACK_DAMAGE);
        return d.getHealth() / d.getMaxHealth() * 0.9 + own / (own + foe) + this.presses[side] / (double) PRESSES * 0.9 + d.getRandom().nextDouble() * 0.5;
    }

    /** Das Knäuel allein bringt keinen zahmen Drachen um: Er kommt mit einem Zehntel seines Lebens davon. */
    private static float spares(DragonEntity d, float damage) {
        return d.isTame() ? Math.min(damage, Math.max(0.0f, d.getHealth() - d.getMaxHealth() * 0.1f)) : damage;
    }

    private void end(ServerLevel level) {
        boolean first = this.strength(0, this.a) >= this.strength(1, this.b);
        DragonEntity wins = first ? this.a : this.b;
        DragonEntity falls = first ? this.b : this.a;
        this.release();
        Vec3 way = falls.position().subtract(wins.position()).multiply(1.0, 0.0, 1.0);
        way = way.lengthSqr() < 0.01 ? new Vec3(1.0, 0.0, 0.0) : way.normalize();
        falls.setDeltaMovement(way.scale(0.7).add(0.0, -0.8, 0.0));
        falls.hurtServer(level, wins.damageSources().mobAttack(wins), spares(falls, (float) wins.getAttributeValue(Attributes.ATTACK_DAMAGE) * 1.4f));
        falls.stun(56);
        wins.setDeltaMovement(way.scale(-0.4).add(0.0, 0.75, 0.0));
        wins.roar();
        level.playSound(null, falls.getX(), falls.getY(), falls.getZ(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, falls.getSoundSource(), 2.0f, 0.5f);
        level.playSound(null, falls.getX(), falls.getY(), falls.getZ(), ModSounds.dragon(falls.getDragonType()).hurt(), falls.getSoundSource(), 2.0f, 0.8f);
        if (wins.getOwner() instanceof ServerPlayer owner && wins.isOwnedBy(owner)) {
            Collector.give(owner, "dragons/duel");
        }
    }

    /** Beide lassen los. */
    void release() {
        for (DragonEntity d : new DragonEntity[] {this.a, this.b}) {
            if (d.grapple == this) {
                d.lock(null, null);
                d.grappleRest = REST + d.getRandom().nextInt(200);
            }
        }
    }
}
