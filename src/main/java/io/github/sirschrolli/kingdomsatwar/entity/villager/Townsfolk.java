package io.github.sirschrolli.kingdomsatwar.entity.villager;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * Jemand aus dem Alltag – Bürger, Dorfbewohner, Händler, Pilger … (seit 2.0): was der Zeichner über ihn wissen muss, um ihm die Kleider seines Berufs anzuziehen und ihn
 * seine Arbeit tun zu lassen ({@code client.renderer.ruler.CivilRenderer}). Wer was trägt und womit arbeitet, steht in {@code assets/kingdomsatwar/troop/civil.json}.
 */
public interface Townsfolk {
    /** Seine Aufmachung, meist sein Beruf. */
    String trade();

    boolean isFeminine();

    default boolean isWorking() {
        return false;
    }

    /** Was er bei der Arbeit in der Hand hält: Statt dieses Gegenstands führt er das Gerät seines Berufs. */
    default ItemStack tradeItem() {
        return ItemStack.EMPTY;
    }

    /** Blass, mit glühenden Augen und dunklen Kleidern. */
    default boolean isVampire() {
        return false;
    }

    /** Im Aufruhr schüttelt er sein Werkzeug über dem Kopf und schlägt damit zu. */
    default boolean isRebel() {
        return false;
    }

    /** Besiegt: Er kniet mit erhobenen Händen. */
    default boolean hasSurrendered() {
        return false;
    }

    /** Was er sich am Feierabend zum Essen oder Trinken in die Hand nimmt (leer: nichts mehr; {@link Seating}). */
    default void treat(ItemStack stack) {}

    /** Sitzt er auf einem Stuhl, weil er will? Sonst steht er wieder auf (nach dem Laden der Welt weiß er nicht mehr, warum er dort saß). */
    default boolean seated() {
        return true;
    }

    /** Der Stuhl, auf dem er sitzt oder zu dem er unterwegs ist ({@code null}: keiner) – den nimmt ihm niemand weg. */
    default @Nullable BlockPos claimed() {
        return null;
    }

    /** Gesten, die der Server auslösen kann ({@link #act()}). */
    java.util.List<String> ACTS = java.util.List.of("-", "verneigt", "nickt", "lacht", "redet_a", "redet_b", "redet_c", "kratzt", "winkt", "schaut", "blaest", "knickst", "speit_feuer",
            "stoesst_an", "bietet_an", "fordert_auf", "staunt", "riecht");
    int ACT_BITS = 5;

    /** Die letzte Geste, die er machen sollte: unten {@link #ACT_BITS} Bits die Nummer in {@link #ACTS}, darüber ein Zähler (0: noch keine). Sie gilt auch in einer besonderen Haltung. */
    default int act() {
        return 0;
    }

    /** Eine Haltung, die allem anderen vorgeht ({@code null}: keine); Bewegungen in tools/entitygen/rulers/truppen_alltag.py. */
    default @Nullable String posture() {
        return null;
    }
}
