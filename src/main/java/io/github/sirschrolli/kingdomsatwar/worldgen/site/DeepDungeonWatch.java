package io.github.sirschrolli.kingdomsatwar.worldgen.site;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.worldgen.lair.ModStructures;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Wer im Tiefen Kerker (seit 3.1.2) eine neue Ebene betritt, sieht ihren Namen groß im Bild („Das Verlies – Zweite Ebene des Tiefen
 * Kerkers“); wer die tiefste erreicht, bekommt den Fortschritt „Bis auf den Grund“. Jede Sekunde geprüft; auf den Treppen zwischen
 * den Ebenen bleibt die alte Ebene gemerkt, erst wer den Kerker verlässt, sieht beim Wiederkommen alles von vorn.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class DeepDungeonWatch {
    /** Außerhalb jedes Tiefen Kerkers. */
    public static final int OUTSIDE = -2;
    /** Im Kerker, aber auf keiner Ebene (im Turm, auf einer Treppe). */
    public static final int BETWEEN = -1;
    private static final Map<UUID, Integer> LAST = new HashMap<>();

    private DeepDungeonWatch() {}

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 20 != 11 || player.isSpectator()) {
            return;
        }
        check(player);
    }

    @SubscribeEvent
    static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        LAST.remove(event.getEntity().getUUID());
    }

    /** Prüft, ob der Spieler eine neue Ebene betreten hat; gibt die Ebene zurück (oder {@link #OUTSIDE}, {@link #BETWEEN}). */
    public static int check(ServerPlayer player) {
        int now = level(player);
        if (now == BETWEEN) {
            return now;
        }
        Integer last = LAST.get(player.getUUID());
        if (now == OUTSIDE) {
            LAST.remove(player.getUUID());
            return now;
        }
        if (last != null && last == now) {
            return now;
        }
        LAST.put(player.getUUID(), now);
        announce(player, now);
        return now;
    }

    /** Der Name der Ebene groß im Bild, darunter wie tief; auf der tiefsten der Fortschritt. */
    public static void announce(ServerPlayer player, int level) {
        Component title = Component.translatable("dungeon.kingdomsatwar.deep_dungeon.level." + level).withStyle(ChatFormatting.GOLD);
        Component subtitle = Component.translatable("dungeon.kingdomsatwar.deep_dungeon.depth." + level).withStyle(ChatFormatting.GRAY);
        player.connection.send(new ClientboundSetTitlesAnimationPacket(10, 50, 20));
        player.connection.send(new ClientboundSetSubtitleTextPacket(subtitle));
        player.connection.send(new ClientboundSetTitleTextPacket(title));
        if (level == DeepDungeon.FLOOR.length - 1) {
            Achievements.grant(player, "adventure/deep_dungeon_bottom");
        }
    }

    /** Auf welcher Ebene eines Tiefen Kerkers steht der Spieler ({@link #OUTSIDE}: in keinem, {@link #BETWEEN}: dazwischen)? */
    public static int level(ServerPlayer player) {
        if (!(player.level() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) {
            return OUTSIDE;
        }
        StructureStart start = level.structureManager().getStructureWithPieceAt(player.blockPosition(),
                holder -> holder.is(ModStructures.site(SiteKind.DEEP_DUNGEON)));
        if (!start.isValid()) {
            return OUTSIDE;
        }
        for (StructurePiece piece : start.getPieces()) {
            if (piece instanceof SitePiece site && site.kind() == SiteKind.DEEP_DUNGEON) {
                return DeepDungeon.level(player.getBlockY() - site.origin().getY());
            }
        }
        return OUTSIDE;
    }
}
