package io.github.sirschrolli.kingdomsatwar.datagen;

/**
 * Übersetzungen der Wirtschaft (Münzen, Stadt, Bürger, Handel, Ansehen, Krönung) – Englisch und Deutsch.
 */
final class EconomyLang {
    /** Ein Eintrag: Schlüssel, Englisch, Deutsch. */
    interface Text {
        void add(String key, String english, String deutsch);
    }

    private EconomyLang() {}

    static void register(Text t) {
        coins(t);
        town(t);
        professions(t);
        buildings(t);
        townScreen(t);
        storage(t);
        messages(t);
        trade(t);
        crown(t);
    }

    private static void coins(Text t) {
        t.add("item.kingdomsatwar.bronze_coin", "Bronze Coin", "Bronzemünze");
        t.add("item.kingdomsatwar.silver_coin", "Silver Coin", "Silbermünze");
        t.add("item.kingdomsatwar.gold_coin", "Gold Coin", "Goldmünze");
        t.add("coin.kingdomsatwar.bronze", "%s Bronze", "%s Bronze");
        t.add("coin.kingdomsatwar.silver", "%s Silver", "%s Silber");
        t.add("coin.kingdomsatwar.gold", "%s Gold", "%s Gold");
        t.add("item.kingdomsatwar.coin.value", "Worth %s", "Wert: %s");
        t.add("item.kingdomsatwar.coin.stack_value", "Stack worth %s", "Stapel: %s");
        t.add("item.kingdomsatwar.coin.combine", "Use: change 9 into one %s", "Rechtsklick: 9 in eine %s wechseln");
        t.add("item.kingdomsatwar.coin.split", "Sneak + use: change one into nine smaller coins",
                "Schleichen + Rechtsklick: eine in neun kleinere wechseln");
        t.add("message.kingdomsatwar.coin.need_nine", "You need nine of them to exchange", "Zum Wechseln brauchst du neun Stück");
        t.add("gui.kingdomsatwar.recruitment.pay", "Pay: %s", "Sold: %s");
        t.add("gui.kingdomsatwar.recruitment.purse", "Your purse: %s", "Deine Börse: %s");
    }

    private static void town(Text t) {
        t.add("block.kingdomsatwar.town_banner", "Town Banner", "Stadtbanner");
        t.add("lore.kingdomsatwar.town_banner.1", "Place it to found your settlement.", "Aufstellen gründet deine Siedlung.");
        t.add("lore.kingdomsatwar.town_banner.2", "Use it to hire citizens and take blueprints.",
                "Rechtsklick: Bürger anheuern und Baupläne nehmen.");
        t.add("lore.kingdomsatwar.town_banner.3", "Only you can take your banner down.", "Nur du kannst dein Banner abbauen.");
        t.add("entity.kingdomsatwar.citizen", "Citizen", "Bürger");

        t.add("item.kingdomsatwar.blueprint", "Blueprint", "Bauplan");
        t.add("item.kingdomsatwar.blueprint.of", "Blueprint: %s", "Bauplan: %s");
        t.add("item.kingdomsatwar.blueprint.price", "Cost: %s", "Kosten: %s");
        t.add("item.kingdomsatwar.blueprint.size", "Size: %s × %s blocks", "Größe: %s × %s Blöcke");
        t.add("item.kingdomsatwar.blueprint.beds", "Beds: %s", "Betten: %s");
        t.add("item.kingdomsatwar.blueprint.use", "Use on the ground: set up the building site in front of you (entrance faces you)",
                "Rechtsklick auf den Boden: Baustelle vor dir einrichten (der Eingang zeigt zu dir)");
        t.add("item.kingdomsatwar.blueprint.turn", "Sneak + use: turn the plan", "Schleichen + Rechtsklick: Plan drehen");
        t.add("item.kingdomsatwar.map.seal_circle", "Map to the Seal Circle", "Karte zum Siegelkreis");
        t.add("item.kingdomsatwar.map.nest", "Map to a Dragon's Nest", "Karte zu einem Drachennest");

        t.add("town.kingdomsatwar.tier.camp", "Camp", "Lager");
        t.add("town.kingdomsatwar.tier.hamlet", "Hamlet", "Weiler");
        t.add("town.kingdomsatwar.tier.village", "Village", "Dorf");
        t.add("town.kingdomsatwar.tier.market_town", "Market Town", "Marktflecken");
        t.add("town.kingdomsatwar.tier.city", "City", "Stadt");

        t.add("reputation.kingdomsatwar.stranger", "Stranger", "Fremder");
        t.add("reputation.kingdomsatwar.known", "Known", "Bekannt");
        t.add("reputation.kingdomsatwar.respected", "Respected", "Geachtet");
        t.add("reputation.kingdomsatwar.honored", "Honored", "Geehrt");
        t.add("reputation.kingdomsatwar.celebrated", "Celebrated", "Gefeiert");
        t.add("reputation.kingdomsatwar.legendary", "Legendary", "Legendär");

        t.add("citizen.kingdomsatwar.activity.sleeping", "asleep", "schläft");
        t.add("citizen.kingdomsatwar.activity.working", "at work", "bei der Arbeit");
        t.add("citizen.kingdomsatwar.activity.idle", "taking a break", "macht Pause");
        t.add("citizen.kingdomsatwar.activity.hungry", "hungry – the storage is empty", "hungrig – das Lager ist leer");
        t.add("message.kingdomsatwar.citizen.hungry", "%s is hungry and won't work – bring food to the storage!",
                "%s hat Hunger und arbeitet nicht – bring Essen ins Lager!");

        t.add("kingdomsatwar.configuration.tradesBeforePause", "Trades before a shop pauses", "Handel bis zur Pause eines Ladens");
        t.add("kingdomsatwar.configuration.tradesBeforePause.tooltip",
                "How often you can trade with a citizen before their shop closes for a while.",
                "Wie oft man mit einem Bürger handeln kann, bevor sein Laden eine Weile schließt.");
        t.add("kingdomsatwar.configuration.tradePauseMinutes", "Shop pause (minutes, real time)", "Pause eines Ladens (Minuten, Echtzeit)");
        t.add("kingdomsatwar.configuration.tradePauseMinutes.tooltip",
                "How long a shop stays closed after the trade limit is reached – in real minutes, also while the game is closed.",
                "Wie lange ein Laden nach Erreichen der Handelsgrenze geschlossen bleibt – in echten Minuten, auch wenn das Spiel aus ist.");
    }

