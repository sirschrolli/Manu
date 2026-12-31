package io.github.sirschrolli.kingdomsatwar.entity.combat;

import com.mojang.serialization.Codec;
import io.github.sirschrolli.kingdomsatwar.entity.combat.moves.CreeperMoves;
import io.github.sirschrolli.kingdomsatwar.entity.combat.moves.MeleeMoves;
import io.github.sirschrolli.kingdomsatwar.entity.combat.moves.RangedMoves;
import io.github.sirschrolli.kingdomsatwar.entity.combat.moves.SpecialMoves;
import io.github.sirschrolli.kingdomsatwar.entity.combat.moves.SpiderMoves;
import io.github.sirschrolli.kingdomsatwar.entity.combat.moves.ZombieMoves;
import java.util.Locale;
import java.util.function.Supplier;
import net.minecraft.util.StringRepresentable;

/**
 * Alle besonderen Angriffe der Monster. Die Reihenfolge ist Teil des Netzprotokolls (die Haltung im Spiel kommt über
 * die Nummer) – neue Angriffe nur hinten anhängen.
 */
public enum MoveKind implements StringRepresentable {
    // ---- Nahkampf
    /** Duckt sich, springt das Ziel an und reißt es um. */
    LUNGE("Ansprung", true, true, Pose.CROUCH, MeleeMoves.Lunge::new),
    /** Hebt beide Arme (oder Hufe, Hauer) und schmettert sie auf den Boden: Wucht im Umkreis, bricht Schilde. */
    SLAM("Hammerschlag", true, true, Pose.RAISE, MeleeMoves.Slam::new),
    /** Holt weit aus und dreht sich einmal um sich selbst – trifft alle ringsum. */
    SWEEP("Wirbelhieb", true, true, Pose.COIL, MeleeMoves.Sweep::new),
    /** Scharrt, senkt den Kopf und stürmt geradeaus los; prallt er gegen eine Wand, ist er benommen. */
    CHARGE("Sturmangriff", true, true, Pose.TREMBLE, MeleeMoves.Charge::new),
    /** Packt zu und hält fest (langsam, kein Abbauen), bis man ihn kräftig trifft. */
    GRAB("Umklammern", true, true, Pose.GRAB, MeleeMoves.Grab::new),
    /** Schneller, giftiger Biss. */
    BITE("Giftbiss", true, true, Pose.CROUCH, MeleeMoves.Bite::new),
    /** Umkreist das Ziel und stößt aus der Flanke zu (die Lauernden). */
    CIRCLE("Umkreisen", true, false, Pose.NONE, MeleeMoves.Circle::new),
    /** Deckt sich (von vorn kaum verwundbar) und schlägt zurück, wenn man in die Deckung schlägt (die Zähen). */
    GUARD("Deckung", true, true, Pose.GUARD, MeleeMoves.Guard::new),
    /** Kurzer Stoß mit dem Bogen, der Abstand schafft. */
    BASH("Bogenstoß", true, true, Pose.RAISE, MeleeMoves.Bash::new),
    /** Schleim springt hoch hinauf und landet mit Wucht. */
    BURST("Schmetterlandung", true, true, Pose.CROUCH, MeleeMoves.Burst::new),
    /** Stürzt sich im Flug geradewegs auf das Ziel. */
    DIVE("Sturzflug", true, false, Pose.TREMBLE, MeleeMoves.Dive::new),

    // ---- Fernkampf
    /** Drei Geschosse auf einmal im Fächer. */
    VOLLEY("Salve", true, true, Pose.AIM, RangedMoves.Volley::new),
    /** Zielt lange (eine Linie verrät, wohin) und schießt einen durchschlagenden Schuss. */
    AIMED("Zielschuss", true, true, Pose.AIM, RangedMoves.Aimed::new),
    /** Springt vom Ziel weg nach hinten. */
    BACKSTEP("Rückzugssprung", true, false, Pose.CROUCH, RangedMoves.Backstep::new),
    /** Speit etwas auf das Ziel: Netz, Schleim, Glut. */
    SPIT("Speien", true, true, Pose.REAR, RangedMoves.Spit::new),
    /** Wirft einen Brocken, Knochen oder Schädel im Bogen. */
    THROW("Wurf", true, true, Pose.THROW, RangedMoves.Throw::new),
    /** Drei Tränke rasch hintereinander. */
    BARRAGE("Trankhagel", true, true, Pose.THROW, RangedMoves.Barrage::new),
    /** Huscht zur Seite und kommt aus einer anderen Richtung wieder. */
    SKITTER("Huschen", true, false, Pose.NONE, RangedMoves.Skitter::new),
    /** Verschwindet in Rauch und taucht ein Stück entfernt wieder auf. */
    BLINK("Entrücken", true, false, Pose.NONE, RangedMoves.Blink::new),

