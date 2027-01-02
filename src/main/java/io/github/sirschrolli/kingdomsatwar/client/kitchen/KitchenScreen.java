package io.github.sirschrolli.kingdomsatwar.client.kitchen;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.sirschrolli.kingdomsatwar.fishing.FishSpecies;
import io.github.sirschrolli.kingdomsatwar.kitchen.CookGame;
import io.github.sirschrolli.kingdomsatwar.kitchen.Cooking;
import io.github.sirschrolli.kingdomsatwar.kitchen.Dish;
import io.github.sirschrolli.kingdomsatwar.kitchen.DishItem;
import io.github.sirschrolli.kingdomsatwar.kitchen.DishQuality;
import io.github.sirschrolli.kingdomsatwar.kitchen.Dishes;
import io.github.sirschrolli.kingdomsatwar.kitchen.FishGroup;
import io.github.sirschrolli.kingdomsatwar.kitchen.HomeCooking;
import io.github.sirschrolli.kingdomsatwar.kitchen.HomeDish;
import io.github.sirschrolli.kingdomsatwar.kitchen.KitchenStationBlock;
import io.github.sirschrolli.kingdomsatwar.kitchen.Larder;
import io.github.sirschrolli.kingdomsatwar.kitchen.Meal;
import io.github.sirschrolli.kingdomsatwar.kitchen.Station;
import io.github.sirschrolli.kingdomsatwar.network.CookRequestPayload;
import io.github.sirschrolli.kingdomsatwar.network.CookResultPayload;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.ARGB;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.Nullable;

/**
 * Die Küche einer Kochstelle (1.0 Beta 9). Zuerst liegt das Kochbuch auf ({@link Cookbook}, seit 2.0 aufgeschlagen mit großen Bildern, Suche und Lesezeichen);
 * „Kochen“ startet die Minispiele auf der Bühne des Fensters, danach steht da, wie es gelungen ist. Esc bricht ab (dann kostet es nichts).
 *
 * <p>Seit 1.1 gehört dazu die einfache Küche ({@link HomeDish}): Steak, Brot, Suppen … – was es bis dahin aus Werkbank und Ofen gab. Dort wählt man eine Menge
 * (Pfeile, Mausrad, „alles“) und spielt für die ganze Ladung ein einziges kurzes Minispiel.
 */
public class KitchenScreen extends Screen {
    private static final float INTRO = 1.7f;
    private static final float BETWEEN = 1.0f;
    /** In der einfachen Küche geht es schneller los – wer ein Spiel zum ersten Mal sieht, bekommt Zeit zum Lesen. */
    private static final float QUICK_INTRO = 0.8f;
    private static final float QUICK_BETWEEN = 0.5f;
    private static final Set<CookGame> SEEN = java.util.EnumSet.noneOf(CookGame.class);

    enum Mode { BOOK, WAITING, PLAYING, SENDING, RESULT }

    /** Zur Fehlersuche: jeden Klick ins Log ({@code -Dkingdomsatwar.kitchenDebug=true}). */
    private static final boolean DEBUG = Boolean.getBoolean("kingdomsatwar.kitchenDebug");
    /**
     * Die linke Maustaste. Seit Minecraft 26 zählen die Tasten ab 1 – bis 1.0 Beta 10 stand hier 0, und kein Klick kam an: Man konnte
     * kein Rezept anklicken und nicht kochen (beim Testen gemeldet; nur Leertaste und Eingabe gingen).
     */
    private static final int LEFT = InputConstants.MOUSE_BUTTON_LEFT;

    private final BlockPos pos;
    private final Station station;
    /** Alles, was es an dieser Kochstelle gibt: erst die einfache Küche, dann die Gerichte nach Welten. */
    private final List<Meal> meals = new ArrayList<>();
    private @Nullable Cookbook book;
    /** Hat jemand ein Gericht ausgesucht (sonst liegt beim Öffnen das erste der Seite vorn)? */
    private boolean chosen;
    private final Map<Integer, Integer> fishPick = new HashMap<>();
    private @Nullable Meal selected;
    /** So viele Ladungen auf einmal (nur in der einfachen Küche), und wie viele gerade kochen. */
    private int amount = 1;
    private int cooking = 1;
    /** Wie lange die Titelkarte dieses Spiels steht. */
    private float introLength = INTRO;
    private Mode mode = Mode.BOOK;
    private int session = -1;
    private final List<CookingGame> games = new ArrayList<>();
    private int gameIndex;
    private int[] scores = new int[0];
    /** Sekunden bis das Spiel beginnt (Titelkarte), dann Zeit nach dem Ende eines Spiels. */
    private float intro;
    private float between = -1.0f;
    private float waitAge;
    private int resultQuality = -1;
    private int resultCount;
    private int resultScore;
    private float resultAge;
    private long lastFrame = Util.getMillis();
    private float age;
    /** Hält der Spieler gerade Leertaste (oder Eingabe) oder die Maustaste – auch schon während der Titelkarte? */
    private boolean keyDown;
    private boolean mouseDown;
    /** Nur für Vorführungen: wie gut die Spiele von selbst laufen (sonst {@code null}). */
    private int @Nullable [] auto;
    /** Seit 1.0 Beta 11: welche Gerichte man auf dieser Welt kochen kann ({@code null}: alle – Kreativmodus, Vorführungen). */
    private @Nullable Set<String> known;
    /** Was in den Schränken der Küche liegt (2.0; die Abschrift, die der Server schickt). */
    private List<ItemStack> cupboards = List.of();
    /** Kommt eine Prise Gewürz hinein (2.0)? Bleibt für die ganze Küche an, bis man es ausschaltet. */
    private static boolean spice;

