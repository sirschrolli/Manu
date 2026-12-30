package io.github.sirschrolli.kingdomsatwar.client.kitchen;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.sirschrolli.kingdomsatwar.client.kitchen.CookbookArt.Mark;
import io.github.sirschrolli.kingdomsatwar.fishing.FishSpecies;
import io.github.sirschrolli.kingdomsatwar.kitchen.CookGame;
import io.github.sirschrolli.kingdomsatwar.kitchen.Cooking;
import io.github.sirschrolli.kingdomsatwar.kitchen.Dish;
import io.github.sirschrolli.kingdomsatwar.kitchen.DishItem;
import io.github.sirschrolli.kingdomsatwar.kitchen.DishQuality;
import io.github.sirschrolli.kingdomsatwar.kitchen.FishGroup;
import io.github.sirschrolli.kingdomsatwar.kitchen.HomeDish;
import io.github.sirschrolli.kingdomsatwar.kitchen.Meal;
import io.github.sirschrolli.kingdomsatwar.kitchen.Served;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;

/**
 * Das aufgeschlagene Kochbuch (2.0). <b>Links</b> die Gerichte dieser Kochstelle als große Bilder, zwanzig je Seite: ein grünes Häkchen heißt „alles da“, ein
 * Schloss „das Rezept fehlt noch“. Die Lesezeichen am Rand wählen eine Gruppe – alles, was man gerade kochen kann, die Lieblingsgerichte, die einfache Küche,
 * jede Welt –, die Suche findet Gerichte auch nach ihren Zutaten (einfach lostippen). <b>Rechts</b> das gewählte Gericht: Es dreht sich vor einem Gemälde, daneben
 * stehen Name, Sättigung, Minispiele und Wirkung, darunter die Zutaten; am roten Bändchen merkt man es sich.
 */
final class Cookbook {
    static final int W = CookbookArt.BOOK_W;
    static final int H = CookbookArt.BOOK_H;
    private static final int COLUMNS = 5;
    private static final int ROWS = 4;
    private static final int PAGE = COLUMNS * ROWS;
    private static final int GRID_X = 18;
    private static final int GRID_Y = 47;
    private static final int STEP_X = 34;
    private static final int STEP_Y = 36;
    private static final int TAB_X = -20;
    private static final int TAB_Y = 7;
    private static final int TAB_STEP = 18;
    private static final int SEARCH_X = 18;
    private static final int SEARCH_Y = 31;
    private static final int TURN_Y = 201;
    /** Die rechte Seite. */
    private static final int RIGHT = 207;
    private static final int RIGHT_W = 172;
    private static final int FRAME_Y = 12;
    private static final int RIBBON_X = 366;
    private static final int NEEDS_Y = 122;
    private static final int BUTTON_X = 301;
    private static final int BUTTON_Y = 199;
    private static final int AMOUNT_Y = 185;
    /** Die Prise Gewürz, rechts neben den Minispielen. */
    private static final int SPICE_X = RIGHT + RIGHT_W - 18;
    private static final int SPICE_Y = 72;
    private static final int LESS_X = RIGHT + 42;
    private static final int MORE_X = RIGHT + 78;
    private static final int ALL_X = RIGHT + 96;

    /** Die Lesezeichen am linken Rand (in der Reihenfolge ihrer Bilder). */
    enum Tab {
        ALL, READY, FAVOURITES, HOME, OVERWORLD, NETHER, END, SHADOW, FAE, SEA, ABYSS, LEGEND;

        Dish.@Nullable World world() {
            return this.ordinal() < OVERWORLD.ordinal() ? null : Dish.World.valueOf(this.name());
        }

        Component title() {
            Dish.World world = this.world();
            return world != null ? Component.translatable(world.translationKey())
                    : Component.translatable(this == HOME ? "kitchen.kingdomsatwar.home" : "kitchen.kingdomsatwar.tab." + this.name().toLowerCase(Locale.ROOT));
        }
    }

    /** Beim nächsten Öffnen liegt das Buch noch an derselben Stelle. */
    private static Tab lastTab = Tab.ALL;

    private final KitchenScreen screen;
    private final Font font;
    private final List<Meal> all;
    private final EditBox search;
    private List<Meal> shown = List.of();
    private Set<Meal> ready = new HashSet<>();
    private Tab tab;
    private int page;
    private float age;
    private int refresh;

    Cookbook(KitchenScreen screen, Font font, List<Meal> all) {
        this.screen = screen;
        this.font = font;
        this.all = all;
        this.tab = this.has(lastTab) ? lastTab : Tab.ALL;
        this.search = new EditBox(font, 0, 0, CookbookArt.SEARCH_W - 20, 10, Component.translatable("kitchen.kingdomsatwar.search"));
        this.search.setBordered(false);
        this.search.setTextShadow(false);
        this.search.setTextColor(CookbookArt.INK);
        this.search.setMaxLength(40);

        this.search.setResponder(text -> {
            this.page = 0;
            this.sort();
        });
        this.update();
    }

    EditBox search() {
        return this.search;
    }

    // =====================================================================================
    // Was auf den Seiten steht
    // =====================================================================================

    private boolean has(Tab tab) {
        return tab.ordinal() <= Tab.FAVOURITES.ordinal() || this.all.stream().anyMatch(meal -> in(meal, tab));
    }

    private static boolean in(Meal meal, Tab tab) {
        return tab == Tab.HOME ? meal instanceof HomeDish : meal instanceof Dish dish && dish.world() == tab.world();
    }

