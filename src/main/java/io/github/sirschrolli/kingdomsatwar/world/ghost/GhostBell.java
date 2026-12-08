package io.github.sirschrolli.kingdomsatwar.world.ghost;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.entity.ghost.VillageGhost;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.VanillaGameEvent;

/**
 * Die Glocke des Geisterdorfs (seit 3.3.11): Läutet nachts eine Glocke, und es sind Geister in der Nähe, hören sie sie. Hat einer der
 * Spieler ringsum alle fünf Geschichten gehört, finden die Geister Ruhe (jeder sagt Lebewohl und vergeht, alle ringsum bekommen den
 * Erfolg „Ruhe in Frieden“); sonst bittet der Pfarrer, erst allen zuzuhören.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class GhostBell {
    /** So weit hören die Geister die Glocke. */
    public static final double RANGE = 48.0;

    private GhostBell() {}

    @SubscribeEvent
    static void onGameEvent(VanillaGameEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !event.getVanillaEvent().is(GameEvent.BLOCK_CHANGE)) {
            return;
        }
        BlockPos pos = BlockPos.containing(event.getEventPosition());
        if (level.getBlockState(pos).getBlock() instanceof BellBlock) {
            rung(level, pos, event.getCause());
        }
    }

    /** Die Glocke bei {@code pos} hat geläutet; {@code true}, wenn die Geister ringsum damit Ruhe finden. */
    public static boolean rung(ServerLevel level, BlockPos pos, Entity cause) {
        AABB around = new AABB(pos).inflate(RANGE);
        // nur nachts hören sie sie (bei Tag sind sie nicht da)
        List<VillageGhost> ghosts = level.getEntitiesOfClass(VillageGhost.class, around, g -> g.isAlive() && g.farewellTicks() < 0 && g.night());
        if (ghosts.isEmpty()) {
            return false;
        }
        List<ServerPlayer> players = level.getEntitiesOfClass(ServerPlayer.class, around, p -> !p.isSpectator() && p.isAlive());
        if (players.stream().noneMatch(GhostStories::complete)) {
            // zu früh: Der Pfarrer bittet, erst allen zuzuhören
            ghosts.stream().filter(g -> g.role() == VillageGhost.PRIEST).findFirst().orElse(ghosts.getFirst()).notYet();
            return false;
        }
        for (VillageGhost ghost : ghosts) {
            ghost.farewell();
        }
        for (ServerPlayer player : players) {
            Achievements.grant(player, "adventure/ghost_rest");
        }
        return true;
    }
}