    /** Für Vorführungen in der eigenen Welt: Die einfachen Gerichte kennt dort schon der Server im selben Spiel. */
    public KitchenScreen(BlockPos pos, Station station) {
        this(pos, station, HomeCooking.of(station));
    }

    /** {@code home}: die Gerichte der einfachen Küche an dieser Stelle (vom Server). */
    public KitchenScreen(BlockPos pos, Station station, List<HomeDish> home) {
        super(Component.translatable(station.translationKey()));
        this.pos = pos.immutable();
        this.station = station;
        this.meals.addAll(home);
        this.meals.addAll(Dishes.of(station));
        this.selected = this.meals.isEmpty() ? null : this.meals.get(0);
    }

    /** So viele Ladungen des gewählten Gerichts sollen es werden. */
    int loads() {
        return this.amount;
    }

    /** So viele Ladungen geben die Zutaten her (mindestens 1, damit man sieht, was fehlt). */
    int most(Meal dish) {
        return this.player() == null ? 1 : Math.max(1, Cooking.most(this.larder(), dish, dish.most(this.station)));
    }

    Station station() {
        return this.station;
    }

    /** Der Server sagt, was in den Schränken der Küche liegt. */
    public KitchenScreen cupboards(List<ItemStack> stacks) {
        this.cupboards = List.copyOf(stacks);
        if (this.book != null) {
            this.book.update();
        }
        return this;
    }

    /** Inventar und Schränke. */
    Larder larder() {
        Player player = this.player();
        return Larder.of(player, this.cupboards);
    }

    /** Soll Gewürz hinein (und ist welches da)? */
    boolean spiced() {
        return spice && this.selected != null && this.hasSpice(this.selected);
    }

    /** Reicht das passende Gewürz für diese Menge? */
    boolean hasSpice(Meal meal) {
        Item item = Cooking.spice(meal);
        if (item == null || this.player() == null) {
            return false;
        }
        return Cooking.count(this.larder(), new Dish.Need(List.of(() -> item), null, 1)) >= this.loads();
    }

    void toggleSpice() {
        spice = !spice;
        this.click(spice ? SoundEvents.SAND_HIT : SoundEvents.UI_BUTTON_CLICK.value(), 1.4f);
    }

    /** Am großen Kessel hat ein Freund mitgerührt. */
    void help(int session, Component name) {
        if (this.session == session && this.mode == Mode.PLAYING && this.games.get(this.gameIndex) instanceof SurgeGame surge) {
            surge.help(name);
        }
    }

    /** Für Vorführungen: die Menge. */
    public KitchenScreen amount(int amount) {
        this.amount = amount;
        return this;
    }

    /**
     * Seit 1.0 Beta 11: was man kochen kann ({@code null}: alles). Unbekannte Gerichte stehen grau mit einem Schloss in der Liste – das
     * Rezept fehlt (Rezeptkarten gibt es beim Wirt, bei den Händlern der Welten und in Truhen). Gewählt ist zuerst ein bekanntes.
     */
    public KitchenScreen knowing(@Nullable Set<String> known) {
        this.known = known;
        if (known != null && !(this.selected instanceof HomeDish)) {
            for (Meal meal : this.meals) {
                if (this.known(meal)) {
                    this.selected = meal;
                    break;
                }
            }
        }
        return this;
    }

    /** Kann man {@code dish} kochen (das Rezept ist bekannt – die der einfachen Küche kennt jeder)? */
    public boolean known(Meal dish) {
        return dish instanceof HomeDish || this.known == null || this.known.contains(dish.id());
    }

    public BlockPos pos() {
        return this.pos;
    }

    public Mode mode() {
        return this.mode;
    }

