package io.github.sirschrolli.kingdomsatwar.dungeon;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.block.dungeon.DungeonGateBlock;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity;
import io.github.sirschrolli.kingdomsatwar.mixin.ServerPlayerShoulderAccess;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jspecify.annotations.Nullable;

/**
 * Nur Spieler (seit 3.2.7): In einen Dungeon nimmt niemand Ritter, Soldaten, Begleiter, Haustiere oder Reittiere mit. Wer reitet, muss
 * vor dem Schlund absteigen ({@link DungeonGateBlock}), Papageien fliegen von der Schulter und bleiben draußen. Gerät doch einer hinein,
 * wartet er draußen vor dem Schlund auf seinen Herrn.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class DungeonFollowers {
    /** Wie oft die Dungeonwelten nach Begleitern sehen (einmal in der Sekunde). */
    public static final int SWEEP_TICKS = 20;

    private DungeonFollowers() {}

    /**
     * Wem dieses Wesen gehört oder folgt – ein Begleiter, Ritter oder Soldat, ein Haustier, ein gezähmtes Reittier, die Waffenhilfe eines
     * Reichs –, oder {@code null}.
     */
    public static @Nullable UUID master(Entity entity) {
        if (entity instanceof Player) {
            return null;
        }
        if (entity instanceof RealmWarriorEntity warrior) {
            return warrior.escortOf();
        }
        if (entity instanceof OwnableEntity ownable) {
            EntityReference<?> owner = ownable.getOwnerReference();
            return owner != null ? owner.getUUID() : null;
        }
        return null;
    }

    /** Vor dem Schlund: Papageien fliegen von der Schulter (und bleiben draußen). */
    public static void leaveShoulders(ServerPlayer player) {
        ServerPlayerShoulderAccess access = (ServerPlayerShoulderAccess) player;
        CompoundTag left = player.getShoulderEntityLeft();
        if (!left.isEmpty()) {
            access.kingdomsatwar$respawnShoulderEntity(left);
            access.kingdomsatwar$setShoulderEntityLeft(new CompoundTag());
        }
        CompoundTag right = player.getShoulderEntityRight();
        if (!right.isEmpty()) {
            access.kingdomsatwar$respawnShoulderEntity(right);
            access.kingdomsatwar$setShoulderEntityRight(new CompoundTag());
        }
    }

    /** Einmal in der Sekunde: Wer einem Spieler gehört und doch in einem Dungeon steht, muss hinaus. */
    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % SWEEP_TICKS != 0) {
            return;
        }
        DungeonWorlds worlds = null;
        Set<ServerLevel> seen = new HashSet<>();
        for (DungeonTheme theme : DungeonTheme.values()) {
            ServerLevel realm = DungeonWorlds.realm(server, theme);
            // (auf dem Testserver vertritt eine Welt alle vier – sie zählt nur einmal)
            if (realm == null || !seen.add(realm) || realm.players().isEmpty() || !DungeonWorlds.isRealm(realm)) {
                continue;
            }
            if (worlds == null) {
                worlds = DungeonWorlds.of(server);
            }
            sweep(realm, worlds);
        }
    }

    /** Schickt hinaus, wer in dieser Dungeonwelt einem Spieler gehört. Gibt zurück, wie viele es waren. */
    public static int sweep(ServerLevel realm, DungeonWorlds worlds) {
        List<Entity> found = new ArrayList<>();
        for (Entity entity : realm.getAllEntities()) {
            UUID master = master(entity);
            if (master != null && entity.isAlive() && realm.getServer().getPlayerList().getPlayer(master) != null && inside(worlds, entity) != null) {
                found.add(entity);
            }
        }
        for (Entity entity : found) {
            sendOut(realm, worlds, entity);
        }
        return found.size();
    }

    /** Der Dungeon, in dessen Gängen dieses Wesen steht – oder {@code null}. */
    static DungeonWorlds.@Nullable Dungeon inside(DungeonWorlds worlds, Entity entity) {
        DungeonWorlds.Dungeon dungeon = worlds.at(entity);
        return dungeon != null && DungeonRealm.cell(dungeon.index(), entity.getX(), entity.getZ()) != null && DungeonRealm.floorOf(entity.getY()) >= 0
                ? dungeon : null;
    }

    /** Hinaus vor den Schlund: dorthin, wo sein Herr herkam (sonst vor den Schlund selbst); der Herr erfährt es. */
    static void sendOut(ServerLevel realm, DungeonWorlds worlds, Entity entity) {
        DungeonWorlds.Dungeon dungeon = inside(worlds, entity);
        UUID master = master(entity);
        if (dungeon == null || master == null) {
            return;
        }
        MinecraftServer server = realm.getServer();
        DungeonWorlds.Return back = dungeon.returnOf(master);
        ServerLevel destination = server.getLevel(back != null ? back.level() : dungeon.gateLevel());
        if (destination == null) {
            return;
        }
        Vec3 at = back != null ? back.pos() : beforeGate(destination, dungeon.gate());
        realm.sendParticles(ParticleTypes.REVERSE_PORTAL, entity.getX(), entity.getY(0.5), entity.getZ(), 24, 0.4, 0.6, 0.4, 0.05);
        entity.stopRiding();
        entity.ejectPassengers();
        if (entity instanceof Mob mob) {
            mob.setTarget(null);
            mob.getNavigation().stop();
        }
        Component name = entity.getDisplayName();
        entity.teleport(new TeleportTransition(destination, at, Vec3.ZERO, entity.getYRot(), 0.0f, TeleportTransition.PLACE_PORTAL_TICKET));
        ServerPlayer owner = server.getPlayerList().getPlayer(master);
        if (owner != null) {
            owner.sendSystemMessage(Component.translatable("message.kingdomsatwar.dungeon.follower_out", name).withStyle(ChatFormatting.GRAY));
        }
    }

    /** Zwei Schritte vor dem Schlund (auf der Seite, die das Tor zeigt). */
    private static Vec3 beforeGate(ServerLevel level, BlockPos gate) {
        BlockState state = level.getBlockState(gate);
        Direction.Axis axis = state.getBlock() instanceof DungeonGateBlock ? state.getValue(DungeonGateBlock.AXIS) : Direction.Axis.X;
        Vec3 center = Vec3.atBottomCenterOf(gate);
        return axis == Direction.Axis.X ? center.add(0.0, 0.0, 2.2) : center.add(2.2, 0.0, 0.0);
    }
}
