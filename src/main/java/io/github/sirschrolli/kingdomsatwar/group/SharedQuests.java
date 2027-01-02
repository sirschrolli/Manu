package io.github.sirschrolli.kingdomsatwar.group;

import io.github.sirschrolli.kingdomsatwar.quest.Quest;
import io.github.sirschrolli.kingdomsatwar.quest.QuestChains;
import io.github.sirschrolli.kingdomsatwar.quest.QuestTemplate;
import io.github.sirschrolli.kingdomsatwar.quest.Quests;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/**
 * Gemeinsame Aufträge (seit 1.0 Beta 17): Nimmt ein Mitglied einer Gruppe bei der Gilde einen Auftrag an, können die anderen im Chat mit
 * einem Klick mitmachen – sie bekommen denselben Auftrag mit derselben Belohnung, ohne selbst zum Herold zu laufen. Und bei Jagden zählt,
 * was ein Freund in der Nähe erlegt, für alle, die eine passende Jagd haben (auch bei den Auftragsreihen).
 */
public final class SharedQuests {
    /** So lange (Ticks) kann man noch einsteigen: fünf Minuten. */
    private static final int OFFER_TICKS = 6000;

    private record Offer(UUID from, Quest quest, int until) {}

    private static final Map<String, Offer> OFFERS = new HashMap<>();
    private static int counter;

    private SharedQuests() {}

    static void forget() {
        OFFERS.clear();
    }

    /** Der Spieler hat einen Auftrag angenommen: Seine Gruppe erfährt davon und kann mitmachen. */
    public static void accepted(ServerPlayer player, Quest quest) {
        QuestTemplate template = quest.kind();
        List<ServerPlayer> mates = Groups.mates(player);
        if (template == null || mates.isEmpty()) {
            return;
        }
        int now = player.level().getServer().getTickCount();
        OFFERS.values().removeIf(offer -> offer.until() <= now);
        String token = "a" + ++counter;
        OFFERS.put(token, new Offer(player.getUUID(), quest.withProgress(0), now + OFFER_TICKS));
        Component title = Component.translatable(template.titleKey());
        for (ServerPlayer mate : mates) {
            if (!Quests.canTake(mate, quest)) {
                continue;
            }
            MutableComponent join = Component.translatable("group.kingdomsatwar.quest.join").withStyle(style -> style.withColor(ChatFormatting.GREEN)
                    .withBold(true).withClickEvent(new ClickEvent.RunCommand("/kaw gruppe mitmachen " + player.getUUID() + " " + token))
                    .withHoverEvent(new HoverEvent.ShowText(Component.translatable("group.kingdomsatwar.quest.join.hint"))));
            mate.sendSystemMessage(Component.translatable("group.kingdomsatwar.quest.accepted", player.getName(), title)
                    .withStyle(ChatFormatting.YELLOW).append(" ").append(join));
        }
    }

    /** Der Klick auf „Mitmachen“. */
    static Groups.Result join(ServerPlayer player, UUID from, String token) {
        Offer offer = OFFERS.get(token);
        if (offer == null || !offer.from().equals(from) || offer.until() <= player.level().getServer().getTickCount()
                || !Groups.together(player.getUUID(), from)) {
            return Groups.Result.no("quest_gone");
        }
        if (!Quests.take(player, offer.quest())) {
            return Groups.Result.no("quest_full", Quests.MAX_ACTIVE);
        }
        // seit 1.0 Beta 17: „Geteilte Arbeit“ für beide
        io.github.sirschrolli.kingdomsatwar.advancement.Collector.give(player, "settlement/group_quest");
        ServerPlayer host = player.level().getServer().getPlayerList().getPlayer(from);
        if (host != null) {
            io.github.sirschrolli.kingdomsatwar.advancement.Collector.give(host, "settlement/group_quest");
        }
        QuestTemplate template = offer.quest().kind();
        return Groups.Result.ok("quest.joined", template == null ? Component.empty() : Component.translatable(template.titleKey()));
    }

    /** Ein Freund in der Nähe hat das Wesen erlegt: Die eigenen Jagden zählen es mit. */
    static void hunted(ServerPlayer player, LivingEntity victim) {
        Quests.hunted(player, victim);
        QuestChains.hunted(player, victim);
    }
}
