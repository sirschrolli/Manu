package io.github.sirschrolli.kingdomsatwar.festival.ball;

import io.github.sirschrolli.kingdomsatwar.command.KawPlaces;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.entity.villager.VillageRumors;
import io.github.sirschrolli.kingdomsatwar.festival.fair.RevellerEntity;
import io.github.sirschrolli.kingdomsatwar.inn.TravelerNews;
import io.github.sirschrolli.kingdomsatwar.network.TalkPayload;
import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import io.github.sirschrolli.kingdomsatwar.war.Diplomacy;
import io.github.sirschrolli.kingdomsatwar.war.Goodwill;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.WarPlans;
import io.github.sirschrolli.kingdomsatwar.war.WarState;
import io.github.sirschrolli.kingdomsatwar.war.feud.Feud;
import io.github.sirschrolli.kingdomsatwar.war.feud.Feuds;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/**
 * Gespräche auf dem Hofball (seit 2.0): ein Kompliment machen – wer die Stärke des Reichs lobt, macht sich Freunde, wer ausgerechnet lobt, was dort fehlt, blamiert sich –, Neuigkeiten hören,
 * etwas schenken, einen Vertrag aushandeln und um den nächsten Tanz bitten.
 */
final class BallTalks {
    private enum Choice {PRAISE, NEWS, GIFT, TREATY, DANCE, BACK}

    private static final String PRAISE = "praise";
    private static final String TREATY = "treaty";
    private static final String DONE = "done";
    /** So viel Wohlwollen bringt das richtige Lob, ein falsches, und eines, das gar nicht passt; und ein Geschenk. */
    static final int RIGHT = 12;
    static final int WRONG = -10;
    static final int OTHER = 2;
    private static final int GIFT = 10;
    /** So weit weg darf ein Ort sein, von dem jemand erzählt. */
    private static final int REACH = 2600;

    private BallTalks() {}

    // =====================================================================================
    // Ansprechen
    // =====================================================================================

    static boolean open(ServerPlayer player, BallNight night, RevellerEntity who) {
        if (who == night.herald) {
            return herald(player, night, who, null);
        }
        if (night.trouble != null && night.trouble.talk(player, who)) {
            return true;
        }
        BallNight.Guest guest = night.guest(who);
        if (guest == null) {
            if (night.cupbearers.contains(who)) {
                return drink(player, night, who);
            }
            line(player, who, "minstrel");
            return true;
        }
        if (guest.gone) {
            return false;
        }
        if (night.stage == BallNight.Stage.ENTRY || night.stage == BallNight.Stage.FAREWELL || night.stage == BallNight.Stage.LEAVES) {
            line(player, who, night.stage == BallNight.Stage.ENTRY ? "entry" : "bye");
            return true;
        }
        if (night.stage == BallNight.Stage.DANCE) {
            if (!night.dances(player.getUUID()) && !night.taken(guest) && night.ask(player.level(), player, guest)) {
                return true;
            }
            line(player, who, "dancing");
            return true;
        }
        guest.page = "";
        show(player, night, guest, greeting(player, guest));
        return true;
    }

    private static void line(ServerPlayer player, RevellerEntity who, String key) {
        player.sendOverlayMessage(Component.translatable("ball.kingdomsatwar.line." + key, who.getDisplayName()).withStyle(ChatFormatting.GOLD));
    }

    /** Ein Mundschenk reicht jedem, der fragt, einmal am Abend einen Becher Wein. */
    private static boolean drink(ServerPlayer player, BallNight night, RevellerEntity who) {
        who.act("bietet_an");
        if (night.served.add(player.getUUID())) {
            night.give(player, new ItemStack(ModItems.WINE.get()));
            player.level().playSound(null, who.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.NEUTRAL, 0.5f, 1.6f);
            line(player, who, "drink");
        } else {
            line(player, who, "enough");
        }
        return true;
    }

    private static Component greeting(ServerPlayer player, BallNight.Guest guest) {
        int variant = 1 + (guest.couple + (guest.lady ? 1 : 0)) % 2;
        String mood = guest.realm == null ? "home" : Goodwill.mood(player.level(), guest.realm, player.getUUID()).name().toLowerCase(Locale.ROOT);
        return Component.translatable("ball.kingdomsatwar.greet." + mood + "." + variant, player.getDisplayName());
    }

    // =====================================================================================
    // Das Fenster
    // =====================================================================================

