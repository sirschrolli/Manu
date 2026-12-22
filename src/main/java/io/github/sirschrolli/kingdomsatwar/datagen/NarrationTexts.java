package io.github.sirschrolli.kingdomsatwar.datagen;

/**
 * Die Texte des Erzählers – erzeugt aus {@code tools/audio/lines.py} und {@code lines_mehr.py} mit {@code tools/audio/write_texts.py}.
 * Nicht von Hand ändern: Die Stimme spricht genau diese Worte.
 */
final class NarrationTexts {
    private NarrationTexts() {}

    static void add(StoryTexts.Sink out) {
        story(out);
        moments(out);
        bosses(out);
        pages(out);
    }

    /** Das Intro und die Kapitel. */
    private static void story(StoryTexts.Sink out) {
        out.text("intro.kingdomsatwar.line1",
                "Before there were kings, there was light … and there was shadow.",
                "Bevor es Könige gab, gab es das Licht … und den Schatten.");
        out.text("intro.kingdomsatwar.line2",
                "It burst from the deep, and with it came Nyxar, the Shadow Dragon. Forests withered. Rivers ran black. Whole peoples vanished.",
                "Er brach aus der Tiefe hervor, und mit ihm Nyxar, der Schattendrache. Wälder verdorrten. Flüsse wurden schwarz. Ganze Völker verschwanden.");
        out.text("intro.kingdomsatwar.line3",
                "Six dragons rose against him – born of fire, ice, lightning, nature, earth and water. They could not kill him. So they locked him away.",
                "Sechs Drachen stellten sich ihm entgegen – geboren aus Feuer, Eis, Blitz, Natur, Erde und Wasser. Töten konnten sie ihn nicht. Also sperrten sie ihn ein.");
        out.text("intro.kingdomsatwar.line4",
                "They forged a Seal and split it into six shards. Ever since, each of them has carried one in its heart.",
                "Sie schmiedeten ein Siegel und teilten es in sechs Splitter. Jeder von ihnen trägt seitdem einen davon in seinem Herzen.");
        out.text("intro.kingdomsatwar.line5",
                "But shadows are patient. For centuries the darkness seeped through the Seal into their hearts – and turned guardians into beasts.",
                "Doch Schatten sind geduldig. Jahrhundertelang sickerte die Dunkelheit durch das Siegel in ihre Herzen – und machte aus Hütern Bestien.");
        out.text("intro.kingdomsatwar.line6",
                "The Seal is crumbling. If it breaks on its own, the Shadow World will swallow everything – in a single night.",
                "Das Siegel zerfällt. Bricht es von selbst, verschlingt die Schattenwelt alles – in einer einzigen Nacht.");
        out.text("intro.kingdomsatwar.line7",
                "There is only one way: free the dragons from their burden. Bring their shards to the ring of stones. Open the gate by your own hand – and finish what they began.",
                "Es gibt nur einen Weg: Befreie die Drachen von ihrer Last. Bring ihre Splitter in den Kreis der Steine. Öffne das Tor mit eigener Hand – und beende, was sie begannen.");
        out.text("intro.kingdomsatwar.line8",
                "But no one defeats six dragons alone. Found a kingdom. Gather knights around you. Raise an army.",
                "Doch niemand bezwingt sechs Drachen allein. Gründe ein Königreich. Sammle Ritter um dich. Stell ein Heer auf.");
        out.text("intro.kingdomsatwar.line9",
                "This is your kingdom.",
                "Dies ist dein Königreich.");
        out.text("intro.kingdomsatwar.line10",
                "And this is your war.",
                "Und dies ist dein Krieg.");
        out.text("intro.kingdomsatwar.song1",
                "Fly, dragon, fly through the night!",
                "Flieg, Drache, flieg durch die Nacht!");
        out.text("intro.kingdomsatwar.song2",
                "The final morning is bright.",
                "Sechs Steine halten die Wacht.");
        out.text("intro.kingdomsatwar.song3",
                "And when the seal breaks apart,",
                "Und wenn das Siegel zerbricht,");
        out.text("intro.kingdomsatwar.song4",
                "bring the fire in your heart!",
                "dann trägst du das Licht!");
        out.text("intro.kingdomsatwar.song5",
                "Fly, dragon, fly through the night!",
                "Flieg, Drache, flieg durch die Nacht!");
        out.text("intro.kingdomsatwar.song6",
                "Six stones are guarding the light.",
                "Der letzte Morgen erwacht.");
        out.text("intro.kingdomsatwar.song7",
                "And when the seal breaks apart,",
                "Und wenn das Siegel zerbricht,");
        out.text("intro.kingdomsatwar.song8",
                "bring the fire in your heart!",
                "dann trägst du das Licht!");
        out.text("story.kingdomsatwar.narration.kingdom",
                "No one defeats six dragons alone. Find a piece of land, plant your banner there – and win the first who will entrust you with his sword.",
                "Niemand bezwingt sechs Drachen allein. Such dir ein Stück Land, pflanze dort dein Banner – und gewinne den Ersten, der dir sein Schwert anvertraut.");
        out.text("story.kingdomsatwar.narration.chronicle",
                "The first now follow you. Open the Chronicle, left behind by the last keepers of the Seal. It leads you to a ring of six stones – to the place where the Seal was forged.",
                "Die Ersten folgen dir. Nun schlag die Chronik auf: Die letzten Hüter des Siegels haben sie hinterlassen. Sie führt dich zu einem Kreis aus sechs Steinen – dorthin, wo das Siegel einst geschmiedet wurde.");
        out.text("story.kingdomsatwar.narration.dragon_1",
                "Six stones, six empty niches. Every shard must return here. The dragon compass shows you where the dragons sleep. Free them – one by one.",
                "Sechs Steine, sechs leere Nischen. Hierher muss jeder Splitter zurückkehren. Der Drachenkompass zeigt dir, wo die Drachen schlafen. Befreie sie – einen nach dem anderen.");
        out.text("story.kingdomsatwar.narration.fallen_fire",
                "Pyrrhon, the Ash Lord, is free. His rage has burned out – and in the ashes a new life waits.",
                "Pyrrhon, der Aschenfürst, ist frei. Sein Zorn ist erloschen – und in der Asche wartet ein neues Leben.");
        out.text("story.kingdomsatwar.narration.fallen_ice",
                "Glaciara, the Frost Queen, is free. For the first time in centuries, the ice around her heart is thawing.",
                "Glaciara, die Frostkönigin, ist frei. Zum ersten Mal seit Jahrhunderten taut das Eis um ihr Herz.");
        out.text("story.kingdomsatwar.narration.fallen_lightning",
                "Voltarion, the Stormbringer, is free. Above the peaks, his last thunder fades away.",
                "Voltarion, der Sturmbringer, ist frei. Über den Gipfeln verhallt sein letzter Donner.");
        out.text("story.kingdomsatwar.narration.fallen_nature",
                "Verdantis, Guardian of the Grove, is free. Where she fell, new blossoms are already opening.",
                "Verdantis, die Hüterin des Hains, ist frei. Wo sie fiel, treiben schon neue Blüten.");
        out.text("story.kingdomsatwar.narration.fallen_earth",
                "Terragon, the Mountainbreaker, is free. The earth breathes again.",
                "Terragon, der Bergbrecher, ist frei. Die Erde atmet auf.");
        out.text("story.kingdomsatwar.narration.fallen_water",
                "Thalassa, Mistress of the Deep, is free. The sea lies still as glass.",
                "Thalassa, die Herrin der Tiefe, ist frei. Das Meer liegt still wie ein Spiegel.");
        out.text("story.kingdomsatwar.narration.remaining_5",
                "Five dragons still carry the burden. Bring the shard to its stone in the circle.",
                "Fünf Drachen tragen die Last noch immer. Bring den Splitter zu seinem Stein im Kreis.");
        out.text("story.kingdomsatwar.narration.remaining_4",
                "Four dragons remain. With every shard, something stirs beneath the stones. It can feel you.",
                "Noch vier Drachen. Mit jedem Splitter regt sich etwas unter den Steinen. Es spürt dich.");
        out.text("story.kingdomsatwar.narration.remaining_3",
                "Half the task is done. Three dragons are free. But at night a voice whispers from the deep – do not listen to it.",
                "Die Hälfte ist geschafft. Drei Drachen sind frei. Doch nachts flüstert eine Stimme aus der Tiefe – hör nicht auf sie.");
        out.text("story.kingdomsatwar.narration.remaining_2",
                "Two dragons remain. The Seal groans like old ice. There is not much time left.",
                "Noch zwei Drachen. Das Siegel ächzt wie altes Eis. Viel Zeit bleibt nicht.");
        out.text("story.kingdomsatwar.narration.remaining_1",
                "The last dragon waits. After that there is no turning back: with its shard you will open the gate. Arm your army.",
                "Der letzte Drache wartet. Danach gibt es kein Zurück: Mit seinem Splitter öffnest du das Tor. Rüste dein Heer.");
        out.text("story.kingdomsatwar.narration.all_fallen",
                "All six dragons are free! Now set the last shards in place – and open the gate before it opens on its own.",
                "Alle sechs Drachen sind frei! Nun setze die letzten Splitter ein – und öffne das Tor, bevor es sich von selbst öffnet.");
        out.text("story.kingdomsatwar.narration.seal",
                "The Seal is broken – by your hand, not by his. The gate stands open. Beyond it lies the Shadow World. And there Nyxar waits.",
                "Das Siegel ist gebrochen – durch deine Hand, nicht durch seine. Das Tor steht offen. Dahinter liegt die Schattenwelt. Und dort wartet Nyxar.");
        out.text("story.kingdomsatwar.narration.shadow",
                "The Shadow World. For centuries the Umbran folk have lived here, trapped with their tormentor. Find the citadel. Find Nyxar. And end this.",
                "Die Schattenwelt. Seit Jahrhunderten lebt hier das Volk der Umbrer, gefangen mit seinem Peiniger. Finde die Zitadelle. Finde Nyxar. Und beende es.");
        out.text("story.kingdomsatwar.narration.nyxar",
                "Nyxar has fallen! The shadows recede, and the Umbrans are free. Yet his heart still beats in your hand.",
                "Nyxar ist gefallen! Die Schatten weichen, und die Umbrer sind frei. Doch sein Herz schlägt noch in deiner Hand.");
        out.text("story.kingdomsatwar.narration.crown",
                "Return home. Your people have found a hero – now they need a crown.",
                "Kehr heim. Dein Volk hat einen Helden gefunden – nun braucht es eine Krone.");
        out.text("story.kingdomsatwar.narration.crowned",
                "Long live the crown! Yet at night the Heart of Shadows beats louder than ever before. It calls to a place without stars.",
                "Lang lebe die Krone! Doch in der Nacht schlägt das Herz der Schatten lauter als je zuvor. Es ruft an einen Ort ohne Sterne.");
        out.text("story.kingdomsatwar.narration.void",
                "The Void. Here, everything that once was comes to an end. And on a broken throne waits the last king of a dead world.",
                "Die Leere. Hier endet alles, was einmal war. Und auf einem zerbrochenen Thron wartet der letzte König einer toten Welt.");
        out.text("story.kingdomsatwar.narration.king_fallen",
                "The Shattered King has found peace. The shards of his crown become a key – to the place where his world died.",
                "Der Zerbrochene König hat Frieden gefunden. Aus den Splittern seiner Krone wird ein Schlüssel – zu dem Ort, an dem seine Welt starb.");
        out.text("story.kingdomsatwar.narration.abyss",
                "The Abyss. Here the World-Eater gnaws at the roots of the worlds. One it has already devoured. Yours is next.",
                "Der Abgrund. Hier nagt der Weltenfresser an den Wurzeln der Welten. Eine hat er schon verschlungen. Deine ist die nächste.");
        out.text("story.kingdomsatwar.narration.eater_fallen",
                "The World-Eater is dead! And deep within it glows a spark older than all worlds: the spark of the Creator.",
                "Der Weltenfresser ist tot! Und tief in ihm glimmt ein Funke, älter als alle Welten: der Funke des Schöpfers.");
        out.text("story.kingdomsatwar.narration.creator",
                "Whoever saves worlds, the Creator himself wishes to see. Lay the spark in his altar – and show him who you are.",
                "Wer Welten rettet, den will der Schöpfer selbst sehen. Lege den Funken in seinen Altar – und zeig ihm, wer du bist.");
        out.text("story.kingdomsatwar.narration.end",
                "And so the Chronicle ends. A wanderer who began with nothing freed dragons, drove back the shadows and saved worlds. The next story … is yours to write.",
                "Und so endet die Chronik. Ein Wanderer, der mit nichts begann, hat Drachen befreit, Schatten vertrieben und Welten gerettet. Die nächste Geschichte … schreibst du.");
    }

