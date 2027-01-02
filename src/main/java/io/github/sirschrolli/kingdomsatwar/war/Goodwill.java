package io.github.sirschrolli.kingdomsatwar.war;

import java.util.Locale;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;

/**
 * Wie gern ein Reich einen Spieler hat (seit 2.0, mit dem Hofball): eine Zahl von −100 bis 100, die jeden Tag um eins verblasst. Sie macht Verträge billiger oder teurer, hält Freunde davon ab,
 * sich einem Feldzug gegen ihn anzuschließen, und wer ihm herzlich zugetan ist, verbündet sich ohne Bedenkzeit und schickt mehr Leute.
 */
public final class Goodwill {
    public static final int MOST = 100;
    /** Je Punkt wird es so viel billiger (Prozent); nie mehr als {@link #CHEAPEST}, und wer einen nicht leiden kann, verlangt höchstens {@link #DEAREST} mehr. */
    private static final double PER_POINT = 0.5;
    private static final int CHEAPEST = 40;
    private static final int DEAREST = 30;
    /** So viele Krieger schickt ein Freund mehr. */
    public static final int MORE_AID = 2;

    public enum Mood {
        ANGRY(-MOST, ChatFormatting.RED), COOL(-39, ChatFormatting.GRAY), POLITE(-9, ChatFormatting.WHITE), FRIENDLY(20, ChatFormatting.GREEN), WARM(50, ChatFormatting.GOLD);

        /** Ab so viel Wohlwollen. */
        public final int from;
        private final ChatFormatting color;

        Mood(int from, ChatFormatting color) {
            this.from = from;
            this.color = color;
        }

        public Component displayName() {
            return Component.translatable("goodwill.kingdomsatwar." + this.name().toLowerCase(Locale.ROOT)).withStyle(this.color);
        }
    }

    private Goodwill() {}

    private static ServerLevel home(ServerLevel level) {
        return level.getServer().overworld();
    }

    /** So viel ist es heute (mit jedem Tag verblasst es, im Guten wie im Bösen). */
    public static int of(ServerLevel level, Realm realm, UUID player) {
        RealmState.Pact pact = RealmState.of(home(level)).pactIfPresent(realm, player);
        if (pact == null || pact.goodwill() == 0) {
            return 0;
        }
        return after(pact.goodwill(), PlayerRealms.day(level.getServer()) - pact.goodwillDay());
    }

    /** Was nach so vielen Tagen davon übrig ist. */
    public static int after(int goodwill, long days) {
        int left = (int) Math.max(0L, Math.abs(goodwill) - Math.max(0L, days));
        return goodwill < 0 ? -left : left;
    }

    public static void add(ServerLevel level, Realm realm, UUID player, int by) {
        set(level, realm, player, of(level, realm, player) + by);
    }

    public static void set(ServerLevel level, Realm realm, UUID player, int value) {
        ServerLevel home = home(level);
        RealmState state = RealmState.of(home);
        state.pact(realm, player).setGoodwill(Mth.clamp(value, -MOST, MOST), PlayerRealms.day(level.getServer()));
        state.save(home);
    }

    public static Mood mood(int value) {
        Mood out = Mood.ANGRY;
        for (Mood mood : Mood.values()) {
            if (value >= mood.from) {
                out = mood;
            }
        }
        return out;
    }

    public static Mood mood(ServerLevel level, Realm realm, UUID player) {
        return mood(of(level, realm, player));
    }

    /** Ist das Reich ihm wenigstens freundlich gesinnt? */
    public static boolean friendly(ServerLevel level, Realm realm, UUID player) {
        return of(level, realm, player) >= Mood.FRIENDLY.from;
    }

    public static boolean warm(ServerLevel level, Realm realm, UUID player) {
        return of(level, realm, player) >= Mood.WARM.from;
    }

    /** So viel billiger (oder teurer, dann negativ) ist es für ihn in den Dörfern dieses Reichs, in Prozent. */
    public static int discount(ServerLevel level, Realm realm, UUID player) {
        return switch (mood(level, realm, player)) {
            case WARM -> 10;
            case FRIENDLY -> 5;
            case POLITE -> 0;
            case COOL -> -6;
            case ANGRY -> -15;
        };
    }

    /** Was ein Vertrag ihn kostet, wenn er sonst {@code price} kostet. */
    public static int price(ServerLevel level, Realm realm, UUID player, int price) {
        double percent = Math.clamp(of(level, realm, player) * PER_POINT, -DEAREST, CHEAPEST);
        return (int) Math.round(price * (1.0 - percent / 100.0));
    }
}
