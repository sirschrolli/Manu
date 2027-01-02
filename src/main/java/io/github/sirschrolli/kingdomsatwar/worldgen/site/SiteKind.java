package io.github.sirschrolli.kingdomsatwar.worldgen.site;

import com.mojang.serialization.Codec;
import java.util.Locale;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.levelgen.GenerationStep;

/**
 * Die eigenen Bauwerke der Oberwelt (und der Unterwelt), die an die Stelle der Vanilla-Bauwerke treten: jedes ein ganz eigenes Gegenstück
 * (andere Gestalt, anderes Thema), das dieselbe Rolle in der Welt spielt. Was man unbedingt braucht – das Portal ins
 * Ende, das Herz des Meeres –, findet man dort weiterhin.
 */
public enum SiteKind implements StringRepresentable {
    /** Sternensturz: ein Meteoritenkrater, in dessen Kern das Portal ins Ende liegt (an Stelle der Festung). */
    FALLEN_STAR(GenerationStep.Decoration.STRONGHOLDS),
    /** Wasserstollen der Alten: gewölbte Kanäle und Säulenzisternen unter der Erde (an Stelle der Mine). */
    AQUEDUCT(GenerationStep.Decoration.UNDERGROUND_STRUCTURES),
    /** Gezeitenschrein: ein kleiner Schrein am Strand, unter dem Altar das Herz des Meeres (an Stelle des Schatzes). */
    TIDE_SHRINE(GenerationStep.Decoration.SURFACE_STRUCTURES),
    /** Gebeine eines Seedrachen am Meeresgrund oder Strand, im Brustkorb die verschluckte Fracht (an Stelle des Wracks). */
    SEA_DRAGON(GenerationStep.Decoration.SURFACE_STRUCTURES),
    /** Karawanserei: Ruine einer Herberge in der Wüste mit Schatzkeller unter dem Brunnen (an Stelle des Wüstentempels). */
    CARAVANSERAI(GenerationStep.Decoration.SURFACE_STRUCTURES),
    /** Schlangentempel: ein steinerner Schlangenkopf im Dschungel, Falle im Schlund, Halle darunter (an Stelle des Dschungeltempels). */
    SERPENT_TEMPLE(GenerationStep.Decoration.TOP_LAYER_MODIFICATION),
    /** Hexenbaum: ein hohler, abgestorbener Riesenbaum im Sumpf, darin eine Hexe (an Stelle der Sumpfhütte). */
    WITCH_TREE(GenerationStep.Decoration.SURFACE_STRUCTURES),
    /** Frostgrotte: die Schneehöhle eines Einsiedlers mit verstecktem Keller (an Stelle des Iglus). */
    FROST_GROTTO(GenerationStep.Decoration.SURFACE_STRUCTURES),
    /** Räuberlager: eine Palisade der Wegelagerer mit Wachgerüst und einem Gefangenen (an Stelle des Plünderer-Außenpostens). */
    BANDIT_CAMP(GenerationStep.Decoration.TOP_LAYER_MODIFICATION),
    /** Köhlerei: ein rauchender Meiler auf einer Lichtung, Unterstand und Versteck (an Stelle des verlassenen Lagers). */
    CHARCOAL_CAMP(GenerationStep.Decoration.TOP_LAYER_MODIFICATION),
    /** Glutpforte: ein zerbrochenes Tor aus Obsidian zwischen Basaltsäulen, ringsum Glut (an Stelle der Portalruine). */
    EMBER_GATE(GenerationStep.Decoration.SURFACE_STRUCTURES),
    /** Muschelfeld: Riesenmuscheln mit Perlen, Truhen und Scherben im Sand (an Stelle der Ozeanruinen). */
    CLAM_FIELD(GenerationStep.Decoration.SURFACE_STRUCTURES),
    /** Korallenpalast: Halle unter einer Glaskuppel, Korallentürme, Thron aus Gold, Schwammgrotte (an Stelle des Ozeanmonuments). */
    CORAL_PALACE(GenerationStep.Decoration.SURFACE_STRUCTURES),
    /** Verschüttetes Kloster: unter der Erde, nur der Glockenturm schaut heraus; Funde im Kies (an Stelle der Pfadruinen). */
    BURIED_ABBEY(GenerationStep.Decoration.UNDERGROUND_STRUCTURES),
    /** Stille Kathedrale: tief im Reich des Sculk, mit Orgel, Fensterrose und Kreischern (an Stelle der antiken Stadt). */
    SILENT_CATHEDRAL(GenerationStep.Decoration.UNDERGROUND_STRUCTURES),
    /** Arena der Prüfungen: ein Kolosseum in einer Höhle, Prüfungsspawner in Käfigen, Tresore auf der Tribüne (an Stelle der Prüfungskammern). */
    TRIAL_ARENA(GenerationStep.Decoration.UNDERGROUND_STRUCTURES),
    /** Raubritterburg: Burg auf einem Hügel im dunklen Wald, mit Bergfried, Verlies und Palas (an Stelle des Waldanwesens). */
    ROBBER_CASTLE(GenerationStep.Decoration.SURFACE_STRUCTURES),
    /**
     * Aschenesse: ein achteckiger Turm im Lavameer der Unterwelt mit Lavakern, Glutkäfigen, Warzengarten, Gebeinkammer und
     * Thronsaal, Brücken nach allen Seiten (an Stelle der Netherfestung). Ganz zuletzt gebaut, damit kein Bewuchs der
     * Unterwelt in ihr wächst.
     */
    ASH_FORGE(GenerationStep.Decoration.TOP_LAYER_MODIFICATION),
    /**
     * Hortfeste: die Stufenburg der Borstlinge aus Schwarzstein und Gold in einer Höhlenkuppel der Unterwelt, mit
     * Tauschhalle, Ställen, Schlafsaal, Hortkammer und dem goldenen Keiler auf der Spitze (an Stelle der Bastion).
     * Ebenfalls ganz zuletzt gebaut.
     */
    HORTFESTE(GenerationStep.Decoration.TOP_LAYER_MODIFICATION),
    /**
     * Riesengebeine: die Knochen gewaltiger Wesen im Seelensandtal – Brustkorb, gehörnter Schädel, Riesenschlange oder
     * Knochenhand, manchmal mit einem vertrockneten Ghast (an Stelle der Netherfossilien).
     */
    GIANT_BONES(GenerationStep.Decoration.UNDERGROUND_DECORATION),
    /**
     * Verlorene Pforte: das zerbrochene Ankunftstor der Feuerdiener in der Unterwelt auf einem Stufenpodest, mit
     * Pylonen, Ketten und ihrem letzten Lager (an Stelle der Portalruine des Nethers). Ganz zuletzt gebaut.
     */
    LOST_GATE(GenerationStep.Decoration.TOP_LAYER_MODIFICATION),
    /**
     * Sternwarte: der achteckige Turm eines vergessenen Ordens auf einer schwebenden Plattform im End, mit Sternenhof,
     * Bibliothek, Armillarsphäre, Reliquienkammer (meist mit Elytren), Kupferkuppel mit Fernrohr und zwei Seitentürmen;
     * Schreinlinge halten Wache (an Stelle der Endstadt und des Endschiffs). Ganz zuletzt gebaut.
     */
    STARWATCH(GenerationStep.Decoration.TOP_LAYER_MODIFICATION),
    /**
     * Fehlerzone: ein kaputtgegangenes Stück Oberwelt – eine Arena aus den falschen Biomen, schwebende Chunkfetzen,
     * ausgestanzte Schächte, gestreckte Blöcke und lose Pixel; in der Mitte der Fehlerkern, aus dem Anni der Troll geladen
     * wird (ein eigenes Bauwerk, an keiner Vanilla-Stelle). Zuletzt gebaut, damit auch die Bäume ringsum „kaputtgehen“.
     */
    ERROR_ZONE(GenerationStep.Decoration.TOP_LAYER_MODIFICATION),
    /**
     * Versunkener Tempel (seit 0.89): das runde Heiligtum des Meervolks auf dem Grund der tiefen Ozeane, mit Säulen, halb
     * eingestürzter Kuppel und dem Gezeitentor ins Urmeer in der Mitte (ein eigenes Bauwerk, an keiner Vanilla-Stelle).
     */
    SUNKEN_TEMPLE(GenerationStep.Decoration.SURFACE_STRUCTURES),
    /**
     * Flammenheiligtum (seit 1.2): eine runde Plattform aus Schwarzstein auf Basaltstelzen im Lavameer der Unterwelt, mit
     * Mosaikboden, Feuerschalen und dem Flammenaltar, vor dem Ignara, die Flammenpriesterin, betet; Stege führen zum Fels
     * (ein eigenes Bauwerk, an keiner Vanilla-Stelle). Ganz zuletzt gebaut.
     */
    FLAME_SANCTUARY(GenerationStep.Decoration.TOP_LAYER_MODIFICATION),
    /**
     * Phasenheiligtum (seit 1.5): eine runde Plattform aus Endsteinziegeln, die über einer der äußeren Inseln des Ends schwebt,
     * mit Mosaikboden, Phasitkristallen auf Purpursäulen und dem Leerenthron, vor dem Phasmor, der Leerwandlerkönig, kniet;
     * schwebende Stufen führen hinab (ein eigenes Bauwerk, an keiner Vanilla-Stelle). Ganz zuletzt gebaut.
     */
    PHASE_SANCTUARY(GenerationStep.Decoration.TOP_LAYER_MODIFICATION),
    /**
     * Gruft der Vergessenen (seit 1.15): unter einem verwitterten Mausoleum führt eine Wendeltreppe hinab zu Beinhäusern und
     * einer gewölbten Gruft, in der Morvan, der Gruftkönig, auf seinem Thron schläft (ein eigenes Bauwerk). Zuletzt gebaut,
     * damit weder Erzadern noch Quellen in ihre Mauern geraten.
     */
    CRYPT(GenerationStep.Decoration.TOP_LAYER_MODIFICATION),
    /** Brutgrotte (seit 1.15): eine ausgesponnene Höhle voller Eiersäcke und Netze, das Nest der Brutmutter. Zuletzt gebaut. */
    BROOD_GROTTO(GenerationStep.Decoration.TOP_LAYER_MODIFICATION),
    /** Zwergenhalle (seit 1.15): eine Pfeilerhalle mit Esse, Tafeln, Stollen und Schatzkammer, bewacht vom Runenwächter. Zuletzt gebaut. */
    DWARF_HALL(GenerationStep.Decoration.TOP_LAYER_MODIFICATION),
    /** Trollhöhle (seit 1.15): eine bemooste Höhle mit Feuerstelle und Hort, in der Grumbold, der Trollvater, schläft. Zuletzt gebaut. */
    TROLL_DEN(GenerationStep.Decoration.TOP_LAYER_MODIFICATION),
    /**
     * Labyrinth (seit 3.1.1): ein Irrgarten aus Stein und Hecke auf freiem Land; in der Arena in seiner Mitte schläft Asterion, der
     * Minotaurus. Zuletzt gebaut (nach den Bäumen, die sonst in den Gängen wüchsen).
     */
    LABYRINTH(GenerationStep.Decoration.TOP_LAYER_MODIFICATION),
    /**
     * Tiefer Kerker (seit 3.1.2): unter einem verfallenen Hungerturm ein Kerker über vier Ebenen, jede tiefer und gefährlicher –
     * zuunterst bewachen zwei Höhlentrolle die Schatzkammer. Zuletzt gebaut (nach Erzen und Höhlen, die er absperrt).
     */
    DEEP_DUNGEON(GenerationStep.Decoration.TOP_LAYER_MODIFICATION),
    /**
     * Piratenschiff (seit 3.1.3): eine Brigg mit schwarzen Segeln, vor Anker auf offenem Meer – Kanonen an Deck, die Kajüte des
     * Kapitäns im Heck, unten der Laderaum; an Bord die Mannschaft. Zuletzt gebaut.
     */
    PIRATE_SHIP(GenerationStep.Decoration.TOP_LAYER_MODIFICATION),
    /**
     * Piratenbucht (seit 3.1.3): ein Schlupfwinkel an der Küste – ein Steg mit einer Schaluppe, Hütten auf Pfählen, eine Schenke,
     * ein Ausguck mit Kanone; dort hausen Piraten. Zuletzt gebaut.
     */
    PIRATE_BAY(GenerationStep.Decoration.TOP_LAYER_MODIFICATION),
    /**
     * Schatzinsel (seit 3.1.3): eine kleine Sandinsel mit Palmen und einem Wrack am Strand; unter dem Steinmal ist der Schatz
     * vergraben – die Schatzkarten der Piraten führen hierher. Zuletzt gebaut.
     */
    TREASURE_ISLE(GenerationStep.Decoration.TOP_LAYER_MODIFICATION),