    private static void professions(Text t) {
        prof(t, "builder", "Builder", "Baumeister",
                "Builds every building of your settlement block by block from its blueprint. Needs no workshop.",
                "Baut jedes Gebäude deiner Siedlung Block für Block nach dem Bauplan. Braucht keine Werkstatt.");
        prof(t, "farmer", "Farmer", "Bauer",
                "Harvests ripe crops on his field, sows again right away and tends the plants; the harvest goes into the chest at the field.",
                "Erntet reife Feldfrüchte auf seinem Feld, sät gleich wieder und pflegt die Pflanzen; die Ernte kommt in die Truhe am Feld.");
        prof(t, "lumberjack", "Lumberjack", "Holzfäller",
                "Fells wild trees around his hut, plants a sapling for each and stacks the wood in the hut's chest.",
                "Fällt wilde Bäume rund um seine Hütte, pflanzt für jeden einen Setzling und bringt das Holz in die Truhe der Hütte.");
        prof(t, "miner", "Miner", "Bergmann",
                "Climbs down the ladder of the mine and works the ore wall: coal, iron, copper, rarely gold and gems.",
                "Steigt die Leiter der Mine hinab und hackt an der Erzwand: Kohle, Eisen, Kupfer, selten Gold und Edelsteine.");
        prof(t, "smith", "Smith", "Schmied",
                "Hammers at the anvil of the smithy and sells steel weapons and armor; buys iron, coal and gold.",
                "Hämmert am Amboss der Schmiede und verkauft Waffen und Rüstungen aus Stahl; kauft Eisen, Kohle und Gold.");
        prof(t, "merchant", "Merchant", "Händler",
                "Stands at the market: buys your harvest, wood and stone, sells building goods, emeralds and useful things.",
                "Steht am Markt: kauft deine Ernte, Holz und Stein und verkauft Baustoffe, Smaragde und Nützliches.");
        prof(t, "innkeeper", "Innkeeper", "Wirt",
                "Runs the tavern: sells bread, stews, pies, ale, wine and mead – and the great feast.",
                "Führt die Taverne: verkauft Brot, Eintopf, Pasteten, Bier, Wein und Met – und das große Festmahl.");
        prof(t, "cartographer", "Cartographer", "Kartograf",
                "Draws maps to the Seal Circle and to the nests of dragons not yet defeated; sells compasses and spyglasses.",
                "Zeichnet Karten zum Siegelkreis und zu den Nestern noch unbesiegter Drachen; verkauft Kompasse und Fernrohre.");
        prof(t, "glassblower", "Glassblower", "Glasbläser",
                "Blows glass at the bench of the glassworks and leads it into stained glass windows: sells windows, glass and panes; buys sand and dyes.",
                "Bläst am Tisch der Glashütte Glas und setzt es zu Buntglasfenstern: verkauft Fenster, Glas und Scheiben; kauft Sand und Farbstoffe.");
        // der Drachenpfleger (seit 2.0)
        prof(t, "dragon_keeper", "Dragon Keeper", "Drachenpfleger",
                "Looks after the dragons at the roost: brushes and feeds them and keeps every egg just right. Sells saddles, saddlebags, horns and food; buys meat, bones and shed scales.",
                "Kümmert sich um die Drachen am Horst: bürstet und füttert sie und hält jedes Ei genau richtig. Verkauft Sättel, Satteltaschen, Hörner und Futter; kauft Fleisch, Knochen "
                        + "und abgeworfene Schuppen.");
        t.add("profession.kingdomsatwar.dragon_keeper.benefit", "Dragons near the roost heal and grow twice as fast, and any dragon egg hatches there.",
                "Drachen am Horst heilen und wachsen doppelt so schnell, und jedes Drachenei brütet dort.");
    }

    private static void prof(Text t, String id, String en, String de, String descEn, String descDe) {
        t.add("profession.kingdomsatwar." + id, en, de);
        t.add("profession.kingdomsatwar." + id + ".description", descEn, descDe);
    }

