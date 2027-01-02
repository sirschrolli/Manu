package io.github.sirschrolli.kingdomsatwar.games;

import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.network.TalkPayload;
import io.github.sirschrolli.kingdomsatwar.registry.ArenaGames;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/** Was man mit dem Arenameister bereden kann (seit 2.0): gegen wen man antritt, die Bestienhatz, das Turnier – zusehen und wetten oder selbst kämpfen –, und wie alles geht. */
public final class ArenaTalk {
    /** Was jede Antwort bewirkt, die der Spieler gerade vor sich hat. */
    private static final Map<UUID, List<Consumer<ServerPlayer>>> ASKED = new HashMap<>();
    /** So viel kostet es, selbst im Turnier anzutreten, und so viel kann man setzen (Bronze). */
    private static final int FEE = 18;
    private static final int[] STAKES = {9, 27, 81};

    private ArenaTalk() {}

    private static MutableComponent said(String key, Object... with) {
        return Component.translatable("games.kingdomsatwar.talk." + key, with);
    }

    /** Ein Fenster, das gerade zusammengestellt wird. */
    private static final class Page {
        private final ServerPlayer player;
        private final GladiatorEntity master;
        private final List<TalkPayload.Choice> choices = new ArrayList<>();
        private final List<Consumer<ServerPlayer>> acts = new ArrayList<>();

        Page(ServerPlayer player, GladiatorEntity master) {
            this.player = player;
            this.master = master;
        }

        Page choice(Component text, int price, boolean open, Consumer<ServerPlayer> act) {
            if (this.choices.size() < 6) {
                this.choices.add(new TalkPayload.Choice(text, price, open && Coins.canAfford(this.player, price)));
                this.acts.add(act);
            }
            return this;
        }

        void show(Component text) {
            ASKED.put(this.player.getUUID(), this.acts);
            TalkPayload.say(this.player, this.master, said("title"), new ItemStack(ArenaGames.LAUREL.get()), said("role"), text, this.choices);
        }
    }

    static void answered(ServerPlayer player, int option) {
        List<Consumer<ServerPlayer>> acts = ASKED.remove(player.getUUID());
        if (acts != null && option < acts.size()) {
            acts.get(option).accept(player);
        }
    }

    public static void open(ServerPlayer player, GladiatorEntity master) {
        Arena arena = Arenas.of(master.arena());
        if (arena == null) {
            return;
        }
        master.act("verneigt");
        Bout bout = arena.bout();
        Page page = new Page(player, master);
        if (bout instanceof Tourney tourney && tourney.bets()) {
            bets(player, arena, tourney);
        } else if (bout != null && bout.players.contains(player.getUUID())) {
            page.choice(said("quit"), 0, true, p -> bout.end()).show(said("yours"));
        } else if (bout != null) {
            page.show(said("running"));
        } else {
            menu(page, arena);
        }
    }

    private static void menu(Page page, Arena arena) {
        ArenaBook.Record record = ArenaBook.of(arena.level.getServer()).player(page.player.getUUID());
        Fighter next = record.rung() < Fighter.LADDER.size() ? Fighter.LADDER.get(record.rung()) : null;
        page.choice(next == null ? said("duel.any") : said("duel", Component.translatable(next.nameKey())), 0, true, p -> duels(p, page.master, arena));
        page.choice(said("hunt"), 0, arena.level.getDifficulty() != Difficulty.PEACEFUL, p -> start(p, arena, new BeastHunt(arena, p)));
        page.choice(said("joust"), FEE, true, p -> {
            if (arena.bout() == null && Coins.pay(p, FEE)) {
                start(p, arena, new Joust(arena, p));
            }
        });
        page.choice(said("tourney"), 0, true, p -> start(p, arena, new Tourney(arena)));
        page.choice(said("rules"), 0, true, p -> new Page(p, page.master).choice(said("back"), 0, true, q -> menu(new Page(q, page.master), arena)).show(said("rules.text")));
        int fame = ArenaBook.of(arena.level.getServer()).fame(arena.id);
        page.show(said(record.rung() == 0 ? "first" : record.rung() >= Fighter.LADDER.size() ? "champion" : "hello", page.player.getDisplayName(), record.rung(), arena.audience(), fame));
    }

    /** Gegen wen? Der Nächste auf der Leiter, und wen er schon besiegt hat. */
    private static void duels(ServerPlayer player, GladiatorEntity master, Arena arena) {
        int rung = ArenaBook.of(arena.level.getServer()).player(player.getUUID()).rung();
        Page page = new Page(player, master);
        List<Fighter> open = new ArrayList<>();
        for (int i = Math.min(rung, Fighter.LADDER.size() - 1); i >= 0; i--) {
            open.add(Fighter.LADDER.get(i));
        }
        for (Fighter who : open.subList(0, Math.min(5, open.size()))) {
            page.choice(said(who.rung() >= rung ? "against.new" : "against", Component.translatable(who.nameKey())), 0, true, p -> start(p, arena, new Duel(arena, p, who)));
        }
        page.choice(said("back"), 0, true, p -> menu(new Page(p, master), arena));
        Fighter next = open.getFirst();
        page.show(Component.empty().append(said("about." + next.id)).append("\n").append(said("hint." + next.id)));
    }

    private static void start(ServerPlayer player, Arena arena, Bout bout) {
        if (!arena.start(bout)) {
            player.sendOverlayMessage(said("running"));
        }
    }

    /** Die Wettbude: auf wen, wie viel, und was es bringt. */
    static void bets(ServerPlayer player, Arena arena, Tourney tourney) {
        GladiatorEntity master = arena.master();
        if (master == null) {
            return;
        }
        Tourney.Wager wager = tourney.wager(player.getUUID());
        if (wager != null) {
            new Page(player, master).show(said("bet.placed", Coins.format(wager.stake()), Component.translatable((wager.first() ? tourney.first() : tourney.second()).nameKey()),
                    Coins.format(tourney.pays(wager))));
            return;
        }
        Page page = new Page(player, master);
        for (boolean first : new boolean[] {true, false}) {
            Component name = Component.translatable((first ? tourney.first() : tourney.second()).nameKey());
            for (int stake : first ? STAKES : STAKES) {
                int back = tourney.pays(new Tourney.Wager(first, stake));
                page.choice(said("bet", name, Coins.format(back)), stake, true, p -> {
                    if (tourney.bet(p, first, stake)) {
                        bets(p, arena, tourney);
                    }
                });
            }
        }
        page.show(said(tourney.last() ? "bets.final" : "bets", Component.translatable(tourney.first().nameKey()), Component.translatable(tourney.second().nameKey())));
    }

    /** Die Arena, deren Meister ihm am nächsten steht (für Befehle). */
    static @Nullable Arena nearest(ServerPlayer player) {
        return Arenas.around(player);
    }
}