    /** Alle halbe Sekunde: Was ist gerade alles da? */
    void tick() {
        if (++this.refresh >= 10) {
            this.update();
        }
    }

    void update() {
        this.refresh = 0;
        Player player = this.screen.player();
        Set<Meal> now = new HashSet<>();
        if (player != null) {
            for (Meal meal : this.all) {
                if (this.screen.known(meal) && Cooking.plan(this.screen.larder(), meal, this.screen.fishChoice(meal), 1, false) != null) {
                    now.add(meal);
                }
            }
        }
        boolean changed = !now.equals(this.ready);
        this.ready = now;
        if (changed || this.shown.isEmpty()) {
            this.sort();
        }
    }

    /** Sucht zusammen, was zum Lesezeichen und zur Suche passt. */
    private void sort() {
        String[] words = this.search.getValue().toLowerCase(Locale.ROOT).strip().split("\\s+");
        List<Meal> list = new ArrayList<>();
        for (Meal meal : this.all) {
            boolean fits = switch (this.tab) {
                case ALL -> true;
                case READY -> this.ready.contains(meal);
                case FAVOURITES -> Favourites.is(meal.id());
                default -> in(meal, this.tab);
            };
            if (fits && matches(meal, words)) {
                list.add(meal);
            }
        }
        this.shown = list;
        this.page = Mth.clamp(this.page, 0, this.pages() - 1);
    }

    /** Kommt jedes Wort der Suche im Namen oder in einer Zutat vor? */
    private static boolean matches(Meal meal, String[] words) {
        for (String word : words) {
            if (word.isEmpty() || meal.title().getString().toLowerCase(Locale.ROOT).contains(word)) {
                continue;
            }
            boolean found = false;
            for (Dish.Need need : meal.needs()) {
                if (need.fish() != null) {
                    found |= Component.translatable(need.fish().translationKey()).getString().toLowerCase(Locale.ROOT).contains(word);
                    continue;
                }
                for (Item item : need.examples()) {
                    found |= new ItemStack(item).getHoverName().getString().toLowerCase(Locale.ROOT).contains(word);
                }
            }
            if (!found) {
                return false;
            }
        }
        return true;
    }

    private int pages() {
        return Math.max(1, (this.shown.size() + PAGE - 1) / PAGE);
    }

    /** Schlägt die Seite auf, auf der {@code meal} steht (ein anderes Lesezeichen, wenn es hier fehlt). */
    void open(Meal meal) {
        if (!this.shown.contains(meal)) {
            this.tab = Tab.ALL;
            this.search.setValue("");
            this.sort();
        }
        int index = this.shown.indexOf(meal);
        if (index >= 0) {
            this.page = index / PAGE;
        }
    }

    /** Beim Öffnen: das erste Gericht der Seite, dessen Rezept man kennt. */
    void begin() {
        for (Meal meal : this.shown) {
            if (this.screen.known(meal)) {
                this.screen.choose(meal);
                this.page = this.shown.indexOf(meal) / PAGE;
                return;
            }
        }
    }

    /** Für Vorführungen: ein Lesezeichen und eine Suche. */
    void show(Tab tab, String query) {
        this.tab = tab;
        this.search.setValue(query);
        this.page = 0;
        this.sort();
        if (!this.shown.isEmpty()) {
            this.screen.choose(this.shown.get(0));
        }
    }

    // =====================================================================================
    // Eingaben
    // =====================================================================================

    /** Ein Klick (Punkte im Buch, links oben 0, 0); gibt zurück, ob er etwas traf. */
    boolean click(double mx, double my, boolean shift) {
        if (inside(mx, my, SEARCH_X, SEARCH_Y, CookbookArt.SEARCH_W, CookbookArt.SEARCH_H)) {
            this.screen.focusSearch(true);
            return true;
        }
        this.screen.focusSearch(false);
        Tab over = this.tabAt(mx, my);
        if (over != null) {
            if (over != this.tab) {
                this.tab = over;
                lastTab = over;
                this.page = 0;
                this.sort();
                this.screen.click(SoundEvents.BOOK_PAGE_TURN, 1.0f);
            }
            return true;
        }
        int cell = this.cellAt(mx, my);
        if (cell >= 0) {
            this.screen.choose(this.shown.get(cell));
            this.screen.click(SoundEvents.UI_BUTTON_CLICK.value(), 1.4f);
            return true;
        }
        if (inside(mx, my, GRID_X - 2, TURN_Y - 3, 26, 17)) {
            this.turn(-1);
            return true;
        }
        if (inside(mx, my, GRID_X + 144, TURN_Y - 3, 28, 17)) {
            this.turn(1);
            return true;
        }
        Meal meal = this.screen.selected();
        if (meal == null) {
            return inside(mx, my, 0, 0, W, H);
        }
        if (inside(mx, my, RIBBON_X, 2, CookbookArt.RIBBON_W, CookbookArt.RIBBON_H)) {
            Favourites.toggle(meal.id());
            this.sort();
            this.screen.click(SoundEvents.BOOK_PUT, Favourites.is(meal.id()) ? 1.3f : 0.9f);
            return true;
        }
        if (this.several(meal) && my >= AMOUNT_Y - 2 && my < AMOUNT_Y + 11 && mx >= LESS_X - 4 && mx < RIGHT + RIGHT_W) {
            int step = shift ? 10 : 1;
            if (mx < LESS_X + 12) {
                this.screen.change(meal, -step);
            } else if (mx >= MORE_X - 4 && mx < MORE_X + 12) {
                this.screen.change(meal, step);
            } else if (mx >= ALL_X) {
                this.screen.change(meal, HomeDish.MOST);
            }
            return true;
        }
        if (Cooking.spice(meal) != null && inside(mx, my, SPICE_X, SPICE_Y, 16, 16)) {
            this.screen.toggleSpice();
            return true;
        }
        int height = this.needHeight(meal);
        for (int i = 0; i < meal.needs().size(); i++) {
            int y = NEEDS_Y + i * height;
            if (meal.needs().get(i).fish() != null && my >= y && my < y + height) {
                if (mx >= RIGHT + RIGHT_W - 21 && mx < RIGHT + RIGHT_W - 11) {
                    this.screen.pickFish(i, -1);
                    return true;
                }
                if (mx >= RIGHT + RIGHT_W - 11 && mx < RIGHT + RIGHT_W) {
                    this.screen.pickFish(i, 1);
                    return true;
                }
            }
        }
        if (inside(mx, my, BUTTON_X, BUTTON_Y, CookbookArt.BUTTON_W, CookbookArt.BUTTON_H)) {
            this.screen.cook();
            return true;
        }
        return inside(mx, my, 0, 0, W, H);
    }

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private @Nullable Tab tabAt(double mx, double my) {
        if (mx < TAB_X || mx >= 8 || my < TAB_Y) {
            return null;
        }
        int index = (int) ((my - TAB_Y) / TAB_STEP);
        int at = 0;
        for (Tab each : Tab.values()) {
            if (this.has(each) && at++ == index) {
                return my - TAB_Y - index * TAB_STEP < CookbookArt.TAB_H ? each : null;
            }
        }
        return null;
    }

