package io.github.sirschrolli.kingdomsatwar.group;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierType;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.Nullable;

/**
 * Truppen verleihen (seit 1.0 Beta 17): Wer in einer Gruppe ist, kann Soldaten, die ihm gerade folgen, einem Mitglied unterstellen. Der
 * hört dann auf dessen Befehle – mit Befehlsstab, Klick und Feldherrentisch, als wäre es sein eigener –, bleibt aber Mann seines Herrn:
 * Er zählt weiter für dessen Heer, sein Rüstzeug lässt er sich von keinem anderen abnehmen, und er kehrt heim, sobald der Herr ihn
 * zurückruft oder einer von beiden die Gruppe verlässt (auch wenn er gerade in einer Gegend steht, die nicht geladen ist: dann beim
 * nächsten Schritt).
 */
public final class TroopLoans {
    /** So weit weg darf der Soldat und der Freund beim Verleihen höchstens sein (Blöcke). */
    public static final double RANGE = 48.0;

    /** Ein verliehener Soldat; {@code recalled}: Er ist zurückgerufen und muss nur noch davon erfahren. */
    public record Loan(UUID soldier, UUID lender, UUID borrower, boolean recalled) {
        static final Codec<Loan> CODEC = RecordCodecBuilder.create(i -> i.group(
                UUIDUtil.CODEC.fieldOf("soldier").forGetter(Loan::soldier),
                UUIDUtil.CODEC.fieldOf("lender").forGetter(Loan::lender),
                UUIDUtil.CODEC.fieldOf("borrower").forGetter(Loan::borrower),
                Codec.BOOL.optionalFieldOf("recalled", false).forGetter(Loan::recalled)).apply(i, Loan::new));
    }

    private TroopLoans() {}

    /** Kann {@code player} diesen Soldaten verleihen: Er folgt ihm, steht in der Nähe und ist kein Söldner und kein Geliehener? */
    public static boolean lendable(ServerPlayer player, SoldierEntity soldier) {
        return soldier.isAlive() && soldier.isOwnedBy(player) && soldier.getMode() == SoldierEntity.MODE_FOLLOW && !soldier.isMercenary()
                && soldier.distanceToSqr(player) <= RANGE * RANGE && loan(player.level().getServer(), soldier.getUUID()) == null;
    }

    /**
     * Unterstellt dem Freund je Truppengattung so viele Soldaten wie gewünscht ({@code counts} in der Reihenfolge von
     * {@link SoldierType}), die nächsten zuerst.
     */
    public static Groups.Result lend(ServerPlayer lender, UUID to, List<Integer> counts) {
        MinecraftServer server = lender.level().getServer();
        ServerPlayer borrower = server.getPlayerList().getPlayer(to);
        if (borrower == null || !Groups.together(lender.getUUID(), to)) {
            return Groups.Result.no("alone");
        }
        if (borrower.level() != lender.level() || borrower.distanceToSqr(lender) > RANGE * RANGE) {
            return Groups.Result.no("too_far", borrower.getName());
        }
        Groups groups = Groups.of(server);
        List<SoldierEntity> near = new ArrayList<>(lender.level().getEntitiesOfClass(SoldierEntity.class, lender.getBoundingBox().inflate(RANGE),
                soldier -> lendable(lender, soldier)));
        near.sort(Comparator.comparingDouble(soldier -> soldier.distanceToSqr(lender)));
        int given = 0;
        for (SoldierType type : SoldierType.values()) {
            int wanted = type.ordinal() < counts.size() ? counts.get(type.ordinal()) : 0;
            for (SoldierEntity soldier : near) {
                if (wanted <= 0) {
                    break;
                }
                if (soldier.getSoldierType() == type) {
                    groups.loans.put(soldier.getUUID(), new Loan(soldier.getUUID(), lender.getUUID(), to, false));
                    soldier.serve(to);
                    soldier.setMode(SoldierEntity.MODE_FOLLOW, null);
                    soldier.salute();
                    wanted--;
                    given++;
                }
            }
        }
        if (given == 0) {
            return Groups.Result.no("no_troops");
        }
        groups.save(server);
        io.github.sirschrolli.kingdomsatwar.advancement.Collector.give(lender, "settlement/lent_troops");
        borrower.sendSystemMessage(Component.translatable("group.kingdomsatwar.troops.received", lender.getName(), given).withStyle(ChatFormatting.GOLD));
        GroupEvents.send(lender);
        GroupEvents.send(borrower);
        return Groups.Result.ok("troops.lent", given, borrower.getName());
    }

