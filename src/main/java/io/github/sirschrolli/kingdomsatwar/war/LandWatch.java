package io.github.sirschrolli.kingdomsatwar.war;

import io.github.sirschrolli.kingdomsatwar.economy.town.Town;
import io.github.sirschrolli.kingdomsatwar.economy.town.Towns;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.BanditEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity;
import io.github.sirschrolli.kingdomsatwar.rules.Compass;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.raid.Raider;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/**
 * Die Wachen melden Eindringlinge (seit 3.0.1): Ein Soldat, der im Land seiner Siedlung Wache hält oder Streife geht, ruft, sobald
 * er Krieger eines Reichs, Banditen oder Plünderer angreift. Der Herr der Siedlung und seine Mitregenten lesen, wer wo im Land ist –
 * und hängt bei der Wache eine Glocke (etwa oben auf einem Wachturm), läutet sie Sturm. Höchstens einmal je Minute und Siedlung.
 */
public final class LandWatch {
    /** So lange (Ticks) bleibt es nach einer Meldung still. */
    private static final long QUIET = 1200L;
    /** So weit sucht die Wache nach einer Glocke. */
    private static final int BELL_RANGE = 6;

    /** Wann jede Siedlung zuletzt gewarnt wurde (nicht gespeichert). */
    private static final Map<UUID, Long> LAST = new HashMap<>();

    private LandWatch() {}

    /** Wann die Siedlung zuletzt gewarnt wurde (Spielzeit; für Tests). */
    public static long lastReport(UUID town) {
        return LAST.getOrDefault(town, Long.MIN_VALUE);
    }

    /** Sind das Eindringlinge, die eine Wache meldet? Krieger der Reiche, Banditen und Plünderer (nicht jeder Zombie der Nacht). */
    public static boolean intruder(LivingEntity entity) {
        return entity instanceof RealmWarriorEntity || entity instanceof BanditEntity || entity instanceof Raider;
    }

    /** Ein Soldat hat einen neuen Gegner: Steht er im Land seiner Siedlung Wache, meldet er ihn. */
    public static void spotted(SoldierEntity soldier, LivingEntity enemy) {
        if (!(soldier.level() instanceof ServerLevel level) || soldier.getOwnerId() == null || soldier.getMode() == SoldierEntity.MODE_FOLLOW
                || !intruder(enemy)) {
            return;
        }
        MinecraftServer server = level.getServer();
        Town town = Towns.of(server).ruledBy(soldier.getOwnerId());
        if (town == null || !town.hasBanner() || !TownLand.contains(server, town, level.dimension(), soldier.blockPosition())) {
            return;
        }
        long now = level.getGameTime();
        Long last = LAST.get(town.id());
        if (last != null && now - last < QUIET) {
            return;
        }
        LAST.put(town.id(), now);
        report(level, town, enemy);
        BlockPos bell = bell(level, soldier.blockPosition());
        if (bell != null && level.getBlockState(bell).getBlock() instanceof BellBlock block) {
            block.attemptToRing(soldier, level, bell, null);
        }
    }

    /** Die Meldung an Herrn und Mitregenten: wer, wie viele, wo (vom Stadtbanner aus). */
    static void report(ServerLevel level, Town town, LivingEntity enemy) {
        int count = level.getEntitiesOfClass(LivingEntity.class, enemy.getBoundingBox().inflate(16.0),
                e -> e.isAlive() && e.getType() == enemy.getType() || enemy instanceof RealmWarriorEntity w
                        && e instanceof RealmWarriorEntity other && other.realm() == w.realm()).size();
        Component who = enemy instanceof RealmWarriorEntity warrior
                ? Component.translatable("border.kingdomsatwar.watch.warriors", Math.max(1, count), warrior.realm().shortName())
                : Component.translatable("border.kingdomsatwar.watch.enemies", Math.max(1, count), enemy.getType().getDescription());
        double dx = enemy.getX() - (town.banner().getX() + 0.5);
        double dz = enemy.getZ() - (town.banner().getZ() + 0.5);
        Component where = dx * dx + dz * dz < 24.0 * 24.0 ? Component.translatable("border.kingdomsatwar.watch.at_banner")
                : Component.translatable("border.kingdomsatwar.watch.where", Compass.roughDistance(dx, dz), Compass.describe(dx, dz));
        Component message = Component.translatable("border.kingdomsatwar.watch", town.name(), who, where).withStyle(ChatFormatting.GOLD);
        for (ServerPlayer player : level.getServer().getPlayerList().getPlayers()) {
            if (town.mayManage(player.getUUID())) {
                player.sendSystemMessage(message);
            }
        }
    }

    /** Die nächste Glocke bei der Wache (oder {@code null}). */
    private static @Nullable BlockPos bell(ServerLevel level, BlockPos at) {
        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;
        for (BlockPos pos : BlockPos.betweenClosed(at.offset(-BELL_RANGE, -3, -BELL_RANGE), at.offset(BELL_RANGE, 4, BELL_RANGE))) {
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof BellBlock) {
                double d = pos.distSqr(at);
                if (d < bestDist) {
                    best = pos.immutable();
                    bestDist = d;
                }
            }
        }
        return best;
    }
}
