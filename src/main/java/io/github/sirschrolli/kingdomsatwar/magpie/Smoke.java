package io.github.sirschrolli.kingdomsatwar.magpie;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.entity.boss.BossParty;
import io.github.sirschrolli.kingdomsatwar.registry.MagpieGuild;
import io.github.sirschrolli.kingdomsatwar.rules.Hardness;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/** Der Rauch aus einer Rauchkugel (seit 2.0): vier Sekunden dicht. Wer darin steht, den verliert jedes Ungeheuer aus den Augen, und wer hineinsieht, sieht nichts. */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class Smoke {
    /** So lange steht der Rauch, und so weit reicht er (Blöcke). */
    private static final int LASTS = 84;
    private static final double REACH = 2.9;

    private record Cloud(ServerLevel level, Vec3 at, long until) {
        boolean around(Player player) {
            return Math.abs(player.getY() - this.at.y) < 2.6 && Math.hypot(player.getX() - this.at.x, player.getZ() - this.at.z) < REACH;
        }
    }

    private static final List<Cloud> CLOUDS = new ArrayList<>();

    private Smoke() {}

    /** Hier platzt eine Rauchkugel. */
    public static void burst(ServerLevel level, Vec3 at) {
        CLOUDS.add(new Cloud(level, at, level.getGameTime() + LASTS));
        level.playSound(null, at.x, at.y, at.z, MagpieGuild.SMOKE_BURST.get(), SoundSource.NEUTRAL, 0.9f, 0.95f + level.getRandom().nextFloat() * 0.1f);
        level.sendParticles(ParticleTypes.POOF, at.x, at.y + 0.3, at.z, 18, 0.3, 0.2, 0.3, 0.12);
        puff(level, at, 34, 0.05);
    }

    private static void puff(ServerLevel level, Vec3 at, int count, double speed) {
        level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, at.x, at.y + 0.7, at.z, count / 3, REACH * 0.36, 0.5, REACH * 0.36, 0.004);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y + 0.9, at.z, count, REACH * 0.42, 0.7, REACH * 0.42, speed * 0.3);
    }

    @SubscribeEvent
    static void onLevelTick(LevelTickEvent.Post event) {
        if (CLOUDS.isEmpty() || !(event.getLevel() instanceof ServerLevel level) || !level.tickRateManager().runsNormally()) {
            return;
        }
        long now = level.getGameTime();
        CLOUDS.removeIf(cloud -> cloud.level == level && now > cloud.until);
        for (Cloud cloud : List.copyOf(CLOUDS)) {
            if (cloud.level != level) {
                continue;
            }
            if (now % 3 == 0 && cloud.until - now > 20) {
                puff(level, cloud.at, 15, 0.02);
            }
            if (now % 5 == 0) {
                for (ServerPlayer player : level.players()) {
                    if (!player.isAlive() || player.isSpectator() || !cloud.around(player)) {
                        continue;
                    }
                    player.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 30, 0, false, false));
                    for (Mob mob : level.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(24.0, 12.0, 24.0), mob -> mob.getTarget() == player && loses(mob, player))) {
                        mob.setTarget(null);
                    }
                }
            }
        }
    }

    /** Verliert dieses Ungeheuer ihn im Rauch? Bosse lassen sich davon nicht beirren, und wer schon neben ihm steht, auch nicht. */
    private static boolean loses(LivingEntity mob, Player player) {
        return !Hardness.isBoss(mob) && !BossParty.isBoss(mob) && !(mob instanceof MagpieEntity) && mob.distanceToSqr(player) > 3.2;
    }

    /** Solange er im Rauch steht, findet ihn auch keines wieder. */
    @SubscribeEvent
    static void onTarget(LivingChangeTargetEvent event) {
        if (!CLOUDS.isEmpty() && event.getNewAboutToBeSetTarget() instanceof ServerPlayer player && loses(event.getEntity(), player)
                && CLOUDS.stream().anyMatch(cloud -> cloud.level == player.level() && cloud.around(player))) {
            event.setCanceled(true);
        }
    }

    public static int count() {
        return CLOUDS.size();
    }

    public static void stop() {
        CLOUDS.clear();
    }
}
