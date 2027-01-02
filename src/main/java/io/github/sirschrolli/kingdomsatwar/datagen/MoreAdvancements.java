package io.github.sirschrolli.kingdomsatwar.datagen;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.advancement.Catalogue;
import io.github.sirschrolli.kingdomsatwar.advancement.Catalogue.Entry;
import io.github.sirschrolli.kingdomsatwar.advancement.Catalogue.Goal;
import io.github.sirschrolli.kingdomsatwar.advancement.Catalogue.Group;
import io.github.sirschrolli.kingdomsatwar.advancement.Catalogue.Tab;
import io.github.sirschrolli.kingdomsatwar.advancement.Catalogue.Words;
import io.github.sirschrolli.kingdomsatwar.advancement.Where;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.triggers.Criterion;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.world.item.ItemStackTemplate;

/**
 * Die Fortschritte des {@link Catalogue} (seit 1.0 Beta 17): acht Reiter mit Gruppen. Die Bedingungen der meisten treten nie von selbst
 * ein – der {@code Collector} vergibt sie; nur Zähmen, Züchten und Reiten meldet Minecraft. Im Chat meldet sich keiner von selbst.
 */
final class MoreAdvancements {
    private MoreAdvancements() {}

    static void generate(ModAdvancements source, BootstrapContext<Advancement> output) {
        for (Tab tab : Catalogue.tabs()) {
            Entry first = tab.root();
            AdvancementHolder root = Advancement.Builder.advancement()
                    .rootDisplay(icon(first), first.title().component(first.key() + ".title"), first.description().component(first.key() + ".description"),
                            KingdomsAtWar.id("gui/advancements/backgrounds/" + tab.background()), first.type(), false, false, false)
                    .addCriterion("tick", ModAdvancements.tick())
                    .save(output, first.identifier().toString());
            Advancement.Builder complete = builder(tab.complete(), root);
            for (Group group : tab.groups()) {
                if (!group.optional()) {
                    complete.addCriterion(group.head().name(), ModAdvancements.granted());
                }
                Advancement.Builder head = builder(group.head(), root);
                for (Entry entry : group.entries()) {
                    head.addCriterion(entry.name(), ModAdvancements.granted());
                }
                AdvancementHolder parent = head.save(output, group.head().identifier().toString());
                for (Entry entry : group.entries()) {
                    builder(entry, parent).addCriterion("done", criterion(source, entry.goal())).save(output, entry.identifier().toString());
                }
            }
            complete.save(output, tab.complete().identifier().toString());
        }
    }

    private static ItemStackTemplate icon(Entry entry) {
        return new ItemStackTemplate(entry.icon().get().asItem());
    }

    private static Advancement.Builder builder(Entry entry, AdvancementHolder parent) {
        return Advancement.Builder.advancement().parent(parent).display(icon(entry), entry.title().component(entry.key() + ".title"),
                entry.description().component(entry.key() + ".description"), entry.type(), true, false, false);
    }

    private static Criterion<?> criterion(ModAdvancements source, Goal goal) {
        return switch (goal) {
            case Goal.Tame tame -> source.tamed(tame.type());
            case Goal.Ride ride -> source.rides(ride.type());
            case Goal.Breed breed -> source.bred(breed.type());
            default -> ModAdvancements.granted();
        };
    }

    // =====================================================================================
    // Texte
    // =====================================================================================

    static void lang(HeroLang.Text text) {
        patterns(text);
        for (Where where : Where.values()) {
            text.add(where.key(), where.en, where.de);
        }
        Set<String> written = new HashSet<>();
        for (Entry entry : Catalogue.index().entries()) {
            own(text, written, entry.key() + ".title", entry.title());
            own(text, written, entry.key() + ".description", entry.description());
        }
        text.add("message.kingdomsatwar.advancements.caught_up", "You have already reached %s of the new advancements. Press %s to see them.",
                "%s der neuen Fortschritte hast du schon erreicht. Drücke %s, um sie dir anzusehen.");
        text.add("toast.kingdomsatwar.advancements.more", "%s more advancements", "%s weitere Fortschritte");
        text.add("toast.kingdomsatwar.advancements.more.hint", "Press %s to see them", "Mit %s ansehen");
        text.add("gui.kingdomsatwar.advancements.caption", "%s  %s/%s", "%s  %s/%s");
    }

    private static void own(HeroLang.Text text, Set<String> written, String key, Words words) {
        if (words.pattern() == null && words.en() != null && words.de() != null && written.add(key)) {
            text.add(key, words.en(), words.de());
        }
    }

    private static void pattern(HeroLang.Text text, String key, String en, String de) {
        text.add("advancements.kingdomsatwar." + key, en, de);
    }