    // =====================================================================================
    // Die Bauwerke von 2.0: sechs neue in jeder Dimension (siehe Wonders) – alle ganz zuletzt gebaut
    // =====================================================================================

    /** Sennhütte: eine Almhütte aus Stein und Holz mit Käsekeller, Weide und Brunnentrog. */
    SENN_HUT(World.OVERWORLD),
    /** Schmugglerhöhle: eine Meereshöhle in der Steilküste mit Steg, Boot, Lager und einem geheimen Gang hinauf. */
    SMUGGLER_COVE(World.OVERWORLD),
    /** Imkerei: Bienenstöcke und Strohkörbe auf einer Blumenwiese, das Haus des Imkers mit Honigküche und Metfässern. */
    APIARY(World.OVERWORLD),
    /** Hünengrab: ein Grabhügel mit Steinkreis, darin die Grabkammer eines alten Fürsten. */
    BARROW(World.OVERWORLD),
    /** Alchemistenturm: ein schiefer, halb verfallener Turm mit Labor, Brauständen und Bibliothek. */
    ALCHEMIST_TOWER(World.OVERWORLD),
    /** Jagdhütte: ein Blockhaus im Wald mit Trophäen, Räucherkammer, Fellen und Hochsitz. */
    HUNTING_LODGE(World.OVERWORLD),
    /** Glutkerker: Ringmauer, Wachturm und darunter der Zellengang mit der Halle des Kerkermeisters. */
    EMBER_DUNGEON(World.NETHER),
    /** Schreiterhof: ein Hof auf einer Basaltinsel im Lavameer, Koppeln für Lavastelzer, Glutschotenbeete. */
    STRIDER_RANCH(World.NETHER),
    /** Warzenbrauerei: ein Brauhaus aus Netherziegeln mit Kesseln und Braustand, ringsum Warzenfelder. */
    WART_BREWERY(World.NETHER),
    /** Seelenkapelle: eine Kapelle aus Schwarzstein im Seelensandtal mit Glockenturm, Seelenfeuer und Gruft. */
    SOUL_CHAPEL(World.NETHER),
    /** Borstling-Goldmine: ein Tagebau mit Goldadern, Gerüst, Kran, Lore und Schmelzhütte. */
    GOLD_MINE(World.NETHER),
    /** Zerbrochene Brücke: eine gewaltige Bogenbrücke über dem Lavameer, in der Mitte eingestürzt, mit Zollturm. */
    BROKEN_BRIDGE(World.NETHER),
    /** Luftschiffwrack: ein abgestürztes Luftschiff, schief im Krater, mit Kajüte, Masten und der schlaffen Hülle. */
    AIRSHIP_WRECK(World.END),
    /** Chorusgarten: ein ummauerter Garten mit Chorusbeeten, Schwebebeeren, Pavillon und der Hütte des Gärtners. */
    CHORUS_GARDEN(World.END),
    /** Purpurwarte: ein schlanker Purpurturm mit Wendeltreppe und Signalfeuer auf der Plattform. */
    PURPUR_WATCHTOWER(World.END),
    /** Leerenangler: eine Fischerhütte am Inselrand mit einem Steg weit hinaus über die Leere. */
    VOID_ANGLER(World.END),
    /** Endsteinbruch: eine gestufte Grube mit Phasitadern, Kran, Lore und der Hütte der Steinmetze. */
    END_QUARRY(World.END),
    /** Drachengrab: das Gerippe eines riesigen Drachen aus Knochen, umgeben von Obsidiansplittern und einem Altar. */
    DRAGON_GRAVE(World.END),
    /** Inselkloster: ein Kloster der Umbrer um einen Kreuzgang auf einer Felsinsel im Abgrundmeer, mit Kirche und Glockenturm. */
    ISLAND_MONASTERY(World.SHADOW),
    /** Nachtkarawane: ein Lager reisender Händler – Planwagen um ein Seelenfeuer, Zelte, ein Pferch mit Mondhirschen. */
    NIGHT_CARAVAN(World.SHADOW),
    /** Mondbrunnen: ein Stufenbrunnen, neun Stufen hinab zum Wasser, mit Pavillons und dem Mondtor. */
    MOON_WELL(World.SHADOW),
    /** Kräuterhütte: ein Stelzenhaus im Seelenmoor mit Kesseln, Kräutergarten und Tümpel. */
    HERB_HUT(World.SHADOW),
    /** Schattenbibliothek: ein achteckiger Kuppelbau voller Bücher, mit Galerie und Zaubertisch. */
    SHADOW_LIBRARY(World.SHADOW),
    /** Schwebende Einsiedelei: ein eigener Fels zwischen den schwebenden Inseln mit Klause und Fernrohr. */
    SKY_HERMITAGE(World.SHADOW),
    /** Leuchtfeuer: ein Leuchtturm am Rand eines Bruchstücks, mit Laternenstube, Wärterhaus und Plattform über der Leere. */
    VOID_BEACON(World.VOID),
    /** Weltenarchiv: ein Tempel aus Astralmarmor mit Weltkugel und Vitrinen voller Proben fremder Welten. */
    WORLD_ARCHIVE(World.VOID),
    /** Sternenfloß: ein Floß mit Segel und Kajüte, das durch die Leere treibt. */
    STAR_RAFT(World.VOID),
    /** Himmelstreppe: schwebende Stufen in weitem Bogen hinauf zu einem Pavillon über dem Abgrund. */
    SKY_STAIRS(World.VOID),
    /** Sternbrunnen: ein Platz mit Säulenkranz und einem Brunnen in drei Schalen – ein Wunschbrunnen. */
    STAR_FOUNTAIN(World.VOID),
    /** Gestrandetes Lager: das Lager gestrandeter Abenteurer auf einem Weltenrest, mit zerbrochenem Portal und SOS. */
    STRANDED_CAMP(World.VOID),
    /** Verkehrtes Haus: ein Haus, das kopfüber unter einem treibenden Erdbrocken hängt. */
    INVERTED_HOUSE(World.ABYSS),
    /** Kettenfeste: eine Burg auf einem Felsen, der an vier Ketten von Ankerfelsen hängt; oben thront der Kettenfürst. */
    CHAIN_KEEP(World.ABYSS),
    /** Pilgerrast: eine Herberge für die, die den Abgrund durchqueren, mit Brunnen, Schrein und Wegweiser. */
    PILGRIM_REST(World.ABYSS),
    /** Glockenstuhl: ein hohes Gerüst mit drei Glocken übereinander und der Hütte des Glöckners. */
    BELL_TOWER(World.ABYSS),
    /** Zerrissene Brücke: eine Steinbrücke zwischen zwei Torhäusern, deren Abschnitte auseinandertreiben. */
    TORN_BRIDGE(World.ABYSS),
    /** Schwebegarten: Gärten auf treibenden Inseln, ein Teich, ein Kirschbaum, ein Hubkristall hinauf zur kleinen Insel. */
    FLOATING_GARDEN(World.ABYSS),
    /** Galeone: ein gesunkenes, auf die Seite gekipptes Kriegsschiff mit Kanonen, Kajüte und Laderaum; dort spukt der Geisterkapitän. */
    GALLEON(World.URMEER),
    /** Fischerinsel: eine Sandinsel mit Palmen, der Pfahlhütte eines Fischers, einem Steg und seinem Meertraubenfeld unter Wasser. */
    FISHER_ISLE(World.URMEER),
    /** Taucherglocke: eine Kupferglocke über dem Grund, unten offen, mit Luftblase und Station; eine Kette führt zum Floß oben. */
    DIVING_BELL(World.URMEER),
    /** Forscherkuppel: eine trockene Glaskuppel auf dem Grund mit Becken, Bücherei, Labor und einem Versuchsfeld davor. */
    RESEARCH_DOME(World.URMEER),
    /** Gezeitensäulen: ein Kreis mächtiger Säulen auf einem Riff, die aus dem Wasser ragen, mit dem Altar des Meervolks. */
    TIDE_PILLARS(World.URMEER),
    /** Treibgutfloß: das Floß eines Schiffbrüchigen mit Segel, Zelt und Feuerstelle; ringsum Treibgut und Haie. */
    DRIFT_RAFT(World.URMEER),
    /** Pilzteestube: ein riesiger Pilz im Pilzhain, in dessen Stiel Pilzlinge eine Teestube mit Terrasse führen. */
    MUSHROOM_TEA_HOUSE(World.FAE),
    /** Seepavillon: ein offener Pavillon aus Mondstein mit einem Dach aus Glimmerlaub auf einer Insel im Mondsee. */
    LAKE_PAVILION(World.FAE),
    /** Lebkuchenhaus: das Haus der Hexe aus Lebkuchen, Zuckerguss und Zuckerstangen mitten im Glimmerwald. */
    GINGERBREAD_HOUSE(World.FAE),
    /** Feenmarkt: eine Marktgasse mit Brunnen, fünf Ständen unter gestreiften Markisen und einer kleinen Bühne. */
    FAE_MARKET(World.FAE),
    /** Kürbiskutsche: eine Kutsche aus einem Riesenkürbis am Feldweg, nach Mitternacht liegengeblieben. */
    PUMPKIN_CARRIAGE(World.FAE),
    /** Dornenschloss: ein verwunschenes Schloss in der Dornenwildnis; im Thronsaal sitzt die Dornenkönigin. */
    THORN_CASTLE(World.FAE),
    /** Kristallgrotte (seit 2.0): eine Höhle tief im Fels wie eine Geode, mit See, Tropfsteinen und dem Lager verschollener Forscher. */
    CRYSTAL_GROTTO(World.OVERWORLD),
    /** Vergessenes Gewölbe (seit 2.0): das verschüttete Verlies einer verschwundenen Burg – Zellen, ein Sarg, die Schatzkammer. */
    FORGOTTEN_VAULT(World.OVERWORLD),
    /**
     * Der alte Spiegel (seit 3.2.2): sehr selten auf einer kleinen Lichtung die Reste eines Pavillons – zerbrochene Säulen, Efeu,
     * Kerzen – und mitten darin ein Spiegel in goldenem Rahmen. Wer hineinblickt, tritt in sein Spiegelreich. Zuletzt gebaut.
     */
    MIRROR(GenerationStep.Decoration.TOP_LAYER_MODIFICATION),
    /**
     * Der Eingang eines Dungeons (seit 3.2.5): ein steinernes Tor, halb in einen Hügel gebaut, darin der Schlund – je nach Gegend
     * Gruftportal, Glutportal, Frosttor oder Flutentor. Zuletzt gebaut.
     */
    DUNGEON(GenerationStep.Decoration.TOP_LAYER_MODIFICATION),
    /**
     * Der Fallentempel (seit 3.3.0): eine Stufenpyramide aus Sandstein in der Wüste, halb im Sand, mit Torbau, Sphingen und Obelisken.
     * Darunter Pfeilgang, Grubengang, Pendelhalle, die Rätseltür und die Schatzkammer mit dem goldenen Idol – wer es nimmt, den jagt
     * ein rollender Felsen durch den Fluchtgang hinaus. Zuletzt gebaut.
     */
    TRAP_TEMPLE(GenerationStep.Decoration.TOP_LAYER_MODIFICATION),
    /**
     * Die Dünenruine (seit 3.3.8): Reste der alten Königreiche in der Wüste – eine Säulenhalle, ein Gehöft mit Palme, ein Obelisk vor
     * einem Pylontor oder eine Zisterne. Mal liegt sie frei, mal deckt sie eine Düne aus Flugsand zu, aus der nur die höchsten Steine
     * ragen; nach jedem Sandsturm liegen andere frei ({@link DuneRuin}). Zuletzt gebaut.
     */
    DUNE_RUIN(GenerationStep.Decoration.TOP_LAYER_MODIFICATION),
    /**
     * Die Ausgrabung (seit 3.3.9): ein Grabungsschnitt in den Resten der alten Königreiche – Erdschichten in den Wänden, ein
     * Mosaikboden, eine Grundmauer, ein Grab, Verdächtiges für den Pinsel –, dazu das Zelt der Grabung, der Abraum mit dem Sieb und der
     * Feldtisch des Archäologen ({@link DigSite}). Zuletzt gebaut.
     */
    DIG_SITE(GenerationStep.Decoration.TOP_LAYER_MODIFICATION),
    /**
     * Das Basislager der verschollenen Expedition (seit 3.3.10): zwei Zelte, die Feuerstelle, die Flagge, Aldrics Tagebuch und das
     * erste Kartenblatt – der Anfang einer Spur aus vier Lagern ({@link ExpeditionCamp}; die drei weiteren entstehen erst, wenn jemand
     * ihr Kartenblatt entziffert hat). Zuletzt gebaut.
     */
    EXPEDITION(GenerationStep.Decoration.TOP_LAYER_MODIFICATION),
    /**
     * Das Geisterdorf (seit 3.3.11): Nebelgrund, verlassen und verfallen – Brunnen, vier Ruinen, die Kapelle, der Glockenstuhl und der
     * Friedhof; nachts erzählen seine fünf Geister ihre Geschichte ({@link GhostVillage}). Zuletzt gebaut.
     */
    GHOST_VILLAGE(GenerationStep.Decoration.TOP_LAYER_MODIFICATION),
    /**
     * Der Basiliskenbrunnen (seit 3.4.0): ein alter Brunnen in einem verfallenen Hof im verdorrten Land, darunter die Zisterne mit den
     * Steinbildern, dem Nest und dem Hort – und dem Basilisken ({@link BasiliskWell}). Zuletzt gebaut.
     */
    BASILISK_WELL(GenerationStep.Decoration.TOP_LAYER_MODIFICATION),
    /**
     * Der Totenacker (seit 3.5.0): ein vergessener Friedhof mit Mauer, Tor, Gräberreihen und der Gruft; vor ihr steht Malachor, der
     * Nekromant, im Ritualkreis und schläft – geweckt, ruft er die Toten aus allen Gräbern ({@link Graveyard}). Zuletzt gebaut.
     */
    GRAVEYARD(GenerationStep.Decoration.TOP_LAYER_MODIFICATION),
    /**
     * Die Zyklopeninsel (seit 3.5.1): eine einsame Felseninsel im offenen Meer mit Strand, Wiese und Olivenbäumen; im Felshügel die
     * Höhle des Zyklopen mit Feuerstelle, Schafpferch und Strohlager – dort sitzt Polyphem am Feuer und schläft ({@link CyclopsIsle}).
     * Zuletzt gebaut.
     */
    CYCLOPS_ISLE(GenerationStep.Decoration.TOP_LAYER_MODIFICATION),
    /**
     * Das Wahrsagerzelt (seit 3.6.1): ein rundes Zelt in Violett und Gold auf Wiesen und am Waldrand; drinnen legt die Wahrsagerin
     * hinter ihrer Kristallkugel die Karten ({@link FortuneTent}). Zuletzt gebaut.
     */
    FORTUNE_TENT(GenerationStep.Decoration.TOP_LAYER_MODIFICATION),
    /**
     * Der Vulkan (seit 3.7.1): ein Kegelberg aus Vulkangestein mit Lavasee im Krater, Lavaströmen und verkohlten Bäumen am Fuß; ab und zu
     * bricht er aus ({@link Volcano}). Zuletzt gebaut.
     */
    VOLCANO(GenerationStep.Decoration.TOP_LAYER_MODIFICATION),
    /**
     * Der Drachenfels (seit 2.0): Felskrallen um ein Nest voller Gold, auf dem ein wilder Drache schläft – jede Art haust in ihrer
     * Landschaft ({@link DragonCrag}). Zuletzt gebaut.
     */
    DRAGON_CRAG(GenerationStep.Decoration.TOP_LAYER_MODIFICATION);

