package io.github.sirschrolli.kingdomsatwar.entity.soldier;

import io.github.sirschrolli.kingdomsatwar.entity.realm.ruler.RulerTimes;
import io.github.sirschrolli.kingdomsatwar.entity.realm.troop.TroopTimes;
import io.github.sirschrolli.kingdomsatwar.registry.Camps;
import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import io.github.sirschrolli.kingdomsatwar.registry.ModTags;
import io.github.sirschrolli.kingdomsatwar.knight.KnightLance;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;

/**
 * Wie die eigenen Soldaten kämpfen (seit 2.0): mit denselben Bewegungen wie die Truppen der Reiche, passend zu dem, was sie in der Hand halten. Server und Spiel fragen hier beide nach, damit
 * ein Hieb dann trifft, wenn die Klinge ankommt.
 */
public final class SoldierMoves {
    /** Je Kampfart die Hiebe, aus denen er wählt (je mit einem Treffer). */
    private static final List<String> SWORD = List.of("oberhau", "stich", "oberhau", "drehhau", "konter");
    private static final List<String> SHIELD = List.of("oberhau", "stich", "schildstoss", "drehhau", "konter");
    private static final List<String> LONG = List.of("unterhau", "unterhau");
    private static final List<String> GREAT = List.of("rundhieb", "unterhau", "knieholz");
    private static final List<String> HALBERD = List.of("rundhieb", "stoss", "knieholz", "stielstoss");
    private static final List<String> PIKE = List.of("stoss", "stoss_hoch", "stoss");
    private static final List<String> RIDER = List.of("lanzenstoss", "hochstoss");
    private static final List<String> BUTT = List.of("kolben");
    private static final List<String> FIST = List.of("schlaegt");

    private SoldierMoves() {}

    /** Seine Kampfart (Name der Bewegungen in {@link TroopTimes}). */
    public static String kind(SoldierEntity soldier) {
        if (soldier.parade() == SoldierEntity.PARADE_BANNER && !soldier.isPassenger()) {
            return "banner";                                                                 // im Triumphzug trägt er das Banner oder schlägt die Trommel
        }
        if (soldier.parade() == SoldierEntity.PARADE_DRUM && !soldier.isPassenger()) {
            return "drum";
        }
        ItemStack weapon = soldier.getMainHandItem();
        if (soldier.isPassenger()) {
            return weapon.getItem() instanceof BowItem ? "riderbow" : "rider";
        }
        if (weapon.getItem() instanceof CrossbowItem) {
            return "xbow";
        }
        if (weapon.getItem() instanceof BowItem) {
            return "bow";
        }
        if (soldier.getSoldierType() == SoldierType.FIELD_SURGEON && !weapon.is(ItemTags.SWORDS) && !weapon.is(ItemTags.AXES) && !weapon.is(ItemTags.SPEARS)) {
            return "heal";
        }
        if (weapon.is(ModTags.Items.MOVES_GREAT) || weapon.is(ModTags.Items.MOVES_HAMMER) || weapon.is(ModTags.Items.MOVES_SCYTHE)) {
            return "great";
        }
        if (weapon.is(ItemTags.SPEARS) || KnightLance.is(weapon) || weapon.is(Items.TRIDENT)) {
            return "pike";
        }
        if (weapon.is(ModTags.Items.MOVES_POLE) || weapon.is(ModTags.Items.MOVES_STAFF)) {
            return "halberd";
        }
        return "sword";
    }

    public static boolean shielded(SoldierEntity soldier) {
        return soldier.getOffhandItem().has(DataComponents.BLOCKS_ATTACKS);
    }

    /** Führt er die Waffe, die seine Art von Haus aus trägt? Dann zeigt das Modell sie selbst. */
    public static boolean standard(SoldierEntity soldier) {
        ItemStack weapon = soldier.getMainHandItem();
        return switch (soldier.getSoldierType()) {
            case SWORDSMAN, SHIELDBEARER -> weapon.is(Items.IRON_SWORD);
            case KNIGHT, CAPTAIN -> weapon.is(ModItems.STEEL_SWORD.get());
            case MAN_AT_ARMS -> weapon.is(Items.MACE);
            case SPEARMAN -> weapon.is(Items.IRON_SPEAR);
            case LANCER -> KnightLance.is(weapon);
            case ENGINEER -> weapon.is(Items.IRON_AXE);
            case FIELD_SURGEON -> weapon.is(Camps.BANDAGE.get());
            case ARCHER -> weapon.getItem() instanceof BowItem;
            case CROSSBOWMAN -> weapon.getItem() instanceof CrossbowItem;
        };
    }

    public static RulerTimes.Table times(SoldierEntity soldier) {
        return TroopTimes.of(kind(soldier));
    }

    /** Sein nächster Hieb ({@code null}: Diese Kampfart kennt keinen). */
    static @Nullable String strike(SoldierEntity soldier, double distance, RandomSource random) {
        List<String> from = switch (kind(soldier)) {
            case "sword" -> shielded(soldier) ? SHIELD : SWORD;
            case "long" -> LONG;
            case "great" -> GREAT;
            case "halberd" -> HALBERD;
            case "pike" -> distance < 1.7 ? List.of("schaftstoss") : PIKE;
            case "rider" -> RIDER;
            case "xbow" -> BUTT;
            case "bow", "heal" -> FIST;
            default -> List.of();
        };
        RulerTimes.Table table = times(soldier);
        String name = from.isEmpty() ? null : from.get(random.nextInt(from.size()));
        return name != null && table.has(name) && table.get(name).at("hit").length > 0 ? name : null;
    }
}
