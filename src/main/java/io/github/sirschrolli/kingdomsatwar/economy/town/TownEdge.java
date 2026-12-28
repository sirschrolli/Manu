package io.github.sirschrolli.kingdomsatwar.economy.town;

import io.github.sirschrolli.kingdomsatwar.network.ModNetwork;
import io.github.sirschrolli.kingdomsatwar.network.TownEdgePayload;
import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.jspecify.annotations.Nullable;

/**
 * Der Rand der Siedlung (seit 1.1.1): wie weit sie reicht, was hineinpasst – und wer ihn sieht. Beim Bauen prüft der Server mit denselben Regeln, mit denen die Vorschau
 * eines Bauplans ihren Rahmen färbt.
 *
 * <p>Wer einen Bauplan in der Hand hält, erfährt zweimal je Sekunde, wo der Rand verläuft ({@link TownEdgePayload}); das Spiel zeichnet ihn auf den Boden. Gespeichert wird
 * dafür nichts, und legt man den Plan weg, hört es von selbst auf.
 */
public final class TownEdge {
    private TownEdge() {}

    // =====================================================================================
    // Was hineinpasst
    // =====================================================================================

    /** Gehört diese Säule zu einer Siedlung mit diesem Banner und dieser Reichweite? */
    public static boolean inside(BlockPos banner, int radius, int x, int z) {
        long dx = x - banner.getX();
        long dz = z - banner.getZ();
        return dx * dx + dz * dz <= (long) radius * radius;
    }

    /** Liegt dieser Umriss ganz in der Siedlung? Es zählen seine vier Ecken. */
    public static boolean inside(BlockPos banner, int radius, BoundingBox box) {
        return inside(banner, radius, box.minX(), box.minZ()) && inside(banner, radius, box.maxX(), box.maxZ())
                && inside(banner, radius, box.minX(), box.maxZ()) && inside(banner, radius, box.maxX(), box.minZ());
    }

    /**
     * Erlaubt der Rand einen Bau an dieser Stelle? Ein Haus steht ganz in der Siedlung. Von einem Burgbaustein ({@code castle}) muss nur die Mitte darin liegen, denn Mauern
     * stehen am Rand. Und ein eigener Plan ({@code custom}), der so groß ist, dass er nie ganz hineinpasste, muss sie nur berühren.
     */
    public static boolean allows(BlockPos banner, int radius, BoundingBox box, BlockPos origin, boolean castle, boolean custom) {
        if (castle) {
            return inside(banner, radius, origin.getX(), origin.getZ());
        }
        return inside(banner, radius, box)
                || custom && Math.max(box.getXSpan(), box.getZSpan()) > radius * 1.4 && TownManager.touches(box, banner, radius);
    }

    // =====================================================================================
    // Wer ihn sieht
    // =====================================================================================

    /** Wer einen Bauplan in der Hand hält, erfährt, wo der Rand verläuft. */
    public static void show(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            TownEdgePayload edge = of(player);
            if (edge != null) {
                ModNetwork.send(player, edge);
            }
        }
    }

    /**
     * Der Rand der Siedlung, in der dieser Spieler mit seinem Bauplan bauen würde: die, in der er steht, wenn er sie (mit)regiert, sonst seine eigene – oder die, in der er
     * Mitregent ist, auch wenn er gerade davor steht. {@code null}: kein Bauplan in der Hand, keine Siedlung, oder sie liegt in einer anderen Welt.
     */
    public static @Nullable TownEdgePayload of(ServerPlayer player) {
        if (player.isSpectator() || !(player.getMainHandItem().is(ModItems.BLUEPRINT.get()) || player.getOffhandItem().is(ModItems.BLUEPRINT.get()))) {
            return null;
        }
        var dimension = player.level().dimension();
        Towns towns = Towns.of(player.level().getServer());
        Town town = towns.managedAt(player.getUUID(), dimension, player.blockPosition());
        if (town == null) {
            town = towns.ruledBy(player.getUUID());
        }
        return town == null || !dimension.equals(town.dimension()) ? null : new TownEdgePayload(town.banner(), town.radius(), town.name());
    }
}