    public static final Codec<SiteKind> CODEC = StringRepresentable.fromEnum(SiteKind::values);

    /** Die Dimension eines Bauwerks. */
    public enum World {
        OVERWORLD, NETHER, END, SHADOW, VOID, ABYSS, URMEER, FAE
    }

    private final GenerationStep.Decoration step;
    private final @org.jspecify.annotations.Nullable World wonder;

    SiteKind(GenerationStep.Decoration step) {
        this.step = step;
        this.wonder = null;
    }

    /** Ein Bauwerk von 2.0 in seiner Dimension: ganz zuletzt gebaut (nach Bäumen, Erzen und Quellen). */
    SiteKind(World world) {
        this.step = GenerationStep.Decoration.TOP_LAYER_MODIFICATION;
        this.wonder = world;
    }

    public String id() {
        return this.name().toLowerCase(Locale.ROOT);
    }

    public GenerationStep.Decoration step() {
        return this.step;
    }

    /** Eines der Bauwerke von 2.0 (mit gemeinsamer Verteilung je Dimension, siehe {@link Wonders})? */
    public boolean wonder() {
        return this.wonder != null;
    }

    /** In welcher Dimension das Bauwerk steht. */
    public World world() {
        if (this.wonder != null) {
            return this.wonder;
        }
        return switch (this) {
            case ASH_FORGE, HORTFESTE, GIANT_BONES, LOST_GATE, FLAME_SANCTUARY -> World.NETHER;
            case STARWATCH, PHASE_SANCTUARY -> World.END;
            default -> World.OVERWORLD;
        };
    }

    @Override
    public String getSerializedName() {
        return this.id();
    }
}