    /** Welches Gericht der Seite liegt unter dem Zeiger (Stelle in {@link #shown}, sonst −1)? */
    private int cellAt(double mx, double my) {
        int column = (int) Math.floor((mx - GRID_X) / STEP_X);
        int row = (int) Math.floor((my - GRID_Y) / STEP_Y);
        if (column < 0 || column >= COLUMNS || row < 0 || row >= ROWS || my - GRID_Y - row * STEP_Y >= CookbookArt.CELL) {
            return -1;
        }
        int index = this.page * PAGE + row * COLUMNS + column;
        return index < this.shown.size() ? index : -1;
    }

    private void turn(int by) {
        int next = Mth.clamp(this.page + by, 0, this.pages() - 1);
        if (next != this.page) {
            this.page = next;
            this.screen.click(SoundEvents.BOOK_PAGE_TURN, 1.0f);
        }
    }

    /** Geht davon hier mehr als eine Ladung auf einmal? */
    private boolean several(Meal meal) {
        return meal.most(this.screen.station()) > 1;
    }

    /** Das Mausrad: rechts die Menge, sonst blättert es. */
    void wheel(double mx, int by, boolean shift) {
        Meal meal = this.screen.selected();
        if (mx >= RIGHT - 6 && meal != null && this.several(meal)) {
            this.screen.change(meal, by * (shift ? 10 : 1));
        } else {
            this.turn(-by);
        }
    }

    /** Die Pfeiltasten wandern über die Bilder, Bild auf und ab blättern; im Suchfeld geht die Eingabetaste zum ersten Fund. */
    boolean key(KeyEvent event) {
        if (this.search.isFocused()) {
            if (event.key() == InputConstants.KEY_RETURN) {
                this.screen.focusSearch(false);
                if (!this.shown.isEmpty()) {
                    this.screen.choose(this.shown.get(this.page * PAGE));
                }
                return true;
            }
            if (event.key() == InputConstants.KEY_ESCAPE && !this.search.getValue().isEmpty()) {
                this.search.setValue("");
                this.screen.focusSearch(false);
                return true;
            }
            if (this.search.keyPressed(event)) {
                return true;
            }
            if (event.key() == InputConstants.KEY_SPACE) {
                return true;
            }
        }
        if (!this.search.isFocused() && event.key() >= InputConstants.KEY_A && event.key() <= InputConstants.KEY_Z && !event.hasControlDown()) {
            // einfach lostippen: Der Buchstabe selbst kommt gleich danach
            this.screen.focusSearch(true);
            return true;
        }
        switch (event.key()) {
            case InputConstants.KEY_PAGEUP -> this.turn(-1);
            case InputConstants.KEY_PAGEDOWN -> this.turn(1);
            case InputConstants.KEY_LEFT -> this.move(-1);
            case InputConstants.KEY_RIGHT -> this.move(1);
            case InputConstants.KEY_UP -> this.move(-COLUMNS);
            case InputConstants.KEY_DOWN -> this.move(COLUMNS);
            default -> {
                return false;
            }
        }
        return true;
    }

    private void move(int by) {
        if (this.shown.isEmpty()) {
            return;
        }
        int index = this.shown.indexOf(this.screen.selected());
        int next = index < 0 ? this.page * PAGE : Mth.clamp(index + by, 0, this.shown.size() - 1);
        this.screen.choose(this.shown.get(next));
        this.page = next / PAGE;
    }

    // =====================================================================================
    // Zeichnen
    // =====================================================================================

