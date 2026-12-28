package io.github.sirschrolli.kingdomsatwar.quest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.accessory.Accessory;
import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.bounty.BanditNames;
import io.github.sirschrolli.kingdomsatwar.bounty.Bounties;
import io.github.sirschrolli.kingdomsatwar.bounty.Gang;
import io.github.sirschrolli.kingdomsatwar.bounty.Gangs;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.economy.Reputation;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.BanditEntity;
import io.github.sirschrolli.kingdomsatwar.hero.HeroLevel;
import io.github.sirschrolli.kingdomsatwar.quest.QuestChain.Chapter;
import io.github.sirschrolli.kingdomsatwar.quest.QuestChain.Kind;
import io.github.sirschrolli.kingdomsatwar.registry.AccessoryItems;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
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
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.jspecify.annotations.Nullable;

/**
 * Die Questreihen auf dem Server (seit 3.1.0, siehe {@link QuestChain}). Man beginnt eine Reihe am Gildenherold (eine zur Zeit), und
 * jedes Kapitel erzählt im Chat, worum es geht und wohin. Draußen erfüllt sich ein Kapitel von selbst – man erreicht die Spur
 * ({@link AmbushSite}, entsteht erst, wenn jemand in die Nähe kommt), der Hauptmann der Bande fällt (wer auch immer ihn besiegt), die
 * Jagd ist voll, der Gegner liegt (wer in der Nähe ist, dem zählt es) –, Bringen und Berichten gibt man beim Herold ab. Dann gleich
 * das nächste Kapitel; am Ende der Lohn der Reihe.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class QuestChains {
    /** Knöpfe der Tafel (der Index ist die Reihe). */
    public static final int START = 10;
    public static final int TURN_IN = 11;
    public static final int ABANDON = 12;

    /** So weit liegt die Spur der Karawane vom Herold. */
    static final int TRAIL_MIN = 300;
    static final int TRAIL_MAX = 500;
    /** So weit liegt das Lager der Bande von der Spur. */
    static final int GANG_MIN = 150;
    static final int GANG_MAX = 300;
    /** So nah muss man an die Spur heran (waagrecht). */
    public static final int FOUND = 10;
    /** So nah müssen die Spieler sein, wenn der Gegner einer Reihe fällt (dann zählt es ihnen). */
    static final double SLAY_REACH = 48.0;
    /** So nah muss jemand kommen, damit eine Spur entsteht. */
    static final int APPROACH = 96;
    /** Wie weit der Herold nach dem Bauwerk eines Gegners sucht (in Rasterschritten des Bauwerks). */
    static final int LAIR_SEARCH = 24;
    /** So beginnt der Schlüssel der Banden aus Questreihen (dahinter der Spieler und die Reihe). */
    public static final String GANG_KEY = "chain:";

    /** Wie es um eine Reihe steht. */
    public enum State {
        /** Die Heldenstufe reicht noch nicht. */
        LOCKED,
        /** Sie kann beginnen. */
        OPEN,
        /** Er verfolgt sie. */
        ACTIVE,
        /** Er verfolgt eine andere. */
        BUSY,
        /** Abgeschlossen. */
        DONE
    }

    private QuestChains() {}

    public static ChainLog of(Player player) {
        return player.getData(ModAttachments.QUEST_CHAINS);
    }

    static void set(Player player, ChainLog log) {
        player.setData(ModAttachments.QUEST_CHAINS, log);
    }

    public static State state(ChainLog log, int heroLevel, QuestChain chain) {
        if (log.finished(chain)) {
            return State.DONE;
        }
        if (chain.id().equals(log.active())) {
            return State.ACTIVE;
        }
        if (heroLevel < chain.level()) {
            return State.LOCKED;
        }
        return log.active().isEmpty() ? State.OPEN : State.BUSY;
    }

    // =====================================================================================
    // Am Herold
    // =====================================================================================

    /** Eine Reihe beginnen (wenn sie offen ist). */
    public static boolean start(ServerPlayer player, QuestChain chain) {
        if (state(of(player), HeroLevel.of(player).level(), chain) != State.OPEN) {
            return false;
        }
        set(player, of(player).begin(chain));
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1.0f, 0.9f);
        begin(player, chain, 0, player.blockPosition());
        return true;
    }

    /**
     * Das Kapitel am Herold abgeben: beim Bringen die Waren (sie werden genommen), beim Berichten einfach so. {@code false}, wenn es
     * hier nichts abzugeben gibt oder die Waren fehlen.
     */
    public static boolean turnIn(ServerPlayer player) {
        ChainLog log = of(player);
        QuestChain chain = log.chain();
        if (chain == null) {
            return false;
        }
        Chapter chapter = chain.chapter(log.chapter());
        if (!chapter.atHerald()) {
            return false;
        }
        if (chapter.kind() == Kind.BRING) {
            if (count(player, chapter) < chapter.amount()) {
                return false;
            }
            take(player, chapter, chapter.amount());
        }
        complete(player);
        return true;
    }

    /** Die Reihe aufgeben (ohne Strafe; man kann sie neu beginnen). Eine Bande, die noch auf ihn wartete, zieht ab. */
    public static boolean abandon(ServerPlayer player) {
        ChainLog log = of(player);
        if (log.chain() == null) {
            return false;
        }
        closeGang(player.level().getServer().overworld(), log.gang());
        set(player, log.end(false));
        return true;
    }

    /** Wie viele der verlangten Waren er bei sich hat. */
    public static int count(Player player, Chapter chapter) {
        if (chapter.item() == null) {
            return 0;
        }
        Inventory inventory = player.getInventory();
        int n = 0;
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (stack.is(chapter.item().get().asItem())) {
                n += stack.getCount();
            }
        }
        return n;
    }

    private static void take(Player player, Chapter chapter, int amount) {
        Inventory inventory = player.getInventory();
        int rest = amount;
        for (int i = 0; i < inventory.getContainerSize() && rest > 0; i++) {
            ItemStack stack = inventory.getItem(i);
            if (chapter.item() != null && stack.is(chapter.item().get().asItem())) {
                int n = Math.min(rest, stack.getCount());
                stack.shrink(n);
                rest -= n;
            }
        }
        inventory.setChanged();
    }

    // =====================================================================================
    // Die Kapitel
    // =====================================================================================

    /**
     * Ein Kapitel beginnt: das Ziel bestimmen (die Spur, das Lager der Bande, das Bauwerk des Gegners – von {@code from} aus, dem Herold
     * oder dem Ziel des vorigen Kapitels) und erzählen.
     */
    static void begin(ServerPlayer player, QuestChain chain, int index, BlockPos from) {
        ServerLevel overworld = player.level().getServer().overworld();
        Chapter chapter = chain.chapter(index);
        RandomSource random = player.getRandom();
        BlockPos target = null;
        int gang = 0;
        switch (chapter.kind()) {
            case SITE -> {
                target = place(overworld, from, random, TRAIL_MIN, TRAIL_MAX);
                QuestSites sites = QuestSites.of(overworld);
                sites.add(new QuestSites.Site(target, random.nextLong()));
                sites.save(overworld);
            }
            case GANG -> {
                BlockPos camp = place(overworld, from, random, GANG_MIN, GANG_MAX);
                Gangs gangs = Gangs.of(overworld.getServer());
                String key = GANG_KEY + player.getStringUUID() + ":" + chain.id();
                Gang made = new Gang(gangs.nextId(), BanditNames.first(random), BanditNames.epithet(random), random.nextInt(BanditEntity.VARIANTS),
                        camp, 0, 0, Bounties.day(overworld), Gang.WAITING, Optional.empty(), Optional.of(key), Optional.empty());
                gangs.put(made);
                gangs.save(overworld.getServer());
                target = camp;
                gang = made.id();
            }
            case SLAY -> target = lair(overworld, chapter, from);
            default -> {
            }
        }
        set(player, of(player).withTarget(target, gang));
        tell(player, chain, index);
    }

    /** Ein Platz für Spur oder Lager, {@code min} bis {@code max} Blöcke von {@code from} (auf Land; sonst geradeaus nach Osten). */
    private static BlockPos place(ServerLevel level, BlockPos from, RandomSource random, int min, int max) {
        BlockPos place = Bounties.findCamp(level, from, random, min, max, List.of(), List.of());
        if (place != null) {
            return place;
        }
        int x = from.getX() + (min + max) / 2;
        BlockPos land = Bounties.landAt(level, x, from.getZ());
        return land != null ? land : new BlockPos(x, from.getY(), from.getZ());
    }

    /** Das nächste Bauwerk, in dem der Gegner des Kapitels haust (oder null, wenn der Herold keins kennt). */
    private static @Nullable BlockPos lair(ServerLevel level, Chapter chapter, BlockPos from) {
        var key = chapter.lair();
        if (key == null) {
            return null;
        }
        var structure = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).get(key);
        if (structure.isEmpty()) {
            return null;
        }
        var found = level.getChunkSource().getGenerator().findNearestMapStructure(level, HolderSet.direct(structure.get()), from, LAIR_SEARCH, false);
        return found == null ? null : found.getFirst();
    }

    /** Erzählt ein Kapitel im Chat: Reihe und Kapitel, die Geschichte, das Ziel (und wohin). */
    static void tell(ServerPlayer player, QuestChain chain, int index) {
        ChainLog log = of(player);
        Component header = Component.translatable("quest.kingdomsatwar.chain.chapter_header", Component.translatable(chain.key() + ".title"),
                index + 1, Component.translatable(chain.chapterKey(index) + ".title")).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);
        player.sendSystemMessage(header);
        player.sendSystemMessage(Component.translatable(chain.chapterKey(index) + ".text", foe(player.level().getServer().overworld(), chain, log))
                .withStyle(ChatFormatting.GRAY));
        MutableComponent goal = Component.translatable("quest.kingdomsatwar.chain.goal_line", goal(chain, index, foe(player.level().getServer().overworld(),
                chain, log)));
        log.target().ifPresent(target -> goal.append(" ").append(Component.translatable("quest.kingdomsatwar.chain.where",
                Bounties.direction(player.blockPosition(), target))));
        player.sendSystemMessage(goal.withStyle(ChatFormatting.YELLOW));
    }

    /** Was ein Kapitel verlangt, in einer Zeile (für Chat und Fenster). */
    public static MutableComponent goal(QuestChain chain, int index, Component foe) {
        Chapter chapter = chain.chapter(index);
        return switch (chapter.kind()) {
            case SITE, SLAY -> Component.translatable(chain.chapterKey(index) + ".goal");
            case GANG -> Component.translatable("quest.kingdomsatwar.chain.goal.gang", foe);
            case BRING -> Component.translatable("quest.kingdomsatwar.chain.goal.bring", chapter.amount(),
                    chapter.item() == null ? Component.empty() : new ItemStack(chapter.item().get()).getHoverName());
            case HUNT -> Component.translatable("quest.kingdomsatwar.chain.goal.hunt", chapter.amount(),
                    chapter.target() == null ? Component.empty() : Component.translatable(chapter.target().translationKey()));
            case REPORT -> Component.translatable("quest.kingdomsatwar.chain.goal.report");
        };
    }

    /** Der Gegner des Kapitels: der Hauptmann der Bande oder die Art des Gegners (leer, wenn es keinen gibt). */
    public static Component foe(ServerLevel overworld, QuestChain chain, ChainLog log) {
        Chapter chapter = chain.chapter(log.chapter());
        if (chapter.kind() == Kind.GANG && log.gang() > 0) {
            Gang gang = Gangs.of(overworld.getServer()).get(log.gang());
            return gang == null ? Component.empty() : gang.name();
        }
        if (chapter.kind() == Kind.SLAY && chapter.foe() != null) {
            return chapter.foe().get().getDescription();
        }
        return Component.empty();
    }

    /** Das Kapitel ist erfüllt: sein Lohn, dann das nächste – oder, war es das letzte, der Lohn der Reihe. */
    static void complete(ServerPlayer player) {
        ChainLog log = of(player);
        QuestChain chain = log.chain();
        if (chain == null) {
            return;
        }
        int index = log.chapter();
        Chapter chapter = chain.chapter(index);
        if (chapter.coins() > 0) {
            Coins.give(player, chapter.coins());
        }
        if (chapter.experience() > 0) {
            HeroLevel.award(player, chapter.experience());
        }
        player.sendSystemMessage(Component.translatable("quest.kingdomsatwar.chain.chapter_done", Component.translatable(chain.chapterKey(index) + ".title"))
                .withStyle(ChatFormatting.GREEN));
        player.sendSystemMessage(Component.translatable(chain.chapterKey(index) + ".done").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        closeGang(player.level().getServer().overworld(), log.gang());
        if (index >= chain.chapters().size() - 1) {
            finish(player, chain, log);
            return;
        }
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.PLAYERS, 0.8f, 1.2f);
        BlockPos from = log.target().orElse(player.blockPosition());
        set(player, log.next());
        begin(player, chain, index + 1, from);
    }

    /** Die Reihe ist geschafft: ihr Lohn (bei den Meistern dazu ein Schmuckstück), ein Fortschritt. */
    private static void finish(ServerPlayer player, QuestChain chain, ChainLog log) {
        Coins.give(player, chain.coins());
        HeroLevel.award(player, chain.experience());
        Reputation.add(player, chain.reputation());
        ItemStack bonus = ItemStack.EMPTY;
        if (chain.bonus()) {
            Accessory[] all = Arrays.stream(Accessory.values()).filter(accessory -> !accessory.special()).toArray(Accessory[]::new);
            bonus = new ItemStack(AccessoryItems.get(all[player.getRandom().nextInt(all.length)]));
            player.getInventory().placeItemBackInInventory(bonus.copy(), Prediction.SERVER_ONLY);
        }
        ChainLog done = log.end(true);
        set(player, done);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 0.7f, 1.0f);
        player.sendSystemMessage(Component.translatable("quest.kingdomsatwar.chain.finished", Component.translatable(chain.key() + ".title"),
                Coins.format(chain.coins()), chain.experience(), chain.reputation()).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        if (!bonus.isEmpty()) {
            player.sendSystemMessage(Component.translatable("quest.kingdomsatwar.chain.bonus", bonus.getHoverName()).withStyle(ChatFormatting.LIGHT_PURPLE));
        }
        Achievements.grant(player, "kingdoms/quest_chain");
        if (Arrays.stream(QuestChain.values()).allMatch(done::finished)) {
            Achievements.grant(player, "kingdoms/quest_chains");
        }
    }

    /** Eine Bande einer Reihe ist erledigt (gestellt oder die Reihe aufgegeben): Sie zählt nicht mehr. */
    private static void closeGang(ServerLevel overworld, int id) {
        if (id <= 0) {
            return;
        }
        Gangs gangs = Gangs.of(overworld.getServer());
        Gang gang = gangs.get(id);
        if (gang != null && gang.state() != Gang.CLOSED) {
            gangs.put(gang.withState(Gang.CLOSED));
            gangs.save(overworld.getServer());
        }
    }

    /** Gehört die Bande zu einer Questreihe (dann trägt ihr Hauptmann das Diebesgut statt eines Siegelrings)? */
    public static boolean questGang(Gang gang) {
        return gang.offer().filter(key -> key.startsWith(GANG_KEY)).isPresent();
    }

    // =====================================================================================
    // Draußen
    // =====================================================================================

    /** Jede Sekunde: Ist die Spur erreicht, ist der Hauptmann der Bande gefallen? */
    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 20 != 7 || player.isSpectator()) {
            return;
        }
        check(player);
    }

    /** Erfüllt sich das Kapitel gerade draußen (die Spur, die Bande)? */
    public static void check(ServerPlayer player) {
        ChainLog log = of(player);
        QuestChain chain = log.chain();
        if (chain == null) {
            return;
        }
        Chapter chapter = chain.chapter(log.chapter());
        ServerLevel overworld = player.level().getServer().overworld();
        if (chapter.kind() == Kind.SITE && log.target().isPresent() && player.level().dimension() == Level.OVERWORLD) {
            BlockPos target = log.target().get();
            double dx = player.getX() - target.getX();
            double dz = player.getZ() - target.getZ();
            if (dx * dx + dz * dz <= (double) FOUND * FOUND && !QuestSites.of(overworld).waiting(target)) {
                complete(player);
            }
        } else if (chapter.kind() == Kind.GANG && log.gang() > 0) {
            Gang gang = Gangs.of(overworld.getServer()).get(log.gang());
            if (gang == null || gang.state() >= Gang.BROKEN) {
                complete(player);
            }
        }
    }

    /** Ein Wesen fällt: Jagd und Gegner der Reihen. */
    @SubscribeEvent
    static void onDeath(LivingDeathEvent event) {
        LivingEntity victim = event.getEntity();
        if (!(victim.level() instanceof ServerLevel level)) {
            return;
        }
        // seit 1.1.2 für jeden, der selbst mitgekämpft hat, auch wenn eine Wache den letzten Schlag setzt
        for (ServerPlayer hunter : io.github.sirschrolli.kingdomsatwar.hero.KillCredit.victors(event)) {
            hunted(hunter, victim);
        }
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(victim) <= SLAY_REACH * SLAY_REACH) {
                slain(player, victim);
            }
        }
    }

    /** Jagd: zählt eins weiter (die Anzeige über der Leiste sagt den Stand); ist sie voll, ist das Kapitel erfüllt. */
    public static void hunted(ServerPlayer player, LivingEntity victim) {
        ChainLog log = of(player);
        QuestChain chain = log.chain();
        if (chain == null) {
            return;
        }
        Chapter chapter = chain.chapter(log.chapter());
        if (chapter.kind() != Kind.HUNT || chapter.target() == null || !chapter.target().matches(victim)) {
            return;
        }
        int progress = log.progress() + 1;
        if (progress >= chapter.amount()) {
            set(player, log.withProgress(chapter.amount()));
            complete(player);
            return;
        }
        set(player, log.withProgress(progress));
        player.sendOverlayMessage(Component.translatable("quest.kingdomsatwar.progress", Component.translatable(chain.chapterKey(log.chapter()) + ".title"),
                progress, chapter.amount()).withStyle(ChatFormatting.YELLOW));
    }

    /** Der Gegner eines Kapitels ist gefallen (der Spieler war in der Nähe). */
    public static void slain(ServerPlayer player, LivingEntity victim) {
        ChainLog log = of(player);
        QuestChain chain = log.chain();
        if (chain == null) {
            return;
        }
        Chapter chapter = chain.chapter(log.chapter());
        if (chapter.kind() == Kind.SLAY && chapter.foe() != null && victim.getType() == chapter.foe().get()) {
            complete(player);
        }
    }

    /** Die Spuren entstehen, wenn jemand in die Nähe kommt und die Welt dort läuft. */
    @SubscribeEvent
    static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD || level.getGameTime() % 40L != 23L) {
            return;
        }
        QuestSites sites = QuestSites.of(level);
        boolean changed = false;
        for (QuestSites.Site site : sites.pending()) {
            BlockPos pos = site.pos();
            if (near(level, pos) && level.isPositionEntityTicking(pos)
                    && level.hasChunksAt(pos.getX() - 24, pos.getZ() - 24, pos.getX() + 24, pos.getZ() + 24)) {
                AmbushSite.build(level, pos, site.seed());
                sites.remove(site);
                changed = true;
            }
        }
        if (changed) {
            sites.save(level);
        }
    }

    /** Ist ein Spieler (kein Zuschauer) näher als {@link #APPROACH} Blöcke (waagrecht)? */
    private static boolean near(ServerLevel level, BlockPos pos) {
        for (ServerPlayer player : level.players()) {
            double dx = player.getX() - pos.getX();
            double dz = player.getZ() - pos.getZ();
            if (!player.isSpectator() && dx * dx + dz * dz < (double) APPROACH * APPROACH) {
                return true;
            }
        }
        return false;
    }

    /** Der Spieler zu einer Bande einer Reihe (wenn er da ist). */
    public static @Nullable ServerPlayer owner(ServerLevel level, Gang gang) {
        String key = gang.offer().orElse("");
        if (!key.startsWith(GANG_KEY)) {
            return null;
        }
        String rest = key.substring(GANG_KEY.length());
        int colon = rest.indexOf(':');
        try {
            UUID id = UUID.fromString(colon < 0 ? rest : rest.substring(0, colon));
            return level.getServer().getPlayerList().getPlayer(id);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
