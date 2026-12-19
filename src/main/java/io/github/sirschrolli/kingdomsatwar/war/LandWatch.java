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
        // seit 3.2.4: wer gefangen ist (gefesselt, im Kerker), dringt nicht ein
        return entity instanceof RealmWarriorEntity || entity instanceof BanditEntity bandit && !bandit.isCaptive() || entity instanceof Raider;
    }

    /** Wie oben, im Land von {@code town} – seit 3.0.3 auch ein Reich in Fehde mit ihr: sein Herr und seine Leute. */
    public static boolean intruder(MinecraftServer server, Town town, LivingEntity entity) {
        if (intruder(entity)) {
            return true;
        }
        java.util.UUID lord = PlayerRealms.lordOf(entity);
        return lord != null && PlayerRealms.enemies(server, town.owner(), lord);
    }

    /** Ein Soldat hat einen neuen Gegner: Steht er im Land seiner Siedlung Wache, meldet er ihn. */
    public static void spotted(SoldierEntity soldier, LivingEntity enemy) {
        if (!(soldier.level() instanceof ServerLevel level) || soldier.getOwnerId() == null || soldier.getMode() == SoldierEntity.MODE_FOLLOW) {
            return;
        }
        MinecraftServer server = level.getServer();
        Town town = Towns.of(server).ruledBy(soldier.getOwnerId());
        if (town == null || !town.hasBanner() || !intruder(server, town, enemy)
                || !TownLand.contains(server, town, level.dimension(), soldier.blockPosition())) {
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

    /**
     * Seit 3.0.3: Ein Spieler betritt das Land – liegt sein Reich mit ihm in Fehde, melden es die Wachen (wie einen Eindringling, den
     * eine Wache sieht; höchstens einmal je Minute und Siedlung).
     */
    public static void trespass(ServerLevel level, Town town, ServerPlayer player) {
        if (player.isSpectator() || !PlayerRealms.enemies(level.getServer(), town.owner(), player.getUUID())) {
            return;
        }
        long now = level.getGameTime();
        Long last = LAST.get(town.id());
        if (last != null && now - last < QUIET) {
            return;
        }
        LAST.put(town.id(), now);
        report(level, town, player);
    }

    /** Die Meldung an Herrn und Mitregenten (seit 3.0.3 auch an den Lehnsherrn): wer, wie viele, wo (vom Stadtbanner aus). */
    static void report(ServerLevel level, Town town, LivingEntity enemy) {
        MinecraftServer server = level.getServer();
        java.util.UUID lord = enemy instanceof RealmWarriorEntity ? null : PlayerRealms.lordOf(enemy);
        Town foe = lord == null ? null : PlayerRealms.realmOf(server, lord);
        int count = level.getEntitiesOfClass(LivingEntity.class, enemy.getBoundingBox().inflate(16.0),
                e -> e.isAlive() && (foe != null ? !(e instanceof net.minecraft.world.entity.player.Player) && lord.equals(PlayerRealms.lordOf(e))
                        : e.getType() == enemy.getType() || enemy instanceof RealmWarriorEntity w && e instanceof RealmWarriorEntity other
                                && other.realm() == w.realm())).size();
        Component who;
        if (foe != null && enemy instanceof net.minecraft.world.entity.player.Player player) {
            who = Component.translatable("border.kingdomsatwar.watch.lord", player.getName(), foe.name());
        } else if (foe != null) {
            who = Component.translatable("border.kingdomsatwar.watch.lord_men", Math.max(1, count), foe.name());
        } else {
            who = enemy instanceof RealmWarriorEntity warrior
                    ? Component.translatable("border.kingdomsatwar.watch.warriors", Math.max(1, count), warrior.realm().shortName())
                    : Component.translatable("border.kingdomsatwar.watch.enemies", Math.max(1, count), enemy.getType().getDescription());
        }
        double dx = enemy.getX() - (town.banner().getX() + 0.5);
        double dz = enemy.getZ() - (town.banner().getZ() + 0.5);
        Component where = dx * dx + dz * dz < 24.0 * 24.0 ? Component.translatable("border.kingdomsatwar.watch.at_banner")
                : Component.translatable("border.kingdomsatwar.watch.where", Compass.roughDistance(dx, dz), Compass.describe(dx, dz));
        Component message = Component.translatable("border.kingdomsatwar.watch", town.name(), who, where).withStyle(ChatFormatting.GOLD);
        LordBonds.Fealty fealty = LordBonds.of(server).fealty(town.id());
        Town liege = fealty == null ? null : Towns.of(server).byId(fealty.liege());
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (town.mayManage(player.getUUID()) || liege != null && liege.mayManage(player.getUUID())) {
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