    /** Das ganze Buch; seine linke obere Ecke liegt bei ({@code left}, {@code top}), {@code scale}: so groß (1: Punkt für Punkt). */
    void draw(GuiGraphicsExtractor g, int left, int top, float scale, int mouseX, int mouseY, float dt) {
        this.age += dt;
        int mx = (int) Math.floor((mouseX - left) / scale);
        int my = (int) Math.floor((mouseY - top) / scale);
        g.pose().pushMatrix();
        g.pose().translate(left, top);
        g.pose().scale(scale, scale);
        this.drawTabs(g, 0, 0, mx, my);
        CookbookArt.draw(g, 0, 0, 0, 0, W, H);
        this.drawList(g, 0, 0, mx, my);
        Meal meal = this.screen.selected();
        if (meal != null) {
            this.drawMeal(g, 0, 0, mx, my, meal, left, top, scale);
        }
        g.pose().popMatrix();
        this.tooltips(g, mx, my, mouseX, mouseY, meal);
    }

    private void drawTabs(GuiGraphicsExtractor g, int left, int top, int mx, int my) {
        Tab over = this.tabAt(mx, my);
        int at = 0;
        for (Tab each : Tab.values()) {
            if (!this.has(each)) {
                continue;
            }
            int state = each == this.tab ? 2 : each == over ? 1 : 0;
            // das gewählte ragt weiter heraus
            int x = left + TAB_X + (state == 2 ? 0 : state == 1 ? 3 : 5);
            int y = top + TAB_Y + at++ * TAB_STEP;
            CookbookArt.draw(g, x, y, state * (CookbookArt.TAB_W + 1), CookbookArt.TAB_V + each.ordinal() * (CookbookArt.TAB_H + 1), CookbookArt.TAB_W, CookbookArt.TAB_H);
            CookbookArt.icon(g, each.ordinal(), x + 3, y + 1, 14);
        }
    }

    private void drawList(GuiGraphicsExtractor g, int left, int top, int mx, int my) {
        // oben die Kochstelle – oder die aufgeschlagene Gruppe
        Component title = this.tab == Tab.ALL ? this.screen.getTitle() : this.tab.title();
        ink(g, title, left + SEARCH_X + 85 - this.font.width(title) / 2, top + 14, CookbookArt.INK);
        // die Suche, daneben, wie viele es sind
        CookbookArt.draw(g, left + SEARCH_X, top + SEARCH_Y, CookbookArt.SEARCH_U, CookbookArt.SEARCH_V, CookbookArt.SEARCH_W, CookbookArt.SEARCH_H);
        this.search.setX(left + SEARCH_X + 14);
        this.search.setY(top + SEARCH_Y + 3);
        this.search.extractRenderState(g, mx, my, 0.0f);
        if (this.search.getValue().isEmpty() && !this.search.isFocused()) {
            ink(g, Component.translatable("kitchen.kingdomsatwar.search").withStyle(ChatFormatting.ITALIC), left + SEARCH_X + 15, top + SEARCH_Y + 3, CookbookArt.INK_FAINT);
        }
        Component count = Component.translatable(this.shown.size() == 1 ? "kitchen.kingdomsatwar.tab.count_one" : "kitchen.kingdomsatwar.tab.count", this.shown.size());
        ink(g, count, left + GRID_X + 169 - this.font.width(count), top + SEARCH_Y + 3, CookbookArt.INK_GOLD);
        int hovered = this.cellAt(mx, my);
        for (int i = 0; i < PAGE; i++) {
            int x = left + GRID_X + i % COLUMNS * STEP_X;
            int y = top + GRID_Y + i / COLUMNS * STEP_Y;
            int index = this.page * PAGE + i;
            if (index >= this.shown.size()) {
                continue;
            }
            Meal meal = this.shown.get(index);
            int state = meal == this.screen.selected() ? 2 : index == hovered ? 1 : 0;
            CookbookArt.draw(g, x, y, CookbookArt.CELL_U + state * (CookbookArt.CELL + 1), CookbookArt.CELL_V, CookbookArt.CELL, CookbookArt.CELL);
            picture(g, meal.icon(), x + 1, y + 1, 32);
            boolean known = this.screen.known(meal);
            if (!known) {
                // das Rezept fehlt: verblasst wie eine alte Zeichnung, darauf ein Schloss
                g.fill(x + 1, y + 1, x + 33, y + 33, 0xA8E6D2A4);
                CookbookArt.mark(g, Mark.LOCK, x + 23, y + 23);
            } else if (this.ready.contains(meal)) {
                CookbookArt.mark(g, Mark.CHECK, x + 24, y + 24);
            }
            if (Favourites.is(meal.id())) {
                CookbookArt.mark(g, Mark.STAR, x + 1, y + 1);
            }
        }
        if (this.shown.isEmpty()) {
            Component none = Component.translatable(this.tab == Tab.READY && this.search.getValue().isBlank() ? "kitchen.kingdomsatwar.none_ready"
                    : this.tab == Tab.FAVOURITES && this.search.getValue().isBlank() ? "kitchen.kingdomsatwar.none_favourite" : "kitchen.kingdomsatwar.none_found");
            List<FormattedCharSequence> lines = this.font.split(none, 150);
            for (int i = 0; i < lines.size(); i++) {
                g.text(this.font, lines.get(i), left + GRID_X + 85 - this.font.width(lines.get(i)) / 2, top + 100 + i * 11, CookbookArt.INK_SOFT, false);
            }
        }
        // unten: blättern
        boolean back = inside(mx, my, GRID_X - 2, TURN_Y - 3, 26, 17);
        boolean on = inside(mx, my, GRID_X + 144, TURN_Y - 3, 28, 17);
        if (this.page > 0) {
            CookbookArt.draw(g, left + GRID_X + 1, top + TURN_Y, CookbookArt.TURN_U + (back ? 42 : 0), CookbookArt.TURN_V, CookbookArt.TURN_W, CookbookArt.TURN_H);
        }
        if (this.page < this.pages() - 1) {
            CookbookArt.draw(g, left + GRID_X + 148, top + TURN_Y, CookbookArt.TURN_U + (on ? 63 : 21), CookbookArt.TURN_V, CookbookArt.TURN_W, CookbookArt.TURN_H);
        }
        if (!this.shown.isEmpty()) {
            Component where = Component.translatable("kitchen.kingdomsatwar.page", this.page + 1, this.pages());
            ink(g, where, left + GRID_X + 85 - this.font.width(where) / 2, top + TURN_Y + 2, CookbookArt.INK_SOFT);
        }
    }

