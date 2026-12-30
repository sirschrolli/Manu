package io.github.sirschrolli.kingdomsatwar.entity.mind;

import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * Was die Monster im laufenden Kampf über einen Spieler lernen (seit 2.0): Wer dreimal kurz hintereinander denselben Kniff anwendet, dem kommen sie auf die
 * Schliche und stellen sich darauf ein. Ist der Kampf vorbei, haben sie es vergessen. Sie lernen nur auszuweichen; ihre Schläge werden davon nicht härter und
 * ihre Haut nicht dicker.
 */
public final class Habits {
    /** Ein Kniff, den sie durchschauen können. */
    public enum Trick {
        /** Pfeile, Bolzen, Speere: Sie laufen im Zickzack und springen zur Seite. */
        ARROWS,
        /** Schläge aus dem Sprung: Sie weichen zurück, sobald er springt. */
        LEAPS,
        /** Zauber: Sie springen zur Seite. */
        SPELLS,
        /** Der Schild: Sie schlagen ihn beiseite. */
        SHIELD
    }

    /** So oft muss er es tun … */
    public static final int LESSON = 3;
    /** … mit höchstens so viel Pause dazwischen (Ticks) … */
    static final int PAUSE = 240;
    /** … und so lange nach dem letzten Mal wissen sie es noch. */
    static final int REMEMBER = 1200;

    private final int[] count = new int[Trick.values().length];
    private final long[] last = new long[Trick.values().length];
    private final boolean[] known = new boolean[Trick.values().length];

    /** Er hat es wieder getan. {@code true}: Eben haben sie es durchschaut. */
    boolean saw(ServerPlayer player, Trick trick, long now) {
        int i = trick.ordinal();
        if (now - this.last[i] > (this.known[i] ? REMEMBER : PAUSE)) {
            this.count[i] = 0;
            this.known[i] = false;
        }
        // mehrere Treffer im selben Augenblick (ein Schuss durch eine ganze Reihe) zählen einmal
        if (now - this.last[i] < 5 && this.count[i] > 0) {
            return false;
        }
        this.last[i] = now;
        if (++this.count[i] < LESSON || this.known[i]) {
            return false;
        }
        this.known[i] = true;
        player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.mind." + trick.name().toLowerCase(Locale.ROOT)).withStyle(ChatFormatting.GOLD));
        return true;
    }

    /** Haben sie ihn durchschaut? */
    public boolean knows(Trick trick, long now) {
        int i = trick.ordinal();
        return this.known[i] && now - this.last[i] <= REMEMBER;
    }

    /** Tests und Vorführungen: Sie wissen es schon. */
    public void teach(Trick trick, long now) {
        this.known[trick.ordinal()] = true;
        this.count[trick.ordinal()] = LESSON;
        this.last[trick.ordinal()] = now;
    }

    /** Der Kampf ist vorbei. */
    void forget() {
        for (int i = 0; i < this.count.length; i++) {
            this.count[i] = 0;
            this.known[i] = false;
        }
    }
}
