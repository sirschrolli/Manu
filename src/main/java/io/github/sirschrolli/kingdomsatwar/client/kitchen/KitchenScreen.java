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
 * Die Küche einer Kochstelle (1.0 Beta 9). Links die Gerichte dieser Stelle, nach Welten geordnet (ein grüner Punkt: alles da), rechts
 * das gewählte Gericht – was hineinkommt (mit Haken, was man dabeihat; bei Fischen wählt man mit den Pfeilen, welchen), was es
 * bewirkt, wie viele Portionen es gibt. „Kochen“ startet die Minispiele auf der Bühne des Fensters; danach steht da, wie es gelungen
 * ist. Esc bricht ab (dann kostet es nichts).
 *
 * <p>Zuoberst steht seit 1.1 die einfache Küche ({@link HomeDish}): Steak, Brot, Suppen … – was es bis dahin aus Werkbank und Ofen gab.
 * Dort wählt man eine Menge (Pfeile, Mausrad, „alles“) und spielt für die ganze Ladung ein einziges kurzes Minispiel.
 */
public class KitchenScreen extends Screen {
    private static final int LIST_X = 10;
    private static final int LIST_Y = 24;
    private static final int VISIBLE = 11;
    private static final int SCROLL_X = 138;
    private static final int DETAIL_X = 154;
    private static final int DETAIL_W = 150;
    private static final int NEEDS_Y = 78;
    private static final int NEED_H = 16;
    private static final int BUTTON_X = 226;
    private static final int BUTTON_Y = 180;
    /** Die Menge der einfachen Küche (seit 1.1): über dem Knopf, mit zwei Pfeilen und „alles“. */
    private static final int AMOUNT_Y = BUTTON_Y - 17;
    private static final int LESS_X = DETAIL_X + 44;
    private static final int MORE_X = DETAIL_X + 80;
    private static final int ALL_X = DETAIL_X + 100;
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

    /** Eine Zeile der Liste: eine Überschrift (eine Welt – oder ohne: die einfache Küche), oder ein Gericht. */
    private record Row(@Nullable Meal dish, Dish.@Nullable World world) {}

    private final BlockPos pos;
    private final Station station;
    private final List<Dish> dishes;
    private final List<Row> rows = new ArrayList<>();
    private final Map<Integer, Integer> fishPick = new HashMap<>();
    private int scroll;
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
    private boolean draggingScroll;
    /** Hält der Spieler gerade Leertaste (oder Eingabe) oder die Maustaste – auch schon während der Titelkarte? */
    private boolean keyDown;
    private boolean mouseDown;
    /** Nur für Vorführungen: wie gut die Spiele von selbst laufen (sonst {@code null}). */
    private int @Nullable [] auto;
    /** Seit 1.0 Beta 11: welche Gerichte man auf dieser Welt kochen kann ({@code null}: alle – Kreativmodus, Vorführungen). */
    private @Nullable Set<String> known;

    /** Für Vorführungen in der eigenen Welt: Die einfachen Gerichte kennt dort schon der Server im selben Spiel. */
    public KitchenScreen(BlockPos pos, Station station) {
        this(pos, station, HomeCooking.of(station));
    }

    /** {@code home}: die Gerichte der einfachen Küche an dieser Stelle (vom Server). */
    public KitchenScreen(BlockPos pos, Station station, List<HomeDish> home) {
        super(Component.translatable(station.translationKey()));
        this.pos = pos.immutable();
        this.station = station;
        this.dishes = Dishes.of(station);
        if (!home.isEmpty()) {
            this.rows.add(new Row(null, null));
            for (HomeDish dish : home) {
                this.rows.add(new Row(dish, null));
            }
        }
        Dish.World last = null;
        for (Dish dish : this.dishes) {
            if (dish.world() != last) {
                this.rows.add(new Row(null, dish.world()));
                last = dish.world();
            }
            this.rows.add(new Row(dish, dish.world()));
        }
        this.selected = !home.isEmpty() ? home.get(0) : this.dishes.isEmpty() ? null : this.dishes.get(0);
    }

    /** So viele Ladungen des gewählten Gerichts sollen es werden. */
    private int loads() {
        return this.selected instanceof HomeDish ? this.amount : 1;
    }

