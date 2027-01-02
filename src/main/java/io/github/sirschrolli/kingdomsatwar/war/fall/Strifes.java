package io.github.sirschrolli.kingdomsatwar.war.fall;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.war.Goodwill;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.RealmState;
import io.github.sirschrolli.kingdomsatwar.war.RulerHead;
import io.github.sirschrolli.kingdomsatwar.war.WarPlans;
import io.github.sirschrolli.kingdomsatwar.war.feud.Feud;
import io.github.sirschrolli.kingdomsatwar.war.feud.Feuds;
import io.github.sirschrolli.kingdomsatwar.war.leaguer.Leaguers;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.Nullable;

/**
 * Der Streit um den Thron (seit 2.0): Hat ein Reich allen {@link Hold Halt} verloren, sammelt ein Anwärter seine Leute und fordert den Herrscher vor dessen eigener Burg zur Schlacht. Beide schicken
 * Boten und werben um Hilfe (es ist eine {@link Feud Fehde} wie jede andere, nur entscheidet eine einzige Schlacht). Siegt der Anwärter, ist das alte Reich Geschichte ({@link Successions#fall}), und er
 * hält Einzug ({@link Takeover}); siegt der Herrscher, steht es wieder fester als zuvor.
 */
public final class Strifes {
    /** Wie das neue Reich (oder der gerettete Herrscher) zu dem steht, der ihm half oder gegen ihn kämpfte. */
    private static final int FRIEND = 58;
    private static final int WELL = 15;
    private static final int SAVIOUR = 45;
    private static final int TRAITOR = -65;

    private Strifes() {}

    /** Die Schlacht um diesen Thron ({@code null}: Dort streitet niemand). */
    public static @Nullable Feud of(ServerLevel level, Realm realm) {
        for (Feud feud : Feuds.all(level)) {
            if (feud.civil() && feud.involves(realm)) {
                return feud;
            }
        }
        return null;
    }

    public static boolean torn(ServerLevel level, Realm realm) {
        return of(level, realm) != null;
    }

    /** Wer allen Halt verloren hat, zerbricht – sobald nichts anderes mehr im Gange ist und jemand in der Gegend ist, der es erleben kann. */
    static void watch(ServerLevel level) {
        Successions.Book book = Successions.book(level);
        if (book.hold.values().stream().noneMatch(hold -> hold <= 0)) {
            return;
        }
        List<Realm> here = Hold.around(level);
        for (Map.Entry<Realm, Integer> entry : List.copyOf(book.hold.entrySet())) {
            if (entry.getValue() <= 0 && here.contains(entry.getKey()) && ready(level, entry.getKey())) {
                begin(level, entry.getKey());
            }
        }
    }

    /** Kann dieses Reich gerade zerbrechen? (Eine Burg, die noch niemand gesehen hat, eine eroberte, und eine, um die schon gekämpft wird, nicht.) */
    public static boolean ready(ServerLevel level, Realm realm) {
        RealmState state = RealmState.of(level);
        return !realm.great() && !Successions.gone(realm) && state.castle(realm) != null && !state.isConquered(realm) && !state.isLordFallen(realm) && !WarPlans.busy(level, realm)
                && Leaguers.of(level, realm) == null && Feuds.all(level).stream().noneMatch(feud -> feud.involves(realm)) && !Successions.book(level).enters.containsKey(realm);
    }

    /** Der Anwärter greift nach dem Thron. {@code null}: Dort ist kein Platz für eine Schlacht. */
    public static @Nullable Feud begin(ServerLevel level, Realm old) {
        Realm pretender = Successions.pretender(level, old);
        int cause = Hold.trouble(level, old).ordinal();
        Feud feud = Feuds.civil(level, pretender, old, cause);
        if (feud == null) {
            // (ringsum nur Wasser und Berge: Dann geht es für diesmal noch gut)
            Hold.set(level, old, Hold.SAVED, Hold.Cause.of(cause));
            return null;
        }
        KingdomsAtWar.LOGGER.info("[Thronstreit] {} greift nach dem Thron von {} ({})", pretender.id(), old.id(), Hold.Cause.of(cause).id());
        return feud;
    }

    /** Die Schlacht ist geschlagen ({@code winner}: 1 der Anwärter, −1 der Herrscher); {@code near}: wer davon erfährt. */
    public static void decided(ServerLevel level, Feud feud, int winner, List<ServerPlayer> near) {
        Realm pretender = feud.a();
        Realm old = feud.b();
        Component text;
        if (winner > 0) {
            text = Component.translatable("fall.kingdomsatwar.fallen", old.shortName(), RulerHead.first(pretender).name(), pretender.shortName());
            Successions.fall(level, old, pretender, feud.cause() - Feud.CIVIL);
        } else {
            text = Component.translatable("fall.kingdomsatwar.held", RealmState.of(level).ruler(old), pretender.shortName(), old.shortName());
            Hold.set(level, old, Hold.SAVED, Hold.Cause.of(feud.cause() - Feud.CIVIL));
        }
        for (ServerPlayer player : near) {
            player.sendSystemMessage(text.copy().withStyle(ChatFormatting.GOLD));
        }
        Realm rules = winner > 0 ? pretender : old;
        for (Map.Entry<UUID, Integer> entry : feud.sides().entrySet()) {
            ServerPlayer player = level.getServer().getPlayerList().getPlayer(entry.getKey());
            if (entry.getValue() == 0) {
                continue;
            }
            if (entry.getValue() == winner) {
                boolean fought = feud.helped(entry.getKey()) > 0;
                Goodwill.set(level, rules, entry.getKey(), Math.max(Goodwill.of(level, rules, entry.getKey()), 0) + (fought ? winner > 0 ? FRIEND : SAVIOUR : WELL));
                if (fought) {
                    Feuds.owe(level, rules, entry.getKey());
                    if (player != null) {
                        player.sendSystemMessage(Component.translatable("fall.kingdomsatwar.thanks", rules.shortName()).withStyle(ChatFormatting.GREEN));
                        Achievements.grant(player, winner > 0 ? "kingdoms/usurper" : "kingdoms/loyal");
                    }
                }
            } else {
                Goodwill.set(level, rules, entry.getKey(), Math.min(Goodwill.of(level, rules, entry.getKey()), 0) + TRAITOR);
                if (player != null) {
                    player.sendSystemMessage(Component.translatable("fall.kingdomsatwar.grudge", rules.shortName()).withStyle(ChatFormatting.RED));
                }
            }
        }
    }
}
