package io.github.sirschrolli.kingdomsatwar.datagen;

/** Texte der Brieftaube (3.4.9): sie selbst, ihr Spawn-Ei, das Fenster der Taubenpost, die Meldungen unterwegs und die Untertitel. */
final class PigeonLang {
    private PigeonLang() {}

    static void register(HeroLang.Text text) {
        text.add("entity.kingdomsatwar.carrier_pigeon", "Carrier Pigeon", "Brieftaube");
        text.add("item.kingdomsatwar.carrier_pigeon_spawn_egg", "Carrier Pigeon Spawn Egg", "Brieftauben-Spawn-Ei");
        text.add("message.kingdomsatwar.carrier_pigeon.shy", "The pigeon flutters off – approach it crouching",
                "Die Taube flattert auf – nähere dich ihr geduckt");
        text.add("message.kingdomsatwar.carrier_pigeon.tamed_hint",
                "Your carrier pigeon carries mail: right-click it holding paper, a book, a map or a bundle and choose who should get it. "
                        + "Right-click with an empty hand: sit or follow",
                "Deine Brieftaube trägt Post: Rechtsklicke sie mit Papier, einem Buch, einer Karte oder einem Bündel in der Hand und wähle, "
                        + "wer es bekommen soll. Rechtsklick mit leerer Hand: sitzen oder folgen");
        text.add("message.kingdomsatwar.carrier_pigeon.nobody", "There is no one the pigeon could carry this to",
                "Es ist niemand da, dem die Taube etwas bringen könnte");
        text.add("message.kingdomsatwar.carrier_pigeon.lost_way", "The pigeon can't find its way here – only in the Overworld",
                "Hier findet die Taube keinen Weg – nur in der Oberwelt");
        text.add("message.kingdomsatwar.carrier_pigeon.gone", "That player is no longer here", "Dieser Spieler ist nicht mehr da");
        text.add("message.kingdomsatwar.carrier_pigeon.sent", "Your carrier pigeon flies off to %s with %s",
                "Deine Brieftaube fliegt zu %s – mit %s am Bein");
        text.add("message.kingdomsatwar.carrier_pigeon.delivered", "A carrier pigeon from %s brings you %s",
                "Eine Brieftaube von %s bringt dir %s");
        text.add("message.kingdomsatwar.carrier_pigeon.arrived", "Your carrier pigeon has reached %s and is flying home",
                "Deine Brieftaube hat %s erreicht und fliegt heim");
        text.add("message.kingdomsatwar.carrier_pigeon.not_found", "Your carrier pigeon couldn't find %s and is bringing the mail back",
                "Deine Brieftaube hat %s nicht gefunden und bringt die Post zurück");
        text.add("message.kingdomsatwar.carrier_pigeon.returned", "Your carrier pigeon is back and returns %s to you",
                "Deine Brieftaube ist zurück und bringt dir %s wieder");
        text.add("message.kingdomsatwar.carrier_pigeon.home", "Your carrier pigeon is back home", "Deine Brieftaube ist wieder da");
        // das Fenster
        text.add("gui.kingdomsatwar.pigeon.title", "Carrier Pigeon", "Brieftaube");
        text.add("gui.kingdomsatwar.pigeon.question", "Who should receive this?", "Wer soll es bekommen?");
        text.add("gui.kingdomsatwar.pigeon.blocks", "%s blocks away", "%s Blöcke entfernt");
        text.add("gui.kingdomsatwar.pigeon.about", "about %s in flight", "etwa %s unterwegs");
        text.add("gui.kingdomsatwar.pigeon.elsewhere", "in another world", "in einer anderen Welt");
        text.add("gui.kingdomsatwar.pigeon.waits", "the pigeon will wait", "die Taube wartet");
        text.add("gui.kingdomsatwar.pigeon.seconds", "%s s", "%s Sek.");
        text.add("gui.kingdomsatwar.pigeon.minutes", "%s min", "%s Min.");
        text.add("gui.kingdomsatwar.pigeon.hint", "The pigeon flies off as soon as you pick a name",
                "Die Taube fliegt los, sobald du einen Namen wählst");
        // Klänge
        text.add("subtitles.kingdomsatwar.entity.carrier_pigeon.coo", "Pigeon coos", "Taube gurrt");
        text.add("subtitles.kingdomsatwar.entity.carrier_pigeon.flap", "Pigeon claps its wings", "Taube klatscht mit den Flügeln");
        text.add("subtitles.kingdomsatwar.entity.carrier_pigeon.hurt", "Pigeon hurts", "Taube wird verletzt");
        text.add("subtitles.kingdomsatwar.entity.carrier_pigeon.death", "Pigeon dies", "Taube stirbt");
    }
}
