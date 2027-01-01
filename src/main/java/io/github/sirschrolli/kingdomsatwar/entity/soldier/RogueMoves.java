package io.github.sirschrolli.kingdomsatwar.entity.soldier;

import io.github.sirschrolli.kingdomsatwar.entity.realm.ruler.RulerTimes;
import io.github.sirschrolli.kingdomsatwar.registry.Adventures;
import java.util.List;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;

/** Wie Räuber und Piraten kämpfen (seit 2.0): geduckt und gemein – weite Hiebe, Schläge wie auf ein Holzscheit, und wer zu nah steht, bekommt ihre Stirn ins Gesicht. */
public final class RogueMoves {
    private static final List<String> AXE = List.of("hackt", "hieb", "hackt");
    private static final List<String> BLADE = List.of("hieb", "stich", "hieb", "hackt");
    private static final List<String> FIST = List.of("schlaegt");
    /** So nah muss sein Gegner stehen, damit er den Kopf benutzt (Blöcke). */
    private static final double HEADBUTT = 1.5;

    private RogueMoves() {}

    /** Seine Kampfart: die Schützen wie andere Schützen, alle anderen auf ihre eigene Art. */
    public static String kind(BanditEntity bandit) {
        return bandit.isArcher() ? "bow" : "raub";
    }

    static @Nullable String strike(BanditEntity bandit, double distance, RandomSource random) {
        List<String> from = bandit.isArcher() ? FIST : bandit.getMainHandItem().is(Items.IRON_AXE) ? AXE : BLADE;
        String name = !bandit.isArcher() && distance < HEADBUTT && random.nextInt(4) == 0 ? "kopfstoss" : from.get(random.nextInt(from.size()));
        RulerTimes.Table table = bandit.fencingTimes();
        return table.has(name) && table.get(name).at("hit").length > 0 ? name : null;
    }

    /** Welche Waffe des Kleiderschranks er hält: {@code null} die seiner Art, leer keine (dann liegt der Gegenstand selbst in seiner Hand, oder gar nichts). */
    public static @Nullable String weapon(BanditEntity bandit) {
        ItemStack held = bandit.getMainHandItem();
        if (held.is(Items.STONE_SWORD)) {
            return "wp_seax";
        }
        boolean own = bandit.isArcher() ? held.getItem() instanceof BowItem : held.is(Items.IRON_AXE) || held.is(Items.IRON_SWORD) || held.is(Adventures.CUTLASS.get());
        return own ? null : "";
    }
}
