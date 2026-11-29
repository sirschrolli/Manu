package io.github.sirschrolli.kingdomsatwar.gametest;

import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/** Die Bauprüfung ({@link BuildAudit}) für die Prüfung der Bauwerke in echtem Gelände (Vorführung „worldsiteaudit“). */
public final class SiteAuditChecks {
    private SiteAuditChecks() {}

    public static List<String> blocks(ServerLevel level, BoundingBox box) {
        return BuildAudit.check(level, box, pos -> pos.toShortString());
    }
}
