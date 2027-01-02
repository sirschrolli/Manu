package io.github.sirschrolli.kingdomsatwar.dungeon;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonPlan.Kind;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonPlan.Room;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Die besonderen Räume der Dungeons (seit 3.3.1), soweit sie etwas tun, solange man darin ist: In der Dunkelkammer hüllt einen Finsternis
 * ein (Dunkelheit, immer wieder erneuert); wer sie betritt, liest es einmal unten im Bild. Die übrigen – Bibliothek, Opferaltar,
 * Wunschbrunnen – wirken durch ihre Blöcke.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class DungeonRooms {
    /** Wer gerade in einer Dunkelkammer ist. */
    private static final Set<UUID> IN_DARK = new HashSet<>();

    private DungeonRooms() {}

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % 10 != 0) {
            return;
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            update(player);
        }
    }

    /** Ist dieser Spieler in einer Dunkelkammer, hüllt ihn Finsternis ein (sonst nichts). Für Tests auch von außen. */
    public static void update(ServerPlayer player) {
        boolean dark = false;
        if (!player.isSpectator() && !player.isCreative() && DungeonWorlds.isRealm(player.level())) {
            DungeonWorlds.Dungeon dungeon = DungeonWorlds.of(player.level().getServer()).at(player);
            Room room = dungeon == null ? null : DungeonRealm.room(dungeon.plan(), dungeon.index(), player.getX(), player.getY() + 0.1, player.getZ());
            dark = room != null && room.kind == Kind.DARK;
        }
        if (!dark) {
            IN_DARK.remove(player.getUUID());
            return;
        }
        player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 60, 0, false, false));
        if (IN_DARK.add(player.getUUID())) {
            player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.dungeon.dark_enter").withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    /** Ist dieser Spieler gerade in einer Dunkelkammer? */
    public static boolean inDark(ServerPlayer player) {
        return IN_DARK.contains(player.getUUID());
    }
}
