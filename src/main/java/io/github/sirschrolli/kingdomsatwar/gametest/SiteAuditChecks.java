package io.github.sirschrolli.kingdomsatwar.gametest;

import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/** Die Bauprüfung ({@link BuildAudit}) für die Prüfung der Bauwerke in echtem Gelände (Vorführung „worldsiteaudit“). */
public final class SiteAuditChecks {
    private SiteAuditChecks() {}

    public static List<String> blocks(ServerLevel level, BoundingBox box) {
        return BuildAudit.blocks(level, box, pos -> pos.toShortString());
    }

    /** Die Begehbarkeit ({@link WalkAudit}): unerreichbare Truhen und Betten, Treppen, die man nicht hinauf kommt. */
    public static List<WalkAudit.Finding> walk(ServerLevel level, BoundingBox box, java.util.function.Function<net.minecraft.core.BlockPos, String> where) {
        return WalkAudit.check(level, box, where);
    }

    /** Wie {@link #walk}; kommt man von außen nicht hinein, wird ab {@code inside} geprüft (siehe {@link WalkAudit#checkWithin}). */
    public static List<WalkAudit.Finding> walk(ServerLevel level, BoundingBox box, java.util.function.Function<net.minecraft.core.BlockPos, String> where,
            List<net.minecraft.core.BlockPos> inside) {
        return WalkAudit.checkWithin(level, box, where, inside);
    }
}
