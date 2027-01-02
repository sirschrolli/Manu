package io.github.sirschrolli.kingdomsatwar.datagen;

/** Die Hängenden Gärten (seit 2.0): die Gärtnerin, das Herbarium, die zwanzig Blumen und was man mit ihnen anfangen kann. */
final class HangingGardensLang {
    private HangingGardensLang() {}

    private static final String G = "gardens.kingdomsatwar.";

    private static void bloom(WarLang.Text text, String id, String aboutEn, String aboutDe, String hintEn, String hintDe) {
        text.add(G + "about." + id, aboutEn, aboutDe);
        text.add(G + "hint." + id, hintEn, hintDe);
    }

    static void register(WarLang.Text text) {
        text.add("entity.kingdomsatwar.gardener", "Rosalind", "Rosalinde");
        text.add("entity.kingdomsatwar.garden_butterflies", "Butterflies", "Schmetterlinge");
        text.add("effect.kingdomsatwar.blossom_scent", "Scent of Blossoms", "Blütenduft");
        text.add("item.kingdomsatwar.blossom_bouquet", "Bouquet", "Blumenstrauß");
        text.add("lore.kingdomsatwar.blossom_bouquet.1", "From the Hanging Gardens", "Aus den Hängenden Gärten");
        text.add("lore.kingdomsatwar.blossom_bouquet.2", "Give it away: to envoys, townsfolk or friends", "Verschenke ihn: an Gesandte, an Leute oder an Freunde");
        text.add("item.kingdomsatwar.blossom_crown", "Blossom Crown", "Blütenkrone");
        text.add("lore.kingdomsatwar.blossom_crown.1", "Woven from all twenty flowers of the Hanging Gardens", "Geflochten aus allen zwanzig Blumen der Hängenden Gärten");
        text.add("lore.kingdomsatwar.blossom_crown.2", "On your head: two more hearts, your wounds slowly heal, and bees leave you alone", "Auf dem Kopf: zwei Herzen mehr, Wunden heilen langsam, und Bienen lassen dich in Ruhe");
        text.add("subtitles.kingdomsatwar.gardens.pour", "Watering can pours", "Gießkanne gießt");
        text.add("subtitles.kingdomsatwar.gardens.bloomed", "Flowers bloom", "Blumen erblühen");

        // ---- was man sieht
        text.add(G + "curious", "Rosalind has seen that you carry a flower she does not know", "Rosalinde hat gesehen, dass du eine Blume dabeihast, die ihr noch fehlt");
        text.add(G + "bloomed", "%s now blooms in the Hanging Gardens (%s of %s)", "In den Hängenden Gärten blüht jetzt: %s (%s von %s)");
        text.add(G + "herbarium", "Herbarium", "Herbarium");
        text.add(G + "herbarium.by", "kept by Rosalind, gardener", "geführt von Rosalinde, Gärtnerin");
        text.add(G + "herbarium.count", "%s of %s rare flowers", "%s von %s seltenen Blumen");
        text.add(G + "herbarium.from", "from %s", "von %s");
        text.add(G + "present.today", "%s has already had flowers from you today", "%s hat heute schon Blumen von dir bekommen");
        text.add(G + "present.realm", "%s loves the flowers. The realm is now %s to you", "%s freut sich über die Blumen. So steht das Reich jetzt zu dir: %s");
        text.add(G + "present.friend", "You give %s a bouquet", "Du schenkst %s einen Blumenstrauß");
        text.add(G + "present.from", "%s gives you a bouquet", "%s schenkt dir einen Blumenstrauß");
        text.add(G + "present.folk", "%s is delighted", "%s freut sich riesig");

        // ---- das Gespräch
        String t = G + "talk.";
        text.add(t + "title", "Hanging Gardens", "Hängende Gärten");
        text.add(t + "role", "Gardener", "Gärtnerin");
        text.add(t + "hello.none", "Twenty beds, and nothing grows in any of them! I dream of twenty rare flowers from every corner of the world. Will you bring me one?",
                "Zwanzig Beete, und in keinem wächst etwas! Ich träume von zwanzig seltenen Blumen aus allen Ecken der Welt. Bringst du mir eine mit?");
        text.add(t + "hello.some", "Good day, %1$s! Look, %2$s beds are in bloom already. Do you smell it? Stay a while, and your wounds will heal.",
                "Guten Tag, %1$s! Schau, %2$s Beete blühen schon. Riechst du das? Bleib eine Weile, dann heilen deine Wunden.");
        text.add(t + "hello.many", "%1$s! You should have been here this morning, everything was full of butterflies. Only %3$s beds are still empty.",
                "%1$s! Heute früh hättest du hier sein sollen, alles war voller Schmetterlinge. Nur noch %3$s Beete sind leer.");
        text.add(t + "hello.all", "All twenty. I never thought I would live to see it. Sit down and stay as long as you like, %1$s.",
                "Alle zwanzig. Ich hätte nicht gedacht, dass ich das noch erlebe. Setz dich und bleib, so lange du magst, %1$s.");
        text.add(t + "curious", "Wait, what do you have in your bag there? I do not have that one yet!", "Warte, was hast du da in der Tasche? Die fehlt mir noch!");
        text.add(t + "give", "Give her: %s", "Schenken: %s");
        text.add(t + "thanks", "Oh! %s! I have just the place for it. Come along and watch me plant it.", "Oh! %s! Dafür habe ich genau den richtigen Platz. Komm mit und sieh zu, wie ich sie pflanze.");
        text.add(t + "busy", "One moment, my hands are full of earth!", "Einen Moment, ich habe die Hände voller Erde!");
        text.add(t + "book", "Look at the herbarium", "Das Herbarium ansehen");
        text.add(t + "bouquet", "May I have a bouquet?", "Bekomme ich einen Blumenstrauß?");
        text.add(t + "bouquet.few", "A bouquet? (from three kinds on)", "Einen Strauß? (ab drei Arten)");
        text.add(t + "bouquet.today", "Another bouquet? (tomorrow)", "Noch ein Strauß? (erst morgen)");
        text.add(t + "bouquet.given", "Here you are, freshly cut. Give it to somebody you like. I hear even the strictest envoys go soft over flowers.",
                "Bitte sehr, frisch geschnitten. Schenk ihn jemandem, den du magst. Man sagt, bei Blumen werden sogar die strengsten Gesandten weich.");
        text.add(t + "where", "Where do I find the next flowers?", "Wo finde ich die nächsten Blumen?");
        text.add(t + "where.text", "Let me think. These ones I would love to have:", "Lass mich überlegen. Die hätte ich so gern:");
        text.add(t + "where.line", "%1$s: %2$s", "%1$s: %2$s");
        text.add(t + "scent", "What smells so good here?", "Was duftet hier so gut?");
        text.add(t + "scent.none", "Nothing yet, sadly. But once the rare flowers bloom, their scent will heal anyone who walks through here.",
                "Leider noch nichts. Aber wenn erst die seltenen Blumen blühen, heilt ihr Duft jeden, der hier durchgeht.");
        text.add(t + "scent.text", "That is the flowers. Their scent slowly heals your wounds, and it stays with you for a while when you leave. The more kinds bloom, the longer.",
                "Das sind die Blumen. Ihr Duft heilt langsam deine Wunden, und er bleibt noch eine Weile an dir, wenn du gehst. Je mehr Arten blühen, desto länger.");
        text.add(t + "crown", "All twenty are in bloom!", "Alle zwanzig blühen!");
        text.add(t + "crown.given", "I have made you something. A petal of every single one is in it. Wear it, and wherever you go, it will smell of home.",
                "Ich habe dir etwas geflochten. Von jeder einzelnen ist ein Blatt darin. Trag sie, dann duftet es überall ein wenig nach Zuhause.");
        text.add(t + "back", "Something else", "Noch etwas anderes");

        // ---- der Befehl
        String c = G + "command.";
        text.add(c + "built", "The Hanging Gardens are standing. Rosalind is waiting at the foot of the stairs", "Die Hängenden Gärten stehen. Rosalinde wartet unten an der Treppe");
        text.add(c + "none", "You are not standing in any Hanging Gardens", "Du stehst in keinen Hängenden Gärten");
        text.add(c + "there", "That one is already growing here", "Die wächst hier schon");
        text.add(c + "which", "There is no such flower", "So eine Blume gibt es nicht");
        text.add(c + "all", "All beds are in bloom", "Alle Beete blühen");
        text.add(c + "empty", "All beds are empty again", "Alle Beete sind wieder leer");

        // ---- die zwanzig Blumen: was sie dazu sagt, und wo sie wachsen
        bloom(text, "lavender", "Put a sprig under your pillow, and you will dream of summer.", "Leg dir einen Zweig unters Kissen, dann träumst du vom Sommer.", "grows on the plains", "wächst in den Ebenen");
        bloom(text, "garden_rose", "Mind the thorns. She does not mean it.", "Pass auf die Dornen auf. Sie meint es nicht so.", "grows in the forests", "wächst in den Wäldern");
        bloom(text, "blue_orchid", "So blue, and it likes wet feet.", "So ein Blau! Und sie mag nasse Füße.", "grows in the swamps", "wächst in den Sümpfen");
        bloom(text, "sunflower", "In the morning it looks towards the sun and waits.", "Am Morgen schaut sie zur Sonne und wartet.", "grows on the sunflower plains", "wächst in den Sonnenblumenebenen");
        bloom(text, "fireweed", "Where everything burned down, it is the first to come back.", "Wo alles verbrannt ist, kommt es als Erstes wieder.", "grows where a forest burned down", "wächst dort, wo ein Wald gebrannt hat");
        bloom(text, "fire_lily", "Feel how warm it is!", "Fühl mal, wie warm die ist!", "grows in the savanna and on ash fields", "wächst in der Savanne und auf Aschefeldern");
        bloom(text, "frost_flower", "It melts in no hand, I have tried.", "Die schmilzt in keiner Hand, ich habe es probiert.", "grows in snowy lands", "wächst im verschneiten Land");
        bloom(text, "cactus_flower", "So much prickle for such a tender bloom.", "So viele Stacheln für so eine zarte Blüte.", "sits on top of desert cacti", "sitzt oben auf den Kakteen der Wüste");
        bloom(text, "moonflower", "It only really opens at night. Then it glows.", "Richtig auf geht sie erst bei Nacht. Dann leuchtet sie.", "grows in swamps where will-o'-the-wisps dance", "wächst in Sümpfen, wo Irrlichter tanzen");
        bloom(text, "grove_bell", "If you are very quiet, you can hear it ring.", "Wenn du ganz leise bist, hörst du sie läuten.", "grows in old forests and flower forests", "wächst in alten Wäldern und Blumenwäldern");
        bloom(text, "torchflower", "Extinct, they said. Until a sniffer dug it up.", "Ausgestorben, hieß es. Bis ein Schnüffler sie ausgegraben hat.", "sniffers dig up its seeds", "Schnüffler graben ihre Samen aus");
        bloom(text, "eyeblossom", "At night it looks at you. I say good evening to it.", "Nachts schaut sie dich an. Ich sage ihr immer Guten Abend.", "grows in the pale garden", "wächst im Blassen Garten");
        bloom(text, "moonbell", "The fairies drink their tea from it.", "Aus der trinken die Feen ihren Tee.", "grows in the fae realm", "wächst im Feenreich");
        bloom(text, "fae_rose", "Every evening it smells a little different.", "Die duftet jeden Abend ein bisschen anders.", "grows in the fae realm", "wächst im Feenreich");
        bloom(text, "starlace", "Taller than I am, and as light as a cobweb.", "Größer als ich und leicht wie ein Spinnennetz.", "grows tall in the fae realm", "wächst hoch im Feenreich");
        bloom(text, "star_blossom", "It brought its own night sky along.", "Die hat ihren eigenen Nachthimmel mitgebracht.", "grows in the shadow realm", "wächst im Schattenreich");
        bloom(text, "life_blossom", "From a dragon's nest? You are out of your mind. Thank you!", "Aus einem Drachennest? Du bist verrückt. Danke!", "blooms in the nests of nature dragons", "blüht in den Nestern der Naturdrachen");
        bloom(text, "wither_rose", "Do not touch it! I will put up a sign.", "Nicht anfassen! Ich stelle ein Schild auf.", "stays behind where the Wither takes a life", "bleibt zurück, wo der Wither ein Leben nimmt");
        bloom(text, "ender_bell", "I turned around for a moment, and it stood somewhere else.", "Ich habe mich kurz umgedreht, und schon stand sie woanders.", "grows in the End", "wächst im Ende");
        bloom(text, "void_bloom", "Hold it against the sky. You can see right through it.", "Halt sie gegen den Himmel. Man sieht hindurch.", "grows in the Realm of the Void", "wächst im Reich der Leere");
    }
}
