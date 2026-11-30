package io.github.sirschrolli.kingdomsatwar.datagen;

/** Texte zum Herrschen (3.0.4): Steuern, Stimmung, Aufstand, Stadtkasse, Lehensdörfer, Heerbann, Erlasse, Spione, Reiter „Herrschaft“. */
final class ReignLang {
    private ReignLang() {}

    static void register(HeroLang.Text text) {
        // Steuern
        text.add("reign.kingdomsatwar.tax.none", "None", "Keine");
        text.add("reign.kingdomsatwar.tax.low", "Low", "Mild");
        text.add("reign.kingdomsatwar.tax.fair", "Fair", "Gerecht");
        text.add("reign.kingdomsatwar.tax.high", "High", "Hoch");
        text.add("reign.kingdomsatwar.tax.crushing", "Crushing", "Erdrückend");
        text.add("reign.kingdomsatwar.tax.set", "Taxes: %s", "Steuern: %s");

        // Stimmung und Aufstand
        text.add("reign.kingdomsatwar.unrest", "Unrest in %s: the citizens grumble about their lord.",
                "In %s gärt es: Die Bürger murren über ihren Herrn.");
        text.add("reign.kingdomsatwar.unrest.law", "In %s the citizens grumble – but the harsh law keeps them quiet.",
                "In %s murren die Bürger – doch das strenge Recht hält sie still.");
        text.add("reign.kingdomsatwar.uprising", "⚔ UPRISING in %s! %s citizens take up tools and torches against you.",
                "⚔ AUFSTAND in %s! %s Bürger greifen zu Werkzeug und Fackel.");
        text.add("reign.kingdomsatwar.uprising.hint", "Defeat them – whoever is beaten yields – or remit all taxes and they lay down their arms.",
                "Schlag sie nieder – wer besiegt ist, gibt auf – oder erlass alle Steuern, dann legen sie die Waffen nieder.");
        text.add("reign.kingdomsatwar.rebel_yields", "%s yields (%s of %s)", "%s gibt auf (%s von %s)");
        text.add("reign.kingdomsatwar.quelled", "The uprising in %s is put down. The citizens go back to work – sullen, but quiet.",
                "Der Aufstand in %s ist niedergeschlagen. Die Bürger gehen wieder an die Arbeit – verdrossen, aber still.");
        text.add("reign.kingdomsatwar.appeased", "The rebels in %s lay down their arms – the taxes are remitted.",
                "Die Aufständischen in %s legen die Waffen nieder – die Steuern sind erlassen.");
        text.add("message.kingdomsatwar.citizen.rebel", "%s wants nothing to do with you!", "%s will nichts von dir wissen!");
        text.add("message.kingdomsatwar.citizen.yielded", "%s begs for mercy.", "%s fleht um Gnade.");
        text.add("gui.kingdomsatwar.town.state.5", "in revolt", "im Aufstand");
        text.add("gui.kingdomsatwar.town.state.6", "yielded", "ergeben");

        // Stadtkasse, Lehen, Heerbann
        text.add("reign.kingdomsatwar.collected", "Collected %s from the treasury.", "%s aus der Stadtkasse genommen.");
        text.add("reign.kingdomsatwar.feast_over", "The feast days in %s end – the treasury is empty.",
                "Die Festtage in %s enden – die Stadtkasse ist leer.");
        text.add("reign.kingdomsatwar.levy", "The levy has come: %s men from %s fief villages, for one day.",
                "Der Heerbann ist da: %s Mann aus %s Lehensdörfern, für einen Tag.");
        text.add("reign.kingdomsatwar.levy_home", "%s goes home to his village.", "%s geht heim in sein Dorf.");

        // Erlasse
        String[][] decrees = {
                {"none", "No decree", "Kein Erlass", "", "", "", "", "", "", "", ""},
                {"market", "Market Charter", "Marktrecht",
                        "Taxes bring a quarter more, and the traders in your land give 5 % more.",
                        "Steuern bringen ein Viertel mehr, und die Händler in deinem Land geben 5 % mehr Rabatt.",
                        "The citizens grumble about the tolls (mood −1 a day).", "Die Bürger murren über die Zölle (Stimmung −1 am Tag).",
                        "+25 % taxes, traders −5 %", "+25 % Steuern, Händler −5 %", "Mood −1 a day", "Stimmung −1 am Tag"},
                {"corvee", "Corvée", "Frondienst",
                        "The peasants help on the building sites – your builders work faster.",
                        "Die Bauern helfen auf den Baustellen – deine Baumeister bauen schneller.",
                        "Labour without pay breeds bad blood (mood −2 a day).", "Fron ohne Lohn macht böses Blut (Stimmung −2 am Tag).",
                        "Builders work faster", "Baumeister bauen schneller", "Mood −2 a day", "Stimmung −2 am Tag"},
                {"conscription", "Conscription", "Wehrpflicht",
                        "The levy brings three men per fief village and may be called every second day.",
                        "Der Heerbann stellt drei Mann je Lehensdorf und darf jeden zweiten Tag gerufen werden.",
                        "Sons are taken from their families (mood −2 a day).", "Die Söhne werden den Familien genommen (Stimmung −2 am Tag).",
                        "Levy: 3 men per village, every 2 days", "Heerbann: 3 Mann je Dorf, alle 2 Tage", "Mood −2 a day", "Stimmung −2 am Tag"},
                {"harsh_law", "Harsh Law", "Strenges Recht",
                        "No uprising breaks out, however angry the citizens are.", "Kein Aufstand bricht los, wie zornig die Bürger auch sind.",
                        "Fear rules the streets (mood −3 a day).", "Angst regiert die Gassen (Stimmung −3 am Tag).",
                        "No uprisings", "Keine Aufstände", "Mood −3 a day", "Stimmung −3 am Tag"},
                {"feast", "Feast Days", "Festtage",
                        "Music, ale and roast: mood +5 a day.", "Musik, Bier und Braten: Stimmung +5 am Tag.",
                        "Costs 1 silver a day from the treasury – when it is empty, the feast ends.",
                        "Kostet jeden Tag 1 Silber aus der Stadtkasse – ist sie leer, endet das Fest.",
                        "Mood +5 a day", "Stimmung +5 am Tag", "Costs 1 silver a day", "Kostet 1 Silber am Tag"}};
        for (String[] d : decrees) {
            text.add("reign.kingdomsatwar.decree." + d[0], d[1], d[2]);
            if (!d[3].isEmpty()) {
                text.add("reign.kingdomsatwar.decree." + d[0] + ".pro", d[3], d[4]);
                text.add("reign.kingdomsatwar.decree." + d[0] + ".con", d[5], d[6]);
                text.add("reign.kingdomsatwar.decree." + d[0] + ".short_pro", d[7], d[8]);
                text.add("reign.kingdomsatwar.decree." + d[0] + ".short_con", d[9], d[10]);
                text.add("reign.kingdomsatwar.decree.set." + d[0], "Proclaimed: " + d[1] + ".", "Verkündet: " + d[2] + ".");
            }
        }
        text.add("reign.kingdomsatwar.decree.set.none", "The decree is revoked.", "Der Erlass ist aufgehoben.");
        text.add("reign.kingdomsatwar.decree.herald", "⚜ Hear ye! In %s the following now applies: %s.", "⚜ Hört, hört! In %s gilt nun: %s.");

        // Spione
        text.add("reign.kingdomsatwar.spy.sent.plans", "A spy sets out for %s to steal its war plans.",
                "Ein Spion bricht nach %s auf, um die Kriegspläne zu stehlen.");
        text.add("reign.kingdomsatwar.spy.sent.sabotage", "A saboteur sets out for %s.", "Ein Saboteur bricht nach %s auf.");
        text.add("reign.kingdomsatwar.spy.sent.rumours", "A spy sets out for %s to spread rumours.",
                "Ein Spion bricht nach %s auf, um Gerüchte zu streuen.");
        text.add("reign.kingdomsatwar.spy.plans", "Your spy is back from %s with its war plans! For three days your soldiers strike its warriors harder.",
                "Dein Spion ist mit den Kriegsplänen von %s zurück! Drei Tage lang treffen deine Soldaten seine Krieger härter.");
        text.add("reign.kingdomsatwar.spy.plans.where", "The castle lies about %s blocks %s of %s (x %s, z %s). Guards: %s of %s.",
                "Die Burg liegt etwa %s Blöcke %s von %s (x %s, z %s). Wachen: %s von %s.");
        text.add("reign.kingdomsatwar.spy.plans.guards", "Guards: %s of %s.", "Wachen: %s von %s.");
        text.add("reign.kingdomsatwar.spy.sabotage", "Your saboteur struck in %s: for three days no guards are replaced, and its warriors strike weaker.",
                "Dein Saboteur hat in %s zugeschlagen: Drei Tage lang rücken keine Wachen nach, und seine Krieger schlagen schwächer zu.");
        text.add("reign.kingdomsatwar.spy.rumours",
                "Rumours of weakness spread in %s: for three days its knights and captains yield twice as often, and peace costs a third less.",
                "In %s gehen Gerüchte über die Schwäche des Herrschers um: Drei Tage lang ergeben sich seine Ritter und Hauptleute doppelt so oft, und Frieden kostet ein Drittel weniger.");
        text.add("reign.kingdomsatwar.spy.failed", "Your spy returns from %s empty-handed.", "Dein Spion kehrt mit leeren Händen aus %s zurück.");
        text.add("reign.kingdomsatwar.spy.caught", "⚔ Your spy was caught in %s! %s takes it as a declaration of war.",
                "⚔ Dein Spion wurde in %s gefasst! %s sieht darin eine Kriegserklärung.");
        text.add("reign.kingdomsatwar.spy.caught_war", "Your spy was caught in %s – %s has him thrown into the dungeon.",
                "Dein Spion wurde in %s gefasst – %s lässt ihn in den Kerker werfen.");
        String[][] compass = {{"north", "north", "nördlich"}, {"northeast", "northeast", "nordöstlich"}, {"east", "east", "östlich"},
                {"southeast", "southeast", "südöstlich"}, {"south", "south", "südlich"}, {"southwest", "southwest", "südwestlich"},
                {"west", "west", "westlich"}, {"northwest", "northwest", "nordwestlich"}};
        for (String[] c : compass) {
            text.add("reign.kingdomsatwar.compass." + c[0], c[1], c[2]);
        }

        // Abgelehnt
        text.add("reign.kingdomsatwar.refused.not_ruler", "Only the lord and his co-rulers may do that.",
                "Das dürfen nur der Herr und seine Mitregenten.");
        text.add("reign.kingdomsatwar.refused.not_crowned", "Only a crowned ruler issues decrees.", "Nur ein gekrönter Herrscher erlässt Gesetze.");
        text.add("reign.kingdomsatwar.refused.decree_today", "The decree changed today already – tomorrow again.",
                "Der Erlass wurde heute schon geändert – morgen wieder.");
        text.add("reign.kingdomsatwar.refused.feast", "Feast days need %s in the treasury.", "Für Festtage muss %s in der Stadtkasse liegen.");
        text.add("reign.kingdomsatwar.refused.empty", "The treasury is empty.", "Die Stadtkasse ist leer.");
        text.add("reign.kingdomsatwar.refused.no_fiefs", "No village lies in your land.", "In deinem Land liegt kein Dorf.");
        text.add("reign.kingdomsatwar.refused.levy_day", "The levy can be called again tomorrow.", "Der Heerbann kann morgen wieder gerufen werden.");
        text.add("reign.kingdomsatwar.refused.levy_days", "The levy can be called again in %s days.",
                "Der Heerbann kann in %s Tagen wieder gerufen werden.");
        text.add("reign.kingdomsatwar.refused.spy_away", "Your spy is still away.", "Dein Spion ist noch unterwegs.");
        text.add("reign.kingdomsatwar.refused.unknown_realm", "You don't know that realm.", "Dieses Reich kennst du nicht.");
        text.add("reign.kingdomsatwar.refused.poor", "A spy costs %s.", "Ein Spion kostet %s.");

        // der Reiter „Herrschaft“
        text.add("gui.kingdomsatwar.town.tab.reign", "Rule", "Herrschaft");
        text.add("gui.kingdomsatwar.town.reign.taxes", "Taxes", "Steuern");
        text.add("gui.kingdomsatwar.town.reign.per_day", "a day", "am Tag");
        text.add("gui.kingdomsatwar.town.reign.per_day_short", "/day", "/Tag");
        text.add("gui.kingdomsatwar.town.reign.tax_line", "%s – %s per citizen", "%s – %s je Bürger");
        text.add("gui.kingdomsatwar.town.reign.tax_free", "%s – the citizens pay nothing", "%s – die Bürger zahlen nichts");
        text.add("gui.kingdomsatwar.town.reign.tax.pays", "%s per citizen and day", "%s je Bürger und Tag");
        text.add("gui.kingdomsatwar.town.reign.tax.free", "The citizens pay nothing", "Die Bürger zahlen nichts");
        text.add("gui.kingdomsatwar.town.reign.tax.mood", "Mood: %s a day", "Stimmung: %s am Tag");
        text.add("gui.kingdomsatwar.town.reign.tax.mood_steady", "Mood stays as it is", "Die Stimmung bleibt, wie sie ist");
        text.add("gui.kingdomsatwar.town.reign.tax.appease", "Ends the uprising: the rebels lay down their arms",
                "Beendet den Aufstand: Die Aufständischen legen die Waffen nieder");
        text.add("gui.kingdomsatwar.town.reign.mood", "Mood", "Stimmung");
        text.add("gui.kingdomsatwar.town.reign.mood.jubilant", "Jubilant", "Begeistert");
        text.add("gui.kingdomsatwar.town.reign.mood.content", "Content", "Zufrieden");
        text.add("gui.kingdomsatwar.town.reign.mood.calm", "Calm", "Ruhig");
        text.add("gui.kingdomsatwar.town.reign.mood.grumbling", "Grumbling", "Murrend");
        text.add("gui.kingdomsatwar.town.reign.mood.angry", "Angry", "Aufgebracht");
        text.add("gui.kingdomsatwar.town.reign.trend.up", "+%s a day", "+%s am Tag");
        text.add("gui.kingdomsatwar.town.reign.trend.down", "−%s a day", "−%s am Tag");
        text.add("gui.kingdomsatwar.town.reign.trend.steady", "steady", "gleichbleibend");
        text.add("gui.kingdomsatwar.town.reign.rising", "UPRISING! %s of %s still fight", "AUFSTAND! %s von %s kämpfen noch");
        text.add("gui.kingdomsatwar.town.reign.unrest", "Unrest – uprising tomorrow: %s %%", "Es gärt – Aufstand morgen: %s %%");
        text.add("gui.kingdomsatwar.town.reign.mood.hint.value", "Mood %s of 100", "Stimmung %s von 100");
        text.add("gui.kingdomsatwar.town.reign.mood.hint.tax", "Taxes (%s): %s", "Steuern (%s): %s");
        text.add("gui.kingdomsatwar.town.reign.mood.hint.decree", "Decree (%s): %s", "Erlass (%s): %s");
        text.add("gui.kingdomsatwar.town.reign.mood.hint.hunger", "Hungry citizens: %s", "Hungernde Bürger: %s");
        text.add("gui.kingdomsatwar.town.reign.mood.hint.rule",
                "Below 25 there is unrest: every morning an uprising may break out – the angrier, the likelier.",
                "Unter 25 gärt es: Jeden Morgen kann ein Aufstand losbrechen – je zorniger, desto eher.");
        text.add("gui.kingdomsatwar.town.reign.treasury", "Treasury", "Stadtkasse");
        text.add("gui.kingdomsatwar.town.reign.collect", "Collect", "Einnehmen");
        text.add("gui.kingdomsatwar.town.reign.collect.hint", "Take what lies in the treasury. It holds at most a week's income (%s).",
                "Nimm, was in der Stadtkasse liegt. Sie fasst höchstens, was in einer Woche einkommt (%s).");
        text.add("gui.kingdomsatwar.town.reign.income.rising", "No taxes during the uprising", "Im Aufstand keine Steuern");
        text.add("gui.kingdomsatwar.town.reign.income.hint", "A day: %s in taxes, %s from the fief villages",
                "Am Tag: %s Steuern, %s aus den Lehensdörfern");
        text.add("gui.kingdomsatwar.town.reign.fiefs", "Fief villages: %s", "Lehensdörfer: %s");
        text.add("gui.kingdomsatwar.town.reign.no_fiefs", "No village in your land", "Kein Dorf in deinem Land");
        text.add("gui.kingdomsatwar.town.reign.fiefs.hint",
                "Villages inside your staked-out land are your fiefs: each pays %s a day into the treasury and sends men when you call the levy.",
                "Dörfer in deinem abgesteckten Land sind deine Lehen: Jedes zahlt %s am Tag in die Stadtkasse und schickt Männer, wenn du den Heerbann rufst.");
        text.add("gui.kingdomsatwar.town.reign.no_fiefs.hint", "Stake out land with border stones – the villages inside it become your fiefs.",
                "Stecke mit Grenzsteinen Land ab – die Dörfer darin werden deine Lehen.");
        text.add("gui.kingdomsatwar.town.reign.levy", "Levy", "Heerbann");
        text.add("gui.kingdomsatwar.town.reign.levy.call", "Call the levy", "Heerbann rufen");
        text.add("gui.kingdomsatwar.town.reign.levy.men", "%s men", "%s Mann");
        text.add("gui.kingdomsatwar.town.reign.levy.tomorrow", "again tomorrow", "morgen wieder");
        text.add("gui.kingdomsatwar.town.reign.levy.days", "in %s days", "in %s Tagen");
        text.add("gui.kingdomsatwar.town.reign.levy.hint",
                "Peasants from your fief villages – spearmen and archers – march with you for a day, then go home. Called again after %s days.",
                "Bauern aus deinen Lehensdörfern – Spießträger und Bogenschützen – ziehen einen Tag mit dir und gehen dann heim. Wieder nach %s Tagen.");
        text.add("gui.kingdomsatwar.town.reign.decree", "Royal Decree", "Königlicher Erlass");
        text.add("gui.kingdomsatwar.town.reign.decree.none", "No decree in force.", "Kein Erlass in Kraft.");
        text.add("gui.kingdomsatwar.town.reign.decree.choose", "Every law has its price.", "Jedes Gesetz hat seinen Preis.");
        text.add("gui.kingdomsatwar.town.reign.decree.crown_only", "Only a crowned ruler issues decrees.", "Nur ein gekrönter Herrscher erlässt Gesetze.");
        text.add("gui.kingdomsatwar.town.reign.decree.revoke", "Click to revoke", "Klicken: aufheben");
        text.add("gui.kingdomsatwar.town.reign.decree.proclaim", "Click to proclaim", "Klicken: verkünden");
        text.add("gui.kingdomsatwar.town.reign.decree.locked", "A decree changes at most once a day.", "Ein Erlass ändert sich höchstens einmal am Tag.");
        text.add("gui.kingdomsatwar.town.reign.spies", "Spies", "Spione");
        text.add("gui.kingdomsatwar.town.reign.spies.none", "You know no realm yet to send spies to.",
                "Du kennst noch kein Reich, in das du Spione schicken kannst.");
        text.add("gui.kingdomsatwar.town.reign.spies.target", "Target – scroll or click the arrows", "Ziel – blättern mit Mausrad oder Pfeilen");
        text.add("gui.kingdomsatwar.town.reign.mission.plans", "Plans", "Pläne");
        text.add("gui.kingdomsatwar.town.reign.mission.sabotage", "Sabotage", "Sabotage");
        text.add("gui.kingdomsatwar.town.reign.mission.rumours", "Rumours", "Gerüchte");
        text.add("gui.kingdomsatwar.town.reign.mission.plans.hint",
                "Steal the war plans: learn where the castle lies and how many guard it; for three days your soldiers strike its warriors harder.",
                "Kriegspläne stehlen: Du erfährst, wo die Burg liegt und wie viele sie bewachen; drei Tage lang treffen deine Soldaten seine Krieger härter.");
        text.add("gui.kingdomsatwar.town.reign.mission.sabotage.hint",
                "Sabotage: for three days no fallen guards are replaced, and its warriors strike weaker.",
                "Sabotage: Drei Tage lang rücken keine gefallenen Wachen nach, und seine Krieger schlagen schwächer zu.");
        text.add("gui.kingdomsatwar.town.reign.mission.rumours.hint",
                "Spread rumours: for three days its knights and captains yield twice as often, and peace costs a third less.",
                "Gerüchte streuen: Drei Tage lang ergeben sich seine Ritter und Hauptleute doppelt so oft, und Frieden kostet ein Drittel weniger.");
        text.add("gui.kingdomsatwar.town.reign.mission.chance", "Chance of success: %s %%", "Aussicht auf Erfolg: %s %%");
        text.add("gui.kingdomsatwar.town.reign.mission.cost", "Costs %s · back after half a day", "Kostet %s · zurück nach einem halben Tag");
        text.add("gui.kingdomsatwar.town.reign.mission.risk", "If he is caught, the realm takes it as a declaration of war.",
                "Wird er gefasst, gilt das als Kriegserklärung.");
        text.add("gui.kingdomsatwar.town.reign.spies.away", "%s: back in %s min.", "%s: noch %s Min.");
        text.add("gui.kingdomsatwar.town.reign.spies.away.hint", "Your spy is in %s.", "Dein Spion ist in %s.");
        text.add("gui.kingdomsatwar.town.reign.spies.report.success", "✔ %s in %s", "✔ %s in %s");
        text.add("gui.kingdomsatwar.town.reign.spies.report.failed", "✘ %s in %s – in vain", "✘ %s in %s – vergebens");
        text.add("gui.kingdomsatwar.town.reign.spies.report.caught", "⚔ %s in %s – caught!", "⚔ %s in %s – gefasst!");
        text.add("gui.kingdomsatwar.town.reign.spies.idle", "A spy stays away for half a day.", "Ein Spion bleibt einen halben Tag fort.");
    }
}