    /** Besondere Augenblicke (siehe {@code story.Moments}). */
    private static void moments(StoryTexts.Sink out) {
        out.text("story.kingdomsatwar.narration.circle_early",
                "Six stones, silent and cold. Remember this place. But first, the world needs your kingdom.",
                "Sechs Steine, stumm und kalt. Merk dir diesen Ort. Doch zuerst braucht die Welt dein Königreich.");
        out.text("story.kingdomsatwar.narration.gate_dragons",
                "This sleep runs too deep. First find the place where it began: the ring of six stones.",
                "Dieser Schlaf ist zu tief. Finde zuerst den Ort, an dem er begann: den Kreis der sechs Steine.");
        out.text("story.kingdomsatwar.narration.gate_void",
                "The heart beats, but it will not obey you. It follows only a crowned head.",
                "Das Herz schlägt, doch es gehorcht dir nicht. Es folgt nur einem gekrönten Haupt.");
        out.text("story.kingdomsatwar.narration.gate_creator",
                "The altar is silent. Something still gnaws at the roots of the worlds. Only when it is dead will the Creator hear you.",
                "Der Altar schweigt. Noch nagt etwas an den Wurzeln der Welten. Erst wenn es tot ist, wird der Schöpfer dich hören.");
        out.text("story.kingdomsatwar.narration.first_shard",
                "The stone accepts the shard. A light that was dark for centuries begins to glow.",
                "Der Stein nimmt den Splitter an. Ein Licht, das Jahrhunderte dunkel war, beginnt zu leuchten.");
        out.text("story.kingdomsatwar.narration.town_founded",
                "A banner in the wind, a fire, a few tents. This is how all great realms began.",
                "Ein Banner im Wind, ein Feuer, ein paar Zelte. So haben alle großen Reiche begonnen.");
        out.text("story.kingdomsatwar.narration.town_village",
                "The camp has become a village. Smoke rises from the chimneys, and in the evening there is laughter.",
                "Aus dem Lager ist ein Dorf geworden. Rauch steigt aus den Schornsteinen, und am Abend hört man Lachen.");
        out.text("story.kingdomsatwar.narration.town_market",
                "Merchants are asking the way to you. Your village is a market town now – and at markets, people talk.",
                "Händler fragen nach dem Weg zu dir. Dein Dorf ist jetzt ein Marktflecken – und auf Märkten wird geredet.");
        out.text("story.kingdomsatwar.narration.town_city",
                "A city. Your name now stands on maps you have never seen. Not everyone is glad to read it.",
                "Eine Stadt. Dein Name steht jetzt auf Karten, die du nie gesehen hast. Nicht jeder liest ihn gern.");
        out.text("story.kingdomsatwar.narration.castle_taken",
                "The first castle has fallen. From this day on, no one will overlook you.",
                "Die erste Burg ist gefallen. Von heute an übersieht dich niemand mehr.");
        out.text("story.kingdomsatwar.narration.raid",
                "Horns beyond the walls. They are coming. Show them who this land belongs to.",
                "Hörner vor den Mauern. Sie kommen. Zeig ihnen, wem dieses Land gehört.");
        out.text("story.kingdomsatwar.narration.world_nether",
                "The Nether. Here the world burns from within. Mind your steps – and do not trust the ground.",
                "Der Nether. Hier brennt die Welt von innen. Achte auf deine Schritte – und trau dem Boden nicht.");
        out.text("story.kingdomsatwar.narration.world_end",
                "The end of the world. No road leads any further. And yet something lives here that is very old … and very alone.",
                "Das Ende der Welt. Weiter führt keine Straße. Und doch wohnt hier etwas, das sehr alt ist … und sehr allein.");
        out.text("story.kingdomsatwar.narration.world_fae",
                "The Fae Realm. Here the moon shines even by day, and nothing is as harmless as it looks.",
                "Das Feenreich. Hier scheint der Mond auch am Tag, und nichts ist so harmlos, wie es aussieht.");
        out.text("story.kingdomsatwar.narration.world_urmeer",
                "The Primordial Sea. Older than any land. What swims down here has never seen a king.",
                "Das Urmeer. Älter als jedes Land. Was hier unten schwimmt, hat noch nie einen König gesehen.");
        out.text("story.kingdomsatwar.narration.world_mirror",
                "The Mirror Realm. Everything is as you know it. Only that here, someone is looking back.",
                "Das Spiegelreich. Alles ist, wie du es kennst. Nur dass hier jemand zurückblickt.");
        out.text("story.kingdomsatwar.narration.blood_moon",
                "The moon is red. On nights like this, the wise stay indoors … and heroes reach for their swords.",
                "Der Mond ist rot. In solchen Nächten bleiben kluge Leute im Haus … und Helden greifen zum Schwert.");
        out.text("story.kingdomsatwar.narration.eclipse",
                "In broad daylight, night falls. Even the birds are silent.",
                "Am helllichten Tag wird es Nacht. Selbst die Vögel schweigen.");
        out.text("story.kingdomsatwar.narration.wild_hunt",
                "Do you hear the hounds? The Wild Hunt rides. Do not run from it. It loves it when someone runs.",
                "Hörst du die Hunde? Die Wilde Jagd reitet. Lauf nicht vor ihr davon. Sie liebt es, wenn jemand läuft.");
        out.text("story.kingdomsatwar.narration.eruption",
                "The mountain has been silent for a long time. Now it has something to say. Run!",
                "Der Berg hat lange geschwiegen. Jetzt hat er etwas zu sagen. Lauf!");
        out.text("story.kingdomsatwar.narration.dungeon",
                "A dungeon. The door opens easily. Getting out is harder.",
                "Ein Dungeon. Die Tür geht leicht auf. Hinaus kommt man schwerer.");
        out.text("story.kingdomsatwar.narration.first_death",
                "This is how many a story ends. Not yours. Get up.",
                "So endet manche Geschichte. Deine nicht. Steh auf.");
        out.text("story.kingdomsatwar.narration.hatched",
                "The shell breaks. Two eyes look up at you – and will never forget you.",
                "Die Schale bricht. Zwei Augen sehen dich an – und vergessen dich nie wieder.");
        out.text("story.kingdomsatwar.narration.first_flight",
                "And then the wind carries you. From up here, even a kingdom looks small.",
                "Und dann trägt dich der Wind. Von hier oben sieht selbst ein Königreich klein aus.");
        out.text("story.kingdomsatwar.narration.vampire",
                "Your heart beats slower. Then not at all. Welcome to the night.",
                "Dein Herz schlägt langsamer. Dann gar nicht mehr. Willkommen in der Nacht.");
        out.text("story.kingdomsatwar.narration.hero_100",
                "A hundred levels. In the taverns they already tell stories about you. Half of them are even true.",
                "Hundert Stufen. In den Tavernen erzählt man sich schon Geschichten über dich. Die Hälfte davon ist sogar wahr.");
        out.text("story.kingdomsatwar.narration.hero_500",
                "Five hundred levels. By now, children bear your name.",
                "Fünfhundert Stufen. Inzwischen tragen Kinder deinen Namen.");
        out.text("story.kingdomsatwar.narration.hero_1000",
                "A thousand levels. There is nothing more to learn. Only more to do.",
                "Tausend Stufen. Mehr gibt es nicht zu lernen. Nur noch zu tun.");
    }