    /** Text in Tinte (ohne Schatten). */
    private void ink(GuiGraphicsExtractor g, Component text, int x, int y, int color) {
        g.text(this.font, text, x, y, color, false);
    }

    /** Das feine Bild einer Speise, Bildpunkt für Bildpunkt (hat etwas keines, zeigt es den Gegenstand). */
    static void picture(GuiGraphicsExtractor g, ItemStack stack, int x, int y, int size) {
        Served served = Served.of(stack);
        if (served == null) {
            g.pose().pushMatrix();
            g.pose().translate(x, y);
            g.pose().scale(size / 16.0f, size / 16.0f);
            g.item(stack, 0, 0);
            g.pose().popMatrix();
            return;
        }
        boolean vanilla = served.id().getNamespace().equals(Identifier.DEFAULT_NAMESPACE);
        Identifier texture = Identifier.fromNamespaceAndPath("kingdomsatwar", "textures/item/" + (vanilla ? "kitchen/flat/" : "") + served.id().getPath() + ".png");
        g.blit(RenderPipelines.GUI_TEXTURED, texture, x, y, 0.0f, 0.0f, size, size, 32, 32, 32, 32);
    }

    /** Wie hoch eine Zeile der Zutaten ist: Haben nicht alle Platz, rücken sie zusammen. */
    private int needHeight(Meal meal) {
        int room = (this.several(meal) ? AMOUNT_Y - 2 : BUTTON_Y - 2) - NEEDS_Y;
        return Math.min(17, room / Math.max(1, meal.needs().size()));
    }

    /** Die Farbe der Wand hinter dem Gericht – je Welt eine andere. */
    private static int backdrop(Meal meal) {
        return !(meal instanceof Dish dish) ? 0xFFC8955C : switch (dish.world()) {
            case OVERWORLD -> 0xFF9A7A4C;
            case NETHER -> 0xFFB4402A;
            case END -> 0xFFA484CC;
            case SHADOW -> 0xFF5C5EA8;
            case FAE -> 0xFFE08CBC;
            case SEA -> 0xFF4CA8A8;
            case ABYSS -> 0xFF8A3C94;
            case LEGEND -> 0xFF4C62B0;
        };
    }

