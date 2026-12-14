package io.github.sirschrolli.kingdomsatwar.datagen;

/** Texte des Pfeilmachers (3.7.5): die vier Pfeile, die Blutung und wie man an ihr stirbt. */
final class FletchingLang {
    private FletchingLang() {}

    static void register(HeroLang.Text text) {
        text.add("item.kingdomsatwar.steel_arrow", "Steel Arrow", "Stahlpfeil");
        text.add("item.kingdomsatwar.silver_arrow", "Silver Arrow", "Silberpfeil");
        text.add("item.kingdomsatwar.barbed_arrow", "Barbed Arrow", "Widerhakenpfeil");
        text.add("item.kingdomsatwar.fire_arrow", "Fire Arrow", "Brandpfeil");
        text.add("lore.kingdomsatwar.steel_arrow.1", "A slender steel point – strikes harder", "Schlanke Spitze aus Stahl – trifft härter");
        text.add("lore.kingdomsatwar.silver_arrow.1", "Strikes the undead, werebeasts and shadow creatures twice as hard",
                "Trifft Untote, Werwesen und Schattenwesen doppelt so hart");
        text.add("lore.kingdomsatwar.barbed_arrow.1", "Barbed point – the target bleeds", "Spitze mit Widerhaken – das Ziel blutet");
        text.add("lore.kingdomsatwar.fire_arrow.1", "Burning tow and pitch – sets the target and all around it ablaze",
                "Brennendes Werg und Pech – setzt das Ziel und alles daneben in Brand");
        text.add("entity.kingdomsatwar.crafted_arrow", "Arrow", "Pfeil");
        text.add("effect.kingdomsatwar.bleeding", "Bleeding", "Blutung");
        text.add("death.attack.kingdomsatwar.bleeding", "%1$s bled to death", "%1$s ist verblutet");
        text.add("death.attack.kingdomsatwar.bleeding.player", "%1$s bled to death fighting %2$s", "%1$s ist im Kampf gegen %2$s verblutet");
    }
}