    /** Ein Satz zu jedem Boss (siehe {@code client.story.BossNarration}). */
    private static void bosses(StoryTexts.Sink out) {
        out.text("story.kingdomsatwar.narration.boss_fire",
                "The lake of lava boils. Pyrrhon awakens!",
                "Der Lavasee kocht. Pyrrhon erwacht!");
        out.text("story.kingdomsatwar.narration.boss_ice",
                "The ice begins to crack. Glaciara opens her eyes.",
                "Das Eis bekommt Risse. Glaciara schlägt die Augen auf.");
        out.text("story.kingdomsatwar.narration.boss_lightning",
                "The air smells of thunder. Voltarion is coming.",
                "Die Luft riecht nach Gewitter. Voltarion kommt.");
        out.text("story.kingdomsatwar.narration.boss_nature",
                "The hill is breathing. Verdantis rises.",
                "Der Hügel atmet. Verdantis erhebt sich.");
        out.text("story.kingdomsatwar.narration.boss_earth",
                "The earth trembles. Terragon is awake!",
                "Die Erde bebt. Terragon ist wach!");
        out.text("story.kingdomsatwar.narration.boss_water",
                "The water draws back. Thalassa rises from the deep.",
                "Das Wasser zieht sich zurück. Thalassa steigt aus der Tiefe.");
        out.text("story.kingdomsatwar.narration.boss_shadow",
                "There he is. Nyxar. For centuries he has waited for someone to open this gate. Make him regret his joy.",
                "Da ist er. Nyxar. Jahrhunderte hat er darauf gewartet, dass jemand dieses Tor öffnet. Lass ihn die Freude bereuen.");
        out.text("story.kingdomsatwar.narration.boss_void",
                "The Shattered King rises. He does not fight out of anger. He fights because nothing else is left to him.",
                "Der Zerbrochene König erhebt sich. Er kämpft nicht aus Zorn. Er kämpft, weil ihm nichts anderes geblieben ist.");
        out.text("story.kingdomsatwar.narration.boss_world_eater",
                "Twelve segments, one hunger. The World-Eater has caught your scent.",
                "Zwölf Glieder, ein Hunger. Der Weltenfresser hat dich gewittert.");
        out.text("story.kingdomsatwar.narration.boss_schrolli",
                "Schrolli, the Creator. He dreamed up this world – and you along with it. Now he wants to know if you turned out well.",
                "Schrolli, der Schöpfer. Er hat diese Welt erdacht – und dich gleich mit. Nun will er wissen, ob du ihm gelungen bist.");
        out.text("story.kingdomsatwar.narration.boss_schrolli_true",
                "You made him smile. That is not a good sign. Now you will see his true face.",
                "Du hast ihn zum Lächeln gebracht. Das ist kein gutes Zeichen. Jetzt siehst du sein wahres Gesicht.");
        out.text("story.kingdomsatwar.narration.boss_schrolli_almighty",
                "No more words. No way back. Only you and the Almighty.",
                "Keine Worte mehr. Kein Zurück. Nur noch du und der Allmächtige.");
        out.text("story.kingdomsatwar.narration.boss_mage_fire",
                "Ignatius. All his life he has spoken with the fire. Today, it speaks to you.",
                "Ignatius. Ein Leben lang hat er mit dem Feuer gesprochen. Heute spricht es mit dir.");
        out.text("story.kingdomsatwar.narration.boss_mage_ice",
                "Isolde. They say her heart is made of ice. That is not true. She no longer has one.",
                "Isolde. Man sagt, ihr Herz sei aus Eis. Das stimmt nicht. Sie hat keines mehr.");
        out.text("story.kingdomsatwar.narration.boss_mage_lightning",
                "Fulgor. By the time you hear the thunder, he has already struck you.",
                "Fulgor. Bis du den Donner hörst, hat er dich längst getroffen.");
        out.text("story.kingdomsatwar.narration.boss_mage_nature",
                "Sylvana. The forest has told her everything. Even your name.",
                "Sylvana. Der Wald hat ihr alles verraten. Auch deinen Namen.");
        out.text("story.kingdomsatwar.narration.boss_mage_earth",
                "Gorvan. Mountains are patient. He is not.",
                "Gorvan. Berge sind geduldig. Er ist es nicht.");
        out.text("story.kingdomsatwar.narration.boss_mage_water",
                "Marena. She likes to play with her guests. The way the sea plays with ships.",
                "Marena. Sie spielt gern mit ihren Gästen. So wie das Meer mit Schiffen.");
        out.text("story.kingdomsatwar.narration.boss_kraken",
                "The sea falls silent. Too silent. Something huge is coming up.",
                "Die See wird still. Zu still. Etwas Großes kommt herauf.");
        out.text("story.kingdomsatwar.narration.boss_reef",
                "What you took for an island … is standing up. Karkinos, the Reef Colossus!",
                "Was du für eine Insel gehalten hast … steht auf. Karkinos, der Riffkoloss!");
        out.text("story.kingdomsatwar.narration.boss_sea_witch",
                "The Sea Witch. She laughs before you understand the joke.",
                "Die Meerhexe. Sie lacht, noch bevor du den Witz verstehst.");
        out.text("story.kingdomsatwar.narration.boss_forge",
                "Malleus, the Ember Smith. His hammer has shaped mountains. And broken heroes.",
                "Malleus, der Glutschmied. Sein Hammer hat Berge geformt. Und Helden zerbrochen.");
        out.text("story.kingdomsatwar.narration.boss_ignara",
                "Ignara, the Flame Priestess. She does not pray to the fire. The fire prays to her.",
                "Ignara, die Flammenpriesterin. Sie betet nicht zum Feuer. Das Feuer betet zu ihr.");
        out.text("story.kingdomsatwar.narration.boss_star",
                "Asteria. She has counted all the stars. She did not count you.",
                "Asteria. Sie hat alle Sterne gezählt. Dich hat sie nicht mitgezählt.");
        out.text("story.kingdomsatwar.narration.boss_phasmor",
                "Phasmor. Do not believe what you see. And even less what you do not.",
                "Phasmor. Glaub nicht, was du siehst. Und erst recht nicht, was du nicht siehst.");
        out.text("story.kingdomsatwar.narration.boss_sordin",
                "Sordin, the Cantor of Silence. Be quiet. He hears everything.",
                "Sordin, der Kantor der Stille. Sei leise. Er hört alles.");
        out.text("story.kingdomsatwar.narration.boss_robber_knight",
                "The Robber Knight. He calls it a toll. The merchants call it something else.",
                "Der Raubritter. Er nennt es Wegzoll. Die Händler nennen es anders.");
        out.text("story.kingdomsatwar.narration.boss_ventor",
                "Ventor, Gladiator of the Winds! In this arena, no one has ever defeated the storm.",
                "Ventor, der Gladiator der Winde! In dieser Arena hat noch niemand den Sturm besiegt.");
        out.text("story.kingdomsatwar.narration.boss_quetzara",
                "Quetzara, the Feathered Serpent. Her people are long gone. She still guards them.",
                "Quetzara, die Gefiederte Schlange. Ihr Volk ist längst fort. Sie bewacht es noch immer.");
        out.text("story.kingdomsatwar.narration.boss_moth",
                "Noctua, the Moth Queen. The moonlight belongs to her. You are standing right in it.",
                "Noctua, die Mottenkönigin. Das Mondlicht gehört ihr. Du stehst mitten darin.");
        out.text("story.kingdomsatwar.narration.boss_mystic",
                "Ladies and gentlemen … MissMystik! The audience has never been this quiet.",
                "Meine Damen und Herren … MissMystik! Das Publikum war noch nie so still.");
        out.text("story.kingdomsatwar.narration.boss_keeper",
                "The Stone Keeper. He was already old when the moon was young.",
                "Der Steinhüter. Er war schon alt, als der Mond noch jung war.");
        out.text("story.kingdomsatwar.narration.boss_soul_shepherd",
                "The Soul Shepherd counts his flock. One soul is still missing.",
                "Der Seelenhirte zählt seine Herde. Eine Seele fehlt ihm noch.");
        out.text("story.kingdomsatwar.narration.boss_star_weaver",
                "The Star Weaver. Every thread is a fate. Yours is hanging rather loose right now.",
                "Die Sternenweberin. Jeder Faden ist ein Schicksal. Deiner hängt gerade sehr locker.");
        out.text("story.kingdomsatwar.narration.boss_hour_warden",
                "The Hour Warden. He has all the time in the world. You do not.",
                "Der Stundenwächter. Er hat alle Zeit der Welt. Du nicht.");
        out.text("story.kingdomsatwar.narration.boss_anni",
                "Anni, the Troll. Something is wrong here. Something is wrong here. Something … is wrong here.",
                "Anni, der Troll. Hier stimmt etwas nicht. Hier stimmt etwas nicht. Hier stimmt … etwas nicht.");
        out.text("story.kingdomsatwar.narration.boss_dungeon_master",
                "Manuel, Master of the Dungeons. He built every trap in here himself. And he is proud of them all.",
                "Manuel, der Herr der Dungeons. Jede Falle hier hat er selbst gebaut. Und er ist stolz auf alle.");
        out.text("story.kingdomsatwar.narration.boss_ender_dragon",
                "The Ender Dragon. It carries no seal, and it knows no mercy.",
                "Der Enderdrache. Er trägt kein Siegel, und er kennt keine Gnade.");
        out.text("story.kingdomsatwar.narration.boss_wither",
                "You summoned him yourself. The Ash King does not forget such things.",
                "Du hast ihn selbst gerufen. Der Aschenkönig vergisst so etwas nicht.");
        out.text("story.kingdomsatwar.narration.boss_realm_lord",
                "The lord of this castle faces you himself. You have to give him that.",
                "Der Herr dieser Burg stellt sich dir selbst. Das muss man ihm lassen.");
        out.text("story.kingdomsatwar.narration.boss_minotaur",
                "Footsteps. Heavy and slow. The Minotaur knows every corner in here. You do not.",
                "Schritte. Schwer und langsam. Der Minotaurus kennt hier jeden Winkel. Du nicht.");
        out.text("story.kingdomsatwar.narration.boss_necromancer",
                "Malachor, the Necromancer. Only one kind of seed grows in this field.",
                "Malachor, der Nekromant. Auf diesem Acker geht nur eine Saat auf.");
        out.text("story.kingdomsatwar.narration.boss_cyclops",
                "One eye. He needs no more than that to see you.",
                "Ein Auge. Mehr braucht er nicht, um dich zu sehen.");
        out.text("story.kingdomsatwar.narration.boss_wild_huntsman",
                "The Wild Huntsman dismounts. He does that only when he likes the prey.",
                "Der Wilde Jäger steigt ab. Das tut er nur, wenn ihm die Beute gefällt.");
        out.text("story.kingdomsatwar.narration.boss_crypt_king",
                "Morvan, the Crypt King. He took his crown to the grave. And everyone who came to fetch it.",
                "Morvan, der Gruftkönig. Er hat seine Krone mit ins Grab genommen. Und jeden, der sie holen wollte.");
        out.text("story.kingdomsatwar.narration.boss_brood_mother",
                "Something rustles on the walls. The Brood Mother is hungry. And she has a great many children.",
                "Es raschelt an den Wänden. Die Brutmutter hat Hunger. Und sehr viele Kinder.");
        out.text("story.kingdomsatwar.narration.boss_rune_warden",
                "The runes light up. The warden of the dwarves does what he was told a thousand years ago.",
                "Die Runen glühen auf. Der Wächter der Zwerge tut, was man ihm vor tausend Jahren befohlen hat.");
        out.text("story.kingdomsatwar.narration.boss_troll_father",
                "Grumbold, the Troll Father. He has never let a guest leave. At least not in one piece.",
                "Grumbold, der Trollvater. Er hat noch nie einen Gast wieder gehen lassen. Zumindest nicht am Stück.");
        out.text("story.kingdomsatwar.narration.boss_ghost_captain",
                "Captain Blacktide. His ship went down. No one ever told him.",
                "Kapitän Schwarzflut. Sein Schiff ist gesunken. Ihm hat es nur keiner gesagt.");
        out.text("story.kingdomsatwar.narration.boss_sand_pharaoh",
                "Sand trickles from his wrappings. The Pharaoh does not ask who woke him. He knows.",
                "Der Sand rieselt aus seinen Binden. Der Pharao fragt nicht, wer ihn geweckt hat. Er weiß es.");
        out.text("story.kingdomsatwar.narration.boss_jackal_warden",
                "The Jackal weighs your heart. He is hoping it is too heavy.",
                "Der Schakal wägt dein Herz. Er hofft, dass es zu schwer ist.");
        out.text("story.kingdomsatwar.narration.boss_spider_queen",
                "Do not look up. The Spider Queen does not like to be stared at.",
                "Schau nicht nach oben. Die Spinnenkönigin mag es nicht, wenn man starrt.");
        out.text("story.kingdomsatwar.narration.boss_spider_knight",
                "The Spider Knight. He serves the queen. Get out of his way, or into her web.",
                "Der Spinnenritter. Er dient der Königin. Geh ihm aus dem Weg oder ins Netz.");
        out.text("story.kingdomsatwar.narration.boss_fungal_colossus",
                "The ground is growing. No. The ground is standing up.",
                "Der Boden wächst. Nein. Der Boden steht auf.");
        out.text("story.kingdomsatwar.narration.boss_mycelium_mother",
                "The Mycelium Mother is everywhere. You are already standing on her.",
                "Die Myzelmutter ist überall. Du stehst schon auf ihr.");
        out.text("story.kingdomsatwar.narration.boss_thorn_queen",
                "The Thorn Queen does not receive just anyone. And those she receives, stay.",
                "Die Dornenkönigin empfängt nicht jeden. Und wer empfangen wird, bleibt.");
        out.text("story.kingdomsatwar.narration.boss_chorus_warden",
                "The Chorus Warden. You have stepped on his flower beds.",
                "Der Gartenhüter. Du bist auf seine Beete getreten.");
        out.text("story.kingdomsatwar.narration.boss_chain_lord",
                "The Chain Lord. Every link of his chain once had a name.",
                "Der Kettenfürst. Jedes Glied an seiner Kette hatte einmal einen Namen.");
        out.text("story.kingdomsatwar.narration.boss_shadow_archivist",
                "The Shadow Archivist opens a blank page. Your name is already at the top.",
                "Der Schattenarchivar schlägt eine leere Seite auf. Oben steht schon dein Name.");
        out.text("story.kingdomsatwar.narration.boss_void_keeper",
                "The Warped Keeper. He no longer knows what he guards. Only that he does.",
                "Der Verzerrte Wärter. Er weiß nicht mehr, was er bewacht. Nur noch, dass.");
        out.text("story.kingdomsatwar.narration.boss_brass_sentinel",
                "Gears lock together. The Brass Sentinel has finished calculating you.",
                "Zahnräder greifen ineinander. Der Messingwächter hat dich zu Ende gerechnet.");
        out.text("story.kingdomsatwar.narration.boss_clockmaker",
                "The Clockmaker. He would love to build something into you. It will not be time.",
                "Der Uhrmacher. Er baut dir gern etwas ein. Zeit wird es nicht sein.");
        out.text("story.kingdomsatwar.narration.boss_gorrak",
                "Gorrak, the Jailer. He has one cell left.",
                "Gorrak, der Kerkermeister. Eine Zelle hat er noch frei.");
    }

