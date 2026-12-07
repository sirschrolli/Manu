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
 * 14 Flüche und 5 Segen, die nur gewürfelt werden, wenn beim Entstehen des Dungeons mehrere auf dem Server spielen. Was einer tut,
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
        // (der Samen erst gut durchmischt: Die ersten Würfe eines frischen Zufalls hängen sonst an ähnlichen Samen zusammen)
        long mixed = seed ^ 0xBA4EL;
        mixed = (mixed ^ mixed >>> 33) * 0xFF51AFD7ED558CCDL;
        mixed = (mixed ^ mixed >>> 33) * 0xC4CEB9FE1A85EC53L;
        RandomSource random = RandomSource.create(mixed ^ mixed >>> 33);
        boolean curse = random.nextInt(4) != 0;
        boolean fromGroup = group && random.nextBoolean();
        List<DungeonBane> pool = new ArrayList<>();
        for (DungeonBane bane : values()) {
            if (bane.curse == curse && bane.group == fromGroup && bane.ready()) {
                pool.add(bane);
            }
        }
        if (pool.isEmpty()) {
            for (DungeonBane bane : values()) {
                if (bane.curse == curse && !bane.group && bane.ready()) {
                    pool.add(bane);
                }
            }
        }
        return pool.get(random.nextInt(pool.size()));
    }

    /**
     * Seit 3.2.8: die Flüche und Segen, die Manuel der Dungeon Master dazuwürfelt ({@code count} Stück, wie gewöhnlich drei von vier ein
     * Fluch) – keiner doppelt, keiner, der einem schon geltenden widerspricht (Ewige Nacht und Katzenaugen …), die für Gruppen nur, wenn
     * mehrere spielen.
     */
    public static List<DungeonBane> rollExtra(long seed, List<DungeonBane> taken, int count, boolean group) {
        // (der Samen gut gemischt: nah beieinander liegende Samen ergäben sonst fast dieselben ersten Würfe)
        RandomSource random = RandomSource.create(net.minecraft.world.level.levelgen.RandomSupport.mixStafford13(seed ^ 0x3A57E2L));
        List<DungeonBane> out = new ArrayList<>();
        List<DungeonBane> all = new ArrayList<>(taken);
        for (int k = 0; k < count; k++) {
            boolean curse = random.nextInt(4) != 0;
            List<DungeonBane> pool = new ArrayList<>();
            for (DungeonBane bane : values()) {
                if (bane.curse == curse && (group || !bane.group) && bane.ready() && !all.contains(bane) && all.stream().noneMatch(bane::clashes)) {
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
    private Identifier modifier() {
        return KingdomsAtWar.id("dungeon_bane/" + this.id());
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
                Attributes.LUCK)) {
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
        if (!ids.equals(player.getData(io.github.sirschrolli.kingdomsatwar.registry.ModAttachments.DUNGEON_BANE))) {
            player.setData(io.github.sirschrolli.kingdomsatwar.registry.ModAttachments.DUNGEON_BANE, ids);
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
                long left = 36000 - t;
                if (left <= 0) {
                    player.hurtServer(player.level(), player.damageSources().fellOutOfWorld(), Float.MAX_VALUE);
                } else if (left % 1200 < 10 && left <= 6000) {
                    player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.dungeon.collapse", Math.max(1, left / 1200))
                            .withStyle(ChatFormatting.RED));
                    player.level().playSound(null, player.blockPosition(), SoundEvents.ANVIL_LAND, SoundSource.AMBIENT, 0.6f, 0.5f);
                }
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
    }

    /** Ein Dauerzauber, der nie abläuft, solange man im Dungeon ist (kurz, und immer wieder erneuert). */
    private static void refresh(ServerPlayer player, Holder<MobEffect> effect) {
        MobEffectInstance current = player.getEffect(effect);
        if (current == null || current.getDuration() < 260) {
            player.addEffect(new MobEffectInstance(effect, 400, 0, true, false, false));
        }
    }
}
