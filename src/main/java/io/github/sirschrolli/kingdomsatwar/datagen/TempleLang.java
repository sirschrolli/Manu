package io.github.sirschrolli.kingdomsatwar.datagen;

/** Texte des Fallentempels (3.3.0): die Fallen, die Symbolsteine, das Tempeltor, das goldene Idol, der rollende Felsen. */
final class TempleLang {
    private TempleLang() {}

    static void register(HeroLang.Text text) {
        text.add("block.kingdomsatwar.trap_plate", "Trap Plate", "Fallenplatte");
        text.add("lore.kingdomsatwar.trap_plate.1", "Looks like the floor – only a fine edge gives it away", "Sieht aus wie der Boden – nur ein feiner Rand verrät sie");
        text.add("lore.kingdomsatwar.trap_plate.2", "Springs dart walls and boulder traps within 6 blocks", "Löst Pfeilwände und Felsenfallen im Umkreis von 6 Blöcken aus");

        text.add("block.kingdomsatwar.dart_wall", "Dart Wall", "Pfeilwand");
        text.add("lore.kingdomsatwar.dart_wall.1", "Shoots poisoned darts across the passage", "Schießt Giftpfeile quer über den Gang");
        text.add("lore.kingdomsatwar.dart_wall.2", "Sprung by a trap plate or by redstone", "Ausgelöst von einer Fallenplatte oder von Redstone");

        text.add("block.kingdomsatwar.brittle_tile", "Brittle Tile", "Bröckelplatte");
        text.add("lore.kingdomsatwar.brittle_tile.1", "Breaks away a moment after you step on it", "Bricht einen Augenblick, nachdem man darauf tritt, weg");
        text.add("lore.kingdomsatwar.brittle_tile.2", "Back in place after ten seconds", "Liegt nach zehn Sekunden wieder da");

        text.add("block.kingdomsatwar.boulder_trap", "Boulder Trap", "Felsenfalle");
        text.add("lore.kingdomsatwar.boulder_trap.1", "Drops a boulder that rolls the way it faces", "Lässt einen Felsen fallen, der in ihre Richtung rollt");
        text.add("lore.kingdomsatwar.boulder_trap.2", "Ready again after thirty seconds", "Nach dreißig Sekunden wieder bereit");

        text.add("block.kingdomsatwar.pendulum", "Pendulum Blade", "Pendelbeil");
        text.add("lore.kingdomsatwar.pendulum.1", "Swings across the passage below the ceiling", "Schwingt unter der Decke quer über den Gang");
        text.add("lore.kingdomsatwar.pendulum.2", "Stands still while powered by redstone", "Steht still, solange Redstone-Strom anliegt");

        text.add("block.kingdomsatwar.symbol_stone", "Symbol Stone", "Symbolstein");
        text.add("block.kingdomsatwar.temple_door", "Temple Door", "Tempeltor");

        text.add("block.kingdomsatwar.golden_idol", "Golden Idol", "Goldenes Idol");
        text.add("lore.kingdomsatwar.golden_idol.1", "Taken from the altar of a trap temple", "Vom Altar eines Fallentempels genommen");
        text.add("lore.kingdomsatwar.golden_idol.2", "Whoever lifts it wakes the temple", "Wer es hebt, weckt den Tempel");

        text.add("entity.kingdomsatwar.rolling_boulder", "Rolling Boulder", "Rollender Felsen");
        text.add("death.attack.kingdomsatwar.rolling_boulder", "%1$s was crushed by a rolling boulder", "%1$s wurde von einem rollenden Felsen zermalmt");
        text.add("death.attack.kingdomsatwar.rolling_boulder.player", "%1$s was crushed by a rolling boulder while fleeing %2$s",
                "%1$s wurde auf der Flucht vor %2$s von einem rollenden Felsen zermalmt");
        text.add("temple.kingdomsatwar.awakens", "The temple trembles – run!", "Der Tempel erbebt – lauf!");

        // seit 3.3.3: Treibsand, und der Bann der Wüste (Fallentempel und Sandgrab)
        text.add("block.kingdomsatwar.quicksand", "Quicksand", "Treibsand");
        text.add("lore.kingdomsatwar.quicksand.1", "Looks like sand – but it stirs, ever so slowly", "Sieht aus wie Sand – doch er regt sich, ganz langsam");
        text.add("lore.kingdomsatwar.quicksand.2", "Whoever stands still sinks; jump to fight your way up", "Wer stehen bleibt, versinkt; springen, um sich herauszukämpfen");
        String m = "message.kingdomsatwar.desert_ward.";
        text.add(m + "no_break", "The old stones of the desert do not yield.", "Die alten Steine der Wüste geben nicht nach.");
        text.add(m + "no_place", "Nothing you build holds here – only torches.", "Hier hält nichts, was du baust – nur Fackeln.");
        text.add("death.attack.kingdomsatwar.quicksand", "%1$s was swallowed by quicksand", "%1$s wurde vom Treibsand verschluckt");
        text.add("death.attack.kingdomsatwar.quicksand.player", "%1$s was swallowed by quicksand while fleeing %2$s",
                "%1$s wurde auf der Flucht vor %2$s vom Treibsand verschluckt");
        // seit 3.3.7: der Morast der Sümpfe
        text.add("block.kingdomsatwar.quagmire", "Quagmire", "Morast");
        text.add("block.kingdomsatwar.drift_sand", "Drift Sand", "Flugsand");
        text.add("lore.kingdomsatwar.quagmire.1", "Wet black mud with a dull sheen – now and then a bubble rises",
                "Nasser, schwarzer Schlamm mit mattem Glanz – hin und wieder steigt eine Blase auf");
        text.add("lore.kingdomsatwar.quagmire.2", "Whoever stands still sinks; jump to fight your way up",
                "Wer stehen bleibt, versinkt; springen, um sich herauszukämpfen");
        text.add("death.attack.kingdomsatwar.quagmire", "%1$s sank into the quagmire", "%1$s versank im Morast");
        text.add("death.attack.kingdomsatwar.quagmire.player", "%1$s sank into the quagmire while fleeing %2$s",
                "%1$s versank auf der Flucht vor %2$s im Morast");
    }
}
