package io.github.sirschrolli.kingdomsatwar.games;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.economy.town.BuildingType;
import io.github.sirschrolli.kingdomsatwar.economy.town.Town;
import io.github.sirschrolli.kingdomsatwar.economy.town.Towns;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingExperienceDropEvent;
import net.neoforged.neoforge.event.entity.living.MobSpawnEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jspecify.annotations.Nullable;

/** Alle Großen Arenen, in deren Nähe gerade jemand ist (seit 2.0), und was ihnen zugetragen wird: wer wen trifft, wer ausweicht, wer fällt. */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class Arenas {
    /** So nah muss einer sein, damit die Arena lebt, und so lange (Ticks) lebt sie noch, wenn alle fort sind. */
    private static final double NEAR = 84.0;
    private static final int LONELY = 200;

    private static final Map<UUID, Arena> OPEN = new HashMap<>();

    private Arenas() {}

    public static @Nullable Arena of(@Nullable UUID id) {
        return id == null ? null : OPEN.get(id);
    }

    /** Die Arena, in der er steht (oder vor der). */
    public static @Nullable Arena around(Entity who) {
        for (Arena arena : OPEN.values()) {
            if (arena.around(who)) {
                return arena;
            }
        }
        return null;
    }

    /** Öffnet eine Arena, auch ohne Siedlung (Vorführungen und Prüfungen). */
    public static Arena open(ServerLevel level, UUID id, Town.Building building) {
        Arena arena = OPEN.computeIfAbsent(id, key -> new Arena(key, level, building));
        arena.lonely = 0;
        return arena;
    }

    public static void shut(UUID id) {
        Arena arena = OPEN.remove(id);
        if (arena != null) {
            arena.close();
        }
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (!server.tickRateManager().runsNormally()) {
            return;
        }
        if (server.getTickCount() % 20 == 0) {
            find(server);
        }
        for (Arena arena : List.copyOf(OPEN.values())) {
            if (!arena.level.hasChunkAt(ArenaPlan.block(arena.building, 0, 0, 0))) {
                continue;
            }
            arena.tick();
        }
    }

    /** Welche Arenen gerade jemand sieht. */
    private static void find(MinecraftServer server) {
        for (Town town : Towns.of(server).all()) {
            ServerLevel level = server.getLevel(town.dimension());
            if (level == null || OPEN.containsKey(town.id())) {
                continue;
            }
            for (Town.Building building : town.buildings()) {
                if (building.type() == BuildingType.GRAND_ARENA && seen(level, ArenaPlan.block(building, 0, 0, 0))) {
                    OPEN.put(town.id(), new Arena(town.id(), level, building));
                }
            }
        }
        for (ArenaBook.Stray stray : ArenaBook.of(server).strays) {
            ServerLevel level = server.getLevel(stray.dimension());
            if (level != null && !OPEN.containsKey(stray.id()) && seen(level, ArenaPlan.block(stray.building(), 0, 0, 0))) {
                OPEN.put(stray.id(), new Arena(stray.id(), level, stray.building()));
            }
        }
        for (Arena arena : List.copyOf(OPEN.values())) {
            Town town = Towns.of(server).byId(arena.id);
            boolean stands = town == null || town.buildings().contains(arena.building);
            arena.lonely = seen(arena.level, ArenaPlan.block(arena.building, 0, 0, 0)) ? 0 : arena.lonely + 20;
            if (!stands || arena.lonely > LONELY) {
                OPEN.remove(arena.id);
                arena.close();
            }
        }
    }

    private static boolean seen(ServerLevel level, BlockPos middle) {
        for (ServerPlayer player : level.players()) {
            if (player.blockPosition().distSqr(middle) < NEAR * NEAR) {
                return true;
            }
        }
        return false;
    }

    /** Der Server hört auf: Es bleibt nichts stehen. */
    public static void shutAll() {
        List.copyOf(OPEN.keySet()).forEach(Arenas::shut);
    }

    // =====================================================================================
    // Was geschieht
    // =====================================================================================

    private static @Nullable Bout bout(GladiatorEntity who) {
        Arena arena = of(who.arena());
        return arena == null ? null : arena.bout();
    }

    /** In welchem Spiel dieser Spieler gerade mitkämpft. */
    public static @Nullable Bout playing(Entity who) {
        for (Arena arena : OPEN.values()) {
            if (arena.bout() != null && arena.bout().players.contains(who.getUUID())) {
                return arena.bout();
            }
        }
        return null;
    }

    static boolean opposes(GladiatorEntity me, LivingEntity other) {
        Bout bout = bout(me);
        return bout != null && bout.opposes(me, other);
    }

    static void beaten(ServerLevel level, GladiatorEntity who, LivingEntity by) {
        Bout bout = bout(who);
        if (bout != null) {
            bout.beaten(who, by);
        }
    }

    static void landed(ServerLevel level, LivingEntity by, LivingEntity on, float damage) {
        Bout bout = by instanceof GladiatorEntity me ? bout(me) : on instanceof GladiatorEntity other ? bout(other) : null;
        if (bout != null) {
            bout.landed(by, on, damage);
        }
    }

    static void evaded(ServerLevel level, GladiatorEntity by, LivingEntity who) {
        Bout bout = bout(by);
        if (bout != null) {
            bout.evaded(who);
        }
    }

    static void parried(ServerLevel level, LivingEntity who, LivingEntity by) {
        Bout bout = who instanceof GladiatorEntity me ? bout(me) : by instanceof GladiatorEntity other ? bout(other) : null;
        if (bout != null) {
            bout.parried(who, by);
        }
    }

    static void shows(ServerLevel level, GladiatorEntity who) {
        Bout bout = bout(who);
        if (bout != null) {
            bout.shows(who);
        }
    }

    /** Jemand hat den Gong geschlagen. */
    static void rung(ServerLevel level, ArenaPropEntity gong) {
        Arena arena = around(gong);
        if (arena != null) {
            arena.react(CrowdEntity.Mood.CLAP, 0.8f);
        }
    }

    // =====================================================================================
    // Niemand stirbt in der Arena
    // =====================================================================================

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            Bout bout = playing(player);
            if (bout != null && bout.fighting()) {
                event.setCanceled(true);
                player.setHealth(1.0f);
                bout.fallen(player);
            }
        }
    }

    @SubscribeEvent
    static void onDamage(LivingDamageEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && player.isAlive() && player.getHealth() <= Bout.SPENT) {
            Bout bout = playing(player);
            if (bout != null && bout.fighting()) {
                bout.fallen(player);
            }
        } else if (event.getEntity().entityTags().contains(BeastHunt.MARK) && event.getSource().getEntity() instanceof ServerPlayer player) {
            Bout bout = playing(player);
            if (bout != null) {
                bout.landed(player, event.getEntity(), event.getInflictedDamage());
            }
        }
    }

    /** Die Bestien der Arena lassen nichts fallen (sonst stünde man den ganzen Tag davor). */
    @SubscribeEvent
    static void onDrops(LivingDropsEvent event) {
        if (event.getEntity().entityTags().contains(BeastHunt.MARK)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void onExperience(LivingExperienceDropEvent event) {
        if (event.getEntity().entityTags().contains(BeastHunt.MARK)) {
            event.setDroppedExperience(event.getDroppedExperience() / 3);
        }
    }

    /** Nachts auf dem Sand oder zwischen den Bänken steht kein Untoter auf, solange jemand in der Nähe ist. */
    @SubscribeEvent
    static void onSpawn(MobSpawnEvent.PositionCheck event) {
        if (event.getSpawnType() == EntitySpawnReason.NATURAL && event.getEntity() instanceof Enemy && around(event.getEntity()) != null) {
            event.setResult(MobSpawnEvent.PositionCheck.Result.FAIL);
        }
    }

    /** Was von einer abgebrochenen Hatz gespeichert wurde, kommt nicht wieder. */
    @SubscribeEvent
    static void onJoin(EntityJoinLevelEvent event) {
        if (event.loadedFromDisk() && event.getEntity().entityTags().contains(BeastHunt.MARK)) {
            event.setCanceled(true);
        }
    }

    static List<ServerPlayer> near(Arena arena) {
        List<ServerPlayer> there = new ArrayList<>();
        for (ServerPlayer player : arena.level.players()) {
            if (arena.around(player)) {
                there.add(player);
            }
        }
        return there;
    }
}
