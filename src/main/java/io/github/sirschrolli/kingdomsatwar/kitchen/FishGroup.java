package io.github.sirschrolli.kingdomsatwar.kitchen;

import io.github.sirschrolli.kingdomsatwar.fishing.FishItem;
import io.github.sirschrolli.kingdomsatwar.fishing.FishSpecies;
import io.github.sirschrolli.kingdomsatwar.fishing.Habitat;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;

/**
 * Die Fische in der Küche (1.0 Beta 9): Ein Rezept verlangt keine bestimmte Art, sondern einen Fisch einer Gruppe – nach seinem
 * Lebensraum (Süßwasser, Höhle, Meer, Urmeer, Tiefsee, Lava, End &amp; Leere, Schatten, Feen, Abgrund), dazu die
 * Meeresfrüchte (Krebse, Muscheln, Tintenfische, Seeigel … aus allen Wassern), irgendein Fisch oder ein legendärer. Die
 * Legenden zählen zu dem Wasser, in dem sie leben. Je seltener der Fisch, desto besser gelingt das Gericht
 * ({@link DishQuality#fishBonus}). Der Kugelfisch ist giftig und kommt nicht in den Topf.
 */
public enum FishGroup {
    FRESHWATER,
    CAVE,
    SEA,
    PRIMAL,
    DEEP,
    LAVA,
    END,
    SHADOW,
    FAE,
    ABYSS,
    /** Meeresfrüchte: über den Namen der Art erkannt (aus jedem Wasser). */
    SHELLFISH,
    /** Irgendein Fisch (außer dem Kugelfisch). */
    ANY,
    /** Ein legendärer Fisch. */
    LEGENDARY;

    /** Woran man Meeresfrüchte erkennt: das Ende ihres Namens. */
    private static final List<String> SHELLFISH_NAMES = List.of("shrimp", "prawn", "crab", "clam", "oyster", "mussel", "scallop", "lobster",
            "crayfish", "krill", "stomatopod", "limpet", "squid", "octopus", "cuttlefish", "urchin", "sea_cucumber", "whelk", "abalone",
            "nautilus", "ammonite");

    private static final Map<FishGroup, List<Item>> SAMPLES = new EnumMap<>(FishGroup.class);

    public String key() {
        return this.name().toLowerCase(Locale.ROOT);
    }

    /** „Süßwasserfisch“, „Meeresfrüchte“, „ein legendärer Fisch“ … */
    public String translationKey() {
        return "kitchen.kingdomsatwar.fish." + this.key();
    }

    /** Eine Gruppe nach dem Lebensraum (keine der drei besonderen)? */
    public boolean habitat() {
        return this.ordinal() <= ABYSS.ordinal();
    }

    /** Gehört die Art in diese Gruppe? */
    public boolean test(FishSpecies species) {
        if (species == FishSpecies.PUFFERFISH) {
            return false;
        }
        return switch (this) {
            case SHELLFISH -> shellfish(species);
            case ANY -> true;
            case LEGENDARY -> species.rarity() == FishSpecies.Rarity.LEGENDARY;
            default -> habitatOf(species) == this;
        };
    }

    /** Taugt dieser Gegenstand für die Gruppe (ein roher Fisch der Gruppe)? */
    public boolean test(ItemStack stack) {
        FishSpecies species = species(stack);
        return species != null && this.test(species);
    }

    /** Die Gruppe nach dem Lebensraum ({@code null}: der Kugelfisch). */
    public static @Nullable FishGroup habitatOf(FishSpecies species) {
        if (species == FishSpecies.PUFFERFISH) {
            return null;
        }
        FishSpecies.Chapter chapter = species.chapter();
        if (chapter == FishSpecies.Chapter.LEGENDS) {
            // die fünfzehn Legenden: nach dem Wasser, in dem sie leben
            return byHabitat(species);
        }
        return switch (chapter) {
            case RIVERS -> FRESHWATER;
            case CAVES -> CAVE;
            case SEA -> primal(species) ? PRIMAL : SEA;
            case DEEP -> DEEP;
            case NETHER -> LAVA;
            case END -> END;
            case SHADOW -> SHADOW;
            case FAE -> FAE;
            case ABYSS -> ABYSS;
            case LEGENDS -> byHabitat(species);
        };
    }

    private static boolean primal(FishSpecies species) {
        String biome = species.biome();
        return biome != null && biome.startsWith("kingdomsatwar:urmeer");
    }

    private static FishGroup byHabitat(FishSpecies species) {
        var habitats = species.habitats();
        if (habitats.contains(Habitat.FAE)) {
            return FAE;
        }
        if (habitats.contains(Habitat.SHADOW)) {
            return SHADOW;
        }
        if (habitats.contains(Habitat.ABYSS)) {
            return ABYSS;
        }
        if (species.ofLava()) {
            return LAVA;
        }
        if (habitats.contains(Habitat.END) || habitats.contains(Habitat.VOID)) {
            return END;
        }
        if (habitats.contains(Habitat.DEEP)) {
            return DEEP;
        }
        if (habitats.contains(Habitat.CAVE) || habitats.contains(Habitat.SCULK)) {
            return CAVE;
        }
        if (habitats.contains(Habitat.SALT) || habitats.contains(Habitat.SALT_WARM) || habitats.contains(Habitat.SALT_COLD)) {
            return SEA;
        }
        return FRESHWATER;
    }

    /** Eine Meeresfrucht? (Krebs, Garnele, Muschel, Tintenfisch, Seeigel …) */
    public static boolean shellfish(FishSpecies species) {
        String id = species.id();
        for (String name : SHELLFISH_NAMES) {
            if (id.equals(name) || id.endsWith("_" + name)) {
                return true;
            }
        }
        return false;
    }

    /** Die Art eines rohen Fischs (auch Kabeljau, Lachs und Tropenfisch von Minecraft), sonst {@code null}. */
    public static @Nullable FishSpecies species(ItemStack stack) {
        if (stack.isEmpty()) {
            return null;
        }
        Item item = stack.getItem();
        if (item instanceof FishItem fish) {
            return fish.species();
        }
        if (item == Items.COD) {
            return FishSpecies.COD;
        }
        if (item == Items.SALMON) {
            return FishSpecies.SALMON;
        }
        if (item == Items.TROPICAL_FISH) {
            return FishSpecies.TROPICAL_FISH;
        }
        return null;
    }

    /** Die Gruppen einer Art, wie sie am Fisch stehen: ihr Wasser, und Meeresfrüchte, wenn sie eine ist. */
    public static List<FishGroup> of(FishSpecies species) {
        List<FishGroup> groups = new ArrayList<>(2);
        FishGroup habitat = habitatOf(species);
        if (habitat != null) {
            groups.add(habitat);
        }
        if (habitat != null && shellfish(species)) {
            groups.add(SHELLFISH);
        }
        return groups;
    }

    /** Ein paar Fische der Gruppe zum Zeigen im Rezept (die gewöhnlichsten zuerst; höchstens zwölf). */
    public List<Item> samples() {
        synchronized (SAMPLES) {
            return SAMPLES.computeIfAbsent(this, group -> {
                List<Item> list = new ArrayList<>();
                for (FishSpecies.Rarity rarity : FishSpecies.Rarity.values()) {
                    for (FishSpecies species : FishSpecies.values()) {
                        if (list.size() >= 12) {
                            return List.copyOf(list);
                        }
                        if (species.rarity() == rarity && group.test(species) && (group == LEGENDARY || rarity != FishSpecies.Rarity.LEGENDARY)) {
                            list.add(species.item());
                        }
                    }
                }
                return List.copyOf(list);
            });
        }
    }
}