    private static void buildings(Text t) {
        bld(t, "house", "House", "Wohnhaus",
                "A home for two citizens with a fireplace and a garden: a house with an oriel, a cottage with a veranda, a gabled house with a balcony, a house with a turret or a log cabin – each in different colours.",
                "Ein Zuhause für zwei Bürger mit Kamin und Garten: Haus mit Erker, Kate mit Laube, Giebelhaus mit Balkon, Haus mit Turm oder Blockhaus – jedes in verschiedenen Farben.");
        bld(t, "field", "Field", "Feld",
                "Farmland with a scarecrow and a chest – a field, a kitchen garden, a grain field behind a hedge or a vineyard. Workplace of a farmer.",
                "Ackerland mit Vogelscheuche und Truhe – ein Acker, ein Gemüsegarten, ein Kornfeld hinter einer Hecke oder ein Weingarten. Arbeitsplatz eines Bauern.");
        bld(t, "lumber_hut", "Lumber Hut", "Holzfällerhütte",
                "Saw hut, sawmill yard or forester's lodge with a chopping block, stacks of wood and saplings. One bed; workplace of a lumberjack.",
                "Sägehütte, Sägehof oder Försterhütte mit Hackklotz, Holzstößen und Setzlingen. Ein Bett; Arbeitsplatz eines Holzfällers.");
        bld(t, "storehouse", "Storehouse", "Lagerhaus",
                "Barn or tall storehouse with a crane, full of chests and barrels. Here your citizens bring what they gather in the evening and the builder fetches his building materials. Costs no building materials.",
                "Scheune oder hoher Speicher mit Kran, voller Truhen und Fässer. Hierher bringen die Bürger abends, was sie gesammelt haben, und hier holt der Baumeister seine Baustoffe. Kostet keine Baustoffe.");
        bld(t, "well", "Well", "Brunnen",
                "Draw well, village well under a slate roof or a fountain with a bowl – with benches, lanterns and flowers the heart of every hamlet.",
                "Ziehbrunnen, Dorfbrunnen unter einem Schieferdach oder Springbrunnen mit Schale – mit Bänken, Laternen und Blumen das Herz jedes Weilers.");
        bld(t, "smithy", "Smithy", "Schmiede",
                "Workshop with forge, anvil and grindstone and the smith's chamber. One bed; workplace of a smith.",
                "Werkstatt mit Esse, Amboss und Schleifstein und der Kammer des Schmieds. Ein Bett; Arbeitsplatz eines Schmieds.");
        bld(t, "mine", "Mine", "Mine",
                "Winding house or a timbered adit in a rock over a ladder shaft ten blocks deep, at the bottom the ore face. Workplace of two miners.",
                "Förderhaus oder Stollen im Fels über einem zehn Blöcke tiefen Leiterschacht, unten die Erzwand. Arbeitsplatz zweier Bergleute.");
        bld(t, "market", "Market", "Markt",
                "Market hall on stone columns, hall with a bell turret or a square with colourful stalls around the maypole. Workplace of two merchants.",
                "Markthalle auf Steinsäulen, Halle mit Glockentürmchen oder ein Platz mit bunten Ständen um den Maibaum. Arbeitsplatz zweier Händler.");
        bld(t, "tavern", "Tavern", "Taverne",
                "Coaching inn with a beer garden or tavern with a vine arbour: taproom with a bar, fireplace and guest rooms. Two beds; workplace of an innkeeper.",
                "Gasthof mit Biergarten oder Schenke mit Weinlaube: Schankstube mit Theke, Kamin und Gästekammern. Zwei Betten; Arbeitsplatz eines Wirts.");
        bld(t, "townhouse", "Townhouse", "Bürgerhaus",
                "Tall house of a wealthy family: with an arcade, a corner turret, a stepped gable, a shop or three storeys – some of them in different colours. Four beds.",
                "Hohes Haus einer wohlhabenden Familie: mit Laubengang, Eckturm, Treppengiebel, Laden oder drei Geschossen – manche in verschiedenen Farben. Vier Betten.");
        bld(t, "barracks", "Barracks", "Kaserne",
                "Guardhouse with a tower or barracks with a jettied wall-walk and armoury, with a training yard. Every barracks lets you recruit eight more soldiers.",
                "Wachhaus mit Turm oder Kaserne mit Wehrgang und Waffenkammer, dazu ein Übungsplatz. Jede Kaserne erlaubt dir acht Soldaten mehr.");
        bld(t, "map_house", "Map House", "Kartenhaus",
                "Scholar's house with a lookout or observatory with a copper dome, library and telescope. One bed; workplace of a cartographer.",
                "Gelehrtenhaus mit Aussichtsturm oder Sternwarte mit Kupferkuppel, Bücherei und Fernrohr. Ein Bett; Arbeitsplatz eines Kartografen.");
        bld(t, "throne_hall", "Throne Hall", "Thronsaal",
                "Royal hall between two slender towers: a great rose window, stained glass with the arms of the realm, columns and a red carpet up to the throne. Here you are crowned.",
                "Königshalle zwischen zwei schlanken Türmen: eine große Fensterrose, Buntglas mit den Wappen des Reichs, Säulen und ein roter Teppich bis zum Thron. Hier wirst du gekrönt.");
        // Namen der Entwürfe – die Reihenfolge ist die in Blueprints.createAll und darf sich nie ändern
        designs(t, "house", "Half-timbered house", "Fachwerkhaus", "Stone cottage", "Steinkate", "House with gabled porch", "Haus mit Giebelvorbau",
                "Two-storey house", "Zweigeschossiges Haus", "House with an oriel", "Haus mit Erker", "Cottage with a veranda", "Kate mit Laube",
                "Gabled house with a balcony", "Giebelhaus mit Balkon", "House with a turret", "Haus mit Turm", "Log house", "Blockhaus",
                "Ochre house with an oriel", "Ockerhaus mit Erker", "White cottage with a veranda", "Weiße Kate mit Laube",
                "Slate house with a balcony", "Schieferhaus mit Balkon", "Brick house with a turret", "Ziegelhaus mit Turm",
                "Dark oak log house", "Blockhaus aus dunkler Eiche");
        designs(t, "field", "Cornfield", "Ackerfeld", "Kitchen garden", "Gemüsegarten", "Vineyard", "Weingarten", "Grain field with a hedge",
                "Kornfeld mit Hecke");
        designs(t, "lumber_hut", "Log cabin", "Blockhütte", "Saw hut", "Sägehütte", "Sawmill yard", "Sägehof", "Forester's lodge", "Försterhütte");
        designs(t, "storehouse", "Timber storehouse", "Fachwerkspeicher", "Fieldstone barn", "Feldsteinscheune", "Storehouse with a crane",
                "Speicher mit Kran", "Great barn", "Große Scheune", "Limestone storehouse with a crane", "Kalksteinspeicher mit Kran");
        designs(t, "well", "Roofed well", "Brunnen mit Dach", "Draw well", "Ziehbrunnen", "Village well", "Dorfbrunnen", "Fountain", "Springbrunnen");
        designs(t, "smithy", "Open smithy", "Offene Schmiede", "Stone forge", "Steinschmiede", "Smith's yard", "Schmiedehof", "Weaponsmith's house",
                "Waffenschmiede", "Ochre smith's yard", "Ockerfarbener Schmiedehof");
        designs(t, "mine", "Pithead", "Stollenhaus", "Winding house", "Förderhaus", "Adit in the rock", "Stollen im Fels");
        designs(t, "market", "Market stalls", "Marktstände", "Market hall", "Markthalle", "Market square with a maypole", "Marktplatz mit Maibaum",
                "Market hall with a bell turret", "Markthalle mit Glockentürmchen");
        designs(t, "tavern", "Half-timbered tavern", "Fachwerkschenke", "Coaching inn", "Gasthof mit Biergarten", "Tavern with a vine arbour",
                "Schenke mit Weinlaube", "Ochre tavern with a vine arbour", "Ockerfarbene Schenke mit Weinlaube");
        designs(t, "townhouse", "Jettied townhouse", "Fachwerk-Bürgerhaus", "Stepped-gable house", "Treppengiebelhaus", "Merchant's house",
                "Kaufmannshaus", "House with an arcade", "Haus mit Laubengang", "House with a corner turret", "Haus mit Eckturm", "Tall house",
                "Hohes Haus", "Ochre house with an arcade", "Ockerhaus mit Laubengang", "Red-roofed house with a corner turret",
                "Haus mit Eckturm und rotem Dach", "Tall house with green shutters", "Hohes Haus mit grünen Läden");
        designs(t, "barracks", "Fortified barracks", "Wehrhafte Kaserne", "Guardhouse with tower", "Wachhaus mit Turm", "Barracks with a wall-walk",
                "Kaserne mit Wehrgang", "Red-roofed barracks with a wall-walk", "Kaserne mit Wehrgang und rotem Dach");
        designs(t, "map_house", "Map tower", "Kartenturm", "Scholar's house", "Gelehrtenhaus", "Observatory", "Sternwarte", "Brick observatory",
                "Sternwarte aus Ziegeln");
        designs(t, "throne_hall", "Throne hall", "Thronsaal", "Royal hall", "Königshalle");
        // der Burgplan (seit 3.2.0): fünf Bausteine, die im Raster um das Banner einrasten
        bld(t, "castle", "Castle Plan", "Burgplan",
                "Towers, walls and a gatehouse as building blocks: they snap into a grid around the town banner, turn their battlements outward and all stand at one height – piece by piece a closed ring wall whose wall-walk runs through the towers.",
                "Türme, Mauern und ein Torhaus als Bausteine: Sie rasten in ein Raster um das Stadtbanner ein, kehren die Zinnen nach außen und stehen alle auf einer Höhe – Stück für Stück ein geschlossener Mauerring, dessen Wehrgang durch die Türme läuft.");
        designs(t, "castle", "Square wall tower", "Eckiger Mauerturm", "Round wall tower", "Runder Mauerturm", "Wall with arrow slits",
                "Mauer mit Schießscharten", "Wall with stairs", "Mauer mit Treppe", "Gatehouse", "Torhaus");
        // die Gärten (seit 3.2.1)
        bld(t, "herb_garden", "Herb Garden", "Kräutergarten",
                "Four beds of herbs and flowers between gravel paths, behind a low mossy wall with lanterns; a water basin in the middle "
                        + "and a bench at the back.",
                "Vier Beete mit Kräutern und Blumen zwischen Kieswegen, hinter einer niedrigen bemoosten Mauer mit Laternen; in der Mitte ein "
                        + "Wasserbecken, hinten eine Bank.");
        designs(t, "herb_garden", "Herb garden", "Kräutergarten");
        bld(t, "rose_garden", "Rose Garden", "Rosengarten",
                "Through a rose arch into a garden behind a low hedge: rose bushes, peonies and tulips around a fountain in whose basin a "
                        + "lion of white calcite keeps watch; two benches.",
                "Durch einen Rosenbogen in einen Garten hinter niedriger Hecke: Rosensträucher, Pfingstrosen und Tulpen rings um einen "
                        + "Brunnen, in dessen Becken ein Löwe aus weißem Kalzit wacht; zwei Bänke.");
        designs(t, "rose_garden", "Rose garden", "Rosengarten");
        bld(t, "hedge_garden", "Hedge Garden", "Heckengarten",
                "A hedge as tall as a man around four parterres of low box hedges and flowers, topiary at the paths – and in the middle a "
                        + "knight of white calcite on his pedestal.",
                "Eine mannshohe Hecke um vier Parterres aus niedrigen Buchshecken und Blumen, Formschnitt an den Wegen – und in der Mitte ein "
                        + "Ritter aus weißem Kalzit auf seinem Sockel.");
        designs(t, "hedge_garden", "Hedge garden", "Heckengarten");
        // der Kerker (seit 3.2.4)
        bld(t, "jail", "Jail", "Kerker",
                "A walled yard with a pillory: in the guardroom the jailer's desk, at the back three cells behind iron bars, each with a "
                        + "bunk. Bring bandits in shackles here – their gang offers ransom, or you hand them over for the bounty.",
                "Ein ummauerter Hof mit Pranger: in der Wachstube das Pult des Kerkermeisters, hinten drei Zellen hinter "
                        + "Eisengittern, jede mit einer Pritsche. Hierher bringst du Banditen in Fesseln – ihre Bande bietet Lösegeld, oder du "
                        + "lieferst sie für das Kopfgeld aus.");
        designs(t, "jail", "Jail with three cells", "Kerker mit drei Zellen", "Dark jail yard", "Dunkler Kerkerhof", "Light jail yard",
                "Heller Kerkerhof");
        // die Herberge (seit 3.2.6)
        bld(t, "inn", "Inn", "Herberge",
                "A long house at a paved yard, with a stable: downstairs the taproom with the inn register, upstairs four guest rooms along a "
                        + "wooden gallery. Rent a room for the night and wake up well rested – and in the evening, travellers come in with news.",
                "Ein langes Haus an einem gepflasterten Hof, mit Stall: unten die Schankstube mit dem Gästebuch, oben vier Gästezimmer an einem "
                        + "hölzernen Laubengang. Miete ein Zimmer für die Nacht und wach ausgeruht auf – und abends kehren Reisende ein, die "
                        + "Neuigkeiten erzählen.");
        designs(t, "inn", "Inn with four guest rooms", "Herberge mit vier Gästezimmern", "Inn with a gallery", "Herberge mit Laubengang",
                "Ochre inn with a gallery", "Ockerfarbene Herberge mit Laubengang");
        // die Glashütte (seit 3.2.14)
        bld(t, "glassworks", "Glassworks", "Glashütte",
                "A brick workshop beside a tall cone kiln: inside the fire glows, at the glassblower's bench the windows are made – and "
                        + "in its own walls it shows its finest stained glass. One bed; workplace of a glassblower.",
                "Eine Werkstatt aus Ziegeln neben einem hohen Kegelofen: Darin glüht das Feuer, am Glasbläsertisch entstehen die Fenster – und "
                        + "in ihren eigenen Wänden zeigt sie ihr schönstes Buntglas. Ein Bett; Arbeitsplatz eines Glasbläsers.");
        designs(t, "glassworks", "Brick glassworks", "Glashütte aus Ziegeln", "Glassworks with a cone kiln", "Glashütte mit Kegelofen",
                "Slate-roofed glassworks with a cone kiln", "Glashütte mit Kegelofen und Schieferdach");
        // der Drachenhorst (seit 2.0)
        bld(t, "dragon_roost", "Dragon Roost", "Drachenhorst",
                "A tower of fieldstone that carries a broad deck of oak beams: open in front, where they land, with a nest under a high roof at the back. Dragons nearby recover and grow "
                        + "faster. One bed; workplace of a dragon keeper – with him, any dragon egg hatches here.",
                "Ein Turm aus Feldstein, der ein breites Deck aus Eichenbalken trägt: vorn offen, dort landen sie, hinten unter einem hohen Dach das Nest. Drachen in der Nähe erholen "
                        + "sich und wachsen schneller. Ein Bett; Arbeitsplatz eines Drachenpflegers – mit ihm brütet hier jedes Drachenei.");
        designs(t, "dragon_roost", "Dark roost under slate", "Dunkler Horst unter Schiefer", "Bright roost under red tiles", "Heller Horst unter roten Ziegeln");
        // das Ehrenmal (seit 2.0, Teil 10)
        bld(t, "memorial", "Memorial", "Ehrenmal",
                "A quiet round court behind a hedge: a knight of old bronze keeps watch on a plinth that bears the names of all your fallen soldiers, and a fire burns before him. Lay down a "
                        + "flower, and your soldiers fight with more courage that day.",
                "Ein stiller runder Platz hinter einer Hecke: Auf einem Sockel mit den Namen aller gefallenen Soldaten wacht ein Ritter aus alter Bronze, und vor ihm brennt ein Feuer. Leg eine "
                        + "Blume nieder, und deine Soldaten kämpfen an diesem Tag mutiger.");
        designs(t, "memorial", "Memorial grove", "Ehrenhain");
        t.add("item.kingdomsatwar.blueprint.castle.design", "Building block: %s (%s of %s)", "Baustein: %s (%s von %s)");
        t.add("item.kingdomsatwar.blueprint.castle.piece", "Castle plan: %s", "Burgplan: %s");
        t.add("item.kingdomsatwar.blueprint.castle.grid", "Snaps into the grid around the town banner", "Rastet im Raster um das Stadtbanner ein");
        t.add("item.kingdomsatwar.blueprint.castle.next", "Sneak + use: next building block", "Schleichen + Rechtsklick: nächster Baustein");
        t.add("gui.kingdomsatwar.town.build.castle_pieces", "%s building blocks – sneak + use switches between them",
                "%s Bausteine – Schleichen + Rechtsklick wechselt zwischen ihnen");
        t.add("item.kingdomsatwar.blueprint.design", "Design: %s (%s of %s)", "Entwurf: %s (%s von %s)");
        t.add("item.kingdomsatwar.blueprint.design_old", "Design: %s (an older plan)", "Entwurf: %s (ein älterer Plan)");
        t.add("item.kingdomsatwar.blueprint.materials", "Building materials: %s wood, %s stone, %s metal",
                "Baustoffe: %s Holz, %s Stein, %s Metall");
        t.add("gui.kingdomsatwar.town.build.designs", "%s designs – one is chosen at random", "%s Entwürfe – einer wird zufällig gewählt");
        t.add("gui.kingdomsatwar.town.build.size_max", "Size: up to %s × %s blocks", "Größe: bis %s × %s Blöcke");
    }

