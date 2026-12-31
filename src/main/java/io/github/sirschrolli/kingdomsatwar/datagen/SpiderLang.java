package io.github.sirschrolli.kingdomsatwar.datagen;

/** Texte der Spinnen (seit 2.0): was sie werfen und weben, ihre Eier, die Anzeige für Eingesponnene. */
final class SpiderLang {
    private SpiderLang() {}

    static void register(WarLang.Text text) {
        text.add("entity.kingdomsatwar.spider_web_shot", "Spider Silk", "Spinnenseide");
        text.add("entity.kingdomsatwar.spider_web_patch", "Sticky Silk", "Klebrige Seide");
        text.add("entity.kingdomsatwar.orb_web", "Orb Web", "Radnetz");
        text.add("entity.kingdomsatwar.severed_spider_leg", "Twitching Leg", "Zuckendes Bein");
        text.add("entity.kingdomsatwar.broodling", "Spiderling Brood", "Spinnenbrut");
        text.add("gui.kingdomsatwar.web.cocooned", "Wrapped in silk!", "Eingesponnen!");
        text.add("gui.kingdomsatwar.web.netted", "Caught in a net!", "Im Netz gefangen!");
        text.add("gui.kingdomsatwar.web.gripped", "It has got you!", "Sie hat dich gepackt!");
        text.add("gui.kingdomsatwar.web.struggle", "Press [%s] again and again to break free", "Drücke immer wieder [%s], um dich freizustrampeln");
        egg(text, "wald", "Wolf Spider", "Wolfsspinnen");
        egg(text, "wueste", "Desert Tarantula", "Vogelspinnen");
        egg(text, "dschungel", "Jumping Spider", "Springspinnen");
        egg(text, "schnee", "Snow Spider", "Schneespinnen");
        egg(text, "sumpf", "Raft Spider", "Jagdspinnen");
        egg(text, "wiese", "Wasp Spider", "Wespenspinnen");
        egg(text, "bluete", "Crab Spider", "Krabbenspinnen");
        egg(text, "dunkel", "Harvestman", "Weberknecht");
        egg(text, "witwe", "Black Widow", "Schwarze-Witwe");
        egg(text, "tiefe", "Whip Spider", "Geißelspinnen");
    }

    private static void egg(WarLang.Text text, String kind, String english, String german) {
        text.add("item.kingdomsatwar.spider_" + kind + "_spawn_egg", english + " Spawn Egg", german + "-Spawn-Ei");
    }
}
