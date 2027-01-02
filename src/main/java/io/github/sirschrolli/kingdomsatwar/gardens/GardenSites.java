package io.github.sirschrolli.kingdomsatwar.gardens;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.architect.WonderSite;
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
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jspecify.annotations.Nullable;

/** Alle Hängenden Gärten, in deren Nähe gerade jemand ist (seit 2.0). */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class GardenSites {
    /** So nah muss einer sein, damit dort jemand gießt, und so lange (Ticks) geht es noch weiter, wenn alle fort sind. */
    private static final double NEAR = 84.0;
    private static final int LONELY = 200;

    private static final Map<UUID, Garden> OPEN = new HashMap<>();

    private GardenSites() {}

    public static @Nullable Garden of(@Nullable UUID id) {
        return id == null ? null : OPEN.get(id);
    }

    /** Die Gärten, in denen er steht. */
    public static @Nullable Garden around(Entity who) {
        for (Garden garden : OPEN.values()) {
            if (garden.around(who)) {
                return garden;
            }
        }
        return null;
    }

    /** Öffnet Gärten, auch ohne Siedlung (Vorführungen und Prüfungen). */
    public static Garden open(ServerLevel level, UUID id, Town.Building building) {
        Garden garden = OPEN.computeIfAbsent(id, key -> new Garden(key, level, building));
        garden.lonely = 0;
        return garden;
    }

    public static void shut(UUID id) {
        Garden garden = OPEN.remove(id);
        if (garden != null) {
            garden.close();
        }
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (!server.tickRateManager().runsNormally()) {
            return;
        }
        if (server.getTickCount() % 20 == 10) {
            find(server);
        }
        for (Garden garden : List.copyOf(OPEN.values())) {
            if (garden.level.hasChunkAt(garden.site.block(0, 0, 0)) && garden.level.hasChunkAt(garden.site.block(0, 0, -28))) {
                garden.tick();
            }
        }
    }

    private static void find(MinecraftServer server) {
        for (Town town : Towns.of(server).all()) {
            ServerLevel level = server.getLevel(town.dimension());
            if (level == null || OPEN.containsKey(town.id())) {
                continue;
            }
            for (Town.Building building : town.buildings()) {
                if (building.type() == BuildingType.HANGING_GARDENS && seen(level, new WonderSite(building).block(0, 0, 0))) {
                    OPEN.put(town.id(), new Garden(town.id(), level, building));
                }
            }
        }
        for (GardenBook.Stray stray : GardenBook.of(server).strays) {
            ServerLevel level = server.getLevel(stray.dimension());
            if (level != null && !OPEN.containsKey(stray.id()) && seen(level, new WonderSite(stray.building()).block(0, 0, 0))) {
                OPEN.put(stray.id(), new Garden(stray.id(), level, stray.building()));
            }
        }
        for (Garden garden : List.copyOf(OPEN.values())) {
            Town town = Towns.of(server).byId(garden.id);
            boolean stands = town == null || town.buildings().contains(garden.building);
            garden.lonely = seen(garden.level, garden.site.block(0, 0, 0)) ? 0 : garden.lonely + 20;
            if (!stands || garden.lonely > LONELY) {
                OPEN.remove(garden.id);
                garden.close();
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
        List.copyOf(OPEN.keySet()).forEach(GardenSites::shut);
    }

    private static @Nullable WonderSite site(Town town) {
        for (Town.Building building : town.buildings()) {
            if (building.type() == BuildingType.HANGING_GARDENS) {
                return new WonderSite(building);
            }
        }
        return null;
    }

    /** Steht er in den Gärten seiner Siedlung (oder auf dem Platz davor)? */
    public static boolean inside(Town town, Vec3 at) {
        WonderSite site = site(town);
        return site != null && GardenPlan.inside(site.from(at));
    }

    /** Wohin er zuerst muss, um in den Gärten nach {@code to} zu kommen: von draußen erst einmal auf den Platz vor der Treppe (auf dem kürzesten Weg stünde er vor einer Wand). */
    public static BlockPos way(Town town, Vec3 from, BlockPos to) {
        WonderSite site = site(town);
        if (site == null || !GardenPlan.inside(site.from(Vec3.atBottomCenterOf(to)))) {
            return to;
        }
        Vec3 local = site.from(from);
        boolean there = Math.abs(local.x) < 14.5 && local.z > -33.0 && local.z < -20.0 || Math.abs(local.x) < 24.0 && local.z >= -20.0 && local.z < 21.0 && local.y > 2.0;
        return there ? to : BlockPos.containing(site.at(0.0, 0.1, -29.0));
    }

    /** Die Bänke in den Gärten dieser Siedlung (leer: Sie hat keine). */
    public static List<BlockPos> benches(Town town) {
        WonderSite site = site(town);
        if (site == null) {
            return List.of();
        }
        List<BlockPos> out = new ArrayList<>();
        GardenPlan.benches().forEach(b -> out.add(site.block(b.getX(), b.getY(), b.getZ())));
        return out;
    }

    /** Wo man am Abend in den Gärten spazieren geht: an irgendeinem Beet der unteren beiden Terrassen oder auf dem Platz davor ({@code null}: Die Siedlung hat keine). */
    public static @Nullable BlockPos stroll(Town town, RandomSource random) {
        WonderSite site = site(town);
        if (site == null) {
            return null;
        }
        int number = random.nextInt(20);
        Vec3 at = number < 16 ? GardenPlan.beds().get(number).stand() : new Vec3(random.nextInt(25) - 12, 0.0, -29.0);
        return BlockPos.containing(site.at(at).add(0.0, 0.1, 0.0));
    }
}