    /** Ruft alle Soldaten zurück, die {@code lender} diesem Mitglied unterstellt hat. */
    public static Groups.Result recall(ServerPlayer lender, UUID from) {
        MinecraftServer server = lender.level().getServer();
        Groups groups = Groups.of(server);
        int count = 0;
        for (Loan loan : List.copyOf(groups.loans.values())) {
            if (!loan.recalled() && loan.lender().equals(lender.getUUID()) && loan.borrower().equals(from)) {
                groups.loans.put(loan.soldier(), new Loan(loan.soldier(), loan.lender(), loan.borrower(), true));
                count++;
            }
        }
        if (count == 0) {
            return Groups.Result.no("none_lent");
        }
        groups.save(server);
        homeward(server);
        ServerPlayer borrower = server.getPlayerList().getPlayer(from);
        if (borrower != null) {
            borrower.sendSystemMessage(Component.translatable("group.kingdomsatwar.troops.gone", lender.getName(), count).withStyle(ChatFormatting.GRAY));
            GroupEvents.send(borrower);
        }
        GroupEvents.send(lender);
        return Groups.Result.ok("troops.recalled", count);
    }

    /** Verlässt jemand die Gruppe, kehren alle heim: die er verliehen hat und die ihm geliehen sind. */
    static void returnAll(MinecraftServer server, Groups groups, UUID player) {
        boolean any = false;
        for (Loan loan : List.copyOf(groups.loans.values())) {
            if (!loan.recalled() && (loan.lender().equals(player) || loan.borrower().equals(player))) {
                groups.loans.put(loan.soldier(), new Loan(loan.soldier(), loan.lender(), loan.borrower(), true));
                any = true;
            }
        }
        if (any) {
            homeward(server);
        }
    }

    /** Wer gerade geladen ist, erfährt es sofort. */
    private static void homeward(MinecraftServer server) {
        Groups groups = Groups.of(server);
        for (Loan loan : List.copyOf(groups.loans.values())) {
            if (!loan.recalled()) {
                continue;
            }
            for (ServerLevel level : server.getAllLevels()) {
                if (level.getEntity(loan.soldier()) instanceof SoldierEntity soldier) {
                    check(level, soldier);
                    break;
                }
            }
        }
    }

    /** Der verliehene Soldat fragt sich jede Sekunde, ob er noch gebraucht wird – sonst kehrt er zu seinem Herrn zurück. */
    public static void check(ServerLevel level, SoldierEntity soldier) {
        Groups groups = Groups.of(level.getServer());
        Loan loan = groups.loans.get(soldier.getUUID());
        if (loan == null || !loan.recalled()) {
            return;
        }
        groups.loans.remove(soldier.getUUID());
        groups.save(level.getServer());
        soldier.serve(loan.lender());
        ServerPlayer lord = level.getServer().getPlayerList().getPlayer(loan.lender());
        if (lord != null && lord.level() == level && lord.distanceToSqr(soldier) < 96.0 * 96.0) {
            soldier.setMode(SoldierEntity.MODE_FOLLOW, null);
        } else {
            // der Herr ist fern: warten, wo er steht
            soldier.setMode(SoldierEntity.MODE_HOLD, null);
        }
    }

    /**
     * Wer einen Geliehenen entlässt, schickt ihn zu seinem Herrn zurück (seit 1.1; vorher war der Soldat des Freundes samt Rüstzeug fort).
     * @return ob er überhaupt geliehen war
     */
    public static boolean sendHome(ServerLevel level, SoldierEntity soldier) {
        Groups groups = Groups.of(level.getServer());
        Loan loan = groups.loans.get(soldier.getUUID());
        if (loan == null) {
            return false;
        }
        groups.loans.put(loan.soldier(), new Loan(loan.soldier(), loan.lender(), loan.borrower(), true));
        check(level, soldier);
        return true;
    }

    /** Der Soldat ist gefallen oder entlassen: Die Leihe ist vorbei. */
    public static void ended(MinecraftServer server, UUID soldier) {
        Groups groups = Groups.of(server);
        if (groups.loans.remove(soldier) != null) {
            groups.save(server);
        }
    }

    public static @Nullable Loan loan(MinecraftServer server, UUID soldier) {
        return Groups.of(server).loans.get(soldier);
    }

    /** So viele Soldaten hat dieser Spieler verliehen, abzüglich der geliehenen – für die Größe seines Heeres. */
    public static int balance(MinecraftServer server, UUID player) {
        int balance = 0;
        for (Loan loan : Groups.of(server).loans.values()) {
            if (loan.lender().equals(player)) {
                balance++;
            } else if (loan.borrower().equals(player)) {
                balance--;
            }
        }
        return balance;
    }
}
