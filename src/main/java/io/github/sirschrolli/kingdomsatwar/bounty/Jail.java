package io.github.sirschrolli.kingdomsatwar.bounty;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.block.SeatBlock;
import io.github.sirschrolli.kingdomsatwar.block.jail.PrisonBunkBlock;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.economy.Reputation;
import io.github.sirschrolli.kingdomsatwar.entity.SeatEntity;
import io.github.sirschrolli.kingdomsatwar.entity.realm.ruler.RealmLordEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.BanditEntity;
import io.github.sirschrolli.kingdomsatwar.network.JailLedgerPayload;
import io.github.sirschrolli.kingdomsatwar.network.ModNetwork;
import io.github.sirschrolli.kingdomsatwar.registry.Jails;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

/**
 * Der Kerker (seit 3.2.4). Am {@link io.github.sirschrolli.kingdomsatwar.block.jail.JailLedgerBlock Pult des Kerkermeisters} gibt man
 * ab, wen man gefesselt an der Kette führt: Jeder kommt auf eine freie {@link PrisonBunkBlock Pritsche} in der Nähe (der Kerker einer
 * Siedlung hat drei Zellen, jede mit einer Pritsche). Im Kerkerbuch steht, wer einsitzt – und man entscheidet:
 * <ul>
 *   <li><b>Lösegeld</b>: Einen Tag nach der Gefangennahme bietet die Bande Geld für ihren Mann (ein Bandit {@link #RANSOM} Bronze, der
 *       Hauptmann anderthalbmal sein Kopfgeld). Wer es nimmt, lässt ihn laufen – Ansehen bringt das nicht, und das Kopfgeld auf den
 *       Hauptmann ist dann verfallen.</li>
 *   <li><b>Ausliefern</b> (jederzeit): Er kommt vor den Richter. Ein Bandit bringt {@link #BOUNTY} Bronze und ein wenig Ansehen, der
 *       Hauptmann sein Kopfgeld (wie sein Ring an der Steckbrieftafel).</li>
 * </ul>
 */
public final class Jail {
    /** So weit (Blöcke, in jede Richtung; senkrecht {@link #HEIGHT}) vom Pult stehen die Pritschen seines Kerkers. */
    public static final int RANGE = 12;
    public static final int HEIGHT = 4;
    /** So weit (Blöcke) um den Spieler sucht das Pult, wen er an der Kette führt. */
    public static final double LEAD_RANGE = 16.0;
    /** So nah muss man am Pult stehen, um zu entscheiden. */
    public static final double REACH = 8.0;
    /** Nach so vielen Ticks im Kerker bietet die Bande Lösegeld (ein Tag). */
    public static final long OFFER_DELAY = 24000L;
    /** Lösegeld und Kopfgeld für einen Banditen (Bronze). */
    public static final int RANSOM = 7;
    public static final int BOUNTY = 4;
    /** Für einen Hauptmann ohne Steckbrief (Bronze). */
    public static final int CAPTAIN_RANSOM = 24;
    public static final int CAPTAIN_BOUNTY = 15;

    private Jail() {}

    /** Rechtsklick auf das Pult: abgeben, wen der Spieler an der Kette führt, dann das Kerkerbuch aufschlagen. */
    public static void use(ServerPlayer player, BlockPos ledger) {
        deliver(player, ledger);
        ModNetwork.send(player, JailLedgerPayload.of(player.level(), ledger));
        player.level().playSound(null, ledger, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 0.8f, 1.0f);
    }

    /**
     * Gibt am Pult bei {@code ledger} ab, wen {@code player} gefesselt an der Kette führt: jeden auf die nächste freie Pritsche. Wie viele
     * es waren (fehlt eine Pritsche, sagt es eine Meldung).
     */
    public static int deliver(ServerPlayer player, BlockPos ledger) {
        ServerLevel level = player.level();
        List<BanditEntity> led = level.getEntitiesOfClass(BanditEntity.class, player.getBoundingBox().inflate(LEAD_RANGE),
                b -> b.isAlive() && b.captive() == BanditEntity.BOUND && b.getLeashHolder() == player);
        List<RealmLordEntity> lords = level.getEntitiesOfClass(RealmLordEntity.class, player.getBoundingBox().inflate(LEAD_RANGE),
                l -> l.isAlive() && l.fate() == RealmLordEntity.BOUND && l.getLeashHolder() == player);
        if (led.isEmpty() && lords.isEmpty()) {
            return 0;
        }
        List<BlockPos> bunks = freeBunks(level, ledger);
        int jailed = 0;
        for (RealmLordEntity lord : lords) {
            if (jailed >= bunks.size()) {
                player.sendSystemMessage(Component.translatable("jail.kingdomsatwar.full").withStyle(ChatFormatting.RED));
                break;
            }
            if (imprison(level, lord, ledger, bunks.get(jailed))) {
                jailed++;
                player.sendSystemMessage(Component.translatable("jail.kingdomsatwar.jailed.lord", lord.getDisplayName()).withStyle(ChatFormatting.GOLD));
                Achievements.grant(player, "kingdoms/royal_jail");
            }
        }
        for (BanditEntity bandit : led) {
            if (jailed >= bunks.size()) {
                player.sendSystemMessage(Component.translatable("jail.kingdomsatwar.full").withStyle(ChatFormatting.RED));
                break;
            }
            if (imprison(level, bandit, ledger, bunks.get(jailed))) {
                jailed++;
                player.sendSystemMessage(Component.translatable("jail.kingdomsatwar.jailed", bandit.getDisplayName()).withStyle(ChatFormatting.GOLD));
            }
        }
        if (jailed > 0) {
            level.playSound(null, ledger, SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 1.0f, 0.8f);
            level.playSound(null, ledger, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 1.0f, 0.9f);
            Achievements.grant(player, "kingdoms/jailer");
            io.github.sirschrolli.kingdomsatwar.advancement.Tally.add(player, "kingdoms/jailer", jailed - 1);   // jeder zählt, nicht jede Lieferung
        }
        return jailed;
    }

