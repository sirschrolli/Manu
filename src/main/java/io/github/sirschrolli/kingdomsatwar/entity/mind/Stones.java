package io.github.sirschrolli.kingdomsatwar.entity.mind;

import io.github.sirschrolli.kingdomsatwar.entity.monster.MonsterShot;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

/**
 * Steine auf einen Spieler, zu dem sie nicht hinkommen (seit 2.0): Sie tun weniger weh als ein Schlag, jeder kündigt sich an, und nie werfen alle zugleich.
 */
public final class Stones {
    /** So lange (Ticks) holt einer aus, so lange hat er danach mindestens Pause, so viel Zeit liegt zwischen zwei Würfen aller zusammen. */
    public static final int WINDUP = 16;
    static final int REST = 56;
    static final int GAP = 22;

    private Stones() {}

    /** Darf er jetzt ausholen? Dann gilt der Wurf als begonnen (und die anderen warten). */
    public static boolean begin(ServerLevel level, Mob mob, ServerPlayer player) {
        Mind mind = Minds.of(mob);
        Prey prey = Prey.of(player);
        long now = level.getGameTime();
        if (mind == null || now < mind.stoneRest || now - prey.stoned < GAP || !mob.onGround()) {
            return false;
        }
        prey.stoned = now;
        mind.stoneRest = now + WINDUP + REST + mob.getRandom().nextInt(40);
        level.playSound(null, mob.getX(), mob.getY(), mob.getZ(), SoundEvents.STONE_HIT, SoundSource.HOSTILE, 0.8f, 0.8f);
        return true;
    }

    /** Der Stein in der erhobenen Hand. */
    static void raise(ServerLevel level, Mob mob) {
        level.sendParticles(ParticleTypes.WHITE_ASH, mob.getX(), mob.getY() + mob.getBbHeight() * 0.95, mob.getZ(), 3, 0.15, 0.1, 0.15, 0.02);
    }

    /** Er wirft: dorthin, wo der Spieler gleich ist. */
    public static void hurl(ServerLevel level, Mob mob, ServerPlayer player) {
        Vec3 hand = mob.position().add(0.0, mob.getBbHeight() * 0.95, 0.0);
        Vec3 aim = player.position().add(0.0, player.getBbHeight() * 0.5, 0.0).add(Prey.of(player).speed().scale(6.0));
        int ticks = Mth.clamp((int) (hand.distanceTo(aim) * 1.25) + 7, 10, 30);
        float damage = (float) Mth.clamp(mob.getAttributeValue(Attributes.ATTACK_DAMAGE) * 0.5, 2.0, 5.0);
        MonsterShot.shoot(level, mob, MonsterShot.Kind.ROCK, hand, MonsterShot.lob(hand, aim, ticks, MonsterShot.gravity(MonsterShot.Kind.ROCK)), damage);
        level.playSound(null, hand.x, hand.y, hand.z, SoundEvents.WITCH_THROW, SoundSource.HOSTILE, 1.0f, 0.6f);
    }
}
