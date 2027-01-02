package io.github.sirschrolli.kingdomsatwar.entity.dragon;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.advancement.Collector;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.jspecify.annotations.Nullable;

/**
 * Abspringen vom fliegenden Drachen (seit 2.0). Wer hoch oben absteigt, kann zweierlei: mit der Waffe in der Hand auf einen Feind stürzen – je tiefer der Fall, desto härter der
 * Hieb, und der Feind federt den Sturz ab –, oder die Sprungtaste halten: Dann stürzt sein Drache hinterher und fängt ihn auf.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class DragonLeap {
    /** So hoch über dem Boden muss man abspringen, damit es zählt. */
    private static final double HIGH = 6.0;
    private static final double PLUNGE = 4.0;
    private static final double REACH = 72.0;

    private static final class Leap {
        final UUID dragon;
        double from;
        int ticks;
        boolean calls;

        Leap(UUID dragon, double from) {
            this.dragon = dragon;
            this.from = from;
        }
    }

    private static final Map<UUID, Leap> LEAPS = new HashMap<>();

    private DragonLeap() {}

    /** Er ist abgestiegen – war es hoch oben, beginnt der Sprung. */
    static void begin(ServerPlayer player, DragonEntity dragon) {
        if (!dragon.isFlying() || !player.isAlive() || player.isSpectator() || player.getAbilities().flying || depth(player, 24.0) < HIGH) {
            return;
        }
        LEAPS.put(player.getUUID(), new Leap(dragon.getUUID(), player.getY()));
        if (dragon.isOwnedBy(player)) {
            player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.dragon_leap", Component.keybind("key.jump"), dragon.getDisplayName()));
        }
    }

    /** Ein wilder Drache hat ihn fallen lassen (oder er hat sich losgerissen): Ist sein eigener in der Nähe, kann der ihn auffangen. */
    static void dropped(ServerPlayer player, DragonEntity wild) {
        if (!player.isAlive() || player.isSpectator() || depth(player, 24.0) < 3.0) {
            return;
        }
        DragonEntity own = null;
        double least = REACH * REACH;
        for (DragonEntity d : player.level().getEntitiesOfClass(DragonEntity.class, player.getBoundingBox().inflate(REACH))) {
            double far = d.distanceToSqr(player);
            if (d.isOwnedBy(player) && far < least && d.isAlive() && d.canFly() && d.rideable() && !d.isVehicle() && !d.isInSittingPose()) {
                least = far;
                own = d;
            }
        }
        LEAPS.put(player.getUUID(), new Leap(own != null ? own.getUUID() : wild.getUUID(), player.getY()));
        if (own != null) {
            player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.dragon_leap", Component.keybind("key.jump"), own.getDisplayName()));
        }
    }

    /** Fällt dieser Spieler gerade von seinem Drachen? */
    public static boolean leaping(ServerPlayer player) {
        return LEAPS.containsKey(player.getUUID());
    }

    /** Wie weit es unter ihm noch hinabgeht (höchstens {@code most}). */
    private static double depth(ServerPlayer player, double most) {
        Vec3 from = player.position();
        BlockHitResult hit = player.level().clip(new ClipContext(from, from.add(0.0, -most, 0.0), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, player));
        return hit.getType() == HitResult.Type.MISS ? most : from.y - hit.getLocation().y;
    }

    @SubscribeEvent
    static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        Leap leap = LEAPS.get(player.getUUID());
        if (leap == null) {
            return;
        }
        leap.ticks++;
        if (player.onGround() && leap.ticks > 3 || player.isInWater() || player.isPassenger() || player.isFallFlying() || !player.isAlive() || player.getAbilities().flying || leap.ticks > 600) {
            LEAPS.remove(player.getUUID());
            return;
        }
        if (leap.ticks > 6 && player.getLastClientInput().jump()) {
            leap.calls = true;
        }
        if (leap.calls && player.level().getEntity(leap.dragon) instanceof DragonEntity dragon) {
            fetch(player, dragon, leap);
        }
    }

    /** Er stürzt seinem Herrn nach und ist unter ihm, bevor der den Boden erreicht. */
    static void fetch(ServerPlayer player, DragonEntity dragon, Leap leap) {
        if (!dragon.isAlive() || !dragon.isOwnedBy(player) || dragon.isVehicle() || dragon.isInSittingPose() || !dragon.canFly() || !dragon.rideable() || dragon.distanceToSqr(player) > REACH * REACH) {
            return;
        }
        dragon.setTarget(null);
        dragon.getNavigation().stop();
        if (!dragon.isFlying()) {
            dragon.takeOff();
        }
        Vec3 seat = dragon.position().add(dragon.seat(0).scale(dragon.getScale()).yRot(-dragon.getYRot() * Mth.DEG_TO_RAD));
        Vec3 gap = player.position().subtract(seat);
        if (gap.lengthSqr() < 3.4 * 3.4) {
            double fell = leap.from - player.getY();
            LEAPS.remove(player.getUUID());
            player.resetFallDistance();
            dragon.setDeltaMovement(player.getDeltaMovement().scale(0.4));
            if (player.startRiding(dragon)) {
                dragon.playSound(ModSounds.DRAGON_FLAP.get(), 2.0f, 0.8f * dragon.getVoicePitch());
                player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.dragon_caught", dragon.getDisplayName()).withStyle(ChatFormatting.GOLD));
                if (fell > 8.0) {
                    Collector.give(player, "dragons/caught");
                }
            }
            return;
        }
        // wo der Fallende sein wird, wenn er bei ihm ist; vor dem Boden muss es geschehen sein
        double fall = Math.max(0.15, -player.getDeltaMovement().y);
        double left = Math.max(1.0, (depth(player, 64.0) - 2.5) / (fall + 0.25));
        double k = Mth.clamp(gap.length() / 1.9, 1.0, Math.min(14.0, left));
        Vec3 meet = player.getDeltaMovement().multiply(k, 0.0, k).add(0.0, -(fall * k + 0.035 * k * k), 0.0);
        Vec3 speed = gap.add(meet).scale(1.0 / k);
        double most = left < 6.0 ? 9.0 : 3.2;
        if (speed.length() > most) {
            speed = speed.normalize().scale(most);
        }
        dragon.setDeltaMovement(speed);
        float yaw = (float) (-Mth.atan2(speed.x, speed.z) * Mth.RAD_TO_DEG);
        if (speed.horizontalDistanceSqr() > 0.04) {
            dragon.setYRot(yaw);
            dragon.yBodyRot = yaw;
            dragon.yHeadRot = yaw;
        }
    }

    /** Ein Hieb aus dem Fall: je tiefer, desto härter. */
    @SubscribeEvent
    static void onHit(LivingIncomingDamageEvent event) {
        if (!(event.getSource().getEntity() instanceof ServerPlayer player) || event.getSource().getDirectEntity() != player) {
            return;
        }
        Leap leap = LEAPS.get(player.getUUID());
        LivingEntity victim = event.getEntity();
        if (leap == null || victim.getUUID().equals(leap.dragon) && !(victim instanceof DragonEntity dragon && dragon.isFeral())) {
            return;
        }
        double fall = leap.from - player.getY();
        if (fall < PLUNGE) {
            return;
        }
        if (!player.getMainHandItem().is(Items.MACE)) {                                 // (der Streitkolben rechnet seinen Fall schon selbst)
            event.setAmount(event.getAmount() * (1.0f + (float) Math.min(1.25, (fall - PLUNGE) / 16.0)));
        }
        land(player, victim, leap);
    }

    /** Der Feind federt den Sturz ab, und wer dicht dabeisteht, wird umgeworfen. */
    private static void land(ServerPlayer player, LivingEntity victim, Leap leap) {
        ServerLevel level = (ServerLevel) victim.level();
        player.resetFallDistance();
        leap.from = player.getY();
        Vec3 v = player.getDeltaMovement();
        player.setDeltaMovement(v.x * 0.3, 0.42, v.z * 0.3);
        player.connection.send(new ClientboundSetEntityMotionPacket(player));
        level.sendParticles(ParticleTypes.GUST, victim.getX(), victim.getY() + 0.4, victim.getZ(), 2, 0.6, 0.1, 0.6, 0.0);
        level.sendParticles(ParticleTypes.CRIT, victim.getX(), victim.getY() + victim.getBbHeight() * 0.7, victim.getZ(), 24, 0.4, 0.3, 0.4, 0.5);
        level.playSound(null, victim.getX(), victim.getY(), victim.getZ(), SoundEvents.MACE_SMASH_GROUND, SoundSource.PLAYERS, 1.0f, 1.0f);
        for (LivingEntity near : level.getEntitiesOfClass(LivingEntity.class, victim.getBoundingBox().inflate(3.0, 1.0, 3.0), e -> e != victim && e != player && e instanceof Enemy && e.isAlive())) {
            near.knockback(0.9, victim.getX() - near.getX(), victim.getZ() - near.getZ(), level.damageSources().playerAttack(player), 4.0f);
        }
        Collector.give(player, "dragons/plunge");
    }

    /** (für Tests) Als hielte er die Sprungtaste. */
    public static void call(ServerPlayer player) {
        Leap leap = LEAPS.get(player.getUUID());
        if (leap != null) {
            leap.calls = true;
        }
    }

    static @Nullable UUID dragon(ServerPlayer player) {
        Leap leap = LEAPS.get(player.getUUID());
        return leap == null ? null : leap.dragon;
    }
}