    /** Namen der Entwürfe: abwechselnd englisch und deutsch, in der Reihenfolge der Entwürfe. */
    private static void designs(Text t, String id, String... names) {
        for (int i = 0; i + 1 < names.length; i += 2) {
            t.add("building.kingdomsatwar." + id + ".design." + (i / 2), names[i], names[i + 1]);
        }
    }

    private static void bld(Text t, String id, String en, String de, String descEn, String descDe) {
        t.add("building.kingdomsatwar." + id, en, de);
        t.add("building.kingdomsatwar." + id + ".description", descEn, descDe);
    }

    private static void storage(Text t) {
        t.add("material.kingdomsatwar.wood", "Wood", "Holz");
        t.add("material.kingdomsatwar.stone", "Stone", "Stein");
        t.add("material.kingdomsatwar.metal", "Metal", "Metall");
        t.add("gui.kingdomsatwar.town.more_projects", "+%s more", "+%s weitere");
        t.add("gui.kingdomsatwar.town.waiting", "waiting for %s", "wartet auf %s");
        t.add("gui.kingdomsatwar.town.waiting.hint",
                "The builder is waiting for %s. Put some into the storage (chests next to the banner or in a storehouse) – or let your citizens gather it.",
                "Der Baumeister wartet auf %s. Leg welches ins Lager (Truhen am Banner oder im Lagerhaus) – oder lass es deine Bürger sammeln.");
        t.add("gui.kingdomsatwar.town.storage", "Storage:", "Lager:");
        t.add("gui.kingdomsatwar.town.storage.none", "No storage yet: place a chest next to the banner or build a storehouse.",
                "Noch kein Lager: Stell eine Truhe neben das Banner oder bau ein Lagerhaus.");
        t.add("gui.kingdomsatwar.town.storage.title", "Storage of the settlement", "Lager der Siedlung");
        t.add("gui.kingdomsatwar.town.storage.line", "%2$s: %1$s", "%2$s: %1$s");
        t.add("gui.kingdomsatwar.town.storage.hint",
                "Chests and barrels up to four blocks from the banner and in every storehouse. One plank is one unit of wood, a log four; "
                        + "cobblestone, stone, sand, gravel or clay is stone; iron or copper (also raw) is metal, steel counts twice. "
                        + "In the evening your farmers, lumberjacks and miners bring what they gathered.",
                "Truhen und Fässer bis vier Blöcke um das Banner und in jedem Lagerhaus. Ein Brett ist eine Einheit Holz, ein Stamm vier; "
                        + "Bruchstein, Stein, Sand, Kies oder Ton ist Stein; Eisen oder Kupfer (auch roh) ist Metall, Stahl zählt doppelt. "
                        + "Abends bringen deine Bauern, Holzfäller und Bergleute, was sie gesammelt haben.");
        t.add("gui.kingdomsatwar.town.build.no_materials", "Costs no building materials", "Kostet keine Baustoffe");
        t.add("message.kingdomsatwar.town.material", "%s %s (%s in storage)", "%s %s (%s im Lager)");
        t.add("message.kingdomsatwar.town.materials", "Building materials: %s, %s, %s", "Baustoffe: %s, %s, %s");
        t.add("message.kingdomsatwar.town.materials_no_storage",
                "Building materials: %s, %s, %s – your settlement has no storage yet: place a chest next to the banner or build a storehouse.",
                "Baustoffe: %s, %s, %s – deine Siedlung hat noch kein Lager: Stell eine Truhe neben das Banner oder bau ein Lagerhaus.");
        t.add("gui.kingdomsatwar.town.build.materials", "Building materials (in storage):", "Baustoffe (im Lager):");
        t.add("gui.kingdomsatwar.town.build.material", "%s %s (%s)", "%s %s (%s)");
        t.add("message.kingdomsatwar.town.waiting", "The construction site %s still needs %s – bring it to the storage (chests next to the banner or in a storehouse).",
                "Die Baustelle %s braucht noch %s – bring es ins Lager (Truhen am Banner oder im Lagerhaus).");
        t.add("message.kingdomsatwar.town.no_storage",
                "The construction site %s still needs %s, but your settlement has no storage yet: place a chest next to the banner or build a storehouse.",
                "Die Baustelle %s braucht noch %s, aber deine Siedlung hat noch kein Lager: Stell eine Truhe neben das Banner oder bau ein Lagerhaus.");
        // seit 1.0 Beta 13: was fehlt – im Chat, im Stadtfenster und über dem Kopf des Baumeisters
        t.add("message.kingdomsatwar.town.lack.units", "%s %s", "%s %s");
        t.add("message.kingdomsatwar.town.lack.precious", "%s× %s", "%s× %s");
        t.add("message.kingdomsatwar.town.lack.comma", ", ", ", ");
        t.add("message.kingdomsatwar.town.lack.and", " and ", " und ");
        t.add("gui.kingdomsatwar.town.lack", "Missing:", "Fehlt:");
        t.add("gui.kingdomsatwar.town.lack.title", "Missing for the rest of the building", "Fehlt für den Rest des Baus");
        t.add("gui.kingdomsatwar.town.lack.waiting", "The builder is waiting for it.", "Der Baumeister wartet darauf.");
        t.add("gui.kingdomsatwar.town.lack.hint",
                "Beyond what is in the storage and what the builders carry. Put it into the storage (chests next to the banner or in a storehouse) – or let your citizens gather it.",
                "Über das hinaus, was im Lager liegt und die Baumeister tragen. Leg es ins Lager (Truhen am Banner oder im Lagerhaus) – oder lass es deine Bürger sammeln.");
        t.add("entity.kingdomsatwar.citizen.lacking", "Missing: %s", "Fehlt: %s");
        // seit 1.0 Beta 15: was die Siedlung nachgeholt hat, während man fort war
        t.add("message.kingdomsatwar.town.catch_up", "While you were away, %s kept working: %s building steps done, %s items gathered.",
                "Während du fort warst, wurde in %s weitergearbeitet: %s Bauschritte erledigt, %s Gegenstände gesammelt.");
    }

