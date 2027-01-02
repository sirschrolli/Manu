package io.github.sirschrolli.kingdomsatwar.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.phys.AABB;

/**
 * Obergrenzen für das Erscheinen von selbst (seit 1.0 Beta 3): Wesen, die in ihrer Welt fast allein in der Spawn-Liste stehen
 * (Leerenschlund, Nachtschwinge, Zerrling, Schattenpirscher, Kristallkriecher, Dornwicht, Anglerfisch, Splitterwächter),
 * füllten sonst die ganze Gegend – bis an die Obergrenze für Monster, die das Spiel um jeden Spieler kennt. Jetzt erscheint keines
 * mehr, wenn schon genug seiner Art in der Nähe sind (wie es Rissjäger, Aschengeist, Nachtwidder und Höhlentroll schon immer hielten),
 * und keines, wenn schon genug in der weiten Umgebung sind. Spawner, Spawn-Eier und Beschwörungen gelten nicht.
 */
public final class SpawnCrowd {
    private SpawnCrowd() {}

    /**
     * So weit reicht die weite Umgebung: Wesen erscheinen von selbst nur bis 128 Blöcke um einen Spieler und verschwinden weiter
     * draußen sofort – mit dem doppelten Abstand sieht jeder Punkt, an dem etwas erscheinen kann, den ganzen Umkreis des Spielers.
     */
    public static final double AREA_RADIUS = 256.0;

    /** Ist um {@code pos} (im Würfel mit dem Abstand {@code radius}) noch Platz – weniger als {@code max} dieser Art? */
    public static boolean room(LevelAccessor level, Class<? extends Entity> type, BlockPos pos, double radius, int max) {
        return level.getEntitiesOfClass(type, new AABB(pos).inflate(radius)).size() < max;
    }

    /**
     * Platz in der Nähe (weniger als {@code max} im Abstand {@code radius}) und in der weiten Umgebung (weniger als {@code area} im
     * Abstand {@link #AREA_RADIUS})? Die nahe Probe kommt zuerst – sie ist billiger und schlägt öfter an.
     */
    public static boolean room(LevelAccessor level, Class<? extends Entity> type, BlockPos pos, double radius, int max, int area) {
        return room(level, type, pos, radius, max) && room(level, type, pos, AREA_RADIUS, area);
    }
}