    // ---- Besonderes
    /** Kampfschrei: Artgenossen ringsum werden schneller und stärker und stürzen sich auf dasselbe Ziel. */
    ROAR("Kampfschrei", true, true, Pose.REAR, SpecialMoves.Roar::new),
    /** Zischt und bläht sich auf – und weicht dann doch zurück (Kriecher). */
    FEINT("Finte", true, false, Pose.NONE, SpecialMoves.Retired::new),
    /** Springt das Ziel mit brennender Lunte an (Kriecher). */
    FUSE_LEAP("Sprungzünder", true, true, Pose.CROUCH, SpecialMoves.Retired::new),
    /** Ein Stoß Sporen: übel und langsam (Kriecher). */
    SPORES("Sporenstoß", true, true, Pose.REAR, SpecialMoves.Spores::new),
    /** Eine Ranke schnellt hervor und zieht das Ziel heran (Kriecher). */
    VINE("Rankenzug", true, true, Pose.REAR, SpecialMoves.Vine::new),
    /** Ein Fluchkreis unter dem Ziel: Wer nicht hinaustritt, wird langsam und schwach (Hexe). */
    CURSE("Fluchkreis", false, false, Pose.NONE, SpecialMoves.Curse::new),
    /** Leerwandler: Funken verraten den Ort – dann steht er hinter dem Ziel und schlägt zu. */
    AMBUSH("Hinterhalt", true, true, Pose.NONE, SpecialMoves.Ambush::new),
    /** Ein Ring aus Fangzähnen bricht rings um das Ziel aus dem Boden (Beschwörer). */
    FANGS("Fangkreis", false, false, Pose.NONE, SpecialMoves.Fangs::new),
    /** Ein Feuerring breitet sich am Boden aus – darüber springen (Glutgeist). */
    FIRE_RING("Feuerring", false, false, Pose.NONE, SpecialMoves.FireRing::new),
    /** Ein Glutkreis unter dem Ziel, dann schießt eine Flammensäule empor (Glutgeist). */
    PILLAR("Flammensäule", false, false, Pose.NONE, SpecialMoves.Pillar::new),
    /** Ein gellender Schrei: schwach und langsam (Nachtmahr). */
    SCREECH("Schreckensschrei", false, false, Pose.NONE, SpecialMoves.Screech::new),
    /** Eine Rauchwolke hüllt das Ziel ein (Rauchqualle). */
    SMOKE("Rauchschwall", false, false, Pose.NONE, SpecialMoves.Smoke::new),

