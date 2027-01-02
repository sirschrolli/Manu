package io.github.sirschrolli.kingdomsatwar.datagen;

/** Texte der Kriege der Reiche untereinander: Boten, Feldschlachten, Schlachtfelder, Vasallen (seit 2.0, Teil 10). */
final class FeudLang {
    private FeudLang() {}

    static void register(WarLang.Text text) {
        // warum sie sich streiten – und was der Bote dazu sagt (beide Seiten natürlich genau umgekehrt)
        cause(text, 0, "It began with a boundary stone that had been moved.", "Es begann mit einem versetzten Grenzstein.",
                "%s moved our boundary stone. Twelve paces! We will not stand for it.", "%s hat unseren Grenzstein versetzt. Zwölf Schritte! Das lassen wir uns nicht gefallen.");
        cause(text, 1, "It is about a dowry that was never paid.", "Es geht um eine Mitgift, die nie bezahlt wurde.",
                "%s has owed us a dowry for three summers. Now we will fetch it.", "%s schuldet uns eine Mitgift. Seit drei Sommern! Jetzt holen wir sie uns.");
        cause(text, 2, "On a hunt, the wrong stag was shot – in the wrong forest.", "Bei der Jagd fiel der falsche Hirsch – im falschen Wald.",
                "%s hunted in our forest. The biggest stag of all!", "%s hat in unserem Wald gejagt. Den größten Hirsch von allen!");
        cause(text, 3, "A caravan was robbed, and each blames the other.", "Ein Händlerzug wurde überfallen, und jeder gibt dem anderen die Schuld.",
                "Our caravan was robbed. %s is behind it, who else?", "Unser Händlerzug wurde überfallen. Dahinter steckt %s, wer sonst?");
        cause(text, 4, "Both lay claim to the same silver mine.", "Beide beanspruchen dasselbe Silberbergwerk.",
                "The silver mine is ours. %s claims otherwise.", "Das Silberbergwerk gehört uns. %s behauptet das Gegenteil.");
        cause(text, 5, "Someone cheated at the tourney. So both of them say.", "Beim Turnier wurde betrogen. Sagen beide.",
                "%s cheated at the tourney. The lance was hollow!", "%s hat beim Turnier betrogen. Die Lanze war hohl!");
        cause(text, 6, "A messenger came home without his beard.", "Ein Bote kam ohne seinen Bart nach Hause.",
                "%s shaved off our messenger's beard. A disgrace!", "%s hat unserem Boten den Bart abgeschnitten. Eine Schande!");
        cause(text, 7, "It is about an old inheritance and a will with two seals.", "Es geht um ein altes Erbe und ein Testament mit zwei Siegeln.",
                "The will is genuine. %s calls it a forgery.", "Das Testament ist echt. %s nennt es eine Fälschung.");

        text.add("feud.kingdomsatwar.outbreak", "War! %1$s and %2$s take the field against each other.", "Krieg! %1$s und %2$s ziehen gegeneinander ins Feld.");
        text.add("feud.kingdomsatwar.march.today", "%1$s and %2$s will meet in battle today around noon: %3$s.", "%1$s und %2$s treffen sich heute gegen Mittag zur Schlacht: %3$s.");
        text.add("feud.kingdomsatwar.march.tomorrow", "%1$s and %2$s will meet in battle tomorrow around noon: %3$s.", "%1$s und %2$s treffen sich morgen gegen Mittag zur Schlacht: %3$s.");
        text.add("feud.kingdomsatwar.where", "about %1$s blocks to the %2$s, near %3$s / %4$s", "rund %1$s Blöcke im %2$s, bei %3$s / %4$s");
        text.add("feud.kingdomsatwar.drawn", "The armies of %1$s and %2$s stand face to face. It is about to begin.", "Die Heere von %1$s und %2$s stehen sich gegenüber. Gleich geht es los.");
        text.add("feud.kingdomsatwar.battle.title", "To battle!", "Zur Schlacht!");
        text.add("feud.kingdomsatwar.battle.subtitle", "%1$s against %2$s", "%1$s gegen %2$s");
        text.add("feud.kingdomsatwar.battle.hint", "You can watch or join in. Your first blow decides whose side you are on.", "Du kannst zusehen oder mitkämpfen. Dein erster Hieb entscheidet, auf wessen Seite du stehst.");
        text.add("feud.kingdomsatwar.sided", "You are now fighting for %s.", "Du kämpfst jetzt für %s.");
        text.add("feud.kingdomsatwar.bar", "%1$s %2$s  :  %3$s %4$s", "%1$s %2$s  :  %3$s %4$s");
        text.add("feud.kingdomsatwar.won.seen", "%1$s has won the battle against %2$s. %3$s warriors have fallen. Battles won: %4$s", "%1$s hat die Schlacht gegen %2$s gewonnen. %3$s Krieger sind gefallen. Siege: %4$s");
        text.add("feud.kingdomsatwar.won.far", "News from the battlefield: %1$s has beaten %2$s. %3$s warriors have fallen. Battles won: %4$s", "Nachricht vom Schlachtfeld: %1$s hat %2$s geschlagen. %3$s Krieger sind gefallen. Siege: %4$s");
        text.add("feud.kingdomsatwar.lull", "Both armies gather new strength. They will meet again in a day or two.", "Beide Heere sammeln neue Kraft. In ein, zwei Tagen treffen sie sich wieder.");
        text.add("feud.kingdomsatwar.deeds", "Your deeds on the field: %s", "Deine Taten auf dem Feld: %s");
        text.add("feud.kingdomsatwar.paid", "%1$s pays you: %2$s.", "%1$s zahlt dir deinen Lohn: %2$s.");
        text.add("feud.kingdomsatwar.thanks", "%1$s thanks you with %2$s.", "%1$s dankt dir mit %2$s.");
        text.add("feud.kingdomsatwar.absent", "%s has won – without you. They keep the rest of the gold.", "%s hat gewonnen – ohne dich. Den Rest des Goldes behalten sie.");
        text.add("feud.kingdomsatwar.end.castle", "The war is over! The banner of %1$s now flies over the castle of %2$s.", "Der Krieg ist aus! Über der Burg von %2$s weht jetzt das Banner von %1$s.");
        text.add("feud.kingdomsatwar.end.tribute", "The war is over! %2$s pays tribute to %1$s.", "Der Krieg ist aus! %2$s zahlt jetzt Tribut an %1$s.");
        text.add("feud.kingdomsatwar.void", "%1$s and %2$s lay down their arms.", "%1$s und %2$s legen die Waffen nieder.");
        text.add("feud.kingdomsatwar.favour", "%s owes you a favour: The envoy at court will send you troops at any time.", "%s schuldet dir einen Gefallen: Der Gesandte am Hof schickt dir jederzeit Waffenhilfe.");
        text.add("feud.kingdomsatwar.land", "%1$s gives you land: Your own land may reach %2$s blocks further, and you may set boundary stones in theirs without a war.", "%1$s schenkt dir Land: Dein eigenes Land darf %2$s Blöcke weiter reichen, und auf ihrem Boden darfst du Grenzsteine setzen, ohne dass es Krieg gibt.");
        text.add("feud.kingdomsatwar.land.gold", "You have enough land already, says %1$s, and sends %2$s instead.", "Land hast du genug, findet %1$s, und schickt dir stattdessen %2$s.");
        text.add("feud.kingdomsatwar.favour.used", "%s has returned the favour.", "%s hat den Gefallen eingelöst.");
        text.add("feud.kingdomsatwar.grudge", "%s has not forgotten whose side you were on: War!", "%s hat nicht vergessen, auf wessen Seite du standest: Krieg!");
        text.add("feud.kingdomsatwar.under", "under the banner of %s", "unter dem Banner von %s");
        text.add("feud.kingdomsatwar.dragged", "%1$s stands by %2$s and is now at war with you, too.", "%1$s steht zu %2$s und liegt jetzt auch mit dir im Krieg.");
        text.add("feud.kingdomsatwar.freed", "%s is free again.", "%s ist wieder frei.");

        text.add("command.kingdomsatwar.war.no_neighbours", "There are no two realms near you that could fall out with each other.", "In deiner Nähe gibt es keine zwei Reiche, die sich streiten könnten.");
        text.add("command.kingdomsatwar.war.feud", "%1$s and %2$s are at war with each other.", "%1$s und %2$s liegen jetzt miteinander im Krieg.");
        text.add("command.kingdomsatwar.war.battle", "The armies are drawing up in front of you.", "Vor dir marschieren die Heere auf.");

        // der Bote
        text.add("feud.kingdomsatwar.messenger", "Messenger from %s", "Bote aus %s");
        text.add("feud.kingdomsatwar.messenger.comes", "A messenger from %s is coming towards you.", "Ein Bote aus %s kommt auf dich zu.");
        text.add("feud.kingdomsatwar.messenger.done", "He has his answer and wants to go home.", "Er hat seine Antwort und will heim.");
        text.add("feud.kingdomsatwar.messenger.other", "He is looking for someone else.", "Er sucht jemand anderen.");
        text.add("feud.kingdomsatwar.messenger.late", "Too late, the battle has already begun.", "Zu spät, die Schlacht hat schon begonnen.");
        text.add("feud.kingdomsatwar.peace", "That also means peace between you and %s.", "Damit herrscht auch Frieden zwischen dir und %s.");
        text.add("feud.kingdomsatwar.accepted", "You fight for %1$s. You get %2$s now and %3$s after the victory.", "Du kämpfst für %1$s. Du bekommst %2$s sofort und %3$s nach dem Sieg.");
        text.add("feud.kingdomsatwar.both", "Now you have gold from both sides. One of them will notice …", "Jetzt hast du Gold von beiden Seiten. Einer von ihnen wird es merken …");
        text.add("feud.kingdomsatwar.haggled", "That is too much! The messenger from %s turns around and leaves.", "Das ist zu viel! Der Bote aus %s dreht sich um und geht.");
        text.add("feud.kingdomsatwar.refused", "You stay out of it. The messenger from %s nods and leaves.", "Du hältst dich heraus. Der Bote aus %s nickt und geht.");
        text.add("feud.kingdomsatwar.betrayed", "Treason! You took the gold of %s and struck down their men. That means war.", "Verrat! Du hast das Gold von %s genommen und schlägst ihre Leute. Das bedeutet Krieg.");
        text.add("gui.kingdomsatwar.feud.title", "A messenger seeks your help", "Ein Bote wirbt um dich");
        text.add("gui.kingdomsatwar.feud.from", "Messenger from %s", "Bote aus %s");
        text.add("gui.kingdomsatwar.feud.distance", "Field: %s blocks", "Feld: %s Blöcke");
        text.add("gui.kingdomsatwar.feud.ask", "Will you fight with us against %s?", "Kämpfst du mit uns gegen %s?");
        text.add("gui.kingdomsatwar.feud.accept", "Accept", "Annehmen");
        text.add("gui.kingdomsatwar.feud.accept.desc", "Half now, the rest after the victory. In the end there is land.", "Die Hälfte sofort, der Rest nach dem Sieg. Am Ende winkt Land.");
        text.add("gui.kingdomsatwar.feud.accept.peace", "And peace with %s. Half now, the rest after the victory, land in the end.", "Dazu Frieden mit %s. Hälfte sofort, Rest nach dem Sieg, am Ende Land.");
        text.add("gui.kingdomsatwar.feud.accept.both", "Careful: You already took gold from %s.", "Vorsicht: Du hast schon Gold von %s genommen.");
        text.add("gui.kingdomsatwar.feud.haggle", "Demand more", "Mehr verlangen");
        text.add("gui.kingdomsatwar.feud.haggle.desc", "Half as much again – or he simply leaves.", "Um die Hälfte mehr – oder er geht einfach.");
        text.add("gui.kingdomsatwar.feud.haggle.done", "There is nothing more to be had.", "Mehr ist nicht drin.");
        text.add("gui.kingdomsatwar.feud.refuse", "Refuse", "Ablehnen");
        text.add("gui.kingdomsatwar.feud.refuse.desc", "You stay out of it.", "Du hältst dich heraus.");

        // die Karte der Reiche
        text.add("gui.kingdomsatwar.chart.open", "Map of the Realms", "Karte der Reiche");
        text.add("gui.kingdomsatwar.chart.title", "Map of the Realms", "Karte der Reiche");
        text.add("gui.kingdomsatwar.chart.wars", "Wars: %s", "Kriege: %s");
        text.add("gui.kingdomsatwar.chart.list", "Realm against realm", "Reich gegen Reich");
        text.add("gui.kingdomsatwar.chart.peace", "At the moment nobody is at war with anybody. It will not stay that way.", "Gerade liegt niemand mit niemandem im Krieg. Das bleibt nicht so.");
        text.add("gui.kingdomsatwar.chart.stage.tension", "Envoys ride out", "Boten reiten");
        text.add("gui.kingdomsatwar.chart.stage.today", "Battle today", "Schlacht heute");
        text.add("gui.kingdomsatwar.chart.stage.tomorrow", "Battle tomorrow", "Schlacht morgen");
        text.add("gui.kingdomsatwar.chart.stage.battle", "Battle rages!", "Es wird gekämpft!");
        text.add("gui.kingdomsatwar.chart.stage.lull", "Gathering strength", "Sie sammeln sich");
        text.add("gui.kingdomsatwar.chart.field", "Battlefield: %1$s / %2$s", "Schlachtfeld: %1$s / %2$s");
        text.add("gui.kingdomsatwar.chart.seat", "Castle: %1$s / %2$s", "Burg: %1$s / %2$s");
        text.add("gui.kingdomsatwar.chart.standing.peace", "Lives in peace with you", "Lebt mit dir in Frieden");
        text.add("gui.kingdomsatwar.chart.standing.war", "Is at war with you", "Liegt mit dir im Krieg");
        text.add("gui.kingdomsatwar.chart.standing.trade", "Trades with you", "Handelt mit dir");
        text.add("gui.kingdomsatwar.chart.standing.alliance", "Is your ally", "Ist mit dir verbündet");
        text.add("gui.kingdomsatwar.chart.standing.conquered", "Belongs to you", "Gehört dir");
        text.add("gui.kingdomsatwar.chart.unknown", "Unknown land", "Unbekanntes Land");
        text.add("gui.kingdomsatwar.chart.unknown.desc", "You have never been there.", "Dort warst du noch nie.");
        text.add("gui.kingdomsatwar.chart.hint", "Point at a land to learn more about it.", "Zeig auf ein Land, um mehr zu erfahren.");

        // was bleibt
        text.add("block.kingdomsatwar.battle_relic", "Battlefield Find", "Fundstück vom Schlachtfeld");
        text.add("block.kingdomsatwar.battle_wreck", "Wreckage of Battle", "Trümmer der Schlacht");
        text.add("block.kingdomsatwar.war_grave", "Grave of the Fallen", "Grab der Gefallenen");
        text.add("feud.kingdomsatwar.grave.men", "Here rest %1$s warriors from %2$s.", "Hier ruhen %1$s Krieger aus %2$s.");
        text.add("feud.kingdomsatwar.grave.own", "Here rests %s.", "Hier ruht %s.");
        text.add("feud.kingdomsatwar.grave.owns", "Here rest %s.", "Hier ruhen %s.");
        text.add("feud.kingdomsatwar.grave.unknown", "Here rest those whose names nobody knows any more.", "Hier ruhen die, deren Namen niemand mehr weiß.");
        text.add("feud.kingdomsatwar.grave.day", "Fallen on day %s.", "Gefallen am %s. Tag.");
        text.add("entity.kingdomsatwar.realm_messenger", "Messenger", "Bote");
        text.add("subtitles.kingdomsatwar.war.battle.far", "A battle rages far away", "In der Ferne tobt eine Schlacht");
        text.add("subtitles.kingdomsatwar.war.march", "An army marches", "Ein Heer marschiert");
        text.add("subtitles.kingdomsatwar.war.charge", "An army charges", "Ein Heer stürmt los");
        text.add("subtitles.kingdomsatwar.war.clash", "Two armies clash", "Zwei Heere prallen aufeinander");
        text.add("subtitles.kingdomsatwar.war.arrows", "Arrows hail down", "Es hagelt Pfeile");
    }

    private static void cause(WarLang.Text text, int number, String en, String de, String pleaEn, String pleaDe) {
        text.add("feud.kingdomsatwar.cause." + number, en, de);
        text.add("feud.kingdomsatwar.plea." + number, pleaEn, pleaDe);
    }
}
