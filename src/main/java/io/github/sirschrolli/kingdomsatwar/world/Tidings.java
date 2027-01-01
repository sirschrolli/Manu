package io.github.sirschrolli.kingdomsatwar.world;

import io.github.sirschrolli.kingdomsatwar.config.ModServerConfig;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * Was in der Welt geschieht, geschieht still (seit 2.0): Weder Bosse noch Ereignisse – Blutmond, Finsternis, Feste, Jahrmärkte, Vulkane, Schlachten der Reiche … – werden im Chat oder
 * mit großen Titeln angekündigt. Es bleiben der Alarm, wenn die eigene Siedlung angegriffen wird, und der Name eines Bosses, wenn der Kampf beginnt. Wer es anders mag, schaltet die
 * Ansagen in den Servereinstellungen wieder ein ({@link ModServerConfig#ANNOUNCEMENTS}).
 */
public final class Tidings {
    private Tidings() {}

    /** Werden Bosse und Ereignisse angekündigt? */
    public static boolean told() {
        return ModServerConfig.SPEC.isLoaded() && ModServerConfig.ANNOUNCEMENTS.get();
    }

    /** Eine Ansage im Chat (oder eben nicht). */
    public static void chat(ServerPlayer player, Component text) {
        if (told()) {
            player.sendSystemMessage(text);
        }
    }

    /** Eine Ansage über der Schnellleiste (oder eben nicht). */
    public static void overlay(ServerPlayer player, Component text) {
        if (told()) {
            player.sendOverlayMessage(text);
        }
    }
}