    /** Die rechte Seite; das Buch liegt bei ({@code bookX}, {@code bookY}) im Fenster (das drehende Gericht richtet sich nicht nach der Verschiebung). */
    private void drawMeal(GuiGraphicsExtractor g, int left, int top, int mx, int my, Meal meal, int bookX, int bookY, float scale) {
        int x = left + RIGHT;
        ItemStack stack = meal.icon();
        boolean known = this.screen.known(meal);
        // das Gemälde: die Wand in der Farbe der Welt, davor dreht sich das Gericht
        int fy = top + FRAME_Y;
        CookbookArt.draw(g, x, fy, CookbookArt.FRAME_U, CookbookArt.BACKDROP_V, CookbookArt.FRAME_W, CookbookArt.FRAME_H, backdrop(meal));
        Served served = Served.of(stack);
        if (served != null) {
            float wide = Math.max(served.width(), served.height() * 1.25f) / 16.0f;
            float size = Math.min(86.0f, 68.0f / Math.max(0.4f, wide));
            DishView.show(g, stack, bookX + Math.round((x + 6) * scale), bookY + Math.round((fy + 6) * scale), bookX + Math.round((x + CookbookArt.FRAME_W - 6) * scale),
                    bookY + Math.round((fy + CookbookArt.FRAME_H - 6) * scale), size * scale, this.age * 24.0f, 24.0f, served.height() / 32.0f + 0.04f);
        } else {
            picture(g, stack, x + CookbookArt.FRAME_W / 2 - 24, fy + CookbookArt.FRAME_H / 2 - 24, 48);
        }
        CookbookArt.draw(g, x, fy, CookbookArt.FRAME_U, 0, CookbookArt.FRAME_W, CookbookArt.FRAME_H);
        // das Bändchen
        boolean favourite = Favourites.is(meal.id());
        boolean over = inside(mx, my, RIBBON_X, 2, CookbookArt.RIBBON_W, CookbookArt.RIBBON_H);
        CookbookArt.draw(g, left + RIBBON_X, top + 2, CookbookArt.RIBBON_U + (favourite ? 2 : over ? 1 : 0) * (CookbookArt.RIBBON_W + 1), CookbookArt.RIBBON_V, CookbookArt.RIBBON_W,
                CookbookArt.RIBBON_H);
        // Name, Gruppe, Sättigung, Spiele
        int nx = x + CookbookArt.FRAME_W + 5;
        int ny = top + 14;
        List<FormattedCharSequence> name = this.font.split(meal.title(), RIBBON_X - RIGHT - CookbookArt.FRAME_W - 7);
        for (int i = 0; i < Math.min(3, name.size()); i++) {
            g.text(this.font, name.get(i), nx, ny, CookbookArt.INK, false);
            ny += 10;
        }
        ny = Math.max(ny + 2, top + 36);
        Tab group = meal instanceof Dish dish ? Tab.valueOf(dish.world().name()) : Tab.HOME;
        CookbookArt.icon(g, group.ordinal(), nx, ny, 10);
        Component from = group == Tab.HOME ? Component.translatable("kitchen.kingdomsatwar.home.short") : group.title();
        ink(g, Component.literal(this.screen.fit(from.getString(), RIGHT_W - CookbookArt.FRAME_W - 18)), nx + 13, ny + 1, CookbookArt.INK_SOFT);
        ny += 13;
        FoodProperties food = stack.get(DataComponents.FOOD);
        if (food != null) {
            g.blitSprite(RenderPipelines.GUI_TEXTURED, Identifier.withDefaultNamespace("hud/food_full"), nx, ny, 9, 9);
            ink(g, Component.literal(Integer.toString(food.nutrition())), nx + 13, ny + 1, CookbookArt.INK);
            ink(g, Component.translatable("kitchen.kingdomsatwar.saturation", String.format(Locale.ROOT, "%.0f", Math.min(20.0f, food.saturation()))), nx + 30, ny + 1, CookbookArt.INK_SOFT);
        }
        int gx = nx;
        for (CookGame game : meal.games(this.screen.station())) {
            CookbookArt.icon(g, 12 + game.ordinal(), gx, top + 73, 14);
            gx += 17;
        }
        // die Prise Gewürz: angeklickt kommt sie hinein
        Item spice = Cooking.spice(meal);
        if (spice != null) {
            boolean on = this.screen.spiced();
            boolean has = this.screen.hasSpice(meal);
            boolean at = inside(mx, my, SPICE_X, SPICE_Y, 16, 16);
            int sx = left + SPICE_X;
            int sy = top + SPICE_Y;
            g.fill(sx - 1, sy - 1, sx + 17, sy + 17, on ? CookbookArt.INK_GOLD : at ? CookbookArt.INK_SOFT : 0x607A6040);
            g.fill(sx, sy, sx + 16, sy + 16, on ? 0xFFFFF0C0 : 0xFFE8D6AC);
            g.pose().pushMatrix();
            g.pose().translate(sx + 1, sy + 1);
            g.pose().scale(0.875f, 0.875f);
            g.item(new ItemStack(spice), 0, 0);
            g.pose().popMatrix();
            if (!has) {
                g.fill(sx, sy, sx + 16, sy + 16, 0x90E8D6AC);
            }
            if (on) {
                CookbookArt.mark(g, Mark.CHECK, sx + 9, sy + 9);
            }
        }
        // was es bewirkt
        int ey = top + 92;
        if (meal instanceof Dish big) {
            List<MobEffectInstance> effects = big.effectInstances(DishQuality.SIMPLE);
            for (int i = 0; i < Math.min(2, effects.size()); i++) {
                int color = effects.get(i).getEffect().value().getColor();
                g.fill(x + 2, ey + 1, x + 8, ey + 7, CookbookArt.INK);
                g.fill(x + 3, ey + 2, x + 7, ey + 6, 0xFF000000 | color);
                String line = DishItem.effectLine(effects.get(i)).getString() + (i == 1 && effects.size() > 2 ? " …" : "");
                ink(g, Component.literal(this.screen.fit(line, RIGHT_W - 14)), x + 12, ey, CookbookArt.INK_BLUE);
                ey += 10;
            }
            if (effects.isEmpty()) {
                ink(g, Component.translatable("kitchen.kingdomsatwar.filling"), x + 2, ey, CookbookArt.INK_GREEN);
            }
        } else if (served != null && served.shared()) {
            ink(g, Component.translatable("kitchen.kingdomsatwar.pieces", served.pieces()), x + 2, ey, CookbookArt.INK_GREEN);
        }
        CookbookArt.draw(g, x, top + 113, CookbookArt.LINE_U, CookbookArt.LINE_V, CookbookArt.LINE_W, CookbookArt.LINE_H);
        this.drawNeeds(g, x, top, meal);
        if (this.several(meal)) {
            this.drawAmount(g, left, top, mx, my, meal);
        }
        // unten: wie viel es gibt und der Knopf – oder: das Rezept fehlt noch
        if (known) {
            ink(g, Component.translatable("kitchen.kingdomsatwar.portions", meal.portions() * this.screen.loads()), x + 2, top + BUTTON_Y + 5, CookbookArt.INK_SOFT);
        } else {
            CookbookArt.mark(g, Mark.LOCK, x + 1, top + BUTTON_Y + 4);
            // (wo es das Rezept gibt, sagt der Hinweis unter dem Zeiger)
            List<FormattedCharSequence> lines = this.font.split(Component.translatable("kitchen.kingdomsatwar.recipe_missing.short"), BUTTON_X - RIGHT - 16);
            for (int i = 0; i < Math.min(2, lines.size()); i++) {
                g.text(this.font, lines.get(i), x + 13, top + BUTTON_Y + (lines.size() == 1 ? 5 : 0) + i * 9, CookbookArt.INK_RED, false);
            }
        }
        boolean waiting = this.screen.waiting();
        boolean can = known && !waiting && this.screen.plan(meal) != null;
        boolean hover = inside(mx, my, BUTTON_X, BUTTON_Y, CookbookArt.BUTTON_W, CookbookArt.BUTTON_H);
        CookbookArt.draw(g, left + BUTTON_X, top + BUTTON_Y, CookbookArt.BUTTON_U, CookbookArt.BUTTON_V + (!can ? 2 : hover ? 1 : 0) * (CookbookArt.BUTTON_H + 1), CookbookArt.BUTTON_W,
                CookbookArt.BUTTON_H);
        g.centeredText(this.font, Component.translatable(waiting ? "kitchen.kingdomsatwar.waiting" : "kitchen.kingdomsatwar.cook"), left + BUTTON_X + CookbookArt.BUTTON_W / 2,
                top + BUTTON_Y + 5, can ? 0xFFFFF4DC : 0xFFB8AC98);
    }

