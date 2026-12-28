package io.github.sirschrolli.kingdomsatwar.quest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.accessory.Accessory;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.economy.Reputation;
import io.github.sirschrolli.kingdomsatwar.entity.villager.GuildHerald;
import io.github.sirschrolli.kingdomsatwar.hero.HeroLevel;
import io.github.sirschrolli.kingdomsatwar.network.ModNetwork;
import io.github.sirschrolli.kingdomsatwar.network.QuestBoardPayload;
import io.github.sirschrolli.kingdomsatwar.registry.AccessoryItems;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

/**
 * Die Aufträge der Abenteurergilde (seit 2.0). Jeder Gildenherold zeigt dem Spieler dieselbe Tafel: drei Angebote am Tag (je nach
 * Heldenstufe aus Stufe 1 bis 3), daneben seine eigenen Aufträge (höchstens {@value #MAX_ACTIVE}). Bringen-Aufträge gibt man mit
 * den Waren im Inventar ab, Jagd-Aufträge zählen jedes erlegte Wesen mit (die Anzeige über der Schnellleiste sagt den Stand) und
 * werden abgegeben, sobald sie erfüllt sind. Belohnung: Bronze, Heldenerfahrung, Ansehen – und ab der zweiten Stufe manchmal ein
 * Zubehörteil.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class Quests {
    public static final int MAX_ACTIVE = 3;
    public static final int OFFERS = 3;
    /**
     * Belohnung je Stufe (Index 1–3): Bronze, Heldenerfahrung, Ansehen, Wahrscheinlichkeit eines Zubehörteils. Seit 2.2.4 an den
     * Rest der Beute angepasst – etwa der Marktwert der Waren und ein wenig mehr, nicht das Vielfache (vorher 36/108/260 Bronze,
     * 150/500/1400 Erfahrung und 15/35 % Zubehör).
     */
    static final int[] COINS = {0, 18, 54, 135};
    static final int[] EXPERIENCE = {0, 100, 320, 850};
    static final int[] REPUTATION = {0, 4, 8, 16};
    static final float[] BONUS_CHANCE = {0.0f, 0.0f, 0.04f, 0.10f};
    /** So nah muss man beim Herold stehen. */
    public static final double REACH = 8.0;

    public static final int ACCEPT = 0;
    public static final int TURN_IN = 1;
    public static final int ABANDON = 2;

    private Quests() {}

    public static QuestLog of(Player player) {
        return player.getData(ModAttachments.QUEST_LOG);
    }

    static void set(Player player, QuestLog log) {
        player.setData(ModAttachments.QUEST_LOG, log);
    }

    /** Der Tag der Welt (neue Angebote, wenn er wechselt). */
    public static long day(ServerLevel level) {
        return level.getServer().overworld().getGameTime() / 24000L;
    }

    /** Ist ein neuer Tag, gibt es neue Angebote. */
    public static QuestLog refresh(ServerPlayer player) {
        QuestLog log = of(player);
        long today = day(player.level());
        if (log.day() == today) {
            return log;
        }
        QuestLog next = log.withOffered(offers(player, log, player.getRandom()), today);
        set(player, next);
        return next;
    }

    /** Welche Stufen die drei Angebote haben: anfangs nur die erste, später die höheren. */
    static int[] tiers(Player player) {
        int level = HeroLevel.of(player).level();
        if (level >= QuestTemplate.TIER_3_LEVEL) {
            return new int[] {2, 3, 3};
        }
        if (level >= QuestTemplate.TIER_2_LEVEL) {
            return new int[] {1, 2, 2};
        }
        return new int[] {1, 1, 1};
    }

    /** Drei Angebote: verschiedene Vorlagen, keine, die der Spieler gerade schon hat. */
    public static List<Quest> offers(Player player, QuestLog log, RandomSource random) {
        Set<String> taken = new HashSet<>();
        for (Quest quest : log.active()) {
            taken.add(quest.template());
        }
        List<Quest> out = new ArrayList<>();
        for (int tier : tiers(player)) {
            List<QuestTemplate> candidates = new ArrayList<>();
            for (QuestTemplate template : QuestTemplate.values()) {
                if (template.tier() == tier && !taken.contains(template.id())) {
                    candidates.add(template);
                }
            }
            if (candidates.isEmpty()) {
                continue;
            }
            QuestTemplate pick = candidates.get(random.nextInt(candidates.size()));
            taken.add(pick.id());
            out.add(roll(pick, random));
        }
        return out;
    }

    /** Würfelt die Menge und die Belohnung (wer mehr bringen muss, bekommt mehr). */
    public static Quest roll(QuestTemplate template, RandomSource random) {
        int amount = template.min() + random.nextInt(template.max() - template.min() + 1);
        float share = template.max() == template.min() ? 0.5f : (amount - template.min()) / (float) (template.max() - template.min());
        float scale = 0.85f + 0.3f * share;
        int tier = template.tier();
        // in ganzen Silbermünzen (so steht die Belohnung mit höchstens zwei Münzsorten da)
        int coins = Math.max(9, Math.round(COINS[tier] * scale * (0.9f + 0.2f * random.nextFloat()) / 9.0f) * 9);
        int experience = Math.round(EXPERIENCE[tier] * scale);
        ItemStack bonus = ItemStack.EMPTY;
        if (random.nextFloat() < BONUS_CHANCE[tier]) {
            // (die Relikte gibt es nur bei den Hütern der Wunder, die Dungeonbeute nur in den Dungeons)
            Accessory[] all = Arrays.stream(Accessory.values()).filter(accessory -> !accessory.special()).toArray(Accessory[]::new);
            bonus = new ItemStack(AccessoryItems.get(all[random.nextInt(all.length)]));
        }
        return new Quest(template.id(), amount, 0, coins, experience, REPUTATION[tier], bonus);
    }

    // =====================================================================================
    // Tafel
    // =====================================================================================

    /** Öffnet die Auftragstafel (oder frischt sie auf). */
    public static void open(ServerPlayer player, GuildHerald herald) {
        QuestLog log = refresh(player);
        long ticksLeft = 24000L - player.level().getServer().overworld().getGameTime() % 24000L;
        ModNetwork.send(player, new QuestBoardPayload(herald.getId(), herald.title(), herald.texture().toString(), log.offered(), log.active(),
                log.done(), ticksLeft * 50L, chains(player)));
    }

    /** Was das Fenster über die Questreihen wissen muss (seit 3.1.0). */
    static ChainLog.View chains(ServerPlayer player) {
        ChainLog chains = QuestChains.of(player);
        QuestChain chain = chains.chain();
        int have = 0;
        net.minecraft.network.chat.Component foe = net.minecraft.network.chat.Component.empty();
        if (chain != null) {
            have = QuestChains.count(player, chain.chapter(chains.chapter()));
            foe = QuestChains.foe(player.level().getServer().overworld(), chain, chains);
        }
        return new ChainLog.View(chains, HeroLevel.of(player).level(), have, foe);
    }

    /** Ein Knopf der Tafel: annehmen, abgeben oder aufgeben. Danach geht die Tafel aufgefrischt zurück. */
    public static void act(ServerPlayer player, GuildHerald herald, int action, int index) {
        if (!herald.isAlive() || player.distanceToSqr(herald) > REACH * REACH) {
            return;
        }
        refresh(player);
        boolean done = switch (action) {
            case ACCEPT -> accept(player, index);
            case TURN_IN -> turnIn(player, index);
            case ABANDON -> abandon(player, index);
            // die Questreihen (seit 3.1.0; der Index ist die Reihe)
            case QuestChains.START -> index >= 0 && index < QuestChain.values().length && QuestChains.start(player, QuestChain.values()[index]);
            case QuestChains.TURN_IN -> QuestChains.turnIn(player);
            case QuestChains.ABANDON -> QuestChains.abandon(player);
            default -> false;
        };
        if (!done) {
            player.level().playSound(null, herald.getX(), herald.getY(), herald.getZ(),
                    io.github.sirschrolli.kingdomsatwar.registry.ModSounds.humanNo(herald.isFeminine()), SoundSource.NEUTRAL, 0.6f, herald.getVoicePitch());
        }
        open(player, herald);
    }

    /** Ein Angebot annehmen (solange weniger als drei Aufträge offen sind). */
    public static boolean accept(ServerPlayer player, int index) {
        QuestLog log = of(player);
        if (index < 0 || index >= log.offered().size() || log.active().size() >= MAX_ACTIVE) {
            return false;
        }
        Quest quest = log.offered().get(index);
        set(player, log.accept(index));
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1.0f, 1.1f);
        io.github.sirschrolli.kingdomsatwar.group.SharedQuests.accepted(player, quest);   // seit 1.0 Beta 17: die Gruppe kann mitmachen
        return true;
    }

    /** Hat dieser Spieler noch Platz für den Auftrag eines Freundes (seit 1.0 Beta 17) – und denselben nicht schon? */
    public static boolean canTake(Player player, Quest quest) {
        QuestLog log = of(player);
        return quest.kind() != null && log.active().size() < MAX_ACTIVE
                && log.active().stream().noneMatch(own -> own.template().equals(quest.template()));
    }

    /** Beim Auftrag eines Freundes mitmachen: derselbe Auftrag, von vorn gezählt. */
    public static boolean take(ServerPlayer player, Quest quest) {
        if (!canTake(player, quest)) {
            return false;
        }
        QuestLog log = of(player);
        List<Quest> active = new ArrayList<>(log.active());
        active.add(quest.withProgress(0));
        set(player, log.withActive(active));
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1.0f, 1.1f);
        return true;
    }

    /** Einen Auftrag aufgeben (ohne Strafe; das Angebot ist weg). */
    public static boolean abandon(ServerPlayer player, int index) {
        QuestLog log = of(player);
        if (index < 0 || index >= log.active().size()) {
            return false;
        }
        set(player, log.remove(index, false));
        return true;
    }

    /**
     * Einen Auftrag abgeben: bei der Jagd, wenn genug erlegt sind; beim Bringen, wenn die Waren im Inventar liegen (sie werden
     * genommen). Dann die Belohnung.
     */
    public static boolean turnIn(ServerPlayer player, int index) {
        QuestLog log = of(player);
        if (index < 0 || index >= log.active().size()) {
            return false;
        }
        Quest quest = log.active().get(index);
        QuestTemplate template = quest.kind();
        if (template == null) {
            set(player, log.remove(index, false));
            return false;
        }
        if (template.kind() == QuestTemplate.Kind.HUNT) {
            if (!quest.hunted()) {
                return false;
            }
        } else {
            if (count(player, template) < quest.amount()) {
                return false;
            }
            take(player, template, quest.amount());
        }
        set(player, log.remove(index, true));
        reward(player, quest, template);
        io.github.sirschrolli.kingdomsatwar.advancement.Achievements.grant(player, "kingdoms/quest");
        if (of(player).done() >= 10) {
            io.github.sirschrolli.kingdomsatwar.advancement.Achievements.grant(player, "kingdoms/quests_10");
        }
        return true;
    }

    /** Wie viel der Spieler für einen Bring-Auftrag bei sich hat. */
    public static int count(Player player, QuestTemplate template) {
        Inventory inventory = player.getInventory();
        int n = 0;
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (template.accepts(stack)) {
                n += stack.getCount();
            }
        }
        return n;
    }

    private static void take(Player player, QuestTemplate template, int amount) {
        Inventory inventory = player.getInventory();
        int rest = amount;
        for (int i = 0; i < inventory.getContainerSize() && rest > 0; i++) {
            ItemStack stack = inventory.getItem(i);
            if (template.accepts(stack)) {
                int n = Math.min(rest, stack.getCount());
                stack.shrink(n);
                rest -= n;
            }
        }
        inventory.setChanged();
    }

    private static void reward(ServerPlayer player, Quest quest, QuestTemplate template) {
        Coins.give(player, quest.coins());
        HeroLevel.award(player, quest.experience());
        Reputation.add(player, quest.reputation());
        if (!quest.bonus().isEmpty()) {
            player.getInventory().placeItemBackInInventory(quest.bonus().copy(), Prediction.SERVER_ONLY);
        }
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.7f, 1.3f);
        player.sendSystemMessage(Component.translatable("quest.kingdomsatwar.completed", Component.translatable(template.titleKey()))
                .withStyle(ChatFormatting.GOLD));
    }

    // =====================================================================================
    // Jagd
    // =====================================================================================

    @SubscribeEvent
    static void onDeath(LivingDeathEvent event) {
        // seit 1.1.2 für jeden, der selbst mitgekämpft hat, auch wenn eine Wache den letzten Schlag setzt
        for (ServerPlayer player : io.github.sirschrolli.kingdomsatwar.hero.KillCredit.victors(event)) {
            hunted(player, event.getEntity());
        }
    }

    /** Ein Wesen ist erlegt: Jagd-Aufträge, zu denen es passt, zählen eins weiter. */
    public static void hunted(ServerPlayer player, LivingEntity victim) {
        QuestLog log = of(player);
        if (log.active().isEmpty()) {
            return;
        }
        List<Quest> active = new ArrayList<>(log.active());
        boolean changed = false;
        for (int i = 0; i < active.size(); i++) {
            Quest quest = active.get(i);
            QuestTemplate template = quest.kind();
            if (template == null || template.target() == null || quest.hunted() || !template.target().matches(victim)) {
                continue;
            }
            Quest next = quest.withProgress(quest.progress() + 1);
            active.set(i, next);
            changed = true;
            Component title = Component.translatable(template.titleKey());
            if (next.hunted()) {
                player.sendOverlayMessage(Component.translatable("quest.kingdomsatwar.hunted", title).withStyle(ChatFormatting.GOLD));
                player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.PLAYERS,
                        0.8f, 1.4f);
            } else {
                player.sendOverlayMessage(Component.translatable("quest.kingdomsatwar.progress", title, next.progress(), next.amount())
                        .withStyle(ChatFormatting.YELLOW));
            }
        }
        if (changed) {
            set(player, log.withActive(active));
        }
    }
}
