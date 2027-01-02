package io.github.sirschrolli.kingdomsatwar.gardens;

import io.github.sirschrolli.kingdomsatwar.network.HerbariumPayload;
import io.github.sirschrolli.kingdomsatwar.network.ModNetwork;
import io.github.sirschrolli.kingdomsatwar.network.TalkPayload;
import io.github.sirschrolli.kingdomsatwar.registry.HangingGardens;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import io.github.sirschrolli.kingdomsatwar.war.PlayerRealms;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** Was man mit der Gärtnerin bereden kann (seit 2.0): ihr eine seltene Blume geben, das Herbarium ansehen, einen Strauß mitnehmen, fragen, wo die nächste wächst. */
public final class GardenTalk {
    /** Was jede Antwort bewirkt, die der Spieler gerade vor sich hat. */
    private static final Map<UUID, List<Consumer<ServerPlayer>>> ASKED = new HashMap<>();
    /** So viele Arten müssen blühen, ehe sie einen Strauß bindet. */
    static final int FOR_BOUQUET = 3;
    /** So lange wartet sie auf eine Antwort (Ticks). */
    private static final int WAITS = 400;

    private GardenTalk() {}

    private static MutableComponent said(String key, Object... with) {
        return Component.translatable("gardens.kingdomsatwar.talk." + key, with);
    }

    private static final class Page {
        private final ServerPlayer player;
        private final GardenerEntity who;
        private final List<TalkPayload.Choice> choices = new ArrayList<>();
        private final List<Consumer<ServerPlayer>> acts = new ArrayList<>();

        Page(ServerPlayer player, GardenerEntity who) {
            this.player = player;
            this.who = who;
        }

        Page choice(Component text, boolean open, Consumer<ServerPlayer> act) {
            if (this.choices.size() < 6) {
                this.choices.add(new TalkPayload.Choice(text, 0, open));
                this.acts.add(act);
            }
            return this;
        }

        void show(Component text) {
            ASKED.put(this.player.getUUID(), this.acts);
            TalkPayload.say(this.player, this.who, said("title"), new ItemStack(HangingGardens.BOUQUET.get()), said("role"), text, this.choices);
        }
    }

    static void answered(ServerPlayer player, int option) {
        List<Consumer<ServerPlayer>> acts = ASKED.remove(player.getUUID());
        if (acts != null && option < acts.size()) {
            acts.get(option).accept(player);
        }
    }

    public static void open(ServerPlayer player, GardenerEntity who) {
        Garden garden = GardenSites.of(who.garden());
        if (garden == null) {
            return;
        }
        who.playSound(ModSounds.human(true).ambient().get(), 0.7f, 1.12f);
        if (garden.busy()) {
            new Page(player, who).choice(said("book"), true, p -> book(p, garden)).show(said("busy"));
            return;
        }
        garden.talks(player, WAITS);
        who.act("nickt");
        menu(player, who, garden);
    }

    private static void menu(ServerPlayer player, GardenerEntity who, Garden garden) {
        GardenBook book = GardenBook.of(player.level().getServer());
        int count = garden.count();
        int all = Bloom.ALL.size();
        boolean full = count >= all;
        Page page = new Page(player, who);
        if (full && garden.gave(player.getUUID()) && !book.crowned(player.getUUID())) {
            page.choice(said("crown"), true, p -> crown(p, who, garden));
        }
        List<Bloom> news = garden.news(player);
        for (Bloom bloom : news.subList(0, Math.min(3, news.size()))) {
            page.choice(said("give", bloom.block().getName()), true, p -> give(p, who, garden, bloom));
        }
        page.choice(said("book"), true, p -> book(p, garden));
        long day = PlayerRealms.day(player.level().getServer());
        boolean today = book.bouquetToday(player.getUUID(), day);
        page.choice(said(count < FOR_BOUQUET ? "bouquet.few" : today ? "bouquet.today" : "bouquet"), count >= FOR_BOUQUET && !today, p -> bouquet(p, who, garden));
        if (!news.isEmpty()) {
            page.show(said("curious"));                                                        // (alles andere ist ihr jetzt egal – und für mehr ist im Fenster kein Platz)
            return;
        }
        if (!full) {
            page.choice(said("where"), true, p -> where(p, who, garden));
        }
        page.choice(said("scent"), true, p -> back(new Page(p, who), garden).show(said(count == 0 ? "scent.none" : "scent.text")));
        page.show(said(count == 0 ? "hello.none" : full ? "hello.all" : count < 10 ? "hello.some" : "hello.many", player.getGameProfile().name(), count, all - count));
    }