    /** Setzt {@code bandit} auf die Pritsche bei {@code bunk} des Kerkers, dessen Pult bei {@code ledger} steht. */
    public static boolean imprison(ServerLevel level, BanditEntity bandit, BlockPos ledger, BlockPos bunk) {
        BlockState state = level.getBlockState(bunk);
        if (!(state.getBlock() instanceof PrisonBunkBlock block)) {
            return false;
        }
        bandit.imprison(level, ledger);
        bandit.snapTo(bunk.getX() + 0.5, bunk.getY() + 0.6, bunk.getZ() + 0.5, bandit.getYRot(), 0.0f);
        if (!SeatEntity.sit(level, bunk, block.seatHeight(), state.getValue(SeatBlock.FACING), bandit)) {
            KingdomsAtWar.LOGGER.warn("[Kerker] {} kam nicht auf die Pritsche bei {}", bandit, bunk);
        }
        return true;
    }

    /** Seit 2.0: ein gefangener Herrscher – auf die Pritsche wie jeder andere. */
    public static boolean imprison(ServerLevel level, RealmLordEntity lord, BlockPos ledger, BlockPos bunk) {
        BlockState state = level.getBlockState(bunk);
        if (!(state.getBlock() instanceof PrisonBunkBlock block)) {
            return false;
        }
        lord.imprison(level, ledger);
        lord.snapTo(bunk.getX() + 0.5, bunk.getY() + 0.6, bunk.getZ() + 0.5, lord.getYRot(), 0.0f);
        if (!SeatEntity.sit(level, bunk, block.seatHeight(), state.getValue(SeatBlock.FACING), lord)) {
            KingdomsAtWar.LOGGER.warn("[Kerker] {} kam nicht auf die Pritsche bei {}", lord, bunk);
        }
        return true;
    }

    /** Die Herrscher, die im Kerker des Pults bei {@code ledger} einsitzen. */
    public static List<RealmLordEntity> lords(ServerLevel level, BlockPos ledger) {
        List<RealmLordEntity> list = new ArrayList<>(level.getEntitiesOfClass(RealmLordEntity.class, new AABB(ledger).inflate(RANGE, HEIGHT, RANGE),
                l -> l.isAlive() && l.fate() == RealmLordEntity.JAILED));
        list.sort(Comparator.comparingLong(RealmLordEntity::jailedAt).thenComparingInt(RealmLordEntity::getId));
        return list;
    }

