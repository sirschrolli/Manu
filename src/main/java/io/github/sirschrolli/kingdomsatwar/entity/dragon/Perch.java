package io.github.sirschrolli.kingdomsatwar.entity.dragon;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.dragon.DragonBreed;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import org.jspecify.annotations.Nullable;

/**
 * Der Zwergdrache auf der Schulter (seit 2.0): Ein Klick mit leerer Hand, und er klettert hinauf. Dort reist er mit, wohin sein Herr auch geht – auch durch Portale –,
 * faucht, wenn sich von hinten etwas anschleicht, und springt herunter, sobald es Streit gibt; danach kommt er von selbst zurück. Geduckt mit leerer Hand auf den Boden
 * geklickt, setzt ihn sein Herr dort ab.
 *
 * <p>Er sitzt nicht wie auf einem Reittier (Spieler tragen im Spiel niemanden), sondern hält sich jeden Tick an der Schulter fest; auf dem Bildschirm steht er genau dort,
 * wo die Schulter in diesem Bild ist ({@code DragonRenderer}).
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class Perch {
    /** So nah muss er seinem Herrn sein, um hinaufzuspringen. */
    static final double REACH = 2.2;
    /** Wie weit er nach Gefahr späht und wie lange er danach still ist. */
    private static final double WATCH = 12.0;
    private static final int WARN_PAUSE = 200;
    private static final Map<UUID, DragonEntity> SITTING = new HashMap<>();

    private Perch() {}

    /** Die Schulter von {@code owner}, von seinen Füßen aus; {@code yaw}, {@code pitch}: wohin Leib und Blick zeigen. */
    public static Vec3 shoulder(LivingEntity owner, boolean right, float yaw, float pitch) {
        double size = owner.getScale();
        Vec3 ahead = Vec3.directionFromRotation(0.0f, yaw);
        Vec3 side = new Vec3(-ahead.z, 0.0, ahead.x).scale(right ? 0.39 : -0.39);
        if (owner.isFallFlying()) {
            // im Gleitflug liegt sein Herr in der Luft: Er klammert sich oben auf den Rücken
            Vec3 along = Vec3.directionFromRotation(pitch, yaw);
            Vec3 back = Vec3.directionFromRotation(pitch - 90.0f, yaw);
            return along.scale(1.22).add(back.scale(0.16)).add(side.scale(0.4)).scale(size);
        }
        return side.add(ahead.scale(owner.isCrouching() ? 0.03 : -0.01)).add(0.0, owner.isCrouching() ? 1.10 : 1.41, 0.0).scale(size);
    }

    /** Kann {@code owner} ihn gerade tragen? */
    static boolean carries(@Nullable LivingEntity owner) {
        return owner instanceof Avatar && owner.isAlive() && !owner.isSpectator() && !owner.isSleeping() && !owner.isUnderWater() && !owner.isSwimming();
    }

    /** Wer auf der Schulter von {@code owner} sitzt. */
    public static @Nullable DragonEntity on(LivingEntity owner) {
        if (!owner.level().isClientSide()) {
            DragonEntity dragon = SITTING.get(owner.getUUID());
            return dragon != null && dragon.isAlive() && dragon.perchedOn() == owner ? dragon : null;
        }
        for (DragonEntity dragon : owner.level().getEntitiesOfClass(DragonEntity.class, owner.getBoundingBox().inflate(3.0))) {
            if (dragon.perchedOn() == owner) {
                return dragon;
            }
        }
        return null;
    }

    /** Hinauf auf die Schulter: auf die freie Seite, nicht auf die des Waffenarms. */
    public static boolean climb(DragonEntity dragon, LivingEntity owner) {
        DragonEntity other = on(owner);
        if (dragon.getBreed() != DragonBreed.PYGMY || !dragon.isOwnedBy(owner) || !carries(owner) || other != null && other != dragon) {
            return false;
        }
        dragon.setPerch(owner, owner.getMainArm() == HumanoidArm.LEFT);
        SITTING.put(owner.getUUID(), dragon);
        hold(dragon, owner);
        dragon.playSound(ModSounds.DRAGON_PURR.get(), 0.4f, 1.0f);
        return true;
    }

    /** Herunter; {@code wish}: Er möchte bei nächster Gelegenheit wieder hinauf. */
    static void leave(DragonEntity dragon, boolean wish) {
        LivingEntity owner = dragon.perchedOn();
        if (owner != null) {
            SITTING.remove(owner.getUUID(), dragon);
        }
        dragon.setPerch(null, false);
        dragon.wantsPerch(wish);
    }

    private static void hold(DragonEntity dragon, LivingEntity owner) {
        Vec3 at = owner.position().add(shoulder(owner, dragon.perchRight(), owner.yBodyRot, owner.getXRot()));
        dragon.setPos(at.x, at.y, at.z);
        dragon.setDeltaMovement(Vec3.ZERO);
        dragon.fallDistance = 0.0;
        dragon.setYRot(owner.yBodyRot);
        dragon.yBodyRot = owner.yBodyRot;
    }

    /** Jeden Tick, solange er oben sitzt (Server). */
    static void tick(ServerLevel level, DragonEntity dragon) {
        LivingEntity owner = dragon.perchedOn();
        if (owner == null || !carries(owner) || !dragon.isOwnedBy(owner)) {
            leave(dragon, owner != null || dragon.wantsPerch());
            return;
        }
        LivingEntity foe = dragon.getTarget();
        if (foe != null && foe.isAlive() && dragon.canFly() && dragon.canAttack(foe) && foe.distanceToSqr(owner) < 14.0 * 14.0) {
            // hinab und drauf
            leave(dragon, true);
            dragon.takeOff();
            dragon.playSound(ModSounds.DRAGON_HISS.get(), 0.7f, 1.0f);
            return;
        }
        dragon.getNavigation().stop();
        hold(dragon, owner);
        if (dragon.tickCount % 10 == 0) {
            watch(level, dragon, owner);
        }
    }

    /** Er passt auf: Schleicht sich von hinten etwas an seinen Herrn heran, dreht er den Kopf dorthin und faucht. */
    private static void watch(ServerLevel level, DragonEntity dragon, LivingEntity owner) {
        Mob found = null;
        double nearest = WATCH * WATCH;
        Vec3 look = Vec3.directionFromRotation(0.0f, owner.getYHeadRot());
        for (Mob mob : level.getEntitiesOfClass(Mob.class, owner.getBoundingBox().inflate(WATCH, 5.0, WATCH),
                m -> m instanceof Enemy && m.isAlive() && m.getTarget() == owner)) {
            Vec3 to = mob.position().subtract(owner.position());
            double flat = to.horizontalDistance();
            double d = mob.distanceToSqr(owner);
            if (d < nearest && flat > 0.8 && (to.x * look.x + to.z * look.z) / flat < 0.15 && owner.hasLineOfSight(mob)) {
                nearest = d;
                found = mob;
            }
        }
        dragon.stareAt(found);
        if (found != null && dragon.tickCount >= dragon.warnAgain) {
            dragon.warnAgain = dragon.tickCount + WARN_PAUSE;
            level.playSound(null, dragon.getX(), dragon.getY(), dragon.getZ(), ModSounds.DRAGON_HISS.get(), SoundSource.NEUTRAL, 1.0f, 1.0f);
            if (owner instanceof Player player) {
                player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.pygmy_warns", dragon.getDisplayName()).withStyle(ChatFormatting.RED));
            }
        }
    }

    /** Geduckt mit leerer Hand auf einen Block geklickt: dort setzt er sich hin. */
    @SubscribeEvent
    static void onClickBlock(PlayerInteractEvent.RightClickBlock event) {
        Player player = event.getEntity();
        if (event.getHand() != InteractionHand.MAIN_HAND || !player.isSecondaryUseActive() || !player.getMainHandItem().isEmpty()) {
            return;
        }
        DragonEntity dragon = on(player);
        if (dragon == null) {
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (!player.level().isClientSide()) {
            set(player, event.getPos(), event.getFace() == null ? Direction.UP : event.getFace());
        }
    }

    /** Setzt ihn von der Schulter auf diese Seite des Blocks; dort bleibt er. */
    public static void set(Player player, BlockPos block, Direction face) {
        DragonEntity dragon = on(player);
        if (dragon == null) {
            return;
        }
        BlockPos at = block.relative(face);
        double floor = player.level().getBlockState(block).getCollisionShape(player.level(), block).max(Direction.Axis.Y);
        double y = face == Direction.UP && floor > 0.0 ? block.getY() + floor : at.getY();
        leave(dragon, false);
        dragon.setPos(at.getX() + 0.5, y, at.getZ() + 0.5);
        dragon.setYRot(Mth.wrapDegrees(player.getYRot() + 180.0f));
        dragon.yBodyRot = dragon.getYRot();
        dragon.setMode(DragonEntity.MODE_SIT);
        player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.dragon_mode." + DragonEntity.MODE_SIT, dragon.getDisplayName()));
    }

    /** Durch ein Portal nimmt ihn sein Herr mit. */
    private static void bring(ServerPlayer owner) {
        DragonEntity dragon = SITTING.remove(owner.getUUID());
        if (dragon != null && dragon.isAlive() && !dragon.isRemoved() && dragon.level() != owner.level()) {
            dragon.setPerch(null, false);
            Vec3 at = owner.position().add(shoulder(owner, dragon.perchRight(), owner.yBodyRot, 0.0f));
            if (dragon.teleport(new TeleportTransition(owner.level(), at, Vec3.ZERO, owner.getYRot(), 0.0f, TeleportTransition.DO_NOTHING)) instanceof DragonEntity here) {
                climb(here, owner);
            }
        }
    }

    @SubscribeEvent
    static void onChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer owner) {
            bring(owner);
        }
    }

    @SubscribeEvent
    static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.isEndConquered() && event.getEntity() instanceof ServerPlayer owner) {
            bring(owner);
        }
    }

    @SubscribeEvent
    static void onStopped(ServerStoppedEvent event) {
        SITTING.clear();
    }
}
