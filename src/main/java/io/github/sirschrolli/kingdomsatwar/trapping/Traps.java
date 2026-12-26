package io.github.sirschrolli.kingdomsatwar.trapping;

import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LightLayer;

/**
 * Was Schlinge und Kastenfalle gemeinsam haben (seit 3.7.6). Wild geht nur in eine Falle, wo es ruhig ist ({@link #quiet}): draußen
 * (genug Himmelslicht – auch unter Bäumen), im Dunkeln (kein Fackelschein) und ohne Menschen in der Nähe. Nachts geht es öfter
 * hinein als am Tag ({@link #lucky}). Bei drei Zufallstakten je Takt kommt so etwa alle sechs Minuten (nachts) bis zwölf Minuten
 * (am Tag) ein Tier in eine Falle.
 */
public final class Traps {
    private Traps() {}

    /** Nachts geht je Zufallstakt eins von so vielen Tieren hinein … */
    public static final int NIGHT = 5;
    /** … am Tag eins von so vielen. */
    public static final int DAY = 10;
    /** So nah (Blöcke) darf niemand sein, sonst bleibt das Wild fern. */
    public static final double SHY = 12.0;
    /** Ab so viel Licht von Fackeln, Laternen oder Feuer bleibt das Wild fern. */
    public static final int LIGHT = 8;
    /** So viel Himmelslicht braucht es mindestens – Fallen in Höhlen und Häusern bleiben leer. */
    public static final int SKY = 8;

    /** Ist es hier ruhig genug für Wild? Draußen, dunkel, niemand in der Nähe (Zuschauer zählen nicht). */
    public static boolean quiet(ServerLevel level, BlockPos pos) {
        if (level.getBrightness(LightLayer.BLOCK, pos) >= LIGHT || level.getBrightness(LightLayer.SKY, pos) < SKY) {
            return false;
        }
        double range = SHY * SHY;
        for (ServerPlayer player : level.players()) {
            if (!player.isSpectator() && player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) < range) {
                return false;
            }
        }
        return true;
    }

    /** Geht in diesem Zufallstakt ein Tier hinein? Nachts öfter als am Tag. */
    public static boolean lucky(ServerLevel level, RandomSource random) {
        return random.nextInt(level.isDarkOutside() ? NIGHT : DAY) == 0;
    }

    /** Gibt dem Fallensteller den Fang (was nicht ins Inventar passt, fällt vor ihm zu Boden) und verleiht „Fallensteller“. */
    public static void hand(Player player, List<ItemStack> items, Prey prey) {
        for (ItemStack stack : items) {
            player.getInventory().placeItemBackInInventory(stack, Prediction.SERVER_ONLY);
        }
        caught(player, prey);
    }

    /** Ein Fang, der durch die Hände des Spielers ging (genommen oder freigelassen): die Erfolge. */
    public static void caught(Player player, Prey prey) {
        if (player instanceof ServerPlayer server) {
            Achievements.grant(server, "adventure/trapper");
            if (prey == Prey.SILVER_FOX) {
                Achievements.grant(server, "adventure/silver_fox");
            }
        }
    }
}
