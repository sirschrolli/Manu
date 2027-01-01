package io.github.sirschrolli.kingdomsatwar.entity.creator;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.block.creator.CreatorAltarBlockEntity;
import io.github.sirschrolli.kingdomsatwar.creator.Godslayer;
import io.github.sirschrolli.kingdomsatwar.entity.mind.Lessons;
import io.github.sirschrolli.kingdomsatwar.magic.fx.SpellFxEntity;
import io.github.sirschrolli.kingdomsatwar.registry.ModDamageTypes;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * <b>Schrolli der Schöpfer</b> – der stärkste Gegner der Mod: der Schöpfer aller Welten, ein schwebender Seraph aus Licht
 * und Gold mit sechs Schwingen, Heiligenschein, Lichtkrone, Zepter und Weltkugel. Er wird am Altar des Schöpfers gerufen
 * und zieht seine Herausforderer in seinen eigenen Hof, die Schöpfung.
 *
 * <p>Er kämpft in drei Gestalten (seit 0.78), jede mit einer eigenen, vollen Leiste (je 3.200 Lebenspunkte, mehr als
 * jeder andere Gegner – mit jedem weiteren Spieler ein Viertel mehr), und mit jeder Gestalt wechselt sein Hof:
 * <ol>
 *     <li><b>Schrolli der Schöpfer</b> – sechzehn Künste: Lichtspeere, Heiligenschein-Klinge, Säulen des Lichts,
 *     Sternenregen, Zepterschlag, Strahl der Schöpfung, Weltkugel, Federsturm, Göttliches Urteil, Seraphim, Lichtsprung,
 *     Schwingensturm, Sonnenrad, Engelschor, „Es werde Licht!“ und „Die Zeit steht still“;</li>
 *     <li>statt zu sterben zerbricht seine Gestalt, und er steigt als <b>Wahre Gestalt</b> wieder auf (wie Anni 2.0): das
 *     Gewand ein Weltall, schillernde Schwingen, zwei Räder voller Augen um ihn, größer, schneller, härter – mit zehn
 *     weiteren Künsten: Weltenwurf, Supernova, Urknall, Sternbild, Doppelklinge, Jüngstes Gericht, Augenstrahlen,
 *     Kometensturz, Weltenriss und Neuschöpfung. Der Hof zerbricht dabei: Man kämpft nun auf dem <b>Firmament</b>;</li>
 *     <li>besiegt man auch die Wahre Gestalt, verschlingt ein Schwarzes Loch alles Licht – und aus ihm geht
 *     <b>Schrolli der Allmächtige</b> hervor (seit 0.78): das Gewand eine glühende Sonne, drei Räder, ein Kranz aus
 *     Flammen, noch größer, noch schneller, noch härter. Er reißt seine Herausforderer ins <b>Herz der Sonne</b> und kämpft
 *     mit sechs eigenen Künsten: Sonnensturz, Prismenkäfig, Klingenkranz, Sonneneruption, Sonnenspalter (am Boden) und
 *     dem Gericht der Sonne (zweimal, zu seiner Zeit).</li>
 * </ol>
 * Seit 0.78 kennt schon die erste Gestalt den Lichtkäfig, ab der Wahren Gestalt öffnet er Schwarze Löcher.
 * Seit 0.76 kämpft er nicht nur aus der Luft: Immer wieder <b>landet</b> er (Warnkreis, Einschlag, Ring – springen!),
 * aus dem Licht seines Saums formen sich Beine in goldenen Beinschienen, und sein Zepter wird zur <b>Klinge aus Licht</b>.
 * Am Boden schreitet er auf sein Ziel zu und ficht: Klingenhieb (eine Folge von Hieben, zuletzt ein Spaltschlag),
 * Lichtsicheln (über den Boden gleitend – springen!), Sturmlauf (eine leuchtende Linie zeigt den Weg), Klingenwirbel,
 * Himmelssturz (danach steckt die Klinge im Boden: jetzt zuschlagen!) und Schwingenwehr (er pariert alles von vorn und
 * schlägt zurück – also von hinten angreifen); in der Wahren Gestalt dazu die Weltenklinge. Nach einigen Künsten schwingt
 * er sich wieder empor. Am Boden ist er mit Schwert und Axt zu erreichen – leichte Hiebe lassen sich mit dem Schild
 * abfangen, die goldenen (Spaltschlag, Sicheln, Einschläge) nicht.
 *
 * <p>Sein Licht geht durch jede Rüstung (Verzauberungen schützen weiter). Wer fällt, verliert in seinem Hof alles. Wer ihn
 * besiegt, trägt fortan den Titel „Gottbezwinger“.
 */
