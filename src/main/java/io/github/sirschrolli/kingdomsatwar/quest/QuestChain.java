package io.github.sirschrolli.kingdomsatwar.quest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.registry.Adventures;
import io.github.sirschrolli.kingdomsatwar.registry.Minerals;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.levelgen.structure.Structure;
import org.jspecify.annotations.Nullable;

/**
 * Die Questreihen (seit 3.1.0): Geschichten in Kapiteln beim Gildenherold, jede Reihe nur einmal. Ein Kapitel baut auf dem vorigen
 * auf – man folgt einer Spur, stellt eine Bande, hält Totenwache, bezwingt einen Mini-Boss oder bringt etwas zurück. Der Lohn kommt
 * kapitelweise und karg; erst das letzte Kapitel bringt etwas mehr (bei der Reihe der Meister ein Schmuckstück).
 *
 * @param tier wie die Aufträge: 1 von Anfang an, 2 ab Heldenstufe {@value QuestTemplate#TIER_2_LEVEL}, 3 ab {@value QuestTemplate#TIER_3_LEVEL}
 * @param coins, experience, reputation der Lohn am Ende (zum Lohn des letzten Kapitels)
 * @param bonus am Ende obendrein ein Schmuckstück
 */
public enum QuestChain {
    CARAVAN("caravan", 1, () -> Adventures.CARAVAN_CASKET.get(), 54, 250, 10, false, List.of(
            Chapter.site("trail", 9, 60),
            Chapter.gang("gang", 18, 120),
            Chapter.bring("casket", () -> Adventures.CARAVAN_CASKET.get(), 1, 0, 0))),
    CRYPT("crypt", 2, () -> Items.SKELETON_SKULL, 81, 500, 16, false, List.of(
            Chapter.hunt("vigil", QuestTarget.UNDEAD, 15, 18, 200),
            Chapter.slay("crypt_king", () -> ModEntities.CRYPT_KING.get(), "crypt", 27, 300),
            Chapter.report("rest"))),
    MASTERS("masters", 3, () -> Minerals.MITHRIL_INGOT.get(), 135, 1000, 24, true, List.of(
            Chapter.bring("steel", () -> Minerals.MITHRIL_INGOT.get(), 6, 27, 300),
            Chapter.slay("rune_warden", () -> ModEntities.RUNE_WARDEN.get(), "dwarf_hall", 54, 500),
            Chapter.slay("brood_mother", () -> ModEntities.BROOD_MOTHER.get(), "brood_grotto", 54, 500),
            Chapter.report("master")));

    /** Was ein Kapitel verlangt. */
    public enum Kind {
        /** Eine Spur finden: an den Ort gehen (er entsteht erst, wenn jemand in die Nähe kommt). */
        SITE,
        /** Eine Bande stellen: ihren Hauptmann besiegen (ihr Lager liegt ein Stück weiter). */
        GANG,
        /** Etwas zum Gildenherold bringen. */
        BRING,
        /** Wesen erlegen (wie ein Jagdauftrag). */
        HUNT,
        /** Einen bestimmten Gegner bezwingen (der Herold nennt das nächste Bauwerk, in dem er haust). */
        SLAY,
        /** Zum Gildenherold zurückkehren und berichten. */
        REPORT
    }

    /**
     * Ein Kapitel: was verlangt ist ({@code kind}, wie viel, welcher Gegenstand, welche Beute, welcher Gegner und in welchem Bauwerk er
     * haust) und der Lohn dafür (Bronze und Heldenerfahrung).
     */
    public record Chapter(String id, Kind kind, int amount, @Nullable Supplier<? extends ItemLike> item, @Nullable QuestTarget target,
                          @Nullable Supplier<? extends EntityType<?>> foe, @Nullable String structure, int coins, int experience) {
        static Chapter site(String id, int coins, int experience) {
            return new Chapter(id, Kind.SITE, 1, null, null, null, null, coins, experience);
        }

        static Chapter gang(String id, int coins, int experience) {
            return new Chapter(id, Kind.GANG, 1, null, null, null, null, coins, experience);
        }

        static Chapter bring(String id, Supplier<? extends ItemLike> item, int amount, int coins, int experience) {
            return new Chapter(id, Kind.BRING, amount, item, null, null, null, coins, experience);
        }

        static Chapter hunt(String id, QuestTarget target, int amount, int coins, int experience) {
            return new Chapter(id, Kind.HUNT, amount, null, target, null, null, coins, experience);
        }

        static Chapter slay(String id, Supplier<? extends EntityType<?>> foe, String structure, int coins, int experience) {
            return new Chapter(id, Kind.SLAY, 1, null, null, foe, structure, coins, experience);
        }

        static Chapter report(String id) {
            return new Chapter(id, Kind.REPORT, 1, null, null, null, null, 0, 0);
        }

        /** Ist es am Gildenherold abzugeben (Bringen, Berichten)? Die anderen erfüllen sich draußen. */
        public boolean atHerald() {
            return this.kind == Kind.BRING || this.kind == Kind.REPORT;
        }

        /** Das Bauwerk, in dem der Gegner haust (oder null). */
        public @Nullable ResourceKey<Structure> lair() {
            return this.structure == null ? null : ResourceKey.create(Registries.STRUCTURE, KingdomsAtWar.id(this.structure));
        }
    }

    private final String id;
    private final int tier;
    private final Supplier<? extends ItemLike> icon;
    private final int coins;
    private final int experience;
    private final int reputation;
    private final boolean bonus;
    private final List<Chapter> chapters;

    QuestChain(String id, int tier, Supplier<? extends ItemLike> icon, int coins, int experience, int reputation, boolean bonus,
               List<Chapter> chapters) {
        this.id = id;
        this.tier = tier;
        this.icon = icon;
        this.coins = coins;
        this.experience = experience;
        this.reputation = reputation;
        this.bonus = bonus;
        this.chapters = chapters;
    }

    public String id() {
        return this.id;
    }

    public int tier() {
        return this.tier;
    }

    public ItemStack icon() {
        return new ItemStack(this.icon.get());
    }

    public int coins() {
        return this.coins;
    }

    public int experience() {
        return this.experience;
    }

    public int reputation() {
        return this.reputation;
    }

    public boolean bonus() {
        return this.bonus;
    }

    public List<Chapter> chapters() {
        return this.chapters;
    }

    public Chapter chapter(int index) {
        return this.chapters.get(Math.max(0, Math.min(index, this.chapters.size() - 1)));
    }

    /** Ab welcher Heldenstufe man sie beginnen kann. */
    public int level() {
        return this.tier >= 3 ? QuestTemplate.TIER_3_LEVEL : this.tier == 2 ? QuestTemplate.TIER_2_LEVEL : 0;
    }

    public String key() {
        return "quest.kingdomsatwar.chain." + this.id;
    }

    public String chapterKey(int index) {
        return this.key() + "." + this.chapter(index).id();
    }

    public static @Nullable QuestChain byId(String id) {
        for (QuestChain chain : values()) {
            if (chain.id.equals(id)) {
                return chain;
            }
        }
        return null;
    }
}