    private static void say(ServerPlayer player, RevellerEntity who, Component role, Component text, List<TalkPayload.Choice> choices) {
        TalkPayload.say(player, who, Component.translatable("ball.kingdomsatwar.title"), new ItemStack(ModItems.WINE.get()), role, text, choices);
    }

    private static Component role(ServerPlayer player, BallNight.Guest guest) {
        return guest.realm == null ? Component.translatable("ball.kingdomsatwar.role.home")
                : Component.translatable("ball.kingdomsatwar.role", guest.realm.shortName(), Goodwill.mood(player.level(), guest.realm, player.getUUID()).displayName());
    }

    private static List<Choice> choices(ServerPlayer player, BallNight night, BallNight.Guest guest) {
        List<Choice> out = new ArrayList<>();
        if (guest.page.equals(DONE)) {
            out.add(Choice.BACK);
            return out;
        }
        if (guest.realm != null && !guest.praised) {
            out.add(Choice.PRAISE);
        }
        if (!guest.gossiped) {
            out.add(Choice.NEWS);
        }
        if (guest.realm != null && !guest.gifted) {
            out.add(Choice.GIFT);
        }
        if (guest.realm != null && guest.ruler && !offers(player, guest.realm).isEmpty()) {
            out.add(Choice.TREATY);
        }
        if (!night.taken(guest) && !night.dances(player.getUUID())) {
            out.add(Choice.DANCE);
        }
        return out;
    }

    private static void show(ServerPlayer player, BallNight night, BallNight.Guest guest, Component text) {
        List<TalkPayload.Choice> out = new ArrayList<>();
        switch (guest.page) {
            case PRAISE -> {
                for (Realm.Trait trait : guest.praise) {
                    out.add(new TalkPayload.Choice(Component.translatable("ball.kingdomsatwar.praise." + trait.id()), 0, true));
                }
            }
            case TREATY -> {
                for (Diplomacy.Option option : offers(player, guest.realm)) {
                    Component name = Component.translatable("gui.kingdomsatwar.envoy.offer." + option.offer().id());
                    out.add(new TalkPayload.Choice(option.enabled() || option.note().getString().isEmpty() ? name : Component.translatable("ball.kingdomsatwar.treaty.not", name, option.note()),
                            Math.max(0, option.price()), option.enabled()));
                }
                out.add(new TalkPayload.Choice(Component.translatable("ball.kingdomsatwar.ask.back"), 0, true));
            }
            default -> {
                for (Choice choice : choices(player, night, guest)) {
                    int price = choice == Choice.GIFT ? present(guest.realm) : 0;
                    out.add(new TalkPayload.Choice(Component.translatable("ball.kingdomsatwar.ask." + choice.name().toLowerCase(Locale.ROOT)), price, price == 0 || Coins.canAfford(player, price)));
                }
            }
        }
        say(player, guest.who, role(player, guest), text, out);
    }

    // =====================================================================================
    // Antworten
    // =====================================================================================

