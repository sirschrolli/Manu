package io.github.sirschrolli.kingdomsatwar.entity.dragon;

import io.github.sirschrolli.kingdomsatwar.economy.town.BuildingType;
import io.github.sirschrolli.kingdomsatwar.economy.town.Town;
import io.github.sirschrolli.kingdomsatwar.economy.town.Towns;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Was der Drachenhorst einer Siedlung (economy/town/RoostDesigns) für die Drachen bedeutet (seit 2.0): Wer dort sitzt oder umherstreift, erholt sich und wächst schneller,
 * doppelt so gut, solange ein Drachenpfleger da arbeitet; unter seiner Obhut brütet dort auch jedes Drachenei, gleich welcher Art.
 */
public final class DragonRoost {
    /** So weit um den Fuß des Turms reicht er, und so hoch. */
    private static final int REACH = 20;
    private static final int HIGH = 32;

    private DragonRoost() {}

    /** Der Horst, zu dem diese Stelle gehört ({@code null}: keiner). */
    public static Town.@Nullable Building at(ServerLevel level, BlockPos pos) {
        Town town = Towns.of(level.getServer()).at(level.dimension(), pos);
        if (town == null) {
            return null;
        }
        for (Town.Building building : town.buildings()) {
            if (building.type() == BuildingType.DRAGON_ROOST) {
                BlockPos foot = building.origin();
                if (Math.abs(pos.getX() - foot.getX()) <= REACH && Math.abs(pos.getZ() - foot.getZ()) <= REACH && pos.getY() >= foot.getY() - 6 && pos.getY() <= foot.getY() + HIGH) {
                    return building;
                }
            }
        }
        return null;
    }

    /** 0: kein Horst, 1: ein Horst, 2: ein Horst mit Pfleger. */
    public static int care(ServerLevel level, BlockPos pos) {
        Town.Building roost = at(level, pos);
        if (roost == null) {
            return 0;
        }
        Town town = Towns.of(level.getServer()).at(level.dimension(), pos);
        return town != null && town.workers(roost.origin()) > 0 ? 2 : 1;
    }

    /** Die Drachen, die gerade zu diesem Horst gehören. */
    public static List<DragonEntity> guests(ServerLevel level, BlockPos foot) {
        List<DragonEntity> found = new ArrayList<>(level.getEntitiesOfClass(DragonEntity.class, new AABB(foot).inflate(REACH, 0.0, REACH).expandTowards(0.0, HIGH, 0.0).expandTowards(0.0, -6.0, 0.0),
                d -> d.isAlive() && d.isTame() && !d.isVehicle()));
        Vec3 at = Vec3.atBottomCenterOf(foot);
        found.sort((a, b) -> Double.compare(a.distanceToSqr(at), b.distanceToSqr(at)));
        return found;
    }

    /** Alle zwei Sekunden: Ruhe und Pflege. */
    static void rest(ServerLevel level, DragonEntity dragon) {
        if (!dragon.isTame() || dragon.isVehicle() || dragon.getTarget() != null || dragon.isPerched()) {
            return;
        }
        int care = care(level, dragon.blockPosition());
        if (care == 0) {
            return;
        }
        if (dragon.getHealth() < dragon.getMaxHealth()) {
            dragon.heal(dragon.getMaxHealth() * 0.004f * care);
        }
        dragon.addGrowth(20 * care);
    }
}
