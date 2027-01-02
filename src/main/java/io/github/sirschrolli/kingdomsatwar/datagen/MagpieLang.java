package io.github.sirschrolli.kingdomsatwar.datagen;

/** Die Diebesgilde „Die Elstern“ (seit 2.0). */
final class MagpieLang {
    private MagpieLang() {}

    private static final String M = "magpie.kingdomsatwar.";

    static void register(WarLang.Text text) {
        // ---- Wesen und Dinge
        text.add("entity.kingdomsatwar.thief", "Thief", "Dieb");
        text.add("entity.kingdomsatwar.magpie_mistress", "The Magpie", "Die Elster");
        text.add("entity.kingdomsatwar.magpie_flock", "Magpies", "Elstern");
        text.add("entity.kingdomsatwar.den_prop", "Furniture", "Möbelstück");
        text.add("entity.kingdomsatwar.feather_flight", "Magpie Feather", "Elsternfeder");
        text.add("entity.kingdomsatwar.smoke_ball", "Smoke Ball", "Rauchkugel");
        text.add("boss.kingdomsatwar.magpie", "The Magpie", "Die Elster");
        text.add("story.kingdomsatwar.narration.boss_magpie", "The Magpie. Check your purse. Now. Before the fight.", "Die Elster. Prüf deinen Geldbeutel. Jetzt. Vor dem Kampf.");
        text.add("item.kingdomsatwar.magpie_feather", "Magpie Feather", "Elsternfeder");
        text.add("lore.kingdomsatwar.magpie_feather.1", "Let go of it, and it flies towards the nest", "Lass sie los, und sie fliegt in Richtung Nest");
        text.add("lore.kingdomsatwar.magpie_feather.2", "If the Magpies work for you: whistle, and one of them comes", "Arbeiten die Elstern für dich: Pfeif darauf, und einer von ihnen kommt");
        text.add("item.kingdomsatwar.smoke_ball", "Smoke Ball", "Rauchkugel");
        text.add("lore.kingdomsatwar.smoke_ball.1", "Where it bursts, no one sees a thing for four seconds", "Wo sie platzt, sieht vier Sekunden lang niemand etwas");
        text.add("lore.kingdomsatwar.smoke_ball.2", "Monsters lose sight of anyone standing in the smoke", "Wer im Rauch steht, den verlieren Ungeheuer aus den Augen");
        text.add("block.kingdomsatwar.trinket", "Trinket on a String", "Tand an der Schnur");
        text.add("lore.kingdomsatwar.trinket.1", "Hang it under something. What it is depends on the place", "Häng es unter etwas. Was es ist, hängt vom Platz ab");
        text.add("block.kingdomsatwar.bell_string", "Bell String", "Glöckchenschnur");
        text.add("lore.kingdomsatwar.bell_string.1", "Hang it at head height: only those who duck get past without ringing it. Thieves can't", "In Kopfhöhe aufhängen: Nur wer sich duckt, kommt leise vorbei. Diebe nicht");
        text.add("block.kingdomsatwar.magpie_nest", "Magpie Nest", "Elsternnest");
        text.add("lore.kingdomsatwar.magpie_nest.1", "There is usually something shiny in it", "Meistens liegt etwas Glänzendes darin");
        // ---- Untertitel
        text.add("subtitles.kingdomsatwar.magpie.whistle", "Someone whistles", "Jemand pfeift");
        text.add("subtitles.kingdomsatwar.magpie.smoke", "Smoke ball bursts", "Rauchkugel platzt");
        text.add("subtitles.kingdomsatwar.magpie.jingle", "Trinkets jingle", "Etwas klirrt");
        text.add("subtitles.kingdomsatwar.magpie.bells", "Bells jingle", "Glöckchen läuten");
        text.add("subtitles.kingdomsatwar.magpie.coin", "Coin is flipped", "Münze klingt");
        text.add("subtitles.kingdomsatwar.magpie.feather", "Feather rises", "Feder steigt auf");
        text.add("subtitles.kingdomsatwar.magpie.swarm", "Magpies swarm", "Elstern stieben auf");
        // ---- der Diebeszug
        text.add(M + "title", "The Magpies", "Die Elstern");
        text.add(M + "thief.role", "Thief", "Dieb");
        text.add(M + "mistress.role", "Leader of the Magpies", "Anführerin der Elstern");
        text.add(M + "alarm", "%s has seen thieves!", "%s hat Diebe gesehen!");
        text.add(M + "told", "The thief tells you where the nest is and disappears. His feather stays with you: it knows the way.", "Der Dieb verrät dir, wo das Nest ist, und verschwindet. Seine Feder bleibt bei dir: Sie kennt den Weg.");
        text.add(M + "spared", "He nods to you and is gone. They won't forget that.", "Er nickt dir zu und ist fort. Das vergessen sie dir nicht.");
        text.add(M + "caught.line.0", "All right, all right! You've got me. What now?", "Schon gut, schon gut! Du hast mich. Und jetzt?");
        text.add(M + "caught.line.1", "I didn't hear you at all. You'd make a good thief yourself.", "Ich hab dich gar nicht gehört. Aus dir wäre ein guter Dieb geworden.");
        text.add(M + "caught.line.2", "Please not the dungeon. I can't stand rats.", "Bitte nicht in den Kerker. Ich kann Ratten nicht leiden.");
        text.add(M + "caught.line.3", "It was only the shiny things. You wouldn't even have noticed.", "Es war doch nur das Glänzende. Du hättest es gar nicht gemerkt.");
        text.add(M + "caught.nest", "Where is your nest?", "Wo ist euer Nest?");
        text.add(M + "caught.jail", "Off to the dungeon with you. (needs shackles)", "Ab in den Kerker mit dir. (braucht Fesseln)");
        text.add(M + "caught.free", "Get out of here before I change my mind.", "Verschwinde, bevor ich es mir anders überlege.");
        // ---- im Nest
        text.add(M + "seen.0", "“Hey! Who is that? Hands off everything, and off to the boss with you.”", "„He! Wer ist das? Finger weg von allem, und ab zur Chefin mit dir.“");
        text.add(M + "seen.1", "“We have a visitor! Nice and slow. She's sitting at the back.”", "„Wir haben Besuch! Schön langsam. Sie sitzt ganz hinten.“");
        text.add(M + "seen.2", "“Heard you! Don't do anything stupid, and nothing will happen to you.”", "„Gehört! Mach keine Dummheiten, dann passiert dir auch nichts.“");
        text.add(M + "hands_off", "“Hands off our chest!”", "„Finger weg von unserer Truhe!“");
        text.add(M + "careful", "“Hey, watch it! We're on your side!”", "„He, pass doch auf! Wir gehören zu dir!“");
        text.add(M + "chat.stranger.0", "“The boss is sitting at the back. Not with me.”", "„Die Chefin sitzt hinten. Nicht bei mir.“");
        text.add(M + "chat.stranger.1", "“Shh. I'm about to win.”", "„Psst. Ich gewinne gerade.“");
        text.add(M + "chat.stranger.2", "“The dice aren't loaded. Who says so?”", "„Die Würfel sind nicht gezinkt. Wer sagt das?“");
        text.add(M + "chat.stranger.3", "“Better stand somewhere else. I don't always hit the target.”", "„Stell dich lieber woanders hin. Ich treff nicht immer die Scheibe.“");
        text.add(M + "chat.friend.0", "“Quiet tonight. I like it that way.”", "„Ruhig heute. So mag ich das.“");
        text.add(M + "chat.friend.1", "“Want to play? You start. With your money.”", "„Spielst du mit? Du fängst an. Mit deinem Geld.“");
        text.add(M + "chat.friend.2", "“There's always room for one more at our table.”", "„An unserem Tisch ist immer noch ein Platz frei.“");
        text.add(M + "chat.friend.3", "“Nine out of ten. The tenth one is stuck in the ceiling.”", "„Neun von zehn. Das zehnte steckt in der Decke.“");
        text.add(M + "chat.sleeper", "He is fast asleep, mumbling something about a mountain of gold.", "Er schläft tief und fest und murmelt etwas von einem Berg aus Gold.");
        text.add(M + "chat.yawns", "“You could have been quieter. I was dreaming of gold.”", "„Leiser ging es wohl nicht. Ich habe gerade von Gold geträumt.“");
        text.add(M + "chat.counter", "“Four hundred and twelve, four hundred and … now I have to start all over again!”", "„Vierhundertzwölf, vierhundertund … Jetzt kann ich wieder von vorn anfangen!“");
        text.add(M + "talk.unseen", "No one gets in here unseen. No one. And yet here you are. I like you already. So, what do you want?", "Hier kommt niemand ungesehen herein. Niemand. Und doch stehst du vor mir. Du gefällst mir jetzt schon. Also, was willst du?");
        text.add(M + "talk.seen", "Well, well, a visitor. We heard you on the stairs. Say what you want, and don't touch anything.", "Sieh an, Besuch. Dich hat man schon auf der Treppe gehört. Sag, was du willst, und fass nichts an.");
        text.add(M + "talk.beaten", "Enough! You've won. No one has managed that before. What do you want?", "Genug! Du hast gewonnen. Das hat noch keiner geschafft. Was willst du?");
        text.add(M + "talk.pact", "There you are. My people are sitting around getting bored. Do you have work for us?", "Da bist du ja. Meine Leute sitzen herum und langweilen sich. Hast du Arbeit für uns?");
        text.add(M + "talk.contact", "You whistled? I'm listening.", "Du hast gepfiffen? Ich höre.");
        text.add(M + "talk.busy", "We're still working on it. Ask again tomorrow morning.", "Wir sind noch dran. Frag morgen früh wieder.");
        text.add(M + "talk.hired", "Agreed. From today no one steals from you any more. If you need us, take the feather and whistle.", "Abgemacht. Ab heute stiehlt bei dir niemand mehr. Wenn du uns brauchst, nimm die Feder und pfeif.");
        text.add(M + "talk.open", "The chest behind the bars is open. Take what is yours. And leave us something.", "Die Truhe hinter dem Gitter steht offen. Nimm, was dir gehört. Und lass uns was übrig.");
        text.add(M + "talk.ended", "As you like. But then keep a good eye on your chests.", "Wie du willst. Aber dann pass gut auf deine Truhen auf.");
        text.add(M + "talk.dealer", "Everything here fell off a cart. Honestly. What may it be?", "Alles hier ist vom Wagen gefallen. Ehrlich. Was darf es sein?");
        text.add(M + "talk.sold", "%1$s × %2$s, there you go. And you don't know me.", "%1$s × %2$s, bitte sehr. Und du kennst mich nicht.");
        text.add(M + "choice.hire", "Work for me.", "Arbeitet für mich.");
        text.add(M + "choice.back", "I want back what you stole from me.", "Ich will zurück, was ihr mir gestohlen habt.");
        text.add(M + "choice.duel", "Draw your daggers. Just the two of us.", "Zieh deine Dolche. Nur wir zwei.");
        text.add(M + "choice.leave", "I was just leaving.", "Ich wollte gerade gehen.");
        text.add(M + "choice.banish", "Clear out, all of you.", "Verschwindet, und zwar alle.");
        text.add(M + "choice.end", "We're done with each other.", "Wir sind geschiedene Leute.");
        text.add(M + "choice.nothing", "Nothing right now.", "Gerade nicht.");
        text.add(M + "choice.more", "Good work. I have something else.", "Gut gemacht. Ich hätte noch etwas.");
        text.add(M + "choice.other", "Something else after all.", "Doch lieber etwas anderes.");
        text.add(M + "duel.lost", "%s lowers her daggers: “Not bad. Come back when you've practised.”", "%s lässt die Dolche sinken: „Nicht schlecht. Komm wieder, wenn du geübt hast.“");
        text.add(M + "banished", "The Magpies are gone. They won't show their faces here for a good month.", "Die Elstern sind fort. Einen guten Monat lang lassen sie sich hier nicht mehr blicken.");
        for (int i = 0; i < 4; i++) {
            text.add(M + "ware." + i, new String[] {"Three smoke balls", "Three bell strings", "Four trinkets on strings", "Whatever fell off the cart today"}[i],
                    new String[] {"Drei Rauchkugeln", "Drei Glöckchenschnüre", "Viermal Tand an der Schnur", "Was heute vom Wagen gefallen ist"}[i]);
        }
        // ---- Aufträge
        text.add(M + "job.scout", "Spy on a realm.", "Kundschaftet ein Reich aus.");
        text.add(M + "job.steal", "Clean out a treasury. (they keep half)", "Räumt eine Schatzkammer aus. (die Hälfte behalten sie)");
        text.add(M + "job.rumours", "Spread rumours in a realm.", "Streut Gerüchte in einem Reich.");
        text.add(M + "job.spoil", "Spoil the stores of a castle.", "Verderbt die Vorräte einer Burg.");
        text.add(M + "job.back", "The Magpies are back. Whistle on the feather, and they will tell you how it went.", "Die Elstern sind zurück. Pfeif auf der Feder, dann erzählen sie dir, wie es war.");
        text.add(M + "where.scout", "Gladly. Where should we take a look around?", "Gern. Wo sollen wir uns umsehen?");
        text.add(M + "where.steal", "Now you're talking! Whose? The bigger the realm, the more there is, and the better the guards.", "Das ist ein Wort! Bei wem? Je größer das Reich, desto mehr gibt es dort, und desto besser sind die Wachen.");
        text.add(M + "where.rumours", "A few words at the right well, and no one trusts anyone any more. Where? In the great kingdoms no one listens to us.", "Ein paar Worte am richtigen Brunnen, und keiner traut mehr dem anderen. Wo? In den großen Königreichen hört niemand auf uns.");
        text.add(M + "where.spoil", "Mice in the grain, holes in the barrels. If you besiege them after that, they'll be hungry twice as soon. Which castle?", "Mäuse im Korn, Löcher in den Fässern. Wenn du sie danach belagerst, hungern sie doppelt so schnell. Welche Burg?");
        text.add(M + "talk.going.scout", "%s. Good. By tomorrow morning we'll know what the lord there has for breakfast.", "%s. Gut. Morgen früh wissen wir, was der Herr dort zum Frühstück isst.");
        text.add(M + "talk.going.steal", "%s. We'll bring bigger sacks. Until tomorrow morning.", "%s. Da nehmen wir größere Säcke mit. Bis morgen früh.");
        text.add(M + "talk.going.rumours", "%s. I know a few people there who can't keep anything to themselves. Until tomorrow.", "%s. Da kenne ich ein paar Leute, die nichts für sich behalten können. Bis morgen.");
        text.add(M + "talk.going.spoil", "%s. I know someone with very hungry mice. Until tomorrow.", "%s. Ich kenne da jemanden mit sehr hungrigen Mäusen. Bis morgen.");
        text.add(M + "report.scout", "We were in %1$s, %2$s from here.", "Wir waren in %1$s, von hier %2$s.");
        text.add(M + "report.scout.nowhere", "We were in %s.", "Wir waren in %s.");
        text.add(M + "report.scout.guards.kingdom", "Guards on every wall, more than we could count.", "Auf jeder Mauer Wachen, mehr, als wir zählen konnten.");
        text.add(M + "report.scout.guards.duchy", "The castle is strong, and the guards don't sleep.", "Die Burg ist stark, und die Wachen schlafen nicht.");
        text.add(M + "report.scout.guards.principality", "The castle is strong, and the guards don't sleep.", "Die Burg ist stark, und die Wachen schlafen nicht.");
        text.add(M + "report.scout.guards.county", "There are a good many guards, but they get bored easily.", "Wachen haben sie genug, aber die langweilen sich schnell.");
        text.add(M + "report.scout.guards.march", "There are a good many guards, but they get bored easily.", "Wachen haben sie genug, aber die langweilen sich schnell.");
        text.add(M + "report.scout.guards.barony", "A handful of guards, and half of them were asleep.", "Eine Handvoll Wachen, und die Hälfte davon hat geschlafen.");
        text.add(M + "report.scout.firm", "The people are content.", "Die Leute sind zufrieden.");
        text.add(M + "report.scout.marches", "And now listen: they are gathering an army, and it is meant for you!", "Und jetzt hör gut zu: Sie sammeln ein Heer, und das gilt dir!");
        text.add(M + "report.scout.war", "They are at war with you, but no army is gathering yet.", "Sie führen Krieg gegen dich, aber noch sammelt sich dort kein Heer.");
        text.add(M + "report.scout.peace", "No one there is talking about war.", "Von Krieg spricht dort niemand.");
        text.add(M + "report.scout.you", "What they think of you: %s.", "So denkt man dort über dich: %s.");
        text.add(M + "report.steal", "%1$s will have to save for a while. Your share: %2$s.", "%1$s muss jetzt eine Weile sparen. Dein Anteil: %2$s.");
        text.add(M + "report.steal.caught", "It went wrong. In %s they were waiting for us, and now they know who sent us. I'm sorry.", "Das ging schief. In %s haben sie auf uns gewartet, und jetzt wissen sie, wer uns geschickt hat. Tut mir leid.");
        text.add(M + "report.rumours.firm", "In %s they laughed at us. People there are doing too well.", "In %s haben sie uns ausgelacht. Den Leuten dort geht es zu gut.");
        text.add(M + "report.rumours.restless", "In %s they are whispering on every corner now.", "In %s wird jetzt an jeder Ecke geflüstert.");
        text.add(M + "report.rumours.brittle", "In %s no one trusts anyone any more. One more push, and someone will reach for the throne.", "In %s traut keiner mehr dem anderen. Noch ein Stoß, und jemand greift nach dem Thron.");
        text.add(M + "report.rumours.torn", "In %s they are already fighting over the throne. You don't need us there any more.", "In %s streiten sie schon um den Thron. Dafür braucht ihr uns nicht mehr.");
        text.add(M + "report.spoil", "The mice feel very much at home in the stores of %s. In a siege they will only last half as long.", "In den Speichern von %s fühlen sich die Mäuse sehr wohl. Bei einer Belagerung halten sie dort nur noch halb so lange durch.");
        // ---- die Feder und der Befehl
        text.add(M + "feather.far", "The feather only trembles. It doesn't know the way from here.", "Die Feder zittert nur. Von hier aus kennt sie den Weg nicht.");
        text.add(M + "feather.nobody", "No one answers. There is nowhere to hide here.", "Niemand antwortet. Hier kann sich keiner verstecken.");
        text.add(M + "command.no_town", "You have to be in your own settlement for that", "Dafür musst du in deiner eigenen Siedlung sein");
        text.add(M + "command.busy", "They are already here", "Sie sind schon da");
        text.add(M + "command.nothing", "Nothing shiny lies in the chests of the settlement, or there is no way in", "In den Truhen der Siedlung liegt nichts, was glänzt, oder es gibt keinen Weg hinein");
        text.add(M + "command.come", "Three figures are sneaking up to your settlement", "Drei Gestalten schleichen auf deine Siedlung zu");
        text.add(M + "command.nest", "The nest of the Magpies: %1$s / %2$s", "Das Nest der Elstern: %1$s / %2$s");
        text.add(M + "command.no_place", "There is no room for the nest here (flat, untouched land in the Overworld is needed)", "Hier ist kein Platz für das Nest (es braucht ebenes, unberührtes Land in der Oberwelt)");
        text.add(M + "command.no_job", "They aren't working on anything right now", "Sie haben gerade keinen Auftrag");
        text.add(M + "command.anew", "The Magpies don't know you any more", "Die Elstern kennen dich nicht mehr");
    }
}
