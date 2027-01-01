package io.github.sirschrolli.kingdomsatwar.festival.fair;

import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.command.KawPlaces;
import io.github.sirschrolli.kingdomsatwar.court.Plots;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.entity.villager.VillageRumors;
import io.github.sirschrolli.kingdomsatwar.festival.Festival;
import io.github.sirschrolli.kingdomsatwar.festival.Festivals;
import io.github.sirschrolli.kingdomsatwar.fishing.FishingContest;
import io.github.sirschrolli.kingdomsatwar.fortune.Tarot;
import io.github.sirschrolli.kingdomsatwar.inn.TravelerNews;
import io.github.sirschrolli.kingdomsatwar.network.TalkPayload;
import io.github.sirschrolli.kingdomsatwar.season.Seasons;
import io.github.sirschrolli.kingdomsatwar.sky.BloodMoon;
import io.github.sirschrolli.kingdomsatwar.sky.Eclipse;
import io.github.sirschrolli.kingdomsatwar.sky.Meteorites;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Was die Wahrsagerin auf dem Jahrmarkt in ihrer Kugel sieht (seit 2.0). Sie lügt nicht: Der Ort, von dem sie spricht, liegt wirklich dort; der Blutmond kommt an dem Tag, den sie nennt; und
 * wenn jemand den Grafen stürzen will, weiß sie etwas darüber. Wer lieber die Karten befragt, zieht eine ({@link Tarot}).
 */
public final class Oracle {
    private static final int CARDS = 0;
    private static final int FAR = 1;
    private static final int FUTURE = 2;
    private static final int HEARTS = 3;
    private static final int[] PRICE = {Tarot.PRICE, 18, 9, 27};
    /** So weit reicht ihr Blick (Blöcke). */
    private static final double REACH = 3200.0;
    /** So viele Tage schaut sie voraus. */
    private static final int DAYS = 24;
    /** Von welchen Orten sie wem schon erzählt hat (damit man nicht zweimal für dasselbe zahlt). */
    private static final Map<UUID, List<String>> TOLD = new HashMap<>();

    private Oracle() {}

    static void welcome(ServerPlayer player, KeeperEntity teller) {
        teller.greet(player);
        teller.act("nickt");
        say(player, teller, Component.translatable("fair.kingdomsatwar.oracle.welcome." + (1 + teller.getRandom().nextInt(3)), player.getName()));
    }

    private static void say(ServerPlayer player, KeeperEntity teller, Component text) {
        int purse = Coins.total(player);
        List<TalkPayload.Choice> choices = new ArrayList<>();
        for (int i = 0; i < PRICE.length; i++) {
            boolean open = (purse >= PRICE[i] || player.hasInfiniteMaterials()) && !(i == CARDS && Tarot.drewToday(player));
            choices.add(new TalkPayload.Choice(Component.translatable("fair.kingdomsatwar.oracle.ask." + i), PRICE[i], open));
        }
        TalkPayload.say(player, teller, Component.translatable("fair.kingdomsatwar.oracle.title"), new ItemStack(Items.AMETHYST_CLUSTER), Component.translatable(teller.professionKey()), text, choices);
    }

    /** Der Spieler hat gefragt: bezahlen, in die Kugel schauen, antworten. */
    static void ask(ServerPlayer player, KeeperEntity teller, int option) {
        if (option < 0 || option >= PRICE.length) {
            return;
        }
        if (option == CARDS) {
            Tarot.open(player, teller);
            return;
        }
        if (!Coins.canAfford(player, PRICE[option])) {
            teller.refuse(player);
            return;
        }
        ServerLevel level = player.level();
        Component answer = switch (option) {
            case FAR -> far(level, player, teller.getRandom());
            case FUTURE -> future(level);
            default -> hearts(player);
        };
        if (answer == null) {
            teller.refuse(player);
            say(player, teller, Component.translatable("fair.kingdomsatwar.oracle.fog"));             // (Nebel: Dafür nimmt sie kein Geld)
            return;
        }
        Coins.pay(player, PRICE[option]);
        gaze(level, teller);
        Achievements.grant(player, "adventure/oracle");
        say(player, teller, answer);
        // (zum Nachlesen auch im Chat)
        player.sendSystemMessage(Component.translatable("fair.kingdomsatwar.oracle.said", teller.getName(), answer).withStyle(ChatFormatting.LIGHT_PURPLE));
    }