public class SchrolliEntity extends Monster implements io.github.sirschrolli.kingdomsatwar.arena.BossLair.Bound, io.github.sirschrolli.kingdomsatwar.entity.boss.sky.SkyWarden,
        io.github.sirschrolli.kingdomsatwar.entity.boss.PartyBoss, CreatorGrip.Holder {
    /** Lebenskraft jeder der beiden Gestalten (die Leiste von Minecraft fasst nur 1.024 – siehe BossHealth). */
    public static final float DESIGNED_HEALTH = 3200.0f;
    /** Erfahrung beim Sieg (fest, wie bei den anderen großen Gegnern). */
    public static final int XP_REWARD = 1000;
    /** Um so viel wächst er in der Wahren Gestalt – und als Allmächtiger noch einmal. */
    public static final double TRUE_GROWTH = 0.3;
    public static final double ALMIGHTY_GROWTH = 0.25;
    public static final int AWAKEN_TICKS = 150;
    public static final int AWAKEN_LAND = 92;
    public static final int ASCEND_TICKS = 230;
    /** Aufstieg: hier zerbricht seine Gestalt … */
    public static final int ASCEND_SHATTER = 70;
    /** … hier erscheint die Wahre Gestalt, bis hierhin füllt sich die neue Leiste … */
    public static final int ASCEND_REVEAL = 110;
    public static final int ASCEND_FILLED = 180;
    /** … und hier rollt die Welle los. */
    public static final int ASCEND_BLAST = 190;
    /**
     * Mit der Wahren Gestalt wechselt der Hof: ein weißes Licht hüllt alles ein (von hier bis voll), in ihm entsteht das
     * Firmament, dann klärt es sich wieder (von hier bis klar) – siehe CreatorClient.
     */
    public static final int ASCEND_WHITE = 74;
    public static final int ASCEND_SHIFT = 88;
    public static final int ASCEND_CLEAR = 106;
    /**
     * Der Weg zum Allmächtigen (seit 0.78): ein Schwarzes Loch verschlingt ihn (bis hier), gleißendes Licht hüllt alles ein,
     * in ihm wird der Hof zum Herzen der Sonne, das Licht klärt sich; aus der Sonne tritt der Allmächtige, seine Leiste
     * füllt sich, und eine Flammenwelle rollt über das Herz der Sonne.
     */
    public static final int TRANSCEND_TICKS = 290;
    public static final int TRANSCEND_COLLAPSE = 84;
    public static final int TRANSCEND_WHITE = 88;
    public static final int TRANSCEND_SHIFT = 104;
    public static final int TRANSCEND_CLEAR = 130;
    public static final int TRANSCEND_REVEAL = 150;
    public static final int TRANSCEND_FILLED = 226;
    public static final int TRANSCEND_BLAST = 240;
    /**
     * Die Entfesselung (seit 2.0): Sein Leib zerspringt zu Licht (hier), alles wird weiß, in ihm vergeht das Herz der Sonne; dann ist es still, nur das All ist da. Ein Auge nach dem
     * anderen öffnet sich am Himmel, und aus einem Sternbild tritt das Sternenwesen hervor; die vierte Leiste füllt sich, und ein Ring aus Sternenlicht rollt über den Hof.
     */
    public static final int UNBIND_TICKS = 300;
    public static final int UNBIND_BURST = 82;
    public static final int UNBIND_WHITE = 80;
    public static final int UNBIND_SHIFT = 98;
    public static final int UNBIND_CLEAR = 128;
    public static final int UNBIND_REVEAL = 176;
    public static final int UNBIND_FILLED = 250;
    public static final int UNBIND_BLAST = 262;
    /** Das Sternenwesen ist noch einmal größer. */
    public static final double STAR_GROWTH = 0.45;
    /** Gericht der Sonne: hier zerbirst die Sonne über dem ganzen Hof (nur in den vier Lichtkreisen ist man sicher). */
    public static final int SOLAR_FINAL = 214;
    public static final int DEATH_TICKS = 260;
    /** Die Zeit steht still: hier erstarren alle, hier läuft sie weiter (Ticks der Kunst). */
    public static final int TIME_FREEZE = 20;
    public static final int TIME_RESUME = 84;
    /** „Es werde Licht!“: der Blitz. Supernova: der Knall. Urknall: der Knall. */
    public static final int WORD_FLASH = 56;
    public static final int NOVA_BLAST = 140;
    public static final int GENESIS_BANG = 110;
    /** Wie weit (waagerecht) um die Mitte er Gegner sucht. */
    public static final double ARENA_RADIUS = 96.0;

    public enum Attack {
        NONE(0),
        AWAKEN(AWAKEN_TICKS),
        ASCEND(ASCEND_TICKS),
        // ---------------------------------------------------------------- die Künste des Schöpfers
        LANCES(72),
        HALO(90),
        PILLARS(100),
        STARFALL(112),
        SMITE(64),
        SUNBEAM(128),
        ORB(110),
        FEATHERS(80),
        JUDGMENT(100),
        SERAPHS(64),
        BLINK(48),
        GALE(66),
        SUNWHEEL(172),
        CHOIR(108),
        WORD(86),
        TIMESTOP(132),
        // ---------------------------------------------------------------- nur in der Wahren Gestalt
        PLANETS(132),
        SUPERNOVA(178),
        GENESIS(158),
        CONSTELLATION(128),
        TWIN_HALOS(124),
        APOCALYPSE(212),
        EYE_BEAMS(138),
        COMET(118),
        WORLD_SPLIT(100),
        RECREATION(172),
        // ---------------------------------------------------------------- am Boden, mit der Klinge aus Licht (seit 0.76)
        /** Landung: aus der Luft hinab, die Beine formen sich, das Zepter wird zur Klinge. */
        DESCEND(46),
        /** Aufschwung: ein Schwingenschlag, und er schwebt wieder (die Klinge wird wieder zum Zepter). */
        RISE(34),
        STRIKE(80),
        SLASHES(74),
        DASH(66),
        WHIRL(64),
        PLUNGE(86),
        GUARD(76),
        /** Gegenschlag: nach einer Parade (Schwingenwehr). */
        COUNTER(30),
        WORLD_BLADE(134),
        // ---------------------------------------------------------------- seit 0.78
        /** Der Weg zum Allmächtigen: ein Zustand wie der Aufstieg (Schwarzes Loch, das Herz der Sonne, die dritte Leiste). */
        TRANSCEND(TRANSCEND_TICKS),
        /** Lichtkäfig: Gitter aus Licht um jeden Gegner – wer nicht hinausspringt, ehe sie sich schließen, verbrennt. */
        LIGHT_CAGE(100),
        /** Schwarzes Loch (ab der Wahren Gestalt): zieht alles zu sich; im Kern zermalmt es, und am Ende zerbirst es. */
        BLACK_HOLE(150),
        // ---------------------------------------------------------------- nur der Allmächtige
        /** Sonnensturz: kleine Sonnen stürzen nacheinander auf leuchtende Kreise und hinterlassen Glut. */
        SUNFALL(132),
        /** Prismenkäfig: sechs Prismen umkreisen den Hof, Strahlen spannen sich zwischen ihnen und drehen sich (springen!). */
        PRISM(176),
        /** Klingenkranz: ein Kranz aus Speeren um jeden Gegner, mit einer Lücke – dann stoßen alle zugleich hinein. */
        BLADES(112),
        /** Sonneneruption: Wände aus Glut wandern über den Hof, jede mit einer Lücke. */
        FLARE(124),
        /** Gericht der Sonne (zu seiner Zeit, zweimal): außen, innen, außen – und am Ende schützen nur vier Lichtkreise. */
        SOLAR_JUDGMENT(236),
        /** Sonnenspalter (am Boden): ein gewaltiger Hieb, der eine Spalte aus Glut über den Hof reißt. */
        SUN_CLEAVE(84),
        // ---------------------------------------------------------------- Zustände
        STUNNED(80),
        EXIT(64),
        // ---------------------------------------------------------------- der neue Nahkampf (seit 2.0, siehe SchrolliMelee)
        /** Speerwirbel mit Ansturm: Der Speer kreist vor ihm und um ihn, dann stürmt er quer über den Hof. */
        SPEAR_WHIRL(100),
        /** Flügelklingen: Die sechs Schwingen schlagen einzeln zu, zuletzt alle zugleich. */
        WING_BLADES(104),
        /** Trugbilder: Drei Schrollis greifen zugleich an, nur einer ist echt. */
        MIRAGES(52),
        /** Griff und Sturz: Er packt zu, reißt sein Opfer in die Luft und schmettert es hinab. */
        GRAB(110),
        // ---------------------------------------------------------------- die großen Künste und seine Tricks (seit 2.0, siehe SchrolliWonders)
        /** Hände aus Licht: Zwei riesige Hände greifen, klatschen und schlagen zu. */
        LIGHT_HANDS(140),
        /** Weltenwurf: Die Weltkugel wächst zur Größe eines Hauses und rollt über den Hof. */
        WORLD_THROW(150),
        /** Sturm der Elemente: Flut, Feuer, Eis, Blitz, eins nach dem anderen. */
        ELEMENTS(200),
        /** Zeitumkehr (ab der Wahren Gestalt): Alle werden dorthin zurückgerissen, wo sie vor fünf Sekunden waren. */
        REWIND(80),
        /** Alte Bosse rufen: Abbilder gefallener Bosse aus Licht schlagen einmal zu. */
        ECHOES(96),
        /** Deine Waffe kopieren: Er ficht mit dem, was sein Gegner in der Hand hält. */
        COPY_WEAPON(140),
        /** Die Sonne verschlingen (ab der Wahren Gestalt): Alles wird dunkel, und er jagt. */
        SUN_EATER(170),
        // ---------------------------------------------------------------- Schrolli der Ewige, das Sternenwesen (seit 2.0, siehe SchrolliStars)
        /** Die Entfesselung: ein Zustand wie der Aufstieg (er zerspringt zu Licht, das All, die vierte Leiste). */
        UNBIND(UNBIND_TICKS),
        /** Die Schlange stößt zu: Die Weltenschlange jagt quer über den Hof. */
        SERPENT(SchrolliStars.SERPENT),
        /** Der Blick: Alle Augen am Himmel starren herab, fünf Strahlen jagen die Gegner. */
        STARE(SchrolliStars.STARE),
        /** Schwerelos: Nichts wiegt mehr etwas, und dreimal steht der Boden in Flammen (springen!). */
        WEIGHTLESS(SchrolliStars.DRIFT),
        /** Umlaufbahn: Welten rollen auf drei Bahnen um die Mitte. */
        ORBIT(SchrolliStars.ORBIT);

        public final int duration;

        Attack(int duration) {
            this.duration = duration;
        }

        /** Gehört diese Kunst nur der Wahren Gestalt (oder dem Allmächtigen)? */
        public boolean trueOnly() {
            return this.ordinal() >= PLANETS.ordinal() && this.ordinal() <= RECREATION.ordinal() || this == WORLD_BLADE || this == BLACK_HOLE || this == REWIND
                    || this == SUN_EATER || this.almightyOnly() || this.eternalOnly();
        }

        /** Gehört diese Kunst nur dem Sternenwesen (seit 2.0)? */
        public boolean eternalOnly() {
            return this.ordinal() >= SERPENT.ordinal();
        }

        /** Gehört diese Kunst nur dem Allmächtigen (seit 0.78)? */
        public boolean almightyOnly() {
            return this.ordinal() >= SUNFALL.ordinal() && this.ordinal() <= SUN_CLEAVE.ordinal();
        }

        public boolean isArt() {
            return this.ordinal() >= LANCES.ordinal() && this.ordinal() <= RECREATION.ordinal() || this.melee() && this != COUNTER
                    || this.ordinal() >= LIGHT_CAGE.ordinal() && this.ordinal() <= SOLAR_JUDGMENT.ordinal() || this == MIRAGES || this.ordinal() >= LIGHT_HANDS.ordinal() && this != UNBIND;
        }

        /** Eine Kunst am Boden, mit der Klinge (auch der Gegenschlag). */
        public boolean melee() {
            return this.ordinal() >= STRIKE.ordinal() && this.ordinal() <= WORLD_BLADE.ordinal() || this == SUN_CLEAVE || this == SPEAR_WHIRL || this == WING_BLADES
                    || this == GRAB || this == COPY_WEAPON;
        }

        /** Aufstieg, der Weg zum Allmächtigen oder die Entfesselung: ein Wechsel der Gestalt (unverwundbar, schwebend). */
        public boolean shift() {
            return this == ASCEND || this == TRANSCEND || this == UNBIND;
        }
    }

    public static final int FLAG_HALO = 1;
    public static final int FLAG_ORB = 2;
    public static final int FLAG_HIDDEN = 4;
    public static final int FLAG_CHANNEL = 8;
    public static final int FLAG_STUN = 16;
    public static final int FLAG_GLARE = 32;
    /** Am Boden: Beine und die Klinge aus Licht (seit 0.76). */
    public static final int FLAG_GROUND = 64;
    /** So weit (Blöcke) reicht die Weltenklinge, wenn sie gewachsen ist. */
    public static final double WORLD_BLADE_REACH = 22.0;
    /** Landung: hier setzt er auf. Himmelssturz: hier schlägt er ein; bis hierher steckt die Klinge im Boden. */
    public static final int DESCEND_LAND = 24;
    public static final int PLUNGE_IMPACT = 46;
    public static final int PLUNGE_STUCK = 74;
    /** Aufschwung: hier schlägt er die Schwingen und hebt ab. */
    public static final int RISE_LIFT = 12;
    /** Die Sonne verschlingen: Von hier bis da ist es finster. */
    public static final int SUN_GONE = 40;
    public static final int SUN_BACK = 150;
    /** Deine Waffe kopieren: Von hier bis da hält er sie. */
    public static final int COPY_FROM = 24;
    public static final int COPY_TO = 132;

    private static final EntityDataAccessor<Integer> DATA_ATTACK = SynchedEntityData.defineId(SchrolliEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_TRUE = SynchedEntityData.defineId(SchrolliEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Byte> DATA_FLAGS = SynchedEntityData.defineId(SchrolliEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Boolean> DATA_ALMIGHTY = SynchedEntityData.defineId(SchrolliEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<ItemStack> DATA_COPIED = SynchedEntityData.defineId(SchrolliEntity.class, EntityDataSerializers.ITEM_STACK);
    private static final EntityDataAccessor<Boolean> DATA_ETERNAL = SynchedEntityData.defineId(SchrolliEntity.class, EntityDataSerializers.BOOLEAN);
    private static final Identifier GROWTH_ID = KingdomsAtWar.id("schrolli_true_form");
    private static final Identifier ALMIGHTY_ID = KingdomsAtWar.id("schrolli_almighty");
    private static final Identifier ETERNAL_ID = KingdomsAtWar.id("schrolli_eternal");
    private static final Identifier PARTY_ID = KingdomsAtWar.id("schrolli_party");

    private final ServerBossEvent bossBar = new ServerBossEvent(UUID.randomUUID(), Component.translatable("boss.kingdomsatwar.schrolli"),
            BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.NOTCHED_20);
    Attack attack = Attack.NONE;
    int attackTick;
    int cooldown = 40;
    private int idleTicks;
    private final Deque<Attack> recent = new ArrayDeque<>();
    private int sinceTimestop = 99;
    private int sinceGenesis = 99;
    /** Der Altar, an den er gebunden ist, und die Mitte seines Hofs. */
    private @Nullable BlockPos altar;
    private @Nullable Vec3 center;
    /** Ist er schon (oder gerade) in die Wahre Gestalt aufgestiegen? */
    private boolean ascended;
    /** Ist er schon (oder gerade) zum Allmächtigen geworden? */
    private boolean transcended;
    /** Ist er schon (oder gerade) zum Sternenwesen geworden? Dann stirbt er beim nächsten Mal wirklich. */
    private boolean unbound;
    /** Wem er gerade die Schwere genommen hat. */
    final Set<UUID> floating = new HashSet<>();
    private boolean said50Eternal;
    private boolean serpentDone;
    private boolean orbitDone;
    /** Wer ihn zuletzt traf, als er fiel (für die Beute am Ende der Todesfolge). */
    private java.util.@Nullable UUID victor;
    /** Das Gericht der Sonne (bei zwei Dritteln und einem Viertel) – schon geschehen? */
    boolean solarDone;
    boolean solarDone2;
    private boolean said50Almighty;
    private boolean said70;
    private boolean said40;
    private boolean said50True;
    boolean novaDone;
    boolean apocalypseDone;
    boolean recreationDone;
    float channelDamage;
    private int targetSwitch;
    private int lastHurtSound = -100;
    /** Wann zuletzt eine Säule erklang (viele zugleich: nur eine). */
    long pillarSoundTick = -1L;
    /** Am Boden (Nahkampf)? Wie viele Künste in dieser Haltung, wie viele es werden sollen, wie viele seit der letzten Landung in der Luft. */
    boolean grounded;
    private int stanceArts;
    private int stanceBudget = 3;
    private int airArts;
    private final Set<String> saidOnce = new HashSet<>();
    final List<UUID> minions = new ArrayList<>();
    /** Seine Trugbilder (seit 2.0). */
    final List<UUID> mirages = new ArrayList<>();
    /** Seine Hände aus Licht und die Welt über ihm (sie vergehen mit der Kunst), und die Welt, die schon rollt (sie überdauert sie). */
    final List<CreatorWorkEntity> works = new ArrayList<>();
    @Nullable CreatorWorkEntity world;
    /** Wo jeder in den letzten fünf Sekunden war (Zeitumkehr), und wer gerade zurückgezogen wird. */
    final Map<UUID, Trace> traces = new HashMap<>();
    final Map<UUID, List<Vec3>> rewound = new HashMap<>();
    /** Kolosse und brechender Boden (nur in der Schöpfung). */
    final CourtLife courtLife = new CourtLife(this);
    private @Nullable Vec3 hub;
    /** Die Bühne, die gerade entsteht (Stück für Stück, im weißen Licht). */
    private io.github.sirschrolli.kingdomsatwar.arena.StagePlan.@Nullable Job building;
    private int sinceWorld = 99;
    private int sinceSun = 99;
    private int sinceEchoes = 99;
    private int sinceRewind = 99;
    /** Was er gleich anschließt (Hiebfolgen: ohne Pause), wie lange er nicht ausgewichen ist, wie viele Künste seit Griff und Trugbildern vergingen. */
    private @Nullable Attack follow;
    private int evadeRest = 60;
    private int sinceGrab = 99;
    private int sinceMirage = 99;
    /** Wie sehr sich sein Opfer schon losgerissen hat (ab {@link #GRIP_BREAKS} lässt er los). */
    float gripForce;
    private static final float GRIP_BREAKS = 60.0f;
    private boolean letsGo;

    // ------------------------------------------------------------------ Zustand der laufenden Kunst (für SchrolliAttacks)
    Vec3 mark = Vec3.ZERO;
    Vec3 aim = Vec3.ZERO;
    double sweep;
    double sweepBase;
    double sweepDir = 1.0;
    final List<Integer> ids = new ArrayList<>();
    final List<DivineShotEntity> held = new ArrayList<>();
    final List<Vec3> marks = new ArrayList<>();
    final List<Vec3> points = new ArrayList<>();
    final List<SpellFxEntity> beams = new ArrayList<>();
    final Map<UUID, Integer> hitCooldown = new HashMap<>();
    final Set<UUID> struck = new HashSet<>();
    @Nullable UUID marked;
    @Nullable SpellFxEntity markFx;
    @Nullable DivineShotEntity sun;

    // ------------------------------------------------------------------ nur im Client
    private int clientAttackStart;
    public float wingO;
    public float wing;
    /** Wie weit Beine und Klinge geformt sind (0 schwebend – 1 am Boden). */
    public float groundO;
    public float ground;

    public SchrolliEntity(EntityType<? extends SchrolliEntity> type, Level level) {
        super(type, level);
        this.xpReward = 0;
        this.setPersistenceRequired();
        this.setNoGravity(true);
        this.noPhysics = true;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, DESIGNED_HEALTH)
                .add(Attributes.ARMOR, 24.0)
                .add(Attributes.ARMOR_TOUGHNESS, 16.0)
                .add(Attributes.ATTACK_DAMAGE, 22.0)
                .add(Attributes.MOVEMENT_SPEED, 0.32)
                .add(Attributes.FLYING_SPEED, 0.6)
                .add(Attributes.FOLLOW_RANGE, 128.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.GRAVITY, 0.0);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_ATTACK, 0);
        builder.define(DATA_TRUE, false);
        builder.define(DATA_FLAGS, (byte) 0);
        builder.define(DATA_ALMIGHTY, false);
        builder.define(DATA_ETERNAL, false);
        builder.define(DATA_COPIED, ItemStack.EMPTY);
    }

    // ------------------------------------------------------------------ Zustand

    public Attack currentAttack() {
        int i = this.entityData.get(DATA_ATTACK);
        return i >= 0 && i < Attack.values().length ? Attack.values()[i] : Attack.NONE;
    }

    /** Die Wahre Gestalt (nach dem Aufstieg; auch der Allmächtige ist es noch). */
    public boolean isTrueForm() {
        return this.entityData.get(DATA_TRUE);
    }

    /** Schrolli der Allmächtige – die dritte Gestalt (seit 0.78). */
    public boolean isAlmighty() {
        return this.entityData.get(DATA_ALMIGHTY);
    }

    /** Schrolli der Ewige, das Sternenwesen – die vierte Gestalt (seit 2.0); er ist dabei weiter auch der Allmächtige. */
    public boolean isEternal() {
        return this.entityData.get(DATA_ETERNAL);
    }

    /** Wie weit er (und mit ihm der Himmel) schon zum Sternenwesen geworden ist (0–1). */
    public float eternity(float partialTicks) {
        if (this.currentAttack() == Attack.UNBIND) {
            return Mth.clamp((this.attackTime(partialTicks) - UNBIND_SHIFT + 6.0f) / 12.0f, 0.0f, 1.0f);
        }
        return this.isEternal() ? 1.0f : 0.0f;
    }

    /** Was um seinen Hof treibt (entsteht, falls es noch nicht da ist). */
    CreatorVistaEntity vista(ServerLevel level) {
        return this.courtLife.vista(level);
    }

    /** Die Gestalt: 1 der Schöpfer, 2 die Wahre Gestalt, 3 der Allmächtige, 4 das Sternenwesen. */
    public int phase() {
        return this.isEternal() ? 4 : this.isAlmighty() ? 3 : this.isTrueForm() ? 2 : 1;
    }

    public boolean hasFlag(int flag) {
        return (this.entityData.get(DATA_FLAGS) & flag) != 0;
    }

    /** Alle Merker auf einmal (für das Bild). */
    public int flags() {
        return this.entityData.get(DATA_FLAGS);
    }

    /** Im Client: in welchem Tick seines Lebens die laufende Kunst begann (so unterscheidet das Bild zwei gleiche hintereinander). */
    public int attackStart() {
        return this.clientAttackStart;
    }

    void setFlag(int flag, boolean on) {
        byte b = this.entityData.get(DATA_FLAGS);
        byte next = (byte) (on ? b | flag : b & ~flag);
        if (next != b) {
            this.entityData.set(DATA_FLAGS, next);
        }
    }

    /** Wie lange die laufende Kunst schon dauert (im Client, für die Animationen). */
    public float attackTime(float partialTicks) {
        return this.tickCount - this.clientAttackStart + partialTicks;
    }

    /** Wie weit der Aufstieg in die Wahre Gestalt ist (0 – 1; auch im Client). */
    public float ascension(float partialTicks) {
        if (this.currentAttack() == Attack.ASCEND) {
            return Mth.clamp(this.attackTime(partialTicks) / ASCEND_REVEAL, 0.0f, 1.0f);
        }
        return this.isTrueForm() ? 1.0f : 0.0f;
    }

    /** Wie weit der Weg zum Allmächtigen ist (0 – 1; auch im Client – für den Himmel und die Sonne). */
    public float transcendence(float partialTicks) {
        if (this.currentAttack() == Attack.TRANSCEND) {
            return Mth.clamp((this.attackTime(partialTicks) - TRANSCEND_SHIFT) / (TRANSCEND_REVEAL - TRANSCEND_SHIFT), 0.0f, 1.0f);
        }
        return this.isAlmighty() ? 1.0f : 0.0f;
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (DATA_ATTACK.equals(key)) {
            this.clientAttackStart = this.tickCount;
        }
        if (DATA_TRUE.equals(key) || DATA_ALMIGHTY.equals(key) || DATA_ETERNAL.equals(key)) {
            this.refreshDimensions();
        }
    }

    @Override
    public @Nullable BlockPos lairPos() {
        return this.altar;
    }

    public @Nullable BlockPos altar() {
        return this.altar;
    }

    /** Bindet ihn an seinen Altar; {@code center} ist die Mitte seines Hofs (dort kämpft er). */
    public void bindTo(@Nullable BlockPos altar, Vec3 center) {
        this.altar = altar == null ? null : altar.immutable();
        this.center = center;
    }

    /** Die Mitte seines Hofs (der Boden). */
    public Vec3 center() {
        if (this.center == null) {
            this.center = this.ground(this.position());
        }
        return this.center;
    }

    /** Mit mehr Herausforderern wird er stärker: ein Viertel mehr Lebenskraft je weiterem Spieler. */
    public void scaleForChallengers(int players) {
        AttributeInstance health = this.getAttribute(Attributes.MAX_HEALTH);
        if (health != null) {
            health.removeModifier(PARTY_ID);
            if (players > 1) {
                health.addPermanentModifier(new AttributeModifier(PARTY_ID, 0.25 * (players - 1), AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
            }
            this.setHealth(this.getMaxHealth());
        }
    }

    /** Er erscheint: in einer Säule aus Licht steigt er hoch über seinem Hof herab (bis dahin unverwundbar). */
    public void awaken() {
        this.begin(Attack.AWAKEN);
        for (io.github.sirschrolli.kingdomsatwar.arena.CreatorStages.Stage stage : io.github.sirschrolli.kingdomsatwar.arena.CreatorStages.Stage.values()) {
            io.github.sirschrolli.kingdomsatwar.arena.StagePlan.prepare(stage.plan());
        }
    }

    /**
     * Beginnt sofort eine bestimmte Kunst (für Tests und die Vorführung): Künste der Klinge beginnt er am Boden (er setzt
     * sofort auf), die übrigen in der Luft.
     */
    public void forceAttack(Attack next) {
        if (next.melee() || next == Attack.RISE) {
            if (this.level() instanceof ServerLevel) {
                Vec3 g = this.ground(this.position());
                this.setPos(g.x, g.y, g.z);
                this.setDeltaMovement(Vec3.ZERO);
                if (!this.grounded) {
                    this.setGrounded(true);
                }
            }
        } else if (next.isArt() || next == Attack.DESCEND) {
            this.setGrounded(false);
        }
        this.begin(next);
    }

    /** Am Boden (Nahkampf)? */
    public boolean isGrounded() {
        return this.grounded;
    }

    void setGrounded(boolean on) {
        this.grounded = on;
        this.setFlag(FLAG_GROUND, on);
        this.stanceArts = 0;
        if (on) {
            this.stanceBudget = 3 + this.random.nextInt(2) + (this.isTrueForm() ? 1 : 0) + (this.isAlmighty() ? 1 : 0);
        } else {
            this.airArts = 0;
        }
    }

    /** Sofort in der Wahren Gestalt mit voller Leiste (für Tests und die Vorführung). */
    public void forceTrueForm() {
        this.ascended = true;
        this.becomeTrue();
        this.setHealth(this.getMaxHealth());
    }

    /** Sofort der Allmächtige mit voller Leiste (für Tests und die Vorführung). */
    public void forceAlmighty() {
        this.ascended = true;
        this.transcended = true;
        this.becomeTrue();
        this.becomeAlmighty();
        this.setHealth(this.getMaxHealth());
    }

    /** Sofort die Bühne, die zu seiner Gestalt gehört, oder eine bestimmte (1 – 4; 0: die seiner Gestalt) – für Tests und die Vorführung. */
    public void forceStage(int form) {
        if (this.level() instanceof ServerLevel level) {
            var stage = io.github.sirschrolli.kingdomsatwar.arena.CreatorStages.Stage.of((form > 0 ? form : this.phase()) - 1);
            this.raiseStage(level, stage);
            if (this.building != null) {
                this.building.finish();
                this.building = null;
            }
            this.courtLife.shift(stage.ordinal() + 1);
        }
    }

    /** Jetzt soll ein Koloss zuschlagen, jetzt soll ein Stück Boden brechen (für Tests und die Vorführung). */
    public void hurryCourt(boolean colossus, boolean plate) {
        this.courtLife.hurry(colossus, plate);
    }

    /** Der Allmächtige: noch größer, neue Leiste, neuer Name. */
    void becomeAlmighty() {
        this.entityData.set(DATA_ALMIGHTY, true);
        AttributeInstance scale = this.getAttribute(Attributes.SCALE);
        if (scale != null && !scale.hasModifier(ALMIGHTY_ID)) {
            scale.addPermanentModifier(new AttributeModifier(ALMIGHTY_ID, ALMIGHTY_GROWTH, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        }
        this.refreshDimensions();
        this.nameBossBar();
    }

    /** Das Sternenwesen: nur noch Licht, Flügel und Augen; noch größer, neue Leiste, neuer Name. */
    void becomeEternal() {
        this.entityData.set(DATA_ETERNAL, true);
        AttributeInstance scale = this.getAttribute(Attributes.SCALE);
        if (scale != null && !scale.hasModifier(ETERNAL_ID)) {
            scale.addPermanentModifier(new AttributeModifier(ETERNAL_ID, STAR_GROWTH, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        }
        this.refreshDimensions();
        this.nameBossBar();
    }

    /** Sofort das Sternenwesen mit voller Leiste (für Tests und die Vorführung). */
    public void forceEternal() {
        this.forceAlmighty();
        this.unbound = true;
        this.serpentDone = true;
        this.becomeEternal();
        this.setHealth(this.getMaxHealth());
    }

    /** Die Wahre Gestalt: größer, neue Leiste, neuer Name. */
    void becomeTrue() {
        this.entityData.set(DATA_TRUE, true);
        AttributeInstance scale = this.getAttribute(Attributes.SCALE);
        if (scale != null && !scale.hasModifier(GROWTH_ID)) {
            scale.addPermanentModifier(new AttributeModifier(GROWTH_ID, TRUE_GROWTH, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        }
        this.refreshDimensions();
        this.nameBossBar();
    }

    /** Der Name auf seiner Bossleiste (für Prüfungen). */
    public Component bossBarName() {
        return this.bossBar.getName();
    }

    private void nameBossBar() {
        String key = this.isEternal() ? "boss.kingdomsatwar.schrolli_eternal" : this.isAlmighty() ? "boss.kingdomsatwar.schrolli_almighty"
                : this.isTrueForm() ? "boss.kingdomsatwar.schrolli_true" : "boss.kingdomsatwar.schrolli";
        // mit Namensschild: sein Name, aber weiter seine eigene Leiste
        this.bossBar.setName(this.hasCustomName() ? Component.translatable(key + ".named", this.getDisplayName()) : Component.translatable(key));
        this.bossBar.setColor(this.isEternal() ? BossEvent.BossBarColor.BLUE : this.isAlmighty() ? BossEvent.BossBarColor.RED : this.isTrueForm() ? BossEvent.BossBarColor.PURPLE
                : BossEvent.BossBarColor.YELLOW);
    }

    void begin(Attack next) {
        Attack previous = this.attack;
        this.attack = next;
        this.attackTick = 0;
        this.entityData.set(DATA_ATTACK, next.ordinal());
        if (next.isArt()) {
            this.hub = this.findHub();
            this.recent.addFirst(next);
            while (this.recent.size() > 4) {
                this.recent.removeLast();
            }
            this.sinceTimestop = next == Attack.TIMESTOP ? 0 : this.sinceTimestop + 1;
            this.sinceGenesis = next == Attack.GENESIS ? 0 : this.sinceGenesis + 1;
            this.sinceGrab = next == Attack.GRAB ? 0 : this.sinceGrab + 1;
            this.sinceMirage = next == Attack.MIRAGES ? 0 : this.sinceMirage + 1;
            this.sinceWorld = next == Attack.WORLD_THROW ? 0 : this.sinceWorld + 1;
            this.sinceSun = next == Attack.SUN_EATER ? 0 : this.sinceSun + 1;
            this.sinceEchoes = next == Attack.ECHOES ? 0 : this.sinceEchoes + 1;
            this.sinceRewind = next == Attack.REWIND ? 0 : this.sinceRewind + 1;
        }
        if (previous == Attack.WORLD_THROW && next != Attack.WORLD_THROW) {
            this.setFlag(FLAG_ORB, false);
        }
        if (previous == Attack.COPY_WEAPON && next != Attack.COPY_WEAPON) {
            this.copy(ItemStack.EMPTY);
        }
        if (previous == Attack.GRAB && next != Attack.GRAB) {
            LivingEntity held = this.held();
            if (held != null) {
                this.loose(held);
                if (this.level() instanceof ServerLevel level) {
                    SchrolliMelee.freed(this, level, held);
                }
            }
        }
        // was die vorige Kunst zurückließ (Strahlen, Markierungen), endet mit ihr
        if (previous != next) {
            this.clearArtState();
        }
        this.setFlag(FLAG_HIDDEN, false);
        this.setFlag(FLAG_CHANNEL, false);
        this.setFlag(FLAG_GLARE, false);
        if (next != Attack.STUNNED) {
            this.setFlag(FLAG_STUN, false);
        }
        // Erscheinen, Aufstieg, der Weg zum Allmächtigen, Gehen und Taumeln geschehen schwebend
        if (this.grounded && (next == Attack.AWAKEN || next.shift() || next == Attack.EXIT || next == Attack.STUNNED)) {
            this.setGrounded(false);
        }
    }

    /** Räumt den Zustand der laufenden Kunst ab (Strahlen verlöschen, Markierungen verschwinden). */
    void clearArtState() {
        for (SpellFxEntity fx : this.beams) {
            if (!fx.isRemoved()) {
                fx.discard();
            }
        }
        this.beams.clear();
        if (this.markFx != null && !this.markFx.isRemoved()) {
            this.markFx.discard();
        }
        this.markFx = null;
        for (CreatorWorkEntity work : this.works) {
            work.fadeOut();
        }
        this.works.clear();
        this.rewound.clear();
        if (this.level() instanceof ServerLevel level) {
            SchrolliStars.settle(this, level, false);
        }
        this.courtLife.calm();
        if (this.sun != null && !this.sun.isRemoved()) {
            this.sun.discard();
        }
        this.sun = null;
        // Welten, die noch über ihm kreisen, vergehen
        for (DivineShotEntity shot : this.held) {
            if (!shot.isRemoved() && shot.state() == DivineShotEntity.HOLD) {
                shot.discard();
            }
        }
        this.held.clear();
        this.ids.clear();
        this.marked = null;
        this.marks.clear();
        this.points.clear();
        this.hitCooldown.clear();
        this.struck.clear();
        this.sweep = 0.0;
    }

    // ------------------------------------------------------------------ Grundverhalten

    @Override
    public void travel(Vec3 input) {
        this.move(MoverType.SELF, this.getDeltaMovement());
        this.setDeltaMovement(this.getDeltaMovement().scale(0.88));
    }

    @Override
    protected void checkFallDamage(double ya, boolean onGround, BlockState onState, BlockPos pos) {
    }

    @Override
    public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distanceSqr) {
        return false;
    }

    @Override
    public boolean canBeLeashed() {
        return false;
    }

    @Override
    protected boolean canRide(Entity vehicle) {
        return false;
    }

    @Override
    public boolean isFlyingVehicle() {
        return true;
    }

    @Override
    public boolean canBeAffected(net.minecraft.world.effect.MobEffectInstance effect) {
        // weder Gift noch Schwäche noch Starre: nur das Leuchten wirkt auf ihn
        return effect.getEffect().is(net.minecraft.world.effect.MobEffects.GLOWING);
    }

    /** Ist er es wirklich, oder nur ein Trugbild ({@link SchrolliMirage})? */
    public boolean real() {
        return true;
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        io.github.sirschrolli.kingdomsatwar.entity.boss.BossBars.seen(this.bossBar, this, player);
    }

    // ------------------------------------------------------------------ für die großen Künste

    /** Was er seinem Gegner nachgebildet hat (leer: nichts). */
    public ItemStack copied() {
        return this.entityData.get(DATA_COPIED);
    }

    void copy(ItemStack stack) {
        this.entityData.set(DATA_COPIED, stack);
    }

    /** Wie viel härter er mit der nachgebildeten Waffe trifft: nach ihrem eigenen Schaden, aber mit Maß. */
    float copiedStrength() {
        double[] sum = {0.0};
        this.copied().getOrDefault(net.minecraft.core.component.DataComponents.ATTRIBUTE_MODIFIERS, net.minecraft.world.item.component.ItemAttributeModifiers.EMPTY)
                .forEach(net.minecraft.world.entity.EquipmentSlot.MAINHAND, (attribute, modifier) -> {
                    if (attribute.is(Attributes.ATTACK_DAMAGE) && modifier.operation() == AttributeModifier.Operation.ADD_VALUE) {
                        sum[0] += modifier.amount();
                    }
                });
        return (float) Mth.clamp(sum[0] * 0.5, 0.0, 9.0);
    }

    /** So weit von der Mitte seines Hofs wird gekämpft. */
    public double court() {
        return io.github.sirschrolli.kingdomsatwar.arena.BossArenaKind.isArena(this.level()) ? io.github.sirschrolli.kingdomsatwar.arena.CreatorArena.RADIUS - 2.0 : 58.0;
    }

    /**
     * Um welche Stelle eine Kunst kreist, die den Hof füllt (seit 2.0: Er ist so weit, dass sie sonst an seinen Gegnern vorbeiginge): zwischen ihnen, aber so, dass sie noch in
     * den Hof passt. Außerhalb der Schöpfung bleibt es die Mitte.
     */
    Vec3 hub() {
        return this.hub != null ? this.hub : this.center();
    }

    private @Nullable Vec3 findHub() {
        if (!(this.level() instanceof ServerLevel level) || !io.github.sirschrolli.kingdomsatwar.arena.BossArenaKind.isArena(level)) {
            return null;
        }
        Vec3 sum = Vec3.ZERO;
        int count = 0;
        for (ServerPlayer player : this.challengers(level)) {
            sum = sum.add(player.position());
            count++;
        }
        if (count == 0) {
            return null;
        }
        Vec3 c = this.center();
        Vec3 off = sum.scale(1.0 / count).subtract(c).multiply(1.0, 0.0, 1.0);
        double most = this.court() - 26.0;
        return c.add(off.length() > most ? off.normalize().scale(most) : off);
    }

    /** Wo jemand in den letzten Sekunden ging: je Tick eine Stelle, im Kreis überschrieben. */
    static final class Trace {
        private static final int MANY = 110;
        private final Vec3[] ring = new Vec3[MANY];
        private int head = -1;
        private int count;

        void add(Vec3 at) {
            if (this.count > 0 && this.ring[this.head].distanceToSqr(at) > 400.0) {
                this.count = 0;                          // (er hat sich teleportiert: Der Weg davor zählt nicht)
            }
            this.head = (this.head + 1) % MANY;
            this.ring[this.head] = at;
            this.count = Math.min(MANY, this.count + 1);
        }

        /** Wo er vor {@code ticks} Ticks war (oder so weit man zurückweiß). */
        Vec3 back(int ticks) {
            return this.ring[Math.floorMod(this.head - Mth.clamp(ticks, 0, this.count - 1), MANY)];
        }

        /** Sein Weg zurück, in {@code steps} Schritten. */
        List<Vec3> path(int ticks, int steps) {
            List<Vec3> out = new ArrayList<>(steps);
            for (int i = 1; i <= steps; i++) {
                double k = i / (double) steps;
                out.add(this.back((int) Math.round(ticks * k * k * (3.0 - 2.0 * k))));
            }
            return out;
        }
    }

    /** Merkt sich, wo seine Gegner gehen (nur in der Wahren Gestalt: Erst sie kehrt die Zeit um). */
    private void remember(ServerLevel level) {
        if (!this.isTrueForm() || this.attack == Attack.REWIND && this.attackTick >= SchrolliWonders.TURN_BACK) {
            return;
        }
        int others = 0;
        Set<UUID> seen = new HashSet<>();
        for (LivingEntity e : this.enemies(level)) {
            if (e instanceof Player || others++ < 16) {
                seen.add(e.getUUID());
                this.traces.computeIfAbsent(e.getUUID(), id -> new Trace()).add(e.position());
            }
        }
        this.traces.keySet().retainAll(seen);
    }

    // ------------------------------------------------------------------ Griff und Sturz

    /** Wen er gerade in der Hand hält. */
    @Nullable LivingEntity held() {
        return this.getFirstPassenger() instanceof LivingEntity e ? e : null;
    }

    /** Er packt {@code victim} mit der Linken. */
    boolean seize(ServerLevel level, LivingEntity victim) {
        victim.stopRiding();
        if (!victim.startRiding(this, true, true)) {
            return false;
        }
        this.gripForce = 0.0f;
        if (victim instanceof ServerPlayer player) {
            player.sendOverlayMessage(Component.translatable("entity.kingdomsatwar.schrolli.grabs", Component.keybind("key.sneak")).withColor(0xFFB040));
        }
        return true;
    }

    /** Er öffnet die Hand. */
    @Override
    public void loose(LivingEntity victim) {
        this.letsGo = true;
        victim.stopRiding();
        this.letsGo = false;
        victim.fallDistance = 0.0;
    }

    /** Darf {@code passenger} absteigen? Nur wenn er selbst loslässt; wer die Schleichtaste hält, reißt sich nach und nach los. */
    @Override
    public boolean holdsOn(Entity passenger) {
        if (this.letsGo || this.isRemoved() || !this.isAlive() || !passenger.isAlive() || this.attack != Attack.GRAB) {
            return false;
        }
        this.gripForce += 2.0f;
        return this.gripForce < GRIP_BREAKS;
    }

    @Override
    protected Vec3 getPassengerAttachmentPoint(Entity passenger, net.minecraft.world.entity.EntityDimensions dimensions, float scale) {
        // in seiner Linken: Die Hand umschließt die Brust, die Beine hängen herab
        Attack now = this.currentAttack();
        float time = now != Attack.GRAB ? 44.0f : this.level().isClientSide() ? this.attackTime(0.0f) : this.attackTick;
        Vec3 hand = CreatorBody.at("grab", true, time, "weapon_l", CreatorBody.PALM).scale(scale);
        float yaw = this.yBodyRot * Mth.DEG_TO_RAD;
        return new Vec3(-Mth.cos(yaw) * hand.x - Mth.sin(yaw) * hand.z, hand.y - passenger.getBbHeight() * 0.62 + 0.6, -Mth.sin(yaw) * hand.x + Mth.cos(yaw) * hand.z);
    }

    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        return passenger.position();
    }

    @Override
    public boolean shouldRiderSit() {
        return false;
    }

    /** Auch wer in seiner Hand steckt, darf nach ihm schlagen. */
    @Override
    public boolean canRiderInteract() {
        return true;
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        this.bossBar.removePlayer(player);
    }

    @Override
    public void setCustomName(@Nullable Component name) {
        super.setCustomName(name);
        this.nameBossBar();
    }

    /** Unverwundbar beim Erscheinen, Aufsteigen, auf dem Weg zum Allmächtigen, Gehen, im Lichtsprung und solange die Zeit stillsteht. */
    boolean untouchable() {
        Attack a = this.attack;
        return a == Attack.AWAKEN || a.shift() || a == Attack.EXIT || this.hasFlag(FLAG_HIDDEN)
                || a == Attack.TIMESTOP && this.attackTick >= SchrolliAttacks.TIME_FREEZE && this.attackTick < SchrolliAttacks.TIME_RESUME;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return super.hurtServer(level, source, amount);
        }
        if (this.untouchable() || this.isDeadOrDying() || source.is(DamageTypes.IN_WALL) || source.is(DamageTypes.FALL)
                || source.is(DamageTypes.FLY_INTO_WALL) || source.is(DamageTypes.CRAMMING) || source.is(DamageTypes.DROWN)
                || source.is(ModDamageTypes.DIVINE) || source.getEntity() instanceof SeraphlingEntity || source.getEntity() == this) {
            if (this.untouchable() && source.getEntity() instanceof Player) {
                DivineFx.sparks(level, this.position().add(0.0, this.getBbHeight() * 0.5, 0.0), 6, 0.6, 0.05);
            }
            return false;
        }
        // Schwingenwehr: was von vorn kommt, pariert er – und schlägt zurück; von hinten ist er ungeschützt
        if (this.attack == Attack.GUARD && this.attackTick >= 4 && this.attackTick < Attack.GUARD.duration - 6) {
            Entity direct = source.getDirectEntity();
            Vec3 from = direct != null ? direct.position() : source.getSourcePosition();
            if (from != null && this.inFront(from, 100.0)) {
                if (direct instanceof Projectile shot) {
                    this.deflect(level, shot);
                    return false;
                }
                if (source.getEntity() instanceof LivingEntity attacker && attacker == direct && this.canStrike(attacker)) {
                    this.parry(level, attacker);
                    return false;
                }
            } else if (from != null) {
                amount *= 1.3f;
            }
        }
        // die Räder der Wahren Gestalt lenken manches Geschoss ab (die drei des Allmächtigen noch mehr)
        if (this.isTrueForm() && source.getDirectEntity() instanceof Projectile shot && this.random.nextFloat() < (this.isAlmighty() ? 0.25f : 0.15f)) {
            this.deflect(level, shot);
            return false;
        }
        // kein Treffer zählt mehr als ein Zwanzigstel seiner Kraft (gegen Waffen, die alles auf einmal fällen)
        amount = Math.min(amount, DESIGNED_HEALTH * 0.05f);
        if (this.attack == Attack.STUNNED) {
            amount *= 1.5f;
        }
        // nach dem Himmelssturz steckt die Klinge im Boden: jetzt zuschlagen!
        if (this.attack == Attack.PLUNGE && this.attackTick >= PLUNGE_IMPACT && this.attackTick < PLUNGE_STUCK) {
            amount *= 1.3f;
        }
        if (this.attack == Attack.RECREATION) {
            this.channelDamage += amount;
        }
        boolean hurt = super.hurtServer(level, source, amount);
        if (hurt && source.getEntity() instanceof Player) {
            if (this.attack == Attack.GRAB && this.held() != null) {
                // das Opfer schlägt sich frei, oder die anderen treffen ihn hart genug
                this.gripForce += source.getEntity() == this.held() ? Math.max(12.0f, amount) : amount * 0.6f;
                if (this.gripForce >= GRIP_BREAKS) {
                    this.endArt();
                    this.cooldown = 26;
                }
            }
            if (!this.mirages.isEmpty()) {
                // der echte ist getroffen: Die Trugbilder verlöschen
                this.dispel(level);
                this.cooldown = Math.max(this.cooldown, 24);
                this.follow = null;
            }
        }
        if (hurt && source.getEntity() instanceof LivingEntity attacker && attacker != this && this.canStrike(attacker)
                && !(this.getTarget() instanceof Player) && attacker instanceof Player) {
            this.setTarget(attacker);
        }
        return hurt;
    }

    /** Liegt {@code at} vor ihm (innerhalb von {@code halfAngle} Grad seiner Blickrichtung)? */
    public boolean inFront(Vec3 at, double halfAngle) {
        Vec3 to = at.subtract(this.position()).multiply(1.0, 0.0, 1.0);
        if (to.lengthSqr() < 1.0e-4) {
            return true;
        }
        return to.normalize().dot(this.forward()) >= Math.cos(Math.toRadians(halfAngle));
    }

    /** Parade: die Klinge fängt den Hieb, Funken sprühen – und er schlägt zurück. */
    private void parry(ServerLevel level, LivingEntity attacker) {
        this.sound(level, ModSounds.SCHROLLI_PARRY.get(), 3.0f, 1.0f);
        Vec3 at = this.local(-0.2, 3.2, 1.6);
        DivineFx.flash(level, at, DivineFx.WHITE);
        DivineFx.sparks(level, at, 40, 0.8, 0.25);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 16, 0.6, 0.6, 0.6, 0.3);
        knock(attacker, this.position(), 0.5, 0.2);
        this.begin(Attack.COUNTER);
        this.marked = attacker.getUUID();
    }

    /** Ein Geschoss prallt an den Rädern ab und fliegt zurück. */
    void deflect(ServerLevel level, Projectile shot) {
        Vec3 v = shot.getDeltaMovement();
        shot.setDeltaMovement(v.scale(-0.8).add(0.0, 0.2, 0.0));
        // (ein Dreizack mit Treue verging sonst bei ihm, und der Spieler sah ihn nie wieder)
        io.github.sirschrolli.kingdomsatwar.item.ThrownGear.turnedBy(shot, this);
        shot.needsSync = true;
        DivineFx.sparks(level, shot.position(), 12, 0.3, 0.1);
        this.sound(level, net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_RESONATE, 1.6f, 1.6f);
    }

    // ------------------------------------------------------------------ Takt

    @Override
    public void tick() {
        this.noPhysics = true;
        this.setNoGravity(true);
        super.tick();
        if (this.level().isClientSide()) {
            this.wingO = this.wing;
            Attack a = this.currentAttack();
            float rate = 0.15f + (float) Math.min(0.16, this.getDeltaMovement().length() * 0.16);
            if (a == Attack.GALE || a == Attack.COMET || a == Attack.FEATHERS || a == Attack.GRAB) {
                rate += 0.10f;
            }
            if (this.deathTime > 0) {
                rate *= Math.max(0.0f, 1.0f - this.deathTime / (float) DEATH_TICKS);
            }
            this.wing += rate;
            this.groundO = this.ground;
            float want = this.hasFlag(FLAG_GROUND) ? 1.0f : 0.0f;
            this.ground += Mth.clamp(want - this.ground, -0.09f, 0.09f);
        }
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (this.level().isClientSide()) {
            this.clientEffects();
        }
    }

    /** Licht rieselt von den Schwingen; die Wahre Gestalt umgibt ein Schimmer aus Sternen. */
    private void clientEffects() {
        Level level = this.level();
        if (this.hasFlag(FLAG_HIDDEN) || this.deathTime > 0) {
            return;
        }
        float s = this.getScale();
        float yaw = this.yBodyRot * Mth.DEG_TO_RAD;
        if (this.random.nextInt(2) == 0) {
            double side = (this.random.nextBoolean() ? 1 : -1) * (1.2 + this.random.nextDouble() * 3.5) * s * 0.5;
            level.addParticle(io.github.sirschrolli.kingdomsatwar.registry.ModParticles.DIVINE_SPARK.get(), this.getX() + Mth.cos(yaw) * side,
                    this.getY() + (2.6 + this.random.nextDouble() * 2.0) * s * 0.5, this.getZ() + Mth.sin(yaw) * side, 0.0, -0.01, 0.0);
        }
        if (this.random.nextInt(9) == 0) {
            level.addParticle(io.github.sirschrolli.kingdomsatwar.registry.ModParticles.DIVINE_FEATHER.get(), this.getRandomX(1.5),
                    this.getY(0.4 + this.random.nextDouble() * 0.4), this.getRandomZ(1.5), 0.0, -0.02, 0.0);
        }
        if (this.isEternal()) {
            // das Sternenwesen: Sternenstaub löst sich von seinem Schweif
            for (int i = 0; i < 2; i++) {
                level.addParticle(this.random.nextInt(4) == 0 ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.END_ROD, this.getRandomX(1.4), this.getY(-0.1 + this.random.nextDouble() * 0.9),
                        this.getRandomZ(1.4), (this.random.nextDouble() - 0.5) * 0.05, -0.03, (this.random.nextDouble() - 0.5) * 0.05);
            }
        } else if (this.isAlmighty()) {
            // der Allmächtige glüht: Funken und Flammen steigen von ihm auf
            if (this.random.nextInt(2) == 0) {
                level.addParticle(this.random.nextInt(3) == 0 ? ParticleTypes.FLAME : ParticleTypes.END_ROD, this.getRandomX(2.4),
                        this.getY(this.random.nextDouble()), this.getRandomZ(2.4), 0.0, 0.04, 0.0);
            }
            if (this.random.nextInt(4) == 0) {
                level.addParticle(ParticleTypes.LAVA, this.getRandomX(1.6), this.getY(0.3 + this.random.nextDouble() * 0.5), this.getRandomZ(1.6),
                        0.0, 0.0, 0.0);
            }
        } else if (this.isTrueForm() && this.random.nextInt(2) == 0) {
            level.addParticle(this.random.nextBoolean() ? ParticleTypes.END_ROD : ParticleTypes.REVERSE_PORTAL, this.getRandomX(2.2),
                    this.getY(this.random.nextDouble()), this.getRandomZ(2.2), 0.0, 0.0, 0.0);
        }
        // am Boden: bei jedem Schritt ein wenig Licht unter den Sohlen
        if (this.hasFlag(FLAG_GROUND)) {
            double speed = this.getDeltaMovement().horizontalDistance();
            if (speed > 0.05 && this.random.nextInt(3) == 0) {
                level.addParticle(ParticleTypes.END_ROD, this.getRandomX(1.0), this.getY() + 0.1, this.getRandomZ(1.0), 0.0, 0.03, 0.0);
            }
            return;
        }
        // unter ihm: ein Schein aus Licht auf dem Boden
        if (this.tickCount % 3 == 0) {
            Vec3 g = this.ground(this.position());
            if (this.getY() - g.y < 14.0) {
                double a = this.random.nextDouble() * Math.PI * 2.0;
                double r = 1.5 + this.random.nextDouble() * 2.5;
                level.addParticle(ParticleTypes.END_ROD, g.x + Math.cos(a) * r, g.y + 0.1, g.z + Math.sin(a) * r, 0.0, 0.02, 0.0);
            }
        }
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (this.attack != Attack.AWAKEN) {
            this.bossBar.setProgress(Mth.clamp(this.getHealth() / this.getMaxHealth(), 0.0f, 1.0f));
        }
        this.minions.removeIf(id -> !(level.getEntity(id) instanceof SeraphlingEntity s) || !s.isAlive());
        this.mirages.removeIf(id -> !(level.getEntity(id) instanceof SchrolliMirage m) || m.isRemoved());
        this.hitCooldown.replaceAll((id, t) -> t - 1);
        this.hitCooldown.values().removeIf(t -> t <= 0);
        this.remember(level);
        this.courtLife.tick(level);
        if (this.building != null) {
            // die Bühne wächst, während das Licht alles verhüllt
            this.building.step(26_000);
            if (this.building.done()) {
                this.building = null;
            }
        }
        switch (this.attack) {
            case AWAKEN -> {
                this.tickAwaken(level);
                return;
            }
            case ASCEND -> {
                this.tickAscend(level);
                return;
            }
            case TRANSCEND -> {
                this.tickTranscend(level);
                return;
            }
            case UNBIND -> {
                this.tickUnbind(level);
                return;
            }
            case EXIT -> {
                this.tickExit(level);
                return;
            }
            case STUNNED -> {
                this.tickStunned(level);
                return;
            }
            default -> {
            }
        }
        this.milestones(level);
        LivingEntity target = this.findTarget(level);
        if (target != null) {
            this.setTarget(target);
            this.evade(level, target);
        }
        if (this.attack == Attack.NONE) {
            if (target == null) {
                if (this.grounded) {
                    this.begin(Attack.RISE);
                    return;
                }
                this.idle(level);
                return;
            }
            this.idleTicks = 0;
            if (this.grounded) {
                // am Boden: auf das Ziel zu schreiten, dann fechten – oder sich wieder emporschwingen (auch, wenn sein Ziel
                // hoch über ihm fliegt)
                this.stalk(target, 5.2 * this.getScale(), this.isTrueForm() ? 0.34 : 0.28);
                boolean flying = target.getY() - this.getY() > 8.0;
                if (this.follow != null) {
                    // eine Folge: Der nächste Hieb kommt ohne Pause
                    if (flying || this.forcedPending()) {
                        this.follow = null;
                    } else if (--this.cooldown <= 0) {
                        Attack next = this.follow;
                        this.follow = null;
                        this.begin(next);
                        return;
                    } else {
                        return;
                    }
                }
                if (--this.cooldown <= 0 || flying && this.cooldown < 10 || Lessons.pounces(this, target)) {
                    this.begin(this.stanceArts >= this.stanceBudget || this.forcedPending() || flying ? Attack.RISE : this.chooseOnGround(target));
                }
                return;
            }
            this.hover(target, 11.0, 8.0);
            this.face(target.position(), 12.0f);
            Attack forced = this.forcedArt();
            if (forced != null) {
                this.begin(forced);
            } else if (--this.cooldown <= 0 || Lessons.pounces(this, target)) {
                this.begin(this.choose(target));
            }
            return;
        }
        this.attackTick++;
        SchrolliAttacks.tick(this, level, target);
        if (this.attack != Attack.NONE && this.attackTick >= this.attack.duration) {
            this.endArt();
        }
    }

    /** Eine Kunst ist zu Ende: kurze Pause (je schwächer, desto kürzer; in der Wahren Gestalt kaum). */
    void endArt() {
        Attack done = this.attack;
        if (done == Attack.DESCEND) {
            this.setGrounded(true);
        } else if (done == Attack.RISE) {
            this.setGrounded(false);
        } else if (done.isArt()) {
            if (this.grounded) {
                this.stanceArts++;
            } else {
                this.airArts++;
            }
        }
        this.begin(Attack.NONE);
        float k = this.getHealth() / this.getMaxHealth();
        int base = this.isAlmighty() ? 8 : this.isTrueForm() ? 12 : k > 0.7f ? 30 : k > 0.4f ? 22 : 16;
        // am Boden folgen die Hiebe dichter aufeinander
        if (this.grounded) {
            base = this.isAlmighty() ? 5 : this.isTrueForm() ? 8 : k > 0.7f ? 18 : 12;
        }
        this.cooldown = base + this.random.nextInt(done == Attack.DESCEND ? 6 : 12);
        this.follow = done == Attack.MIRAGES ? Attack.DASH : this.grounded ? this.combo(done) : null;
        if (this.follow != null) {
            this.cooldown = 1 + this.random.nextInt(3);
        }
    }

    /**
     * Hiebfolgen (seit 2.0): Je weiter der Kampf ist, desto öfter schließt er sofort an – und zwar mit dem, was zum Abstand passt: Wer zurückweicht, dem stürmt er nach,
     * wer dranbleibt, den fegt er weg.
     */
    private @Nullable Attack combo(Attack done) {
        LivingEntity target = this.getTarget();
        if (target == null || this.stanceArts >= this.stanceBudget + 1) {
            return null;
        }
        float chance = (this.isAlmighty() ? 0.65f : this.isTrueForm() ? 0.48f : 0.26f) + (this.getHealth() < this.getMaxHealth() * 0.4f ? 0.12f : 0.0f);
        if (!this.mirages.isEmpty()) {
            chance = 0.85f;
        }
        if (this.random.nextFloat() > chance) {
            return null;
        }
        boolean near = DivineFx.flat(this.position(), target.position()) < 8.0 * this.getScale();
        boolean alone = this.mirages.isEmpty();
        return switch (done) {
            case STRIKE -> near ? alone && this.random.nextBoolean() ? Attack.WING_BLADES : Attack.WHIRL : Attack.DASH;
            case SLASHES -> near ? Attack.STRIKE : alone && this.random.nextBoolean() ? Attack.SPEAR_WHIRL : Attack.DASH;
            case DASH -> near ? Attack.STRIKE : Attack.SLASHES;
            case WHIRL -> near ? Attack.STRIKE : Attack.SLASHES;
            case COUNTER -> near ? Attack.STRIKE : Attack.DASH;
            default -> null;
        };
    }

    /**
     * Er sieht Geschosse kommen (seit 2.0): Fliegt ein Pfeil auf ihn zu, weicht er mit einem Satz zur Seite aus – aber nicht jedes Mal, und nicht, während er zuschlägt.
     */
    private void evade(ServerLevel level, LivingEntity target) {
        if (--this.evadeRest > 0 || this.attack != Attack.NONE) {
            return;
        }
        Vec3 heart = this.position().add(0.0, this.getBbHeight() * 0.5, 0.0);
        for (Projectile shot : level.getEntitiesOfClass(Projectile.class, this.getBoundingBox().inflate(10.0), p -> p.getOwner() instanceof Player && !p.onGround())) {
            Vec3 way = shot.getDeltaMovement();
            Vec3 to = heart.subtract(shot.position());
            if (way.lengthSqr() < 0.25 || way.normalize().dot(to.normalize()) < 0.9) {
                continue;
            }
            Vec3 side = new Vec3(-way.z, 0.0, way.x).normalize().scale(this.random.nextBoolean() ? 1.0 : -1.0);
            this.setDeltaMovement(this.getDeltaMovement().add(side.scale(this.grounded ? 1.5 : 1.15)));
            this.evadeRest = this.isAlmighty() ? 50 : this.isTrueForm() ? 80 : 130;
            this.sound(level, ModSounds.SCHROLLI_WINGS.get(), 2.5f, 1.4f);
            level.sendParticles(io.github.sirschrolli.kingdomsatwar.registry.ModParticles.DIVINE_FEATHER.get(), heart.x, heart.y, heart.z, 10, 1.6, 1.0, 1.6, 0.15);
            return;
        }
    }

    /** Seine Trugbilder verlöschen. */
    void dispel(ServerLevel level) {
        for (UUID id : List.copyOf(this.mirages)) {
            if (level.getEntity(id) instanceof SchrolliMirage mirage) {
                mirage.shatter(level, null);
            }
        }
        this.mirages.clear();
    }

    /** Ohne Gegner: über der Mitte schweben und sich langsam erholen; draußen in der Welt geht er nach einer Minute. */
    private void idle(ServerLevel level) {
        this.idleTicks++;
        Vec3 c = this.center();
        double a = this.tickCount * 0.01;
        this.steer(c.add(Math.cos(a) * 6.0, 12.0 + Math.sin(this.tickCount * 0.03) * 1.5, Math.sin(a) * 6.0), 0.05, 0.35);
        if (this.idleTicks > 200 && this.tickCount % 20 == 0) {
            this.heal(this.getMaxHealth() * 0.02f);
        }
        if (this.idleTicks > 1200 && !io.github.sirschrolli.kingdomsatwar.arena.BossArenaKind.isArena(level)) {
            this.begin(Attack.EXIT);
        }
    }

    /** Was er an Wendepunkten sagt (bei 70 % und 40 % der ersten Gestalt, bei 50 % der Wahren Gestalt). */
    private void milestones(ServerLevel level) {
        float k = this.getHealth() / this.getMaxHealth();
        if (!this.isTrueForm()) {
            if (!this.said70 && k < 0.7f) {
                this.said70 = true;
                this.say(level, "dust");
            }
            if (!this.said40 && k < 0.4f) {
                this.said40 = true;
                this.say(level, "enough");
            }
        } else if (!this.isAlmighty() && !this.said50True && k < 0.5f) {
            this.said50True = true;
            this.say(level, "stars");
        } else if (this.isEternal()) {
            if (!this.said50Eternal && k < 0.5f) {
                this.said50Eternal = true;
                this.say(level, "eternal_half");
            }
        } else if (this.isAlmighty() && !this.said50Almighty && k < 0.5f) {
            this.said50Almighty = true;
            this.say(level, "sun_heart");
        }
    }

    /**
     * Künste, die zu ihrer Zeit kommen müssen: in der Wahren Gestalt Supernova (60 %), Jüngstes Gericht (45 %) und
     * Neuschöpfung (25 %); als Allmächtiger das Gericht der Sonne (bei zwei Dritteln und bei einem Viertel).
     */
    private @Nullable Attack forcedArt() {
        if (!this.isTrueForm()) {
            return null;
        }
        float k = this.getHealth() / this.getMaxHealth();
        if (this.isEternal()) {
            // gleich zu Beginn ruft er die Schlange, bei der Hälfte lässt er die Welten kreisen
            if (!this.serpentDone) {
                this.serpentDone = true;
                return Attack.SERPENT;
            }
            if (!this.orbitDone && k < 0.5f) {
                this.orbitDone = true;
                return Attack.ORBIT;
            }
            return null;
        }
        if (this.isAlmighty()) {
            if (!this.solarDone && k < 0.66f) {
                this.solarDone = true;
                return Attack.SOLAR_JUDGMENT;
            }
            if (!this.solarDone2 && k < 0.25f) {
                this.solarDone2 = true;
                return Attack.SOLAR_JUDGMENT;
            }
            return null;
        }
        if (!this.novaDone && k < 0.6f) {
            this.novaDone = true;
            return Attack.SUPERNOVA;
        }
        if (!this.apocalypseDone && k < 0.45f) {
            this.apocalypseDone = true;
            return Attack.APOCALYPSE;
        }
        if (!this.recreationDone && k < 0.25f) {
            this.recreationDone = true;
            return Attack.RECREATION;
        }
        return null;
    }

    /** Steht eine der Künste an, die zu ihrer Zeit kommen müssen (sie geschehen in der Luft)? */
    private boolean forcedPending() {
        if (!this.isTrueForm()) {
            return false;
        }
        float k = this.getHealth() / this.getMaxHealth();
        if (this.isEternal()) {
            return !this.serpentDone || !this.orbitDone && k < 0.5f;
        }
        if (this.isAlmighty()) {
            return !this.solarDone && k < 0.66f || !this.solarDone2 && k < 0.25f;
        }
        return !this.novaDone && k < 0.6f || !this.apocalypseDone && k < 0.45f || !this.recreationDone && k < 0.25f;
    }

    /** Das Sternenwesen schwebt immer: vor allem seine eigenen vier Künste, dazu die gewaltigsten der anderen Gestalten. */
    private Attack chooseAmongStars() {
        List<Attack> pool = new ArrayList<>();
        add(pool, Attack.SERPENT, 5);
        add(pool, Attack.STARE, 5);
        add(pool, Attack.WEIGHTLESS, 4);
        add(pool, Attack.ORBIT, 4);
        add(pool, Attack.LANCES, 2);
        add(pool, Attack.STARFALL, 2);
        add(pool, Attack.CONSTELLATION, 2);
        add(pool, Attack.BLADES, 2);
        add(pool, Attack.EYE_BEAMS, 2);
        add(pool, Attack.LIGHT_HANDS, 2);
        add(pool, Attack.PRISM, 2);
        add(pool, Attack.BLACK_HOLE, 1);
        if (this.sinceGenesis > 5) {
            add(pool, Attack.GENESIS, 1);
        }
        if (this.sinceRewind > 6) {
            add(pool, Attack.REWIND, 2);
        }
        if (this.sinceEchoes > 6) {
            add(pool, Attack.ECHOES, 2);
        }
        pool.removeIf(a -> this.recent.stream().limit(4).anyMatch(r -> r == a));
        return pool.isEmpty() ? Attack.LANCES : Lessons.pick(this, pool);
    }

    /** Wählt die nächste Kunst: nach Gestalt, Kraft und Abstand gewichtet, nie eine der letzten drei. */
    private Attack choose(LivingEntity target) {
        if (this.isEternal()) {
            return this.chooseAmongStars();
        }
        float k = this.getHealth() / this.getMaxHealth();
        double distance = DivineFx.flat(this.position(), target.position());
        boolean truly = this.isTrueForm();
        List<Attack> pool = new ArrayList<>();
        add(pool, Attack.LANCES, truly ? 2 : 3);
        add(pool, Attack.HALO, 2);
        add(pool, Attack.PILLARS, 2);
        add(pool, Attack.STARFALL, 2);
        add(pool, Attack.SUNBEAM, 2);
        add(pool, Attack.ORB, 2);
        add(pool, Attack.FEATHERS, 2);
        add(pool, Attack.BLINK, 2);
        if (target.onGround() || distance < 20.0) {
            add(pool, Attack.SMITE, 2);
        }
        if (distance < 14.0) {
            add(pool, Attack.GALE, 2);
        }
        if (this.minions.size() < (truly ? 5 : 3)) {
            add(pool, Attack.SERAPHS, 1);
        }
        if (k < 0.7f || truly) {
            add(pool, Attack.JUDGMENT, 2);
            add(pool, Attack.SUNWHEEL, 1);
            add(pool, Attack.CHOIR, 2);
        }
        if (k < 0.4f || truly) {
            add(pool, Attack.WORD, 2);
            if (this.sinceTimestop > 6) {
                add(pool, Attack.TIMESTOP, 1);
            }
        }
        // seit 0.78: der Lichtkäfig (ab 85 %), ab der Wahren Gestalt das Schwarze Loch
        if (k < 0.85f || truly) {
            add(pool, Attack.LIGHT_CAGE, 2);
        }
        if ((k < 0.8f || truly) && this.sinceMirage > 7 && this.mirages.isEmpty() && Math.abs(target.getY() - this.ground(target.position()).y) < 4.0) {
            add(pool, Attack.MIRAGES, 3);
        }
        // seit 2.0: die großen Künste und seine Tricks
        add(pool, Attack.LIGHT_HANDS, k < 0.92f || truly ? 4 : 1);
        if ((k < 0.8f || truly) && this.sinceWorld > 5 && (this.world == null || this.world.isRemoved())) {
            add(pool, Attack.WORLD_THROW, 4);
        }
        if (k < 0.65f || truly) {
            add(pool, Attack.ELEMENTS, 3);
        }
        if ((k < 0.5f || truly) && this.sinceEchoes > 7) {
            add(pool, Attack.ECHOES, 3);
        }
        if (truly && this.sinceRewind > 7) {
            add(pool, Attack.REWIND, 3);
        }
        if (truly && this.sinceSun > 11) {
            add(pool, Attack.SUN_EATER, 3);
        }
        if (truly) {
            add(pool, Attack.BLACK_HOLE, 1);
        }
        if (this.isAlmighty()) {
            // der Allmächtige: vor allem seine eigenen Künste
            add(pool, Attack.SUNFALL, 4);
            add(pool, Attack.PRISM, 3);
            add(pool, Attack.BLADES, 4);
            add(pool, Attack.FLARE, 4);
            add(pool, Attack.BLACK_HOLE, 1);
        }
        if (truly) {
            add(pool, Attack.PLANETS, 3);
            add(pool, Attack.CONSTELLATION, 2);
            add(pool, Attack.TWIN_HALOS, 2);
            add(pool, Attack.EYE_BEAMS, 2);
            add(pool, Attack.COMET, 2);
            add(pool, Attack.WORLD_SPLIT, 2);
            if (this.sinceGenesis > 5) {
                add(pool, Attack.GENESIS, 1);
            }
        }
        pool.removeIf(a -> this.recent.stream().limit(3).anyMatch(r -> r == a));
        // nach einigen Künsten in der Luft landet er und kämpft mit der Klinge (nach vieren immer)
        boolean reachable = Math.abs(target.getY() - this.ground(target.position()).y) < 4.0;
        if (reachable && this.airArts >= 4) {
            return Attack.DESCEND;
        }
        if (reachable && this.airArts >= 1) {
            add(pool, Attack.DESCEND, this.airArts >= 2 ? 6 : 2);
        }
        if (pool.isEmpty()) {
            return Attack.LANCES;
        }
        return Lessons.pick(this, pool);
    }

    /** Wählt die nächste Kunst am Boden: nach Abstand gewichtet, nie eine der letzten beiden. */
    private Attack chooseOnGround(LivingEntity target) {
        double distance = DivineFx.flat(this.position(), target.position());
        double s = this.getScale();
        boolean truly = this.isTrueForm();
        List<Attack> pool = new ArrayList<>();
        if (!this.mirages.isEmpty()) {
            // solange er zu dritt ist, nur, was seine Trugbilder mitmachen
            add(pool, Attack.STRIKE, distance < 10.0 * s ? 3 : 1);
            add(pool, Attack.DASH, 2);
            add(pool, Attack.SLASHES, 2);
            add(pool, Attack.WHIRL, distance < 10.0 * s ? 2 : 0);
            pool.removeIf(a -> this.recent.peekFirst() == a);
            return Lessons.pick(this, pool);
        }
        if (distance < 10.0 * s) {
            add(pool, Attack.STRIKE, 4);
            add(pool, Attack.WHIRL, 2);
            add(pool, Attack.GUARD, 2);
            add(pool, Attack.WING_BLADES, 4);
        } else {
            add(pool, Attack.DASH, 3);
        }
        add(pool, Attack.SPEAR_WHIRL, 4);
        if (distance < 16.0 * s && this.sinceGrab > 4 && !target.isPassenger() && target.getBbHeight() < 3.0f) {
            add(pool, Attack.GRAB, 3);
        }
        if (!target.getMainHandItem().isEmpty() && (truly || this.getHealth() < this.getMaxHealth() * 0.85f)) {
            add(pool, Attack.COPY_WEAPON, 3);
        }
        add(pool, Attack.SLASHES, distance < 10.0 * s ? 2 : 3);
        add(pool, Attack.PLUNGE, 2);
        if (distance >= 5.0 && distance < 28.0) {
            add(pool, Attack.DASH, 1);
        }
        if (truly && this.stanceArts >= 1) {
            add(pool, Attack.WORLD_BLADE, 2);
        }
        if (this.isAlmighty()) {
            add(pool, Attack.SUN_CLEAVE, this.stanceArts >= 1 ? 4 : 2);
        }
        pool.removeIf(a -> this.recent.stream().limit(2).anyMatch(r -> r == a));
        if (pool.isEmpty()) {
            return Attack.STRIKE;
        }
        return Lessons.pick(this, pool);
    }

    private static void add(List<Attack> pool, Attack attack, int weight) {
        for (int i = 0; i < weight; i++) {
            pool.add(attack);
        }
    }

    // ------------------------------------------------------------------ Gegner

    /**
     * Wen seine Künste treffen: Spieler (nicht im Kreativ- oder Zuschauermodus), ihre Soldaten und Begleiter – nie sich
     * selbst, seine Seraphlinge oder Rüstungsständer.
     */
    boolean canStrike(LivingEntity entity) {
        if (entity == this || !entity.isAlive() || entity instanceof SchrolliEntity || entity instanceof SeraphlingEntity
                || entity instanceof ArmorStand) {
            return false;
        }
        if (entity instanceof Player player) {
            return !player.isCreative() && !player.isSpectator();
        }
        if (entity instanceof OwnableEntity pet && pet.getOwnerReference() != null) {
            return true;
        }
        if (entity instanceof io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity) {
            return true;
        }
        return !(entity instanceof Enemy) && entity == this.getTarget();
    }

    /** Alle Gegner im Hof. */
    List<LivingEntity> enemies(ServerLevel level) {
        Vec3 c = this.center();
        return level.getEntitiesOfClass(LivingEntity.class, new AABB(c, c).inflate(ARENA_RADIUS, 96.0, ARENA_RADIUS), this::canStrike);
    }

    /** Gegner in einer Kugel. */
    List<LivingEntity> enemiesNear(ServerLevel level, Vec3 c, double radius) {
        return level.getEntitiesOfClass(LivingEntity.class, new AABB(c, c).inflate(radius), e -> this.canStrike(e)
                && e.position().add(0.0, e.getBbHeight() * 0.5, 0.0).distanceToSqr(c) <= radius * radius);
    }

    /** Nur die Spieler unter den Gegnern. */
    List<ServerPlayer> challengers(ServerLevel level) {
        List<ServerPlayer> out = new ArrayList<>();
        for (LivingEntity e : this.enemies(level)) {
            if (e instanceof ServerPlayer p) {
                out.add(p);
            }
        }
        return out;
    }

    private @Nullable LivingEntity findTarget(ServerLevel level) {
        LivingEntity current = this.getTarget();
        Vec3 c = this.center();
        boolean valid = current != null && current.isAlive() && this.canStrike(current) && DivineFx.flat(current.position(), c) < ARENA_RADIUS
                && Math.abs(current.getY() - c.y) < 80.0;
        // ab und zu ein anderes Ziel, damit jeder etwas abbekommt
        if (valid && --this.targetSwitch > 0) {
            return current;
        }
        this.targetSwitch = 160 + this.random.nextInt(120);
        List<ServerPlayer> players = this.challengers(level);
        if (!players.isEmpty()) {
            return players.get(this.random.nextInt(players.size()));
        }
        List<LivingEntity> all = this.enemies(level);
        return valid ? current : all.isEmpty() ? null : all.get(this.random.nextInt(all.size()));
    }

    /** Ein Treffer: göttliches Licht (geht durch jede Rüstung) oder ein körperlicher Schlag. */
    boolean strike(ServerLevel level, LivingEntity victim, float amount, boolean divine) {
        DamageSource source = divine ? level.damageSources().source(ModDamageTypes.DIVINE, this, this) : this.damageSources().mobAttack(this);
        return victim.hurtServer(level, source, amount * this.power());
    }

    /** In der Wahren Gestalt trifft alles härter, als Allmächtiger noch härter. */
    float power() {
        return this.isEternal() ? 1.75f : this.isAlmighty() ? 1.6f : this.isTrueForm() ? 1.35f : 1.0f;
    }

    /** Stößt ein Wesen von {@code from} fort. */
    static void knock(LivingEntity victim, Vec3 from, double horizontal, double up) {
        Vec3 away = victim.position().subtract(from).multiply(1.0, 0.0, 1.0);
        away = away.lengthSqr() < 1.0e-4 ? new Vec3(1.0, 0.0, 0.0) : away.normalize();
        victim.push(away.x * horizontal, up, away.z * horizontal);
        victim.needsSync = true;
    }

    // ------------------------------------------------------------------ Bewegung

    void steer(Vec3 want, double accel, double max) {
        Vec3 to = want.subtract(this.position());
        Vec3 v = this.getDeltaMovement().add(to.normalize().scale(Math.min(to.length(), 4.0) * accel * 0.25));
        if (v.length() > max) {
            v = v.normalize().scale(max);
        }
        this.setDeltaMovement(v);
    }

    /** Schwebt in {@code radius} Blöcken Abstand und {@code height} Blöcken Höhe um das Ziel. */
    void hover(LivingEntity target, double radius, double height) {
        double a = this.tickCount * (this.isTrueForm() ? 0.022 : 0.016);
        Vec3 g = this.ground(target.position());
        Vec3 want = new Vec3(target.getX() + Math.cos(a) * radius, g.y + height + Math.sin(this.tickCount * 0.05) * 1.2,
                target.getZ() + Math.sin(a) * radius);
        // nicht zu weit vom Hof fort
        Vec3 c = this.center();
        Vec3 off = want.subtract(c);
        double flat = Math.sqrt(off.x * off.x + off.z * off.z);
        if (flat > 60.0) {
            want = new Vec3(c.x + off.x / flat * 60.0, want.y, c.z + off.z / flat * 60.0);
        }
        this.steer(want, 0.06, this.isAlmighty() ? 1.0 : this.isTrueForm() ? 0.85 : 0.65);
    }

    /** Hält die Füße am Boden (am Boden: jeden Takt nach der Bewegung). */
    void stick() {
        Vec3 g = this.ground(this.position());
        Vec3 v = this.getDeltaMovement();
        this.setDeltaMovement(v.x, Mth.clamp(g.y - this.getY(), -1.6, 1.6), v.z);
    }

    /** Schreitet mit {@code velocity} (waagrecht; sanft beschleunigt), nicht über den Rand seines Hofs hinaus. */
    void walk(Vec3 velocity) {
        Vec3 v = this.getDeltaMovement();
        Vec3 next = new Vec3(Mth.lerp(0.3, v.x, velocity.x), 0.0, Mth.lerp(0.3, v.z, velocity.z));
        Vec3 c = this.center();
        Vec3 at = this.position().add(next);
        double limit = this.court();
        double flat = DivineFx.flat(at, c);
        if (flat > limit) {
            Vec3 in = c.subtract(at).multiply(1.0, 0.0, 1.0).normalize();
            next = next.add(in.scale(flat - limit));
        }
        this.setDeltaMovement(next.x, 0.0, next.z);
        this.stick();
    }

    /** Am Boden auf das Ziel zu (bis auf {@code reach} Blöcke), dabei leicht seitwärts; der Blick bleibt beim Ziel. */
    void stalk(LivingEntity target, double reach, double speed) {
        Vec3 to = target.position().subtract(this.position()).multiply(1.0, 0.0, 1.0);
        double d = to.length();
        Vec3 dir = d < 1.0e-3 ? this.forward() : to.scale(1.0 / d);
        double along = d > reach + 1.0 ? speed : d < reach - 2.5 ? -speed * 0.45 : 0.0;
        Vec3 side = new Vec3(-dir.z, 0.0, dir.x).scale(Math.sin(this.tickCount * 0.035) * speed * 0.35);
        this.walk(dir.scale(along).add(side));
        this.face(target.position(), 14.0f);
    }

    void face(Vec3 at, float step) {
        this.turnTo((float) DivineFx.yaw(this.position(), at), step);
    }

    void turnTo(float yaw, float step) {
        float next = Mth.approachDegrees(this.getYRot(), yaw, step);
        this.setYRot(next);
        this.yBodyRot = next;
        this.yHeadRot = next;
    }

    /** Waagrecht nach vorn. */
    Vec3 forward() {
        return DivineFx.dir(this.getYRot());
    }

    /** Waagrecht nach rechts (aus seiner Sicht). */
    Vec3 right() {
        float yaw = this.getYRot() * Mth.DEG_TO_RAD;
        return new Vec3(-Mth.cos(yaw), 0.0, -Mth.sin(yaw));
    }

    /** Eine Stelle an seinem Körper (rechts, hoch, vor – in Blöcken bei normaler Größe). */
    Vec3 local(double right, double up, double fwd) {
        double s = this.getScale();
        return this.position().add(this.right().scale(right * s)).add(0.0, up * s, 0.0).add(this.forward().scale(fwd * s));
    }

    private static final org.joml.Vector3f BROW = new org.joml.Vector3f(0.0f, -3.9f, -4.0f);

    /** Wo eine Stelle an einem Knochen in diesem Augenblick seiner Bewegung wirklich ist (seit 2.0). */
    private Vec3 body(String bone, org.joml.Vector3f point) {
        Vec3 v = CreatorBody.at(CreatorBody.clip(this.attack, this.isTrueForm()), this.grounded, this.attackTick, bone, point);
        return this.local(v.x, v.y, v.z);
    }

    /** Die Spitze dessen, was er in der Rechten führt: des Speers, am Boden der Klinge. */
    Vec3 scepterTip() {
        return this.body("weapon_r", this.grounded && this.attack != Attack.SPEAR_WHIRL ? CreatorBody.BLADE_TIP : CreatorBody.SPEAR_TIP);
    }

    /** Die offene Linke (über ihr schwebt die Weltkugel). */
    Vec3 orbHand() {
        return this.body("weapon_l", CreatorBody.PALM);
    }

    /** Seine Augen. */
    Vec3 eyes() {
        return this.body("head", BROW);
    }

    /** Der Boden unter einer Stelle (bis 48 Blöcke tief; sonst die Höhe der Mitte). */
    Vec3 ground(Vec3 at) {
        BlockHitResult hit = this.level().clip(new ClipContext(at.add(0.0, 3.0, 0.0), at.add(0.0, -48.0, 0.0), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, this));
        if (hit.getType() == HitResult.Type.BLOCK) {
            return hit.getLocation();
        }
        double y = this.center != null ? this.center.y : at.y;
        return new Vec3(at.x, y, at.z);
    }

    void sound(ServerLevel level, SoundEvent sound, float volume, float pitch) {
        level.playSound(null, this.getX(), this.getY() + 3.0, this.getZ(), sound, SoundSource.HOSTILE, volume, DivineFx.soft(pitch));
    }

    /** Eine Zeile Schrollis, für alle im Hof (im Chat, golden), dazu ein Chorakkord. */
    void say(ServerLevel level, String line) {
        Component text = Component.empty()
                .append(Component.translatable("boss.kingdomsatwar.schrolli.speaker").withColor(this.isEternal() ? 0x8CE4FF : this.isAlmighty() ? 0xFF9A3A
                        : this.isTrueForm() ? 0xD8A8FF : 0xFFD24A)
                        .withStyle(ChatFormatting.BOLD))
                .append(Component.literal(" "))
                .append(Component.translatable("entity.kingdomsatwar.schrolli.line." + line).withColor(0xFFF2C4).withStyle(ChatFormatting.ITALIC));
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(this) < 160.0 * 160.0) {
                player.sendSystemMessage(text);
            }
        }
        this.sound(level, ModSounds.SCHROLLI_VOICE.get(), 4.0f, this.isEternal() ? 0.58f : this.isAlmighty() ? 0.7f : this.isTrueForm() ? 0.8f : 1.0f);
    }

    /** Beim ersten Mal ein paar Worte (Landung, Weltenklinge, Trugbilder). */
    void sayOnce(ServerLevel level, String line) {
        if (this.real() && this.saidOnce.add(line)) {
            this.say(level, line);
        }
    }

    /** Groß auf den Bildschirm aller im Hof. */
    void announce(ServerLevel level, Component title, @Nullable Component subtitle, int stay) {
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(this) < 160.0 * 160.0) {
                player.connection.send(new ClientboundSetTitlesAnimationPacket(8, stay, 20));
                player.connection.send(new ClientboundSetTitleTextPacket(title));
                if (subtitle != null) {
                    player.connection.send(new ClientboundSetSubtitleTextPacket(subtitle));
                }
            }
        }
    }

    /** Eine Zeile über der Schnellleiste für alle im Hof. */
    void tell(ServerLevel level, Component message) {
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(this) < 160.0 * 160.0) {
                player.sendOverlayMessage(message);
            }
        }
    }

    // ------------------------------------------------------------------ Erscheinen, Aufsteigen, Gehen, Taumeln

    /**
     * Erscheinen: In einer Säule aus Licht schwebt er aus dem Himmel herab, entfaltet die Schwingen, hebt das Zepter und
     * spricht. Die Leiste füllt sich dabei.
     */
    private void tickAwaken(ServerLevel level) {
        int t = ++this.attackTick;
        Vec3 c = this.center();
        if (t == 1) {
            this.setPos(c.x, c.y + 44.0, c.z);
            this.sound(level, ModSounds.SCHROLLI_AWAKEN.get(), 6.0f, 1.0f);
            DivineFx.fx(level, SpellFxEntity.Kind.PILLAR, c, DivineFx.HOLY, AWAKEN_LAND + 10, 4.0f).param(70.0f).spawn();
            DivineFx.fx(level, SpellFxEntity.Kind.CIRCLE, c.add(0.0, 0.05, 0.0), DivineFx.GOLD, AWAKEN_LAND, 7.0f).spawn();
            this.say(level, "awaken");
        }
        if (t <= AWAKEN_LAND) {
            float k = t / (float) AWAKEN_LAND;
            float ease = 1.0f - (1.0f - k) * (1.0f - k) * (1.0f - k);
            double y = Mth.lerp(ease, c.y + 44.0, c.y + 9.0);
            this.setPos(c.x, y, c.z);
            this.setDeltaMovement(Vec3.ZERO);
            this.setYRot(this.getYRot() + (1.0f - k) * 6.0f);
            this.yBodyRot = this.getYRot();
            if (t % 2 == 0) {
                DivineFx.gather(level, this.position().add(0.0, 3.0, 0.0), 6.0, 4);
            }
        }
        this.bossBar.setProgress(Mth.clamp((t - 20) / 100.0f, 0.0f, 1.0f));
        if (t == AWAKEN_LAND) {
            this.sound(level, ModSounds.SCHROLLI_BLAST.get(), 5.0f, 0.7f);
            DivineFx.flash(level, this.position().add(0.0, 4.0, 0.0), DivineFx.WHITE);
            DivineFx.sparks(level, this.position().add(0.0, 4.0, 0.0), 120, 3.0, 0.2);
            DivineFx.fx(level, SpellFxEntity.Kind.SHOCKWAVE, c.add(0.0, 0.1, 0.0), DivineFx.GOLD, 40, 2.0f).param(1.0f).spawn();
            this.say(level, "creator");
            this.announce(level, Component.translatable("boss.kingdomsatwar.schrolli").withColor(0xFFD24A).withStyle(ChatFormatting.BOLD),
                    Component.translatable("boss.kingdomsatwar.schrolli.title").withColor(0xFFF2C4), 70);
        }
        Player nearest = level.getNearestPlayer(this, 80.0);
        if (nearest != null && t > 60) {
            this.face(nearest.position(), 6.0f);
        }
        if (t >= AWAKEN_TICKS) {
            this.bossBar.setProgress(1.0f);
            this.begin(Attack.NONE);
            this.cooldown = 20;
        }
    }

    /**
     * Statt zu sterben: Aufstieg in die Wahre Gestalt. Er steigt empor, Licht strömt in ihn, seine Gestalt zerbricht in
     * einem Blitz – aus dem Licht tritt die Wahre Gestalt: größer, das Gewand ein Weltall, die Räder voller Augen. Ihre
     * Leiste füllt sich, dann rollt eine Welle über den Hof (springen!).
     */
    private void tickAscend(ServerLevel level) {
        int t = ++this.attackTick;
        Vec3 c = this.center();
        if (t == 1) {
            this.sound(level, ModSounds.SCHROLLI_ASCEND.get(), 6.0f, 1.0f);
            this.say(level, "shattered");
            this.discardMinions(level);
            this.setFlag(FLAG_HALO, false);
            this.setFlag(FLAG_ORB, false);
        }
        if (t < ASCEND_SHATTER) {
            this.steer(new Vec3(c.x, c.y + 18.0, c.z), 0.05, 0.3);
            if (t % 2 == 0) {
                DivineFx.gather(level, this.position().add(0.0, 3.0, 0.0), 9.0, 6);
            }
            if (t % 10 == 0) {
                DivineFx.flash(level, this.position().add(0.0, 3.0 + this.random.nextDouble() * 2.0, 0.0), DivineFx.HOLY);
                level.sendParticles(ParticleTypes.END_ROD, this.getX(), this.getY(0.5), this.getZ(), 30, 1.2, 1.6, 1.2, 0.15);
            }
        } else {
            this.setDeltaMovement(this.getDeltaMovement().scale(0.5));
        }
        if (t == ASCEND_SHATTER) {
            // die Gestalt zerbricht in Licht: an ihrer Stelle eine kleine Sonne
            this.setFlag(FLAG_HIDDEN, true);
            Vec3 heart = this.position().add(0.0, 3.0, 0.0);
            DivineFx.flash(level, heart, DivineFx.WHITE);
            DivineFx.sparks(level, heart, 300, 4.0, 0.4);
            level.sendParticles(ParticleTypes.END_ROD, heart.x, heart.y, heart.z, 200, 2.0, 2.0, 2.0, 0.5);
            this.sound(level, ModSounds.SCHROLLI_BLAST.get(), 6.0f, 0.6f);
            this.sun = DivineShotEntity.sun(level, this, heart, 1.4f);
        }

        if (t == ASCEND_SHIFT - 3) {
            this.raiseStage(level, io.github.sirschrolli.kingdomsatwar.arena.CreatorStages.Stage.FIRMAMENT);
        }
        if (t == ASCEND_SHIFT) {
            // im weißen Licht zerbricht der Hof – man steht auf dem Firmament
            this.shiftArena(level, io.github.sirschrolli.kingdomsatwar.arena.CreatorStages.Stage.FIRMAMENT, 18.0);
        }
        if (t > ASCEND_SHATTER && t < ASCEND_REVEAL) {
            if (this.sun != null) {
                this.sun.setVisualScale(1.4f + (t - ASCEND_SHATTER) / (float) (ASCEND_REVEAL - ASCEND_SHATTER) * 2.4f);
            }
            if (t % 2 == 0) {
                DivineFx.gather(level, this.position().add(0.0, 3.0, 0.0), 14.0, 10);
            }
        }
        if (t == ASCEND_REVEAL) {
            if (this.sun != null) {
                this.sun.discard();
                this.sun = null;
            }
            this.becomeTrue();
            this.setHealth(1.0f);
            this.setFlag(FLAG_HIDDEN, false);
            Vec3 heart = this.position().add(0.0, 3.5, 0.0);
            DivineFx.flash(level, heart, DivineFx.COSMIC);
            DivineFx.flash(level, heart, DivineFx.WHITE);
            level.sendParticles(ParticleTypes.REVERSE_PORTAL, heart.x, heart.y, heart.z, 200, 3.0, 3.0, 3.0, 0.4);
            this.sound(level, ModSounds.SCHROLLI_SUPERNOVA.get(), 5.0f, 1.2f);
            this.say(level, "true_face");
            this.announce(level, Component.translatable("entity.kingdomsatwar.schrolli.true_title").withColor(0xD8A8FF).withStyle(ChatFormatting.BOLD),
                    Component.translatable("boss.kingdomsatwar.schrolli_true.title").withColor(0xA8E8FF), 80);
        }
        if (t > ASCEND_REVEAL && t <= ASCEND_FILLED) {
            float k = (t - ASCEND_REVEAL) / (float) (ASCEND_FILLED - ASCEND_REVEAL);
            this.setHealth(Math.max(1.0f, this.getMaxHealth() * k));
            if (t % 3 == 0) {
                DivineFx.gather(level, this.position().add(0.0, 4.0, 0.0), 10.0, 5);
            }
        }
        if (t == ASCEND_BLAST) {
            this.setHealth(this.getMaxHealth());
            this.sound(level, ModSounds.SCHROLLI_IMPACT.get(), 6.0f, 0.6f);
            Vec3 g = this.ground(this.position());
            SpellFxEntity wave = DivineFx.fx(level, SpellFxEntity.Kind.SHOCKWAVE, g.add(0.0, 0.1, 0.0), DivineFx.COSMIC, 50, 2.0f).param(0.9f);
            Set<UUID> hit = new HashSet<>();
            wave.onTick(fx -> SchrolliAttacks.ringHits(this, level, fx, g.y, 14.0f, false, hit)).spawn();
            DivineFx.flash(level, g.add(0.0, 1.0, 0.0), DivineFx.COSMIC);
        }
        Player nearest = level.getNearestPlayer(this, 96.0);
        if (nearest != null && t > ASCEND_REVEAL) {
            this.face(nearest.position(), 8.0f);
        }
        if (t >= ASCEND_TICKS) {
            this.begin(Attack.NONE);
            this.cooldown = 16;
        }
    }

    /** Kämpft er in der Schöpfung, an einem Abbild des Altars? Nur dort wechselt die Bühne. */
    private boolean standsInCreation(ServerLevel level) {
        return this.altar != null && io.github.sirschrolli.kingdomsatwar.arena.BossArenaKind.isArena(level)
                && level.getBlockEntity(this.altar) instanceof CreatorAltarBlockEntity be && be.isArenaReplica();
    }

    /** Die nächste Bühne beginnt zu entstehen. */
    private void raiseStage(ServerLevel level, io.github.sirschrolli.kingdomsatwar.arena.CreatorStages.Stage stage) {
        if (this.standsInCreation(level)) {
            this.building = io.github.sirschrolli.kingdomsatwar.arena.CreatorStages.begin(level, BlockPos.containing(this.center()), stage, this.altar);
        }
    }

    /**
     * Der Hof wechselt (im weißen Licht, seit 0.78): Nur in der Schöpfung, an einem Abbild des Altars, wird die neue Bühne
     * gebaut (siehe CreatorStages); alle Gegner stehen danach am Rand der neuen Bühne, den Blick zur Mitte, und er schwebt
     * {@code height} Blöcke über ihrer Mitte. Gibt zurück, ob die Bühne gewechselt hat.
     */
    boolean shiftArena(ServerLevel level, io.github.sirschrolli.kingdomsatwar.arena.CreatorStages.Stage stage, double height) {
        Vec3 c = this.center();
        BlockPos middle = BlockPos.containing(c);
        List<LivingEntity> moved = new ArrayList<>(this.enemies(level));
        boolean changed = false;
        if (this.standsInCreation(level)) {
            if (this.building == null) {
                this.raiseStage(level, stage);
            }
            // wo gleich alle stehen, muss der Boden da sein; der Rest folgt in den nächsten Ticks
            this.building.stepWithin(46.0);
            this.courtLife.shift(stage.ordinal() + 1);
            changed = true;
        }
        this.setPos(c.x, c.y + height, c.z);
        this.setDeltaMovement(Vec3.ZERO);
        if (this.sun != null) {
            this.sun.setPos(c.x, c.y + height + 3.0, c.z);
        }
        if (changed) {
            List<Vec3> spots = io.github.sirschrolli.kingdomsatwar.arena.BossArenaBuilder.spawnPoints(level, middle,
                    io.github.sirschrolli.kingdomsatwar.arena.BossArenaKind.CREATOR, Math.max(1, moved.size()));
            for (int i = 0; i < moved.size(); i++) {
                LivingEntity e = moved.get(i);
                Vec3 spot = spots.get(i % spots.size());
                float yaw = (float) DivineFx.yaw(spot, c);
                e.teleportTo(level, spot.x, spot.y, spot.z, Set.of(), yaw, 0.0f, true);
                e.setDeltaMovement(Vec3.ZERO);
                e.resetFallDistance();
                e.needsSync = true;
            }
        }
        return changed;
    }

    /**
     * Der Weg zum Allmächtigen (seit 0.78): Er schwebt empor, über ihm öffnet sich ein Schwarzes Loch und verschlingt alles
     * Licht – zuletzt ihn selbst. Gleißendes Licht hüllt alles ein, in ihm wird der Hof zum Herzen der Sonne; aus einer
     * Sonne tritt der Allmächtige hervor, die dritte Leiste füllt sich, und eine Flammenwelle rollt über das Herz der Sonne
     * (springen!).
     */
    private void tickTranscend(ServerLevel level) {
        int t = ++this.attackTick;
        Vec3 c = this.center();
        Vec3 hole = c.add(0.0, 30.0, 0.0);
        if (t == 1) {
            this.sound(level, ModSounds.SCHROLLI_ASCEND.get(), 6.0f, 0.6f);
            this.say(level, "transcend");
            this.discardMinions(level);
            this.setFlag(FLAG_HALO, false);
            this.setFlag(FLAG_ORB, false);
            this.markFx = DivineFx.fx(level, SpellFxEntity.Kind.VORTEX, hole, DivineFx.COSMIC, TRANSCEND_COLLAPSE + 8, 2.0f).spawn();
        }
        if (t < TRANSCEND_COLLAPSE) {
            float k = t / (float) TRANSCEND_COLLAPSE;
            this.steer(c.add(0.0, 20.0 + 8.0 * k, 0.0), 0.05, 0.35);
            if (this.markFx != null && !this.markFx.isRemoved()) {
                this.markFx.setSize(2.0f + 10.0f * k * k);
            }
            if (t % 2 == 0) {
                // das Licht des Hofs strömt hinauf in das Loch
                DivineFx.gather(level, hole, 18.0 + 10.0 * k, 10);
                level.sendParticles(ParticleTypes.REVERSE_PORTAL, hole.x, hole.y, hole.z, 20, 6.0, 3.0, 6.0, 0.2);
            }
            if (t % 20 == 0) {
                this.sound(level, ModSounds.SCHROLLI_CHARGE.get(), 4.0f, 0.4f + k * 0.4f);
                DivineFx.fx(level, SpellFxEntity.Kind.CIRCLE, this.ground(c).add(0.0, 0.06, 0.0), DivineFx.COSMIC, 20, 38.0f).spawn();
            }
            // der Sog: wer im Hof ist, wird sanft zur Mitte gezogen (ohne Schaden)
            if (t > 40 && t % 2 == 0) {
                for (LivingEntity e : this.enemies(level)) {
                    Vec3 to = c.subtract(e.position()).multiply(1.0, 0.0, 1.0);
                    if (to.lengthSqr() > 9.0) {
                        Vec3 pull = to.normalize().scale(0.006 * (t - 40));
                        e.push(pull.x, 0.0, pull.z);
                        e.needsSync = true;
                    }
                }
            }
        }
        if (t == TRANSCEND_COLLAPSE) {
            // das Loch verschlingt ihn – ein Blitz, dann nur noch Licht
            this.setFlag(FLAG_HIDDEN, true);
            DivineFx.flash(level, this.position().add(0.0, 4.0, 0.0), DivineFx.COSMIC);
            DivineFx.flash(level, hole, DivineFx.WHITE);
            DivineFx.sparks(level, hole, 300, 6.0, 0.6);
            this.sound(level, ModSounds.SCHROLLI_SUPERNOVA.get(), 7.0f, 0.5f);
            if (this.markFx != null && !this.markFx.isRemoved()) {
                this.markFx.discard();
            }
            this.markFx = null;
        }
        if (t == TRANSCEND_SHIFT - 3) {
            this.raiseStage(level, io.github.sirschrolli.kingdomsatwar.arena.CreatorStages.Stage.SUN_HEART);
        }
        if (t == TRANSCEND_SHIFT) {
            this.shiftArena(level, io.github.sirschrolli.kingdomsatwar.arena.CreatorStages.Stage.SUN_HEART, 16.0);
            this.sun = DivineShotEntity.sun(level, this, this.position().add(0.0, 4.0, 0.0), 0.8f);
        }
        if (t > TRANSCEND_SHIFT && t < TRANSCEND_REVEAL) {
            float k = (t - TRANSCEND_SHIFT) / (float) (TRANSCEND_REVEAL - TRANSCEND_SHIFT);
            if (this.sun != null) {
                this.sun.setVisualScale(0.8f + k * 4.4f);
            }
            this.setDeltaMovement(Vec3.ZERO);
            if (t % 2 == 0) {
                DivineFx.gather(level, this.position().add(0.0, 4.0, 0.0), 16.0, 10);
            }
            if (t % 12 == 0) {
                DivineFx.flash(level, this.position().add(0.0, 4.0, 0.0), DivineFx.EMBER);
            }
        }
        if (t == TRANSCEND_REVEAL) {
            if (this.sun != null) {
                this.sun.discard();
                this.sun = null;
            }
            this.becomeAlmighty();
            this.setHealth(1.0f);
            this.setFlag(FLAG_HIDDEN, false);
            Vec3 heart = this.position().add(0.0, 4.0, 0.0);
            DivineFx.flash(level, heart, DivineFx.EMBER);
            DivineFx.flash(level, heart, DivineFx.GOLD);
            DivineFx.flash(level, heart, DivineFx.WHITE);
            DivineFx.sparks(level, heart, 400, 5.0, 0.5);
            level.sendParticles(ParticleTypes.FLAME, heart.x, heart.y, heart.z, 160, 3.0, 3.0, 3.0, 0.25);
            this.sound(level, ModSounds.SCHROLLI_SUPERNOVA.get(), 7.0f, 1.3f);
            this.say(level, "almighty");
            this.announce(level, Component.translatable("boss.kingdomsatwar.schrolli_almighty").withColor(0xFF9A3A).withStyle(ChatFormatting.BOLD),
                    Component.translatable("boss.kingdomsatwar.schrolli_almighty.title").withColor(0xFFE8A0), 90);
        }
        if (t > TRANSCEND_REVEAL && t <= TRANSCEND_FILLED) {
            float k = (t - TRANSCEND_REVEAL) / (float) (TRANSCEND_FILLED - TRANSCEND_REVEAL);
            this.setHealth(Math.max(1.0f, this.getMaxHealth() * k));
            if (t % 3 == 0) {
                DivineFx.gather(level, this.position().add(0.0, 5.0, 0.0), 12.0, 6);
            }
        }
        if (t == TRANSCEND_BLAST) {
            this.setHealth(this.getMaxHealth());
            this.sound(level, ModSounds.SCHROLLI_IMPACT.get(), 7.0f, 0.5f);
            Vec3 g = this.ground(this.position());
            Set<UUID> hit = new HashSet<>();
            SpellFxEntity wave = DivineFx.fx(level, SpellFxEntity.Kind.SHOCKWAVE, g.add(0.0, 0.1, 0.0), DivineFx.EMBER, 54, 2.0f).param(0.95f);
            wave.onTick(fx -> SchrolliAttacks.ringHits(this, level, fx, g.y, 16.0f, false, hit)).spawn();
            DivineFx.fx(level, SpellFxEntity.Kind.SHOCKWAVE, g.add(0.0, 0.15, 0.0), DivineFx.GOLD, 48, 1.4f).param(0.9f).spawn();
            DivineFx.flash(level, g.add(0.0, 1.0, 0.0), DivineFx.EMBER);
        }
        Player nearest = level.getNearestPlayer(this, 96.0);
        if (nearest != null && t > TRANSCEND_REVEAL) {
            this.face(nearest.position(), 8.0f);
        }
        if (t >= TRANSCEND_TICKS) {
            this.begin(Attack.NONE);
            this.cooldown = 14;
        }
    }

    /**
     * Die Entfesselung (seit 2.0): Risse aus Licht laufen über seinen Leib, er bäumt sich auf und zerspringt. Im weißen Licht vergeht das Herz der Sonne – dann ist da nur noch
     * das All, still und dunkel. Die Augen am Himmel öffnen sich, Sterne strömen zusammen, und das Sternenwesen breitet zwölf Schwingen aus (danach rollt ein Ring: springen!).
     */
    private void tickUnbind(ServerLevel level) {
        int t = ++this.attackTick;
        Vec3 c = this.center();
        if (t == 1) {
            this.sound(level, ModSounds.SCHROLLI_ASCEND.get(), 6.0f, 0.5f);
            this.say(level, "unbind");
            this.discardMinions(level);
            this.setFlag(FLAG_HALO, false);
            this.setFlag(FLAG_ORB, false);
        }
        if (t < UNBIND_BURST) {
            float k = t / (float) UNBIND_BURST;
            this.steer(c.add(0.0, 15.0 + 4.0 * k, 0.0), 0.05, 0.45);
            Vec3 heart = this.position().add(0.0, this.getBbHeight() * 0.55, 0.0);
            if (t % Math.max(2, 9 - t / 10) == 0) {
                // wieder bricht irgendwo Licht aus ihm hervor
                Vec3 at = heart.add((this.random.nextDouble() - 0.5) * 4.0, (this.random.nextDouble() - 0.5) * 7.0, (this.random.nextDouble() - 0.5) * 4.0);
                DivineFx.flash(level, at, this.random.nextBoolean() ? DivineFx.CYAN : DivineFx.WHITE);
                DivineFx.sparks(level, at, 16, 0.5, 0.3);
                this.sound(level, ModSounds.SCHROLLI_BLAST.get(), 1.6f + 2.0f * k, 1.2f - 0.5f * k);
            }
            if (t % 2 == 0) {
                DivineFx.gather(level, heart, 22.0 - 10.0 * k, 10);
            }
            if (t % 16 == 0) {
                SchrolliWonders.quake(level, this.ground(c), 0.3f + 0.6f * k, 16, 120.0);
            }
        }
        if (t == UNBIND_BURST) {
            Vec3 heart = this.position().add(0.0, this.getBbHeight() * 0.55, 0.0);
            this.setFlag(FLAG_HIDDEN, true);
            for (int i = 0; i < 6; i++) {
                DivineFx.flash(level, heart.add((this.random.nextDouble() - 0.5) * 5.0, (this.random.nextDouble() - 0.5) * 7.0, (this.random.nextDouble() - 0.5) * 5.0), i % 2 == 0 ? DivineFx.WHITE : DivineFx.CYAN);
            }
            DivineFx.sparks(level, heart, 500, 4.0, 1.1);
            this.sound(level, ModSounds.SCHROLLI_SUPERNOVA.get(), 8.0f, 0.45f);
        }
        if (t == UNBIND_SHIFT - 3) {
            this.raiseStage(level, io.github.sirschrolli.kingdomsatwar.arena.CreatorStages.Stage.COSMOS);
        }
        if (t == UNBIND_SHIFT) {
            this.shiftArena(level, io.github.sirschrolli.kingdomsatwar.arena.CreatorStages.Stage.COSMOS, 11.0);
        }
        if (t > UNBIND_SHIFT && t < UNBIND_REVEAL) {
            this.setDeltaMovement(Vec3.ZERO);
            Vec3 heart = this.position().add(0.0, 7.0, 0.0);
            if (t == UNBIND_CLEAR + 8) {
                // die Augen öffnen sich
                this.vista(level).stare(true);
                DivineFx.sound(level, c.add(0.0, 50.0, 0.0), ModSounds.SCHROLLI_GAZE.get(), 9.0f, 0.7f);
            }
            if (t > UNBIND_CLEAR && t % 2 == 0) {
                DivineFx.gather(level, heart, 30.0, 14);
            }
            if (t > UNBIND_CLEAR && t % 10 == 0) {
                this.sound(level, ModSounds.SCHROLLI_CHARGE.get(), 3.0f, 0.5f + (t - UNBIND_CLEAR) * 0.012f);
            }
        }
        if (t == UNBIND_REVEAL) {
            this.becomeEternal();
            this.setHealth(1.0f);
            this.setFlag(FLAG_HIDDEN, false);
            Vec3 heart = this.position().add(0.0, 7.0, 0.0);
            DivineFx.flash(level, heart, DivineFx.CYAN);
            DivineFx.flash(level, heart, DivineFx.WHITE);
            DivineFx.flash(level, heart.add(0.0, 3.0, 0.0), DivineFx.ROSE);
            DivineFx.sparks(level, heart, 400, 6.0, 0.7);
            this.sound(level, ModSounds.SCHROLLI_SUPERNOVA.get(), 8.0f, 1.0f);
            DivineFx.sound(level, c.add(0.0, 30.0, 0.0), ModSounds.SCHROLLI_SERPENT.get(), 9.0f, 0.8f);
            this.say(level, "eternal");
            this.announce(level, Component.translatable("boss.kingdomsatwar.schrolli_eternal").withColor(0x9CE8FF).withStyle(ChatFormatting.BOLD),
                    Component.translatable("boss.kingdomsatwar.schrolli_eternal.title").withColor(0xE8D0FF), 90);
        }
        if (t > UNBIND_REVEAL && t <= UNBIND_FILLED) {
            float k = (t - UNBIND_REVEAL) / (float) (UNBIND_FILLED - UNBIND_REVEAL);
            this.setHealth(Math.max(1.0f, this.getMaxHealth() * k));
            if (t % 3 == 0) {
                DivineFx.gather(level, this.position().add(0.0, 7.0, 0.0), 16.0, 8);
            }
        }
        if (t == UNBIND_BLAST) {
            this.setHealth(this.getMaxHealth());
            this.vista(level).stare(false);
            this.sound(level, ModSounds.SCHROLLI_IMPACT.get(), 8.0f, 0.45f);
            Vec3 g = this.ground(this.position());
            Set<UUID> hit = new HashSet<>();
            SpellFxEntity wave = DivineFx.fx(level, SpellFxEntity.Kind.SHOCKWAVE, g.add(0.0, 0.1, 0.0), DivineFx.CYAN, 60, 2.0f).param(1.05f);
            wave.onTick(fx -> SchrolliAttacks.ringHits(this, level, fx, g.y, 16.0f, false, hit)).spawn();
            DivineFx.fx(level, SpellFxEntity.Kind.SHOCKWAVE, g.add(0.0, 0.15, 0.0), DivineFx.ROSE, 52, 1.4f).param(1.0f).spawn();
            SchrolliWonders.quake(level, g, 1.4f, 18, 120.0);
            DivineFx.flash(level, g.add(0.0, 1.0, 0.0), DivineFx.CYAN);
        }
        Player nearest = level.getNearestPlayer(this, 96.0);
        if (nearest != null && t > UNBIND_REVEAL) {
            this.face(nearest.position(), 8.0f);
        }
        if (t >= UNBIND_TICKS) {
            this.begin(Attack.NONE);
            this.cooldown = 12;
        }
    }

    /** Niemand mehr da (außerhalb seines Hofs): Er steigt in einer Säule aus Licht empor und ist fort. */
    private void tickExit(ServerLevel level) {
        int t = ++this.attackTick;
        if (t == 1) {
            this.sound(level, ModSounds.SCHROLLI_ASCEND.get(), 4.0f, 1.4f);
            DivineFx.fx(level, SpellFxEntity.Kind.PILLAR, this.ground(this.position()), DivineFx.HOLY, 60, 3.0f).param(70.0f).spawn();
        }
        this.setDeltaMovement(0.0, 0.25 + t * 0.02, 0.0);
        if (t >= Attack.EXIT.duration) {
            DivineFx.flash(level, this.position().add(0.0, 3.0, 0.0), DivineFx.WHITE);
            this.discardMinions(level);
            if (this.altar != null && level.getBlockEntity(this.altar) instanceof CreatorAltarBlockEntity altarBe && altarBe.owns(this)) {
                altarBe.onSchrolliLeft(level);
            }
            this.discard();
        }
    }

    /** Die Neuschöpfung wurde unterbrochen: er stürzt zu Boden, kniet und ist verwundbarer. */
    private void tickStunned(ServerLevel level) {
        int t = ++this.attackTick;
        Vec3 g = this.ground(this.position());
        if (t == 1) {
            this.setFlag(FLAG_STUN, true);
            this.sound(level, ModSounds.SCHROLLI_STUN.get(), 5.0f, 1.0f);
            this.say(level, "impossible");
            this.tell(level, Component.translatable("entity.kingdomsatwar.schrolli.stunned").withColor(0xFFD24A));
        }
        if (this.getY() > g.y + 0.2) {
            this.setDeltaMovement(0.0, -Math.min(1.2, 0.2 + t * 0.06), 0.0);
        } else {
            this.setDeltaMovement(Vec3.ZERO);
            this.setPos(this.getX(), g.y, this.getZ());
        }
        if (t % 6 == 0) {
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, this.getX(), this.getY(0.6), this.getZ(), 6, 1.0, 1.0, 1.0, 0.1);
        }
        if (t >= Attack.STUNNED.duration) {
            this.setFlag(FLAG_STUN, false);
            this.endArt();
        }
    }

    void discardMinions(ServerLevel level) {
        this.dispel(level);
        for (UUID id : this.minions) {
            if (level.getEntity(id) instanceof SeraphlingEntity s) {
                s.vanish(level);
            }
        }
        this.minions.clear();
        for (DivineShotEntity shot : level.getEntitiesOfClass(DivineShotEntity.class, this.getBoundingBox().inflate(ARENA_RADIUS),
                s -> s.getOwner() == this)) {
            shot.discard();
        }
        for (LivingEntity e : this.enemies(level)) {
            if (TimeFreeze.isFrozen(e)) {
                TimeFreeze.unfreeze(e);
            }
        }
    }

    // ------------------------------------------------------------------ Tod

    @Override
    protected @Nullable SoundEvent getDeathSound() {
        return null;
    }

    /**
     * Beim ersten tödlichen Treffer stirbt er nicht: er steigt in die Wahre Gestalt auf; beim zweiten wird er zum
     * Allmächtigen (seit 0.78) – nicht bei Schaden, der jede Unverwundbarkeit durchschlägt, etwa /kill. Erst beim dritten
     * Mal vergeht er wirklich.
     */
    @Override
    public void die(DamageSource source) {
        if (!source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && this.level() instanceof ServerLevel && !this.isRemoved()
                && (!this.ascended || !this.transcended || !this.unbound)) {
            Attack next = !this.ascended ? Attack.ASCEND : !this.transcended ? Attack.TRANSCEND : Attack.UNBIND;
            this.ascended = true;
            this.transcended = next != Attack.ASCEND;
            this.unbound = next == Attack.UNBIND;
            this.setHealth(1.0f);
            this.deathTime = 0;
            this.clearArtState();
            this.begin(next);
            return;
        }
        // wer ihn zuletzt traf: für die Beute (Kristalle beim ersten eigenen Sieg, siehe BossLoot)
        Player lastPlayer = this.getLastHurtByPlayer();
        this.victor = lastPlayer != null ? lastPlayer.getUUID() : null;
        super.die(source);
        if (this.level() instanceof ServerLevel level) {
            this.clearArtState();
            this.discardMinions(level);
            this.sound(level, ModSounds.SCHROLLI_DEATH.get(), 6.0f, 1.0f);
            this.say(level, "defeated");
            this.bossBar.setProgress(0.0f);
            if (this.altar != null && level.getBlockEntity(this.altar) instanceof CreatorAltarBlockEntity altarBe && altarBe.owns(this)) {
                altarBe.onSchrolliDefeated(level);
            }
        }
    }

    /**
     * Er vergeht: Risse aus Licht brechen aus ihm, die Räder lösen sich, er sinkt langsam herab und spricht ein letztes
     * Mal; dann steigt eine Säule aus Licht in den Himmel, ein gleißender Blitz – und er ist fort. Seine Beute liegt vor
     * dem Thron.
     */
    @Override
    protected void tickDeath() {
        this.deathTime++;
        this.setDeltaMovement(0.0, this.deathTime < 200 ? -0.02 : 0.0, 0.0);
        if (!(this.level() instanceof ServerLevel level)) {
            return;
        }
        int t = this.deathTime;
        Vec3 heart = this.position().add(0.0, this.getBbHeight() * 0.55, 0.0);
        if (t % 8 == 0) {
            Vec3 at = heart.add((this.random.nextDouble() - 0.5) * 3.0, (this.random.nextDouble() - 0.5) * 4.0, (this.random.nextDouble() - 0.5) * 3.0);
            DivineFx.flash(level, at, this.isEternal() ? DivineFx.CYAN : this.isAlmighty() ? DivineFx.EMBER : this.isTrueForm() ? DivineFx.COSMIC : DivineFx.HOLY);
            DivineFx.sparks(level, at, 20, 0.5, 0.15);
            this.sound(level, ModSounds.SCHROLLI_BLAST.get(), 1.5f + t / 100.0f, 1.4f - t / 400.0f);
        }
        if (t % 3 == 0) {
            level.sendParticles(ParticleTypes.END_ROD, heart.x, heart.y, heart.z, 4 + t / 20, 1.2, 1.8, 1.2, 0.1 + t * 0.001);
        }
        if (t == 120) {
            this.say(level, "farewell");
        }
        if (t == 200) {
            DivineFx.fx(level, SpellFxEntity.Kind.PILLAR, this.ground(this.position()), DivineFx.WHITE, 60, 5.0f).param(160.0f).spawn();
            this.sound(level, ModSounds.SCHROLLI_ASCEND.get(), 6.0f, 0.8f);
        }
        if (t > 200 && t % 2 == 0) {
            DivineFx.gather(level, heart, 10.0, 12);
        }
        if (t == DEATH_TICKS - 16) {
            DivineFx.flash(level, heart, DivineFx.WHITE);
            DivineFx.flash(level, heart, DivineFx.GOLD);
            DivineFx.sparks(level, heart, 400, 5.0, 0.6);
            level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, heart.x, heart.y, heart.z, 160, 2.0, 2.0, 2.0, 0.6);
            this.sound(level, ModSounds.SCHROLLI_SUPERNOVA.get(), 6.0f, 1.4f);
            DivineFx.fx(level, SpellFxEntity.Kind.SHOCKWAVE, this.ground(this.position()).add(0.0, 0.1, 0.0), DivineFx.WHITE, 50, 2.0f)
                    .param(1.4f).spawn();
            this.dropTreasure(level);
            Godslayer.grantAround(level, this.center(), 160.0);
        }
        if (t >= DEATH_TICKS && !this.isRemoved()) {
            this.remove(Entity.RemovalReason.KILLED);
        }
    }

    /** Wo seine Beute landet: vor dem Thron (am Altar) oder unter ihm. */
    private Vec3 lootSpot(ServerLevel level) {
        if (this.altar != null && level.getBlockEntity(this.altar) instanceof CreatorAltarBlockEntity altarBe) {
            return Vec3.atBottomCenterOf(altarBe.arenaLootSpot()).add(0.0, 0.2, 0.0);
        }
        return this.ground(this.position()).add(0.0, 0.5, 0.0);
    }

    private void dropTreasure(ServerLevel level) {
        Vec3 spot = this.lootSpot(level);
        ResourceKey<LootTable> key = this.getType().getDefaultLootTable().orElse(null);
        if (key != null) {
            ServerPlayer victor = this.victor != null ? level.getServer().getPlayerList().getPlayer(this.victor) : null;
            LootParams params = new LootParams.Builder(level)
                    .withParameter(LootContextParams.THIS_ENTITY, this)
                    .withParameter(LootContextParams.ORIGIN, spot)
                    .withParameter(LootContextParams.DAMAGE_SOURCE, this.getLastDamageSource() != null ? this.getLastDamageSource()
                            : this.damageSources().generic())
                    .withOptionalParameter(LootContextParams.LAST_DAMAGE_PLAYER, victor)
                    .create(LootContextParamSets.ENTITY);
            for (ItemStack stack : level.getServer().reloadableRegistries().getLootTable(key).getRandomItems(params)) {
                ItemEntity item = new ItemEntity(level, spot.x + (this.random.nextDouble() - 0.5) * 2.0, spot.y, spot.z + (this.random.nextDouble() - 0.5) * 2.0,
                        stack);
                item.setDeltaMovement(0.0, 0.25, 0.0);
                item.setUnlimitedLifetime();
                level.addFreshEntity(item);
            }
        }
        // jedem, der dabei war, ein Stück seiner Rüstung oder seiner Waffen, das er noch nicht hat
        io.github.sirschrolli.kingdomsatwar.creator.CreatorTrophies.award(level, this.center(), spot, 160.0);
        net.minecraft.world.entity.ExperienceOrb.award(level, spot, XP_REWARD);
        level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, spot.x, spot.y + 1.0, spot.z, 80, 1.0, 1.5, 1.0, 0.4);
        Component message = Component.translatable("message.kingdomsatwar.schrolli.defeated").withColor(0xFFD24A);
        for (ServerPlayer player : level.getServer().getPlayerList().getPlayers()) {
            player.sendSystemMessage(message);
        }
    }

    @Override
    protected boolean shouldDropLoot(ServerLevel level) {
        return false;
    }

    @Override
    public void remove(Entity.RemovalReason reason) {
        if (this.level() instanceof ServerLevel level) {
            this.clearArtState();
            this.courtLife.end();
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(ARENA_RADIUS), TimeFreeze::isFrozen)) {
                TimeFreeze.unfreeze(e);
            }
        }
        super.remove(reason);
        this.bossBar.removeAllPlayers();
    }

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason,
            @Nullable SpawnGroupData data) {
        SpawnGroupData out = super.finalizeSpawn(level, difficulty, reason, data);
        if (reason == EntitySpawnReason.SPAWN_ITEM_USE || reason == EntitySpawnReason.COMMAND) {
            // aus dem Ei oder per Befehl: hier ist sein Hof
            this.center = this.position();
            this.awaken();
        }
        return out;
    }

    // ------------------------------------------------------------------ Speichern und Klänge

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        if (this.altar != null) {
            output.putLong("Altar", this.altar.asLong());
        }
        if (this.center != null) {
            output.store("Center", Vec3.CODEC, this.center);
        }
        output.putBoolean("Ascended", this.ascended || this.attack == Attack.ASCEND);
        output.putBoolean("TrueForm", this.isTrueForm() || this.attack == Attack.ASCEND);
        output.putBoolean("Transcended", this.transcended || this.attack == Attack.TRANSCEND);
        output.putBoolean("Almighty", this.isAlmighty() || this.attack == Attack.TRANSCEND);
        output.putBoolean("Unbound", this.unbound || this.attack == Attack.UNBIND);
        output.putBoolean("Eternal", this.isEternal() || this.attack == Attack.UNBIND);
        output.putBoolean("SerpentDone", this.serpentDone);
        output.putBoolean("OrbitDone", this.orbitDone);
        output.putBoolean("SolarDone", this.solarDone);
        output.putBoolean("SolarDone2", this.solarDone2);
        output.putBoolean("NovaDone", this.novaDone);
        output.putBoolean("ApocalypseDone", this.apocalypseDone);
        output.putBoolean("RecreationDone", this.recreationDone);
        output.putBoolean("Grounded", this.grounded && this.attack != Attack.DESCEND);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.altar = input.getLong("Altar").map(BlockPos::of).orElse(null);
        this.center = input.read("Center", Vec3.CODEC).orElse(null);
        this.ascended = input.getBooleanOr("Ascended", false);
        this.novaDone = input.getBooleanOr("NovaDone", false);
        this.apocalypseDone = input.getBooleanOr("ApocalypseDone", false);
        this.recreationDone = input.getBooleanOr("RecreationDone", false);
        if (input.getBooleanOr("Grounded", false)) {
            this.setGrounded(true);
        }
        this.transcended = input.getBooleanOr("Transcended", false);
        this.unbound = input.getBooleanOr("Unbound", false);
        this.serpentDone = input.getBooleanOr("SerpentDone", false);
        this.orbitDone = input.getBooleanOr("OrbitDone", false);
        this.solarDone = input.getBooleanOr("SolarDone", false);
        this.solarDone2 = input.getBooleanOr("SolarDone2", false);
        if (input.getBooleanOr("TrueForm", false)) {
            this.becomeTrue();
            this.setHealth(Math.max(this.getHealth(), 1.0f));
        }
        if (input.getBooleanOr("Almighty", false)) {
            this.becomeAlmighty();
            this.setHealth(Math.max(this.getHealth(), 1.0f));
        }
        if (input.getBooleanOr("Eternal", false)) {
            this.becomeEternal();
            this.setHealth(Math.max(this.getHealth(), 1.0f));
        }
        this.nameBossBar();
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return this.attack == Attack.NONE ? ModSounds.SCHROLLI_AMBIENT.get() : null;
    }

    @Override
    public int getAmbientSoundInterval() {
        return 260;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ModSounds.SCHROLLI_HURT.get();
    }

    /** Nicht bei jedem Treffer ein Laut (bei vielen Angreifern wäre das ein Dauerton): höchstens alle 0,7 Sekunden. */
    @Override
    protected void playHurtSound(DamageSource source) {
        if (this.tickCount - this.lastHurtSound >= 14 || this.tickCount < this.lastHurtSound) {
            this.lastHurtSound = this.tickCount;
            super.playHurtSound(source);
        }
    }

    @Override
    protected float getSoundVolume() {
        return 3.0f;
    }

    @Override
    public SoundSource getSoundSource() {
        return SoundSource.HOSTILE;
    }

    // ------------------------------------------------------------------ Himmelswacht (0.82)

    @Override
    public io.github.sirschrolli.kingdomsatwar.entity.boss.sky.SkyTheme skyTheme() {
        return io.github.sirschrolli.kingdomsatwar.entity.boss.sky.SkyTheme.CREATOR;
    }

    /** Schrolli zählt seine Herausforderer am Altar selbst ({@link #scaleForChallengers}). */
    @Override
    public boolean scalesWithParty() {
        return false;
    }
}