    private static Page back(Page page, Garden garden) {
        garden.talks(page.player, WAITS);
        return page.choice(said("back"), true, p -> {
            garden.talks(p, WAITS);
            menu(p, page.who, garden);
        });
    }

    private static void give(ServerPlayer player, GardenerEntity who, Garden garden, Bloom bloom) {
        if (garden.has(bloom) || Garden.take(player, bloom).isEmpty()) {
            menu(player, who, garden);
            return;
        }
        who.act("staunt");
        garden.receive(player, bloom);
        garden.talks(player, 50);
        new Page(player, who).show(Component.empty().append(said("thanks", bloom.block().getName())).append("\n").append(Component.translatable("gardens.kingdomsatwar.about." + bloom.getSerializedName())));
    }

    private static void book(ServerPlayer player, Garden garden) {
        garden.hush();
        GardenBook book = GardenBook.of(player.level().getServer());
        List<String> givers = new ArrayList<>();
        for (Bloom bloom : Bloom.ALL) {
            GardenBook.Giver giver = book.grown(garden.id).get(bloom);
            givers.add(giver == null ? "" : giver.name().isEmpty() ? "?" : giver.name());
        }
        ModNetwork.send(player, new HerbariumPayload(givers));
    }

    private static void bouquet(ServerPlayer player, GardenerEntity who, Garden garden) {
        GardenBook book = GardenBook.of(player.level().getServer());
        long day = PlayerRealms.day(player.level().getServer());
        if (book.bouquetToday(player.getUUID(), day) || garden.count() < FOR_BOUQUET) {
            menu(player, who, garden);
            return;
        }
        book.bouquet(player.level().getServer(), player.getUUID(), day);
        who.hold(GardenerEntity.Tool.BASKET);
        who.act("bietet_an");
        ItemStack stack = new ItemStack(HangingGardens.BOUQUET.get());
        player.getInventory().placeItemBackInInventory(stack, net.minecraft.util.Prediction.SERVER_ONLY);
        back(new Page(player, who), garden).show(said("bouquet.given"));
    }

    /** Wo die nächsten wachsen: die ersten drei, die noch fehlen. */
    private static void where(ServerPlayer player, GardenerEntity who, Garden garden) {
        MutableComponent text = Component.empty().append(said("where.text"));
        int told = 0;
        for (Bloom bloom : Bloom.ALL) {
            if (!garden.has(bloom) && told++ < 3) {
                text.append("\n").append(said("where.line", bloom.block().getName(), Component.translatable(bloom.hintKey())));
            }
        }
        back(new Page(player, who), garden).show(text);
    }

    /** Alle zwanzig blühen: die Blütenkrone für jeden, der etwas beigetragen hat. */
    private static void crown(ServerPlayer player, GardenerEntity who, Garden garden) {
        GardenBook book = GardenBook.of(player.level().getServer());
        if (book.crowned(player.getUUID())) {
            return;
        }
        book.crown(player.level().getServer(), player.getUUID());
        who.act("bietet_an");
        ItemStack stack = new ItemStack(HangingGardens.CROWN.get());
        player.getInventory().placeItemBackInInventory(stack, net.minecraft.util.Prediction.SERVER_ONLY);
        io.github.sirschrolli.kingdomsatwar.advancement.Achievements.grant(player, "kingdoms/garden_full");
        back(new Page(player, who), garden).show(said("crown.given"));
    }
}