    /** Sätze, die für viele gelten. */
    private static void patterns(HeroLang.Text text) {
        // Bestiarium
        pattern(text, "seen.title", "Spotted: %s", "Gesichtet: %s");
        pattern(text, "seen.description", "See this creature up close. Where to find it: %s", "Sieh dieses Wesen aus der Nähe. Zu finden: %s");
        pattern(text, "met.title", "Met: %s", "Begegnet: %s");
        pattern(text, "met.description", "Make their acquaintance. Where to find them: %s", "Mach ihre Bekanntschaft. Zu finden: %s");
        pattern(text, "faced.title", "Face to Face: %s", "Auge in Auge: %s");
        pattern(text, "faced.description", "Stand before this boss. Where to find it: %s", "Steh diesem Boss gegenüber. Zu finden: %s");
        pattern(text, "awaits.title", "Face to Face: %s", "Auge in Auge: %s");
        pattern(text, "awaits.description", "Stand before this boss. It waits here: %s", "Steh diesem Boss gegenüber. Er wartet hier: %s");
        pattern(text, "tame.title", "Tamed: %s", "Gezähmt: %s");
        pattern(text, "tame.description", "Win its trust. It likes: %s", "Gewinne sein Vertrauen. Es mag: %s");
        pattern(text, "tame.break_in", "Climb on and stay on until it stops throwing you off", "Steig auf und bleib oben, bis es dich nicht mehr abwirft");
        pattern(text, "breed.title", "Offspring: %s", "Nachwuchs: %s");
        pattern(text, "breed.description", "Raise young of these animals. They like: %s", "Sorg für Nachwuchs. Diese Tiere mögen: %s");
        pattern(text, "ride.title", "In the Saddle: %s", "Aufgesessen: %s");
        pattern(text, "ride.description", "Ride this animal", "Reite auf diesem Tier");
        // Die Jagd
        pattern(text, "kill.title", "Defeated: %s", "Bezwungen: %s");
        pattern(text, "kill.description", "Defeat this foe. Where to find it: %s", "Besiege diesen Gegner. Zu finden: %s");
        pattern(text, "hunter1.title", "Hunter: %s", "Jäger: %s");
        pattern(text, "hunter2.title", "Master Hunter: %s", "Meisterjäger: %s");
        pattern(text, "hunter3.title", "Legend of the Hunt: %s", "Legende der Jagd: %s");
        pattern(text, "hunter.description", "Defeat %s of them", "Besiege %s davon");
        // Entdecker
        pattern(text, "land.title", "Travelled: %s", "Bereist: %s");
        pattern(text, "land.description", "Set foot in this landscape", "Betritt diese Landschaft");
        pattern(text, "land.lies", "Set foot in this landscape. It lies %s", "Betritt diese Landschaft. Sie liegt %s");
        pattern(text, "land.dungeon", "Step through the maw of a dungeon into this place", "Tritt durch den Schlund eines Dungeons an diesen Ort");
        pattern(text, "place.title", "Discovered: %s", "Entdeckt: %s");
        pattern(text, "place.description", "Find this place. It lies %s", "Finde diesen Ort. Er liegt %s");
        // Waffenkammer
        pattern(text, "own.title", "Owned: %s", "Im Besitz: %s");
        pattern(text, "own.metal", "Smelt it, refine it or craft it", "Schmilz es, veredle es oder stell es her");
        pattern(text, "own.weapon", "Forge this weapon or win it", "Schmiede diese Waffe oder erbeute sie");
        pattern(text, "own.gear", "Craft it or find it on your journeys", "Stell es her oder finde es auf deinen Reisen");
        pattern(text, "own.rune", "Carve it yourself or find it in the halls of the dwarves", "Ritz ihn selbst oder finde ihn in den Hallen der Zwerge");
        pattern(text, "own.relic", "Craft it from the rarest treasures of all worlds", "Fertige es aus den seltensten Schätzen aller Welten");
        pattern(text, "own.travel", "Craft it, buy it or find it along the way", "Stell es her, kauf es oder finde es unterwegs");
        pattern(text, "own.tool", "Craft this tool or find it", "Stell dieses Werkzeug her oder finde es");
        pattern(text, "own.engine", "Build it for your army", "Bau es für dein Heer");
        pattern(text, "find.title", "Found: %s", "Gefunden: %s");
        pattern(text, "find.description", "Find it %s", "Zu finden %s");
        pattern(text, "trophy.title", "Trophy: %s", "Trophäe: %s");
        pattern(text, "trophy.description", "Dropped by: %s", "Beute von: %s");
        pattern(text, "suit.description", "Wear all four pieces of this armour at the same time. One of them: %s",
                "Trage alle vier Teile dieser Rüstung zugleich. Dazu gehört: %s");
        pattern(text, "mine.title", "Mined: %s", "Abgebaut: %s");
        pattern(text, "mine.description", "Mine this ore. It lies %s", "Bau dieses Erz ab. Es liegt %s");
        pattern(text, "jewel.title", "Jewel: %s", "Schmuckstück: %s");
        pattern(text, "jewel.crafted", "Craft this piece of jewellery", "Stell dieses Schmuckstück her");
        pattern(text, "jewel.relic", "An old relic. Archaeologists know more about it", "Ein altes Relikt. Archäologen wissen mehr darüber");
        pattern(text, "jewel.dungeon", "It lies in the chests of the dungeons", "Es liegt in den Truhen der Dungeons");
        pattern(text, "jewel.found", "Find it in the chests of this world", "Finde es in den Truhen der Welt");
        pattern(text, "jewel.found_in", "Find it %s", "Zu finden %s");
        pattern(text, "jewel.boss", "One of the bosses guards it", "Einer der Bosse hütet es");
        pattern(text, "jewel.merchant", "Travelling merchants sell it", "Reisende Händler verkaufen es");
        pattern(text, "jewel.thieves", "The leader of the thieves' guild wears it", "Die Anführerin der Diebesgilde trägt ihn");
        pattern(text, "enchanted.title", "Enchantment: %s", "Verzauberung: %s");
        pattern(text, "enchanted.description", "Own something with this enchantment, a book is enough. Where to find it: %s",
                "Besitze etwas mit dieser Verzauberung, ein Buch genügt. Zu finden: %s");
        // Küche
        pattern(text, "eat.title", "Tasted: %s", "Gekostet: %s");
        pattern(text, "eat.description", "Eat it", "Iss es");
        pattern(text, "drink.title", "Sipped: %s", "Probiert: %s");
        pattern(text, "drink.description", "Drink it", "Trink es");
        pattern(text, "dish.description", "Taste this dish. Made at: %s", "Koste dieses Gericht. Zubereitet am: %s");
        pattern(text, "harvest.title", "Harvested: %s", "Geerntet: %s");
        pattern(text, "harvest.description", "Get hold of it. It grows %s", "Ernte es. Zu finden %s");
        // Angler
        pattern(text, "fish.water", "Catch a fish that lives here: %s", "Fang einen Fisch, der hier lebt: %s");
        pattern(text, "fish.chapter1.title", "Opened Chapter: %s", "Aufgeschlagen: %s");
        pattern(text, "fish.chapter2.title", "Well-Read: %s", "Belesen: %s");
        pattern(text, "fish.chapter.first", "Catch a fish from this chapter of the fish book: %s", "Fang einen Fisch aus diesem Kapitel des Fischbuchs: %s");
        pattern(text, "fish.chapter.description", "Catch %s different kinds of fish from this chapter of the fish book: %s",
                "Fang %s verschiedene Fischarten aus diesem Kapitel des Fischbuchs: %s");
        pattern(text, "fish.rarity.first", "Catch a fish of this rarity: %s", "Fang einen Fisch dieser Seltenheit: %s");
        pattern(text, "fish.rarity.description", "Catch %s different kinds of fish of this rarity: %s", "Fang %s verschiedene Fischarten dieser Seltenheit: %s");
        // Siedlung
        pattern(text, "build.description", "Have this building in your settlement: %s", "Hab diesen Bau in deiner Siedlung: %s");
        pattern(text, "citizen.description", "Have a resident with this trade: %s", "Hab einen Bewohner mit diesem Beruf: %s");
        pattern(text, "soldier.title", "In Your Service: %s", "In deinen Diensten: %s");
        pattern(text, "soldier.description", "Lead a soldier of this kind", "Führe einen solchen Soldaten an");
        // Meilensteine
        pattern(text, "story.title", "Chapter Reached: %s", "Kapitel erreicht: %s");
        pattern(text, "story.description", "Follow the story to this chapter", "Folge der Geschichte bis zu diesem Kapitel");
        pattern(text, "branch.description", "Complete this branch of the talent tree: %s", "Vollende diesen Ast des Talentbaums: %s");
        pattern(text, "spell.title", "Learned: %s", "Gelernt: %s");
        pattern(text, "spell.description", "Teach this spell to your staff", "Bring deinem Stab diesen Zauber bei");
        pattern(text, "staff.title", "Mastery: %s", "Meisterschaft: %s");
        pattern(text, "staff.description", "Lead an Aetherit Staff to this rank: %s", "Bring einen Aetherit-Stab auf diesen Rang: %s");
    }
}