    // =====================================================================================
    // Vorführungen
    // =====================================================================================

    /** Für Vorführungen: wählt {@code dish} (und rollt die Liste dorthin); die Spiele laufen dann von selbst, so gut wie {@code plan}. */
    public KitchenScreen auto(Meal dish, int... plan) {
        this.auto = plan;
        this.select(dish);
        return this;
    }

    /** Für Vorführungen: wählt ein Gericht (und rollt die Liste dorthin). */
    public void select(Meal dish) {
        this.selected = dish;
        this.amount = 1;
        this.fishPick.clear();
        this.chosen = true;
        if (this.book != null) {
            this.book.open(dish);
        }
    }

    /** Für Vorführungen: schlägt eine Gruppe auf (Name des Lesezeichens) und sucht. */
    public void show(String tab, String query) {
        if (this.book != null) {
            this.book.show(Cookbook.Tab.valueOf(tab), query);
        }
    }

    // =====================================================================================
    // Für das Kochbuch
    // =====================================================================================

    @Override
    protected void init() {
        super.init();
        if (this.book == null) {
            this.book = new Cookbook(this, this.font, this.meals);
            if (this.chosen && this.selected != null) {
                this.book.open(this.selected);
            } else {
                this.book.begin();
            }
        }
        this.addWidget(this.book.search());
    }

    @Nullable Meal selected() {
        return this.selected;
    }

    boolean waiting() {
        return this.mode == Mode.WAITING;
    }

    /** Ein anderes Gericht der Seite. */
    void choose(Meal meal) {
        if (this.selected != meal) {
            this.amount = 1;
            this.fishPick.clear();
        }
        this.selected = meal;
    }

    /** Einen anderen Fisch nehmen (Zutat {@code need}, vor oder zurück). */
    void pickFish(int need, int by) {
        this.fishPick.merge(need, by, Integer::sum);
        this.click(SoundEvents.UI_BUTTON_CLICK.value(), 1.6f);
    }

    /** Das Suchfeld bekommt die Tasten – oder gibt sie wieder ab. */
    void focusSearch(boolean on) {
        this.setFocused(on && this.book != null ? this.book.search() : null);
    }

    /** Für Vorführungen: Das Spiel Nummer {@code index} läuft und ist so weit (0–1). */
    public boolean playing(int index, float progress) {
        return this.mode == Mode.PLAYING && this.gameIndex == index && this.intro <= 0.0f && this.between < 0.0f
                && this.games.get(index).progress() >= progress;
    }

    /** Für Vorführungen: Die Titelkarte des Spiels Nummer {@code index} steht da. */
    public boolean introducing(int index) {
        return this.mode == Mode.PLAYING && this.gameIndex == index && this.intro > 0.0f && this.intro < this.introLength - 0.4f;
    }

    /** Für Vorführungen: Das Ergebnis steht schon eine Weile da. */
    public boolean shown() {
        return this.mode == Mode.RESULT && this.resultAge > 1.4f;
    }

    // =====================================================================================
    // Ablauf
    // =====================================================================================

    @Nullable Player player() {
        return this.minecraft == null ? null : this.minecraft.player;
    }

    /** Die gewählten Fische des Gerichts (je Fischzutat; leer, wo man keinen hat). */
    List<Item> fishChoice(Meal dish) {
        List<Item> list = new ArrayList<>();
        for (int i = 0; i < dish.needs().size(); i++) {
            Dish.Need need = dish.needs().get(i);
            if (need.fish() == null) {
                continue;
            }
            List<Item> options = this.player() == null ? List.of() : Cooking.fishChoices(this.larder(), need.fish());
            if (options.isEmpty()) {
                list.add(net.minecraft.world.item.Items.AIR);
            } else {
                list.add(options.get(Math.floorMod(this.fishPick.getOrDefault(i, 0), options.size())));
            }
        }
        return list;
    }

    Cooking.@Nullable Plan plan(Meal dish) {
        return this.player() == null ? null : Cooking.plan(this.larder(), dish, this.fishChoice(dish), this.loads(), false);
    }

    /** „Kochen“: Der Server prüft und startet den Kochgang. */
    public void cook() {
        Meal dish = this.selected;
        if (dish == null || this.mode != Mode.BOOK || !this.known(dish) || this.plan(dish) == null) {
            return;
        }
        List<String> fish = new ArrayList<>();
        for (Item item : this.fishChoice(dish)) {
            fish.add(BuiltInRegistries.ITEM.getKey(item).toString());
        }
        this.mode = Mode.WAITING;
        this.waitAge = 0.0f;
        this.focusSearch(false);
        this.cooking = this.loads();
        ClientPacketDistributor.sendToServer(new CookRequestPayload(this.pos, dish.id(), fish, this.cooking, this.spiced()));
        this.click(SoundEvents.UI_BUTTON_CLICK.value(), 1.0f);
    }