    // ---- seit 1.0 Beta 8: zwölf neue (und jedes Monster beherrscht nur noch einen besonderen Angriff)
    /** Duckt sich und fegt dicht über dem Boden – wen es erwischt, der strauchelt. */
    TRIP("Fußfeger", true, true, Pose.CROUCH, MeleeMoves.Trip::new),
    /** Holt quer vor der Brust aus – ein Schlag mit dem Handrücken, der das Ziel weit fortschleudert. */
    BACKHAND("Rückhand", true, true, Pose.THROW, MeleeMoves.Backhand::new),
    /** Scharrt und rammt den Kopf vor – das Ziel taumelt benommen. */
    HEADBUTT("Kopfstoß", true, true, Pose.TREMBLE, MeleeMoves.Headbutt::new),
    /** Ein Hieb gegen die Waffenhand: Die Schläge des Ziels sind eine Weile kraftlos, ein Schild ist gebrochen. */
    DISARM("Entwaffnen", true, true, Pose.RAISE, MeleeMoves.Disarm::new),
    /** Packt zu und zehrt – was der Treffer nimmt, heilt das Monster. */
    LEECH("Lebensraub", true, true, Pose.GRAB, MeleeMoves.Leech::new),
    /** Ein Hieb von oben, der Rüstung zerbeult und Schilde bricht. */
    SUNDER("Rüstungsbrecher", true, true, Pose.RAISE, MeleeMoves.Sunder::new),
    /** Stampft auf – ein Riss läuft über den Boden auf das Ziel zu, Felsspitzen brechen hervor. */
    QUAKE("Erdstoß", true, true, Pose.RAISE, SpecialMoves.Quake::new),
    /** Atmet eisige Luft in einem Kegel aus – wer darin steht, erstarrt langsam. */
    FROST_BREATH("Frostatem", true, true, Pose.REAR, SpecialMoves.FrostBreath::new),
    /** Schleudert ein Wurfnetz – wen es trifft, der steckt fest, bis er es zerreißt. */
    NET("Netzwurf", true, true, Pose.THROW, RangedMoves.Net::new),
    /** Holt weit aus und schleudert einen Wurfspeer – schnell, gerade und hart. */
    SPEAR("Speerwurf", true, true, Pose.THROW, RangedMoves.Spear::new),
    /** Fünf Splitter auf einmal in einem weiten Fächer. */
    SHARDS("Splitterfächer", true, true, Pose.THROW, RangedMoves.Shards::new),
    /** Ein knisternder Kreis unter dem Ziel – dann fährt ein Blitz herab. */
    LIGHTNING("Blitzschlag", false, false, Pose.RAISE, SpecialMoves.Lightning::new),

    // ---- seit 2.0: nur für Zombies (ihre Haltung kommt aus ihren eigenen Bewegungen, siehe ZombieClip)
    /** Lässt sich mit dem ganzen Körper auf das Ziel fallen und wirft es um. */
    TOPPLE("Umwerfen", true, true, Pose.NONE, ZombieMoves.Topple::new),
    /** Würgt und speit Galle, die als ätzende Pfütze liegen bleibt. */
    BILE("Galle spucken", true, true, Pose.NONE, ZombieMoves.Bile::new),
    /** Reißt sich den linken Arm aus und wirft ihn – nur einmal. */
    ARM_THROW("Armwurf", true, true, Pose.NONE, ZombieMoves.ArmThrow::new),
    /** Rammt die Arme in die Erde: Unter dem Ziel greifen Hände nach den Füßen und halten fest. */
    GRAVE_HANDS("Hände aus dem Boden", true, true, Pose.NONE, ZombieMoves.HandsFromBelow::new),
    /** Stöhnt so laut, dass alle Zombies der Umgebung herbeieilen. */
    HORDE("Die Horde rufen", true, true, Pose.NONE, ZombieMoves.Horde::new),

    // ---- seit 2.0: die Kriecher, je Art eine (ihre Haltung kommt aus ihren eigenen Bewegungen, siehe CreeperAct)
    /** Rammt die Vorderwurzeln in den Boden; unter dem Ziel brechen sie heraus und halten es fest. */
    ROOTS("Wurzelgriff", true, true, Pose.NONE, CreeperMoves.Roots::new),
    /** Ein Fächer aus Stacheln. */
    SPINES("Stachelsalve", true, true, Pose.NONE, CreeperMoves.Spines::new),
    /** Scharrt, senkt die Hörner und stürmt los. */
    AVALANCHE("Lawinensturm", true, true, Pose.NONE, CreeperMoves.Avalanche::new),
    /** Zwei Wolken, in denen man nichts mehr sieht. */
    SPORE_CLOUD("Sporenwolke", true, true, Pose.NONE, CreeperMoves.Spores::new),
    /** Schleudert eine Kapsel, die aufspringt, glüht und explodiert. */
    SEEDS("Samenwurf", true, true, Pose.NONE, CreeperMoves.Seeds::new),
    /** Bläst Faulgas aus, das sich entzündet. */
    SWAMP_GAS("Faulgas", true, true, Pose.NONE, CreeperMoves.Gas::new),
    /** Zieht das Ziel am Tangseil heran. */
    KELP_ROPE("Tangseil", true, true, Pose.NONE, CreeperMoves.Rope::new),
    /** Rollt sich zu einem Felsblock zusammen und walzt alles nieder. */
    BOULDER("Steinrolle", true, true, Pose.NONE, CreeperMoves.Roll::new),
    /** Eine Reihe Kristallspeere schießt aus dem Boden. */
    CRYSTALS("Kristallspeere", true, true, Pose.NONE, CreeperMoves.Spears::new),
    /** Rennt mitten durch das Ziel; hinter ihm brennt der Boden. */
    EMBERS("Glutlauf", true, true, Pose.NONE, CreeperMoves.Embers::new),
    /** Zieht alles ringsum zu sich heran, dann schlagen die Schalen zu. */
    VOID_PULL("Sog der Leere", true, true, Pose.NONE, CreeperMoves.Pull::new),