    /** Die Kugel leuchtet auf. */
    private static void gaze(ServerLevel level, KeeperEntity teller) {
        Vec3 ball = teller.position().add(Vec3.directionFromRotation(0.0f, teller.getYRot()).scale(0.75)).add(0.0, 1.25, 0.0);
        level.sendParticles(ParticleTypes.WITCH, ball.x, ball.y, ball.z, 10, 0.16, 0.16, 0.16, 0.01);
        level.sendParticles(ParticleTypes.END_ROD, ball.x, ball.y, ball.z, 8, 0.12, 0.12, 0.12, 0.02);
        level.playSound(null, ball.x, ball.y, ball.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.NEUTRAL, 1.4f, 0.8f);
        teller.act("redet_c");
    }

    /** Ein Ort, an dem etwas wartet: welcher, in welcher Richtung und wie weit ({@code null}: Sie sieht nur Nebel). */
    private static @org.jspecify.annotations.Nullable Component far(ServerLevel level, ServerPlayer player, RandomSource random) {
        if (level.dimension() != Level.OVERWORLD) {
            return null;
        }
        List<String> told = TOLD.computeIfAbsent(player.getUUID(), id -> new ArrayList<>());
        List<String> ids = new ArrayList<>(TravelerNews.sites());
        ids.removeAll(told);
        BlockPos from = player.blockPosition();
        for (int attempt = 0; attempt < 5 && !ids.isEmpty(); attempt++) {
            KawPlaces.Site site = KawPlaces.site(ids.remove(random.nextInt(ids.size())));
            KawPlaces.Spot spot = site == null || site.dimension() != Level.OVERWORLD ? null : site.finder().within(level, from, REACH);
            if (spot != null) {
                told.add(site.id());
                return Component.translatable("fair.kingdomsatwar.oracle.far." + (1 + random.nextInt(4)), site.name(), VillageRumors.direction(from, spot.center()),
                        VillageRumors.distance(from, spot.center()));
            }
        }
        return null;
    }

    /** Die nächsten drei Dinge, die der Himmel und der Kalender bringen. */
    static Component future(ServerLevel level) {
        ServerLevel overworld = level.getServer().overworld();
        long seed = overworld.getSeed();
        long today = Seasons.day(overworld);
        List<Component> seen = new ArrayList<>();
        List<String> kinds = new ArrayList<>();
        for (int i = 1; i <= DAYS && seen.size() < 3; i++) {
            long day = today + i;
            String kind = BloodMoon.scheduled(seed, day) ? "blood_moon" : Eclipse.scheduled(seed, day) ? "eclipse" : Meteorites.scheduled(seed, day) ? "meteors"
                    : Festivals.festivalDay(day) ? "festival" : FishingContest.daysUntil(day) == 0 ? "contest" : Markets.marketDay(day) ? "market" : "";
            if (kind.isEmpty() || kinds.contains(kind)) {
                continue;
            }
            kinds.add(kind);
            Component when = i == 1 ? Component.translatable("fair.kingdomsatwar.oracle.tomorrow") : Component.translatable("fair.kingdomsatwar.oracle.in_days", i);
            seen.add(kind.equals("festival") ? Component.translatable("fair.kingdomsatwar.oracle.future.festival", when, Component.translatable(Festival.of(Seasons.of(day)).key()))
                    : Component.translatable("fair.kingdomsatwar.oracle.future." + kind, when));
        }
        MutableComponent text = Component.translatable("fair.kingdomsatwar.oracle.future");
        for (Component line : seen) {
            text.append(" ").append(line);
        }
        return seen.isEmpty() ? Component.translatable("fair.kingdomsatwar.oracle.future.none") : text;
    }

    /** Will ihn jemand stürzen? Dann weiß sie etwas, das ihn weiterbringt. */
    private static Component hearts(ServerPlayer player) {
        Component hint = Plots.reveal(player);
        return hint == null ? Component.translatable(Plots.running(player) ? "fair.kingdomsatwar.oracle.hearts.known" : "fair.kingdomsatwar.oracle.hearts.none")
                : Component.translatable("fair.kingdomsatwar.oracle.hearts.plot", hint);
    }

    /** Für Prüfungen. */
    public static void reset() {
        TOLD.clear();
    }
}