    /** Wer im Kerker aufgestanden ist (die Welt wurde neu geladen …), setzt sich wieder auf eine freie Pritsche gleich daneben. */
    public static void reseat(ServerLevel level, net.minecraft.world.entity.Mob bandit) {
        for (BlockPos pos : BlockPos.betweenClosed(bandit.blockPosition().offset(-1, -1, -1), bandit.blockPosition().offset(1, 1, 1))) {
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof PrisonBunkBlock block && !SeatEntity.isOccupied(level, pos)) {
                SeatEntity.sit(level, pos.immutable(), block.seatHeight(), state.getValue(SeatBlock.FACING), bandit);
                return;
            }
        }
    }

    /** Die freien Pritschen um das Pult, die nächsten zuerst. */
    public static List<BlockPos> freeBunks(ServerLevel level, BlockPos ledger) {
        List<BlockPos> bunks = new ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(ledger.offset(-RANGE, -HEIGHT, -RANGE), ledger.offset(RANGE, HEIGHT, RANGE))) {
            if (level.getBlockState(pos).getBlock() instanceof PrisonBunkBlock && !SeatEntity.isOccupied(level, pos)) {
                bunks.add(pos.immutable());
            }
        }
        bunks.sort(Comparator.comparingDouble(pos -> pos.distSqr(ledger)));
        return bunks;
    }

    /** Wer im Kerker des Pults bei {@code ledger} einsitzt (die zuerst Gekommenen zuerst). */
    public static List<BanditEntity> prisoners(ServerLevel level, BlockPos ledger) {
        List<BanditEntity> list = new ArrayList<>(level.getEntitiesOfClass(BanditEntity.class,
                new AABB(ledger).inflate(RANGE, HEIGHT, RANGE), b -> b.isAlive() && b.captive() == BanditEntity.JAILED));
        list.sort(Comparator.comparingLong(BanditEntity::jailedAt).thenComparingInt(BanditEntity::getId));
        return list;
    }

    // =====================================================================================
    // Lösegeld und Kopfgeld
    // =====================================================================================

    /** Die gesuchte Bande, deren Hauptmann er ist (oder {@code null}: ein gewöhnlicher Bandit, ein Hauptmann ohne Steckbrief). */
    public static @Nullable Gang wantedGang(ServerLevel level, BanditEntity bandit) {
        if (!(bandit instanceof BanditCaptain) || bandit.gang() <= 0) {
            return null;
        }
        Gang gang = Gangs.of(level.getServer()).get(bandit.gang());
        return gang != null && gang.state() != Gang.CLOSED ? gang : null;
    }

    /** Was seine Bande für ihn bietet (Bronze). */
    public static int ransom(ServerLevel level, BanditEntity bandit) {
        Gang gang = wantedGang(level, bandit);
        if (gang != null) {
            return Math.round(gang.reward() * 1.5f);
        }
        return bandit instanceof BanditCaptain ? CAPTAIN_RANSOM : RANSOM;
    }

    /** Was der Richter für ihn zahlt (Bronze): beim gesuchten Hauptmann das Kopfgeld samt Beute. */
    public static int bounty(ServerLevel level, BanditEntity bandit) {
        Gang gang = wantedGang(level, bandit);
        if (gang != null) {
            return gang.payout();
        }
        return bandit instanceof BanditCaptain ? CAPTAIN_BOUNTY : BOUNTY;
    }

    /** Hat seine Bande schon Lösegeld geboten (ein Tag im Kerker)? */
    public static boolean offered(ServerLevel level, BanditEntity bandit) {
        return level.getGameTime() - bandit.jailedAt() >= OFFER_DELAY;
    }

    /** Das Lösegeld nehmen: Geld her, er ist frei (beim gesuchten Hauptmann verfällt das Kopfgeld). */
    public static boolean acceptRansom(ServerPlayer player, BanditEntity bandit) {
        ServerLevel level = player.level();
        if (bandit.captive() != BanditEntity.JAILED || !offered(level, bandit)) {
            return false;
        }
        int amount = ransom(level, bandit);
        Gang gang = wantedGang(level, bandit);
        if (gang != null) {
            Bounties.settle(player, gang);
        }
        Coins.give(player, amount);
        player.sendSystemMessage(Component.translatable("jail.kingdomsatwar.ransomed", bandit.getDisplayName(), Coins.format(amount))
                .withStyle(ChatFormatting.GOLD));
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 1.0f, 0.9f);
        bandit.leave(level);
        return true;
    }

    /** Ausliefern: Er kommt vor den Richter – das Kopfgeld (beim gesuchten Hauptmann wie sein Ring an der Tafel) und Ansehen. */
    public static boolean handOver(ServerPlayer player, BanditEntity bandit) {
        ServerLevel level = player.level();
        if (bandit.captive() != BanditEntity.JAILED) {
            return false;
        }
        Gang gang = wantedGang(level, bandit);
        if (gang != null) {
            Bounties.pay(player, gang);
        } else {
            int amount = bounty(level, bandit);
            Coins.give(player, amount);
            Reputation.add(player, bandit instanceof BanditCaptain ? 2 : 1);
            player.sendSystemMessage(Component.translatable("jail.kingdomsatwar.handed_over", bandit.getDisplayName(), Coins.format(amount))
                    .withStyle(ChatFormatting.GREEN));
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.CHAIN_HIT, SoundSource.PLAYERS, 0.7f, 1.5f);
        }
        bandit.leave(level);
        return true;
    }

    /** Steht das Pult noch, und ist der Spieler nah genug, um zu entscheiden? */
    public static boolean canDecide(ServerPlayer player, BlockPos ledger) {
        return player.level().getBlockState(ledger).is(Jails.JAIL_LEDGER.get())
                && player.distanceToSqr(ledger.getX() + 0.5, ledger.getY() + 0.5, ledger.getZ() + 0.5) <= REACH * REACH;
    }
}