    // ---- seit 2.0: die Spinnen, je Art eine (ihre Haltung kommt aus ihren eigenen Bewegungen, siehe SpiderAct)
    /** Schüttelt ihre Brut ab; die Jungen fallen über den Gegner her. */
    BROOD("Brut", true, true, Pose.NONE, SpiderMoves.Brood::new),
    /** Gräbt sich ein und bricht unter dem Ziel hervor. */
    TRAPDOOR("Falltür", true, false, Pose.NONE, SpiderMoves.Trapdoor::new),
    /** Links, rechts, auf ihn. */
    TRIPLE_LEAP("Dreisprung", true, false, Pose.NONE, SpiderMoves.TripleLeap::new),
    /** Ein Ball aus kalter Seide. */
    FROST_WEB("Frostnetz", true, true, Pose.NONE, SpiderMoves.FrostWeb::new),
    /** Schießt vor, packt zu, schleppt fort. */
    SNATCH("Zupacken", true, false, Pose.NONE, SpiderMoves.Snatch::new),
    /** Wirft ein Netz über das Ziel. */
    CAST_NET("Fangnetz", true, true, Pose.NONE, SpiderMoves.CastNet::new),
    /** Hält fest und pumpt Gift. */
    GRAPPLE("Würgegriff", true, true, Pose.NONE, SpiderMoves.Grapple::new),
    /** Fünf Stiche mit den Stelzen. */
    STILTS("Stelzenstiche", true, true, Pose.NONE, SpiderMoves.Stilts::new),
    /** Spinnt das Ziel ein. */
    COCOON("Einspinnen", true, true, Pose.NONE, SpiderMoves.Cocoon::new),
    /** Zwei Hiebe mit den langen Fühlern. */
    WHIP("Peitschenhiebe", true, true, Pose.NONE, SpiderMoves.Whip::new),
    /** Spritzt Gift. */
    VENOM_SPRAY("Giftspritzer", true, true, Pose.NONE, SpiderMoves.VenomSpray::new);

    public static final Codec<MoveKind> CODEC = StringRepresentable.fromEnum(MoveKind::values);

    /** Die Haltung, die man im Spiel sieht (Körper; bei Menschengestalten auch die Arme). */
    public enum Pose {
        NONE, CROUCH, RAISE, COIL, TREMBLE, GRAB, GUARD, AIM, REAR, THROW
    }

    private final String title;
    private final boolean control;
    private final boolean root;
    private final Pose pose;
    private final Supplier<Move> factory;
    private Move impl;

    MoveKind(String title, boolean control, boolean root, Pose pose, Supplier<Move> factory) {
        this.title = title;
        this.control = control;
        this.root = root;
        this.pose = pose;
        this.factory = factory;
    }

    @Override
    public String getSerializedName() {
        return this.name().toLowerCase(Locale.ROOT);
    }

    /** Deutscher Name (für Vorführungen und Tests). */
    public String title() {
        return this.title;
    }

    /** Übernimmt der Angriff Bewegung und Blick (alles andere wartet), oder läuft er neben dem Gewohnten her? */
    public boolean control() {
        return this.control;
    }

    /** Bleibt das Monster dabei stehen (läuft es nicht von selbst weiter)? */
    public boolean root() {
        return this.root;
    }

    public Pose pose() {
        return this.pose;
    }

    public Move impl() {
        if (this.impl == null) {
            this.impl = this.factory.get();
        }
        return this.impl;
    }

    public static MoveKind byId(int id) {
        MoveKind[] all = values();
        return id >= 0 && id < all.length ? all[id] : null;
    }
}
