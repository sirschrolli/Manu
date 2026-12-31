package io.github.sirschrolli.kingdomsatwar.datagen;

import io.github.sirschrolli.kingdomsatwar.registry.ModItems;

/** Texte der neuen Waffen von 2.0: Rapier, Kampfstab, Blasrohr, Donnerbüchse, Drachenknochen. */
final class HeroWeaponLang {
    private HeroWeaponLang() {}

    /** Je Zeile englisch und deutsch. */
    private static void gear(HeroLang.Text text, String id, String en, String de, String... lines) {
        text.add("item.kingdomsatwar." + id, en, de);
        lore(text, id, lines);
    }

    private static void lore(HeroLang.Text text, String id, String... lines) {
        for (int i = 0; i + 1 < lines.length; i += 2) {
            text.add(ModItems.loreKey(id, i / 2 + 1), lines[i], lines[i + 1]);
        }
    }

    static void register(HeroLang.Text text) {
        gear(text, "steel_rapier", "Steel Rapier", "Stahlrapier",
                "A slender blade, fast and long, but light", "Eine schmale Klinge, schnell und lang, aber leicht",
                "Use at the right moment to parry a blow", "Benutzen im richtigen Augenblick pariert einen Hieb",
                "After a parry the next thrust deals double damage", "Nach einer Parade trifft der nächste Stich doppelt");
        gear(text, "battle_staff", "Battle Staff", "Kampfstab",
                "Ash wood with caps of steel, held in both hands", "Eschenholz mit Kappen aus Stahl, mit beiden Händen geführt",
                "A full swing sweeps through everyone in front of you", "Ein voller Schlag fegt durch alle, die vor dir stehen",
                "Hold use to whirl it: projectiles bounce off, foes are pushed away", "Benutzen halten: Der Stab wirbelt, Geschosse prallen ab, Gegner werden weggestoßen");
        gear(text, "blowgun", "Blowgun", "Blasrohr",
                "Hold use, aim, release – nobody hears the shot", "Benutzen halten, zielen, loslassen – niemand hört den Schuss",
                "Shoots darts that hurt, poison or put to sleep", "Verschießt Pfeile, die verletzen, vergiften oder einschläfern");
        gear(text, "blunderbuss", "Blunderbuss", "Donnerbüchse",
                "Hold use to load it with a powder charge, use again to fire", "Benutzen halten lädt sie mit einer Schrotladung, nochmal benutzen schießt",
                "Devastating up close, weak at a distance", "Aus der Nähe verheerend, auf Abstand schwach",
                "Everyone hears it – even sleeping dragons. No use under water", "Jeder hört sie – auch schlafende Drachen. Unter Wasser zündet sie nicht");
        gear(text, "blow_dart", "Blow Dart", "Blaspfeil", "Ammunition for the blowgun", "Munition für das Blasrohr");
        gear(text, "poison_dart", "Poison Dart", "Giftpfeil", "For the blowgun: poisons for seven seconds", "Für das Blasrohr: vergiftet sieben Sekunden lang");
        gear(text, "sleep_dart", "Sleeping Dart", "Schlafpfeil",
                "For the blowgun: the victim sleeps until it is hit", "Für das Blasrohr: Der Getroffene schläft, bis ihn etwas trifft",
                "Big creatures sleep shorter, bosses not at all", "Große Wesen schlafen kürzer, Bosse gar nicht");
        gear(text, "powder_charge", "Powder Charge", "Schrotladung", "Powder and shot for the blunderbuss", "Pulver und Schrot für die Donnerbüchse");
        text.add("kingdomsatwar.configuration.armorBreaks", "Armour breaks visibly", "Rüstung bricht sichtbar");
        text.add("kingdomsatwar.configuration.armorBreaks.tooltip",
                "Foes lose shoulder pieces, helmet and shield in a fight, and the armour of players cracks as it wears out. For the eye only – protection stays the same.",
                "Gegner verlieren im Kampf Schulterstücke, Helm und Schild, und die Rüstung der Spieler bekommt Risse, je mehr sie verbraucht ist. Nur zum Ansehen – der Schutz bleibt gleich.");
        text.add("kingdomsatwar.configuration.slowMotion", "Slow motion when a boss falls", "Zeitlupe, wenn ein Boss fällt");
        text.add("kingdomsatwar.configuration.slowMotion.tooltip",
                "When a boss falls, time on your screen slows down for a moment. You cannot be hurt meanwhile.",
                "Fällt ein Boss, vergeht die Zeit auf deinem Bildschirm einen Augenblick lang langsamer. Solange kann dir nichts passieren.");
        text.add("message.kingdomsatwar.blunderbuss_empty", "No powder charge", "Keine Schrotladung");
        text.add("message.kingdomsatwar.blunderbuss_wet", "The powder is wet", "Das Pulver ist nass");
        text.add("effect.kingdomsatwar.slumber", "Slumber", "Schlummer");
        String heard = "subtitles.kingdomsatwar.item.";
        text.add(heard + "blunderbuss.fire", "Blunderbuss thunders", "Donnerbüchse kracht");
        text.add(heard + "blunderbuss.powder", "Powder trickles", "Pulver rieselt");
        text.add(heard + "blunderbuss.ram", "Ramrod thuds", "Ladestock stößt");
        text.add(heard + "blunderbuss.cock", "Hammer clicks", "Hahn rastet ein");
        text.add(heard + "blunderbuss.wet", "Wet powder fizzles", "Nasses Pulver zischt");
        text.add(heard + "blowgun.blow", "Blowgun puffs", "Blasrohr pustet");
        text.add(heard + "rapier.raise", "Blade whistles", "Klinge pfeift");
        text.add(heard + "rapier.parry", "Blow is parried", "Hieb wird pariert");
        text.add(heard + "rapier.riposte", "Riposte strikes home", "Gegenstoß sitzt");
        text.add(heard + "battle_staff.whirl", "Staff whirls", "Kampfstab wirbelt");
        text.add(heard + "battle_staff.deflect", "Projectile bounces off", "Geschoss prallt ab");
        text.add(heard + "armor.crack", "Armor cracks", "Rüstung bricht");
        text.add(heard + "armor.clatter", "Metal clatters", "Blech scheppert");
        text.add("entity.kingdomsatwar.blow_dart", "Blow Dart", "Blaspfeil");
        text.add("entity.kingdomsatwar.dragon_arrow", "Dragon Arrow", "Drachenpfeil");
        text.add("entity.kingdomsatwar.armor_debris", "Piece of Armor", "Rüstungsteil");

        dragon(text, "fire", "Fire", "Feuer",
                "Sets foes ablaze", "Setzt Gegner in Brand", "Burning foes take a quarter more damage", "Wer schon brennt, nimmt ein Viertel mehr Schaden");
        dragon(text, "ice", "Ice", "Eis",
                "Slows its victims", "Verlangsamt die Getroffenen", "The third hit in a row freezes them solid", "Der dritte Treffer in Folge friert sie ein");
        dragon(text, "lightning", "Lightning", "Blitz",
                "Every third hit leaps like lightning", "Jeder dritte Treffer springt über wie ein Blitz", "to up to two foes nearby", "auf bis zu zwei Gegner daneben");
        dragon(text, "nature", "Nature", "Natur",
                "Poisons its victims, vines hold the undead", "Vergiftet die Getroffenen, Untote halten Ranken fest", "Every hit heals you a little", "Jeder Treffer heilt dich ein wenig");
        dragon(text, "earth", "Earth", "Erd",
                "Dents armour for six seconds", "Verbeult Rüstungen sechs Sekunden lang", "and pushes foes back hard", "und stößt kräftig zurück");
        dragon(text, "water", "Water", "Wasser",
                "Washes foes away", "Spült Gegner fort", "Stronger in the rain, in water and against creatures of fire", "Stärker im Regen, im Wasser und gegen Wesen aus Feuer");
        lore(text, "dragon_bone", "From wild dragons and dragon bosses – weapons are made from it", "Von wilden Drachen und Drachenbossen – daraus macht man Waffen");
    }

    /** Knochen und die vier Waffen einer Drachenart; die Kraft der Klingen steht auch auf dem Bogen, nur mit seinen Pfeilen. */
    private static void dragon(HeroLang.Text text, String type, String en, String de, String... power) {
        text.add("item.kingdomsatwar." + type + "_dragon_bone", en + " Dragon Bone", de + "drachen-Knochen");
        text.add("item.kingdomsatwar." + type + "_dragonbone_sword", en + " Dragonbone Sword", de + "drachen-Schwert");
        text.add("item.kingdomsatwar." + type + "_dragonbone_axe", en + " Dragonbone Axe", de + "drachen-Axt");
        text.add("item.kingdomsatwar." + type + "_dragonbone_spear", en + " Dragonbone Spear", de + "drachen-Speer");
        text.add("item.kingdomsatwar." + type + "_dragonbone_bow", en + " Dragonbone Bow", de + "drachen-Bogen");
        lore(text, "dragonbone_" + type, power);
        lore(text, "dragonbone_bow_" + type, power);
    }
}