    /** Die Seiten der Chronik (der Erzähler liest sie Absatz für Absatz vor). */
    private static void pages(StoryTexts.Sink out) {
        out.text("chronicle.kingdomsatwar.prolog.text",
                "Before there were kings, shadow burst from the deep, and with it came Nyxar, the Shadow Dragon. He devoured forests, rivers and whole peoples.\n\nSix dragons rose against him: fire, ice, lightning, nature, earth and water. They could not kill him. So they locked him away behind a seal, and each of them has carried a shard of it in its heart ever since.\n\nBut for centuries the darkness seeped through. It turned the guardians into beasts, and now the seal is crumbling. If it breaks on its own, the Shadow World will swallow everything in a single night.",
                "Bevor es Könige gab, brach der Schatten aus der Tiefe hervor, und mit ihm Nyxar, der Schattendrache. Er verschlang Wälder, Flüsse und ganze Völker.\n\nSechs Drachen stellten sich ihm entgegen: Feuer, Eis, Blitz, Natur, Erde und Wasser. Töten konnten sie ihn nicht. Also sperrten sie ihn hinter ein Siegel, und jeder von ihnen trägt seitdem einen Splitter davon im Herzen.\n\nDoch jahrhundertelang sickerte die Dunkelheit hindurch. Sie machte aus den Hütern Bestien, und nun zerfällt das Siegel. Bricht es von selbst, verschlingt die Schattenwelt alles in einer einzigen Nacht.");
        out.text("chronicle.kingdomsatwar.kingdom.text",
                "There is only one way: someone must free the dragons from their burden, open the gate by their own hand and defeat Nyxar. No one can do that alone.\n\nPlant a town banner and found your settlement. Coins buy you a builder, farmers and craftsmen. Knights and mercenaries can be found in the villages – they are the beginning of your army.",
                "Es gibt nur einen Weg: Jemand muss die Drachen von ihrer Last befreien, das Tor mit eigener Hand öffnen und Nyxar besiegen. Allein schafft das niemand.\n\nPflanze ein Stadtbanner und gründe deine Siedlung. Mit Münzen heuerst du einen Baumeister, Bauern und Handwerker an. Ritter und Söldner findest du in den Dörfern – sie sind der Anfang deines Heeres.");
        out.text("chronicle.kingdomsatwar.chronicle.text",
                "This chronicle comes from the last keepers of the seal. Generation after generation they wrote down what they knew, until none of them were left.\n\nIt leads you to a ring of six monoliths, not far from the heart of the world. There the seal was forged, and only there can the gate be opened on purpose. The pages themselves show you the way.",
                "Diese Chronik stammt von den letzten Hütern des Siegels. Generation um Generation schrieben sie auf, was sie wussten, bis keiner mehr übrig war.\n\nSie führt dich zu einem Kreis aus sechs Monolithen, nicht weit vom Herzen der Welt. Dort wurde das Siegel geschmiedet, und nur dort lässt sich das Tor mit Absicht öffnen. Die Seiten selbst weisen dir den Weg.");
        out.text("chronicle.kingdomsatwar.dragons.text",
                "Every dragon has its monolith, and that is where its shard must return.\n\nThe dragons sleep in their nests, each in its own land. The darkness inside them no longer lets them recognise anyone, so you can only free them in battle. Take your army. The dragon compass shows you the way.\n\nOnce a dragon is released from its burden, its shard and an egg remain. Raise the hatchling: the old guardian lives on in it – without the shadow.",
                "Zu jedem Drachen gehört ein Monolith, und dorthin muss sein Splitter zurückkehren.\n\nDie Drachen schlafen in ihren Nestern, jeder in seinem eigenen Land. Die Dunkelheit in ihnen lässt sie niemanden mehr erkennen, darum kannst du sie nur im Kampf befreien. Nimm dein Heer mit. Der Drachenkompass weist dir den Weg.\n\nIst ein Drache von seiner Last erlöst, bleiben sein Splitter und ein Ei zurück. Zieh das Junge groß: In ihm lebt der alte Hüter weiter – ohne den Schatten.");
        out.text("chronicle.kingdomsatwar.seal.text",
                "When the last shard came to rest in its monolith, the seal broke – by your hand, not by Nyxar's. That was the plan: he is not ready yet, and you will come to him before he comes to you.\n\nAt the heart of the circle yawns the gate to the Shadow World. Arm yourself well and take your army with you.",
                "Als der letzte Splitter in seinem Monolithen ruhte, zerbrach das Siegel – durch deine Hand, nicht durch Nyxars. Das war der Plan: Er ist noch nicht bereit, und du kommst zu ihm, bevor er zu dir kommt.\n\nIm Herzen des Kreises klafft das Tor in die Schattenwelt. Rüste dich gut und nimm dein Heer mit.");
        out.text("chronicle.kingdomsatwar.nyxar.text",
                "Beyond the gate lies the land that was locked away together with Nyxar. The Umbrans have lived here in twilight for centuries. In their villages, moonsilver buys you nightsteel and good advice.\n\nNyxar sleeps on the throne of the Shadow Citadel. Here the dragon compass points to nothing else. Whoever enters his throne court wakes him.",
                "Hinter dem Tor liegt das Land, das zusammen mit Nyxar eingesperrt wurde. Seit Jahrhunderten leben hier die Umbrer im Zwielicht. In ihren Dörfern bekommst du für Mondsilber Nachtstahl und guten Rat.\n\nNyxar schläft auf dem Thron der Schattenzitadelle. Der Drachenkompass zeigt hier auf nichts anderes mehr. Wer den Thronhof betritt, weckt ihn.");
        out.text("chronicle.kingdomsatwar.crown.text",
                "Nyxar has fallen, and the Umbrans are free. Your people have found a hero – now they need a crown.\n\nReturn home. Turn your settlement into a city, build a throne hall and forge the royal crown. Then take your seat on the throne.\n\nThe Heart of Shadows that Nyxar left behind is still beating. But it obeys only a crowned head.",
                "Nyxar ist gefallen, und die Umbrer sind frei. Dein Volk hat einen Helden gefunden – nun braucht es eine Krone.\n\nKehr heim. Mach deine Siedlung zur Stadt, baue einen Thronsaal und schmiede die Königskrone. Dann nimm auf dem Thron Platz.\n\nDas Herz der Schatten, das Nyxar zurückließ, schlägt noch immer. Doch es gehorcht nur einem gekrönten Haupt.");
        out.text("chronicle.kingdomsatwar.void.text",
                "The Heart of Shadows calls to a place without stars. Hold it in your hand and use it on solid ground: it tears the world open, and beyond lies the Void.\n\nThe remains of a world that no longer exists are drifting there. On a broken throne waits its last king. He could not save it, and he has found no rest since. The dragon compass shows you the way to him.",
                "Das Herz der Schatten ruft an einen Ort ohne Sterne. Nimm es in die Hand und benutze es auf festem Boden: Es reißt die Welt auf, und dahinter liegt die Leere.\n\nDort treiben die Reste einer Welt, die es nicht mehr gibt. Auf einem zerbrochenen Thron wartet ihr letzter König. Er konnte sie nicht retten und findet seitdem keine Ruhe. Der Drachenkompass zeigt dir den Weg zu ihm.");
        out.text("chronicle.kingdomsatwar.abyss.text",
                "The king has found peace. Behind his throne the world has been torn open, and the shards of his crown became a rift key: both lead to the Abyss.\n\nThat is where his world died. The World-Eater devoured it, and now it gnaws at the roots of yours. It lairs in the maw of worlds. The dragon compass will guide you there as well.",
                "Der König hat Frieden gefunden. Hinter seinem Thron ist die Welt aufgerissen, und aus den Splittern seiner Krone wurde ein Rissschlüssel: Beides führt in den Abgrund.\n\nDort starb seine Welt. Der Weltenfresser hat sie verschlungen, und nun nagt er an den Wurzeln der deinen. Er haust im Schlund der Welten. Auch dorthin weist dir der Drachenkompass den Weg.");
        out.text("chronicle.kingdomsatwar.creator.text",
                "Inside the World-Eater glowed a spark older than all worlds: the Creator's spark. Every world begins with one.\n\nBuild an Altar of the Creator and lay the spark inside. Then Schrolli will come, the Creator himself, to see who has saved his worlds. He gives nothing away: only those who can stand against him may write their own stories.",
                "Im Weltenfresser glomm ein Funke, älter als alle Welten: der Schöpferfunke. Mit einem solchen Funken beginnt jede Welt.\n\nBaue einen Altar des Schöpfers und lege den Funken hinein. Dann kommt Schrolli, der Schöpfer selbst, und will sehen, wer seine Welten gerettet hat. Er schenkt dir nichts: Nur wer vor ihm besteht, darf eigene Geschichten schreiben.");
        out.text("chronicle.kingdomsatwar.end.text",
                "The dragons are free, Nyxar has fallen, the last king is at rest, and the World-Eater will never devour another world. Even the Creator has bowed to you.\n\nThis is where the Chronicle of the Seal ends. Your kingdom, however, is only just beginning. Other realms are eyeing your borders, forgotten rulers sleep in the deep, and in the seas, in the Nether and beyond the stars waits what no one has written down yet.\n\nThe next pages are yours.",
                "Die Drachen sind frei, Nyxar ist gefallen, der letzte König ruht, und der Weltenfresser wird nie wieder eine Welt verschlingen. Selbst der Schöpfer hat sich vor dir verneigt.\n\nHier endet die Chronik des Siegels. Dein Königreich aber steht noch am Anfang. Andere Reiche blicken auf deine Grenzen, in der Tiefe schlafen vergessene Herrscher, und in den Meeren, im Nether und hinter den Sternen wartet, was noch niemand aufgeschrieben hat.\n\nDie nächsten Seiten gehören dir.");
    }
}