    /** Der Server hat den Kochgang begonnen: die Spiele laufen. */
    void start(int session, long seed) {
        Meal dish = this.selected;
        if (this.mode != Mode.WAITING || dish == null) {
            ClientPacketDistributor.sendToServer(new CookResultPayload(session, List.of()));
            return;
        }
        this.session = session;
        this.games.clear();
        Player player = this.player();
        float leeway = player == null ? 1.0f : Cooking.leeway(player);
        List<CookGame> kinds = dish.games(this.station);
        for (int i = 0; i < kinds.size(); i++) {
            long gameSeed = seed * 31L + i * 7919L;
            int target = this.auto == null ? -1 : this.auto[Math.min(i, this.auto.length - 1)];
            this.games.add(game(kinds.get(i), dish, gameSeed, leeway, target));
        }
        this.scores = new int[this.games.size()];
        this.gameIndex = 0;
        // (beim ersten Mal steht die Titelkarte lange genug zum Lesen da, danach geht es in der einfachen Küche gleich los)
        // (ein Spiel, das man zum ersten Mal sieht, bekommt in jedem Fall mehr Zeit)
        boolean fresh = SEEN.add(kinds.get(0));
        this.introLength = fresh ? INTRO * 1.6f : dish instanceof HomeDish ? QUICK_INTRO : INTRO;
        this.intro = this.introLength;
        this.between = -1.0f;
        this.mode = Mode.PLAYING;
        this.click(SoundEvents.UI_STONECUTTER_TAKE_RESULT, 1.0f);
    }

    static CookingGame game(CookGame kind, Meal dish, long seed, float leeway, int auto) {
        return switch (kind) {
            case STIR -> new StirGame(dish, seed, leeway, auto);
            case HEAT -> new HeatGame(dish, seed, leeway, auto);
            case FLIP -> new FlipGame(dish, seed, leeway, auto);
            case CHOP -> new ChopGame(dish, seed, leeway, auto);
            case GRILL -> new GrillGame(dish, seed, leeway, auto);
            case SURGE -> new SurgeGame(dish, seed, leeway, auto);
            case SHOVE -> new ShoveGame(dish, seed, leeway, auto);
            case TURN -> new TurnGame(dish, seed, leeway, auto);
            case ROLL -> new RollGame(dish, seed, leeway, auto);
            case GRIND -> new GrindGame(dish, seed, leeway, auto);
            case CHURN -> new ChurnGame(dish, seed, leeway, auto);
            case FILLET -> new FilletGame(dish, seed, leeway, auto);
            case DECORATE -> new DecorateGame(dish, seed, leeway, auto);
            case LAYER -> new LayerGame(dish, seed, leeway, auto);
            case SORT -> new SortGame(dish, seed, leeway, auto);
            case HERBS -> new HerbsGame(dish, seed, leeway, auto);
        };
    }

    /** Der Server meldet, was geworden ist. */
    void done(int session, int quality, int count, int score) {
        if (session != this.session) {
            return;
        }
        this.session = -1;
        if (quality < 0) {
            this.mode = Mode.BOOK;
            return;
        }
        this.resultQuality = quality;
        this.resultCount = count;
        this.resultScore = score;
        this.resultAge = 0.0f;
        this.mode = Mode.RESULT;
        DishQuality q = DishQuality.byIndex(quality);
        switch (q) {
            case MASTERFUL -> this.click(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1.0f);
            case DELICIOUS -> this.click(SoundEvents.PLAYER_LEVELUP, 1.2f);
            default -> this.click(SoundEvents.EXPERIENCE_ORB_PICKUP, 0.9f);
        }
    }

    private void advance(float dt) {
        this.age += dt;
        switch (this.mode) {
            case WAITING -> {
                this.waitAge += dt;
                if (this.waitAge > 3.0f) {
                    this.mode = Mode.BOOK;        // der Server hat abgelehnt (die Meldung steht oben)
                }
            }
            case SENDING -> {
                this.waitAge += dt;
                if (this.waitAge > 5.0f) {
                    this.mode = Mode.BOOK;
                    this.session = -1;
                }
            }
            case RESULT -> this.resultAge += dt;
            case PLAYING -> this.play(dt);
            default -> {
            }
        }
    }

