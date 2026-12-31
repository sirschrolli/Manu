package io.github.sirschrolli.kingdomsatwar.datagen;

import io.github.sirschrolli.kingdomsatwar.dragon.DragonBreed;
import io.github.sirschrolli.kingdomsatwar.dragon.DragonCharacter;
import io.github.sirschrolli.kingdomsatwar.dragon.DragonType;
import io.github.sirschrolli.kingdomsatwar.entity.dragon.wild.WildNames;

/** Texte der wilden Drachen (seit 2.0): ihre Namen und Beinamen, was man hört und sieht, wenn sie erwachen. */
final class WildDragonLang {
    private WildDragonLang() {}

    private static void names(WarLang.Text text, DragonBreed breed, String... pairs) {
        if (pairs.length != WildNames.NAMES) {
            throw new IllegalStateException("Namen für " + breed + ": " + pairs.length);
        }
        for (int i = 0; i < pairs.length; i++) {
            String[] p = pairs[i].split("/");
            text.add(WildNames.nameKey(breed, i), p[0], p[1]);
        }
    }

    private static void epithet(WarLang.Text text, DragonCharacter character, String english, String german) {
        text.add(WildNames.epithetKey(character), english, german);
    }

    static void register(WarLang.Text text) {
        text.add("dragon.kingdomsatwar.wild.full", "%s %s", "%s %s");
        names(text, DragonBreed.FIRE, "Ashfang/Aschzahn", "Emberwing/Glutschwinge", "Sootmaw/Rußrachen", "Brandscar/Brandnarbe", "Sparkeye/Funkenauge",
                "Tinderclaw/Zunderkralle", "Cinderbrow/Schlackenstirn", "Smoketongue/Rauchzunge");
        names(text, DragonBreed.ICE, "Frosthorn/Frosthorn", "Rimewing/Reifschwinge", "Icefang/Eiszahn", "Snowmaw/Schneerachen", "Paleeye/Blassauge",
                "Glacierback/Gletscherrücken", "Hailclaw/Hagelkralle", "Wintersong/Wintersang");
        names(text, DragonBreed.LIGHTNING, "Thunderclaw/Donnerkralle", "Stormwing/Sturmschwinge", "Flashfang/Blitzzahn", "Cloudmaw/Wolkenrachen", "Galehorn/Böenhorn",
                "Rumblethroat/Grollkehle", "Skyscar/Himmelsnarbe", "Squalleye/Wetterauge");
        names(text, DragonBreed.NATURE, "Mossback/Moosrücken", "Thornwing/Dornschwinge", "Barkfang/Borkenzahn", "Rootclaw/Wurzelkralle", "Fernmane/Farnmähne",
                "Leafeye/Laubauge", "Mirethroat/Moderkehle", "Antlerbrow/Geweihstirn");
        names(text, DragonBreed.EARTH, "Stonemaw/Steinrachen", "Gravelback/Geröllrücken", "Flintfang/Flintzahn", "Dustwing/Staubschwinge", "Clayclaw/Lehmkralle",
                "Orehide/Erzhaut", "Cragbrow/Klippenstirn", "Rumbletail/Bebenschweif");
        names(text, DragonBreed.WATER, "Tidewing/Flutschwinge", "Kelpmane/Tangmähne", "Reeffang/Riffzahn", "Foamthroat/Gischtkehle", "Deepeye/Tiefenauge",
                "Brineclaw/Salzkralle", "Surgeback/Brandungsrücken", "Shellbrow/Muschelstirn");
        names(text, DragonBreed.CRYSTAL, "Shardwing/Splitterschwinge", "Glimmereye/Funkelauge", "Prismfang/Prismenzahn", "Facethorn/Schliffhorn", "Violetmaw/Veilchenrachen",
                "Quartzback/Quarzrücken", "Chimetail/Klingschweif", "Clearthroat/Klarkehle");
        names(text, DragonBreed.BONE, "Hollowmaw/Hohlrachen", "Gravewing/Grabschwinge", "Paleribs/Bleichrippe", "Soulfang/Seelenzahn", "Duskskull/Dämmerschädel",
                "Oldbone/Altgebein", "Cryptclaw/Gruftkralle", "Nightsocket/Nachtauge");
        names(text, DragonBreed.PYGMY, "Thimble/Fingerhut", "Pinclaw/Nadelkralle", "Buzzwing/Schwirrflügel", "Beadeye/Perlenauge", "Snaptail/Schnappschweif",
                "Twigfang/Zweigzahn", "Pipthroat/Pieptkehle", "Mossling/Mooswicht");
        names(text, DragonBreed.TWIN, "Ashfrost/Aschefrost", "Twinmaw/Zwillingsrachen", "Halfblaze/Halbglut", "Doublefang/Doppelzahn", "Forkneck/Gabelhals",
                "Burnchill/Brandfrost", "Twoscorn/Zwiezorn", "Smokesnow/Rauchschnee");
        epithet(text, DragonCharacter.BRAVE, "the Bold", "der Kühne");
        epithet(text, DragonCharacter.GENTLE, "the Quiet", "der Stille");
        epithet(text, DragonCharacter.PLAYFUL, "the Sly", "der Listige");
        epithet(text, DragonCharacter.LAZY, "the Slothful", "der Träge");
        epithet(text, DragonCharacter.GREEDY, "the Greedy", "der Gierige");
        epithet(text, DragonCharacter.PROUD, "the Proud", "der Stolze");
        epithet(text, DragonCharacter.WATCHFUL, "the Sleepless", "der Schlaflose");
        epithet(text, DragonCharacter.FIERCE, "the Grim", "der Grimmige");

        for (DragonType type : DragonType.values()) {
            text.add("boss.kingdomsatwar.wild_" + type.id() + ".named", "%s", "%s");
        }
        // was der Erzähler dazu meint
        text.add("story.kingdomsatwar.narration.boss_wild_fire", "The gold is still warm. So is he.", "Das Gold ist noch warm. Er auch.");
        text.add("story.kingdomsatwar.narration.boss_wild_ice", "The cold in here is breathing.", "Die Kälte hier drin atmet.");
        text.add("story.kingdomsatwar.narration.boss_wild_lightning", "First the light. Then the thunder. Then him.", "Erst das Licht. Dann der Donner. Dann er.");
        text.add("story.kingdomsatwar.narration.boss_wild_nature", "The moss has just opened its eyes.", "Das Moos hat eben die Augen aufgeschlagen.");
        text.add("story.kingdomsatwar.narration.boss_wild_earth", "Someone has stepped on his favourite coin.", "Da ist wohl jemand auf seine liebste Münze getreten.");
        text.add("story.kingdomsatwar.narration.boss_wild_water", "There was a puddle here a moment ago. Now there are teeth.", "Eben war hier noch eine Pfütze. Jetzt sind da Zähne.");
        text.add("message.kingdomsatwar.wild_stirs", "%s stirs in his sleep …", "%s regt sich im Schlaf …");
        text.add("message.kingdomsatwar.wild_wakes", "%s is awake!", "%s ist erwacht!");
        text.add("message.kingdomsatwar.wild_grips", "%s has you in his claws! %s: break free", "%s hat dich in den Klauen! %s: losreißen");
        text.add("message.kingdomsatwar.wild_slain", "%s has fallen. His hoard is yours.", "%s ist gefallen. Sein Hort gehört dir.");
        text.add("message.kingdomsatwar.wild_rival", "%s challenges %s for his crag!", "%s macht %s sein Revier streitig!");
        text.add("message.kingdomsatwar.wild_raid", "A shadow falls on the roofs: %s is coming!", "Ein Schatten fällt auf die Dächer: %s kommt!");
        text.add("message.kingdomsatwar.wild_repelled", "%s has had enough and flees. The people will not forget this.", "%s hat genug und flieht. Das vergessen dir die Leute nicht.");
        text.add("message.kingdomsatwar.dragon_grapple", "Locked claw in claw! Tap %s to help your dragon", "Kralle in Kralle! Drück schnell %s, um deinem Drachen zu helfen");
        text.add("block.kingdomsatwar.coin_pile", "Coin Pile", "Münzhaufen");
        text.add("lore.kingdomsatwar.coin_pile.1", "Clinks at every step", "Klirrt bei jedem Schritt");
        text.add("block.kingdomsatwar.wild_lair_core", "Crag Core", "Drachenfelskern");
    }
}
