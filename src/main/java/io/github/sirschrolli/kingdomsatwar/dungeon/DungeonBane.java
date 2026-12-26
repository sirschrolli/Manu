package io.github.sirschrolli.kingdomsatwar.dungeon;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Fluch oder Segen eines Dungeons (seit 3.2.5): Jeder Dungeon hat genau einen – drei von vier einen Fluch –, gewürfelt, wenn er
 * entsteht, und groß angekündigt, wenn man ihn betritt. Er gilt für alle darin, solange sie darin sind (außer im Kreativmodus), und
 * endet, wenn man hinausgeht. Ausgewählt hat sie der Spieler aus hundert Vorschlägen: 41 Flüche, 17 Segen – und dazu für Gruppen
 * 14 Flüche und 5 Segen, die nur gewürfelt werden, wenn beim Entstehen des Dungeons mehrere auf dem Server spielen. Seit 3.2.10 kommen
 * 49 Flüche und 13 für Gruppen dazu, wieder vom Spieler ausgewählt ({@link DungeonCurses}, {@link DungeonGroupCurses}). Was einer tut,
 * steht hier ({@link #enter}, {@link #leave}, {@link #tick}), in {@link DungeonBaneEvents} (Schaden, Heilung, Gegner, Beute) und in
 * {@link DungeonGroupBanes} (die für Gruppen); was der Bau berücksichtigt, in {@link DungeonFurnisher}. Das Spiel des Spielers kennt
 * den Fluch auch ({@code DUNGEON_BANE}), für das, was nur dort zu sehen ist.
 */
public enum DungeonBane {
    // ---------------------------------------------------------------- Flüche: Körper und Leben
    /** Leben heilt nicht von selbst – nur Tränke, goldene Äpfel und Heilquellen helfen. */
    BLOOD_THIN(true),
    /** Dreifacher Fallschaden. */
    GLASS_BONES(true),
    /** 50 % mehr Schaden von allem. */
    THIN_SKIN(true),
    /** Höchstens fünf Herzen. */
    HALF_HEART(true),
    /** Hunger sinkt dreimal so schnell. */
    WOLF_HUNGER(true),
    /** Jedes Essen vergiftet mit eins zu drei. */
    ROTTEN_MEAT(true),
    /** Dauerhaft langsamer. */
    LEADEN_LIMBS(true),
    /** Waffen laden halb so schnell auf. */
    LAME_ARMS(true),
    /** Ein Drittel weniger Nahkampfschaden. */
    FEEBLE(true),
    /** Feuer und Lava machen doppelten Schaden, Feuerschutz wirkt nicht. */
    BURNING_BLOOD(true),
    /** Tränke wirken halb so stark und halb so lang. */
    SPOILED_POTIONS(true),
    // ---------------------------------------------------------------- Flüche: Sinne und Wahnsinn
    /** Dunkelheit pulsiert, Licht reicht kaum. */
    ETERNAL_NIGHT(true),
    /** Sicht kaum acht Blöcke weit. */
    THICK_FOG(true),
    /** Die Lichter erlöschen immer wieder für Sekunden. */
    FLICKERING_LIGHTS(true),
    /** Falsche Gegner, die bei Berührung zerstieben – zwischen echten. */
    PHANTOMS(true),
    /** Die Welt in Grau. */
    GREY_VEIL(true),
    /** Fallen machen kein Geräusch. */
    SILENT_TRAPS(true),
    /** Schritte hinter dir, Flüstern, falsches Klicken – manchmal echt. */
    WHISPERING_WALLS(true),
    /** Alle zwei Minuten steht man wieder, wo man vor zwanzig Sekunden war. */
    TIME_LOOP(true),
    // ---------------------------------------------------------------- Flüche: Gegner
    /** Doppelt so viele Gegner. */
    HORDE(true),
    /** Gegner mit 50 % mehr Leben. */
    TOUGH_BROOD(true),
    /** Gegner schneller und angriffslustiger. */
    FRENZY(true),
    /** Jeder Gegner steht einmal wieder auf. */
    RISEN_DEAD(true),
    /** Gegner heilen sich mit jedem Treffer. */
    BLOODSUCKERS(true),
    /** Gegner unsichtbar, bis sie drei Blöcke nah sind. */
    SHADOW_STALKERS(true),
    /** Pfeile prallen an Gegnern ab, nur Nahkampf hilft. */
    ARROW_PROOF(true),
    /** Jede dritte Truhe beißt zurück. */
    MIMICS(true),
    /** Ein unverwundbarer Schatten folgt einem durch den ganzen Dungeon. */
    THE_PURSUER(true),
    /** In jedem großen Saal tritt der eigene Schatten gegen einen an. */
    DOPPELGANGER(true),
    // ---------------------------------------------------------------- Flüche: Fallen und Gemäuer
    /** Doppelt so viele Fallen. */
    TRAP_MASTER(true),
    /** Druckplatten liegen unsichtbar unter dem Boden. */
    HIDDEN_PLATES(true),
    /** Bodenplatten brechen kurz nach dem Betreten weg. */
    CRUMBLING_GROUND(true),
    /** Steine fallen von der Decke. */
    CAVE_IN(true),
    /** Türen fallen zu, bis kein Gegner mehr steht. */
    SEALED_HALLS(true),
    /** Manche Türen führen nur in eine Falle. */
    FALSE_DOORS(true),
    /** Alle paar Minuten verschieben sich Gänge. */
    WANDERING_WALLS(true),
    /** Nach dreißig Minuten stürzt der Dungeon ein. */
    COLLAPSE(true),
    // ---------------------------------------------------------------- Flüche: Ausrüstung und Beute
    /** Verzauberungen wirken nicht. */
    DEAD_MAGIC(true),
    /** Ein Kobold stiehlt einem etwas und flieht. */
    LIGHT_FINGERS(true),
    /** Mit jeder geöffneten Truhe werden die Gegner stärker. */
    GREED(true),
    /** Der Ausgang öffnet sich erst, wenn der Endgegner fällt. */
    NO_RETURN(true),
    // ================================================================ seit 3.2.10 (ausgewählt im Chat; was sie tun: DungeonCurses)
    // ---------------------------------------------------------------- Leib und Leben
    /** Alle paar Minuten wird einem für einige Sekunden übel. */
    FEVER_DREAM(true),
    /** Heiltränke, goldene Äpfel und Heilquellen heilen nur halb so viel. */
    PALE_BLOOD(true),
    /** Sprinten macht dreimal so hungrig. */
    DUSTY_THROAT(true),
    /** Treffer von Untoten vergiften. */
    PLAGUE_BOILS(true),
    /** Totems der Unsterblichkeit wirken nicht. */
    MORTALITY(true),
    // ---------------------------------------------------------------- Kampf
    /** Waffen nutzen sich dreimal so schnell ab. */
    DULL_BLADES(true),
    /** Rüstung nutzt sich dreimal so schnell ab. */
    RUSTY_ARMOR(true),
    /** Keine kritischen Treffer. */
    COWARDS_ARM(true),
    /** Jeder fünfte Schlag geht ins Leere. */
    LUCKLESS_HAND(true),
    /** Ein Viertel des eigenen Nahkampfschadens trifft einen selbst. */
    RECOIL(true),
    /** Die Wächter haben doppelt so viel Leben. */
    GUARDIANS_WRATH(true),
    /** Gegner tragen Rüstung wie aus Eisen. */
    ARMORED_FOES(true),
    /** Jeder Schlag kostet Hunger. */
    FATIGUE(true),
    // ---------------------------------------------------------------- Sinne und Sicht
    /** Geräusche kommen von der falschen Seite (im Spiel des Spielers). */
    WRONG_DIRECTION(true),
    /** Leben und Hunger werden nicht angezeigt (im Spiel des Spielers). */
    BLIND_TRUST(true),
    /** Fackeln erlöschen nach einer Minute. */
    DYING_TORCHES(true),
    /** Gegner lassen sich nicht aufleuchten. */
    GHOST_LIGHT(true),
    /** Das Fallenfinder-Amulett zeigt auch Fallen, die es nicht gibt. */
    DECEPTIVE_SIGNS(true),
    /** Ab und zu steht für einen Augenblick ein Gegner hinter einem, der nicht da ist. */
    SHADOW_BEHIND(true),
    // ---------------------------------------------------------------- Bewegung und Wege
    /** In manchen Räumen bremst Schlamm jeden Schritt. */
    TOUGH_MUD(true),
    /** Man kann nicht sprinten. */
    NO_SPRINT(true),
    /** Mehr Abgründe in den Gängen. */
    CHASMS(true),
    /** Die Treppe hinab öffnet sich erst, wenn kein Gegner der Ebene mehr steht. */
    LOCKED_STAIRS(true),
    /** Manche Durchgänge führen in einen ganz anderen Raum. */
    HEXED_DOORS(true),
    /** Das Tor zurück öffnet sich erst, wenn der erste Wächter fällt. */
    NO_WAY_BACK(true),
    // ---------------------------------------------------------------- Magie, Tränke, Ausrüstung
    /** Tränke wirken zufällig anders, als auf der Flasche steht. */
    SOUR_POTIONS(true),
    /** Zubehör wirkt nicht. */
    CURSED_RINGS(true),
    /** Verzauberungen wirken nur halb. */
    FADED_RUNES(true),
    /** Mana kehrt nicht von selbst zurück. */
    DRIED_MANA(true),
    /** Essen macht nur halb so satt. */
    EMPTY_STOMACH(true),
    /** Seelenglöckchen und Hörner bleiben ohne Wirkung. */
    MUTE_BELLS(true),
    // ---------------------------------------------------------------- Gegner
    /** Fällt ein Gegner, werden die anderen im Raum schneller und stärker. */
    VENGEANCE(true),
    /** In vielen Räumen steht ein Priester, der die anderen heilt. */
    DEATH_PRIEST(true),
    /** Der Wächter jeder Ebene steht einmal wieder auf. */
    UNDEAD_GUARDIANS(true),
    /** Auch Fässer und Töpfe können beißen. */
    LIVING_BARRELS(true),
    // ---------------------------------------------------------------- Fallen und Gemäuer
    /** Manche Räume laufen langsam voll Wasser. */
    FLOOD(true),
    /** Mancher Boden klappt weg, darunter Stacheln. */
    TRAPDOORS(true),
    /** Aus dem Boden greifen Hände und halten einen fest (nur in Grüften). */
    BONE_HANDS(true),
    /** Hebel öffnen Türen in einem anderen Raum. */
    SWAPPED_LEVERS(true),
    /** Dornige Ranken überwuchern Durchgänge. */
    THORN_VINES(true),
    // ---------------------------------------------------------------- Beute und Gier
    /** Truhen halten nur halb so viel. */
    MEAGER_INHERITANCE(true),
    /** Gold aus Truhen brennt im Gepäck. */
    CURSED_GOLD(true),
    /** Bei harten Treffern zerfällt manchmal ein Stück Beute. */
    BRITTLE_TREASURES(true),
    /** Wer stirbt, verliert alles, was er mitbrachte. */
    GREEDY_DEATH(true),
    /** Manche Goldbarren sind Kupfer – das merkt man erst draußen. */
    FOOLS_GOLD(true),
    /** Eine Truhe öffnet sich erst, wenn man ihr etwas Essen gibt. */
    HUNGRY_CHESTS(true),
    /** Jede Truhe kostet beim Öffnen ein Herz. */
    BLOOD_PRICE(true),
    // ---------------------------------------------------------------- Zeit und Seltsames
    /** Nach 45 Minuten wirft einen der Dungeon hinaus – ohne seine Beute. */
    HOURGLASS(true),
    /** Alle zehn Minuten wechselt der Fluch. */
    SHIFTING_CURSES(true),
    // ---------------------------------------------------------------- Segen
    /** Mehr Nahkampfschaden. */
    BEAR_STRENGTH(false),
    /** Schneller laufen. */
    WEASEL_SPEED(false),
    /** Ein Viertel weniger Schaden. */
    IRON_SKIN(false),
    /** Nachtsicht im ganzen Dungeon. */
    CAT_EYES(false),
    /** Kein Fallschaden. */
    FEATHER_FALL(false),
    /** Ein Licht weist den Weg zum Endgegner. */
    WILL_O_WISP(false),
    /** Jeder Treffer heilt ein wenig. */
    BLOOD_THIRST(false),
    /** Einmal stirbt man nicht. */
    GUARDIAN_ANGEL(false),
    /** Reichere Truhen. */
    LUCKY(false),
    /** Doppelte Erfahrung. */
    WISDOM(false),
    /** Die Ausrüstung nutzt sich nicht ab. */
    UNBREAKABLE(false),
    /** Kein Hunger. */
    SATED(false),
    /** In jedem dritten Raum sprudelt eine heilende Quelle. */
    HEALING_SPRINGS(false),
    /** Die Karte zeigt den ganzen Dungeon. */
    CARTOGRAPHER(false),
    /** Wer hier stirbt, verliert nichts von dem, was er mitbrachte. */
    MERCY(false),
    /** Um einen herum ist es immer hell. */
    LIGHT_BEARER(false),
    /** Aus Truhenmonstern werden Schatztruhen. */
    MIMIC_HUNTER(false),
    // ---------------------------------------------------------------- Flüche für Gruppen (nur, wenn mehrere spielen)
    /** Schaden, den einer nimmt, trifft alle Gefährten zur Hälfte mit. */
    BLOOD_BOND(true, true),
    /** Stirbt einer, verlieren alle anderen die Hälfte ihrer Herzen. */
    SHARED_FATE(true, true),
    /** Wer sich mehr als 16 Blöcke vom nächsten Gefährten entfernt, wird zurückgerissen und verletzt. */
    INVISIBLE_CHAIN(true, true),
    /** Wer einem Gefährten näher als fünf Blöcke kommt, wird langsam und schwach. */
    LONELY_PATHS(true, true),
    /** Einer ist heimlich Verräter: Treffer an Gefährten heilen ihn, und stirbt einer, bekommt er dessen Beute. */
    TRAITOR(true, true),
    /** Gefährten können sich immer treffen und richten doppelten Schaden an. */
    STRIFE(true, true),
    /** Alle drei Minuten tauschen zwei die Plätze. */
    SOUL_SWAP(true, true),
    /** Einer ist gezeichnet: alle Gegner jagen nur ihn; alle zwei Minuten wechselt das Zeichen. */
    THE_MARK(true, true),
    /** Wer fällt, aus dessen Leib erhebt sich ein feindlicher Schatten mit seiner Ausrüstung. */
    FALLEN_SHADOWS(true, true),
    /** Hungert einer, hungern alle. */
    SHARED_HUNGER(true, true),
    /** Mit jedem weiteren Gefährten mehr und zähere Gegner. */
    HOST_PER_HEAD(true, true),
    /** Niemand trägt mehr einen Namen über dem Kopf. */
    STRANGE_FACES(true, true),
    /** Ein Fluchmal springt auf den, den man schlägt; wer es eine Minute trägt, den trifft es schwer. */
    BLACK_PETER(true, true),
    /** Hinaus geht es nur gemeinsam: alle müssen am Tor stehen. */
    ONLY_TOGETHER(true, true),
    // ---------------------------------------------------------------- seit 3.2.10 (was sie tun: DungeonGroupCurses)
    /** Gift, Brand und Verlangsamung springen auf Gefährten in der Nähe über. */
    SHARED_SUFFERING(true, true),
    /** Nur einer kann Truhen öffnen – wer, wechselt jede Ebene. */
    THE_CHOSEN(true, true),
    /** Nur einer kann Gitter und Türen öffnen. */
    KEY_BEARER(true, true),
    /** Beim Betreten landet jeder in einem anderen Raum der Ebene. */
    SEPARATE_WAYS(true, true),
    /** Im großen Saal tritt jedem sein eigener Doppelgänger entgegen. */
    MIRROR_GANG(true, true),
    /** Öffnet einer eine Truhe, trifft die anderen ein kurzer Fluch. */
    ENVIOUS_CHESTS(true, true),
    /** Die Zeitschleife reißt alle zugleich zurück. */
    SHARED_LOOP(true, true),
    /** Stirbt einer, verlieren alle ihre Dungeonbeute. */
    SOUL_PLEDGE(true, true),
    /** Je zwei sind aneinander gekettet: höchstens sechs Blöcke Abstand. */
    CHAINED(true, true),
    /** Gefährten sehen einander manchmal für Sekunden als Gegner (im Spiel des Spielers). */
    DISTRUST(true, true),
    /** Nur einer kann Beute aus Truhen nehmen und trägt sie für alle. */
    PACK_MULE(true, true),
    /** Je Ebene ist einer stark und einer schwach. */
    UNEQUAL_POWERS(true, true),
    /** Die Schriftrolle der Heimkehr nimmt alle mit – oder niemanden. */
    SHARED_HOMECOMING(true, true),
    // ---------------------------------------------------------------- Segen für Gruppen
    /** Heilt sich einer, heilen die Gefährten in der Nähe zur Hälfte mit. */
    LIFE_BOND(false, true),
    /** Wer fällt, liegt erst eine halbe Minute am Boden – ein Gefährte kann ihn aufheben. */
    COMRADES_AID(false, true),
    /** Die Gefährten leuchten durch die Wände. */
    SHINING_COMPANIONS(false, true),
    /** Jede Truhe hat für jeden ihre eigene Beute. */
    LOOT_FOR_ALL(false, true),
    /** Erfahrung aus jedem Kampf bekommen alle, und die Hälfte mehr. */
    SHARED_EXPERIENCE(false, true);

    /** Die Kennung der Veränderungen, die ein Fluch oder Segen an den Werten des Spielers macht. */
    static final Identifier MODIFIER = KingdomsAtWar.id("dungeon_bane");
    /** Wann jeder Spieler den Dungeon betrat (für den Einsturz und die Zeitschleife). */
    private static final Map<UUID, Long> ENTERED = new HashMap<>();

    private final boolean curse;
    /** Nur für Gruppen: gewürfelt nur, wenn beim Entstehen des Dungeons mehr als ein Spieler auf dem Server ist. */
    private final boolean group;

    DungeonBane(boolean curse) {
        this(curse, false);
    }

    DungeonBane(boolean curse, boolean group) {
        this.curse = curse;
        this.group = group;
    }

    public boolean curse() {
        return this.curse;
    }

    public boolean group() {
        return this.group;
    }

    public String id() {
        return this.name().toLowerCase(Locale.ROOT);
    }

    public static @Nullable DungeonBane byId(@Nullable String id) {
        if (id == null || id.isEmpty()) {
            return null;
        }
        for (DungeonBane bane : values()) {
            if (bane.id().equals(id)) {
                return bane;
            }
        }
        return null;
    }

    /** Ist er schon gebaut? (Nur fertige werden gewürfelt – seit dem Ende von 3.2.5 sind es alle.) */
    public boolean ready() {
        return true;
    }

    /** Der graue Schleier (ein Bildeffekt, den der Server dem Spieler schickt) – mit dem Talisman der Wahrheit nur halb so grau. */
    static final Identifier GREY_VEIL_EFFECT = KingdomsAtWar.id("grey_veil");
    static final Identifier GREY_VEIL_HALF = KingdomsAtWar.id("grey_veil_half");

    /**
     * Fluch oder Segen eines neuen Dungeons: drei von vier ein Fluch. Spielen mehrere ({@code group}), kommt er jedes zweite Mal aus
     * denen für Gruppen.
     */
    public static DungeonBane roll(long seed, boolean group) {
        return roll(seed, group, null);
    }

    /** Wie {@link #roll(long, boolean)}, nur unter denen, die zu dieser Dungeonart passen ({@link #fits}; {@code null}: alle). */
    public static DungeonBane roll(long seed, boolean group, @Nullable DungeonTheme theme) {
        return roll(seed, group, theme, 0.0f);
    }

    /**
     * Wie oben – mit Segensglück (Talentbaum, seit 3.6.2): Wäre es ein Fluch, wird mit der Aussicht {@code blessing} doch ein Segen
     * daraus (aus einem eigenen Wurf, sodass ohne Segensglück alles bleibt, wie es war).
     */
    public static DungeonBane roll(long seed, boolean group, @Nullable DungeonTheme theme, float blessing) {
        // (der Samen erst gut durchmischt: Die ersten Würfe eines frischen Zufalls hängen sonst an ähnlichen Samen zusammen)
        long mixed = seed ^ 0xBA4EL;
        mixed = (mixed ^ mixed >>> 33) * 0xFF51AFD7ED558CCDL;
        mixed = (mixed ^ mixed >>> 33) * 0xC4CEB9FE1A85EC53L;
        RandomSource random = RandomSource.create(mixed ^ mixed >>> 33);
        boolean curse = random.nextInt(4) != 0;
        if (curse && blessing > 0.0f) {
            RandomSource luck = RandomSource.create(net.minecraft.world.level.levelgen.RandomSupport.mixStafford13(seed ^ 0xB1E55EDL));
            curse = luck.nextFloat() >= blessing;
        }
        boolean fromGroup = group && random.nextBoolean();
        List<DungeonBane> pool = new ArrayList<>();
        for (DungeonBane bane : values()) {
            if (bane.curse == curse && bane.group == fromGroup && bane.ready() && bane.fits(theme)) {
                pool.add(bane);
            }
        }
        if (pool.isEmpty()) {
            for (DungeonBane bane : values()) {
                if (bane.curse == curse && !bane.group && bane.ready() && bane.fits(theme)) {
                    pool.add(bane);
                }
            }
        }
        return pool.get(random.nextInt(pool.size()));
    }

    /** Seit 3.2.10: Passt er zu dieser Dungeonart? Die Knochenhände greifen nur in Grüften aus dem Boden ({@code null}: jede Art). */
    public boolean fits(@Nullable DungeonTheme theme) {
        return theme == null || this != BONE_HANDS || theme == DungeonTheme.CRYPT;
    }

    /**
     * Seit 3.2.10: Kann er als wechselnder Fluch dazukommen ({@link #SHIFTING_CURSES})? Nicht, was schon beim Bau gilt (Schlamm, Abgründe,
     * Gegner …), was an der Zeit im Dungeon hängt, was nur Gruppen trifft – und nicht er selbst.
     */
    public boolean shiftable() {
        if (!this.curse || this.group) {
            return false;
        }
        return switch (this) {
            case HORDE, TOUGH_BROOD, FRENZY, PHANTOMS, TRAP_MASTER, HIDDEN_PLATES, FALSE_DOORS, COLLAPSE, TOUGH_MUD, CHASMS, TRAPDOORS,
                    SWAPPED_LEVERS, THORN_VINES, DEATH_PRIEST, ARMORED_FOES, GUARDIANS_WRATH, HOURGLASS, SHIFTING_CURSES, TIME_LOOP, FLOOD,
                    NO_WAY_BACK, NO_RETURN -> false;
            default -> true;
        };
    }

    /**
     * Seit 3.2.10: der wechselnde Fluch der Zeitspanne {@code epoch} (je zehn Minuten eine) – einer, der zu den übrigen passt, keiner
     * doppelt; {@code null}, wenn keiner passt.
     */
    public static @Nullable DungeonBane shifting(long seed, long epoch, List<DungeonBane> taken, @Nullable DungeonTheme theme) {
        RandomSource random = RandomSource.create(net.minecraft.world.level.levelgen.RandomSupport.mixStafford13(seed ^ epoch * 0x5DEECE66DL ^ 0x5417L));
        List<DungeonBane> pool = new ArrayList<>();
        for (DungeonBane bane : values()) {
            if (bane.shiftable() && bane.fits(theme) && !taken.contains(bane) && taken.stream().noneMatch(bane::clashes)) {
                pool.add(bane);
            }
        }
        return pool.isEmpty() ? null : pool.get(random.nextInt(pool.size()));
    }

    /**
     * Seit 3.2.8: die Flüche und Segen, die Manuel der Dungeon Master dazuwürfelt ({@code count} Stück, wie gewöhnlich drei von vier ein
     * Fluch) – keiner doppelt, keiner, der einem schon geltenden widerspricht (Ewige Nacht und Katzenaugen …), die für Gruppen nur, wenn
     * mehrere spielen.
     */
    public static List<DungeonBane> rollExtra(long seed, List<DungeonBane> taken, int count, boolean group) {
        return rollExtra(seed, taken, count, group, null);
    }

    /** Wie {@link #rollExtra(long, List, int, boolean)}, nur unter denen, die zu dieser Dungeonart passen ({@code null}: alle). */
    public static List<DungeonBane> rollExtra(long seed, List<DungeonBane> taken, int count, boolean group, @Nullable DungeonTheme theme) {
        return rollExtra(seed, taken, count, group, theme, 4);
    }

    /**
     * Wie oben; {@code blessingOdds}: jeder wievielte Wurf ein Segen wird (4: drei von vier sind Flüche – seit 1.0 Beta 6 auf Manuels
     * höheren Stufen seltener, {@link DungeonMastery#blessingOdds}).
     */
    public static List<DungeonBane> rollExtra(long seed, List<DungeonBane> taken, int count, boolean group, @Nullable DungeonTheme theme,
            int blessingOdds) {
        // (der Samen gut gemischt: nah beieinander liegende Samen ergäben sonst fast dieselben ersten Würfe)
        RandomSource random = RandomSource.create(net.minecraft.world.level.levelgen.RandomSupport.mixStafford13(seed ^ 0x3A57E2L));
        List<DungeonBane> out = new ArrayList<>();
        List<DungeonBane> all = new ArrayList<>(taken);
        for (int k = 0; k < count; k++) {
            boolean curse = random.nextInt(Math.max(2, blessingOdds)) != 0;
            List<DungeonBane> pool = new ArrayList<>();
            for (DungeonBane bane : values()) {
                if (bane.curse == curse && (group || !bane.group) && bane.ready() && bane.fits(theme) && !all.contains(bane)
                        && all.stream().noneMatch(bane::clashes)) {
                    pool.add(bane);
                }
            }
            if (pool.isEmpty()) {
                continue;
            }
            DungeonBane pick = pool.get(random.nextInt(pool.size()));
            out.add(pick);
            all.add(pick);
        }
        return out;
    }

    /** Passen diese beiden nicht zusammen (der eine höbe den anderen auf, oder beide wollen dasselbe Bild)? */
    public boolean clashes(DungeonBane other) {
        return pair(this, other) || pair(other, this);
    }

    private static boolean pair(DungeonBane a, DungeonBane b) {
        return switch (a) {
            case ETERNAL_NIGHT -> b == CAT_EYES || b == LIGHT_BEARER || b == FLICKERING_LIGHTS;
            case FLICKERING_LIGHTS -> b == LIGHT_BEARER || b == THICK_FOG || b == CAT_EYES;
            case GLASS_BONES -> b == FEATHER_FALL;
            case THIN_SKIN -> b == IRON_SKIN;
            case FEEBLE -> b == BEAR_STRENGTH;
            case LEADEN_LIMBS -> b == WEASEL_SPEED;
            case WOLF_HUNGER, ROTTEN_MEAT -> b == SATED;
            case MIMICS -> b == MIMIC_HUNTER;
            case BLOOD_THIN -> b == BLOOD_THIRST;
            case SHADOW_STALKERS -> b == THICK_FOG;
            case STRANGE_FACES -> b == SHINING_COMPANIONS;
            case LONELY_PATHS -> b == INVISIBLE_CHAIN || b == LIFE_BOND;
            // seit 3.2.10: was einander aufhebt, dasselbe noch einmal wäre – oder zusammen zu viel
            case PALE_BLOOD -> b == BLOOD_THIN;
            case DUSTY_THROAT -> b == NO_SPRINT || b == SATED;
            case FATIGUE, EMPTY_STOMACH -> b == SATED;
            case DULL_BLADES, RUSTY_ARMOR -> b == UNBREAKABLE;
            case GUARDIANS_WRATH -> b == UNDEAD_GUARDIANS;
            case ARMORED_FOES -> b == TOUGH_BROOD;
            case DYING_TORCHES -> b == FLICKERING_LIGHTS;
            case TOUGH_MUD -> b == LEADEN_LIMBS;
            case CHASMS -> b == GLASS_BONES;
            case LOCKED_STAIRS -> b == HORDE;
            case NO_WAY_BACK -> b == NO_RETURN;
            case SOUR_POTIONS -> b == SPOILED_POTIONS;
            case FADED_RUNES -> b == DEAD_MAGIC;
            case FLOOD -> b == SEALED_HALLS;
            case SWAPPED_LEVERS -> b == FALSE_DOORS;
            case MEAGER_INHERITANCE -> b == LUCKY || b == MIMIC_HUNTER;
            case CURSED_GOLD -> b == FOOLS_GOLD;
            case GREEDY_DEATH -> b == MERCY;
            case HUNGRY_CHESTS -> b == BLOOD_PRICE;
            case HOURGLASS -> b == COLLAPSE;
            case THE_CHOSEN -> b == PACK_MULE || b == LOOT_FOR_ALL;
            case PACK_MULE -> b == LOOT_FOR_ALL;
            case SEPARATE_WAYS -> b == CHAINED || b == INVISIBLE_CHAIN;
            case MIRROR_GANG -> b == DOPPELGANGER;
            case SHARED_LOOP -> b == TIME_LOOP;
            case CHAINED -> b == INVISIBLE_CHAIN || b == LONELY_PATHS;
            default -> false;
        };
    }

    /** Für den Titel: „Fluch: Bleierne Glieder“ (rot) oder „Segen: Katzenaugen“ (grün). */
    public Component title() {
        MutableComponent kind = Component.translatable(this.curse ? "dungeon.kingdomsatwar.curse" : "dungeon.kingdomsatwar.blessing");
        return kind.append(": ").append(this.displayName()).withStyle(this.curse ? ChatFormatting.RED : ChatFormatting.GREEN);
    }

    public Component displayName() {
        return Component.translatable("dungeon.kingdomsatwar.bane." + this.id());
    }

    public Component description() {
        return Component.translatable("dungeon.kingdomsatwar.bane." + this.id() + ".desc");
    }

    // =====================================================================================
    // Werte des Spielers
    // =====================================================================================

    private record Change(Holder<Attribute> attribute, double amount, AttributeModifier.Operation operation) {}

    /** Welche Werte er verändert – auch fürs Prüfen, ob sie (noch) gesetzt sind. */
    private List<Change> changes() {
        return switch (this) {
            case HALF_HEART -> List.of(new Change(Attributes.MAX_HEALTH, -0.5, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            case LEADEN_LIMBS -> List.of(new Change(Attributes.MOVEMENT_SPEED, -0.15, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            case LAME_ARMS -> List.of(new Change(Attributes.ATTACK_SPEED, -0.5, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            case FEEBLE -> List.of(new Change(Attributes.ATTACK_DAMAGE, -0.33, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            case BEAR_STRENGTH -> List.of(new Change(Attributes.ATTACK_DAMAGE, 0.3, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            case WEASEL_SPEED -> List.of(new Change(Attributes.MOVEMENT_SPEED, 0.2, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            case LUCKY -> List.of(new Change(Attributes.LUCK, 3.0, AttributeModifier.Operation.ADD_VALUE));
            default -> List.of();
        };
    }

    /** Seit 3.2.8 (mehrere Flüche in einem Dungeon): jeder verändert die Werte des Spielers unter seiner eigenen Kennung. */
    Identifier modifier() {
        return KingdomsAtWar.id("dungeon_bane/" + this.id());
    }

    /**
     * Seit 3.2.10: Steht der Spieler gerade unter diesem Fluch oder Segen? Nach dem, was der Server ihm beim Betreten geschickt hat
     * ({@code DUNGEON_BANE}) – so wissen es Zubehör, Mana und das Spiel des Spielers gleichermaßen, und im Kreativmodus gilt nichts.
     */
    public static boolean under(net.minecraft.world.entity.player.Player player, DungeonBane bane) {
        String ids = player.getData(io.github.sirschrolli.kingdomsatwar.registry.ModAttachments.DUNGEON_BANE);
        if (ids == null || ids.isEmpty()) {
            return false;
        }
        String id = bane.id();
        int at = ids.indexOf(id);
        while (at >= 0) {
            int end = at + id.length();
            if ((at == 0 || ids.charAt(at - 1) == ',') && (end == ids.length() || ids.charAt(end) == ',')) {
                return true;
            }
            at = ids.indexOf(id, end);
        }
        return false;
    }

    private void apply(ServerPlayer player) {
        // (wer den Talisman der Wahrheit trägt, den trifft ein Fluch nur halb)
        boolean weak = this.curse && io.github.sirschrolli.kingdomsatwar.dungeon.spoils.SpoilsEvents.truth(player);
        for (Change change : this.changes()) {
            AttributeInstance attribute = player.getAttribute(change.attribute());
            if (attribute == null) {
                continue;
            }
            double amount = weak ? change.amount() * 0.5 : change.amount();
            AttributeModifier current = attribute.getModifier(this.modifier());
            if (current == null || current.amount() != amount) {
                attribute.removeModifier(this.modifier());
                attribute.addTransientModifier(new AttributeModifier(this.modifier(), amount, change.operation()));
            }
        }
    }

    private static void clear(ServerPlayer player) {
        for (Holder<Attribute> attribute : List.of(Attributes.MAX_HEALTH, Attributes.MOVEMENT_SPEED, Attributes.ATTACK_SPEED, Attributes.ATTACK_DAMAGE,
                Attributes.LUCK, Attributes.JUMP_STRENGTH)) {
            AttributeInstance instance = player.getAttribute(attribute);
            if (instance != null) {
                instance.removeModifier(MODIFIER);
                for (DungeonBane bane : values()) {
                    instance.removeModifier(bane.modifier());
                }
            }
        }
        if (player.getHealth() > player.getMaxHealth()) {
            player.setHealth(player.getMaxHealth());
        }
        player.removePostEffect(GREY_VEIL_EFFECT);
        player.removePostEffect(GREY_VEIL_HALF);
    }

    /** Der graue Schleier: der Bildeffekt passend zum Talisman. */
    private static void veil(ServerPlayer player) {
        boolean half = io.github.sirschrolli.kingdomsatwar.dungeon.spoils.SpoilsEvents.truth(player);
        player.removePostEffect(half ? GREY_VEIL_EFFECT : GREY_VEIL_HALF);
        player.addPostEffect(half ? GREY_VEIL_HALF : GREY_VEIL_EFFECT);
    }

    // =====================================================================================
    // Hinein, darin, hinaus
    // =====================================================================================

    /**
     * Beim Betreten: Werte setzen, die Uhr stellen. Gesagt wird nichts – welcher Fluch oder Segen gilt, merkt man erst an dem, was
     * geschieht (auch Dauerzauber zeigen kein Zeichen).
     */
    public void enter(ServerPlayer player) {
        enter(player, List.of(this));
    }

    /** Seit 3.2.8: beim Betreten eines Dungeons mit mehreren Flüchen oder Segen (Manuel hat dazugewürfelt) – alle zugleich. */
    public static void enter(ServerPlayer player, List<DungeonBane> banes) {
        ENTERED.put(player.getUUID(), player.level().getGameTime());
        if (player.isCreative() || banes.isEmpty()) {
            return;
        }
        player.setData(io.github.sirschrolli.kingdomsatwar.registry.ModAttachments.DUNGEON_BANE, ids(banes));
        for (DungeonBane bane : banes) {
            bane.apply(player);
            if (bane == GREY_VEIL) {
                veil(player);
            }
        }
        DungeonCurses.enter(player, banes);
    }

    /** Die Kennungen, mit Kommas verbunden (so erfährt das Spiel des Spielers, was gilt: {@code DUNGEON_BANE}). */
    public static String ids(List<DungeonBane> banes) {
        StringBuilder out = new StringBuilder();
        for (DungeonBane bane : banes) {
            if (!out.isEmpty()) {
                out.append(',');
            }
            out.append(bane.id());
        }
        return out.toString();
    }

    /** Was in {@code ids} steht (Kommas dazwischen; Unbekanntes fällt weg). */
    public static List<DungeonBane> parse(@Nullable String ids) {
        List<DungeonBane> out = new ArrayList<>();
        if (ids == null || ids.isEmpty()) {
            return out;
        }
        for (String id : ids.split(",")) {
            DungeonBane bane = byId(id.trim());
            if (bane != null && !out.contains(bane)) {
                out.add(bane);
            }
        }
        return out;
    }

    /** Beim Hinausgehen (oder Sterben): alles zurück (gleich, wie viele Flüche galten). */
    public static void leaveAll(ServerPlayer player) {
        CAT_EYES.leave(player);
    }

    /** Beim Hinausgehen (oder Sterben): alles zurück. */
    public void leave(ServerPlayer player) {
        ENTERED.remove(player.getUUID());
        clear(player);
        player.setData(io.github.sirschrolli.kingdomsatwar.registry.ModAttachments.DUNGEON_BANE, "");
        DungeonBaneEvents.forget(player);
        DungeonGroupBanes.forget(player);
        DungeonHaunts.forget(player);
        DungeonShifts.forget(player);
        DungeonMap.forget(player);
        io.github.sirschrolli.kingdomsatwar.dungeon.spoils.SpoilsEvents.forget(player);
        DungeonCurses.forget(player);
        DungeonGroupCurses.forget(player);
    }

    /** Wie lange der Spieler schon im Dungeon ist (Ticks). */
    static long inside(ServerPlayer player) {
        Long since = ENTERED.get(player.getUUID());
        long now = player.level().getGameTime();
        if (since == null) {
            ENTERED.put(player.getUUID(), now);
            return 0;
        }
        return now - since;
    }

    /** Alle zehn Ticks, solange der Spieler im Dungeon ist: jeder Fluch und Segen des Dungeons. */
    public static void tick(ServerPlayer player, List<DungeonBane> banes) {
        String ids = ids(banes);
        String before = player.getData(io.github.sirschrolli.kingdomsatwar.registry.ModAttachments.DUNGEON_BANE);
        if (!ids.equals(before)) {
            // (seit 3.2.10: der wechselnde Fluch hat gewechselt – was der alte an den Werten änderte, fort; die neuen setzen sie gleich)
            if (before != null && !before.isEmpty()) {
                clear(player);
                if (banes.contains(SHIFTING_CURSES)) {
                    DungeonCurses.shifted(player);
                }
            }
            player.setData(io.github.sirschrolli.kingdomsatwar.registry.ModAttachments.DUNGEON_BANE, ids);
            DungeonCurses.enter(player, banes);
        }
        for (DungeonBane bane : banes) {
            bane.tick(player);
        }
    }

    /** Alle zehn Ticks, solange der Spieler im Dungeon ist. */
    public void tick(ServerPlayer player) {
        this.apply(player);
        if (this == GREY_VEIL) {
            veil(player);
        }
        RandomSource random = player.getRandom();
        long t = inside(player);
        // der Talisman der Wahrheit: was ein Fluch immer wieder tut, tut er nur halb so oft
        if (this.curse && io.github.sirschrolli.kingdomsatwar.dungeon.spoils.SpoilsEvents.truth(player) && player.level().getGameTime() / 10 % 2 == 1) {
            return;
        }
        switch (this) {
            case WOLF_HUNGER -> player.causeFoodExhaustion(0.25f);
            case ETERNAL_NIGHT -> {
                if (!player.hasEffect(MobEffects.DARKNESS) && random.nextInt(24) == 0) {
                    player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 160, 0, false, false));
                }
            }
            case WHISPERING_WALLS -> {
                if (random.nextInt(30) == 0) {
                    SoundEvent sound = switch (random.nextInt(5)) {
                        case 0 -> SoundEvents.ZOMBIE_STEP;
                        case 1 -> SoundEvents.SKELETON_AMBIENT;
                        case 2 -> SoundEvents.STONE_PRESSURE_PLATE_CLICK_ON;
                        case 3 -> SoundEvents.SOUL_ESCAPE.value();
                        default -> SoundEvents.AMBIENT_CAVE.value();
                    };
                    Vec3 behind = player.position().subtract(player.getLookAngle().scale(3.0));
                    player.connection.send(new net.minecraft.network.protocol.game.ClientboundSoundPacket(
                            net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.wrapAsHolder(sound), SoundSource.HOSTILE, behind.x, behind.y,
                            behind.z, 0.8f, 0.7f + random.nextFloat() * 0.3f, random.nextLong()));
                }
            }
            case COLLAPSE -> {
                // seit 3.2.13 für den ganzen Dungeon: DungeonCollapse
            }
            case CAT_EYES -> refresh(player, MobEffects.NIGHT_VISION);
            case SATED -> {
                if (player.getFoodData().needsFood()) {
                    player.getFoodData().eat(2, 0.5f);
                }
            }
            case UNBREAKABLE -> {
                for (net.minecraft.world.entity.EquipmentSlot slot : net.minecraft.world.entity.EquipmentSlot.values()) {
                    net.minecraft.world.item.ItemStack stack = player.getItemBySlot(slot);
                    if (stack.isDamageableItem() && stack.getDamageValue() > 0) {
                        stack.setDamageValue(0);
                    }
                }
            }
            default -> { }
        }
        DungeonBaneEvents.tick(this, player, t);
        DungeonCurses.tick(this, player, t);
    }

    /** Ein Dauerzauber, der nie abläuft, solange man im Dungeon ist (kurz, und immer wieder erneuert). */
    private static void refresh(ServerPlayer player, Holder<MobEffect> effect) {
        MobEffectInstance current = player.getEffect(effect);
        if (current == null || current.getDuration() < 260) {
            player.addEffect(new MobEffectInstance(effect, 400, 0, true, false, false));
        }
    }
}