    private void play(float dt) {
        CookingGame game = this.games.get(this.gameIndex);
        if (this.intro > 0.0f) {
            this.intro -= dt;
            if (this.intro <= 0.0f) {
                this.click(SoundEvents.NOTE_BLOCK_PLING.value(), 1.4f);
                if ((this.keyDown || this.mouseDown) && (game.kind() == CookGame.HEAT || game.kind() == CookGame.TURN || game.kind() == CookGame.ROLL)) {
                    // wer schon während der Titelkarte hält, schürt sofort (seit 1.1; vorher musste er erst loslassen und neu drücken)
                    game.press();
                }
            }
            return;
        }
        if (this.between >= 0.0f) {
            this.between += dt;
            if (this.between >= (this.selected instanceof HomeDish ? QUICK_BETWEEN : BETWEEN)) {
                this.between = -1.0f;
                this.gameIndex++;
                if (this.gameIndex >= this.games.size()) {
                    this.finish();
                } else {
                    this.introLength = SEEN.add(this.games.get(this.gameIndex).kind()) ? INTRO * 1.6f : INTRO;
                    this.intro = this.introLength;
                }
            }
            return;
        }
        game.advance(dt);
        if (game.finished()) {
            this.scores[this.gameIndex] = game.score();
            this.between = 0.0f;
            game.release();
        }
    }

    private void finish() {
        List<Integer> list = new ArrayList<>();
        for (int s : this.scores) {
            list.add(s);
        }
        this.gameIndex = this.games.size() - 1;
        this.mode = Mode.SENDING;
        this.waitAge = 0.0f;
        ClientPacketDistributor.sendToServer(new CookResultPayload(this.session, list));
    }

    /** Geschlossen, ehe die Spiele fertig waren: abgebrochen (es kostet nichts). */
    @Override
    public void removed() {
        if (this.session > 0 && (this.mode == Mode.PLAYING || this.mode == Mode.WAITING)) {
            ClientPacketDistributor.sendToServer(new CookResultPayload(this.session, List.of()));
            this.session = -1;
        }
        super.removed();
    }

    @Override
    public void tick() {
        super.tick();
        Player player = this.player();
        if (player == null || player.level() == null || !(player.level().getBlockState(this.pos).getBlock() instanceof KitchenStationBlock block)
                || block.station() != this.station || player.distanceToSqr(Vec3.atCenterOf(this.pos)) > (Cooking.REACH + 1.0) * (Cooking.REACH + 1.0)) {
            this.onClose();
        } else if (this.book != null && this.mode == Mode.BOOK) {
            this.book.tick();
        }
    }