    private void drawNeeds(GuiGraphicsExtractor g, int x, int top, Meal meal) {
        io.github.sirschrolli.kingdomsatwar.kitchen.Larder larder = this.screen.larder();
        List<Item> fishChoice = this.screen.fishChoice(meal);
        int fishIndex = 0;
        int height = this.needHeight(meal);
        float size = Math.min(1.0f, height / 16.0f);
        for (int i = 0; i < meal.needs().size(); i++) {
            Dish.Need need = meal.needs().get(i);
            int y = top + NEEDS_Y + i * height;
            int ty = y + Math.max(0, (height - 8) / 2);
            Component label;
            int color;
            ItemStack shown;
            boolean have;
            int choices = 0;
            if (need.fish() != null) {
                Item chosen = fishIndex < fishChoice.size() ? fishChoice.get(fishIndex) : Items.AIR;
                fishIndex++;
                have = chosen != Items.AIR;
                List<Item> samples = need.examples();
                shown = have ? new ItemStack(chosen) : samples.isEmpty() ? ItemStack.EMPTY : new ItemStack(samples.get((int) (this.age / 1.2f) % samples.size()));
                FishSpecies species = have ? FishGroup.species(shown) : null;
                label = have ? shown.getHoverName() : Component.translatable(need.fish().translationKey());
                color = !have ? CookbookArt.INK_RED : species == null ? CookbookArt.INK : darker(species.rarity().color);
                choices = Cooking.fishChoices(larder, need.fish()).size();
                have = have && Cooking.count(larder, need) >= this.screen.loads();
                if (this.screen.loads() > 1) {
                    label = Component.literal(this.screen.loads() + "× ").append(label);
                }
            } else {
                List<Item> examples = need.examples();
                shown = new ItemStack(examples.get((int) (this.age / 1.2f) % examples.size()));
                int wanted = need.count() * this.screen.loads();
                have = Cooking.count(larder, need) >= wanted;
                label = Component.literal(wanted + "× ").append(shown.getHoverName());
                color = have ? CookbookArt.INK : CookbookArt.INK_RED;
            }
            if (!shown.isEmpty()) {
                g.pose().pushMatrix();
                g.pose().translate(x + 1, y + (height - 16.0f * size) / 2.0f);
                g.pose().scale(size, size);
                g.item(shown, 0, 0);
                g.pose().popMatrix();
            }
            ink(g, Component.literal(this.screen.fit(label.getString(), RIGHT_W - 20 - (choices > 1 ? 24 : 13))), x + 20, ty, color);
            if (choices > 1) {
                CookbookArt.mark(g, Mark.LEFT, x + RIGHT_W - 21, ty);
                CookbookArt.mark(g, Mark.RIGHT, x + RIGHT_W - 10, ty);
            } else {
                CookbookArt.mark(g, have ? Mark.CHECK : Mark.CROSS, x + RIGHT_W - 10, ty);
            }
        }
    }

    /** Eine Farbe aus den dunklen Fenstern, lesbar auf Pergament. */
    private static int darker(int rgb) {
        int r = (rgb >> 16 & 255) * 5 / 10;
        int gr = (rgb >> 8 & 255) * 5 / 10;
        int b = (rgb & 255) * 5 / 10;
        return 0xFF000000 | r << 16 | gr << 8 | b;
    }

    /** Die Menge: „Menge ‹ 12 › alles (34)“. */
    private void drawAmount(GuiGraphicsExtractor g, int left, int top, int mx, int my, Meal dish) {
        int y = top + AMOUNT_Y;
        int most = this.screen.most(dish);
        int amount = this.screen.loads();
        boolean row = my >= AMOUNT_Y - 2 && my < AMOUNT_Y + 11;
        ink(g, Component.translatable("kitchen.kingdomsatwar.home.amount"), left + RIGHT + 2, y, CookbookArt.INK_SOFT);
        if (amount > 1) {
            CookbookArt.mark(g, row && mx >= LESS_X - 4 && mx < LESS_X + 12 ? Mark.LEFT_HOT : Mark.LEFT, left + LESS_X, y - 1);
        }
        String number = Integer.toString(amount);
        ink(g, Component.literal(number), left + (LESS_X + MORE_X + 9) / 2 - this.font.width(number) / 2, y, CookbookArt.INK);
        if (amount < most) {
            CookbookArt.mark(g, row && mx >= MORE_X - 4 && mx < MORE_X + 12 ? Mark.RIGHT_HOT : Mark.RIGHT, left + MORE_X, y - 1);
        }
        Component all = Component.translatable("kitchen.kingdomsatwar.home.all").append(" (" + most + ")");
        boolean over = row && mx >= ALL_X && mx < RIGHT + RIGHT_W;
        int color = amount == most ? CookbookArt.INK_FAINT : over ? CookbookArt.INK_RED : CookbookArt.INK_GOLD;
        ink(g, all, left + ALL_X, y, color);
        if (amount != most) {
            g.fill(left + ALL_X, y + 9, left + ALL_X + this.font.width(all), y + 10, color);
        }
    }