    private static void townScreen(Text t) {
        t.add("gui.kingdomsatwar.town.tab.overview", "Town", "Siedlung");
        t.add("gui.kingdomsatwar.town.tab.hire", "Hire", "Anheuern");
        t.add("gui.kingdomsatwar.town.tab.residents", "Residents", "Bewohner");
        t.add("gui.kingdomsatwar.town.tab.build", "Build", "Bauen");
        t.add("gui.kingdomsatwar.town.tab.crown", "Crown", "Krone");
        t.add("gui.kingdomsatwar.town.tab.council", "Council", "Rat");
        // der Rat: Mitregenten (seit 1.11.6)
        t.add("gui.kingdomsatwar.town.council.rulers", "Lord and co-rulers", "Herr und Mitregenten");
        t.add("gui.kingdomsatwar.town.council.lord", "Lord", "Herr");
        t.add("gui.kingdomsatwar.town.council.co_ruler", "Co-ruler", "Mitregent");
        t.add("gui.kingdomsatwar.town.council.alone", "You rule alone so far. Friends who stand with you at the banner can become co-rulers.",
                "Noch regierst du allein. Freunde, die mit dir am Banner stehen, kannst du zu Mitregenten ernennen.");
        t.add("gui.kingdomsatwar.town.council.none", "No co-rulers.", "Keine Mitregenten.");
        t.add("gui.kingdomsatwar.town.council.nearby", "At the banner", "Am Banner");
        t.add("gui.kingdomsatwar.town.council.nobody", "Nobody else is here. Bring your friends to the banner to appoint them.",
                "Sonst ist niemand hier. Stell dich mit deinen Freunden ans Banner, um sie zu ernennen.");
        t.add("gui.kingdomsatwar.town.council.full_hint", "The council is full (seven co-rulers).", "Der Rat ist voll (sieben Mitregenten).");
        t.add("gui.kingdomsatwar.town.council.appoint", "Appoint", "Ernennen");
        t.add("gui.kingdomsatwar.town.council.appoint_hint", "Make %s a co-ruler of this town", "%s zum Mitregenten dieser Siedlung ernennen");
        t.add("gui.kingdomsatwar.town.council.depose", "Depose %s", "%s absetzen");
        t.add("gui.kingdomsatwar.town.council.depose_confirm", "Click again to depose %s", "Noch einmal klicken: %s absetzen");
        t.add("gui.kingdomsatwar.town.council.you", "Your office", "Dein Amt");
        t.add("gui.kingdomsatwar.town.council.your_rights",
                "You rule this town together with %s: you may hire and dismiss citizens and start, change and cancel buildings.",
                "Du regierst diese Siedlung gemeinsam mit %s: Du darfst Bürger anheuern und entlassen und Bauten beginnen, ändern und abbrechen.");
        t.add("gui.kingdomsatwar.town.council.resign", "Resign", "Amt niederlegen");
        t.add("gui.kingdomsatwar.town.council.resign_confirm", "Really resign?", "Wirklich niederlegen?");
        t.add("gui.kingdomsatwar.town.council.resign_hint", "Leave the council of this town", "Den Rat dieser Siedlung verlassen");
        t.add("gui.kingdomsatwar.town.council.rules",
                "Co-rulers hire, dismiss and build. Name, crown and council stay with the lord. Your armies fight side by side.",
                "Mitregenten heuern an, entlassen und bauen. Name, Krone und Rat bleiben beim Herrn. Eure Heere kämpfen Seite an Seite.");
        t.add("gui.kingdomsatwar.town.council.appointed", "%s is now a co-ruler", "%s ist jetzt Mitregent");
        t.add("gui.kingdomsatwar.town.council.deposed", "%s has been deposed", "%s ist abgesetzt");
        t.add("gui.kingdomsatwar.town.council.resigned", "You have resigned", "Du hast dein Amt niedergelegt");
        t.add("gui.kingdomsatwar.town.council.not_lord", "Only the lord may do that", "Das darf nur der Herr");
        t.add("gui.kingdomsatwar.town.council.not_near", "%s must stand at the banner", "%s muss am Banner stehen");
        t.add("gui.kingdomsatwar.town.council.already", "%s is already a co-ruler", "%s ist schon Mitregent");
        t.add("gui.kingdomsatwar.town.council.full", "The council is full", "Der Rat ist voll");
        t.add("gui.kingdomsatwar.town.council.unknown", "%s is not on the council", "%s sitzt nicht im Rat");
        t.add("message.kingdomsatwar.town.co_ruler.appointed", "%1$s has made you co-ruler of %2$s. Open the town window at the banner to rule together.",
                "%1$s hat dich zum Mitregenten von %2$s ernannt. Öffne das Stadtfenster am Banner, um mitzuregieren.");
        t.add("message.kingdomsatwar.town.co_ruler.deposed", "You are no longer co-ruler of %s.", "Du bist nicht mehr Mitregent von %s.");
        t.add("message.kingdomsatwar.town.co_ruler.resigned", "%1$s has resigned as co-ruler of %2$s.",
                "%1$s hat sein Amt als Mitregent von %2$s niedergelegt.");
        t.add("gui.kingdomsatwar.town.name_hint", "Name of the settlement", "Name der Siedlung");
        t.add("gui.kingdomsatwar.town.rename", "Rename the settlement", "Siedlung umbenennen");
        t.add("gui.kingdomsatwar.town.foreign", "This is the settlement of %s.", "Dies ist die Siedlung von %s.");
        t.add("gui.kingdomsatwar.town.tier", "Rank", "Stufe");
        t.add("gui.kingdomsatwar.town.next_tier", "%s residents · %s to %s", "%s Bewohner · %s bis %s");
        t.add("gui.kingdomsatwar.town.max_tier", "%s residents · the highest rank", "%s Bewohner · die höchste Stufe");
        t.add("gui.kingdomsatwar.town.beds", "Beds: %s of %s taken", "Betten: %s von %s belegt");
        t.add("gui.kingdomsatwar.town.radius", "Land: %s blocks around", "Umkreis: %s Blöcke");
        t.add("gui.kingdomsatwar.town.owner", "Lord: %s", "Herr: %s");
        t.add("gui.kingdomsatwar.town.reputation", "Fame", "Ansehen");
        t.add("gui.kingdomsatwar.town.reputation_next", "%s points · %s to %s", "%s Punkte · %s bis %s");
        t.add("gui.kingdomsatwar.town.reputation_max", "%s points · the highest fame", "%s Punkte · höchstes Ansehen");
        t.add("gui.kingdomsatwar.town.discount", "Citizen discount: %s %%", "Bürger-Rabatt: %s %%");
        t.add("gui.kingdomsatwar.town.all_free", "Everything is free for you", "Für dich ist alles umsonst");
        t.add("gui.kingdomsatwar.town.projects", "Building sites", "Baustellen");
        t.add("gui.kingdomsatwar.town.builders", "Builders: %s", "Baumeister: %s");
        t.add("gui.kingdomsatwar.town.no_projects", "No building sites. Take a blueprint under “Build” and use it on the ground.",
                "Keine Baustellen. Nimm unter „Bauen“ einen Bauplan und setze ihn auf den Boden.");
        t.add("gui.kingdomsatwar.town.no_builder", "Without a builder nothing gets built – hire one!",
                "Ohne Baumeister wird nichts gebaut – heuere einen an!");
        t.add("gui.kingdomsatwar.town.cancel", "Give up this building site", "Baustelle aufgeben");
        t.add("gui.kingdomsatwar.town.cancel.refund", "Full refund if nothing is built yet, otherwise half",
                "Volles Geld zurück, solange nichts gebaut ist, sonst die Hälfte");
        t.add("gui.kingdomsatwar.town.purse", "Your purse:", "Deine Börse:");
        t.add("gui.kingdomsatwar.town.free_beds", "Free beds: %s", "Freie Betten: %s");
        t.add("gui.kingdomsatwar.town.free", "free", "umsonst");
        t.add("gui.kingdomsatwar.town.hire", "Hire", "Anheuern");
        t.add("gui.kingdomsatwar.town.hire.needs", "Needs a finished %s with a free workplace", "Braucht ein fertiges Gebäude „%s“ mit freiem Arbeitsplatz");
        t.add("gui.kingdomsatwar.town.hire.builder_limit", "No more builders: one per settlement, two from a village on",
                "Keine weiteren Baumeister: einer je Siedlung, ab dem Dorf zwei");
        t.add("gui.kingdomsatwar.town.hire.no_bed", "No free bed – build a house", "Kein freies Bett – baue ein Haus");
        t.add("gui.kingdomsatwar.town.hire.not_enough", "Not enough coins", "Nicht genug Münzen");
        t.add("gui.kingdomsatwar.town.hire.workplace", "Works at: %s", "Arbeitet in: %s");
        t.add("gui.kingdomsatwar.town.hire.trader", "Trades with you (use the citizen)", "Handelt mit dir (Rechtsklick auf den Bürger)");
        t.add("gui.kingdomsatwar.town.residents.name", "Name", "Name");
        t.add("gui.kingdomsatwar.town.residents.profession", "Profession", "Beruf");
        t.add("gui.kingdomsatwar.town.residents.state", "Now", "Gerade");
        t.add("gui.kingdomsatwar.town.residents.empty", "Nobody lives here yet. Hire citizens under “Hire”.",
                "Noch wohnt niemand hier. Heuere unter „Anheuern“ Bürger an.");
        t.add("gui.kingdomsatwar.town.residents.bed", "Has a bed", "Hat ein Bett");
        t.add("gui.kingdomsatwar.town.residents.no_bed", "No bed yet – sleeps at the banner", "Noch kein Bett – schläft am Banner");
        t.add("gui.kingdomsatwar.town.residents.work", "Workplace: %s", "Arbeitsplatz: %s");
        t.add("gui.kingdomsatwar.town.residents.no_work", "No workplace yet (%s)", "Noch kein Arbeitsplatz (%s)");
        t.add("gui.kingdomsatwar.town.state.0", "on the way", "unterwegs");
        t.add("gui.kingdomsatwar.town.state.1", "working", "arbeitet");
        t.add("gui.kingdomsatwar.town.state.2", "asleep", "schläft");
        t.add("gui.kingdomsatwar.town.state.3", "far away", "weit weg");
        t.add("gui.kingdomsatwar.town.state.4", "hungry", "hungrig");
        t.add("gui.kingdomsatwar.town.food.none_needed", "Food: no one to feed", "Essen: noch kein Bedarf");
        t.add("gui.kingdomsatwar.town.food.day", "Food for %s day", "Essen für %s Tag");
        t.add("gui.kingdomsatwar.town.food.days", "Food for %s days", "Essen für %s Tage");
        t.add("gui.kingdomsatwar.town.food.hint",
                "%s meals in storage. Every citizen takes one meal from the storage each morning – bread, meat, fish, vegetables: "
                        + "anything edible counts by its nutrition. Wheat, potatoes and raw meat or fish count as baked or roasted – "
                        + "the citizens prepare them themselves. Hungry citizens neither work nor trade until food arrives.",
                "%s Mahlzeiten im Lager. Jeder Bürger nimmt sich jeden Morgen eine Mahlzeit aus dem Lager – Brot, Fleisch, Fisch, "
                        + "Gemüse: alles Essbare zählt nach seinem Nährwert. Weizen, Kartoffeln und rohes Fleisch oder roher Fisch "
                        + "zählen wie gebacken und gebraten – das bereiten die Bürger selbst zu. Hungrige Bürger arbeiten und handeln "
                        + "nicht, bis wieder Essen da ist.");
        t.add("gui.kingdomsatwar.town.dismiss", "Dismiss %s", "%s entlassen");
        t.add("gui.kingdomsatwar.town.dismiss_confirm", "Click again to dismiss %s", "Nochmal klicken, um %s zu entlassen");
        t.add("gui.kingdomsatwar.town.build.hint", "Click a building to take its blueprint.", "Klicke einen Bau an, um seinen Bauplan zu nehmen.");
        t.add("gui.kingdomsatwar.town.build.foreign", "Only the lord of the settlement can build here.",
                "Nur der Herr der Siedlung kann hier bauen.");
        t.add("gui.kingdomsatwar.town.build.locked", "from %s", "ab %s");
        t.add("gui.kingdomsatwar.town.build.needs_tier", "Needs the rank: %s", "Braucht die Stufe: %s");
        t.add("gui.kingdomsatwar.town.build.size", "Size: %s × %s blocks", "Größe: %s × %s Blöcke");
        t.add("gui.kingdomsatwar.town.build.beds", "Beds: %s", "Betten: %s");
        t.add("gui.kingdomsatwar.town.build.jobs", "Workplaces: %s × %s", "Arbeitsplätze: %s × %s");
        t.add("gui.kingdomsatwar.town.build.take", "Click: take the blueprint", "Klicken: Bauplan nehmen");
        t.add("gui.kingdomsatwar.town.notice.hired", "A new %s has arrived!", "Ein neuer %s ist da!");
        t.add("gui.kingdomsatwar.town.notice.renamed", "The settlement is now called %s", "Die Siedlung heißt jetzt %s");
        t.add("gui.kingdomsatwar.town.notice.dismissed", "%s has left the settlement", "%s hat die Siedlung verlassen");
        t.add("gui.kingdomsatwar.town.notice.cancelled", "Building site given up: %s", "Baustelle aufgegeben: %s");
    }