    void click(SoundEvent sound, float pitch) {
        if (this.minecraft != null) {
            this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch, 0.6f));
        }
    }

    // =====================================================================================
    // Eingaben
    // =====================================================================================

    private int left() {
        return (this.width - KitchenArt.PANEL_W) / 2;
    }

    private int top() {
        return (this.height - KitchenArt.PANEL_H) / 2;
    }

    /** So groß ist das Kochbuch: Passt es nicht ins Fenster (schmale Bildschirme), wird es kleiner. */
    private float bookScale() {
        return Math.min(1.0f, Math.min((this.width - 6) / (float) (Cookbook.W + 26), (this.height - 2) / (float) Cookbook.H));
    }

    private int bookLeft() {
        return Math.max(Math.round(23 * this.bookScale()), Math.round((this.width - Cookbook.W * this.bookScale()) / 2.0f));
    }

    private int bookTop() {
        return Math.round((this.height - Cookbook.H * this.bookScale()) / 2.0f);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mx = event.x() - this.left();
        double my = event.y() - this.top();
        if (DEBUG) {
            io.github.sirschrolli.kingdomsatwar.KingdomsAtWar.LOGGER.info("[Kueche] Klick {} bei {} {} (im Fenster {} {}), Zustand {}", event.button(),
                    event.x(), event.y(), mx, my, this.mode);
        }
        if (this.mode == Mode.PLAYING) {
            this.mouseDown |= event.button() == LEFT;
            if (event.button() == LEFT && this.intro <= 0.0f && this.between < 0.0f) {
                // (genau dort, wo geklickt wurde – nicht, wo die Maus im letzten Bild war)
                this.games.get(this.gameIndex).mouse((float) mx - KitchenArt.STAGE_X, (float) my - KitchenArt.STAGE_Y);
                this.games.get(this.gameIndex).press();
            }
            return true;
        }
        if (this.mode == Mode.RESULT) {
            if (this.resultAge > 0.6f) {
                this.mode = Mode.BOOK;
                this.click(SoundEvents.UI_BUTTON_CLICK.value(), 1.0f);
            }
            return true;
        }
        if (this.mode == Mode.BOOK && this.book != null && event.button() == LEFT
                && this.book.click((event.x() - this.bookLeft()) / this.bookScale(), (event.y() - this.bookTop()) / this.bookScale(), event.hasShiftDown())) {
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    /** Die Menge um {@code by} ändern – nie mehr, als die Zutaten hergeben. */
    void change(Meal dish, int by) {
        int next = Mth.clamp(this.amount + by, 1, this.most(dish));
        if (next != this.amount) {
            this.amount = next;
            this.click(SoundEvents.UI_BUTTON_CLICK.value(), 1.6f);
        }
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        this.mouseDown &= event.button() != LEFT;
        if (this.mode == Mode.PLAYING && event.button() == LEFT) {
            this.games.get(this.gameIndex).release();
            return true;
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        if (this.mode == Mode.BOOK && this.book != null && scrollY != 0.0) {
            this.book.wheel((x - this.bookLeft()) / this.bookScale(), (int) Math.signum(scrollY), this.minecraft.hasShiftDown());
            return true;
        }
        return super.mouseScrolled(x, y, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (this.mode == Mode.BOOK && this.book != null && this.book.key(event)) {
            return true;
        }
        boolean action = event.key() == InputConstants.KEY_SPACE || event.key() == InputConstants.KEY_RETURN;
        if (action) {
            if (this.keyDown) {
                // eine gehaltene Taste meldet das Spiel immer wieder: Das sind keine neuen Schnitte – und kein neuer Kochgang (seit 1.1)
                return true;
            }
            this.keyDown = true;
            if (this.mode == Mode.PLAYING) {
                if (this.intro <= 0.0f && this.between < 0.0f) {
                    this.games.get(this.gameIndex).press();
                }
                return true;
            }
            if (this.mode == Mode.RESULT && this.resultAge > 0.6f) {
                this.mode = Mode.BOOK;
                return true;
            }
            if (this.mode == Mode.BOOK) {
                this.cook();
                return true;
            }
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean keyReleased(KeyEvent event) {
        if (event.key() == InputConstants.KEY_SPACE || event.key() == InputConstants.KEY_RETURN) {
            this.keyDown = false;
            if (this.mode == Mode.PLAYING) {
                this.games.get(this.gameIndex).release();
                return true;
            }
        }
        return super.keyReleased(event);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    // =====================================================================================
    // Zeichnen
    // =====================================================================================

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        float open = Mth.clamp(this.age / 0.3f, 0.0f, 1.0f);
        g.fillGradient(0, 0, this.width, this.height, ARGB.color(Math.round(open * 80), 12, 8, 4), ARGB.color(Math.round(open * 140), 28, 14, 6));
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        long now = Util.getMillis();
        float dt = Math.min(0.1f, (now - this.lastFrame) / 1000.0f);
        this.lastFrame = now;
        int left = this.left();
        int top = this.top();
        if (this.mode == Mode.PLAYING) {
            this.games.get(this.gameIndex).mouse(mouseX - left - KitchenArt.STAGE_X, mouseY - top - KitchenArt.STAGE_Y);
        }
        this.advance(dt);
        if (this.mode == Mode.BOOK || this.mode == Mode.WAITING) {
            if (this.selected != null && this.amount > 1) {
                // (was inzwischen verbraucht ist, lässt sich nicht mehr kochen)
                this.amount = Mth.clamp(this.amount, 1, this.most(this.selected));
            }
            if (this.book != null) {
                this.book.draw(g, this.bookLeft(), this.bookTop(), this.bookScale(), mouseX, mouseY, dt);
            }
            return;
        }
        // erst die Bühne, darüber der geschnitzte Rahmen (er verdeckt, was über den Rand ragt), dann die Schrift auf den Schildern
        int x = left + KitchenArt.STAGE_X;
        int y = top + KitchenArt.STAGE_Y;
        g.enableScissor(x, y, x + KitchenArt.STAGE_W, y + KitchenArt.STAGE_H);
        switch (this.mode) {
            case PLAYING, SENDING -> this.drawGame(g, x, y);
            case RESULT -> this.drawResult(g, x, y);
            default -> {
            }
        }
        g.disableScissor();
        StageArt.UI_PANEL.at(g, left, top);
        Component title = this.selected == null ? this.title
                : Component.translatable("kitchen.kingdomsatwar.title_dish", this.title, this.selected.title());
        g.centeredText(this.font, Component.literal(this.fit(title.getString(), 220)), left + KitchenArt.PANEL_W / 2, top + 8, 0xFFF0DCB4);
        this.drawPlaque(g, left, top);
    }

    /** Der Text, gekürzt mit „…“, wenn er nicht in {@code width} passt. */
    String fit(String text, int width) {
        if (this.font.width(text) <= width) {
            return text;
        }
        return this.font.plainSubstrByWidth(text, width - this.font.width("…")).stripTrailing() + "…";
    }

    // ------------------------------------------------------------------ die Spiele

    /** Das Schild unten: welches Spiel und was gerade zu tun ist – oder, am Ende, wie es weitergeht. */
    private void drawPlaque(GuiGraphicsExtractor g, int left, int top) {
        int x = left + 20;
        int middle = left + KitchenArt.PANEL_W / 2;
        int y = top + 184;
        if (this.mode == Mode.RESULT) {
            if (this.resultAge > 0.6f) {
                g.centeredText(this.font, Component.translatable("kitchen.kingdomsatwar.again"), middle, y + 7, 0xFFD8C8A8);
            }
            return;
        }
        CookingGame game = this.games.get(this.gameIndex);
        Component name = Component.translatable(game.kind().translationKey());
        Component step = this.games.size() > 1 ? Component.translatable("kitchen.kingdomsatwar.step", this.gameIndex + 1, this.games.size(), name) : name;
        g.text(this.font, step, x, y, 0xFFF0C868, false);
        Component esc = Component.translatable("kitchen.kingdomsatwar.escape");
        g.text(this.font, esc, left + KitchenArt.PANEL_W - 20 - this.font.width(esc), y, 0xFF9C8C74, false);
        g.text(this.font, this.fit(Component.translatable(game.hintKey()).getString(), KitchenArt.PANEL_W - 40), x, y + 14, 0xFFE4DAC8, false);
    }

    private void drawGame(GuiGraphicsExtractor g, int x, int y) {
        CookingGame game = this.games.get(this.gameIndex);
        game.render(g, this.font, x, y);
        if (this.mode == Mode.PLAYING && this.intro > 0.0f) {
            this.drawIntro(g, x, y, game);
        } else if (this.between >= 0.0f || this.mode == Mode.SENDING) {
            int alpha = Math.round(170 * Mth.clamp((this.mode == Mode.SENDING ? 1.0f : this.between) / 0.3f, 0.0f, 1.0f));
            g.fill(x, y + 54, x + KitchenArt.STAGE_W, y + 96, ARGB.color(alpha, 16, 10, 6));
            int points = this.scores[this.gameIndex];
            Component line = Component.translatable("kitchen.kingdomsatwar.points", Component.translatable(game.kind().translationKey()), points);
            g.pose().pushMatrix();
            g.pose().translate(x + KitchenArt.STAGE_W / 2.0f, y + 66.0f);
            g.pose().scale(1.5f, 1.5f);
            g.centeredText(this.font, line, 0, 0, 0xFF000000 | DishQuality.of(points).rgb);
            g.pose().popMatrix();
        }
    }

    private void drawIntro(GuiGraphicsExtractor g, int x, int y, CookingGame game) {
        float t = 1.0f - this.intro / this.introLength;
        int alpha = Math.round(200 * Mth.clamp(Math.min(t, this.intro) * 5.0f, 0.0f, 1.0f));
        g.fill(x, y, x + KitchenArt.STAGE_W, y + KitchenArt.STAGE_H, ARGB.color(alpha, 16, 10, 6));
        int text = Math.round(255 * Mth.clamp(Math.min(t, this.intro) * 5.0f, 0.0f, 1.0f));
        if (text < 8) {
            return;
        }
        CookbookArt.icon(g, 12 + game.kind().ordinal(), x + KitchenArt.STAGE_W / 2 - 14, y + 20, 28);
        g.pose().pushMatrix();
        g.pose().translate(x + KitchenArt.STAGE_W / 2.0f, y + 54.0f);
        g.pose().scale(2.0f, 2.0f);
        g.centeredText(this.font, Component.translatable(game.kind().translationKey()), 0, 0, ARGB.color(text, 0xFFE8B4));
        g.pose().popMatrix();
        List<FormattedCharSequence> lines = this.font.split(Component.translatable(game.howKey()), KitchenArt.STAGE_W - 40);
        for (int i = 0; i < lines.size(); i++) {
            g.centeredText(this.font, lines.get(i), x + KitchenArt.STAGE_W / 2, y + 80 + i * 11, ARGB.color(text, 0xE8DCC8));
        }
    }

    // ------------------------------------------------------------------ das Ergebnis

    /** Das Gericht steht auf der gedeckten Tafel und dreht sich; darunter das Band mit der Güte und die Sterne. */
    private void drawResult(GuiGraphicsExtractor g, int x, int y) {
        Meal dish = this.selected;
        if (dish == null) {
            return;
        }
        DishQuality quality = DishQuality.byIndex(this.resultQuality);
        float t = Mth.clamp(this.resultAge / 0.5f, 0.0f, 1.0f);
        int cx = x + KitchenArt.STAGE_W / 2;
        StageArt.UI_TABLE.at(g, x, y);
        // die Kerzen flackern
        for (int k = -1; k <= 1; k += 2) {
            float flicker = 0.75f + 0.15f * Mth.sin(this.resultAge * 11.0f + k) + 0.1f * Mth.sin(this.resultAge * 23.0f + k * 2.0f);
            StageArt.CONFECTIONERY_GLOW.at(g, cx + k * 72.5f, y + 37, 1.9f * flicker, 0.0f, 0xB0FFFFFF);
        }
        float bounce = 1.0f + 0.12f * Mth.sin(Mth.clamp(this.resultAge / 0.4f, 0.0f, 1.0f) * Mth.PI);
        if (quality.ordinal() >= DishQuality.DELICIOUS.ordinal()) {
            // Köstliches strahlt
            for (int i = 0; i < 12; i++) {
                StageArt.CONFECTIONERY_GLOW.draw(g, cx + Mth.cos(i * 0.5236f + this.resultAge * 0.4f) * 30.0f, y + 62 + Mth.sin(i * 0.5236f + this.resultAge * 0.4f) * 22.0f, 2.2f, 1.6f, 0.0f,
                        StageUi.white(0.30f * t));
            }
        }
        StageUi.line(g, cx - 34, y + 92, cx + 34, y + 97, 0x30000000);
        StageUi.line(g, cx - 26, y + 90, cx + 26, y + 99, 0x30000000);
        io.github.sirschrolli.kingdomsatwar.kitchen.Served served = io.github.sirschrolli.kingdomsatwar.kitchen.Served.of(dish.icon());
        if (served != null) {
            // das fertige Gericht, frisch aus der Küche, dreht sich vor aller Augen
            float wide = Math.max(served.width(), served.height() * 1.25f) / 16.0f;
            DishView.show(g, dish.icon(), cx - 70, y + 14, cx + 70, y + 112, Math.min(104.0f, 86.0f / Math.max(0.4f, wide)) * bounce, 20.0f + this.resultAge * 40.0f, 24.0f,
                    served.height() / 32.0f + 0.14f);
        } else {
            g.pose().pushMatrix();
            g.pose().translate(cx, y + 66.0f);
            g.pose().scale(3.4f * bounce, 3.4f * bounce);
            g.item(dish.icon(), -8, -8);
            g.pose().popMatrix();
        }
        // die Sterne, einer nach dem anderen
        for (int i = 0; i < 3; i++) {
            float at = this.resultAge - 0.4f - i * 0.28f;
            boolean full = i < quality.stars() && at > 0.0f;
            float pop = full ? 1.0f + 0.7f * Mth.clamp(1.0f - at / 0.25f, 0.0f, 1.0f) : 0.9f;
            (full ? StageArt.UI_STAR_GOLD : StageArt.UI_STAR_EMPTY).at(g, cx + (i - 1) * 22, y + 13 + (i == 1 ? -1 : 2), pop, 0.0f, StageUi.white(t));
            if (full && at < 0.5f) {
                for (int k = 0; k < 6; k++) {
                    float w = k * 1.047f + i;
                    StageArt.UI_SPARK.at(g, cx + (i - 1) * 22 + Mth.cos(w) * at * 44.0f, y + 13 + Mth.sin(w) * at * 34.0f, 1.0f, at * 4.0f, StageUi.white(1.0f - at * 2.0f));
                }
            }
        }
        StageArt.UI_RIBBON.at(g, cx, y + 124 + (1.0f - t) * 20.0f, StageUi.white(t));
        g.pose().pushMatrix();
        g.pose().translate(cx, y + 114.0f);
        g.pose().scale(1.25f, 1.25f);
        g.centeredText(this.font, Component.translatable(quality.translationKey()), 0, 0, ARGB.color(Math.round(255 * t), quality.rgb));
        g.pose().popMatrix();
        Component line = Component.translatable("kitchen.kingdomsatwar.result", this.resultCount, dish.title(), this.resultScore);
        g.centeredText(this.font, Component.literal(this.fit(line.getString(), 168)), cx, y + 127, ARGB.color(Math.round(255 * t), 0xFFF4DC));
        int more = dish instanceof HomeDish ? this.resultCount - dish.portions() * this.cooking : 0;
        if (more != 0) {
            // einfache Küche: ein Teil ist misslungen, oder es kam mehr heraus
            g.centeredText(this.font, Component.translatable(more < 0 ? "kitchen.kingdomsatwar.home.lost" : "kitchen.kingdomsatwar.home.more", Math.abs(more)),
                    cx, y + 141, ARGB.color(Math.round(255 * t), more < 0 ? 0xFF9C84 : 0x9CE88C));
        }
    }
}
