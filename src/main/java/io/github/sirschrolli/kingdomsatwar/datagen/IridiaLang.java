package io.github.sirschrolli.kingdomsatwar.datagen;

/** Iridia, der Schmetterlings-Boss, ihre Riesenwiese und ihre Beute (seit 2.0). */
final class IridiaLang {
    private IridiaLang() {}

    static void register(WarLang.Text text) {
        // ---- Wesen
        text.add("entity.kingdomsatwar.iridia", "Iridia", "Iridia");
        text.add("entity.kingdomsatwar.glass_flitter", "Glass Butterfly", "Glasfalter");
        text.add("entity.kingdomsatwar.glass_bristle", "Glowing Spine", "Glühender Dorn");
        text.add("entity.kingdomsatwar.petal_whirl", "Petal Whirl", "Blütenwirbel");
        text.add("entity.kingdomsatwar.lift_swarm", "Swarm of Butterflies", "Falterschwarm");
        text.add("boss.kingdomsatwar.iridia_raupe", "Iridia, the Insatiable", "Iridia, die Unersättliche");
        text.add("boss.kingdomsatwar.iridia_kokon", "Iridia, the Slumbering", "Iridia, die Schlafende");
        text.add("boss.kingdomsatwar.iridia", "Iridia, the Thousand-Coloured", "Iridia, die Tausendfarbige");
        text.add("story.kingdomsatwar.narration.boss_iridia_raupe", "Iridia. You struck down one of her children. And she has not eaten yet today.",
                "Iridia. Du hast eines ihrer Kinder erschlagen. Und gefrühstückt hat sie heute auch noch nicht.");
        text.add("story.kingdomsatwar.narration.boss_iridia_kokon", "She has spun herself in. Whatever you are planning: do it before she is done.",
                "Sie hat sich eingesponnen. Was immer du vorhast: Tu es, bevor sie fertig ist.");
        text.add("story.kingdomsatwar.narration.boss_iridia", "Beautiful, isn't she? Just don't look at her wings.", "Wunderschön, nicht wahr? Sieh ihr bloß nicht auf die Flügel.");
        // ---- die Riesenwiese
        text.add("dimension.kingdomsatwar.giant_meadow", "The Giant Meadow", "Die Riesenwiese");
        text.add("biome.kingdomsatwar.giant_meadow", "The Giant Meadow", "Die Riesenwiese");
        text.add("message.kingdomsatwar.boss_arena.giant_meadow.pulled", "The world has become huge. Or you have become tiny. Somewhere between the blades of grass, Iridia is waiting for whoever killed her child.",
                "Die Welt ist riesig geworden. Oder du winzig. Irgendwo zwischen den Halmen wartet Iridia auf den, der ihr Kind getötet hat.");
        text.add("message.kingdomsatwar.boss_arena.giant_meadow.victory", "Iridia has shattered. Out of a thousand coloured shards, a thousand butterflies take wing.",
                "Iridia ist zersprungen. Aus tausend bunten Scherben fliegen tausend Falter davon.");
        text.add("message.kingdomsatwar.boss_arena.giant_meadow.defeat", "Iridia got you. From today on, one more flower grows on the giant meadow.",
                "Iridia hat dich erwischt. Auf der Riesenwiese wächst ab heute eine Blume mehr.");
        text.add("command.kingdomsatwar.iridia.called", "Iridia is calling %s to the giant meadow.", "Iridia ruft %s auf die Riesenwiese.");
        text.add("command.kingdomsatwar.iridia.busy", "%s can't be called right now (already called, in a fight, or dead).", "%s kann gerade nicht gerufen werden (schon gerufen, im Kampf oder tot).");
        text.add("kingdomsatwar.music.battle_glass_1", "Kingdoms at War – Waltz of Glass", "Kingdoms at War – Der gläserne Walzer");
        text.add("kingdomsatwar.music.battle_glass_2", "Kingdoms at War – Waltz of Glass (Unfolded Wings)", "Kingdoms at War – Der gläserne Walzer (Entfaltete Flügel)");
        // ---- Untertitel
        subtitle(text, "call", "Butterflies close in, a music box plays", "Falter kommen näher, eine Spieluhr spielt");
        subtitle(text, "caterpillar_ambient", "Something huge chirrs", "Etwas Riesiges zirpt");
        subtitle(text, "caterpillar_hurt", "Iridia shrieks", "Iridia kreischt");
        subtitle(text, "hiss", "Iridia hisses", "Iridia zischt");
        subtitle(text, "crawl", "Iridia crawls", "Iridia kriecht");
        subtitle(text, "bite_warn", "Mandibles open", "Zangen öffnen sich");
        subtitle(text, "bite", "Mandibles snap", "Zangen schnappen zu");
        subtitle(text, "spit_warn", "Iridia gurgles", "Iridia gurgelt");
        subtitle(text, "spit", "Silk flies", "Seide fliegt");
        subtitle(text, "bristles_warn", "Spines rattle", "Dornen rasseln");
        subtitle(text, "bristles", "Spines shoot out", "Dornen schnellen los");
        subtitle(text, "bristle_hit", "Spine sticks", "Dorn bleibt stecken");
        subtitle(text, "roll", "Iridia rolls", "Iridia rollt heran");
        subtitle(text, "crash", "Iridia crashes", "Iridia prallt gegen etwas");
        subtitle(text, "dazed", "Iridia groans", "Iridia stöhnt benommen");
        subtitle(text, "spin", "Silk whirrs", "Seide surrt");
        subtitle(text, "chrysalis_hurt", "Chrysalis rings", "Puppe klirrt");
        subtitle(text, "heartbeat", "A heart beats behind glass", "Hinter dem Glas schlägt ein Herz");
        subtitle(text, "pulse_warn", "Glass begins to sing", "Das Glas beginnt zu singen");
        subtitle(text, "pulse", "Light bursts out", "Licht bricht hervor");
        subtitle(text, "crack", "Chrysalis cracks", "Puppe bekommt Risse");
        subtitle(text, "burst", "Chrysalis bursts", "Puppe zerspringt");
        subtitle(text, "flitter_cut", "Glass wing cuts", "Gläserner Flügel schneidet");
        subtitle(text, "flitter_break", "Glass butterfly shatters", "Glasfalter zerspringt");
        subtitle(text, "unfold", "Wings unfold", "Flügel gehen auf");
        subtitle(text, "butterfly_ambient", "Iridia hums", "Iridia summt");
        subtitle(text, "butterfly_hurt", "Iridia cries out", "Iridia schreit auf");
        subtitle(text, "butterfly_rage", "Iridia rages", "Iridia rast vor Zorn");
        subtitle(text, "flap", "Large wings beat", "Große Flügel schlagen");
        subtitle(text, "eyes_warn", "Eyes are opening. Look away!", "Augen öffnen sich. Sieh weg!");
        subtitle(text, "eyes", "The eyes cast their spell", "Die Augen schlagen in ihren Bann");
        subtitle(text, "storm_warn", "The air draws in", "Die Luft zieht sich zusammen");
        subtitle(text, "storm", "Wing storm breaks loose", "Flügelsturm bricht los");
        subtitle(text, "gust", "Gust of wind", "Windstoß");
        subtitle(text, "whirl", "Petals whirl", "Blütenblätter wirbeln");
        subtitle(text, "swarm_call", "Iridia calls the swarm", "Iridia ruft den Schwarm");
        subtitle(text, "swarm_gather", "Hundreds of wings gather", "Hunderte Flügel sammeln sich");
        subtitle(text, "swarm_lift", "The swarm lifts", "Der Schwarm hebt ab");
        subtitle(text, "swarm_drop", "The swarm lets go", "Der Schwarm lässt los");
        subtitle(text, "dive_warn", "Iridia climbs", "Iridia steigt empor");
        subtitle(text, "dive", "Iridia dives", "Iridia stürzt herab");
        subtitle(text, "impact", "Blades sink into the ground", "Klingen bohren sich in den Boden");
        subtitle(text, "claw_warn", "Blades click", "Klingen klicken");
        subtitle(text, "claw", "Blades slash", "Klingen schneiden");
        subtitle(text, "death", "Iridia's song breaks off", "Iridias Lied bricht ab");
        subtitle(text, "shatter", "Iridia shatters", "Iridia zerspringt");
        subtitle(text, "dew", "Dewdrop bursts", "Tautropfen zerplatzt");
    }

    private static void subtitle(WarLang.Text text, String sound, String english, String deutsch) {
        text.add("subtitles.kingdomsatwar.entity.iridia." + sound, english, deutsch);
    }
}
