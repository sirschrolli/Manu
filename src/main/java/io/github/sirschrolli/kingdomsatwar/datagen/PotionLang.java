package io.github.sirschrolli.kingdomsatwar.datagen;

/** Texte der Tränke von 2.0: die Zustände und die Tränke (Trank, Wurftrank, Verweiltrank, Pfeil). */
final class PotionLang {
    private PotionLang() {}

    private static void potion(HeroLang.Text text, String name, String effectEn, String effectDe, String ofEn, String ofDe, String descEn, String descDe) {
        text.add("effect.kingdomsatwar." + name, effectEn, effectDe);
        text.add("effect.kingdomsatwar." + name + ".description", descEn, descDe);
        String key = ".effect.kingdomsatwar." + name;
        text.add("item.minecraft.potion" + key, "Potion of " + ofEn, "Trank " + ofDe);
        text.add("item.minecraft.splash_potion" + key, "Splash Potion of " + ofEn, "Wurftrank " + ofDe);
        text.add("item.minecraft.lingering_potion" + key, "Lingering Potion of " + ofEn, "Verweiltrank " + ofDe);
        text.add("item.minecraft.tipped_arrow" + key, "Arrow of " + ofEn, "Pfeil " + ofDe);
    }

    static void register(HeroLang.Text text) {
        potion(text, "deep_breath", "Deep Breath", "Tiefenatem", "Deep Breath", "des Tiefenatems",
                "Longer breath, mining and swimming underwater as on land", "Länger Luft, unter Wasser abbauen und schwimmen wie an Land");
        potion(text, "stone_skin", "Stone Skin", "Steinhaut", "Stone Skin", "der Steinhaut",
                "Armor and toughness like rock, hardly knocked back – but slower", "Rüstung und Härte wie Fels, kaum Rückstoß – aber langsamer");
        potion(text, "chaos_frenzy", "Chaos Frenzy", "Chaosrausch", "Chaos Frenzy", "des Chaosrauschs",
                "Strike faster and harder – the frenzy makes you hungry", "Schneller und härter zuschlagen – der Rausch macht hungrig");
        potion(text, "star_stride", "Star Stride", "Sternenschritt", "Star Stride", "des Sternenschritts",
                "Walk up whole blocks, run faster, fall softer", "Ganze Blöcke hinauf, schneller laufen, sanfter fallen");
        potion(text, "fae_fortune", "Fae Fortune", "Feenglück", "Fae Fortune", "des Feenglücks",
                "Luck: better loot in chests and when fishing", "Glück: bessere Beute in Truhen und beim Angeln");
        potion(text, "ember_skin", "Ember Skin", "Gluthaut", "Ember Skin", "der Gluthaut",
                "Fire and lava can't hurt you; melee attackers catch fire", "Feuer und Lava tun nichts; wer zuschlägt, fängt Feuer");
        potion(text, "purification", "Purification", "Läuterung", "Purification", "der Läuterung",
                "Drives out harmful effects one by one", "Vertreibt schädliche Zustände nach und nach");
    }
}