    static void answer(ServerPlayer player, BallNight night, RevellerEntity who, int option) {
        if (who == night.herald) {
            herald(player, night, who, option);
            return;
        }
        if (night.trouble != null && night.trouble.answer(player, who, option)) {
            return;
        }
        BallNight.Guest guest = night.guest(who);
        if (guest == null || guest.gone || night.stage != BallNight.Stage.MINGLE && night.stage != BallNight.Stage.CALL) {
            return;
        }
        ServerLevel level = player.level();
        if (guest.page.equals(PRAISE)) {
            if (option < guest.praise.size()) {
                praise(level, player, night, guest, guest.praise.get(option));
            }
            return;
        }
        if (guest.page.equals(TREATY)) {
            List<Diplomacy.Option> offers = offers(player, guest.realm);
            guest.page = "";
            if (option < offers.size()) {
                Diplomacy.Result result = Diplomacy.act(level, player, new Guesthouse(guest), offers.get(option).offer());
                if (result.success()) {
                    who.act("nickt");
                    night.pleased(level, player, guest.realm, 4);
                    player.sendSystemMessage(result.message().copy().withStyle(ChatFormatting.GREEN));
                }
                guest.page = DONE;
                show(player, night, guest, result.message());
            } else {
                show(player, night, guest, greeting(player, guest));
            }
            return;
        }
        List<Choice> choices = choices(player, night, guest);
        if (option >= choices.size()) {
            return;
        }
        switch (choices.get(option)) {
            case BACK -> {
                guest.page = "";
                show(player, night, guest, greeting(player, guest));
            }
            case PRAISE -> {
                guest.page = PRAISE;
                guest.praise = compliments(guest.realm, guest.couple * 7L + (guest.lady ? 3 : 0) + night.host.getLeastSignificantBits());
                show(player, night, guest, Component.translatable("ball.kingdomsatwar.praise.ask", guest.realm.shortName()));
            }
            case NEWS -> {
                guest.gossiped = true;
                guest.page = DONE;
                who.act("redet_b");
                Component news = news(level, player, night, guest);
                show(player, night, guest, news);
                player.sendSystemMessage(Component.translatable("ball.kingdomsatwar.said", who.getDisplayName(), news).withStyle(ChatFormatting.GRAY));
            }
            case GIFT -> {
                int price = present(guest.realm);
                if (!Coins.pay(player, price)) {
                    return;
                }
                guest.gifted = true;
                guest.page = DONE;
                who.act("nickt");
                level.playSound(null, who.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.NEUTRAL, 1.0f, 1.2f);
                night.pleased(level, player, guest.realm, guest.realm.has(Realm.Trait.POOR) ? GIFT + 5 : GIFT);
                show(player, night, guest, Component.translatable("ball.kingdomsatwar.gift." + (guest.realm.has(Realm.Trait.RICH) ? "rich" : guest.realm.has(Realm.Trait.POOR) ? "poor" : "thanks")));
            }
            case TREATY -> {
                guest.page = TREATY;
                show(player, night, guest, Component.translatable("ball.kingdomsatwar.treaty.ask"));
            }
            case DANCE -> {
                guest.page = DONE;
                boolean yes = night.ask(level, player, guest);
                who.act(yes ? guest.lady ? "knickst" : "verneigt" : "nickt");
                say(player, who, role(player, guest), Component.translatable(yes ? "ball.kingdomsatwar.dance.yes" : "ball.kingdomsatwar.dance.taken"), List.of());
            }
        }
    }

    /** Drei Komplimente, gut gemischt: das richtige, das peinliche, und eines, das auf ein anderes Reich gepasst hätte. */
    static List<Realm.Trait> compliments(Realm realm, long seed) {
        Random random = new Random(seed * 0x9E3779B97F4A7C15L);
        random.nextInt();
        List<Realm.Trait> out = new ArrayList<>(List.of(realm.strength(), realm.weakness()));
        List<Realm.Trait> others = new ArrayList<>();
        for (Realm.Trait trait : Realm.Trait.values()) {
            if (trait.strength() && trait != realm.strength() && !contrary(trait, realm.weakness())) {
                others.add(trait);
            }
        }
        out.add(others.get(random.nextInt(others.size())));
        Collections.shuffle(out, random);
        return List.copyOf(out);
    }

    /** Reiche Schatzkammer und arm, gute und schlechte Schützen, großes Heer und schwach besetzt: Das ist beides Mal dasselbe Lob. */
    private static boolean contrary(Realm.Trait strength, Realm.Trait weakness) {
        return strength == Realm.Trait.RICH && weakness == Realm.Trait.POOR || strength == Realm.Trait.MARKSMEN && weakness == Realm.Trait.POOR_AIM
                || strength == Realm.Trait.HOST && weakness == Realm.Trait.UNDERMANNED;
    }

    private static void praise(ServerLevel level, ServerPlayer player, BallNight night, BallNight.Guest guest, Realm.Trait trait) {
        guest.praised = true;
        guest.page = DONE;
        boolean right = guest.realm.strength() == trait;
        boolean wrong = guest.realm.weakness() == trait;
        guest.who.act(right ? "lacht" : wrong ? "kratzt" : "nickt");
        night.pleased(level, player, guest.realm, right ? RIGHT : wrong ? WRONG : OTHER);
        show(player, night, guest, Component.translatable("ball.kingdomsatwar.praise." + (right ? "right." : wrong ? "wrong." : "other.") + (1 + guest.couple % 2)));
    }

    /** Was ein angemessenes Geschenk kostet. */
    private static int present(Realm realm) {
        return switch (realm.kind()) {
            case KINGDOM -> 72;
            case DUCHY, PRINCIPALITY -> 54;
            case COUNTY, MARCH -> 36;
            case BARONY -> 27;
        };
    }

    /** Was man hier aushandeln kann (Gefangene tauscht man beim Gesandten, nicht auf dem Parkett). */
    private static List<Diplomacy.Option> offers(ServerPlayer player, Realm realm) {
        if (player.level().dimension() != Level.OVERWORLD) {
            return List.of();
        }
        return Diplomacy.options(player.level(), player, realm).stream().filter(option -> switch (option.offer()) {
            case TRADE, ALLIANCE, TRIBUTE, PEACE, SUBMIT -> true;
            default -> false;
        }).toList();
    }