    private static void messages(Text t) {
        t.add("message.kingdomsatwar.town.founded", "You founded %s! Use the banner to hire citizens.",
                "Du hast %s gegründet! Rechtsklick auf das Banner: Bürger anheuern.");
        t.add("message.kingdomsatwar.town.found.founded", "Settlement founded", "Siedlung gegründet");
        t.add("message.kingdomsatwar.town.found.moved", "The banner of %s stands again", "Das Banner von %s steht wieder");
        t.add("message.kingdomsatwar.town.found.has_banner", "%s already has its banner – about %s blocks to the %s.",
                "%s hat sein Banner schon – etwa %s Blöcke von hier Richtung %s.");
        t.add("message.kingdomsatwar.town.found.too_close", "Too close to another settlement", "Zu nah an einer anderen Siedlung");
        t.add("message.kingdomsatwar.town.found.together", "You can also rule together: stand at the banner of %s with %s, who can appoint you co-ruler there "
                        + "under “Council”.",
                "Ihr könnt auch gemeinsam regieren: Stellt euch zusammen ans Banner von %s, dann kann %s dich dort unter „Rat“ zum Mitregenten ernennen.");
        t.add("message.kingdomsatwar.town.banner_removed", "The banner of %s has fallen – put it up again to keep ruling",
                "Das Banner von %s ist gefallen – stelle es wieder auf, um weiter zu herrschen");
        t.add("message.kingdomsatwar.town.no_town", "This banner belongs to no settlement", "Dieses Banner gehört zu keiner Siedlung");
        t.add("message.kingdomsatwar.town.hired", "%s, %s, joins your settlement", "%s, %s, zieht in deine Siedlung");
        t.add("message.kingdomsatwar.town.hire.hired", "Hired", "Angeheuert");
        t.add("message.kingdomsatwar.town.hire.not_owner", "Only the lord of the settlement can hire", "Nur der Herr der Siedlung kann anheuern");
        t.add("message.kingdomsatwar.town.hire.no_banner", "The banner must stand", "Das Banner muss stehen");
        t.add("message.kingdomsatwar.town.hire.no_workplace", "No free workplace for this profession", "Kein freier Arbeitsplatz für diesen Beruf");
        t.add("message.kingdomsatwar.town.hire.no_bed", "No free bed – build a house", "Kein freies Bett – baue ein Haus");
        t.add("message.kingdomsatwar.town.hire.not_enough", "Not enough coins", "Nicht genug Münzen");
        t.add("message.kingdomsatwar.town.hire.no_space", "No room next to the banner", "Kein Platz neben dem Banner");
        t.add("message.kingdomsatwar.town.blueprint_taken", "Blueprint taken: %s", "Bauplan genommen: %s");
        t.add("message.kingdomsatwar.town.place.placed", "Building site set up", "Baustelle eingerichtet");
        t.add("message.kingdomsatwar.town.place.not_owner", "Only the lord of the settlement can build", "Nur der Herr der Siedlung kann bauen");
        t.add("message.kingdomsatwar.town.place.no_town", "Found a settlement first (town banner)", "Gründe zuerst eine Siedlung (Stadtbanner)");
        t.add("message.kingdomsatwar.town.place.outside", "Outside your settlement – build closer to the banner",
                "Außerhalb deiner Siedlung – baue näher am Banner");
        t.add("message.kingdomsatwar.town.place.overlap", "Too close to another building", "Zu nah an einem anderen Gebäude");
        t.add("message.kingdomsatwar.town.place.storage", "The chests of your storage stand here – build beside them",
                "Hier stehen die Truhen deines Lagers – baue daneben");
        t.add("message.kingdomsatwar.town.place.uneven", "The ground is too steep here", "Das Gelände ist hier zu steil");
        t.add("message.kingdomsatwar.town.place.water", "Too much water here", "Hier ist zu viel Wasser");
        t.add("message.kingdomsatwar.town.place.tier", "Your settlement is not big enough for this yet", "Dafür ist deine Siedlung noch nicht groß genug");
        t.add("message.kingdomsatwar.town.place.not_enough", "Not enough coins", "Nicht genug Münzen");
        t.add("message.kingdomsatwar.town.place.limit", "At most three building sites at once", "Höchstens drei Baustellen gleichzeitig");
        t.add("message.kingdomsatwar.town.project_started", "Building site set up: %s – your builder is on his way",
                "Baustelle eingerichtet: %s – dein Baumeister macht sich auf den Weg");
        t.add("message.kingdomsatwar.town.project_no_builder", "Building site set up: %s – hire a builder to build it",
                "Baustelle eingerichtet: %s – heuere einen Baumeister an, damit gebaut wird");
        t.add("message.kingdomsatwar.town.project_done", "%s in %s is finished!", "%s in %s ist fertig!");
        t.add("message.kingdomsatwar.town.citizen_wounded", "%s (%s) was badly wounded, got away and is back at work in a minute",
                "%s (%s) wurde schwer verletzt, konnte sich retten und arbeitet in einer Minute weiter");
        t.add("message.kingdomsatwar.town.citizen_died", "%s, %s of %s, has died", "%s, %s von %s, ist gestorben");
        t.add("message.kingdomsatwar.citizen.sleeping", "%s is asleep", "%s schläft");
        t.add("message.kingdomsatwar.citizen.status", "%s, %s of %s – %s", "%s, %s von %s – %s");
        t.add("message.kingdomsatwar.reputation.rank_up", "Your fame grows: %s (%s %% off with your citizens)",
                "Dein Ansehen wächst: %s (%s %% Rabatt bei deinen Bürgern)");
    }