    private void tooltips(GuiGraphicsExtractor g, int mx, int my, int mouseX, int mouseY, @Nullable Meal meal) {
        Tab over = this.tabAt(mx, my);
        if (over != null) {
            long count = switch (over) {
                case ALL -> this.all.size();
                case READY -> this.ready.size();
                case FAVOURITES -> this.all.stream().filter(each -> Favourites.is(each.id())).count();
                default -> this.all.stream().filter(each -> in(each, over)).count();
            };
            g.setTooltipForNextFrame(this.font, List.of(over.title(), Component.translatable("kitchen.kingdomsatwar.tab.count", count).withStyle(ChatFormatting.GRAY)), Optional.empty(),
                    mouseX, mouseY);
            return;
        }
        int cell = this.cellAt(mx, my);
        if (cell >= 0) {
            g.setTooltipForNextFrame(this.font, this.shown.get(cell).icon(), mouseX, mouseY);
            return;
        }
        if (meal == null) {
            return;
        }
        if (inside(mx, my, RIBBON_X, 2, CookbookArt.RIBBON_W, CookbookArt.RIBBON_H)) {
            g.setTooltipForNextFrame(this.font, Component.translatable(Favourites.is(meal.id()) ? "kitchen.kingdomsatwar.favourite.remove" : "kitchen.kingdomsatwar.favourite.add"), mouseX,
                    mouseY);
            return;
        }
        if (!this.screen.known(meal) && inside(mx, my, RIGHT, BUTTON_Y, RIGHT_W, CookbookArt.BUTTON_H)) {
            g.setTooltipForNextFrame(this.font, this.font.split(Component.translatable("kitchen.kingdomsatwar.recipe_missing"), 170), mouseX, mouseY);
            return;
        }
        if (inside(mx, my, RIGHT, FRAME_Y, CookbookArt.FRAME_W, CookbookArt.FRAME_H)) {
            g.setTooltipForNextFrame(this.font, meal.icon(), mouseX, mouseY);
            return;
        }
        int gx = RIGHT + CookbookArt.FRAME_W + 5;
        for (CookGame game : meal.games(this.screen.station())) {
            if (inside(mx, my, gx, 73, 15, 15)) {
                List<FormattedCharSequence> lines = new ArrayList<>();
                lines.add(Component.translatable(game.translationKey()).withStyle(ChatFormatting.GOLD).getVisualOrderText());
                lines.addAll(this.font.split(Component.translatable("kitchen.kingdomsatwar.how." + game.key()).withStyle(ChatFormatting.GRAY), 190));
                g.setTooltipForNextFrame(this.font, lines, mouseX, mouseY);
                return;
            }
            gx += 17;
        }
        Item spice = Cooking.spice(meal);
        if (spice != null && inside(mx, my, SPICE_X, SPICE_Y, 16, 16)) {
            List<FormattedCharSequence> lines = new ArrayList<>();
            lines.add(new ItemStack(spice).getHoverName().copy().withStyle(ChatFormatting.GOLD).getVisualOrderText());
            lines.addAll(this.font.split(Component.translatable(this.screen.hasSpice(meal) ? "kitchen.kingdomsatwar.spice.add" : "kitchen.kingdomsatwar.spice.none", Cooking.SPICE)
                    .withStyle(ChatFormatting.GRAY), 190));
            g.setTooltipForNextFrame(this.font, lines, mouseX, mouseY);
            return;
        }
        if (this.several(meal) && inside(mx, my, RIGHT, AMOUNT_Y - 2, RIGHT_W, 13)) {
            g.setTooltipForNextFrame(this.font, Component.translatable("kitchen.kingdomsatwar.home.amount_hint"), mouseX, mouseY);
            return;
        }
        io.github.sirschrolli.kingdomsatwar.kitchen.Larder larder = this.screen.larder();
        int height = this.needHeight(meal);
        for (int i = 0; i < meal.needs().size(); i++) {
            if (!inside(mx, my, RIGHT, NEEDS_Y + i * height, RIGHT_W - 23, height)) {
                continue;
            }
            Dish.Need need = meal.needs().get(i);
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
                lines.add(Component.translatable("kitchen.kingdomsatwar.have", Cooking.count(larder, need), need.count() * this.screen.loads()).withStyle(ChatFormatting.GRAY));
                int stored = 0;
                for (int k = 0; k < larder.size(); k++) {
                    stored += larder.stored(k) && need.matches(larder.get(k)) ? larder.get(k).getCount() : 0;
                }
                if (stored > 0) {
                    lines.add(Component.translatable("kitchen.kingdomsatwar.stored", stored).withStyle(ChatFormatting.DARK_AQUA));
                }
            }
            g.setTooltipForNextFrame(this.font, lines, Optional.empty(), mouseX, mouseY);
            return;
        }
    }
}
