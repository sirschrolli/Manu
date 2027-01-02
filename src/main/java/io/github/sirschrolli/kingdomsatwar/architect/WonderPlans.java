package io.github.sirschrolli.kingdomsatwar.architect;

import io.github.sirschrolli.kingdomsatwar.arena.StagePlan;
import io.github.sirschrolli.kingdomsatwar.economy.town.Blueprint;
import io.github.sirschrolli.kingdomsatwar.economy.town.BuildingType;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;

/**
 * Die Baupläne der Wunder (seit 2.0): Die Große Arena und die Hängenden Gärten sind so groß, dass der Baumeister sie wie einen eigenen Plan des Dragon Architect in Abschnitten
 * baut. Gezeichnet sind sie in tools/schoepfung ({@code wunder_arena.py}, {@code wunder_gaerten.py}); hier werden sie zu einer Vermessung, wie sie auch ein abgezeichnetes Haus hätte.
 * Ein Wunder kostet nur jeden vierten Stein ({@link #PAID}).
 */
public final class WonderPlans {
    public static final String ARENA = "wunder_arena";
    public static final String GARDENS = "wunder_gaerten";
    /** So viele Blöcke baut der Baumeister aus einer Einheit Baustoff. */
    public static final int PAID = 4;

    private record Wonder(PlanScan scan, PlanInfo info, Blueprint blueprint, Vec3i shift) {}

    private static final Map<String, Wonder> PLANS = new HashMap<>();

    private WonderPlans() {}

    /** Der Plan eines Wunders ({@code null}: Diese Gebäudeart ist keines). */
    public static @Nullable String id(BuildingType type) {
        return switch (type) {
            case GRAND_ARENA -> ARENA;
            case HANGING_GARDENS -> GARDENS;
            default -> null;
        };
    }

    public static boolean is(@Nullable String id) {
        return id != null && id.startsWith("wunder_");
    }

    public static PlanScan scan(String id) {
        return of(id).scan;
    }

    public static PlanInfo info(String id) {
        return of(id).info;
    }

    public static Blueprint blueprint(String id) {
        return of(id).blueprint;
    }

    /** Eine Stelle aus dem gezeichneten Plan (dort ist die Mitte des Kampfplatzes 0/0) im Bauplan, in dem die Mitte der Grundfläche 0/0 ist. */
    public static BlockPos local(String id, int x, int y, int z) {
        Vec3i shift = of(id).shift;
        return new BlockPos(x - shift.getX(), y, z - shift.getZ());
    }

    private static synchronized Wonder of(String id) {
        return PLANS.computeIfAbsent(id, key -> {
            int[] middle = new int[2];
            PlanScan scan = PlanScan.stage(StagePlan.of(key), 40, 40, middle);
            PlanInfo full = PlanInfo.of(key, key, Util.NIL_UUID, "", 0L, scan);
            List<Integer> units = new ArrayList<>();
            full.costs().units().forEach(u -> units.add((u + PAID - 1) / PAID));
            PlanInfo info = new PlanInfo(key, key, full.author(), "", 0L, full.shape(), new PlanInfo.Costs(full.costs().blocks(), units, List.of()), full.pictures());
            return new Wonder(scan, info, scan.toBlueprint(), new Vec3i(middle[0], 0, middle[1]));
        });
    }
}