    private static void trade(Text t) {
        t.add("gui.kingdomsatwar.trade.title", "Trade", "Handel");
        t.add("gui.kingdomsatwar.trade.left", "Trades before the break: %s", "Handel bis zur Pause: %s");
        t.add("gui.kingdomsatwar.trade.pause_hint", "Then the shop closes for %s (real time).", "Dann macht der Laden %s Pause (Echtzeit).");
        t.add("gui.kingdomsatwar.trade.hours", "%s h", "%s Std.");
        t.add("gui.kingdomsatwar.trade.minutes", "%s min", "%s Min.");
        t.add("gui.kingdomsatwar.trade.discount", "Discount: %s %%", "Rabatt: %s %%");
        t.add("gui.kingdomsatwar.trade.free", "Everything is free for you, Your Majesty!", "Für dich ist alles umsonst, Majestät!");
        t.add("gui.kingdomsatwar.trade.closed", "The shop is closed", "Der Laden ist geschlossen");
        t.add("gui.kingdomsatwar.trade.opens_in", "Opens again in %s", "Öffnet wieder in %s");
        t.add("gui.kingdomsatwar.trade.missing_items", "You don't have these goods", "Diese Ware hast du nicht");
        t.add("gui.kingdomsatwar.trade.missing_coins", "Not enough coins", "Nicht genug Münzen");
        t.add("message.kingdomsatwar.trade.done", "Done", "Erledigt");
        t.add("message.kingdomsatwar.trade.too_far", "Too far away", "Zu weit weg");
        t.add("message.kingdomsatwar.trade.closed", "The shop is closed", "Der Laden ist geschlossen");
        t.add("message.kingdomsatwar.trade.missing_items", "You don't have these goods", "Diese Ware hast du nicht");
        t.add("message.kingdomsatwar.trade.missing_coins", "Not enough coins", "Nicht genug Münzen");
        t.add("message.kingdomsatwar.trade.no_space", "No room in your inventory", "Kein Platz im Inventar");
        t.add("message.kingdomsatwar.trade.nothing", "Nothing to trade", "Nichts zu handeln");
        t.add("message.kingdomsatwar.trade.no_target", "The cartographer knows of no such place", "Der Kartograf kennt keinen solchen Ort");
        t.add("message.kingdomsatwar.trade.closing", "%s closes the shop for %s minutes", "%s schließt den Laden für %s Minuten");
    }

