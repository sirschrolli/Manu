package io.github.sirschrolli.kingdomsatwar.world.ghost;

import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.entity.ghost.VillageGhost;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import net.minecraft.server.level.ServerPlayer;

/**
 * Welche Geister des Geisterdorfs ein Spieler zu Ende gehört hat (seit 3.3.11): eine Bitmaske am Spieler (bleibt nach dem Tod). Wer
 * alle fünf gehört hat, bekommt den Erfolg „Geistergeschichten“ – und nur dann bringt das Läuten der Glocke die Geister zur Ruhe.
 */
public final class GhostStories {
    /** Alle fünf gehört. */
    public static final int ALL = (1 << VillageGhost.ROLES) - 1;

    private GhostStories() {}

    /** Welche Geister er gehört hat (Bit je Geist). */
    public static int heard(ServerPlayer player) {
        return player.getData(ModAttachments.GHOST_STORIES) & ALL;
    }

    /** Hat er alle fünf gehört? */
    public static boolean complete(ServerPlayer player) {
        return heard(player) == ALL;
    }

    /** Er hat die Geschichte dieses Geists zu Ende gehört; {@code true}, wenn er damit alle fünf kennt. */
    public static boolean hear(ServerPlayer player, int role) {
        int before = heard(player);
        int after = before | 1 << Math.clamp(role, 0, VillageGhost.ROLES - 1);
        if (after != before) {
            player.setData(ModAttachments.GHOST_STORIES, after);
        }
        if (after == ALL) {
            Achievements.grant(player, "adventure/ghost_stories");
            return true;
        }
        return false;
    }
}