    /** So viele Ladungen geben die Zutaten her (mindestens 1, damit man sieht, was fehlt). */
    private int most(HomeDish dish) {
        Player player = this.player();
        return player == null ? 1 : Math.max(1, Cooking.most(player, dish));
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
            for (Dish dish : this.dishes) {
                if (known.contains(dish.id())) {
                    this.selected = dish;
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
        for (int i = 0; i < this.rows.size(); i++) {
            if (this.rows.get(i).dish() == dish) {
                this.scroll = Mth.clamp(i - 2, 0, this.maxScroll());
            }
        }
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

    private @Nullable Player player() {
        return this.minecraft == null ? null : this.minecraft.player;
    }

    /** Die gewählten Fische des Gerichts (je Fischzutat; leer, wo man keinen hat). */
    private List<Item> fishChoice(Meal dish) {
        List<Item> list = new ArrayList<>();
        Player player = this.player();
        int fishIndex = 0;
        for (int i = 0; i < dish.needs().size(); i++) {
            Dish.Need need = dish.needs().get(i);
            if (need.fish() == null) {
                continue;
            }
            List<Item> options = player == null ? List.of() : Cooking.fishChoices(player, need.fish());
            if (options.isEmpty()) {
                list.add(net.minecraft.world.item.Items.AIR);
            } else {
                list.add(options.get(Math.floorMod(this.fishPick.getOrDefault(i, 0), options.size())));
            }
            fishIndex++;
        }
        return list;
    }

    private Cooking.@Nullable Plan plan(Meal dish) {
        Player player = this.player();
        return player == null ? null : Cooking.plan(player, dish, this.fishChoice(dish), this.loads());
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
        this.cooking = this.loads();
        ClientPacketDistributor.sendToServer(new CookRequestPayload(this.pos, dish.id(), fish, this.cooking));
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
        for (int i = 0; i < dish.games().size(); i++) {
            CookGame kind = dish.games().get(i);
            long gameSeed = seed * 31L + i * 7919L;
            int target = this.auto == null ? -1 : this.auto[Math.min(i, this.auto.length - 1)];
            this.games.add(switch (kind) {
                case STIR -> new StirGame(dish, gameSeed, leeway, target);
                case HEAT -> new HeatGame(dish, gameSeed, leeway, target);
                case FLIP -> new FlipGame(dish, gameSeed, leeway, target);
                case CHOP -> new ChopGame(dish, gameSeed, leeway, target);
            });
        }
        this.scores = new int[this.games.size()];
        this.gameIndex = 0;
        // (beim ersten Mal steht die Titelkarte lange genug zum Lesen da, danach geht es in der einfachen Küche gleich los)
        this.introLength = dish instanceof HomeDish && !SEEN.add(dish.games().get(0)) ? QUICK_INTRO : INTRO;
        this.intro = this.introLength;
        this.between = -1.0f;
        this.mode = Mode.PLAYING;
        this.click(SoundEvents.UI_STONECUTTER_TAKE_RESULT, 1.0f);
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
                if ((this.keyDown || this.mouseDown) && game.kind() == CookGame.HEAT) {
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
                    this.intro = INTRO;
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
        }
    }

    private void click(SoundEvent sound, float pitch) {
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

    private int maxScroll() {
        return Math.max(0, this.rows.size() - VISIBLE);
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
        if (this.mode != Mode.BOOK || event.button() != LEFT) {
            return super.mouseClicked(event, doubleClick);
        }
        // die Liste
        if (mx >= LIST_X && mx < LIST_X + KitchenArt.ROW_W && my >= LIST_Y && my < LIST_Y + VISIBLE * KitchenArt.ROW_H) {
            int index = this.scroll + (int) ((my - LIST_Y) / KitchenArt.ROW_H);
            if (index < this.rows.size() && this.rows.get(index).dish() != null) {
                if (this.selected != this.rows.get(index).dish()) {
                    this.amount = 1;
                }
                this.selected = this.rows.get(index).dish();
                this.fishPick.clear();
                this.click(SoundEvents.UI_BUTTON_CLICK.value(), 1.4f);
            }
            return true;
        }
        // der Schieber
        if (mx >= SCROLL_X && mx < SCROLL_X + KitchenArt.KNOB_W + 2 && my >= LIST_Y && my < LIST_Y + VISIBLE * KitchenArt.ROW_H) {
            this.draggingScroll = true;
            this.scrollTo(my);
            return true;
        }
        Meal dish = this.selected;
        if (dish instanceof HomeDish home && my >= AMOUNT_Y - 3 && my < AMOUNT_Y + 12 && mx >= LESS_X - 4 && mx < DETAIL_X + DETAIL_W) {
            // die Menge: weniger, mehr (mit Umschalt in Zehnern), alles
            int step = event.hasShiftDown() ? 10 : 1;
            if (mx < LESS_X + 12) {
                this.change(home, -step);
            } else if (mx >= MORE_X - 4 && mx < MORE_X + 12) {
                this.change(home, step);
            } else if (mx >= ALL_X) {
                this.change(home, HomeDish.MOST);
            }
            return true;
        }
        if (dish != null) {
            // die Pfeile der Fischzutaten
            for (int i = 0; i < dish.needs().size(); i++) {
                if (dish.needs().get(i).fish() == null) {
                    continue;
                }
                int ry = NEEDS_Y + i * NEED_H;
                if (my >= ry && my < ry + NEED_H) {
                    if (mx >= DETAIL_X + DETAIL_W - 20 && mx < DETAIL_X + DETAIL_W - 11) {
                        this.fishPick.merge(i, -1, Integer::sum);
                        this.click(SoundEvents.UI_BUTTON_CLICK.value(), 1.6f);
                        return true;
                    }
                    if (mx >= DETAIL_X + DETAIL_W - 10 && mx < DETAIL_X + DETAIL_W) {
                        this.fishPick.merge(i, 1, Integer::sum);
                        this.click(SoundEvents.UI_BUTTON_CLICK.value(), 1.6f);
                        return true;
                    }
                }
            }
            if (mx >= BUTTON_X && mx < BUTTON_X + KitchenArt.BUTTON_W && my >= BUTTON_Y && my < BUTTON_Y + KitchenArt.BUTTON_H) {
                this.cook();
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    /** Die Menge um {@code by} ändern – nie mehr, als die Zutaten hergeben. */
    private void change(HomeDish dish, int by) {
        int next = Mth.clamp(this.amount + by, 1, this.most(dish));
        if (next != this.amount) {
            this.amount = next;
            this.click(SoundEvents.UI_BUTTON_CLICK.value(), 1.6f);
        }
    }

    private void scrollTo(double my) {
        float t = (float) ((my - LIST_Y - KitchenArt.KNOB_H / 2.0) / (VISIBLE * KitchenArt.ROW_H - KitchenArt.KNOB_H));
        this.scroll = Mth.clamp(Math.round(t * this.maxScroll()), 0, this.maxScroll());
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (this.draggingScroll) {
            this.scrollTo(event.y() - this.top());
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        this.draggingScroll = false;
        this.mouseDown &= event.button() != LEFT;
        if (this.mode == Mode.PLAYING && event.button() == LEFT) {
            this.games.get(this.gameIndex).release();
            return true;
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        if (this.mode == Mode.BOOK) {
            if (this.selected instanceof HomeDish home && x - this.left() >= DETAIL_X - 6) {
                // über dem Rezept stellt das Mausrad die Menge
                this.change(home, (int) Math.signum(scrollY) * (this.minecraft.hasShiftDown() ? 10 : 1));
                return true;
            }
            this.scroll = Mth.clamp(this.scroll - (int) Math.signum(scrollY), 0, this.maxScroll());
            return true;
        }
        return super.mouseScrolled(x, y, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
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
        // im Kochbuch zwei Felder (Liste und Rezept), beim Kochen und für das Ergebnis eines über die ganze Breite
        boolean book = this.mode == Mode.BOOK || this.mode == Mode.WAITING;
        KitchenArt.book(g, left, top, 0, book ? 0 : KitchenArt.PANEL_PLAY_V, KitchenArt.PANEL_W, KitchenArt.PANEL_H);
        Component title = this.mode == Mode.BOOK || this.selected == null ? this.title
                : Component.translatable("kitchen.kingdomsatwar.title_dish", this.title, this.selected.title());
        g.centeredText(this.font, title, left + KitchenArt.PANEL_W / 2, top + 8, 0xFFF0DCB4);
        switch (this.mode) {
            case BOOK, WAITING -> this.drawBook(g, left, top, mouseX, mouseY);
            case PLAYING, SENDING -> this.drawGame(g, left, top);
            case RESULT -> this.drawResult(g, left, top);
        }
    }

    // ------------------------------------------------------------------ das Kochbuch

    private void drawBook(GuiGraphicsExtractor g, int left, int top, int mouseX, int mouseY) {
        int mx = mouseX - left;
        int my = mouseY - top;
        Player player = this.player();
        // die Liste
        for (int i = 0; i < VISIBLE && this.scroll + i < this.rows.size(); i++) {
            Row row = this.rows.get(this.scroll + i);
            int x = left + LIST_X;
            int y = top + LIST_Y + i * KitchenArt.ROW_H;
            if (row.dish() == null) {
                KitchenArt.book(g, x, y, KitchenArt.ROW_U, KitchenArt.ROW_HEADER_V, KitchenArt.ROW_W, KitchenArt.ROW_H);
                if (row.world() == null) {
                    // die einfache Küche: statt eines Wappens ein kleines Brot
                    g.pose().pushMatrix();
                    g.pose().translate(x + 4, y + 3);
                    g.pose().scale(0.5625f, 0.5625f);
                    g.item(new ItemStack(net.minecraft.world.item.Items.BREAD), 0, 0);
                    g.pose().popMatrix();
                } else {
                    KitchenArt.book(g, x + 4, y + 3, KitchenArt.EMBLEM_U + row.world().ordinal() * 9, KitchenArt.EMBLEM_V, 9, 9);
                }
                g.text(this.font, group(row.world()), x + 16, y + 4, 0xFFE8C878, false);
                continue;
            }
            Meal dish = row.dish();
            boolean hovered = mx >= LIST_X && mx < LIST_X + KitchenArt.ROW_W && my >= LIST_Y + i * KitchenArt.ROW_H
                    && my < LIST_Y + (i + 1) * KitchenArt.ROW_H;
            if (dish == this.selected) {
                KitchenArt.book(g, x, y, KitchenArt.ROW_U, KitchenArt.ROW_SELECTED_V, KitchenArt.ROW_W, KitchenArt.ROW_H);
            } else if (hovered) {
                KitchenArt.book(g, x, y, KitchenArt.ROW_U, KitchenArt.ROW_HOVER_V, KitchenArt.ROW_W, KitchenArt.ROW_H);
            }
            boolean known = this.known(dish);
            g.item(dish.icon(), x + 1, y);
            if (!known) {
                // das Rezept fehlt: das Gericht verblasst, darüber ein kleines Schloss
                g.fill(x + 1, y, x + 17, y + 16, 0xB0281C14);
                lock(g, x + 10, y + 8);
            }
            boolean ready = known && player != null && Cooking.plan(player, dish, this.fishChoice(dish)) != null;
            String name = this.fit(dish.title().getString(), KitchenArt.ROW_W - 30);
            g.text(this.font, name, x + 19, y + 4, ready ? 0xFFF4E8D0 : known ? 0xFFA89880 : 0xFF6E6252, false);
            if (ready) {
                g.fill(x + KitchenArt.ROW_W - 8, y + 6, x + KitchenArt.ROW_W - 4, y + 10, 0xFF6CD060);
                g.fill(x + KitchenArt.ROW_W - 8, y + 6, x + KitchenArt.ROW_W - 5, y + 7, 0xFFB0F0A0);
            }
        }
        // der Schieber
        int span = VISIBLE * KitchenArt.ROW_H - KitchenArt.KNOB_H;
        int knob = this.maxScroll() == 0 ? 0 : Math.round(span * this.scroll / (float) this.maxScroll());
        KitchenArt.book(g, left + SCROLL_X, top + LIST_Y + knob, KitchenArt.KNOB_U + (this.draggingScroll ? KitchenArt.KNOB_W + 2 : 0), 0,
                KitchenArt.KNOB_W, KitchenArt.KNOB_H);
        Meal dish = this.selected;
        if (dish != null) {
            if (dish instanceof HomeDish home) {
                // (was inzwischen verbraucht ist, lässt sich nicht mehr kochen)
                this.amount = Mth.clamp(this.amount, 1, this.most(home));
            }
            this.drawDetail(g, left, top, mx, my, dish, player);
        }
        this.tooltips(g, left, top, mouseX, mouseY, player);
    }

    /** Ein kleines Schloss (7 × 8 Pixel), mittig um {@code cx}, {@code cy}: ein Bügel und ein Körper aus Messing. */
    private static void lock(GuiGraphicsExtractor g, int cx, int cy) {
        int x = cx - 3;
        int y = cy - 4;
        // der Bügel
        g.fill(x + 1, y, x + 6, y + 1, 0xFF3A2E22);
        g.fill(x + 1, y + 1, x + 2, y + 3, 0xFF3A2E22);
        g.fill(x + 5, y + 1, x + 6, y + 3, 0xFF3A2E22);
        g.fill(x + 2, y + 1, x + 5, y + 2, 0xFFB8A890);
        // der Körper
        g.fill(x, y + 3, x + 7, y + 8, 0xFF3A2E22);
        g.fill(x + 1, y + 4, x + 6, y + 7, 0xFFD8A840);
        g.fill(x + 1, y + 4, x + 6, y + 5, 0xFFF4D070);
        g.fill(x + 3, y + 5, x + 4, y + 7, 0xFF5A4020);
    }

    /** Der Text, gekürzt mit „…“, wenn er nicht in {@code width} passt. */
    private String fit(String text, int width) {
        if (this.font.width(text) <= width) {
            return text;
        }
        return this.font.plainSubstrByWidth(text, width - this.font.width("…")).stripTrailing() + "…";
    }

    /** Der Name einer Gruppe der Liste: eine Welt – oder ohne Welt die einfache Küche. */
    private static Component group(Dish.@Nullable World world) {
        return Component.translatable(world == null ? "kitchen.kingdomsatwar.home" : world.translationKey());
    }

    /** Wie hoch eine Zeile der Zutaten ist: Haben sie neben der Menge nicht alle Platz (das Festmahl hat acht), rücken sie zusammen. */
    private static int needHeight(Meal dish) {
        return dish instanceof HomeDish ? Math.min(NEED_H, (AMOUNT_Y - 4 - NEEDS_Y) / Math.max(1, dish.needs().size())) : NEED_H;
    }

    private void drawDetail(GuiGraphicsExtractor g, int left, int top, int mx, int my, Meal dish, @Nullable Player player) {
        int x = left + DETAIL_X;
        int y = top + 26;
        ItemStack stack = dish.icon();
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(2.0f, 2.0f);
        g.item(stack, 0, 0);
        g.pose().popMatrix();
        List<FormattedCharSequence> name = this.font.split(dish.title(), DETAIL_W - 38);
        int ny = y + (name.size() > 1 ? 1 : 5);
        for (int i = 0; i < Math.min(2, name.size()); i++) {
            g.text(this.font, name.get(i), x + 36, ny + i * 10, 0xFFFFF0D0, false);
        }
        g.text(this.font, group(dish instanceof Dish big ? big.world() : null), x + 36, ny + Math.min(2, name.size()) * 10 + 1, 0xFFB8A888, false);
        // die Spiele
        int gx = x;
        int gy = top + 60;
        for (CookGame game : dish.games()) {
            KitchenArt.book(g, gx, gy, KitchenArt.GAME_ICON_U + game.ordinal() * 16, KitchenArt.GAME_ICON_V, 16, 16);
            Component label = Component.translatable(game.translationKey());
            g.text(this.font, label, gx + 18, gy + 4, 0xFFE8D8B8, false);
            gx += 24 + this.font.width(label);
        }
        // die Zutaten
        Cooking.Plan plan = this.plan(dish);
        List<Item> fishChoice = this.fishChoice(dish);
        int fishIndex = 0;
        int rowHeight = needHeight(dish);
        float size = Math.min(1.0f, rowHeight / 16.0f);
        for (int i = 0; i < dish.needs().size(); i++) {
            Dish.Need need = dish.needs().get(i);
            int ry = top + NEEDS_Y + i * rowHeight;
            if (need.fish() != null) {
                Item chosen = fishIndex < fishChoice.size() ? fishChoice.get(fishIndex) : net.minecraft.world.item.Items.AIR;
                fishIndex++;
                this.drawFishNeed(g, x, ry, need, chosen, player);
                continue;
            }
            List<Item> examples = need.examples();
            Item shown = examples.get((int) (this.age / 1.2f) % examples.size());
            g.pose().pushMatrix();
            g.pose().translate(x, ry);
            g.pose().scale(size, size);
            g.item(new ItemStack(shown), 0, 0);
            g.pose().popMatrix();
            int have = player == null ? 0 : Cooking.count(player, need);
            int wanted = need.count() * this.loads();
            MutableComponent label = Component.literal(wanted + "× ").append(new ItemStack(shown).getHoverName());
            String text = this.fit(label.getString(), DETAIL_W - 34);
            int ty = ry + Math.max(0, (rowHeight - 8) / 2);
            g.text(this.font, text, x + 18, ty, have >= wanted ? 0xFFF0E4CC : 0xFFE08C7C, false);
            KitchenArt.book(g, x + DETAIL_W - 10, ty, have >= wanted ? KitchenArt.CHECK_U : KitchenArt.CROSS_U, KitchenArt.MARK_V, 9, 9);
        }
        if (dish instanceof HomeDish home) {
            this.drawAmount(g, left, top, mx, my, home);
        } else if (dish instanceof Dish big) {
            // was es bewirkt
            int ey = top + NEEDS_Y + dish.needs().size() * NEED_H + 2;
            List<MobEffectInstance> effects = big.effectInstances(DishQuality.SIMPLE);
            for (int i = 0; i < Math.min(2, effects.size()) && ey < top + BUTTON_Y - 9; i++) {
                Component line = DishItem.effectLine(effects.get(i));
                String text = this.font.plainSubstrByWidth(line.getString(), DETAIL_W - 4) + (i == 1 && effects.size() > 2 ? " …" : "");
                g.text(this.font, text, x, ey, 0xFF8CB4FF, false);
                ey += 10;
            }
            if (effects.isEmpty() && ey < top + BUTTON_Y - 9) {
                g.text(this.font, Component.translatable("kitchen.kingdomsatwar.filling"), x, ey, 0xFF9CC88C, false);
            }
        }
        // Sättigung und Portionen, und der Knopf – oder: das Rezept fehlt noch
        boolean known = this.known(dish);
        if (known) {
            g.text(this.font, Component.translatable("kitchen.kingdomsatwar.portions", dish.portions() * this.loads()), x, top + BUTTON_Y + 6, 0xFFC8B898, false);
        } else {
            lock(g, x + 5, top + BUTTON_Y + 9);
            List<FormattedCharSequence> lines = this.font.split(Component.translatable("kitchen.kingdomsatwar.recipe_missing"), BUTTON_X - DETAIL_X - 14);
            for (int i = 0; i < Math.min(2, lines.size()); i++) {
                g.text(this.font, lines.get(i), x + 12, top + BUTTON_Y + 1 + i * 9 + (lines.size() == 1 ? 5 : 0), 0xFFE0A070, false);
            }
        }
        boolean ready = known && plan != null && this.mode == Mode.BOOK;
        boolean hover = mx >= BUTTON_X && mx < BUTTON_X + KitchenArt.BUTTON_W && my >= BUTTON_Y && my < BUTTON_Y + KitchenArt.BUTTON_H;
        int v = !ready ? KitchenArt.BUTTON_V + 2 * KitchenArt.BUTTON_H : hover ? KitchenArt.BUTTON_V + KitchenArt.BUTTON_H : KitchenArt.BUTTON_V;
        KitchenArt.book(g, left + BUTTON_X, top + BUTTON_Y, KitchenArt.BUTTON_U, v, KitchenArt.BUTTON_W, KitchenArt.BUTTON_H);
        Component label = Component.translatable(this.mode == Mode.WAITING ? "kitchen.kingdomsatwar.waiting" : "kitchen.kingdomsatwar.cook");
        g.centeredText(this.font, label, left + BUTTON_X + KitchenArt.BUTTON_W / 2, top + BUTTON_Y + 6, ready ? 0xFFFFF4DC : 0xFF8C8070);
    }

    /** Die Menge der einfachen Küche: „Menge ‹ 12 › alles“. */
    private void drawAmount(GuiGraphicsExtractor g, int left, int top, int mx, int my, HomeDish dish) {
        int y = top + AMOUNT_Y;
        int most = this.most(dish);
        boolean row = my >= AMOUNT_Y - 3 && my < AMOUNT_Y + 12;
        g.text(this.font, Component.translatable("kitchen.kingdomsatwar.home.amount"), left + DETAIL_X, y, 0xFFE8D8B8, false);
        if (this.amount > 1) {
            KitchenArt.book(g, left + LESS_X, y, KitchenArt.ARROW_L_U, KitchenArt.MARK_V, 7, 9);
        }
        g.centeredText(this.font, Component.literal(Integer.toString(this.amount)), left + (LESS_X + MORE_X + 7) / 2, y, 0xFFFFF0D0);
        if (this.amount < most) {
            KitchenArt.book(g, left + MORE_X, y, KitchenArt.ARROW_R_U, KitchenArt.MARK_V, 7, 9);
        }
        // „alles“: so viel, wie die Zutaten hergeben
        Component all = Component.translatable("kitchen.kingdomsatwar.home.all").append(" (" + most + ")");
        boolean over = row && mx >= ALL_X && mx < DETAIL_X + DETAIL_W;
        g.text(this.font, all, left + ALL_X, y, this.amount == most ? 0xFF8C8070 : over ? 0xFFFFF4DC : 0xFFE8C878, false);
        if (this.amount != most) {
            g.fill(left + ALL_X, y + 9, left + ALL_X + this.font.width(all), y + 10, over ? 0xFFFFF4DC : 0x80E8C878);
        }
    }

    private void drawFishNeed(GuiGraphicsExtractor g, int x, int y, Dish.Need need, Item chosen, @Nullable Player player) {
        FishGroup group = need.fish();
        boolean have = chosen != net.minecraft.world.item.Items.AIR;
        if (have) {
            g.item(new ItemStack(chosen), x, y);
        } else {
            List<Item> samples = need.examples();
            if (!samples.isEmpty()) {
                g.item(new ItemStack(samples.get((int) (this.age / 1.2f) % samples.size())), x, y);
                g.fill(x, y, x + 16, y + 16, 0x80201810);
            }
        }
        Component label;
        int color;
        if (have) {
            FishSpecies species = FishGroup.species(new ItemStack(chosen));
            label = new ItemStack(chosen).getHoverName();
            color = species == null ? 0xFFF0E4CC : 0xFF000000 | species.rarity().color;
        } else {
            label = Component.translatable(group.translationKey());
            color = 0xFFE08C7C;
        }
        int choices = player == null ? 0 : Cooking.fishChoices(player, group).size();
        int room = DETAIL_W - 18 - (choices > 1 ? 22 : 12);
        g.text(this.font, this.fit(label.getString(), room), x + 18, y + 4, color, false);
        if (choices > 1) {
            KitchenArt.book(g, x + DETAIL_W - 20, y + 4, KitchenArt.ARROW_L_U, KitchenArt.MARK_V, 7, 9);
            KitchenArt.book(g, x + DETAIL_W - 9, y + 4, KitchenArt.ARROW_R_U, KitchenArt.MARK_V, 7, 9);
        } else {
            KitchenArt.book(g, x + DETAIL_W - 10, y + 4, have ? KitchenArt.CHECK_U : KitchenArt.CROSS_U, KitchenArt.MARK_V, 9, 9);
        }
    }

    private void tooltips(GuiGraphicsExtractor g, int left, int top, int mouseX, int mouseY, @Nullable Player player) {
        int mx = mouseX - left;
        int my = mouseY - top;
        // ein Gericht der Liste
        if (mx >= LIST_X && mx < LIST_X + KitchenArt.ROW_W && my >= LIST_Y && my < LIST_Y + VISIBLE * KitchenArt.ROW_H) {
            int index = this.scroll + (my - LIST_Y) / KitchenArt.ROW_H;
            if (index < this.rows.size() && this.rows.get(index).dish() != null) {
                g.setTooltipForNextFrame(this.font, this.rows.get(index).dish().icon(), mouseX, mouseY);
            }
            return;
        }
        Meal dish = this.selected;
        if (dish == null) {
            return;
        }
        if (dish instanceof HomeDish && mx >= DETAIL_X && mx < DETAIL_X + DETAIL_W && my >= AMOUNT_Y - 3 && my < AMOUNT_Y + 12) {
            g.setTooltipForNextFrame(this.font, Component.translatable("kitchen.kingdomsatwar.home.amount_hint"), mouseX, mouseY);
            return;
        }
        // das große Bild: das Gericht mit allem, was es bewirkt
        if (mx >= DETAIL_X && mx < DETAIL_X + 32 && my >= 26 && my < 58) {
            g.setTooltipForNextFrame(this.font, dish.icon(), mouseX, mouseY);
            return;
        }
        int rowHeight = needHeight(dish);
        for (int i = 0; i < dish.needs().size(); i++) {
            int ry = NEEDS_Y + i * rowHeight;
            if (my < ry || my >= ry + rowHeight || mx < DETAIL_X || mx >= DETAIL_X + DETAIL_W - 22) {
                continue;
            }
            Dish.Need need = dish.needs().get(i);
            List<Component> lines = new ArrayList<>();
            if (need.fish() != null) {
                lines.add(Component.translatable(need.fish().translationKey()).withStyle(ChatFormatting.GOLD));
                lines.add(Component.translatable("kitchen.kingdomsatwar.fish_hint").withStyle(ChatFormatting.GRAY));
                lines.add(Component.translatable("kitchen.kingdomsatwar.fish_bonus").withStyle(ChatFormatting.DARK_AQUA));
            } else {
                List<Item> examples = need.examples();
                for (Item item : examples.subList(0, Math.min(8, examples.size()))) {
                    lines.add(new ItemStack(item).getHoverName());
                }
                if (examples.size() > 8) {
                    lines.add(Component.literal("…"));
                }
                if (player != null) {
                    lines.add(Component.translatable("kitchen.kingdomsatwar.have", Cooking.count(player, need), need.count() * this.loads())
                            .withStyle(ChatFormatting.GRAY));
                }
            }
            g.setTooltipForNextFrame(this.font, lines, java.util.Optional.empty(), mouseX, mouseY);
            return;
        }
    }

    // ------------------------------------------------------------------ die Spiele

    private void drawGame(GuiGraphicsExtractor g, int left, int top) {
        int x = left + KitchenArt.STAGE_X;
        int y = top + KitchenArt.STAGE_Y;
        CookingGame game = this.games.get(this.gameIndex);
        game.render(g, this.font, x, y);
        // unten: welches Spiel, wie es geht
        Component step = Component.translatable("kitchen.kingdomsatwar.step", this.gameIndex + 1, this.games.size(),
                Component.translatable(game.kind().translationKey()));
        g.text(this.font, step, x + 2, y + KitchenArt.STAGE_H + 8, 0xFFE8C878, false);
        Component hint = Component.translatable(game.hintKey());
        int hw = this.font.width(hint);
        g.text(this.font, hint, x + KitchenArt.STAGE_W - hw - 2, y + KitchenArt.STAGE_H + 8, 0xFFB8AEA4, false);
        Component esc = Component.translatable("kitchen.kingdomsatwar.escape");
        g.centeredText(this.font, esc, left + KitchenArt.PANEL_W / 2, y + KitchenArt.STAGE_H + 24, 0xFF8C8478);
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
        KitchenArt.book(g, x + KitchenArt.STAGE_W / 2 - 8, y + 30, KitchenArt.GAME_ICON_U + game.kind().ordinal() * 16, KitchenArt.GAME_ICON_V, 16, 16,
                ARGB.color(text, 255, 255, 255));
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

    private void drawResult(GuiGraphicsExtractor g, int left, int top) {
        Meal dish = this.selected;
        if (dish == null) {
            return;
        }
        DishQuality quality = DishQuality.byIndex(this.resultQuality);
        int x = left + KitchenArt.STAGE_X;
        int y = top + KitchenArt.STAGE_Y;
        float t = Mth.clamp(this.resultAge / 0.5f, 0.0f, 1.0f);
        g.fill(x, y, x + KitchenArt.STAGE_W, y + KitchenArt.STAGE_H, ARGB.color(Math.round(150 * t), 16, 10, 6));
        // das Band, darauf das Gericht
        KitchenArt.book(g, x + (KitchenArt.STAGE_W - KitchenArt.RIBBON_W) / 2, y + 74, 0, KitchenArt.RIBBON_V, KitchenArt.RIBBON_W, KitchenArt.RIBBON_H,
                ARGB.color(Math.round(255 * t), 255, 255, 255));
        float bounce = 1.0f + 0.12f * Mth.sin(Mth.clamp(this.resultAge / 0.4f, 0.0f, 1.0f) * Mth.PI);
        g.pose().pushMatrix();
        g.pose().translate(x + KitchenArt.STAGE_W / 2.0f, y + 40.0f);
        g.pose().scale(3.0f * bounce, 3.0f * bounce);
        g.item(dish instanceof Dish big ? big.make(quality, 1) : dish.icon(), -8, -8);
        g.pose().popMatrix();
        g.pose().pushMatrix();
        g.pose().translate(x + KitchenArt.STAGE_W / 2.0f, y + 82.0f);
        g.pose().scale(1.5f, 1.5f);
        g.centeredText(this.font, Component.translatable(quality.translationKey()), 0, 0, ARGB.color(Math.round(255 * t), quality.rgb));
        g.pose().popMatrix();
        // die Sterne
        int sx = x + KitchenArt.STAGE_W / 2 - 15;
        for (int i = 0; i < 3; i++) {
            boolean full = i < quality.stars() && this.resultAge > 0.4f + i * 0.25f;
            KitchenArt.book(g, sx + i * 11, y + 98, full ? KitchenArt.STAR_U : KitchenArt.STAR_EMPTY_U, KitchenArt.MARK_V, 9, 9,
                    ARGB.color(Math.round(255 * t), 255, 255, 255));
        }
        g.centeredText(this.font, Component.translatable("kitchen.kingdomsatwar.result", this.resultCount, dish.title(), this.resultScore),
                x + KitchenArt.STAGE_W / 2, y + 116, ARGB.color(Math.round(255 * t), 0xF0DCB4));
        int more = dish instanceof HomeDish ? this.resultCount - dish.portions() * this.cooking : 0;
        if (more != 0) {
            // einfache Küche: ein Teil ist misslungen, oder es kam mehr heraus
            g.centeredText(this.font, Component.translatable(more < 0 ? "kitchen.kingdomsatwar.home.lost" : "kitchen.kingdomsatwar.home.more", Math.abs(more)),
                    x + KitchenArt.STAGE_W / 2, y + 128, ARGB.color(Math.round(255 * t), more < 0 ? 0xFF9C84 : 0x9CE88C));
        }
        if (this.resultAge > 0.6f) {
            g.centeredText(this.font, Component.translatable("kitchen.kingdomsatwar.again"), left + KitchenArt.PANEL_W / 2, y + KitchenArt.STAGE_H + 16,
                    0xFFB8AEA4);
        }
    }
}
