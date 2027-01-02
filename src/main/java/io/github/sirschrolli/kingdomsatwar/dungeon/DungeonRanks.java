package io.github.sirschrolli.kingdomsatwar.dungeon;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Dungeonränge (seit 3.3.2): Wer dabei ist, wenn ein Wächter fällt, bekommt zwei Punkte, wenn der Endgegner fällt, sechs (und je Stufe,
 * die Manuel dem Dungeon gab, zwei mehr) – auch, wer gerade zusieht. Mit den Punkten steigt der Rang, und jeder Rang hat einen Titel:
 * in der Spielerliste hinter dem Namen, im Dungeon auch über dem Kopf und im Chat. Ein neuer Rang erscheint groß auf dem Bildschirm, und
 * alle erfahren davon.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class DungeonRanks {
    /** Punkte für einen Wächter, für den Endgegner, für jede Stufe des Dungeon Masters dazu. */
    public static final int GUARDIAN = 2;
    public static final int BOSS = 6;
    public static final int MASTERY = 2;

    /** Die Ränge: ab wie vielen Punkten, ihr Name (Schlüssel) und ihre Farbe. */
    public enum Rank {
        NOVICE(0, "novice", ChatFormatting.GRAY),
        CRYPT_WALKER(4, "crypt_walker", ChatFormatting.GRAY),
        DEEP_DELVER(12, "deep_delver", ChatFormatting.GREEN),
        WARDEN_SLAYER(25, "warden_slayer", ChatFormatting.AQUA),
        DUNGEON_LORD(45, "dungeon_lord", ChatFormatting.GOLD),
        LORD_OF_THE_DEPTHS(75, "lord_of_the_depths", ChatFormatting.LIGHT_PURPLE),
        LEGEND(120, "legend", ChatFormatting.RED);

        public final int points;
        public final String id;
        public final ChatFormatting color;

        Rank(int points, String id, ChatFormatting color) {
            this.points = points;
            this.id = id;
            this.color = color;
        }

        /** Der Titel, farbig. */
        public MutableComponent title() {
            String key = switch (this) {
                case NOVICE -> "dungeon_rank.kingdomsatwar.novice";
                case CRYPT_WALKER -> "dungeon_rank.kingdomsatwar.crypt_walker";
                case DEEP_DELVER -> "dungeon_rank.kingdomsatwar.deep_delver";
                case WARDEN_SLAYER -> "dungeon_rank.kingdomsatwar.warden_slayer";
                case DUNGEON_LORD -> "dungeon_rank.kingdomsatwar.dungeon_lord";
                case LORD_OF_THE_DEPTHS -> "dungeon_rank.kingdomsatwar.lord_of_the_depths";
                case LEGEND -> "dungeon_rank.kingdomsatwar.legend";
            };
            return Component.translatable(key).withStyle(this.color);
        }

        /** Der Rang für so viele Punkte. */
        public static Rank of(int points) {
            Rank rank = NOVICE;
            for (Rank r : values()) {
                if (points >= r.points) {
                    rank = r;
                }
            }
            return rank;
        }
    }

    private DungeonRanks() {}

    public static int points(Player player) {
        return player.getData(ModAttachments.DUNGEON_RANK);
    }

    public static Rank rank(Player player) {
        return Rank.of(points(player));
    }

    /** Wer zu diesem Dungeon gehört: wer darin ist (nicht im Kreativmodus) und wer darin gefallen ist und zusieht. */
    static List<ServerPlayer> party(ServerLevel realm, DungeonWorlds.Dungeon dungeon) {
        List<ServerPlayer> party = new ArrayList<>();
        for (ServerPlayer player : realm.players()) {
            if (DungeonRealm.index(player.getX()) != dungeon.index() || player.isCreative()) {
                continue;
            }
            if (player.isSpectator() ? DungeonWatch.watching(player) : player.isAlive()) {
                party.add(player);
            }
        }
        return party;
    }

    /** Ein Wächter (oder mit {@code boss} der Endgegner) dieses Dungeons ist gefallen: Punkte für alle, die dazugehören. */
    public static void fallen(ServerLevel realm, DungeonWorlds.Dungeon dungeon, boolean boss) {
        int points = boss ? BOSS + MASTERY * dungeon.mastery() : GUARDIAN;
        for (ServerPlayer player : party(realm, dungeon)) {
            add(player, points);
        }
    }

    /** Punkte dazu – und ist ein neuer Rang erreicht, erfährt er es groß, und alle anderen im Chat. */
    public static void add(ServerPlayer player, int points) {
        Rank before = rank(player);
        player.setData(ModAttachments.DUNGEON_RANK, points(player) + points);
        Rank after = rank(player);
        player.sendSystemMessage(Component.translatable("message.kingdomsatwar.dungeon_rank.points", points, points(player))
                .withStyle(ChatFormatting.DARK_GRAY));
        if (after != before) {
            player.connection.send(new ClientboundSetTitlesAnimationPacket(10, 70, 25));
            player.connection.send(new ClientboundSetTitleTextPacket(Component.translatable("title.kingdomsatwar.dungeon_rank")
                    .withStyle(ChatFormatting.GOLD)));
            player.connection.send(new ClientboundSetSubtitleTextPacket(after.title()));
            player.level().playSound(null, player.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 0.8f, 1.0f);
            Component news = Component.translatable("message.kingdomsatwar.dungeon_rank.up", player.getName(), after.title())
                    .withStyle(ChatFormatting.YELLOW);
            for (ServerPlayer other : player.level().getServer().getPlayerList().getPlayers()) {
                other.sendSystemMessage(news);
            }
            player.refreshDisplayName();
            player.refreshTabListName();
        }
    }

    /** Der Name mit dem Titel dahinter (grau eingeklammert, der Titel in seiner Farbe). */
    static Component titled(Component name, Rank rank) {
        return Component.empty().append(name).append(Component.literal(" [").withStyle(ChatFormatting.DARK_GRAY)).append(rank.title())
                .append(Component.literal("]").withStyle(ChatFormatting.DARK_GRAY));
    }

    /** Im Dungeon steht der Titel auch über dem Kopf und im Chat. */
    @SubscribeEvent(priority = EventPriority.LOW)
    static void onNameFormat(PlayerEvent.NameFormat event) {
        Player player = event.getEntity();
        Rank rank = rank(player);
        if (rank != Rank.NOVICE && DungeonWorlds.isRealm(player.level())) {
            event.setDisplayname(titled(event.getDisplayname(), rank));
        }
    }

    /** In der Spielerliste immer. */
    @SubscribeEvent(priority = EventPriority.LOW)
    static void onTabListNameFormat(PlayerEvent.TabListNameFormat event) {
        Player player = event.getEntity();
        Rank rank = rank(player);
        if (rank != Rank.NOVICE) {
            Component name = event.getDisplayName() != null ? event.getDisplayName() : player.getName();
            event.setDisplayName(titled(name, rank));
        }
    }

    /** Den Namen ab und zu neu bilden – der Rang eines anderen kommt erst nach ihm an, und im Dungeon kommt der Titel dazu. */
    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (player.tickCount % 40 == 21 && rank(player) != Rank.NOVICE) {
            player.refreshDisplayName();
        }
    }
}