    private static void crown(Text t) {
        t.add("gui.kingdomsatwar.town.crown.title", "The Coronation", "Die Krönung");
        t.add("gui.kingdomsatwar.town.crown.text",
                "Whoever has defeated Nyxar, rules a city and enjoys the highest fame takes a seat on the throne of their own throne hall"
                        + " – wearing the Royal Crown – and is crowned.",
                "Wer Nyxar besiegt hat, eine Stadt regiert und das höchste Ansehen genießt, setzt sich mit der Königskrone auf"
                        + " den Thron im eigenen Thronsaal – und wird gekrönt.");
        t.add("gui.kingdomsatwar.town.crown.0", "Nyxar is defeated", "Nyxar ist besiegt");
        t.add("gui.kingdomsatwar.town.crown.1", "Your settlement is a city", "Deine Siedlung ist eine Stadt");
        t.add("gui.kingdomsatwar.town.crown.2", "Your fame is legendary", "Dein Ansehen ist legendär");
        t.add("gui.kingdomsatwar.town.crown.3", "A throne hall stands in your city", "In deiner Stadt steht ein Thronsaal");
        t.add("gui.kingdomsatwar.town.crown.4", "You wear the Royal Crown", "Du trägst die Königskrone");
        t.add("gui.kingdomsatwar.town.crown.ready", "Everything is ready: sit down on your throne!",
                "Alles ist bereit: Setz dich auf deinen Thron!");
        t.add("gui.kingdomsatwar.town.crown.done", "Crowned %s", "Gekrönt: %s");
        t.add("gui.kingdomsatwar.town.crown.address", "Title:", "Anrede:");
        t.add("message.kingdomsatwar.crown.king", "King", "König");
        t.add("message.kingdomsatwar.crown.queen", "Queen", "Königin");
        t.add("message.kingdomsatwar.crown.missing", "You cannot be crowned yet:", "Noch kannst du nicht gekrönt werden:");
        t.add("message.kingdomsatwar.crown.begins", "The bells ring – the coronation begins. Stay seated!",
                "Die Glocken läuten – die Krönung beginnt. Bleib sitzen!");
        t.add("message.kingdomsatwar.crown.aborted", "The coronation was interrupted", "Die Krönung wurde abgebrochen");
        t.add("message.kingdomsatwar.crown.already", "You already are %s of %s", "Du bist schon %s von %s");
        t.add("message.kingdomsatwar.crown.title", "Long live the King!", "Lang lebe der König!");
        t.add("message.kingdomsatwar.crown.title_queen", "Long live the Queen!", "Lang lebe die Königin!");
        t.add("message.kingdomsatwar.crown.subtitle", "%s rules over %s", "%s herrscht über %s");
        t.add("message.kingdomsatwar.crown.announce", "%s has been crowned King of %s!", "%s wurde zum König von %s gekrönt!");
        t.add("message.kingdomsatwar.crown.announce_queen", "%s has been crowned Queen of %s!", "%s wurde zur Königin von %s gekrönt!");
        t.add("message.kingdomsatwar.crown.free", "From now on your citizens give you everything for free.",
                "Von nun an geben dir deine Bürger alles umsonst.");
    }
}