    /** Der Herrscher verhandelt selbst. */
    private record Guesthouse(BallNight.Guest guest) implements Diplomacy.Partner {
        @Override
        public Realm realm() {
            return this.guest.realm;
        }

        @Override
        public Entity body() {
            return this.guest.who;
        }

        @Override
        public void bow() {
            this.guest.who.act(this.guest.lady ? "knickst" : "verneigt");
        }
    }

    // =====================================================================================
    // Neuigkeiten
    // =====================================================================================

    /** Jeder weiß etwas anderes: ein Feldzug gegen den Gastgeber, ein Streit zweier Reiche, ein Ort, an dem etwas wartet, oder nur, was man sich so erzählt. */
    private static Component news(ServerLevel level, ServerPlayer player, BallNight night, BallNight.Guest guest) {
        for (int i = 0; i < 3; i++) {
            Component text = switch (Math.floorMod(guest.couple * 2 + (guest.lady ? 1 : 0) + i, 3)) {
                case 0 -> war(level, night, guest);
                case 1 -> feud(level, guest);
                default -> place(level, player, level.getRandom());
            };
            if (text != null) {
                return text;
            }
        }
        return Component.translatable("ball.kingdomsatwar.news.small." + (1 + level.getRandom().nextInt(6)));
    }

    private static @Nullable Component war(ServerLevel level, BallNight night, BallNight.Guest guest) {
        ServerLevel home = level.getServer().overworld();
        WarState.War war = WarPlans.against(home, night.town);
        // (wer den Gastgeber nicht mag, behält es für sich)
        return war == null || guest.realm != null && Goodwill.of(level, guest.realm, night.host) < Goodwill.Mood.POLITE.from ? null
                : Component.translatable("ball.kingdomsatwar.news.war", WarPlans.details(home, war));
    }

    private static @Nullable Component feud(ServerLevel level, BallNight.Guest guest) {
        for (Feud feud : Feuds.all(level.getServer().overworld())) {
            if (feud.a() != guest.realm && feud.b() != guest.realm) {
                return Component.translatable("ball.kingdomsatwar.news.feud", feud.a().shortName(), feud.b().shortName(), feud.reason());
            }
        }
        return null;
    }

    private static @Nullable Component place(ServerLevel level, ServerPlayer player, RandomSource random) {
        if (level.dimension() != Level.OVERWORLD) {
            return null;
        }
        List<String> ids = new ArrayList<>(TravelerNews.sites());
        BlockPos from = player.blockPosition();
        for (int attempt = 0; attempt < 4 && !ids.isEmpty(); attempt++) {
            KawPlaces.Site site = KawPlaces.site(ids.remove(random.nextInt(ids.size())));
            KawPlaces.Spot spot = site == null || site.dimension() != Level.OVERWORLD ? null : site.finder().within(level, from, REACH);
            if (spot != null) {
                return Component.translatable("ball.kingdomsatwar.news.place." + (1 + random.nextInt(3)), site.name(), VillageRumors.direction(from, spot.center()),
                        VillageRumors.distance(from, spot.center()));
            }
        }
        return null;
    }

    // =====================================================================================
    // Der Herold
    // =====================================================================================

    /** Ihm sagt der Gastgeber, wann die Musik spielen soll und wann Schluss ist ({@code option} {@code null}: Er fragt erst). */
    private static boolean herald(ServerPlayer player, BallNight night, RevellerEntity who, @Nullable Integer option) {
        if (!player.getUUID().equals(night.host) || night.stage != BallNight.Stage.MINGLE || night.trouble != null) {
            if (option == null) {
                line(player, who, "herald");
            }
            return true;
        }
        if (option == null) {
            say(player, who, Component.translatable("ball.kingdomsatwar.role.herald"), Component.translatable("ball.kingdomsatwar.herald.ask"),
                    List.of(new TalkPayload.Choice(Component.translatable("ball.kingdomsatwar.herald.music"), 0, true),
                            new TalkPayload.Choice(Component.translatable("ball.kingdomsatwar.herald.end"), 0, true)));
            return true;
        }
        who.act("verneigt");
        if (option == 0) {
            night.music();
        } else if (option == 1) {
            night.bye();
        }
        say(player, who, Component.translatable("ball.kingdomsatwar.role.herald"), Component.translatable(option == 0 ? "ball.kingdomsatwar.herald.music.yes" : "ball.kingdomsatwar.herald.end.yes"), List.of());
        return true;
    }
}
