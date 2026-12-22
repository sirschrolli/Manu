package io.github.sirschrolli.kingdomsatwar.story;

import io.github.sirschrolli.kingdomsatwar.config.ModServerConfig;
import io.github.sirschrolli.kingdomsatwar.story.StoryProgress.Flag;
import io.github.sirschrolli.kingdomsatwar.world.LairRecords;
import io.github.sirschrolli.kingdomsatwar.world.SealState;
import java.util.function.Predicate;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/**
 * Die Reihenfolge der Geschichte (seit 1.0 Beta 17): Jeder Abschnitt öffnet sich erst, wenn der davor geschafft ist.
 *
 * <ul>
 *   <li><b>Siegelkreis</b> – zählt erst, wenn das Königreich steht (Siedlung gegründet, erster Getreuer angeheuert);</li>
 *   <li><b>Drachen</b> – schlafen so fest, dass sie niemand wecken kann, bis der Siegelkreis gefunden ist;</li>
 *   <li><b>Tor und Schattenwelt</b> – öffnen sich ohnehin erst mit dem sechsten Splitter;</li>
 *   <li><b>Krone</b> – gekrönt wird nur, wer Nyxar besiegt hat (in {@code Coronation});</li>
 *   <li><b>Leere</b> – das Herz der Schatten gehorcht nur einem gekrönten Haupt;</li>
 *   <li><b>Abgrund</b> – der Riss und sein Schlüssel entstehen erst aus der Krone des Zerbrochenen Königs;</li>
 *   <li><b>Schöpfer</b> – sein Altar nimmt den Funken erst an, wenn der Weltenfresser gefallen ist.</li>
 * </ul>
 *
 * Wer in einem älteren Spielstand schon weiter ist, bleibt es: Jeder Abschnitt gilt als offen, sobald ein späterer erreicht wurde. Im
 * Kreativmodus gibt es keine Schranken, und ein Server kann sie abschalten ({@code storyInOrder}).
 */
public final class StoryGate {
    /** Die Abschnitte, die eine Schranke haben, und das Ziel, das sie öffnet. */
    public enum Step {
        /** Die sechs Drachen lassen sich wecken. */
        DRAGONS("dragons"),
        /** Das Herz der Schatten öffnet einen Riss in die Leere. */
        VOID("void"),
        /** Der Altar des Schöpfers nimmt den Funken an. */
        CREATOR("creator");

        private final String id;

        Step(String id) {
            this.id = id;
        }

        public String hintKey() {
            return "story.kingdomsatwar.gate." + this.id;
        }
    }

    private StoryGate() {}

    /** Ist dieser Abschnitt bei diesem Stand offen (reine Rechnung – auch für Spieltests)? */
    public static boolean open(Step step, Predicate<Flag> has, boolean sealBroken, int inserted, int defeated) {
        return switch (step) {
            case DRAGONS -> has.test(Flag.FOUND_CIRCLE) || sealBroken || inserted > 0 || defeated > 0;
            case VOID -> has.test(Flag.CROWNED) || has.test(Flag.ENTERED_VOID) || has.test(Flag.ENTERED_ABYSS) || has.test(Flag.KING_DEFEATED)
                    || has.test(Flag.EATER_DEFEATED) || has.test(Flag.CREATOR_DEFEATED);
            case CREATOR -> has.test(Flag.EATER_DEFEATED) || has.test(Flag.CREATOR_DEFEATED);
        };
    }

    /** Darf dieser Spieler schon? */
    public static boolean open(ServerPlayer player, Step step) {
        if (player.isCreative() || player.isSpectator() || !ModServerConfig.STORY_IN_ORDER.get()) {
            return true;
        }
        ServerLevel overworld = player.level().getServer().overworld();
        SealState seal = SealState.of(overworld);
        return open(step, flag -> Story.has(player, flag), seal.isBroken(), seal.insertedCount(), LairRecords.of(overworld).defeatedCount());
    }

    /** Wie {@link #open(ServerPlayer, Step)}; ist der Abschnitt noch zu, erfährt der Spieler, was vorher zu tun ist. */
    public static boolean pass(Player player, Step step) {
        if (!(player instanceof ServerPlayer server) || open(server, step)) {
            return true;
        }
        Moments.once(server, "gate_" + step.id);
        tell(server, step.hintKey());
        return false;
    }

    /** Ein Hinweis im Chat, damit man ihn nachlesen kann (beim ersten Mal sagt es außerdem der Erzähler). */
    static void tell(ServerPlayer player, String key) {
        Component chronicle = Component.keybind("key.kingdomsatwar.chronicle").withStyle(ChatFormatting.GOLD);
        player.sendSystemMessage(Component.translatable(key, chronicle).withStyle(ChatFormatting.LIGHT_PURPLE));
    }
}
