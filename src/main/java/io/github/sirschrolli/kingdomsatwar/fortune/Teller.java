package io.github.sirschrolli.kingdomsatwar.fortune;

import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.player.Player;

/** Wer die Karten legen kann (seit 2.0): die {@link FortuneTellerEntity Wahrsagerin} in ihrem Zelt draußen im Land und die auf dem Jahrmarkt. */
public interface Teller {
    /** Ihr Name. */
    MutableComponent title();

    /** Ein Kopfschütteln: Er hat heute schon gezogen oder kann nicht zahlen. */
    void refuse(Player player);

    /** Sie legt die Karten aus. */
    void greet(Player player);

    /** Die Karte ist gezogen. */
    void reading(Player player, TarotCard card);
}
