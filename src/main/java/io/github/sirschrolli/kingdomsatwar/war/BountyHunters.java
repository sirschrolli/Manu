package io.github.sirschrolli.kingdomsatwar.war;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.economy.town.Towns;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntitySpawnReason;

/**
 * Das Kopfgeld (seit 2.0): Fürchten die Reiche einen Spieler, setzen sie einen Preis auf ihn aus und sperren ihm den Handel in ihren Dörfern.
 * Solange es steht, können ihm nachts in der Wildnis Kopfgeldjäger auflauern – Meuchler, die von hinten kommen, und ein Schütze, der sie
 * deckt. In einer Siedlung wagen sie nichts. Friede mit den Reichen (oder ein gewonnener Krieg) macht dem ein Ende.
 */
final class BountyHunters {
    private static final long DAY = 24000L;
    /** So lange steht ein Kopfgeld, und so viel Zeit vergeht mindestens zwischen zwei Überfällen. */
    private static final long STANDS = DAY * 10;
    private static final long PAUSE = DAY * 2;

    private BountyHunters() {}

    /** Setzt ein Kopfgeld aus. */
    static void post(ServerLevel level, ServerPlayer player, List<Realm> realms, int threat) {
        WarState state = WarPlans.state(level);
        long now = level.getGameTime();
        boolean first = state.bountyUntil.put(player.getUUID(), now + STANDS) == null;
        if (first) {
            state.huntedAt.put(player.getUUID(), now - PAUSE / 2);
        }
        WarPlans.save(level);
        player.sendSystemMessage(Component.translatable("war.kingdomsatwar.bounty", WarPlans.names(realms), 10 + threat / 2).withStyle(ChatFormatting.RED));
        player.sendSystemMessage(Component.translatable("war.kingdomsatwar.bounty.hint").withStyle(ChatFormatting.YELLOW));
    }

    static void tick(ServerLevel level) {
        WarState state = WarPlans.state(level);
        if (state.bountyUntil.isEmpty()) {
            return;
        }
        long now = level.getGameTime();
        long clock = WarPlans.clock(level);
        for (Map.Entry<UUID, Long> entry : Map.copyOf(state.bountyUntil).entrySet()) {
            ServerPlayer player = level.getServer().getPlayerList().getPlayer(entry.getKey());
            if (player == null) {
                continue;
            }
            List<Realm> hostile = WarPlans.hostile(level, player.getUUID());
            if (entry.getValue() < now || hostile.isEmpty()) {
                state.bountyUntil.remove(entry.getKey());
                WarPlans.save(level);
                player.sendSystemMessage(Component.translatable("war.kingdomsatwar.bounty.over").withStyle(ChatFormatting.GREEN));
                continue;
            }
            if (clock < 13500L || clock > 22000L || player.level() != level || player.isCreative() || player.isSpectator() || player.isSleeping()
                    || now - state.huntedAt.getOrDefault(player.getUUID(), 0L) < PAUSE || level.getRandom().nextInt(12) != 0
                    || !level.canSeeSky(player.blockPosition().above()) || Towns.of(level.getServer()).at(level.dimension(), player.blockPosition()) != null) {
                continue;
            }
            if (ambush(level, player, hostile.get(level.getRandom().nextInt(hostile.size()))) > 0) {
                state.huntedAt.put(player.getUUID(), now);
                WarPlans.save(level);
            }
        }
    }

    /** Sie kommen aus dem Dunkel hinter ihm. Gibt zurück, wie viele es sind. */
    static int ambush(ServerLevel level, ServerPlayer player, Realm realm) {
        WarLessons.Lesson lesson = WarLessons.of(level, player.getUUID());
        List<WarriorRole> roles = List.of(WarriorRole.ASSASSIN, WarriorRole.ASSASSIN, lesson.dragons() > 0.2f ? WarriorRole.DRAGONHUNTER : WarriorRole.CROSSBOWMAN);
        int count = 0;
        float behind = player.getYRot() + 180.0f;
        for (int i = 0; i < roles.size(); i++) {
            BlockPos at = null;
            for (int tries = 0; tries < 8 && at == null; tries++) {
                float a = (behind + (level.getRandom().nextFloat() - 0.5f) * 90.0f) * Mth.DEG_TO_RAD;
                double r = 20.0 + level.getRandom().nextDouble() * 8.0;
                at = WarPlans.ground(level, player.blockPosition().offset((int) Math.round(-Mth.sin(a) * r), 0, (int) Math.round(Mth.cos(a) * r)));
                if (at != null && Math.abs(at.getY() - player.getY()) > 10.0) {
                    at = null;
                }
            }
            RealmWarriorEntity man = at == null ? null : ModEntities.REALM_WARRIORS.get(roles.get(i)).get().create(level, EntitySpawnReason.EVENT);
            if (man == null) {
                continue;
            }
            man.setRealm(realm);
            man.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, player.getYRot(), 0.0f);
            man.finalizeSpawn(level, level.getCurrentDifficultyAt(at), EntitySpawnReason.EVENT, null);
            man.setRealm(realm);
            man.joinPatrol(at, player, level.getGameTime() + 3600L);
            man.setPersistenceRequired();
            level.addFreshEntity(man);
            man.setTarget(player);
            count++;
        }
        if (count > 0) {
            KingdomsAtWar.LOGGER.info("{} Kopfgeldjäger von {} lauern {} auf", count, realm.id(), player.getScoreboardName());
        }
        return count;
    }
}
