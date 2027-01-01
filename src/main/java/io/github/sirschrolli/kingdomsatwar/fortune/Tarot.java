package io.github.sirschrolli.kingdomsatwar.fortune;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.network.ModNetwork;
import io.github.sirschrolli.kingdomsatwar.network.OpenTarotPayload;
import io.github.sirschrolli.kingdomsatwar.network.TarotResultPayload;
import io.github.sirschrolli.kingdomsatwar.registry.Fortune;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import net.minecraft.ChatFormatting;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Eine Lesung bei der Wahrsagerin (seit 3.6.1). Wer sie anspricht, bekommt drei verdeckte Karten vorgelegt und zieht eine; das kostet
 * {@link #PRICE} (drei Silbermünzen) und geht einmal am Tag (ein Tag beginnt um sechs Uhr morgens). Die gezogene Karte wirkt bis zum
 * nächsten Morgen ({@link #untilDawn}, mindestens zwei Minuten) – sieben Segen, fünf Flüche – und wandert als Andenken ins Inventar.
 */
public final class Tarot {
    /** Was eine Lesung kostet (in Bronze: drei Silbermünzen). */
    public static final int PRICE = 27;
    /** Wie viel Erfahrung der Magier schenkt (Punkte). */
    public static final int MAGICIAN_XP = 30;
    /** So nah muss man bei ihr stehen, um eine Karte zu ziehen. */
    public static final double REACH = 8.0;
    /** So kurz wirkt eine Karte mindestens (wer kurz vor Morgen zieht). */
    public static final int MIN_TICKS = 2400;

    private Tarot() {}

    /** Der wievielte Tag es ist (er beginnt um sechs Uhr morgens). */
    public static long day(Level level) {
        return Math.floorDiv(level.getOverworldClockTime(), 24000L);
    }

    /** Wie viele Takte es noch bis zum nächsten Morgen sind (mindestens {@link #MIN_TICKS}). */
    public static int untilDawn(Level level) {
        long left = 24000L - Math.floorMod(level.getOverworldClockTime(), 24000L);
        return (int) Math.max(MIN_TICKS, left);
    }

    /** Hat dieser Spieler heute schon eine Karte gezogen? */
    public static boolean drewToday(Player player) {
        return player.getData(ModAttachments.TAROT_DAY) == day(player.level());
    }

    /** Die Wahrsagerin wurde angesprochen: die Karten auslegen – oder sagen, warum nicht. */
    public static <T extends net.minecraft.world.entity.LivingEntity & Teller> void open(ServerPlayer player, T teller) {
        if (drewToday(player)) {
            player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.tarot.again", teller.title()).withStyle(ChatFormatting.LIGHT_PURPLE));
            teller.refuse(player);
            return;
        }
        if (!Coins.canAfford(player, PRICE)) {
            player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.tarot.price", teller.title()).withStyle(ChatFormatting.LIGHT_PURPLE));
            teller.refuse(player);
            return;
        }
        teller.greet(player);
        ModNetwork.send(player, new OpenTarotPayload(teller.getId(), PRICE));
    }

    /**
     * Der Spieler hat die Karte an Platz {@code slot} (0–2) gewählt: bezahlen, ziehen, wirken lassen, das Andenken geben. Gibt die
     * gezogene Karte zurück (null, wenn nichts geschah).
     */
    public static <T extends net.minecraft.world.entity.LivingEntity & Teller> TarotCard draw(ServerPlayer player, T teller, int slot) {
        if (!teller.isAlive() || teller.distanceTo(player) > REACH || slot < 0 || slot > 2 || drewToday(player)
                || !Coins.pay(player, PRICE)) {
            return null;
        }
        ServerLevel level = player.level();
        TarotCard[] all = TarotCard.values();
        TarotCard card = all[level.getRandom().nextInt(all.length)];
        // Segensglück (Talentbaum, seit 3.6.2): mitunter legt die Hand den Fluch zurück und zieht noch einmal
        if (!card.blessing() && level.getRandom().nextFloat() < io.github.sirschrolli.kingdomsatwar.hero.HeroSkills.redraw(player)) {
            card = all[level.getRandom().nextInt(all.length)];
        }
        bestow(player, card);
        player.setData(ModAttachments.TAROT_DAY, day(level));
        player.getInventory().placeItemBackInInventory(new ItemStack(Fortune.card(card).get()), net.minecraft.util.Prediction.SERVER_ONLY);
        // Klang und Glanz: ein heller Ton für den Segen, ein dunkler für den Fluch
        if (card.blessing()) {
            level.playSound(null, teller.getX(), teller.getY(), teller.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.NEUTRAL, 1.6f, 1.2f);
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.35f, 1.4f);
        } else {
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ELDER_GUARDIAN_CURSE, SoundSource.PLAYERS, 0.35f, 1.3f);
        }
        level.sendParticles(ParticleTypes.WITCH, teller.getX(), teller.getY() + 1.6, teller.getZ(), 12, 0.4, 0.4, 0.4, 0.02);
        level.sendParticles(ParticleTypes.ENCHANT, player.getX(), player.getY() + 1.2, player.getZ(), 30, 0.5, 0.6, 0.5, 0.6);
        teller.reading(player, card);
        ModNetwork.send(player, new TarotResultPayload(slot, card.ordinal()));
        Achievements.grant(player, "adventure/tarot");
        award(player, "adventure/full_deck", card.id());
        if (!card.blessing()) {
            Achievements.grant(player, "adventure/cursed_card");
        }
        KingdomsAtWar.LOGGER.debug("[Tarot] {} zieht {}", player.getScoreboardName(), card.id());
        return card;
    }

    /** Was die Karte bewirkt: Erfahrung (Magier) oder eine Wirkung bis zum Morgen. */
    public static void bestow(ServerPlayer player, TarotCard card) {
        Holder<MobEffect> effect = card.effect();
        if (effect == null) {
            player.giveExperiencePoints(MAGICIAN_XP);
        } else {
            player.addEffect(new MobEffectInstance(effect, untilDawn(player.level()), 0, false, true, true));
        }
        player.sendOverlayMessage(Component.empty().append(card.displayName().withStyle(ChatFormatting.BOLD)).append(" – ").append(card.effectText())
                .withStyle(card.blessing() ? ChatFormatting.GOLD : ChatFormatting.RED));
    }

    /** Ein einzelnes Kriterium eines Erfolgs. */
    private static void award(ServerPlayer player, String path, String criterion) {
        AdvancementHolder holder = player.level().getServer().getAdvancements().get(KingdomsAtWar.id(path));
        if (holder != null) {
            player.getAdvancements().award(holder, criterion);
        }
    }
}
