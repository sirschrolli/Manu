package io.github.sirschrolli.kingdomsatwar.client.town;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.economy.Coin;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.economy.Reputation;
import io.github.sirschrolli.kingdomsatwar.economy.town.BuildingType;
import io.github.sirschrolli.kingdomsatwar.economy.town.Material;
import io.github.sirschrolli.kingdomsatwar.economy.town.Profession;
import io.github.sirschrolli.kingdomsatwar.economy.town.SiteSections;
import io.github.sirschrolli.kingdomsatwar.economy.town.Town;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownActions;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownTier;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownView;
import io.github.sirschrolli.kingdomsatwar.network.TownActionPayload;
import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.Nullable;
import io.github.sirschrolli.kingdomsatwar.client.gui.UiTheme;
import io.github.sirschrolli.kingdomsatwar.client.gui.UiMotion;
import net.minecraft.util.Util;

/**
 * Das Stadtfenster am Stadtbanner: ein Pergament im Eichenrahmen mit fünf Reitern – Übersicht (Stufe, Betten, Ansehen,
 * Baustellen, Name), Anheuern (die acht Berufe mit Lohn), Bewohner (wer hier wohnt und was er gerade tut), Bauen (die
 * Baupläne) und Krone (die Voraussetzungen der Krönung). Alles, was hier angeklickt wird, prüft der Server noch einmal.
 */
public class TownScreen extends Screen implements UiTheme.ParchmentStyle {
    /** Wann das Fenster aufging (für das sanfte Aufgehen, siehe {@link UiMotion}). */
    private long openedAt;
    private static final Identifier BACKGROUND = KingdomsAtWar.id("textures/gui/town.png");
    static final int WIDTH = 320;
    static final int HEIGHT = 210;

    // Farben auf dem Pergament
    static final int TEXT = 0xFF3B2611;
    static final int MUTED = 0xFF7A6448;
    static final int GOOD = 0xFF2E6B2E;
    static final int BAD = 0xFFA83224;
    static final int GOLD_TEXT = 0xFFF2CE6B;
    static final int RIBBON_TEXT = 0xFFE9DDBF;
    static final int LINE = 0xFFB89C69;
    static final int LINE_LIGHT = 0xFFF3E6C4;
    static final int CARD = 0x26FFF6DC;
    static final int CARD_HOVER = 0x4DFFF3CF;
    static final int CARD_BORDER = 0xFFC2A472;

    /** Inhalt: unter den Reitern bis zum unteren Rahmen. */
    private static final int CONTENT_X = 9;
    private static final int CONTENT_Y = 52;
    private static final int CONTENT_W = 302;
    private static final int CONTENT_H = 149;
    private static final int ROW_H = 17;
    private static final int VISIBLE_ROWS = 7;

    enum Tab {
        OVERVIEW("overview"), HIRE("hire"), RESIDENTS("residents"), BUILD("build"), REALMS("realms"), COUNCIL("council"), CROWN("crown"),
        REIGN("reign");

        final String id;

        Tab(String id) {
            this.id = id;
        }

        Component title() {
            return Component.translatable("gui.kingdomsatwar.town.tab." + this.id);
        }

        ItemStack icon() {
            return switch (this) {
                case OVERVIEW -> new ItemStack(ModBlocks.TOWN_BANNER.get());
                case HIRE -> new ItemStack(ModItems.GOLD_COIN.get());
                case RESIDENTS -> new ItemStack(Items.BED.red());
                case BUILD -> new ItemStack(ModItems.BLUEPRINT.get());
                case REALMS -> new ItemStack(io.github.sirschrolli.kingdomsatwar.registry.Envoys.CHARTER.get());
                case COUNCIL -> new ItemStack(Items.BELL);
                case CROWN -> new ItemStack(ModItems.GEMSTONE_CROWN.get());
                case REIGN -> new ItemStack(Items.WRITABLE_BOOK);
            };
        }
    }

    /** Eine anklickbare Fläche (wird bei jedem Bild neu eingetragen). */
    private record Hotspot(int x, int y, int w, int h, boolean active, Runnable action) {
        boolean contains(double mx, double my) {
            return mx >= this.x && mx < this.x + this.w && my >= this.y && my < this.y + this.h;
        }
    }

    private final BlockPos banner;
    private TownView view;
    private Tab tab = Tab.OVERVIEW;
    /** Der Reiter, der zuletzt gezeichnet wurde, und wann er erschien (für das Hereingleiten). */
    private @Nullable Tab drawnTab;
    private long tabShownAt;
    private int left;
    private int top;
    private @Nullable EditBox nameBox;
    /** Wird gerade der Name der Siedlung bearbeitet (Eingabefeld im blauen Band)? */
    private boolean editingName;
    private final List<Hotspot> hotspots = new ArrayList<>();
    private int residentScroll;
    /** Bürger, dessen Entlassung gerade bestätigt werden soll (zweiter Klick), und wie lange noch. */
    private java.util.@Nullable UUID confirmDismiss;
    /** Seit 1.0 Beta 17, Reiter „Bauen“, Seite „Gebäude“: wie weit geblättert ist, und welches Gebäude abgerissen werden soll (zweiter Klick). */
    private int buildingScroll;
    private @Nullable BlockPos confirmDemolish;
    /** Wen der Herr absetzen will (oder ob ein Mitregent niederlegen will) – zweiter Klick bestätigt. */
    private @Nullable String confirmCouncil;
    private int confirmTicks;
    /** Seit 3.0.3, Reiter „Reiche“: wie weit geblättert ist, und welche Handlung gerade bestätigt werden soll („Kennung/Handlung“). */
    private int realmScroll;
    private @Nullable String confirmRealm;
    /** Seit 3.0.4, Reiter „Herrschaft“: welches Reich die Spione als Ziel haben (Kennung) und welche Mission bestätigt werden soll. */
    private @Nullable String spyTarget;
    private @Nullable String confirmSpy;
    /** Seit 3.2.1: welche Seite der Reiter Bauen zeigt (0 die Siedlung, 1 Burg und Garten) – bleibt beim nächsten Öffnen. */
    private static int buildPage;
    /** Dragon Architect: eigene Baupläne statt der Baupläne der Siedlung zeigen (im Reiter Bauen). */
    private boolean showPlans;
    private List<io.github.sirschrolli.kingdomsatwar.architect.PlanInfo> plans =
            io.github.sirschrolli.kingdomsatwar.client.architect.ArchitectClient.plans();
    private int planScroll;
    /** Dragon Architect: die Schematiken des Servers zum Einlesen zeigen (statt der eigenen Pläne). */
    private boolean showImport;
    private List<io.github.sirschrolli.kingdomsatwar.architect.io.SchematicFiles.Entry> imports = List.of();
    private boolean importsLoaded;
    private int importScroll;
    /** Plan, dessen Löschen gerade bestätigt werden soll (zweiter Klick). */
    private @Nullable String confirmDelete;
    private @Nullable Component notice;
    private boolean noticeGood;
    private int noticeTicks;
    private int ticks;

    public TownScreen(BlockPos banner, TownView view) {
        super(Component.literal(view.name()));
        this.banner = banner;
        this.view = view;
    }

    public BlockPos banner() {
        return this.banner;
    }

    /** Für Vorführungen: einen Reiter auswählen (0 = Übersicht … 4 = Rat, 5 = Krone). */
    public void selectTab(int index) {
        this.tab = Tab.values()[Mth.clamp(index, 0, Tab.values().length - 1)];
        this.showPlans = false;
        this.updateWidgets();
    }

    /** Für Vorführungen: im Reiter Bauen eine Seite wählen (0 die Siedlung, 1 Burg und Garten, 2 die Gebäude). */
    public static void selectBuildPage(int page) {
        buildPage = Mth.clamp(page, 0, BUILDINGS_PAGE);
    }

    /** Für Vorführungen: auf der Seite der Wunder die Zeichnung dieses Wunders zeigen. */
    public static void showWonder(BuildingType type) {
        if (net.minecraft.client.Minecraft.getInstance().gui.screen() instanceof TownScreen screen) {
            screen.shownWonder = type;
        }
    }

    /** Für Vorführungen: im Reiter Bauen die eigenen Baupläne zeigen. */
    public void showPlans() {
        this.tab = Tab.BUILD;
        this.showPlans = true;
        this.showImport = false;
        this.send(TownActions.PLANS, 0, "");
        this.updateWidgets();
    }

    /** Neue Liste der Schematiken zum Einlesen vom Server. */
    public void updateImports(List<io.github.sirschrolli.kingdomsatwar.architect.io.SchematicFiles.Entry> files) {
        this.imports = files;
        this.importsLoaded = true;
        this.importScroll = Mth.clamp(this.importScroll, 0, Math.max(0, files.size() - IMPORT_ROWS));
    }

    /** Für Vorführungen: die Schematiken zum Einlesen zeigen. */
    public void showImport() {
        this.tab = Tab.BUILD;
        this.showPlans = true;
        this.showImport = true;
        this.send(TownActions.IMPORT_LIST, 0, "");
        this.updateWidgets();
    }

    /** Neue Liste der eigenen Baupläne vom Server. */
    public void updatePlans(List<io.github.sirschrolli.kingdomsatwar.architect.PlanInfo> plans) {
        this.plans = plans;
        this.planScroll = Mth.clamp(this.planScroll, 0, Math.max(0, plans.size() - PLAN_ROWS));
    }

    /** Neue Daten vom Server (nach einer Handlung); Reiter und Bildlauf bleiben. */
    public void update(TownView view, @Nullable Component notice, boolean good) {
        this.view = view;
        if (notice != null) {
            this.notice = notice;
            this.noticeGood = good;
            this.noticeTicks = 80;
        }
        if (this.nameBox != null && !this.nameBox.isFocused()) {
            this.nameBox.setValue(view.name());
        }
        this.residentScroll = Mth.clamp(this.residentScroll, 0, Math.max(0, view.residents().size() - VISIBLE_ROWS));
    }

    @Override
    protected void init() {
        if (this.openedAt == 0L) {
            this.openedAt = Util.getMillis();
        }
        this.left = (this.width - WIDTH) / 2;
        this.top = (this.height - HEIGHT) / 2;
        this.nameBox = new EditBox(this.font, this.left + 30, this.top + 11, 170, 14, Component.translatable("gui.kingdomsatwar.town.name_hint"));
        this.nameBox.setMaxLength(32);
        this.nameBox.setValue(this.view.name());
        this.nameBox.setHint(Component.translatable("gui.kingdomsatwar.town.name_hint"));
        this.addRenderableWidget(this.nameBox);
        this.updateWidgets();
        // die eigenen Baupläne frisch vom Server (für die Karte „Eigene Pläne“)
        this.send(TownActions.PLANS, 0, "");
    }

    private void updateWidgets() {
        if (this.nameBox != null) {
            this.nameBox.visible = this.editingName && this.view.lord();
            if (!this.nameBox.visible) {
                this.nameBox.setFocused(false);
            }
        }
    }

    // =====================================================================================
    // Ablauf
    // =====================================================================================

    @Override
    public void tick() {
        this.ticks++;
        if (this.noticeTicks > 0) {
            this.noticeTicks--;
        }
        if (this.confirmTicks > 0 && --this.confirmTicks == 0) {
            this.confirmDismiss = null;
            this.confirmDemolish = null;
            this.confirmDelete = null;
            this.confirmCouncil = null;
            this.confirmRealm = null;
            this.confirmSpy = null;
        }
        // alle zwei Sekunden auffrischen (Bewohner wandern, Baustellen wachsen)
        if (this.ticks % 40 == 0) {
            this.send(TownActions.REFRESH, 0, "");
        }
        if (this.minecraft.player == null || this.minecraft.level == null
                || this.minecraft.player.distanceToSqr(Vec3.atCenterOf(this.banner)) > TownActions.RANGE * TownActions.RANGE
                || !this.minecraft.level.getBlockState(this.banner).is(ModBlocks.TOWN_BANNER.get())) {
            this.onClose();
        }
    }

    private void send(int action, int arg, String text) {
        ClientPacketDistributor.sendToServer(new TownActionPayload(this.banner, action, arg, text));
    }

    private void click() {
        this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0f));
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        for (Hotspot spot : List.copyOf(this.hotspots)) {
            if (spot.contains(event.x(), event.y())) {
                if (spot.active()) {
                    this.click();
                    spot.action().run();
                }
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (this.tab == Tab.REALMS) {
            this.realmScroll = Math.max(0, this.realmScroll - (int) Math.signum(scrollY));   // nach oben begrenzt beim Zeichnen
            return true;
        }
        if (this.tab == Tab.REIGN && scrollY != 0.0) {
            this.cycleSpyTarget(scrollY > 0.0 ? -1 : 1);
            return true;
        }
        if (this.tab == Tab.RESIDENTS) {
            int max = Math.max(0, this.view.residents().size() - VISIBLE_ROWS);
            this.residentScroll = Mth.clamp(this.residentScroll - (int) Math.signum(scrollY), 0, max);
            return true;
        }
        if (this.tab == Tab.BUILD && this.showPlans && this.showImport) {
            int max = Math.max(0, this.imports.size() - IMPORT_ROWS);
            this.importScroll = Mth.clamp(this.importScroll - (int) Math.signum(scrollY), 0, max);
            return true;
        }
        if (this.tab == Tab.BUILD && this.showPlans) {
            int max = Math.max(0, this.plans.size() - PLAN_ROWS);
            this.planScroll = Mth.clamp(this.planScroll - (int) Math.signum(scrollY), 0, max);
            return true;
        }
        if (this.tab == Tab.BUILD && buildPage == BUILDINGS_PAGE) {
            int max = Math.max(0, this.view.care().buildings().size() - BUILDING_ROWS);
            this.buildingScroll = Mth.clamp(this.buildingScroll - (int) Math.signum(scrollY), 0, max);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (this.editingName && this.nameBox != null) {
            if (event.isConfirmation()) {
                this.rename();
                return true;
            }
            if (event.isEscape()) {
                this.editingName = false;
                this.updateWidgets();
                return true;
            }
            return this.nameBox.keyPressed(event) || this.nameBox.canConsumeInput() || super.keyPressed(event);
        }
        if (this.minecraft.options.keyInventory.matches(event)) {
            this.onClose();
            return true;
        }
        return super.keyPressed(event);
    }

    private void startRename() {
        if (this.nameBox != null) {
            this.editingName = true;
            this.updateWidgets();
            this.nameBox.setValue(this.view.name());
            this.setFocused(this.nameBox);
            this.nameBox.setFocused(true);
        }
    }

    private void rename() {
        if (this.nameBox != null) {
            String name = this.nameBox.getValue().strip();
            if (!name.isEmpty() && !name.equals(this.view.name())) {
                this.send(TownActions.RENAME, 0, name);
            }
            this.nameBox.setFocused(false);
        }
        this.editingName = false;
        this.updateWidgets();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean isInGameUi() {
        return true;
    }

    // =====================================================================================
    // Zeichnen
    // =====================================================================================

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractBackground(g, mouseX, mouseY, a);
        UiMotion.begin(g, this.openedAt, this.width / 2.0f, this.height / 2.0f);
        g.blit(RenderPipelines.GUI_TEXTURED, BACKGROUND, this.left, this.top, 0.0f, 0.0f, WIDTH, HEIGHT, WIDTH, HEIGHT);
        UiMotion.end(g);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        UiMotion.begin(g, this.openedAt, this.width / 2.0f, this.height / 2.0f);
        try {
            this.extractWindow(g, mouseX, mouseY, a);
        } finally {
            UiMotion.end(g);
        }
    }

    private void extractWindow(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        this.hotspots.clear();
        // wer abgesetzt wurde (oder sein Amt niederlegt), sieht die Reiter des Verwaltens nicht mehr
        if (!java.util.Arrays.asList(this.tabs()).contains(this.tab)) {
            this.tab = Tab.OVERVIEW;
        }
        this.updateWidgets();
        this.drawHeader(g, mouseX, mouseY);
        this.drawTabs(g, mouseX, mouseY);
        int x = this.left + CONTENT_X;
        int y = this.top + CONTENT_Y;
        // ein neuer Reiter gleitet sanft von rechts herein (seit 1.12)
        if (this.tab != this.drawnTab) {
            this.drawnTab = this.tab;
            this.tabShownAt = this.openedAt != 0L && Util.getMillis() - this.openedAt > 150L ? Util.getMillis() : 0L;
        }
        float slide = 1.0f - UiMotion.open(this.tabShownAt);
        g.pose().pushMatrix();
        g.pose().translate(12.0f * slide, 0.0f);
        switch (this.tab) {
            case OVERVIEW -> this.drawOverview(g, x, y, mouseX, mouseY);
            case HIRE -> this.drawHire(g, x, y, mouseX, mouseY);
            case RESIDENTS -> this.drawResidents(g, x, y, mouseX, mouseY);
            case BUILD -> {
                if (this.showPlans && this.showImport) {
                    this.drawImports(g, x, y, mouseX, mouseY);
                } else if (this.showPlans) {
                    this.drawPlans(g, x, y, mouseX, mouseY);
                } else {
                    this.drawBuild(g, x, y, mouseX, mouseY);
                }
            }
            case REALMS -> this.drawRealms(g, x, y, mouseX, mouseY);
            case COUNCIL -> this.drawCouncil(g, x, y, mouseX, mouseY);
            case CROWN -> this.drawCrown(g, x, y, mouseX, mouseY);
            case REIGN -> this.drawReign(g, x, y, mouseX, mouseY);
        }
        g.pose().popMatrix();
        Runnable overlay = this.overlay;
        this.overlay = null;
        if (overlay != null) {
            overlay.run();
        }
        if (this.notice != null && this.noticeTicks > 0) {
            int w = this.font.width(this.notice) + 12;
            int nx = this.left + (WIDTH - w) / 2;
            int ny = this.top + HEIGHT - 22;
            int alpha = Math.min(255, this.noticeTicks * 12);
            g.fill(nx, ny, nx + w, ny + 13, (Math.min(alpha, 0xE0) << 24) | (this.noticeGood ? 0x1E3A1E : 0x4A1612));
            g.outline(nx, ny, w, 13, (alpha << 24) | (this.noticeGood ? 0x6FA35F : 0xD0704F));
            g.text(this.font, this.notice, nx + 6, ny + 3, (alpha << 24) | 0xF3E6C4, false);
        }
        super.extractRenderState(g, mouseX, mouseY, a);
    }

    /** Wird über allem anderen gezeichnet (die Karte einer Großbaustelle). */
    private @Nullable Runnable overlay;

    /**
     * Die Karte einer Großbaustelle: jeder Abschnitt ein Feld (Norden oben) – offen, Rohbau, fertig oder gerade in Arbeit –,
     * dazu wie viele fertig sind und wie viele Baumeister daran arbeiten. Auf Blaupausen-Papier wie die Baupläne.
     */
    private void drawSiteMap(GuiGraphicsExtractor g, TownView.SiteView site, int mouseX, int mouseY) {
        int w = Math.max(1, site.width());
        int d = Math.max(1, site.map().length / w);
        int cell = Mth.clamp(112 / Math.max(w, d), 2, 8);
        int mapW = w * cell;
        int mapH = d * cell;
        Component title = Component.translatable("gui.kingdomsatwar.town.site.title").withStyle(ChatFormatting.BOLD);
        Component done = Component.translatable("gui.kingdomsatwar.town.site.done", site.done(), site.map().length);
        Component crew = Component.translatable(site.builders() == 1 ? "gui.kingdomsatwar.town.site.builder" : "gui.kingdomsatwar.town.site.builders",
                site.builders());
        int textW = Math.max(this.font.width(title), Math.max(this.font.width(done), this.font.width(crew)));
        int pw = Math.max(Math.max(mapW, textW), 150) + 14;
        int ph = 38 + mapH + 18;
        int px = Math.min(mouseX + 14, this.width - pw - 4);
        int py = Mth.clamp(mouseY - ph / 2, 4, this.height - ph - 4);
        // Blaupausen-Papier
        g.fill(px, py, px + pw, py + ph, 0xF21D3B5C);
        for (int gx = px + 6; gx < px + pw; gx += 6) {
            g.fill(gx, py + 1, gx + 1, py + ph - 1, 0x1EA9C8F0);
        }
        for (int gy = py + 6; gy < py + ph; gy += 6) {
            g.fill(px + 1, gy, px + pw - 1, gy + 1, 0x1EA9C8F0);
        }
        g.outline(px, py, pw, ph, 0xFF9DBBE4);
        g.outline(px + 2, py + 2, pw - 4, ph - 4, 0x509DBBE4);
        g.text(this.font, title, px + 7, py + 6, 0xFFF2C23A, false);
        g.text(this.font, done, px + 7, py + 17, 0xFFF3F7FF, false);
        g.text(this.font, crew, px + 7, py + 27, 0xFFBFD5F2, false);
        int mx = px + (pw - mapW) / 2;
        int my = py + 38;
        g.fill(mx - 1, my - 1, mx + mapW + 1, my + mapH + 1, 0xFF0F2238);
        boolean blink = (System.currentTimeMillis() / 400L) % 2L == 0L;
        for (int i = 0; i < site.map().length; i++) {
            int cx = mx + (i % w) * cell;
            int cy = my + (i / w) * cell;
            int color = switch (site.map()[i]) {
                case SiteSections.FRAME -> 0xFFD9A441;
                case SiteSections.DONE -> 0xFF6FBF5A;
                case 3 -> blink ? 0xFFF3F7FF : 0xFFBFD5F2;
                default -> 0xFF3A5A7E;
            };
            g.fill(cx, cy, cx + Math.max(1, cell - (cell > 3 ? 1 : 0)), cy + Math.max(1, cell - (cell > 3 ? 1 : 0)), color);
        }
        // Zeichenerklärung
        int ly = my + mapH + 6;
        int lx = px + 7;
        int[] colors = {0xFF3A5A7E, 0xFFD9A441, 0xFF6FBF5A, 0xFFF3F7FF};
        String[] keys = {"open", "frame", "done_key", "busy"};
        for (int k = 0; k < 4; k++) {
            g.fill(lx, ly + 1, lx + 6, ly + 7, colors[k]);
            Component label = Component.translatable("gui.kingdomsatwar.town.site." + keys[k]);
            g.text(this.font, label, lx + 8, ly, 0xFFBFD5F2, false);
            lx += 8 + this.font.width(label) + 6;
        }
    }

    private void drawHeader(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        int x0 = this.left;
        int y0 = this.top;
        this.itemScaled(g, new ItemStack(ModBlocks.TOWN_BANNER.get()), x0 + 11, y0 + 10, 1.0f);
        if (this.editingName) {
            this.woodButton(g, x0 + 204, y0 + 11, 16, 14, Component.literal("✔"), true, mouseX, mouseY, this::rename,
                    List.of(Component.translatable("gui.kingdomsatwar.town.rename")));
        } else {
            MutableComponent name = Component.literal(this.view.name()).withStyle(ChatFormatting.BOLD);
            g.text(this.font, name, x0 + 31, y0 + 14, GOLD_TEXT, true);
            int nx = x0 + 35 + this.font.width(name);
            if (this.view.crowned()) {
                this.itemScaled(g, new ItemStack(ModItems.GEMSTONE_CROWN.get()), nx, y0 + 11, 0.75f);
                nx += 15;
            }
            if (this.view.lord()) {
                this.woodButton(g, nx, y0 + 11, 14, 14, Component.literal("✎"), true, mouseX, mouseY, this::startRename,
                        List.of(Component.translatable("gui.kingdomsatwar.town.rename")));
            }
        }
        Component tier = Component.translatable(this.view.tierValue().translationKey());
        g.text(this.font, tier, x0 + WIDTH - 12 - this.font.width(tier), y0 + 14, RIBBON_TEXT, true);
    }

    /**
     * Die Reiter für diesen Spieler: Wer die Siedlung (mit)verwaltet, sieht Anheuern; den Rat sieht der Herr, sobald er nicht
     * allein spielt (oder schon Mitregenten hat), und jeder Mitregent; die Krone bleibt beim Herrn. Gäste sehen Übersicht,
     * Bewohner und Bauten.
     */
    private Tab[] tabs() {
        TownView v = this.view;
        List<Tab> tabs = new java.util.ArrayList<>(v.isOwner() ? List.of(Tab.OVERVIEW, Tab.HIRE, Tab.RESIDENTS, Tab.BUILD)
                : List.of(Tab.OVERVIEW, Tab.RESIDENTS, Tab.BUILD));
        // seit 3.0.4: Steuern, Stimmung, Stadtkasse, Lehen, Erlasse und Spione
        if (v.isOwner() && v.reign().isPresent()) {
            tabs.add(Tab.REIGN);
        }
        // seit 3.0.3: die Reiche der anderen Spieler – sobald es welche gibt (oder hier noch jemand mitspielt)
        if (v.isOwner() && (!v.lords().isEmpty() || withOthers())) {
            tabs.add(Tab.REALMS);
        }
        if (v.lord() ? !v.council().isEmpty() || !v.candidates().isEmpty() || withOthers() : v.isOwner()) {
            tabs.add(Tab.COUNCIL);
        }
        if (v.lord()) {
            tabs.add(Tab.CROWN);
        }
        return tabs.toArray(Tab[]::new);
    }

    /** Spielt hier noch jemand mit (Server, LAN, Essential)? */
    public static boolean withOthers() {
        net.minecraft.client.Minecraft minecraft = net.minecraft.client.Minecraft.getInstance();
        return !minecraft.isLocalServer() || minecraft.getConnection() != null && minecraft.getConnection().getOnlinePlayers().size() > 1;
    }

    private void drawTabs(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        Tab[] tabs = this.tabs();
        // Alle Reiter müssen aufs Pergament passen (deutsch sind sie breit): erst wird der Rand innen schmaler, dann die
        // Schrift kleiner; übriger Platz wird gleichmäßig verteilt, der letzte Reiter endet bündig am rechten Rand.
        int gap = 2;
        int room = CONTENT_W - gap * (tabs.length - 1);
        int[] text = new int[tabs.length];
        int natural = 0;
        for (int i = 0; i < tabs.length; i++) {
            text[i] = this.font.width(tabs[i].title());
            natural += text[i];
        }
        int pad = natural + tabs.length * (10 + 3 + 8) <= room ? 4 : 2;
        float textScale = Math.min(1.0f, (room - tabs.length * (10 + 3 + 2 * pad)) / (float) Math.max(1, natural));
        int[] widths = new int[tabs.length];
        // seit 3.0.4: Wären die Namen zu klein, zeigen die übrigen Reiter nur ihr Bild (der Name beim Darüberfahren) – der gewählte
        // bekommt den Platz für Bild und Namen
        boolean compact = textScale < 0.9f;
        if (compact) {
            int active = Math.max(0, java.util.Arrays.asList(tabs).indexOf(this.tab));
            int iconW = 20;
            for (int i = 0; i < tabs.length; i++) {
                widths[i] = i == active ? room - iconW * (tabs.length - 1) : iconW;
            }
            textScale = Math.min(1.0f, (widths[active] - (10 + 3 + 8)) / (float) Math.max(1, text[active]));
        } else {
            int total = 0;
            for (int i = 0; i < tabs.length; i++) {
                widths[i] = pad + 10 + 3 + (int) Math.ceil(text[i] * textScale) + pad;
                total += widths[i];
            }
            int spare = Math.max(0, room - total);
            for (int i = 0; i < tabs.length; i++) {
                widths[i] += spare / tabs.length + (i < spare % tabs.length ? 1 : 0);
            }
        }
        int x = this.left + CONTENT_X;
        int y = this.top + 32;
        for (int i = 0; i < tabs.length; i++) {
            Tab t = tabs[i];
            int w = widths[i];
            boolean active = t == this.tab;
            boolean hover = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + 17;
            int fill = active ? 0xFFF1E2BC : UiMotion.mix(0xFFD6BF8C, 0xFFE3CE9E, UiMotion.hover(x, y, w, 17, hover));
            g.fill(x, y, x + w, y + 17, fill);
            g.fill(x, y, x + w, y + 1, active ? 0xFF8A6A3E : 0xFF9C7F52);
            g.fill(x, y, x + 1, y + 17, active ? 0xFF8A6A3E : 0xFF9C7F52);
            g.fill(x + w - 1, y, x + w, y + 17, active ? 0xFF8A6A3E : 0xFF9C7F52);
            if (active) {
                g.fill(x + 1, y + 1, x + w - 1, y + 2, 0xFFFFF6DA);
            } else {
                g.fill(x, y + 16, x + w, y + 17, 0xFF9C7F52);
            }
            if (compact && !active) {
                // nur das Bild, etwas größer; der Name beim Darüberfahren
                this.itemScaled(g, t.icon(), x + (w - 12) / 2, y + 2, 0.75f);
                if (hover) {
                    g.setTooltipForNextFrame(this.font, List.of(t.title().getVisualOrderText()), mouseX, mouseY);
                }
                this.hotspots.add(new Hotspot(x, y, w, 17, true, () -> {
                    this.tab = t;
                    this.confirmDismiss = null;
                    this.showPlans = false;
                    this.showImport = false;
                    this.updateWidgets();
                }));
                x += w + gap;
                continue;
            }
            int inner = 10 + 3 + Math.round(this.font.width(t.title()) * textScale);
            int ix = x + (w - inner) / 2;
            this.itemScaled(g, t.icon(), ix, y + 3, 0.625f);
            if (textScale < 1.0f) {
                g.pose().pushMatrix();
                g.pose().translate(ix + 13, y + 5 + 4.0f * (1.0f - textScale));
                g.pose().scale(textScale, textScale);
                g.text(this.font, t.title(), 0, 0, active ? TEXT : MUTED, false);
                g.pose().popMatrix();
            } else {
                g.text(this.font, t.title(), ix + 13, y + 5, active ? TEXT : MUTED, false);
            }
            if (!active) {
                this.hotspots.add(new Hotspot(x, y, w, 17, true, () -> {
                    this.tab = t;
                    this.confirmDismiss = null;
                    this.showPlans = false;
                    this.showImport = false;
                    this.updateWidgets();
                }));
            }
            x += w + gap;
        }
        // Linie unter den Reitern (unterbrochen beim aktiven)
        g.fill(this.left + CONTENT_X, y + 17, this.left + CONTENT_X + CONTENT_W, y + 18, 0x40765A34);
    }

    // ---------------------------------------------------------------- Übersicht

    private void drawOverview(GuiGraphicsExtractor g, int x0, int y0, int mouseX, int mouseY) {
        TownView v = this.view;
        int x = x0 + 5;
        int y = y0 + 4;
        if (!v.isOwner()) {
            g.text(this.font, Component.translatable("gui.kingdomsatwar.town.foreign", v.owner()), x, y, MUTED, false);
            y += 13;
        }
        // Stufe mit Fortschritt zur nächsten
        TownTier tier = v.tierValue();
        g.text(this.font, Component.translatable("gui.kingdomsatwar.town.tier").withStyle(ChatFormatting.ITALIC), x, y, MUTED, false);
        g.text(this.font, Component.translatable(tier.translationKey()).withStyle(ChatFormatting.BOLD), x + 46, y, TEXT, false);
        y += 12;
        int residents = v.residents().size();
        if (tier == TownTier.CITY) {
            this.bar(g, x, y, 136, 6, 1.0f, 0xFFC89A2E);
            y += 9;
            y = this.wrapped(g, Component.translatable("gui.kingdomsatwar.town.max_tier", residents), x, y, 140, MUTED);
        } else {
            TownTier next = tier.next();
            float f = (residents - tier.residents()) / (float) Math.max(1, next.residents() - tier.residents());
            this.bar(g, x, y, 136, 6, f, 0xFF5E8C3A);
            y += 9;
            y = this.wrapped(g, Component.translatable("gui.kingdomsatwar.town.next_tier", residents, next.residents() - residents,
                    Component.translatable(next.translationKey())), x, y, 140, MUTED);
        }
        // seit 1.0 Beta 17: beim Darüberfahren, wie weit die Siedlung reicht und was die nächste Stufe bringt
        if (this.inside(mouseX, mouseY, x, y0 + 2, 142, y - y0 - 2)) {
            this.tierTooltip(g, tier, mouseX, mouseY);
        }
        y += 5;
        // Betten, Zuzug, Stimmung (wer hier nicht regiert, sieht statt der Stimmung den Herrn). Seit 1.0 Beta 17 zählen die Plätze am
        // Lagerfeuer nur im Lager der ersten Tage mit – danach die richtigen Betten und wer keins hat
        int homeless = this.homeless();
        boolean crowded = homeless > 0 && tier != TownTier.CAMP;
        this.itemScaled(g, new ItemStack(Items.BED.red()), x, y - 3, 0.75f);
        this.fitted(g, tier == TownTier.CAMP ? Component.translatable("gui.kingdomsatwar.town.beds.places", residents, v.capacity())
                : crowded ? Component.translatable("gui.kingdomsatwar.town.beds.without", homeless, residents)
                : Component.translatable("gui.kingdomsatwar.town.beds", residents, this.houseBeds()), x + 15, y, 125, crowded ? 0xFF8A6A10 : TEXT);
        if (this.inside(mouseX, mouseY, x, y - 3, 140, 12)) {
            g.setTooltipForNextFrame(this.font, this.bedTip(), mouseX, mouseY);
        }
        y += 13;
        this.drawSettlers(g, x, y, mouseX, mouseY);
        y += 13;
        if (v.reign().isPresent()) {
            TownView.ReignView reign = v.reign().get();
            this.moodFace(g, x + 1, y - 1, reign.mood());
            boolean rising = reign.rebels() > 0;
            this.fitted(g, rising ? Component.translatable("gui.kingdomsatwar.town.reign.rising", reign.rebels(), reign.risen())
                    : Component.translatable("gui.kingdomsatwar.town.mood", Component.translatable("gui.kingdomsatwar.town.reign.mood." + moodWord(reign.mood()))),
                    x + 15, y, 125, rising || reign.mood() < io.github.sirschrolli.kingdomsatwar.war.Reign.UNREST ? BAD : reign.mood() < 40 ? 0xFF8A6A10 : TEXT);
            if (this.inside(mouseX, mouseY, x, y - 3, 140, 12)) {
                g.setTooltipForNextFrame(this.font, this.moodTip(reign), mouseX, mouseY);
            }
        } else {
            this.itemScaled(g, new ItemStack(ModBlocks.THRONE.get()), x, y - 3, 0.75f);
            this.fitted(g, Component.translatable("gui.kingdomsatwar.town.owner", v.owner()), x + 15, y, 125, TEXT);
        }
        y += 13;
        // Essen im Lager: für wie viele Tage es die Bürger satt macht
        this.itemScaled(g, new ItemStack(Items.BREAD), x, y - 3, 0.75f);
        int days = v.foodDays();
        boolean hungry = v.residents().stream().anyMatch(r -> r.state() == 4);
        Component food = v.residents().isEmpty() ? Component.translatable("gui.kingdomsatwar.town.food.none_needed")
                : Component.translatable(days == 1 ? "gui.kingdomsatwar.town.food.day" : "gui.kingdomsatwar.town.food.days", days);
        this.fitted(g, food, x + 15, y, 125, hungry || days < 1 && !v.residents().isEmpty() ? BAD : days < 3 ? 0xFF8A6A10 : TEXT);
        if (mouseX >= x && mouseX < x + 140 && mouseY >= y - 3 && mouseY < y + 10) {
            boolean cooks = v.care().cooks();
            List<FormattedCharSequence> tip = new ArrayList<>(this.font.split(Component.translatable("gui.kingdomsatwar.town.food.hint",
                    v.food() / (cooks ? io.github.sirschrolli.kingdomsatwar.economy.town.TownLife.COOKED_MEAL
                            : io.github.sirschrolli.kingdomsatwar.economy.town.TownFood.MEAL)), 220));
            // was gestern hereinkam und was gegessen wurde: Reicht ein Feld, oder braucht es noch eines?
            if (v.care().brought() > 0 || v.care().eaten() > 0) {
                tip.addAll(this.font.split(Component.translatable("gui.kingdomsatwar.town.food.yesterday", v.care().brought(), v.care().eaten())
                        .withStyle(v.care().brought() >= v.care().eaten() ? ChatFormatting.GREEN : ChatFormatting.YELLOW), 220));
            }
            // seit 1.0 Beta 17: der Wirt kocht für alle, und die Garnison isst mit
            tip.addAll(this.font.split(Component.translatable(cooks ? "gui.kingdomsatwar.town.food.cook" : "gui.kingdomsatwar.town.food.no_cook")
                    .withStyle(cooks ? ChatFormatting.GREEN : ChatFormatting.GRAY), 220));
            tip.addAll(this.font.split(Component.translatable("gui.kingdomsatwar.town.food.garrison").withStyle(ChatFormatting.DARK_GRAY), 220));
            g.setTooltipForNextFrame(this.font, tip, mouseX, mouseY);
        }
        y += 15;
        // Ansehen
        Reputation.Rank rank = v.rank();
        g.text(this.font, Component.translatable("gui.kingdomsatwar.town.reputation").withStyle(ChatFormatting.ITALIC), x, y, MUTED, false);
        g.text(this.font, Component.translatable(rank.translationKey()).withStyle(ChatFormatting.BOLD), x + 46, y, TEXT, false);
        y += 12;
        if (rank == Reputation.Rank.LEGENDARY) {
            this.bar(g, x, y, 136, 6, 1.0f, 0xFFC89A2E);
            y += 9;
            y = this.wrapped(g, Component.translatable("gui.kingdomsatwar.town.reputation_max", v.reputation()), x, y, 140, MUTED);
        } else {
            Reputation.Rank next = rank.next();
            float f = (v.reputation() - rank.points()) / (float) Math.max(1, next.points() - rank.points());
            this.bar(g, x, y, 136, 6, f, 0xFFB0802A);
            y += 9;
            y = this.wrapped(g, Component.translatable("gui.kingdomsatwar.town.reputation_next", v.reputation(), next.points() - v.reputation(),
                    Component.translatable(next.translationKey())), x, y, 140, MUTED);
        }
        y += 1;
        Component discount = v.crowned() && v.lord() ? Component.translatable("gui.kingdomsatwar.town.all_free")
                : Component.translatable("gui.kingdomsatwar.town.discount", rank.discount());
        this.wrapped(g, discount, x, y, 140, v.crowned() && v.lord() ? GOOD : TEXT);

        // rechte Spalte: Baustellen
        int rx = x0 + 158;
        int ry = y0 + 4;
        g.fill(rx - 7, y0 + 2, rx - 6, y0 + CONTENT_H - 4, 0x40765A34);
        Component heading = Component.translatable("gui.kingdomsatwar.town.projects").withStyle(ChatFormatting.BOLD);
        g.text(this.font, heading, rx, ry, TEXT, false);
        ry += 13;
        if (v.projects().isEmpty()) {
            for (FormattedCharSequence line : this.font.split(Component.translatable("gui.kingdomsatwar.town.no_projects"), 138)) {
                g.text(this.font, line, rx, ry, MUTED, false);
                ry += 10;
            }
        }
        // unten das Lager (eine Zeile) oder der Hinweis, wie man eins anlegt (so viele Zeilen, wie er braucht)
        int storageY = y0 + CONTENT_H - (v.storage() ? 16
                : 6 + 10 * this.font.split(Component.translatable("gui.kingdomsatwar.town.storage.none"), 140).size());
        for (int i = 0; i < v.projects().size(); i++) {
            TownView.ProjectView p = v.projects().get(i);
            // seit 1.0 Beta 13: fehlt für den Rest des Baus etwas, bekommt die Karte eine dritte Zeile „Fehlt: …“; steht darüber noch,
            // warum gerade niemand arbeitet (seit 1.0 Beta 17; fehlen nur Baustoffe, sagt das schon diese Zeile), rückt sie etwas tiefer
            TownView.Pause pause = p.pauseValue();
            boolean rests = pause != TownView.Pause.NONE && pause != TownView.Pause.MATERIAL;
            int lackY = rests ? 36 : 29;
            int cardH = p.lack().any() ? lackY + 12 : 30;
            if (ry + cardH > storageY - 4) {
                Component more = Component.translatable("gui.kingdomsatwar.town.more_projects", v.projects().size() - i);
                g.text(this.font, more, rx, ry, MUTED, false);
                break;
            }
            BuildingType type = BuildingType.values()[Mth.clamp(p.type(), 0, BuildingType.values().length - 1)];
            this.card(g, rx, ry, 140, cardH, false);
            this.itemScaled(g, type.custom() ? new ItemStack(ModItems.BLUEPRINT.get()) : new ItemStack(type.icon()), rx + 4, ry + 4, 1.0f);
            String pct = (p.permille() / 10) + " %";
            Component title = buildingName(type, p.name());
            Town.Kind kind = p.kindValue();
            if (kind != Town.Kind.BUILD) {
                // seit 1.0 Beta 17: wird ausgebessert (Schaufel) oder abgerissen (Spitzhacke) – klein über dem Bild
                this.itemScaled(g, new ItemStack(kind == Town.Kind.REPAIR ? Items.IRON_SHOVEL : Items.IRON_PICKAXE), rx + 13, ry + 13, 0.625f);
                String id = kind.getSerializedName();
                title = Component.translatable("gui.kingdomsatwar.town.kind." + id, title);
                if (this.inside(mouseX, mouseY, rx, ry, 98, 14)) {
                    List<FormattedCharSequence> tip = new ArrayList<>();
                    tip.add(title.copy().withStyle(ChatFormatting.GOLD).getVisualOrderText());
                    tip.addAll(this.font.split(Component.translatable("gui.kingdomsatwar.town.kind." + (kind == Town.Kind.CLEAR ? "demolish" : id) + ".hint")
                            .withStyle(ChatFormatting.GRAY), 200));
                    g.setTooltipForNextFrame(this.font, tip, mouseX, mouseY);
                }
            }
            // wer nicht der Erste ist, bekommt rechts neben dem Balken einen Knopf zum Vorziehen
            boolean waits = i > 0 && v.isOwner();
            int barW = waits && !kind.tearsDown() ? 53 : 72;
            g.text(this.font, this.ellipsize(title.getString(), 108 - this.font.width(pct)), rx + 24, ry + 4, TEXT, false);
            g.text(this.font, pct, rx + 136 - this.font.width(pct), ry + 4, MUTED, false);
            if (p.lack().any()) {
                // seit 1.0 Beta 13: was fehlt, mit Bild und Menge (vorher nur „wartet auf …“, abgeschnitten); rot, wenn er wartet
                this.drawLack(g, p, rx, ry + lackY, mouseX, mouseY);
            }
            if (p.stalled() && p.site().isEmpty()) {
                // er wartet: der Balken rot, darüber beim Darüberfahren der Hinweis
                this.bar(g, rx + 24, ry + 16, barW, 6, p.permille() / 1000.0f, 0xFFB0453A);
                if (mouseX >= rx && mouseX < rx + 26 + barW && mouseY >= ry + (kind == Town.Kind.BUILD ? 0 : 14) && mouseY < ry + 27) {
                    Component what = !p.waitingItem().isEmpty() ? p.waitingItem().getHoverName()
                            : Component.translatable(Material.values()[Mth.clamp(p.waiting(), 0, Material.values().length - 1)].translationKey());
                    List<FormattedCharSequence> tip = new ArrayList<>(this.font.split(Component.translatable(
                            !v.storage() ? "gui.kingdomsatwar.town.storage.none"
                                    : !p.waitingItem().isEmpty() ? "gui.kingdomsatwar.town.waiting.precious" : "gui.kingdomsatwar.town.waiting.hint",
                            what).withStyle(ChatFormatting.GRAY), 200));
                    g.setTooltipForNextFrame(this.font, tip, mouseX, mouseY);
                }
            } else {
                this.bar(g, rx + 24, ry + 16, barW, 6, p.permille() / 1000.0f,
                        p.stalled() ? 0xFFB0453A : kind.tearsDown() ? 0xFF96703E : 0xFF5E8C3A);
                if (p.site().isPresent()) {
                    // Großbaustelle: die Abschnitte als feine Teilung im Balken, die Karte beim Darüberfahren
                    TownView.SiteView site = p.site().get();
                    int n = site.map().length;
                    if (n > 1 && n <= 36) {
                        for (int k = 1; k < n; k++) {
                            int tx = rx + 25 + Math.round((barW - 2.0f) * k / n);
                            g.fill(tx, ry + 17, tx + 1, ry + 21, 0x40000000);
                        }
                    }
                    if (mouseX >= rx && mouseX < rx + 26 + barW && mouseY >= ry && mouseY < ry + 30) {
                        this.overlay = () -> this.drawSiteMap(g, site, mouseX, mouseY);
                    }
                }
            }
            // seit 1.0 Beta 17: warum hier gerade niemand arbeitet
            if (rests) {
                boolean calm = pause == TownView.Pause.NEXT || pause == TownView.Pause.OFF;
                this.small(g, Component.translatable(pause.key() + (pause == TownView.Pause.NEXT && i > 1 ? ".later" : "")), rx + 24, ry + 23, barW + 2,
                        calm ? MUTED : BAD);
                if (p.site().isEmpty() && !p.stalled() && this.inside(mouseX, mouseY, rx, ry + (kind == Town.Kind.BUILD ? 0 : 14), 26 + barW, 30)) {
                    List<FormattedCharSequence> tip = new ArrayList<>(this.font.split(Component.translatable(pause.key() + ".full")
                            .withStyle(calm ? ChatFormatting.WHITE : ChatFormatting.RED), 200));
                    tip.addAll(this.font.split(Component.translatable(pause.key() + ".help").withStyle(ChatFormatting.GRAY), 200));
                    g.setTooltipForNextFrame(this.font, tip, mouseX, mouseY);
                }
            }
            if (v.isOwner()) {
                final int index = i;
                final String place = TownActions.place(p.origin());
                int bx = rx + 101;
                if (!kind.tearsDown()) {
                    // Bauweise: ein Ziegel (Block für Block) oder eine Ziegelmauer (abschnittsweise)
                    this.smallButton(g, bx, ry + 13, 16, 14, Component.empty(), true, mouseX, mouseY,
                            () -> this.send(TownActions.FAST, index, place),
                            List.of(Component.translatable(p.fast() ? "gui.kingdomsatwar.town.mode.fast" : "gui.kingdomsatwar.town.mode.slow")
                                            .withStyle(ChatFormatting.GOLD),
                                    Component.translatable(p.fast() ? "gui.kingdomsatwar.town.mode.fast.hint" : "gui.kingdomsatwar.town.mode.slow.hint")
                                            .withStyle(ChatFormatting.GRAY),
                                    Component.translatable("gui.kingdomsatwar.town.mode.switch").withStyle(ChatFormatting.DARK_GRAY)));
                    this.itemScaled(g, new ItemStack(p.fast() ? Items.BRICKS : Items.BRICK), bx + 3, ry + 16, 0.625f);
                    bx -= 19;
                }
                if (waits) {
                    // seit 1.0 Beta 17: diese Baustelle vorziehen
                    this.smallButton(g, bx, ry + 13, 16, 14, Component.literal("▲"), true, mouseX, mouseY,
                            () -> this.send(TownActions.PREFER, index, place),
                            List.of(Component.translatable("gui.kingdomsatwar.town.prefer").withStyle(ChatFormatting.GOLD),
                                    Component.translatable("gui.kingdomsatwar.town.prefer.hint").withStyle(ChatFormatting.GRAY)));
                }
                List<Component> cancel = switch (kind) {
                    case BUILD -> List.of(Component.translatable("gui.kingdomsatwar.town.cancel"),
                            Component.translatable("gui.kingdomsatwar.town.cancel.refund").withStyle(ChatFormatting.GRAY),
                            Component.translatable("gui.kingdomsatwar.town.cancel.clears").withStyle(ChatFormatting.GRAY));
                    case REPAIR -> List.of(Component.translatable("gui.kingdomsatwar.town.cancel.repair"));
                    case DEMOLISH -> List.of(Component.translatable("gui.kingdomsatwar.town.cancel.demolish"),
                            Component.translatable("gui.kingdomsatwar.town.cancel.demolish.hint").withStyle(ChatFormatting.GRAY));
                    case CLEAR -> List.of(Component.translatable("gui.kingdomsatwar.town.cancel.clear"));
                };
                this.smallButton(g, rx + 120, ry + 13, 16, 14, Component.literal("✘"), true, mouseX, mouseY,
                        () -> this.send(TownActions.CANCEL, index, place), cancel);
            }
            ry += cardH + 3;
        }
        // „Baustellen“, dahinter – wenn für den Rat kein Platz mehr ist – ein „!“, rechts die Zahl der Baumeister
        int mark = rx + this.font.width(heading) + 3;
        boolean marked = this.drawAdvice(g, rx, ry + (v.projects().isEmpty() ? 4 : 1), storageY - 5, mark, y0 + 4, mouseX, mouseY);
        Component builders = Component.translatable("gui.kingdomsatwar.town.builders", this.count(Profession.BUILDER));
        int room = rx + 140 - mark - (marked ? 12 : 3);
        this.fitted(g, builders, rx + 140 - Math.min(room, this.font.width(builders)), y0 + 4, room, MUTED);
        this.drawStorage(g, rx, storageY, mouseX, mouseY);
    }

    /** Bürger ohne Bett. */
    private int homeless() {
        return (int) this.view.residents().stream().filter(r -> !r.bed()).count();
    }

    /** Betten in den Häusern (ohne die Plätze am Lagerfeuer beim Banner). */
    private int houseBeds() {
        return Math.max(0, this.view.capacity() - Town.CAMP_BEDS);
    }

    /** Seit 1.0 Beta 17: wie viele Betten es gibt, wer am Banner lagern kann – und wer ohne Bett auskommen muss. */
    private List<FormattedCharSequence> bedTip() {
        int homeless = this.homeless();
        List<FormattedCharSequence> tip = new ArrayList<>(this.font.split(Component.translatable("gui.kingdomsatwar.town.beds.hint", this.houseBeds(),
                Town.CAMP_BEDS), 220));
        if (homeless > 0) {
            boolean camp = this.view.tierValue() == TownTier.CAMP;
            tip.addAll(this.font.split(Component.translatable(camp ? "gui.kingdomsatwar.town.beds.camp" : "gui.kingdomsatwar.town.beds.homeless", homeless)
                    .withStyle(camp ? ChatFormatting.GRAY : ChatFormatting.GOLD), 220));
        }
        return tip;
    }

    /** Der Name eines Gebäudes im Fenster: der des eigenen Plans, der Burgbaustein (als Übersetzungsschlüssel) oder die Gebäudeart. */
    private static Component buildingName(BuildingType type, String name) {
        return type.custom() && !name.isEmpty() ? Component.literal(name)
                : type.castle() && !name.isEmpty() ? Component.translatable(name) : Component.translatable(type.translationKey());
    }

    /** Seit 1.0 Beta 17: wie weit die Siedlung reicht und was die nächste Stufe bringt (neue Bauten, mehr Land, ein zweiter Baumeister). */
    private void tierTooltip(GuiGraphicsExtractor g, TownTier tier, int mouseX, int mouseY) {
        List<FormattedCharSequence> tip = new ArrayList<>();
        tip.add(Component.translatable(tier.translationKey()).withStyle(ChatFormatting.GOLD).getVisualOrderText());
        tip.add(Component.translatable("gui.kingdomsatwar.town.radius", this.view.radius()).withStyle(ChatFormatting.GRAY).getVisualOrderText());
        if (tier != TownTier.CITY) {
            TownTier next = tier.next();
            tip.addAll(this.font.split(Component.translatable("gui.kingdomsatwar.town.tier.next", next.residents(),
                    Component.translatable(next.translationKey())).withStyle(ChatFormatting.YELLOW), 220));
            tip.add(Component.literal("• ").append(Component.translatable("gui.kingdomsatwar.town.tier.next.radius", next.radius()))
                    .withStyle(ChatFormatting.GRAY).getVisualOrderText());
            if (next == TownTier.VILLAGE) {
                tip.add(Component.literal("• ").append(Component.translatable("gui.kingdomsatwar.town.tier.next.builder"))
                        .withStyle(ChatFormatting.GRAY).getVisualOrderText());
            }
            MutableComponent names = Component.empty();
            int n = 0;
            for (BuildingType type : BuildingType.values()) {
                if (type.tier() == next && !type.custom()) {
                    names.append(n++ > 0 ? ", " : "").append(Component.translatable(type.translationKey()));
                }
            }
            if (n > 0) {
                tip.addAll(this.font.split(Component.literal("• ").append(Component.translatable("gui.kingdomsatwar.town.tier.next.builds", names))
                        .withStyle(ChatFormatting.GRAY), 220));
            }
            tip.addAll(this.font.split(Component.translatable("gui.kingdomsatwar.town.tier.next.how").withStyle(ChatFormatting.DARK_GRAY), 220));
        }
        g.setTooltipForNextFrame(this.font, tip, mouseX, mouseY);
    }

    /** Seit 1.0 Beta 17: ob Fremde zuziehen (und wenn nicht, woran es liegt); ein Klick erlaubt oder verbietet es. */
    private void drawSettlers(GuiGraphicsExtractor g, int x, int y, int mouseX, int mouseY) {
        TownView v = this.view;
        var states = io.github.sirschrolli.kingdomsatwar.economy.town.TownLife.Welcome.values();
        var state = states[Mth.clamp(v.care().settlers(), 0, states.length - 1)];
        boolean open = state == io.github.sirschrolli.kingdomsatwar.economy.town.TownLife.Welcome.OPEN;
        boolean closed = state == io.github.sirschrolli.kingdomsatwar.economy.town.TownLife.Welcome.CLOSED;
        boolean hover = this.inside(mouseX, mouseY, x, y - 3, 140, 12);
        this.itemScaled(g, new ItemStack(Items.LEATHER_BOOTS), x, y - 3, 0.75f);
        this.fitted(g, open ? Component.translatable(state.key(), v.care().chance()) : Component.translatable(state.key()), x + 15, y, 125,
                hover && v.isOwner() ? 0xFF6A4A1E : open ? GOOD : closed ? MUTED : TEXT);
        if (v.isOwner()) {
            this.hotspots.add(new Hotspot(x, y - 3, 140, 12, true, () -> this.send(TownActions.SETTLERS, 0, "")));
        }
        if (hover) {
            List<FormattedCharSequence> tip = new ArrayList<>();
            tip.add(Component.translatable("gui.kingdomsatwar.town.settlers.title").withStyle(ChatFormatting.GOLD).getVisualOrderText());
            tip.addAll(this.font.split(Component.translatable("gui.kingdomsatwar.town.settlers.hint").withStyle(ChatFormatting.GRAY), 220));
            if (v.isOwner()) {
                tip.add(Component.translatable(closed ? "gui.kingdomsatwar.town.settlers.allow" : "gui.kingdomsatwar.town.settlers.stop")
                        .withStyle(ChatFormatting.GREEN).getVisualOrderText());
            }
            g.setTooltipForNextFrame(this.font, tip, mouseX, mouseY);
        }
    }

    /**
     * Seit 1.0 Beta 17: was der Siedlung am meisten fehlt und was hilft (vom Server, das Wichtigste zuerst) – so viel, wie zwischen
     * Baustellen und Lager hineinpasst; der Rest steht beim Darüberfahren. Ist gar kein Platz, weist ein „!“ neben „Baustellen“ (an der Stelle
     * {@code markX}, {@code markY}) darauf hin – dann {@code true}.
     */
    private boolean drawAdvice(GuiGraphicsExtractor g, int x, int y, int bottom, int markX, int markY, int mouseX, int mouseY) {
        List<Component> advice = this.view.care().advice();
        if (advice.isEmpty()) {
            return false;
        }
        Component heading = Component.translatable("gui.kingdomsatwar.town.advice").withStyle(ChatFormatting.BOLD);
        List<List<FormattedCharSequence>> lines = new ArrayList<>();
        for (Component a : advice) {
            lines.add(this.font.split(a, 131));
        }
        int cy = y;
        int shown = 0;
        if (y + 14 + 10 * lines.getFirst().size() <= bottom) {
            g.fill(x - 2, y, x + 142, y + 1, 0x40765A34);
            g.text(this.font, heading, x, y + 4, TEXT, false);
            cy = y + 15;
            for (List<FormattedCharSequence> block : lines) {
                if (cy + 10 * block.size() - 1 > bottom) {
                    break;
                }
                g.text(this.font, "•", x, cy, 0xFF8A6A10, false);
                for (FormattedCharSequence line : block) {
                    g.text(this.font, line, x + 7, cy, TEXT, false);
                    cy += 10;
                }
                cy += 1;
                shown++;
            }
            if (shown > 0 && shown < lines.size()) {
                // so viele Hinweise passen nicht mehr hinein
                String more = "+" + (lines.size() - shown);
                g.text(this.font, more, x + 140 - this.font.width(more), y + 4, 0xFF8A6A10, false);
            }
        }
        boolean hover;
        if (shown == 0) {
            // kein Platz: das „!“ neben „Baustellen“
            g.fill(markX, markY - 1, markX + 7, markY + 9, 0xFFB0453A);
            g.text(this.font, "!", markX + 3, markY, 0xFFF3E6C4, false);
            hover = this.inside(mouseX, mouseY, markX - 1, markY - 2, 9, 12);
        } else {
            hover = this.inside(mouseX, mouseY, x, y, 140, cy - y);
        }
        if (hover) {
            List<FormattedCharSequence> tip = new ArrayList<>();
            tip.add(heading.copy().withStyle(ChatFormatting.GOLD).getVisualOrderText());
            for (Component a : advice) {
                tip.addAll(this.font.split(Component.literal("• ").append(a.copy().withStyle(ChatFormatting.WHITE)), 220));
            }
            g.setTooltipForNextFrame(this.font, tip, mouseX, mouseY);
        }
        return shown == 0;
    }

    /**
     * Die dritte Zeile einer Baustelle (seit 1.0 Beta 13): „Fehlt:“ und dahinter jedes Fehlende mit Bild und Menge – Baustoffe
     * und kostbare Blöcke; was nicht mehr hineinpasst, steht im Hinweis beim Darüberfahren. Rot, wenn der Baumeister wartet.
     */
    private void drawLack(GuiGraphicsExtractor g, TownView.ProjectView p, int x, int y, int mouseX, int mouseY) {
        TownView.Lack lack = p.lack();
        int color = p.stalled() ? BAD : 0xFF8A6A10;
        Component label = Component.translatable("gui.kingdomsatwar.town.lack");
        g.text(this.font, label, x + 4, y, color, false);
        int ix = x + 4 + this.font.width(label) + 4;
        List<ItemStack> icons = new ArrayList<>();
        List<Integer> counts = new ArrayList<>();
        List<Component> lines = new ArrayList<>();
        for (Material m : Material.values()) {
            if (lack.units(m) > 0) {
                icons.add(m.icon());
                counts.add(lack.units(m));
                lines.add(Component.translatable("message.kingdomsatwar.town.lack.units", lack.units(m), Component.translatable(m.translationKey())));
            }
        }
        for (TownView.PreciousLack pl : lack.precious()) {
            icons.add(pl.item());
            counts.add(pl.count());
            lines.add(Component.translatable("message.kingdomsatwar.town.lack.precious", pl.count(), pl.item().getHoverName()));
        }
        for (int k = 0; k < icons.size(); k++) {
            String n = String.valueOf(counts.get(k));
            int w = 11 + this.font.width(n);
            if (ix + w > x + 137) {
                g.text(this.font, "…", ix, y, color, false);
                break;
            }
            this.itemScaled(g, icons.get(k), ix, y - 2, 0.625f);
            g.text(this.font, n, ix + 11, y, color, false);
            ix += w + 5;
        }
        if (mouseX >= x && mouseX < x + 140 && mouseY >= y - 2 && mouseY < y + 10) {
            List<FormattedCharSequence> tip = new ArrayList<>();
            tip.add(Component.translatable("gui.kingdomsatwar.town.lack.title").withStyle(ChatFormatting.GOLD).getVisualOrderText());
            for (Component line : lines) {
                tip.add(Component.literal("• ").append(line).withStyle(ChatFormatting.WHITE).getVisualOrderText());
            }
            if (p.stalled()) {
                tip.add(Component.translatable("gui.kingdomsatwar.town.lack.waiting").withStyle(ChatFormatting.RED).getVisualOrderText());
            }
            tip.addAll(this.font.split(Component.translatable(this.view.storage() ? "gui.kingdomsatwar.town.lack.hint"
                    : "gui.kingdomsatwar.town.storage.none").withStyle(ChatFormatting.GRAY), 220));
            g.setTooltipForNextFrame(this.font, tip, mouseX, mouseY);
        }
    }

    /** Unten in der rechten Spalte: was im Lager liegt (oder der Hinweis, wie man eins anlegt). */
    private void drawStorage(GuiGraphicsExtractor g, int x, int y, int mouseX, int mouseY) {
        TownView v = this.view;
        g.fill(x - 2, y - 3, x + 142, y - 2, 0x40765A34);
        if (!v.storage()) {
            this.wrapped(g, Component.translatable("gui.kingdomsatwar.town.storage.none"), x, y, 140, BAD);
            return;
        }
        Component label = Component.translatable("gui.kingdomsatwar.town.storage");
        g.text(this.font, label, x, y + 3, MUTED, false);
        int ix = x + this.font.width(label) + 5;
        for (Material m : Material.values()) {
            this.itemScaled(g, m.icon(), ix, y, 0.75f);
            String n = String.valueOf(v.stock(m));
            g.text(this.font, n, ix + 13, y + 3, TEXT, false);
            ix += 13 + this.font.width(n) + 6;
        }
        if (mouseX >= x && mouseX < x + 140 && mouseY >= y - 2 && mouseY < y + 12) {
            List<FormattedCharSequence> tip = new ArrayList<>();
            tip.add(Component.translatable("gui.kingdomsatwar.town.storage.title").withStyle(ChatFormatting.GOLD).getVisualOrderText());
            for (Material m : Material.values()) {
                tip.add(Component.translatable("gui.kingdomsatwar.town.storage.line", v.stock(m), Component.translatable(m.translationKey()))
                        .withStyle(ChatFormatting.GRAY).getVisualOrderText());
            }
            tip.addAll(this.font.split(Component.translatable("gui.kingdomsatwar.town.storage.hint").withStyle(ChatFormatting.DARK_GRAY), 200));
            g.setTooltipForNextFrame(this.font, tip, mouseX, mouseY);
        }
    }

    private int count(Profession profession) {
        int n = 0;
        for (TownView.ResidentView r : this.view.residents()) {
            if (r.profession() == profession.ordinal()) {
                n++;
            }
        }
        return n;
    }

    // ---------------------------------------------------------------- Anheuern

    private void drawHire(GuiGraphicsExtractor g, int x0, int y0, int mouseX, int mouseY) {
        TownView v = this.view;
        var player = this.minecraft.player;
        int purse = player == null ? 0 : Coins.total(player);
        boolean creative = player != null && player.hasInfiniteMaterials();
        Component purseText = Component.translatable("gui.kingdomsatwar.town.purse");
        g.text(this.font, purseText, x0 + 5, y0 + 3, MUTED, false);
        this.price(g, x0 + 9 + this.font.width(purseText), y0 + 2, purse, TEXT);
        // wie viele noch unterkommen: im Lager der ersten Tage am Feuer, danach (seit 1.0 Beta 17) nur in richtigen Betten – sind die voll,
        // können zwar noch zwei am Banner lagern, aber das drückt auf die Stimmung (steht beim Darüberfahren)
        boolean camp = v.tierValue() == TownTier.CAMP;
        int places = Math.max(0, v.capacity() - v.residents().size());
        int free = camp ? places : Math.max(0, this.houseBeds() - (v.residents().size() - this.homeless()));
        Component beds = Component.translatable(camp ? "gui.kingdomsatwar.town.free_places" : "gui.kingdomsatwar.town.free_beds", free);
        int bedsX = x0 + CONTENT_W - 5 - this.font.width(beds);
        g.text(this.font, beds, bedsX, y0 + 3, free > 0 ? MUTED : 0xFF8A6A10, false);
        if (this.inside(mouseX, mouseY, bedsX - 2, y0 + 1, this.font.width(beds) + 4, 12)) {
            List<FormattedCharSequence> tip = new ArrayList<>(this.bedTip());
            if (free <= 0) {
                tip.addAll(this.font.split((places > 0 ? Component.translatable("gui.kingdomsatwar.town.free_beds.only_camp", places)
                        : Component.translatable("gui.kingdomsatwar.town.hire.no_bed")).withStyle(ChatFormatting.YELLOW), 220));
            }
            g.setTooltipForNextFrame(this.font, tip, mouseX, mouseY);
        }
        // seit 1.0 Beta 17: Wer noch jemanden anheuert, muss ihn auch satt bekommen
        if (!v.residents().isEmpty() && v.foodDays() < 2) {
            int foodX = x0 + 9 + this.font.width(purseText) + this.priceWidth(purse) + 8;
            this.centeredFit(g, Component.translatable(v.foodDays() == 1 ? "gui.kingdomsatwar.town.food.day" : "gui.kingdomsatwar.town.food.days",
                    v.foodDays()), (foodX + bedsX - 8) / 2, y0 + 3, bedsX - 8 - foodX, v.foodDays() < 1 ? BAD : 0xFF8A6A10);
        }
        int cw = 148;
        // seit 3.2.14 neun Berufe: fünf Reihen passen nur, wenn die Karten etwas flacher werden
        boolean compact = (Profession.values().length + 1) / 2 > 4;
        int ch = compact ? 25 : 31;
        int gap = compact ? 1 : 2;
        int textY = compact ? 3 : 4;
        int priceY = compact ? 14 : 16;
        int buttonY = (ch - 16) / 2;
        for (Profession p : Profession.values()) {
            int col = p.ordinal() % 2;
            int row = p.ordinal() / 2;
            int x = x0 + 2 + col * (cw + 2);
            int y = y0 + 15 + row * (ch + gap);
            TownView.HireView h = v.hires().get(p.ordinal());
            boolean hover = mouseX >= x && mouseX < x + cw && mouseY >= y && mouseY < y + ch;
            this.card(g, x, y, cw, ch, hover);
            this.face(g, x + 4, y + 4, 16, p, 0);
            this.itemScaled(g, new ItemStack(p.tool()), x + 13, y + 15, 0.5f);
            this.fitted(g, Component.translatable(p.translationKey()).withStyle(ChatFormatting.BOLD), x + 25, y + textY, cw - 25 - 51, TEXT);
            if (h.price() <= 0) {
                g.text(this.font, Component.translatable("gui.kingdomsatwar.town.free"), x + 25, y + priceY + 1, GOOD, false);
            } else {
                this.price(g, x + 25, y + priceY, h.price(), creative || purse >= h.price() ? TEXT : BAD);
            }
            String count = "×" + h.count();
            g.text(this.font, count, x + cw - 52 - this.font.width(count), y + priceY + 1, MUTED, false);
            boolean affordable = creative || purse >= h.price();
            boolean ok = h.blocked() == 0 && affordable;
            List<Component> why = new ArrayList<>();
            if (h.blocked() == 1) {
                BuildingType work = p.workplace();
                why.add(work == null ? Component.translatable("gui.kingdomsatwar.town.hire.builder_limit")
                        : Component.translatable("gui.kingdomsatwar.town.hire.needs", Component.translatable(work.translationKey())));
            } else if (h.blocked() == 2) {
                why.add(Component.translatable("gui.kingdomsatwar.town.hire.no_bed"));
            } else if (!affordable) {
                why.add(Component.translatable("gui.kingdomsatwar.town.hire.not_enough"));
            }
            this.woodButton(g, x + cw - 48, y + buttonY, 44, 16, Component.translatable("gui.kingdomsatwar.town.hire"), ok, mouseX, mouseY,
                    () -> this.send(TownActions.HIRE, p.ordinal(), ""), why.isEmpty() ? null : why);
            if (hover && !(mouseX >= x + cw - 48 && mouseX < x + cw - 4 && mouseY >= y + buttonY && mouseY < y + buttonY + 16)) {
                List<FormattedCharSequence> tip = new ArrayList<>();
                tip.add(Component.translatable(p.translationKey()).withStyle(ChatFormatting.GOLD).getVisualOrderText());
                tip.addAll(this.font.split(Component.translatable(p.translationKey() + ".description").withStyle(ChatFormatting.GRAY), 200));
                if (p != Profession.GLASSBLOWER) {
                    // seit 1.0 Beta 17: was die ganze Siedlung von ihm hat
                    tip.addAll(this.font.split(Component.translatable(p.translationKey() + ".benefit").withStyle(ChatFormatting.GREEN), 200));
                }
                if (p.workplace() != null) {
                    tip.add(Component.translatable("gui.kingdomsatwar.town.hire.workplace", Component.translatable(p.workplace().translationKey()))
                            .withStyle(ChatFormatting.DARK_GRAY).getVisualOrderText());
                }
                if (p.trader()) {
                    tip.add(Component.translatable("gui.kingdomsatwar.town.hire.trader").withStyle(ChatFormatting.DARK_AQUA).getVisualOrderText());
                }
                g.setTooltipForNextFrame(this.font, tip, mouseX, mouseY);
            }
        }
    }

    // ---------------------------------------------------------------- Bewohner

    private void drawResidents(GuiGraphicsExtractor g, int x0, int y0, int mouseX, int mouseY) {
        List<TownView.ResidentView> list = this.view.residents();
        int x = x0 + 4;
        int y = y0 + 3;
        g.text(this.font, Component.translatable("gui.kingdomsatwar.town.residents.name"), x + 18, y, MUTED, false);
        g.text(this.font, Component.translatable("gui.kingdomsatwar.town.residents.profession"), x + 100, y, MUTED, false);
        g.text(this.font, Component.translatable("gui.kingdomsatwar.town.residents.state"), x + 172, y, MUTED, false);
        // seit 1.0 Beta 17: ob der Schmied für heute gutes Werkzeug gemacht hat
        boolean tooled = this.view.care().tooled();
        this.itemScaled(g, new ItemStack(Items.ANVIL), x + 271, y - 1, 0.625f);
        g.text(this.font, tooled ? "✔" : "✘", x + 281, y, tooled ? GOOD : MUTED, false);
        if (this.inside(mouseX, mouseY, x + 269, y - 2, 20, 12)) {
            g.setTooltipForNextFrame(this.font, this.font.split(Component.translatable(tooled ? "gui.kingdomsatwar.town.tools"
                    : "gui.kingdomsatwar.town.no_tools").withStyle(tooled ? ChatFormatting.GREEN : ChatFormatting.GRAY), 200), mouseX, mouseY);
        }
        g.fill(x, y + 10, x + CONTENT_W - 10, y + 11, 0x40765A34);
        y += 13;
        if (list.isEmpty()) {
            for (FormattedCharSequence line : this.font.split(Component.translatable("gui.kingdomsatwar.town.residents.empty"), 280)) {
                g.text(this.font, line, x + 4, y + 6, MUTED, false);
                y += 10;
            }
            return;
        }
        int max = Math.max(0, list.size() - VISIBLE_ROWS);
        this.residentScroll = Mth.clamp(this.residentScroll, 0, max);
        for (int i = 0; i < VISIBLE_ROWS && this.residentScroll + i < list.size(); i++) {
            int index = this.residentScroll + i;
            TownView.ResidentView r = list.get(index);
            Profession p = Profession.values()[Mth.clamp(r.profession(), 0, Profession.values().length - 1)];
            int ry = y + i * ROW_H;
            boolean hover = mouseX >= x && mouseX < x + CONTENT_W - 14 && mouseY >= ry && mouseY < ry + ROW_H - 1;
            float glow = UiMotion.hover(x, ry, CONTENT_W - 14, ROW_H - 1, hover);
            if (glow > 0.0f || index % 2 == 0) {
                g.fill(x, ry, x + CONTENT_W - 14, ry + ROW_H - 1, UiMotion.mix(index % 2 == 0 ? 0x14FFF6DC : 0x00FFF6DC, CARD_HOVER, glow));
            }
            this.face(g, x + 2, ry + 2, 12, p, r.variant());
            g.text(this.font, this.ellipsize(r.name(), r.health() < 60 ? 68 : 78), x + 18, ry + 4, TEXT, false);
            this.itemScaled(g, new ItemStack(p.tool()), x + 100, ry + 2, 0.625f);
            this.fitted(g, Component.translatable(p.translationKey()), x + 113, ry + 4, 56, TEXT);
            int stateColor = switch (r.state()) {
                case 1 -> GOOD;
                case 2 -> 0xFF3F5A8A;
                case 3, 6, 8 -> MUTED;
                case 4, 5, 9 -> BAD;
                case 7 -> 0xFF8A6A10;
                default -> TEXT;
            };
            this.fitted(g, Component.translatable("gui.kingdomsatwar.town.state." + r.state()), x + 172, ry + 4, 54, stateColor);
            // wer verletzt ist: ein kleines Herz hinter dem Namen
            if (r.health() < 60) {
                g.text(this.font, "❤", x + 21 + this.font.width(this.ellipsize(r.name(), 68)), ry + 4, BAD, false);
            }
            if (this.inside(mouseX, mouseY, x, ry, 226, ROW_H - 1)) {
                g.setTooltipForNextFrame(this.font, this.residentTip(r, p), mouseX, mouseY);
            }
            // Bett und Werkstatt
            int ix = x + 228;
            this.itemScaled(g, new ItemStack(Items.BED.red()), ix, ry + 2, 0.625f);
            g.text(this.font, r.bed() ? "✔" : "✘", ix + 10, ry + 4, r.bed() ? GOOD : BAD, false);
            this.itemScaled(g, new ItemStack(Items.CRAFTING_TABLE), ix + 19, ry + 2, 0.625f);
            g.text(this.font, r.work() ? "✔" : "✘", ix + 29, ry + 4, r.work() ? GOOD : BAD, false);
            if (mouseX >= ix && mouseX < ix + 38 && mouseY >= ry && mouseY < ry + ROW_H - 1) {
                g.setComponentTooltipForNextFrame(this.font, List.of(
                        Component.translatable(r.bed() ? "gui.kingdomsatwar.town.residents.bed" : "gui.kingdomsatwar.town.residents.no_bed"),
                        Component.translatable(r.work() ? "gui.kingdomsatwar.town.residents.work" : "gui.kingdomsatwar.town.residents.no_work",
                                p.workplace() == null ? Component.literal("–") : Component.translatable(p.workplace().translationKey()))),
                        mouseX, mouseY);
            }
            if (this.view.isOwner()) {
                boolean confirm = r.id().equals(this.confirmDismiss);
                this.smallButton(g, x + CONTENT_W - 32, ry + 1, 16, 14, Component.literal(confirm ? "!" : "✘"), true, mouseX, mouseY, () -> {
                    if (r.id().equals(this.confirmDismiss)) {
                        this.send(TownActions.DISMISS, index, r.id().toString());
                        this.confirmDismiss = null;
                    } else {
                        this.confirmDismiss = r.id();
                        this.confirmTicks = 60;
                    }
                }, List.of(Component.translatable(confirm ? "gui.kingdomsatwar.town.dismiss_confirm" : "gui.kingdomsatwar.town.dismiss",
                        Component.literal(r.name()))));
            }
        }
        // Bildlaufleiste
        if (max > 0) {
            int sx = x + CONTENT_W - 12;
            int sh = VISIBLE_ROWS * ROW_H - 2;
            g.fill(sx, y, sx + 3, y + sh, 0x40765A34);
            int knob = Math.max(10, sh * VISIBLE_ROWS / list.size());
            int ky = y + (sh - knob) * this.residentScroll / max;
            g.fill(sx, ky, sx + 3, ky + knob, 0xFF8A6A3E);
        }
    }

    /** Seit 1.0 Beta 17: ein Bürger genauer – warum er gerade nicht arbeitet und was hilft, wie es ihm geht und wo man ihn findet. */
    private List<FormattedCharSequence> residentTip(TownView.ResidentView r, Profession p) {
        List<FormattedCharSequence> tip = new ArrayList<>();
        tip.add(Component.literal(r.name()).withStyle(ChatFormatting.GOLD).append(Component.literal(" – ").withStyle(ChatFormatting.GRAY))
                .append(Component.translatable(p.translationKey()).withStyle(ChatFormatting.GRAY)).getVisualOrderText());
        io.github.sirschrolli.kingdomsatwar.economy.citizen.Idle idle = r.idle();
        if (idle != io.github.sirschrolli.kingdomsatwar.economy.citizen.Idle.NONE) {
            tip.addAll(this.font.split(Component.translatable(idle.key()).withStyle(ChatFormatting.WHITE), 200));
            tip.addAll(this.font.split(Component.translatable(idle.key() + ".help",
                    p.workplace() == null ? Component.literal("–") : Component.translatable(p.workplace().translationKey()))
                    .withStyle(ChatFormatting.GRAY), 200));
        }
        if (r.health() < 100) {
            tip.addAll(this.font.split(Component.translatable("gui.kingdomsatwar.town.residents.health", r.health())
                    .withStyle(r.health() < 60 ? ChatFormatting.RED : ChatFormatting.YELLOW), 200));
        }
        if (r.at().isPresent()) {
            int distance = io.github.sirschrolli.kingdomsatwar.economy.town.TownLife.distance(this.banner, r.at().get());
            tip.add((distance < 3 ? Component.translatable("gui.kingdomsatwar.town.residents.at_banner")
                    : Component.translatable("gui.kingdomsatwar.town.residents.where", distance, Component.translatable("gui.kingdomsatwar.town.direction."
                            + io.github.sirschrolli.kingdomsatwar.economy.town.TownLife.directionId(this.banner, r.at().get()))))
                    .withStyle(ChatFormatting.DARK_GRAY).getVisualOrderText());
        } else {
            tip.addAll(this.font.split(Component.translatable("gui.kingdomsatwar.town.residents.away").withStyle(ChatFormatting.GRAY), 200));
        }
        return tip;
    }

    // ---------------------------------------------------------------- Rat (Mitregenten, seit 1.11.6)

    /**
     * Der Rat: links der Herr und seine Mitregenten (der Herr kann jeden absetzen), rechts – für den Herrn – wer gerade bei
     * ihm am Banner steht und ernannt werden kann; ein Mitregent sieht dort, was er darf, und kann sein Amt niederlegen.
     */
    private void drawCouncil(GuiGraphicsExtractor g, int x0, int y0, int mouseX, int mouseY) {
        TownView v = this.view;
        String me = this.minecraft == null || this.minecraft.player == null ? "" : this.minecraft.player.getName().getString();
        int x = x0 + 4;
        int y = y0 + 3;
        int colW = 146;
        int rx = x0 + 158;
        int rw = CONTENT_W - 162;
        int top = y + 14;
        Component alone = Component.translatable(v.lord() ? "gui.kingdomsatwar.town.council.alone" : "gui.kingdomsatwar.town.council.none")
                .withStyle(ChatFormatting.ITALIC);
        Component nobody = Component.translatable(v.council().size() >= Town.MAX_CO_RULERS ? "gui.kingdomsatwar.town.council.full_hint"
                : "gui.kingdomsatwar.town.council.nobody").withStyle(ChatFormatting.ITALIC);
        // Platz: sitzen viele im Rat oder stehen viele am Banner, rücken die Zeilen zusammen und der Hinweis unten entfällt
        int rows = Math.max(1 + v.council().size(), v.lord() ? v.candidates().size() : 0);
        int rowH = Math.min(ROW_H, (y0 + CONTENT_H - 2 - top) / Math.max(1, rows));
        int leftBottom = top + (1 + v.council().size()) * rowH + (v.council().isEmpty() ? 3 + 10 * this.font.split(alone, colW - 4).size() : 0);
        int rightBottom = top + (v.candidates().isEmpty() ? 3 + 10 * this.font.split(nobody, rw - 4).size() : v.candidates().size() * rowH);
        List<FormattedCharSequence> rules = v.lord()
                ? this.font.split(Component.translatable("gui.kingdomsatwar.town.council.rules").withStyle(ChatFormatting.ITALIC), CONTENT_W - 14)
                : List.of();
        int footer = y0 + CONTENT_H - 3 - 10 * rules.size();
        boolean showRules = !rules.isEmpty() && Math.max(leftBottom, rightBottom) + 6 <= footer - 4;

        g.text(this.font, Component.translatable("gui.kingdomsatwar.town.council.rulers"), x, y, MUTED, false);
        g.fill(x, y + 10, x + colW, y + 11, 0x40765A34);
        int ry = top;
        // der Herr
        this.councilRow(g, x, ry, colW, rowH, v.owner(), Component.translatable("gui.kingdomsatwar.town.council.lord"), 0xFF8A5A10, mouseX, mouseY);
        ry += rowH;
        for (String name : v.council()) {
            this.councilRow(g, x, ry, colW, rowH, name, Component.translatable("gui.kingdomsatwar.town.council.co_ruler"), MUTED, mouseX, mouseY);
            if (v.lord()) {
                boolean confirm = name.equals(this.confirmCouncil);
                this.smallButton(g, x + colW - 17, ry + (rowH - 14) / 2, 16, 14, Component.literal(confirm ? "!" : "✘"), true, mouseX, mouseY, () -> {
                    if (name.equals(this.confirmCouncil)) {
                        this.send(TownActions.DEPOSE, 0, name);
                        this.confirmCouncil = null;
                    } else {
                        this.confirmCouncil = name;
                        this.confirmTicks = 60;
                    }
                }, List.of(Component.translatable(confirm ? "gui.kingdomsatwar.town.council.depose_confirm" : "gui.kingdomsatwar.town.council.depose",
                        Component.literal(name))));
            }
            ry += rowH;
        }
        if (v.council().isEmpty()) {
            this.wrapped(g, alone, x + 2, ry + 3, colW - 4, MUTED);
        }

        // rechte Spalte
        g.fill(rx - 7, y0 + 2, rx - 6, showRules ? footer - 7 : y0 + CONTENT_H - 4, 0x40765A34);
        if (v.lord()) {
            g.text(this.font, Component.translatable("gui.kingdomsatwar.town.council.nearby"), rx, y, MUTED, false);
            g.fill(rx, y + 10, rx + rw, y + 11, 0x40765A34);
            int cy = top;
            if (v.candidates().isEmpty()) {
                this.wrapped(g, nobody, rx + 2, cy + 3, rw - 4, MUTED);
            } else {
                for (String name : v.candidates()) {
                    if (cy + rowH > y0 + CONTENT_H - 2) {
                        break;
                    }
                    this.playerFace(g, name, rx + 2, cy + (rowH - 12) / 2, 12);
                    g.text(this.font, this.ellipsize(name, rw - 78), rx + 18, cy + (rowH - 8) / 2, TEXT, false);
                    this.woodButton(g, rx + rw - 58, cy + (rowH - 14) / 2, 58, 14, Component.translatable("gui.kingdomsatwar.town.council.appoint"), true,
                            mouseX, mouseY, () -> this.send(TownActions.APPOINT, 0, name),
                            List.of(Component.translatable("gui.kingdomsatwar.town.council.appoint_hint", Component.literal(name))));
                    cy += rowH;
                }
            }
        } else {
            g.text(this.font, Component.translatable("gui.kingdomsatwar.town.council.you"), rx, y, MUTED, false);
            g.fill(rx, y + 10, rx + rw, y + 11, 0x40765A34);
            int ty = this.wrapped(g, Component.translatable("gui.kingdomsatwar.town.council.your_rights", Component.literal(v.owner())), rx + 2, top + 1,
                    rw - 4, TEXT);
            boolean confirm = me.equals(this.confirmCouncil);
            this.woodButton(g, rx + rw - 96, Math.min(ty + 6, y0 + CONTENT_H - 18), 96, 14,
                    Component.translatable(confirm ? "gui.kingdomsatwar.town.council.resign_confirm" : "gui.kingdomsatwar.town.council.resign"), true,
                    mouseX, mouseY, () -> {
                        if (me.equals(this.confirmCouncil)) {
                            this.send(TownActions.DEPOSE, 0, me);
                            this.confirmCouncil = null;
                        } else {
                            this.confirmCouncil = me;
                            this.confirmTicks = 60;
                        }
                    }, List.of(Component.translatable("gui.kingdomsatwar.town.council.resign_hint")));
        }
        // unten über die ganze Breite: was Mitregenten dürfen
        if (showRules) {
            g.fill(x, footer - 5, x0 + CONTENT_W - 4, footer - 4, 0x40765A34);
            int fy = footer;
            for (FormattedCharSequence line : rules) {
                g.text(this.font, line, x + 2, fy, MUTED, false);
                fy += 10;
            }
        }
    }

    /** Eine Zeile im Rat: Gesicht, Name und Amt. */
    private void councilRow(GuiGraphicsExtractor g, int x, int y, int w, int h, String name, Component office, int officeColor, int mouseX,
            int mouseY) {
        boolean hover = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h - 1;
        g.fill(x, y, x + w, y + h - 1, UiMotion.mix(0x14FFF6DC, CARD_HOVER, UiMotion.hover(x, y, w, h - 1, hover)));
        this.playerFace(g, name, x + 2, y + (h - 13) / 2, 12);
        int officeW = this.font.width(office);
        int ty = y + (h - 9) / 2;
        g.text(this.font, this.ellipsize(name, w - 40 - officeW), x + 18, ty, TEXT, false);
        g.text(this.font, office, x + w - 20 - officeW, ty, officeColor, false);
    }

    /** Das Gesicht eines Spielers (sein Skin, wenn er gerade mitspielt – sonst das Standardgesicht). */
    private void playerFace(GuiGraphicsExtractor g, String name, int x, int y, int size) {
        net.minecraft.client.multiplayer.PlayerInfo info = this.minecraft == null || this.minecraft.getConnection() == null ? null
                : this.minecraft.getConnection().getPlayerInfoIgnoreCase(name);
        net.minecraft.world.entity.player.PlayerSkin skin = info != null ? info.getSkin()
                : net.minecraft.client.resources.DefaultPlayerSkin.getDefaultSkin();
        g.fill(x - 1, y - 1, x + size + 1, y + size + 1, 0xFF5C4527);
        net.minecraft.client.gui.components.PlayerFaceExtractor.extractRenderState(g, skin, x, y, size);
    }

    // ---------------------------------------------------------------- Herrschaft (seit 3.0.4)

    /**
     * Herrschaft: vier Felder – links oben Steuern und Stimmung, rechts oben Stadtkasse, Lehensdörfer und Heerbann, links unten der
     * königliche Erlass, rechts unten die Spione.
     */
    private void drawReign(GuiGraphicsExtractor g, int x0, int y0, int mouseX, int mouseY) {
        TownView.ReignView r = this.view.reign().orElse(null);
        if (r == null) {
            return;
        }
        int cw = 148;
        int ch = 71;
        int rx = x0 + CONTENT_W - cw;
        int ty = y0 + 1;
        int by = y0 + CONTENT_H - ch - 1;
        this.drawTaxes(g, r, x0, ty, cw, ch, mouseX, mouseY);
        this.drawTreasury(g, r, rx, ty, cw, ch, mouseX, mouseY);
        this.drawDecree(g, r, x0, by, cw, ch, mouseX, mouseY);
        this.drawSpies(g, r, rx, by, cw, ch, mouseX, mouseY);
    }

    private static int moodColor(int mood) {
        return mood >= 60 ? 0xFF5E8C3A : mood >= 40 ? 0xFFB0902A : mood >= io.github.sirschrolli.kingdomsatwar.war.Reign.UNREST ? 0xFFC8702A
                : 0xFFA83224;
    }

    private static String moodWord(int mood) {
        return mood >= 80 ? "jubilant" : mood >= 60 ? "content" : mood >= 40 ? "calm"
                : mood >= io.github.sirschrolli.kingdomsatwar.war.Reign.UNREST ? "grumbling" : "angry";
    }

    /** „+3 am Tag“ (grün), „−4 am Tag“ (rot) oder „gleichbleibend“. */
    private static MutableComponent trendText(int trend) {
        if (trend > 0) {
            return Component.translatable("gui.kingdomsatwar.town.reign.trend.up", trend).withColor(GOOD & 0xFFFFFF);
        }
        if (trend < 0) {
            return Component.translatable("gui.kingdomsatwar.town.reign.trend.down", -trend).withColor(BAD & 0xFFFFFF);
        }
        return Component.translatable("gui.kingdomsatwar.town.reign.trend.steady").withColor(MUTED & 0xFFFFFF);
    }

    /** Hungert mindestens ein Drittel der Bürger, die gerade da sind? (dann sinkt die Stimmung zusätzlich) */
    private boolean starving(TownView.ReignView r) {
        long present = this.view.residents().stream().filter(res -> res.state() != 3).count();
        return present > 0 && r.hungry() * 3L >= present;
    }

    /** Überschrift eines Felds (fett), rechts davon Platz für eine Angabe. */
    private void reignTitle(GuiGraphicsExtractor g, String key, int x, int y) {
        g.text(this.font, Component.translatable(key).withStyle(ChatFormatting.BOLD), x, y, TEXT, false);
    }

    /** Ein Betrag als Münzen, rechtsbündig bei {@code right}, und gibt zurück, wo er beginnt. */
    private int priceRight(GuiGraphicsExtractor g, int right, int y, int amount, int color) {
        int w = this.priceWidth(amount);
        this.price(g, right - w, y, amount, color);
        return right - w;
    }

    private boolean inside(int mouseX, int mouseY, int x, int y, int w, int h) {
        return mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
    }

    private void drawTaxes(GuiGraphicsExtractor g, TownView.ReignView r, int x, int y, int w, int h, int mouseX, int mouseY) {
        this.card(g, x, y, w, h, false);
        int ix = x + 5;
        int iy = y + 5;
        int iw = w - 10;
        var taxes = io.github.sirschrolli.kingdomsatwar.war.ReignState.Tax.values();
        var current = taxes[Mth.clamp(r.tax(), 0, taxes.length - 1)];
        this.reignTitle(g, "gui.kingdomsatwar.town.reign.taxes", ix, iy);
        // rechts: was die Steuern am Tag bringen
        Component perDay = Component.translatable("gui.kingdomsatwar.town.reign.per_day");
        g.text(this.font, perDay, ix + iw - this.font.width(perDay), iy, MUTED, false);
        this.priceRight(g, ix + iw - this.font.width(perDay) - 3, iy - 2, r.taxes(), TEXT);
        // die fünf Stufen: wie viel Bronze jeder Bürger am Tag zahlt
        int bw = (iw - 4 * 2) / taxes.length;
        int by = iy + 12;
        for (int i = 0; i < taxes.length; i++) {
            var tax = taxes[i];
            int bx = ix + i * (bw + 2);
            Component label = Component.literal(tax.perHead() == 0 ? "–" : String.valueOf(tax.perHead()));
            final int level = i;
            if (tax == current) {
                this.choice(g, bx, by, bw, 14, label, true, mouseX, mouseY, () -> { });
            } else {
                this.woodButton(g, bx, by, bw, 14, label, true, mouseX, mouseY, () -> this.send(TownActions.TAX, level, ""), null);
            }
            if (this.inside(mouseX, mouseY, bx, by, bw, 14)) {
                List<FormattedCharSequence> tip = new ArrayList<>();
                tip.add(Component.translatable("reign.kingdomsatwar.tax." + tax.id()).withStyle(ChatFormatting.GOLD).getVisualOrderText());
                tip.add((tax.perHead() == 0 ? Component.translatable("gui.kingdomsatwar.town.reign.tax.free")
                        : Component.translatable("gui.kingdomsatwar.town.reign.tax.pays", Coins.format(tax.perHead())))
                        .withStyle(ChatFormatting.GRAY).getVisualOrderText());
                tip.add((tax.mood() == 0 ? Component.translatable("gui.kingdomsatwar.town.reign.tax.mood_steady").withStyle(ChatFormatting.GRAY)
                        : Component.translatable("gui.kingdomsatwar.town.reign.tax.mood", (tax.mood() > 0 ? "+" : "−") + Math.abs(tax.mood()))
                                .withStyle(tax.mood() > 0 ? ChatFormatting.GREEN : ChatFormatting.RED)).getVisualOrderText());
                if (tax.perHead() == 0 && r.rebels() > 0) {
                    tip.addAll(this.font.split(Component.translatable("gui.kingdomsatwar.town.reign.tax.appease").withStyle(ChatFormatting.YELLOW), 200));
                }
                g.setTooltipForNextFrame(this.font, tip, mouseX, mouseY);
            }
        }
        // was die gewählte Stufe heißt
        Component name = Component.translatable("reign.kingdomsatwar.tax." + current.id()).withStyle(ChatFormatting.BOLD);
        Component line = current.perHead() == 0 ? Component.translatable("gui.kingdomsatwar.town.reign.tax_free", name)
                : Component.translatable("gui.kingdomsatwar.town.reign.tax_line", name, Coins.format(current.perHead()));
        this.fitted(g, line, ix, by + 18, iw, MUTED);
        // Stimmung: Balken (mit Marke an der Schwelle zur Unruhe), darunter Wort und Tendenz – oder der Aufstand
        int my = by + 31;
        Component moodLabel = Component.translatable("gui.kingdomsatwar.town.reign.mood");
        g.text(this.font, moodLabel, ix, my, MUTED, false);
        int barX = ix + this.font.width(moodLabel) + 5;
        int barW = ix + iw - barX;
        this.bar(g, barX, my, barW, 8, r.mood() / 100.0f, moodColor(r.mood()));
        int mark = barX + 1 + Math.round((barW - 2) * io.github.sirschrolli.kingdomsatwar.war.Reign.UNREST / 100.0f);
        g.fill(mark, my - 1, mark + 1, my + 9, 0xC0A83224);
        boolean starving = this.starving(r);
        int trend = r.trend() + (starving ? io.github.sirschrolli.kingdomsatwar.war.Reign.HUNGER_MOOD : 0);
        Component status;
        int color = TEXT;
        if (r.rebels() > 0) {
            boolean blink = (Util.getMillis() / 500L) % 2L == 0L;
            status = Component.translatable("gui.kingdomsatwar.town.reign.rising", r.rebels(), r.risen()).withStyle(ChatFormatting.BOLD);
            color = blink ? BAD : 0xFF7A2A1E;
        } else if (r.chance() > 0) {
            status = Component.translatable("gui.kingdomsatwar.town.reign.unrest", r.chance());
            color = BAD;
        } else {
            status = Component.translatable("gui.kingdomsatwar.town.reign.mood." + moodWord(r.mood())).withStyle(ChatFormatting.BOLD)
                    .append(Component.literal(" · ").withStyle(style -> style.withBold(false))).append(trendText(trend).withStyle(style -> style.withBold(false)));
        }
        this.fitted(g, status, ix, my + 12, iw, color);
        if (this.inside(mouseX, mouseY, ix, my - 1, iw, 22)) {
            g.setTooltipForNextFrame(this.font, this.moodTip(r), mouseX, mouseY);
        }
    }

    /**
     * Woran die Stimmung liegt: Steuern, Erlass und Hunger – und seit 1.0 Beta 17, wie es sich in der Siedlung lebt (Brunnen, Garten,
     * Wirt; Obdachlose, Schäden, Trauer). Jeder Grund mit dem, was er am Tag ausmacht.
     */
    private List<FormattedCharSequence> moodTip(TownView.ReignView r) {
        var taxes = io.github.sirschrolli.kingdomsatwar.war.ReignState.Tax.values();
        var current = taxes[Mth.clamp(r.tax(), 0, taxes.length - 1)];
        var decrees = io.github.sirschrolli.kingdomsatwar.war.ReignState.Decree.values();
        var decree = decrees[Mth.clamp(r.decree(), 0, decrees.length - 1)];
        boolean starving = this.starving(r);
        List<FormattedCharSequence> tip = new ArrayList<>();
        tip.add(Component.translatable("gui.kingdomsatwar.town.reign.mood.hint.value", r.mood()).append(" · ")
                .append(trendText(r.trend() + (starving ? io.github.sirschrolli.kingdomsatwar.war.Reign.HUNGER_MOOD : 0)))
                .withStyle(ChatFormatting.GOLD).getVisualOrderText());
        tip.add(Component.translatable("gui.kingdomsatwar.town.reign.mood.hint.tax", Component.translatable("reign.kingdomsatwar.tax." + current.id()),
                trendText(current.mood())).withStyle(ChatFormatting.GRAY).getVisualOrderText());
        if (decree.mood() != 0) {
            tip.add(Component.translatable("gui.kingdomsatwar.town.reign.mood.hint.decree", Component.translatable("reign.kingdomsatwar.decree." + decree.id()),
                    trendText(decree.mood())).withStyle(ChatFormatting.GRAY).getVisualOrderText());
        }
        if (starving) {
            tip.add(Component.translatable("gui.kingdomsatwar.town.reign.mood.hint.hunger", trendText(io.github.sirschrolli.kingdomsatwar.war.Reign.HUNGER_MOOD))
                    .withStyle(ChatFormatting.GRAY).getVisualOrderText());
        }
        TownView.CareView care = this.view.care();
        for (int i = 0; i < care.comforts().size() && i < care.comfortValues().size(); i++) {
            tip.add(Component.translatable("gui.kingdomsatwar.town.reign.mood.hint.reason",
                    Component.translatable("reign.kingdomsatwar.reason." + care.comforts().get(i)), trendText(care.comfortValues().get(i)))
                    .withStyle(ChatFormatting.GRAY).getVisualOrderText());
        }
        // was die Stimmung mit der Arbeit macht
        int pace = r.mood() >= io.github.sirschrolli.kingdomsatwar.economy.town.TownLife.MERRY ? 10
                : r.mood() < io.github.sirschrolli.kingdomsatwar.war.Reign.UNREST ? -20
                : r.mood() < io.github.sirschrolli.kingdomsatwar.economy.town.TownLife.GLUM ? -10 : 0;
        if (pace != 0) {
            tip.add(Component.translatable(pace > 0 ? "gui.kingdomsatwar.town.mood.faster" : "gui.kingdomsatwar.town.mood.slower", Math.abs(pace))
                    .withStyle(pace > 0 ? ChatFormatting.GREEN : ChatFormatting.RED).getVisualOrderText());
        }
        tip.addAll(this.font.split(Component.translatable("gui.kingdomsatwar.town.reign.mood.hint.rule").withStyle(ChatFormatting.DARK_GRAY), 200));
        return tip;
    }

    /** Ein kleines Gesicht in der Farbe der Stimmung: lacht, schaut gleichmütig oder zieht den Mund nach unten. */
    private void moodFace(GuiGraphicsExtractor g, int x, int y, int mood) {
        int dark = 0xFF3B2611;
        int color = moodColor(mood);
        for (int row = 0; row < 9; row++) {
            int inset = row == 0 || row == 8 ? 2 : row == 1 || row == 7 ? 1 : 0;
            g.fill(x + inset, y + row, x + 9 - inset, y + row + 1, row == 0 ? 0xFF000000 | brighten(color) : color);
        }
        g.fill(x + 2, y + 2, x + 3, y + 4, dark);
        g.fill(x + 6, y + 2, x + 7, y + 4, dark);
        g.fill(x + 3, y + 6, x + 6, y + 7, dark);
        if (mood >= 60 || mood < 40) {
            int ends = mood >= 60 ? 5 : 7;
            g.fill(x + 2, y + ends, x + 3, y + ends + 1, dark);
            g.fill(x + 6, y + ends, x + 7, y + ends + 1, dark);
        }
    }

    private void drawTreasury(GuiGraphicsExtractor g, TownView.ReignView r, int x, int y, int w, int h, int mouseX, int mouseY) {
        this.card(g, x, y, w, h, false);
        int ix = x + 5;
        int iy = y + 5;
        int iw = w - 10;
        this.reignTitle(g, "gui.kingdomsatwar.town.reign.treasury", ix, iy);
        this.priceRight(g, ix + iw, iy - 2, r.treasury(), TEXT);
        // wie voll die Kasse ist
        this.bar(g, ix, iy + 11, iw, 4, r.capacity() <= 0 ? 0.0f : r.treasury() / (float) r.capacity(), 0xFFC89A2E);
        // Einnehmen – daneben, was am Tag hineinfließt
        int cy = iy + 19;
        this.woodButton(g, ix, cy, 62, 14, Component.translatable("gui.kingdomsatwar.town.reign.collect"), r.treasury() > 0, mouseX, mouseY,
                () -> this.send(TownActions.TREASURY, 0, ""), null);
        if (this.inside(mouseX, mouseY, ix, cy, 62, 14)) {
            g.setTooltipForNextFrame(this.font, this.font.split(Component.translatable("gui.kingdomsatwar.town.reign.collect.hint",
                    Coins.format(r.capacity())), 200), mouseX, mouseY);
        }
        if (r.rebels() > 0) {
            this.fitted(g, Component.translatable("gui.kingdomsatwar.town.reign.income.rising"), ix + 67, cy + 3, iw - 67, BAD);
        } else {
            // „+ 3 Silber 5 Bronze /Tag“ – was nicht passt, fällt weg (erst „/Tag“, dann das Plus)
            Component perDay = Component.translatable("gui.kingdomsatwar.town.reign.per_day_short");
            int room = iw - 67;
            int pw = this.priceWidth(r.income());
            int right = ix + iw;
            if (7 + pw + 2 + this.font.width(perDay) <= room) {
                g.text(this.font, perDay, right - this.font.width(perDay), cy + 3, MUTED, false);
                right -= this.font.width(perDay) + 2;
            }
            int start = this.priceRight(g, right, cy + 1, r.income(), GOOD);
            if (start - 7 >= ix + 64) {
                g.text(this.font, "+", start - 7, cy + 3, GOOD, false);
            }
            if (this.inside(mouseX, mouseY, ix + 64, cy, iw - 64, 14)) {
                List<FormattedCharSequence> tip = new ArrayList<>(this.font.split(Component.translatable("gui.kingdomsatwar.town.reign.income.hint",
                        Coins.format(r.taxes()), Coins.format(r.fiefs() * io.github.sirschrolli.kingdomsatwar.war.Reign.FIEF_TRIBUTE)), 200));
                if (this.view.care().market() > 0) {
                    tip.add(Component.translatable("reign.kingdomsatwar.market_fee", Coins.format(this.view.care().market())).getVisualOrderText());
                }
                g.setTooltipForNextFrame(this.font, tip, mouseX, mouseY);
            }
        }
        g.fill(ix, iy + 37, ix + iw, iy + 38, 0x40765A34);
        // Lehensdörfer
        int fy = iy + 42;
        this.itemScaled(g, new ItemStack(Items.HAY_BLOCK), ix, fy - 3, 0.75f);
        Component fiefs = r.fiefs() > 0 ? Component.translatable("gui.kingdomsatwar.town.reign.fiefs", r.fiefs())
                : Component.translatable("gui.kingdomsatwar.town.reign.no_fiefs");
        this.fitted(g, fiefs, ix + 15, fy, iw - 15, r.fiefs() > 0 ? TEXT : MUTED);
        if (this.inside(mouseX, mouseY, ix, fy - 3, iw, 12)) {
            g.setTooltipForNextFrame(this.font, this.font.split(r.fiefs() > 0
                    ? Component.translatable("gui.kingdomsatwar.town.reign.fiefs.hint", Coins.format(io.github.sirschrolli.kingdomsatwar.war.Reign.FIEF_TRIBUTE))
                    : Component.translatable("gui.kingdomsatwar.town.reign.no_fiefs.hint"), 200), mouseX, mouseY);
        }
        // der Heerbann
        int ly = iy + 52;
        boolean ready = r.fiefs() > 0 && r.levyWait() == 0;
        // der Knopf mit dem Horn vor dem Wort
        Component levyLabel = Component.translatable("gui.kingdomsatwar.town.reign.levy");
        int lw = Math.max(62, 19 + this.font.width(levyLabel));
        this.woodButton(g, ix, ly, lw, 14, Component.empty(), ready, mouseX, mouseY, () -> this.send(TownActions.LEVY, 0, ""), null);
        this.itemScaled(g, new ItemStack(Items.GOAT_HORN), ix + 3, ly + 2, 0.625f);
        int labelX = ix + 14 + (lw - 14 - this.font.width(levyLabel)) / 2;
        g.text(this.font, levyLabel, labelX, ly + 3, ready ? 0xFFF3E6C4 : 0xFFD5CCB6, ready);
        if (r.fiefs() > 0) {
            Component info = r.levyWait() == 0 ? Component.translatable("gui.kingdomsatwar.town.reign.levy.men", r.levy())
                    : r.levyWait() == 1 ? Component.translatable("gui.kingdomsatwar.town.reign.levy.tomorrow")
                    : Component.translatable("gui.kingdomsatwar.town.reign.levy.days", r.levyWait());
            this.fitted(g, info, ix + lw + 5, ly + 3, iw - lw - 5, r.levyWait() == 0 ? TEXT : MUTED);
        }
        if (this.inside(mouseX, mouseY, ix, ly, lw, 14)) {
            int cooldown = io.github.sirschrolli.kingdomsatwar.war.Reign.LEVY_COOLDOWN
                    - (r.decree() == io.github.sirschrolli.kingdomsatwar.war.ReignState.Decree.CONSCRIPTION.ordinal() ? 1 : 0);
            List<FormattedCharSequence> tip = new ArrayList<>();
            tip.add(Component.translatable("gui.kingdomsatwar.town.reign.levy.call").withStyle(ChatFormatting.GOLD).getVisualOrderText());
            tip.addAll(this.font.split((r.fiefs() > 0 ? Component.translatable("gui.kingdomsatwar.town.reign.levy.hint", cooldown)
                    : Component.translatable("gui.kingdomsatwar.town.reign.no_fiefs.hint")).withStyle(ChatFormatting.GRAY), 220));
            g.setTooltipForNextFrame(this.font, tip, mouseX, mouseY);
        }
    }

    /** Das Bild eines Erlasses. */
    private static ItemStack decreeIcon(io.github.sirschrolli.kingdomsatwar.war.ReignState.Decree decree) {
        return switch (decree) {
            case MARKET -> new ItemStack(Items.EMERALD);
            case CORVEE -> new ItemStack(Items.SCAFFOLDING);
            case CONSCRIPTION -> new ItemStack(Items.IRON_SPEAR);
            case HARSH_LAW -> new ItemStack(Items.IRON_CHAIN);
            case FEAST -> new ItemStack(Items.CAKE);
            case NONE -> ItemStack.EMPTY;
        };
    }

    private void drawDecree(GuiGraphicsExtractor g, TownView.ReignView r, int x, int y, int w, int h, int mouseX, int mouseY) {
        this.card(g, x, y, w, h, false);
        int ix = x + 5;
        int iy = y + 5;
        int iw = w - 10;
        boolean crowned = this.view.crowned();
        this.reignTitle(g, "gui.kingdomsatwar.town.reign.decree", ix, iy);
        if (crowned) {
            this.itemScaled(g, new ItemStack(ModItems.GEMSTONE_CROWN.get()), ix + iw - 10, iy - 2, 0.625f);
        }
        var decrees = io.github.sirschrolli.kingdomsatwar.war.ReignState.Decree.values();
        var current = decrees[Mth.clamp(r.decree(), 0, decrees.length - 1)];
        // die fünf Gesetze als Bilder
        int n = decrees.length - 1;
        int bw = 24;
        int bh = 20;
        int gap = (iw - n * bw) / (n - 1);
        int bx = ix + (iw - n * bw - (n - 1) * gap) / 2;
        int by = iy + 11;
        for (int i = 1; i < decrees.length; i++) {
            var decree = decrees[i];
            boolean selected = decree == current;
            boolean hover = this.inside(mouseX, mouseY, bx, by, bw, bh);
            if (selected) {
                g.fill(bx, by, bx + bw, by + bh, 0xFF8C5F16);
                g.fill(bx + 1, by + 1, bx + bw - 1, by + bh - 1, 0xFFE8BD52);
                g.fill(bx + 1, by + 1, bx + bw - 1, by + 2, 0xFFF7DC80);
                g.fill(bx + 1, by + bh - 2, bx + bw - 1, by + bh - 1, 0xFFC8932C);
                this.hotspots.add(new Hotspot(bx, by, bw, bh, true, () -> this.send(TownActions.DECREE, 0, "")));
            } else {
                this.woodButton(g, bx, by, bw, bh, Component.empty(), crowned, mouseX, mouseY,
                        () -> this.send(TownActions.DECREE, decree.ordinal(), ""), null);
            }
            this.itemScaled(g, decreeIcon(decree), bx + (bw - 16) / 2, by + (bh - 16) / 2, 1.0f);
            if (!crowned) {
                g.fill(bx + 1, by + 1, bx + bw - 1, by + bh - 1, 0x70C9B48A); // verblasst: ohne Krone kein Gesetz
            }
            if (hover) {
                List<FormattedCharSequence> tip = new ArrayList<>();
                tip.add(Component.translatable("reign.kingdomsatwar.decree." + decree.id()).withStyle(ChatFormatting.GOLD).getVisualOrderText());
                tip.addAll(this.font.split(Component.translatable("reign.kingdomsatwar.decree." + decree.id() + ".pro").withStyle(ChatFormatting.GREEN), 230));
                tip.addAll(this.font.split(Component.translatable("reign.kingdomsatwar.decree." + decree.id() + ".con").withStyle(ChatFormatting.RED), 230));
                if (!crowned) {
                    tip.add(Component.translatable("gui.kingdomsatwar.town.reign.decree.crown_only").withStyle(ChatFormatting.DARK_GRAY).getVisualOrderText());
                } else if (r.decreeLocked() && !selected) {
                    tip.add(Component.translatable("gui.kingdomsatwar.town.reign.decree.locked").withStyle(ChatFormatting.DARK_GRAY).getVisualOrderText());
                } else {
                    tip.add(Component.translatable(selected ? "gui.kingdomsatwar.town.reign.decree.revoke" : "gui.kingdomsatwar.town.reign.decree.proclaim")
                            .withStyle(ChatFormatting.DARK_GRAY).getVisualOrderText());
                }
                g.setTooltipForNextFrame(this.font, tip, mouseX, mouseY);
            }
            bx += bw + gap;
        }
        // darunter: was gerade gilt
        int ty = by + bh + 4;
        if (!crowned) {
            this.wrapped(g, Component.translatable("gui.kingdomsatwar.town.reign.decree.crown_only").withStyle(ChatFormatting.ITALIC), ix, ty + 4, iw, MUTED);
        } else if (current == io.github.sirschrolli.kingdomsatwar.war.ReignState.Decree.NONE) {
            g.text(this.font, Component.translatable("gui.kingdomsatwar.town.reign.decree.none").withStyle(ChatFormatting.BOLD), ix, ty, MUTED, false);
            this.fitted(g, Component.translatable("gui.kingdomsatwar.town.reign.decree.choose").withStyle(ChatFormatting.ITALIC), ix, ty + 11, iw, MUTED);
        } else {
            this.fitted(g, Component.translatable("reign.kingdomsatwar.decree." + current.id()).withStyle(ChatFormatting.BOLD), ix, ty, iw, 0xFF8C5F16);
            this.fitted(g, Component.translatable("reign.kingdomsatwar.decree." + current.id() + ".short_pro"), ix, ty + 11, iw, GOOD);
            this.fitted(g, Component.translatable("reign.kingdomsatwar.decree." + current.id() + ".short_con"), ix, ty + 21, iw, BAD);
        }
    }

    /** Der Name eines Reichs in seiner Farbe – zu helle Farben dunkler, damit er auf dem Pergament lesbar bleibt. */
    private static MutableComponent realmName(io.github.sirschrolli.kingdomsatwar.war.Realm realm) {
        int c = realm.color() & 0xFFFFFF;
        int r = c >> 16 & 0xFF;
        int gr = c >> 8 & 0xFF;
        int b = c & 0xFF;
        float luma = (0.299f * r + 0.587f * gr + 0.114f * b) / 255.0f;
        if (luma > 0.45f) {
            float k = 0.32f / luma;
            c = (Math.round(r * k) << 16) | (Math.round(gr * k) << 8) | Math.round(b * k);
        }
        return realm.shortName().copy().withColor(c);
    }

    /** Das Ziel der Spione eins weiter (oder zurück). */
    private void cycleSpyTarget(int step) {
        List<String> targets = this.view.reign().map(TownView.ReignView::targets).orElse(List.of());
        if (targets.isEmpty()) {
            return;
        }
        int index = Math.max(0, targets.indexOf(this.spyTarget));
        this.spyTarget = targets.get(Math.floorMod(index + step, targets.size()));
        this.confirmSpy = null;
    }

    private void drawSpies(GuiGraphicsExtractor g, TownView.ReignView r, int x, int y, int w, int h, int mouseX, int mouseY) {
        this.card(g, x, y, w, h, false);
        int ix = x + 5;
        int iy = y + 5;
        int iw = w - 10;
        this.reignTitle(g, "gui.kingdomsatwar.town.reign.spies", ix, iy);
        this.itemScaled(g, new ItemStack(Items.SPYGLASS), ix + this.font.width(Component.translatable("gui.kingdomsatwar.town.reign.spies")
                .withStyle(ChatFormatting.BOLD)) + 4, iy - 2, 0.625f);
        this.priceRight(g, ix + iw, iy - 2, io.github.sirschrolli.kingdomsatwar.war.Reign.SPY_COST, MUTED);
        List<String> targets = r.targets();
        boolean away = !r.spyRealm().isEmpty();
        int sy = iy + 12;
        if (targets.isEmpty()) {
            this.wrapped(g, Component.translatable("gui.kingdomsatwar.town.reign.spies.none").withStyle(ChatFormatting.ITALIC), ix, sy + 2, iw, MUTED);
        } else {
            if (this.spyTarget == null || !targets.contains(this.spyTarget)) {
                this.spyTarget = targets.get(0);
            }
            int index = targets.indexOf(this.spyTarget);
            int chance = index < r.chances().size() ? r.chances().get(index) : 0;
            io.github.sirschrolli.kingdomsatwar.war.Realm realm = io.github.sirschrolli.kingdomsatwar.war.Realm.byId(this.spyTarget);
            // ◀ Reich ▶ (mit der Farbe seines Wappens)
            this.woodButton(g, ix, sy, 14, 14, Component.literal("◀"), targets.size() > 1, mouseX, mouseY, () -> this.cycleSpyTarget(-1), null);
            this.woodButton(g, ix + iw - 14, sy, 14, 14, Component.literal("▶"), targets.size() > 1, mouseX, mouseY, () -> this.cycleSpyTarget(1), null);
            int fx = ix + 16;
            int fw = iw - 32;
            g.fill(fx, sy, fx + fw, sy + 14, 0x30765A34);
            g.fill(fx + 3, sy + 4, fx + 9, sy + 10, 0xFF000000 | (realm.color() & 0xFFFFFF));
            g.outline(fx + 3, sy + 4, 6, 6, 0xFF3B2611);
            Component pct = Component.literal(chance + " %");
            g.text(this.font, pct, fx + fw - 3 - this.font.width(pct), sy + 3, MUTED, false);
            this.fitted(g, realmName(realm), fx + 12, sy + 3, fw - 18 - this.font.width(pct), TEXT);
            if (this.inside(mouseX, mouseY, fx, sy, fw, 14)) {
                g.setTooltipForNextFrame(this.font, List.of(realm.displayName().getVisualOrderText(),
                        Component.translatable("gui.kingdomsatwar.town.reign.mission.chance", chance).withStyle(ChatFormatting.GRAY).getVisualOrderText(),
                        Component.translatable("gui.kingdomsatwar.town.reign.spies.target").withStyle(ChatFormatting.DARK_GRAY).getVisualOrderText()),
                        mouseX, mouseY);
            }
            // die drei Missionen (zweiter Klick bestätigt – sie kosten Geld und bergen Gefahr)
            var missions = io.github.sirschrolli.kingdomsatwar.war.ReignState.Mission.values();
            int mw = (iw - 2 * 3) / missions.length;
            int my = sy + 18;
            for (int i = 0; i < missions.length; i++) {
                var mission = missions[i];
                int mx = ix + i * (mw + 3);
                String key = this.spyTarget + "/" + mission.id();
                boolean confirming = key.equals(this.confirmSpy);
                Component label = Component.translatable(confirming ? "gui.kingdomsatwar.town.realms.confirm"
                        : "gui.kingdomsatwar.town.reign.mission." + mission.id());
                final String target = this.spyTarget;
                this.woodButton(g, mx, my, mw, 14, label, !away, mouseX, mouseY, () -> {
                    if (!key.equals(this.confirmSpy)) {
                        this.confirmSpy = key;
                        this.confirmTicks = 60;
                        return;
                    }
                    this.confirmSpy = null;
                    this.send(TownActions.SPY, mission.ordinal(), target);
                }, null);
                if (this.inside(mouseX, mouseY, mx, my, mw, 14)) {
                    List<FormattedCharSequence> tip = new ArrayList<>();
                    tip.add(Component.translatable("gui.kingdomsatwar.town.reign.mission." + mission.id()).append(" – ").append(realm.shortName())
                            .withStyle(ChatFormatting.GOLD).getVisualOrderText());
                    tip.addAll(this.font.split(Component.translatable("gui.kingdomsatwar.town.reign.mission." + mission.id() + ".hint")
                            .withStyle(ChatFormatting.GRAY), 210));
                    tip.add(Component.translatable("gui.kingdomsatwar.town.reign.mission.chance", chance).withStyle(ChatFormatting.YELLOW).getVisualOrderText());
                    tip.add(Component.translatable("gui.kingdomsatwar.town.reign.mission.cost", Coins.format(io.github.sirschrolli.kingdomsatwar.war.Reign.SPY_COST))
                            .withStyle(ChatFormatting.GRAY).getVisualOrderText());
                    tip.addAll(this.font.split(Component.translatable("gui.kingdomsatwar.town.reign.mission.risk").withStyle(ChatFormatting.RED), 210));
                    g.setTooltipForNextFrame(this.font, tip, mouseX, mouseY);
                }
            }
        }
        // unten: wo der Spion gerade ist – oder wie die letzte Mission ausging
        int ty = iy + 50;
        var missions = io.github.sirschrolli.kingdomsatwar.war.ReignState.Mission.values();
        if (away) {
            var mission = missions[Mth.clamp(r.spyMission(), 0, missions.length - 1)];
            int minutes = Math.max(1, (r.spyTicks() + 1199) / 1200);
            this.fitted(g, Component.translatable("gui.kingdomsatwar.town.reign.spies.away",
                    Component.translatable("gui.kingdomsatwar.town.reign.mission." + mission.id()), minutes), ix, ty, iw, TEXT);
            if (this.inside(mouseX, mouseY, ix, ty - 1, iw, 10)) {
                g.setTooltipForNextFrame(this.font, List.of(Component.translatable("gui.kingdomsatwar.town.reign.spies.away.hint",
                        io.github.sirschrolli.kingdomsatwar.war.Realm.byId(r.spyRealm()).displayName()).getVisualOrderText()), mouseX, mouseY);
            }
        } else if (!r.reportRealm().isEmpty() && r.reportMission() >= 0 && r.reportOutcome() >= 0) {
            var mission = missions[Mth.clamp(r.reportMission(), 0, missions.length - 1)];
            var outcomes = io.github.sirschrolli.kingdomsatwar.war.ReignState.Outcome.values();
            var outcome = outcomes[Mth.clamp(r.reportOutcome(), 0, outcomes.length - 1)];
            this.fitted(g, Component.translatable("gui.kingdomsatwar.town.reign.spies.report." + outcome.id(),
                    Component.translatable("gui.kingdomsatwar.town.reign.mission." + mission.id()),
                    realmName(io.github.sirschrolli.kingdomsatwar.war.Realm.byId(r.reportRealm()))), ix, ty, iw,
                    outcome == io.github.sirschrolli.kingdomsatwar.war.ReignState.Outcome.SUCCESS ? GOOD
                            : outcome == io.github.sirschrolli.kingdomsatwar.war.ReignState.Outcome.CAUGHT ? BAD : MUTED);
        } else if (!targets.isEmpty()) {
            this.fitted(g, Component.translatable("gui.kingdomsatwar.town.reign.spies.idle").withStyle(ChatFormatting.ITALIC), ix, ty, iw, MUTED);
        }
    }

    // ---------------------------------------------------------------- Reiche (seit 3.0.3)

    /** Die Handlungen in der Reihenfolge ihrer Knöpfe (höchstens drei je Zeile). */
    private static final io.github.sirschrolli.kingdomsatwar.war.PlayerRealms.Action[] REALM_ORDER = {
            io.github.sirschrolli.kingdomsatwar.war.PlayerRealms.Action.ACCEPT, io.github.sirschrolli.kingdomsatwar.war.PlayerRealms.Action.DECLINE,
            io.github.sirschrolli.kingdomsatwar.war.PlayerRealms.Action.ALLIANCE, io.github.sirschrolli.kingdomsatwar.war.PlayerRealms.Action.PEACE,
            io.github.sirschrolli.kingdomsatwar.war.PlayerRealms.Action.FEALTY, io.github.sirschrolli.kingdomsatwar.war.PlayerRealms.Action.WAR,
            io.github.sirschrolli.kingdomsatwar.war.PlayerRealms.Action.DISSOLVE, io.github.sirschrolli.kingdomsatwar.war.PlayerRealms.Action.RELEASE,
            io.github.sirschrolli.kingdomsatwar.war.PlayerRealms.Action.RENOUNCE};
    private static final int REALM_ROW_H = 21;

    /**
     * Die Reiche der anderen Spieler: je Zeile Gesicht und Name des Herrn, das Reich, wie es zu einem steht (Bündnis, Fehde, Lehen …)
     * oder was es anbietet – und rechts die Knöpfe für das, was der Herr gerade tun kann. Wer etwas anbietet, steht oben und leuchtet
     * golden; Fehde, Lehnseid, Lösen, Freilassen und Lossagen fragen erst nach.
     */
    private void drawRealms(GuiGraphicsExtractor g, int x0, int y0, int mouseX, int mouseY) {
        TownView v = this.view;
        int x = x0 + 4;
        int y = y0 + 3;
        int w = CONTENT_W - 8;
        List<TownView.LordView> rows = v.lords();
        g.text(this.font, Component.translatable("gui.kingdomsatwar.town.realms.title"), x, y, MUTED, false);
        Component self = this.realmSelf(rows);
        g.text(this.font, self, x + w - this.font.width(self), y, 0xFF8A5A10, false);
        g.fill(x, y + 10, x + w, y + 11, 0x40765A34);
        int top = y + 14;
        if (rows.isEmpty()) {
            this.wrapped(g, Component.translatable("gui.kingdomsatwar.town.realms.none").withStyle(ChatFormatting.ITALIC), x + 2, top + 3,
                    w - 4, MUTED);
            return;
        }
        // unten: was die Bande bedeuten (dem Herrn, wenn Platz ist) – oder, für Mitregenten, wer verhandelt
        Component foot = v.lord() ? Component.translatable("gui.kingdomsatwar.town.realms.rules")
                : Component.translatable("gui.kingdomsatwar.town.realms.co_ruler", Component.literal(v.owner()));
        List<FormattedCharSequence> lines = this.font.split(foot.copy().withStyle(ChatFormatting.ITALIC), w - 4);
        int bottom = y0 + CONTENT_H - 2;
        int footer = bottom - 10 * lines.size();
        boolean showFoot = !v.lord() || top + rows.size() * REALM_ROW_H <= footer - 5;
        int visible = Math.max(1, ((showFoot ? footer - 5 : bottom) - top) / REALM_ROW_H);
        this.realmScroll = Mth.clamp(this.realmScroll, 0, Math.max(0, rows.size() - visible));
        int ry = top;
        for (int i = this.realmScroll; i < rows.size() && i < this.realmScroll + visible; i++) {
            this.realmRow(g, rows.get(i), x, ry, w, REALM_ROW_H, mouseX, mouseY);
            ry += REALM_ROW_H;
        }
        if (rows.size() > visible) {
            // geblättert wird mit dem Mausrad: wo man ist, neben der Überschrift
            String page = (this.realmScroll + 1) + "–" + Math.min(rows.size(), this.realmScroll + visible) + " / " + rows.size() + " ↕";
            g.text(this.font, page, x + this.font.width(Component.translatable("gui.kingdomsatwar.town.realms.title")) + 8, y, MUTED, false);
        }
        if (showFoot) {
            g.fill(x, footer - 4, x + w, footer - 3, 0x40765A34);
            int fy = footer - 1;
            for (FormattedCharSequence line : lines) {
                g.text(this.font, line, x + 2, fy, MUTED, false);
                fy += 10;
            }
        }
    }

    /** Oben rechts: das eigene Reich – frei, Vasall von …, Lehnsherr über … */
    private Component realmSelf(List<TownView.LordView> rows) {
        int vassals = 0;
        for (TownView.LordView row : rows) {
            if (row.standing() == io.github.sirschrolli.kingdomsatwar.war.PlayerRealms.Standing.LIEGE.ordinal()) {
                return Component.translatable("gui.kingdomsatwar.town.realms.vassal_of", Component.literal(row.name()));
            }
            if (row.standing() == io.github.sirschrolli.kingdomsatwar.war.PlayerRealms.Standing.VASSAL.ordinal()) {
                vassals++;
            }
        }
        return vassals > 0 ? Component.translatable("gui.kingdomsatwar.town.realms.liege_of", vassals)
                : Component.translatable("gui.kingdomsatwar.town.realms.free");
    }

    private void realmRow(GuiGraphicsExtractor g, TownView.LordView row, int x, int y, int w, int h, int mouseX, int mouseY) {
        var standings = io.github.sirschrolli.kingdomsatwar.war.PlayerRealms.Standing.values();
        var standing = standings[Mth.clamp(row.standing(), 0, standings.length - 1)];
        boolean offer = row.incoming() >= 0;
        boolean war = standing == io.github.sirschrolli.kingdomsatwar.war.PlayerRealms.Standing.WAR;
        boolean hover = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h - 1;
        int base = offer ? 0x3CF2C94C : war ? 0x24B03A2E : 0x14FFF6DC;
        g.fill(x, y, x + w, y + h - 1, UiMotion.mix(base, CARD_HOVER, UiMotion.hover(x, y, w, h - 1, hover)));
        if (offer || war) {
            g.fill(x, y, x + 2, y + h - 1, offer ? 0xFFE0B04A : 0xFFA02818);
        }
        this.playerFace(g, row.lord(), x + 4, y + (h - 13) / 2, 12);
        // ein Punkt am Gesicht: grün, wenn sein Herr gerade da ist (und antworten kann)
        int dx = x + 4 + 10;
        int dy = y + (h - 13) / 2 + 10;
        g.fill(dx - 1, dy - 1, dx + 4, dy + 4, 0xFF3B2611);
        g.fill(dx, dy, dx + 3, dy + 3, row.online() ? 0xFF4CC85A : 0xFF9A9080);
        // die Knöpfe von rechts
        List<io.github.sirschrolli.kingdomsatwar.war.PlayerRealms.Action> buttons = new ArrayList<>();
        for (var action : REALM_ORDER) {
            if ((row.actions() & action.bit()) != 0 && buttons.size() < 3) {
                buttons.add(action);
            }
        }
        int bw = 46;
        int gap = 2;
        int bx = x + w - 3 - buttons.size() * bw - Math.max(0, buttons.size() - 1) * gap;
        int tx = x + 20;
        int textW = (buttons.isEmpty() ? x + w - 4 : bx - 5) - tx;
        // erste Zeile: das Reich (fett), zweite: sein Herr und wie es steht
        g.text(this.font, this.clipped(Component.literal(row.name()).withStyle(ChatFormatting.BOLD), textW), tx, y + 2, TEXT, false);
        MutableComponent lord = Component.literal(row.lord());
        MutableComponent line = lord.withStyle(style -> style.withColor(MUTED & 0xFFFFFF)).append(Component.literal(" · ").withColor(MUTED & 0xFFFFFF))
                .append(this.realmStatus(row, standing).withColor(this.realmColor(row, standing) & 0xFFFFFF));
        g.text(this.font, this.clipped(line, textW), tx, y + 11, MUTED, false);
        for (var action : buttons) {
            boolean surrender = action == io.github.sirschrolli.kingdomsatwar.war.PlayerRealms.Action.FEALTY && war;
            String key = row.id() + "/" + action.id();
            boolean confirming = key.equals(this.confirmRealm);
            Component label = Component.translatable(confirming ? "gui.kingdomsatwar.town.realms.confirm"
                    : "gui.kingdomsatwar.town.realms.do." + (surrender ? "surrender" : action.id()));
            boolean ask = action != io.github.sirschrolli.kingdomsatwar.war.PlayerRealms.Action.ACCEPT
                    && action != io.github.sirschrolli.kingdomsatwar.war.PlayerRealms.Action.DECLINE
                    && action != io.github.sirschrolli.kingdomsatwar.war.PlayerRealms.Action.ALLIANCE
                    && action != io.github.sirschrolli.kingdomsatwar.war.PlayerRealms.Action.PEACE;
            int by = y + (h - 14) / 2;
            this.woodButton(g, bx, by, bw, 14, label, true, mouseX, mouseY, () -> {
                if (ask && !key.equals(this.confirmRealm)) {
                    this.confirmRealm = key;
                    this.confirmTicks = 60;
                    return;
                }
                this.confirmRealm = null;
                this.send(TownActions.REALM, action.ordinal(), row.id());
            }, null);
            if (mouseX >= bx && mouseX < bx + bw && mouseY >= by && mouseY < by + 14) {
                g.setTooltipForNextFrame(this.font, this.realmHint(row, action, surrender), mouseX, mouseY);
            }
            bx += bw + gap;
        }
    }

    /** Wie das Reich steht – oder was es anbietet, worauf man wartet. */
    private MutableComponent realmStatus(TownView.LordView row, io.github.sirschrolli.kingdomsatwar.war.PlayerRealms.Standing standing) {
        var proposals = io.github.sirschrolli.kingdomsatwar.war.PlayerRealms.Proposal.values();
        if (row.incoming() >= 0 && row.incoming() < proposals.length) {
            return Component.translatable("gui.kingdomsatwar.town.realms.incoming." + proposals[row.incoming()].id());
        }
        if (row.outgoing() >= 0) {
            return Component.translatable("gui.kingdomsatwar.town.realms.outgoing");
        }
        MutableComponent text = switch (standing) {
            case TRUCE -> Component.translatable("gui.kingdomsatwar.town.realms.status.truce", row.days());
            case WAR -> Component.translatable("gui.kingdomsatwar.town.realms.status.war");
            case VASSAL -> Component.translatable("gui.kingdomsatwar.town.realms.status.vassal", Coins.format(row.tribute()));
            case LIEGE -> Component.translatable("gui.kingdomsatwar.town.realms.status.liege", Coins.format(row.tribute()));
            default -> Component.translatable("lords.kingdomsatwar.standing." + standing.id());
        };
        if (row.owed() > 0) {
            text.append(" · ").append(Component.translatable("gui.kingdomsatwar.town.realms.owed", Coins.format(row.owed())));
        }
        if (row.derived()) {
            text.append(" ").append(Component.translatable("gui.kingdomsatwar.town.realms.derived"));
        }
        return text;
    }

    private int realmColor(TownView.LordView row, io.github.sirschrolli.kingdomsatwar.war.PlayerRealms.Standing standing) {
        if (row.incoming() >= 0) {
            return 0xFF9A6A00;
        }
        if (row.outgoing() >= 0) {
            return MUTED;
        }
        return switch (standing) {
            case WAR -> 0xFFA02818;
            case ALLIANCE, FELLOW -> 0xFF2E7D32;
            case VASSAL, LIEGE -> 0xFF8A5A10;
            case TRUCE -> 0xFF2C6E7A;
            case PEACE -> MUTED;
        };
    }

    /** Der Tipp zu einem Knopf: was er bewirkt (umbrochen). */
    private List<FormattedCharSequence> realmHint(TownView.LordView row, io.github.sirschrolli.kingdomsatwar.war.PlayerRealms.Action action,
            boolean surrender) {
        Component name = Component.literal(row.name()).withStyle(ChatFormatting.BOLD);
        int tier = Mth.clamp(this.view.tier(), 0, io.github.sirschrolli.kingdomsatwar.economy.town.TownTier.values().length - 1);
        Component tribute = Coins.format(io.github.sirschrolli.kingdomsatwar.war.PlayerRealms.tribute(
                io.github.sirschrolli.kingdomsatwar.economy.town.TownTier.values()[tier]));
        String id = surrender ? "surrender" : action.id();
        Component hint = switch (action) {
            case FEALTY -> Component.translatable("gui.kingdomsatwar.town.realms.hint." + id, name, tribute);
            default -> Component.translatable("gui.kingdomsatwar.town.realms.hint." + id, name);
        };
        List<FormattedCharSequence> lines = new ArrayList<>(this.font.split(hint, 200));
        var proposals = io.github.sirschrolli.kingdomsatwar.war.PlayerRealms.Proposal.values();
        if (action == io.github.sirschrolli.kingdomsatwar.war.PlayerRealms.Action.ACCEPT && row.incoming() >= 0 && row.incoming() < proposals.length) {
            lines.addAll(this.font.split(Component.translatable("lords.kingdomsatwar.accept_hint." + proposals[row.incoming()].id())
                    .withStyle(ChatFormatting.GRAY), 200));
        }
        return lines;
    }

    /** Ein Text, auf {@code width} gekürzt (mit „…“) – samt seinen Farben. */
    private FormattedCharSequence clipped(Component text, int width) {
        if (this.font.width(text) <= width) {
            return text.getVisualOrderText();
        }
        net.minecraft.network.chat.FormattedText cut = this.font.substrByWidth(text, Math.max(0, width - this.font.width("…")));
        return net.minecraft.locale.Language.getInstance().getVisualOrder(
                net.minecraft.network.chat.FormattedText.composite(cut, net.minecraft.network.chat.FormattedText.of("…")));
    }

    // ---------------------------------------------------------------- Bauen

    /** Die Bauzeichnung des Wunders, auf dem der Zeiger zuletzt stand, darunter, was es kann. */
    private void drawWonder(GuiGraphicsExtractor g, int x0, int y0) {
        String id = this.shownWonder == null ? null : io.github.sirschrolli.kingdomsatwar.architect.WonderPlans.id(this.shownWonder);
        if (id == null) {
            return;
        }
        int x = x0 + 64;
        int y = y0 + 15;
        g.blit(RenderPipelines.GUI_TEXTURED, io.github.sirschrolli.kingdomsatwar.KingdomsAtWar.id("textures/gui/wonder/" + id + ".png"), x, y, 0.0f, 0.0f, 236, 110, 472, 220, 472, 220);
        List<FormattedCharSequence> lines = this.font.split(Component.translatable(this.shownWonder.descriptionKey()), 234);
        for (int i = 0; i < Math.min(2, lines.size()); i++) {
            g.text(this.font, lines.get(i), x + 118 - this.font.width(lines.get(i)) / 2, y + 112 + i * 10, MUTED, false);
        }
    }

    private @Nullable BuildingType shownWonder;

    private void drawBuild(GuiGraphicsExtractor g, int x0, int y0, int mouseX, int mouseY) {
        if (buildPage == 2) {
            this.drawWonder(g, x0, y0);
        }
        TownView v = this.view;
        var player = this.minecraft.player;
        int purse = player == null ? 0 : Coins.total(player);
        boolean creative = player != null && player.hasInfiniteMaterials();
        // seit 3.2.1 zwei Seiten: die Bauten der Siedlung und „Burg und Garten“; rechts daneben der kurze Hinweis
        Component settlement = Component.translatable("gui.kingdomsatwar.town.build.page.settlement");
        Component castle = Component.translatable("gui.kingdomsatwar.town.build.page.castle");
        // seit 1.0 Beta 17 als dritte Seite die fertigen Gebäude: wo sie stehen, wer sie nutzt, was fehlt – ausbessern und abreißen
        Component buildings = Component.translatable("gui.kingdomsatwar.town.build.page.buildings");
        // seit 2.0 die Wunder
        Component wonders = Component.translatable("gui.kingdomsatwar.town.build.page.wonders");
        int w1 = this.font.width(settlement) + 10;
        int w2 = this.font.width(castle) + 10;
        int w3 = this.font.width(wonders) + 10;
        int w4 = this.font.width(buildings) + 10;
        int all = w1 + w2 + w3 + w4 + 6;
        this.choice(g, x0 + 2, y0 + 1, w1, 13, settlement, buildPage == 0, mouseX, mouseY, () -> buildPage = 0);
        this.choice(g, x0 + 4 + w1, y0 + 1, w2, 13, castle, buildPage == 1, mouseX, mouseY, () -> buildPage = 1);
        this.choice(g, x0 + 6 + w1 + w2, y0 + 1, w3, 13, wonders, buildPage == 2, mouseX, mouseY, () -> buildPage = 2);
        this.choice(g, x0 + 8 + w1 + w2 + w3, y0 + 1, w4, 13, buildings, buildPage == BUILDINGS_PAGE, mouseX, mouseY, () -> buildPage = BUILDINGS_PAGE);
        if (v.care().buildings().stream().anyMatch(b -> b.damaged() && b.busy() != 1)) {
            // ein rotes „!“, wenn etwas beschädigt ist (und noch niemand den Auftrag hat, es auszubessern)
            g.fill(x0 - 1 + all, y0, x0 + 5 + all, y0 + 9, 0xFFB0453A);
            g.text(this.font, "!", x0 + 1 + all, y0 + 1, 0xFFF3E6C4, false);
        }
        if (buildPage == BUILDINGS_PAGE) {
            this.drawBuildings(g, x0, y0 + 18, mouseX, mouseY);
            return;
        }
        Component hint = Component.translatable(v.isOwner() ? "gui.kingdomsatwar.town.build.take" : "gui.kingdomsatwar.town.build.foreign");
        int room = CONTENT_W - 12 - all;
        if (room > 70) {
            this.centeredFit(g, hint, x0 + CONTENT_W - 4 - room / 2, y0 + 4, room, MUTED);
        }
        int cw = 58;
        int cards = 0;
        for (BuildingType type : BuildingType.values()) {
            cards += type.page() == buildPage ? 1 : 0;
        }
        // seit 3.2.14: mehr als drei Reihen passen nur mit flacheren Karten (kleineres Bild, Name und Preis rücken hoch)
        CardLayout layout = cards > 15 ? CardLayout.COMPACT : CardLayout.NORMAL;
        int ch = layout.height();
        int index = 0;
        for (BuildingType type : BuildingType.values()) {
            if (type.page() != buildPage) {
                continue;
            }
            // (bei den Wundern stehen die Karten links untereinander, rechts daneben die Zeichnung)
            int col = buildPage == 2 ? 0 : index % 5;
            int row = buildPage == 2 ? index : index / 5;
            index++;
            int x = x0 + 2 + col * (cw + 2);
            int y = y0 + layout.top() + row * (ch + layout.gap());
            if (type.custom()) {
                this.drawPlansCard(g, x, y, cw, layout, mouseX, mouseY, type.ordinal() < v.builds().size() ? v.builds().get(type.ordinal()).count() : 0);
                continue;
            }
            TownView.BuildView b = v.builds().get(type.ordinal());
            boolean hover = mouseX >= x && mouseX < x + cw && mouseY >= y && mouseY < y + ch;
            boolean usable = v.isOwner() && b.allowed();
            if (type.wonder() && (hover || this.shownWonder == null)) {
                this.shownWonder = type;
            }
            this.card(g, x, y, cw, ch, hover && usable);
            int icon = Math.round(16 * layout.icon());
            this.itemScaled(g, new ItemStack(type.icon()), x + (cw - icon) / 2, y + layout.iconY(), layout.icon());
            Component name = Component.translatable(type.translationKey());
            this.centeredFit(g, name, x + cw / 2, y + layout.nameY(), cw - 4, b.allowed() ? TEXT : MUTED);
            if (!b.allowed()) {
                this.centeredFit(g, Component.translatable("gui.kingdomsatwar.town.build.locked", Component.translatable(type.tier().translationKey())),
                        x + cw / 2, y + layout.subY(), cw - 4, BAD);
            } else if (b.price() <= 0) {
                this.centeredFit(g, Component.translatable("gui.kingdomsatwar.town.free"), x + cw / 2, y + layout.subY(), cw - 4, GOOD);
            } else {
                int pw = this.priceWidth(b.price());
                this.price(g, x + (cw - pw) / 2, y + layout.subY() - 1, b.price(), creative || purse >= b.price() ? TEXT : BAD);
            }
            if (b.count() > 0) {
                String n = "×" + b.count();
                g.text(this.font, n, x + cw - 3 - this.font.width(n), y + 3, MUTED, false);
            }
            if (!b.allowed()) {
                g.fill(x + 1, y + 1, x + cw - 1, y + ch - 1, 0x40B8A27A);
            }
            if (usable) {
                this.hotspots.add(new Hotspot(x, y, cw, ch, true, () -> this.send(TownActions.BLUEPRINT, type.ordinal(), "")));
            }
            if (hover) {
                List<FormattedCharSequence> tip = new ArrayList<>();
                tip.add(name.copy().withStyle(ChatFormatting.GOLD).getVisualOrderText());
                tip.addAll(this.font.split(Component.translatable(type.descriptionKey()).withStyle(ChatFormatting.GRAY), 210));
                int[] size = type.maxSize();
                if (type.offered() > 1) {
                    tip.add(Component.translatable(type.castle() ? "gui.kingdomsatwar.town.build.castle_pieces" : "gui.kingdomsatwar.town.build.designs",
                            type.offered()).withStyle(ChatFormatting.GOLD).getVisualOrderText());
                    tip.add(Component.translatable("gui.kingdomsatwar.town.build.size_max", size[0], size[1]).withStyle(ChatFormatting.DARK_GRAY)
                            .getVisualOrderText());
                } else {
                    tip.add(Component.translatable("gui.kingdomsatwar.town.build.size", size[0], size[1]).withStyle(ChatFormatting.DARK_GRAY)
                            .getVisualOrderText());
                }
                if (type.beds() > 0) {
                    tip.add(Component.translatable("gui.kingdomsatwar.town.build.beds", type.beds()).withStyle(ChatFormatting.DARK_GRAY).getVisualOrderText());
                }
                // seit 1.0 Beta 17: was die Bürger freut
                if (type == BuildingType.WELL || type == BuildingType.HERB_GARDEN || type == BuildingType.ROSE_GARDEN || type == BuildingType.HEDGE_GARDEN
                        || type == BuildingType.MEMORIAL || type.wonder()) {
                    tip.add(Component.translatable("gui.kingdomsatwar.town.build.mood").withStyle(ChatFormatting.GREEN).getVisualOrderText());
                } else if (type == BuildingType.TAVERN) {
                    tip.add(Component.translatable("gui.kingdomsatwar.town.build.mood.innkeeper").withStyle(ChatFormatting.GREEN).getVisualOrderText());
                }
                // Baustoffe (grün: liegt im Lager, rot: fehlt noch)
                if (!type.costsMaterials()) {
                    tip.add(Component.translatable("gui.kingdomsatwar.town.build.no_materials").withStyle(ChatFormatting.GREEN).getVisualOrderText());
                } else {
                    tip.add(Component.translatable("gui.kingdomsatwar.town.build.materials").withStyle(ChatFormatting.GRAY).getVisualOrderText());
                    for (Material m : Material.values()) {
                        int need = b.cost(m);
                        int least = b.minCost(m);
                        if (need > 0) {
                            int have = v.stock(m);
                            ChatFormatting color = have >= need ? ChatFormatting.DARK_GREEN : have >= least ? ChatFormatting.GOLD : ChatFormatting.RED;
                            Component amount = least == need ? Component.literal(String.valueOf(need)) : Component.literal(least + "–" + need);
                            tip.add(Component.translatable("gui.kingdomsatwar.town.build.material", amount, Component.translatable(m.translationKey()),
                                    have).withStyle(color).getVisualOrderText());
                        }
                    }
                }
                for (Profession p : Profession.values()) {
                    if (p.workplace() == type) {
                        tip.add(Component.translatable("gui.kingdomsatwar.town.build.jobs", type.jobs(), Component.translatable(p.translationKey()))
                                .withStyle(ChatFormatting.DARK_GRAY).getVisualOrderText());
                    }
                }
                if (!b.allowed()) {
                    tip.add(Component.translatable("gui.kingdomsatwar.town.build.needs_tier", Component.translatable(type.tier().translationKey()))
                            .withStyle(ChatFormatting.RED).getVisualOrderText());
                } else if (usable) {
                    tip.add(Component.translatable("gui.kingdomsatwar.town.build.take").withStyle(ChatFormatting.GREEN).getVisualOrderText());
                }
                g.setTooltipForNextFrame(this.font, tip, mouseX, mouseY);
            }
        }
    }

    // ---------------------------------------------------------------- Die Gebäude der Siedlung (seit 1.0 Beta 17)

    /** Die dritte Seite im Reiter „Bauen“ (nach denen, auf die sich die Bauten verteilen). */
    private static final int BUILDINGS_PAGE = 3;
    private static final int BUILDING_ROWS = 7;

    /** Die Gebäude, so wie die Liste sie zeigt: Beschädigtes zuerst, dann nach Art und Entfernung vom Banner. */
    private List<TownView.BuildingView> sortedBuildings() {
        List<TownView.BuildingView> list = new ArrayList<>(this.view.care().buildings());
        list.sort(java.util.Comparator.comparing((TownView.BuildingView b) -> !b.damaged()).thenComparingInt(TownView.BuildingView::type)
                .thenComparingInt(b -> io.github.sirschrolli.kingdomsatwar.economy.town.TownLife.distance(this.banner, b.origin())));
        return list;
    }

    /**
     * Alle fertigen Gebäude: Bild und Name, wo sie stehen (Blöcke und Richtung vom Banner), wie viele Betten oder Arbeitsplätze belegt
     * sind, wie es um sie steht – und für Herrn und Mitregenten die Knöpfe zum Ausbessern und Abreißen.
     */
    private void drawBuildings(GuiGraphicsExtractor g, int x0, int y0, int mouseX, int mouseY) {
        List<TownView.BuildingView> list = this.sortedBuildings();
        int x = x0 + 4;
        int y = y0;
        if (list.isEmpty()) {
            this.wrapped(g, Component.translatable("gui.kingdomsatwar.town.buildings.empty"), x + 4, y + 6, 280, MUTED);
            return;
        }
        g.text(this.font, Component.translatable("gui.kingdomsatwar.town.residents.name"), x + 16, y, MUTED, false);
        g.text(this.font, Component.translatable("gui.kingdomsatwar.town.buildings.place"), x + 118, y, MUTED, false);
        g.text(this.font, Component.translatable("gui.kingdomsatwar.town.buildings.used"), x + 156, y, MUTED, false);
        g.text(this.font, Component.translatable("gui.kingdomsatwar.town.buildings.state"), x + 196, y, MUTED, false);
        g.fill(x, y + 9, x + CONTENT_W - 10, y + 10, 0x40765A34);
        y += 11;
        int max = Math.max(0, list.size() - BUILDING_ROWS);
        this.buildingScroll = Mth.clamp(this.buildingScroll, 0, max);
        for (int i = 0; i < BUILDING_ROWS && this.buildingScroll + i < list.size(); i++) {
            int index = this.buildingScroll + i;
            TownView.BuildingView b = list.get(index);
            BuildingType type = BuildingType.values()[Mth.clamp(b.type(), 0, BuildingType.values().length - 1)];
            int ry = y + i * ROW_H;
            boolean hover = this.inside(mouseX, mouseY, x, ry, CONTENT_W - 14, ROW_H - 1);
            float glow = UiMotion.hover(x, ry, CONTENT_W - 14, ROW_H - 1, hover);
            if (glow > 0.0f || index % 2 == 0) {
                g.fill(x, ry, x + CONTENT_W - 14, ry + ROW_H - 1, UiMotion.mix(index % 2 == 0 ? 0x14FFF6DC : 0x00FFF6DC, CARD_HOVER, glow));
            }
            this.itemScaled(g, type.custom() ? new ItemStack(ModItems.BLUEPRINT.get()) : new ItemStack(type.icon()), x + 2, ry + 2, 0.75f);
            Component name = buildingName(type, b.name());
            this.fitted(g, name, x + 17, ry + 4, 98, TEXT);
            int distance = io.github.sirschrolli.kingdomsatwar.economy.town.TownLife.distance(this.banner, b.origin());
            int direction = io.github.sirschrolli.kingdomsatwar.economy.town.TownLife.directionId(this.banner, b.origin());
            Component where = distance < 3 ? Component.literal("–")
                    : Component.literal(distance + " ").append(Component.translatable("gui.kingdomsatwar.town.direction.short." + direction));
            this.fitted(g, where, x + 118, ry + 4, 36, MUTED);
            if (b.places() > 0) {
                boolean work = type.jobs() > 0;
                this.itemScaled(g, new ItemStack(work ? Items.CRAFTING_TABLE : Items.BED.red()), x + 156, ry + 3, 0.625f);
                this.fitted(g, Component.literal(b.people() + "/" + b.places()), x + 167, ry + 4, 27, b.people() < b.places() ? GOOD : TEXT);
            }
            Component state = b.busy() == 1 ? Component.translatable("gui.kingdomsatwar.town.buildings.busy")
                    : b.busy() == 2 ? Component.literal("–")
                    : b.busy() == 3 || b.total() <= 0 ? Component.translatable("gui.kingdomsatwar.town.buildings.unknown")
                    : b.damaged() ? Component.translatable("gui.kingdomsatwar.town.buildings.missing", b.missing())
                    : Component.translatable("gui.kingdomsatwar.town.buildings.whole");
            int color = b.busy() == 1 ? 0xFF8A6A10 : b.busy() > 1 || b.total() <= 0 ? MUTED : b.damaged() ? BAD : GOOD;
            this.fitted(g, state, x + 196, ry + 4, 52, color);
            boolean buttons = this.view.isOwner() && b.busy() != 1;
            if (hover && !(buttons && mouseX >= x + 250)) {
                this.buildingTooltip(g, type, b, name, distance, direction, mouseX, mouseY);
            }
            if (buttons) {
                String place = TownActions.place(b.origin());
                boolean broken = b.busy() == 0 && b.missing() > 0;
                this.smallButton(g, x + 251, ry + 1, 16, 14, Component.empty(), broken, mouseX, mouseY, () -> this.send(TownActions.REPAIR, 0, place),
                        List.of(Component.translatable("gui.kingdomsatwar.town.buildings.repair").withStyle(ChatFormatting.GOLD),
                                Component.translatable(broken ? "gui.kingdomsatwar.town.buildings.repair.cost"
                                        : b.busy() == 2 ? "gui.kingdomsatwar.town.upkeep.too_large"
                                        : b.busy() == 3 || b.total() <= 0 ? "gui.kingdomsatwar.town.upkeep.far"
                                        : "gui.kingdomsatwar.town.upkeep.whole", name).withStyle(ChatFormatting.GRAY)));
                this.itemScaled(g, new ItemStack(Items.IRON_SHOVEL), x + 254, ry + 3, 0.625f);
                boolean confirm = b.origin().equals(this.confirmDemolish);
                this.smallButton(g, x + CONTENT_W - 32, ry + 1, 16, 14, Component.literal(confirm ? "!" : "✘"), true, mouseX, mouseY, () -> {
                    if (b.origin().equals(this.confirmDemolish)) {
                        this.send(TownActions.DEMOLISH, 0, place);
                        this.confirmDemolish = null;
                    } else {
                        this.confirmDemolish = b.origin();
                        this.confirmTicks = 60;
                    }
                }, confirm ? List.of(Component.translatable("gui.kingdomsatwar.town.buildings.demolish.confirm", name).withStyle(ChatFormatting.RED))
                        : List.of(Component.translatable("gui.kingdomsatwar.town.buildings.demolish").withStyle(ChatFormatting.GOLD),
                                Component.translatable(b.busy() == 2 ? "gui.kingdomsatwar.town.buildings.release"
                                        : b.busy() == 3 ? "gui.kingdomsatwar.town.buildings.release.far"
                                        : "gui.kingdomsatwar.town.kind.demolish.hint").withStyle(ChatFormatting.GRAY),
                                Component.translatable("gui.kingdomsatwar.town.buildings.demolish.people").withStyle(ChatFormatting.GRAY)));
            }
        }
        if (max > 0) {
            int sx = x + CONTENT_W - 12;
            int sh = BUILDING_ROWS * ROW_H - 2;
            g.fill(sx, y, sx + 3, y + sh, 0x40765A34);
            int knob = Math.max(10, sh * BUILDING_ROWS / list.size());
            int ky = y + (sh - knob) * this.buildingScroll / max;
            g.fill(sx, ky, sx + 3, ky + knob, 0xFF8A6A3E);
        }
    }

    private void buildingTooltip(GuiGraphicsExtractor g, BuildingType type, TownView.BuildingView b, Component name, int distance, int direction,
            int mouseX, int mouseY) {
        List<FormattedCharSequence> tip = new ArrayList<>();
        tip.add(name.copy().withStyle(ChatFormatting.GOLD).getVisualOrderText());
        tip.add((distance < 3 ? Component.translatable("gui.kingdomsatwar.town.buildings.at_banner")
                : Component.translatable("gui.kingdomsatwar.town.buildings.distance", distance, Component.translatable("gui.kingdomsatwar.town.direction." + direction)))
                .withStyle(ChatFormatting.GRAY).getVisualOrderText());
        if (b.places() > 0) {
            tip.add(Component.translatable(type.jobs() > 0 ? "gui.kingdomsatwar.town.buildings.workers" : "gui.kingdomsatwar.town.buildings.sleepers",
                    b.people(), b.places()).withStyle(ChatFormatting.GRAY).getVisualOrderText());
        }
        if (b.missing() > 0) {
            tip.add(Component.translatable("gui.kingdomsatwar.town.buildings.damage", b.missing(), b.total())
                    .withStyle(b.damaged() ? ChatFormatting.RED : ChatFormatting.GRAY).getVisualOrderText());
        }
        g.setTooltipForNextFrame(this.font, tip, mouseX, mouseY);
    }

    // ---------------------------------------------------------------- Eigene Baupläne (Dragon Architect)

    /** So viele eigene Pläne passen untereinander. */
    private static final int PLAN_ROWS = 4;
    private static final int PLAN_ROW_H = 32;

    /** Die Karte „Eigene Pläne“ im Reiter Bauen. */
    /** Wie die Karten im Reiter „Bauen“ liegen: Höhe, Abstand, oberer Rand, Größe und Lage von Bild, Name und Preis. */
    private record CardLayout(int height, int gap, int top, float icon, int iconY, int nameY, int subY) {
        static final CardLayout NORMAL = new CardLayout(42, 2, 15, 1.0f, 3, 21, 31);
        /** Für vier Reihen (seit 3.2.14). */
        static final CardLayout COMPACT = new CardLayout(33, 1, 14, 0.75f, 2, 15, 24);
    }

    private void drawPlansCard(GuiGraphicsExtractor g, int x, int y, int cw, CardLayout layout, int mouseX, int mouseY, int built) {
        int ch = layout.height();
        boolean hover = mouseX >= x && mouseX < x + cw && mouseY >= y && mouseY < y + ch;
        float glow = UiMotion.hover(x, y, cw, ch, hover);
        g.fill(x, y, x + cw, y + ch, UiMotion.mix(0xFF203F6C, 0xFF2B4E80, glow));
        for (int gx = x + 6; gx < x + cw; gx += 6) {
            g.fill(gx, y + 1, gx + 1, y + ch - 1, 0x22A9C8F0);
        }
        for (int gy = y + 6; gy < y + ch; gy += 6) {
            g.fill(x + 1, gy, x + cw - 1, gy + 1, 0x22A9C8F0);
        }
        g.outline(x, y, cw, ch, UiMotion.mix(0xFF9DBBE4, 0xFFF2C23A, glow));
        int icon = Math.round(16 * layout.icon());
        this.itemScaled(g, new ItemStack(ModItems.SURVEYORS_ROD.get()), x + (cw - icon) / 2, y + layout.iconY(), layout.icon());
        this.centeredFit(g, Component.translatable("gui.kingdomsatwar.town.plans"), x + cw / 2, y + layout.nameY(), cw - 4, 0xFFF3F7FF);
        Component sub = this.plans.isEmpty() ? Component.translatable("gui.kingdomsatwar.town.plans.scan")
                : Component.translatable("gui.kingdomsatwar.town.plans.count", this.plans.size());
        this.centeredFit(g, sub, x + cw / 2, y + layout.subY(), cw - 4, 0xFFBFD5F2);
        if (built > 0) {
            String n = "×" + built;
            g.text(this.font, n, x + cw - 3 - this.font.width(n), y + 3, 0xFFBFD5F2, false);
        }
        this.hotspots.add(new Hotspot(x, y, cw, ch, true, () -> {
            this.showPlans = true;
            this.planScroll = 0;
            this.send(TownActions.PLANS, 0, "");
        }));
        if (hover) {
            List<FormattedCharSequence> tip = new ArrayList<>();
            tip.add(Component.translatable("gui.kingdomsatwar.town.plans").withStyle(ChatFormatting.GOLD).getVisualOrderText());
            tip.addAll(this.font.split(Component.translatable("gui.kingdomsatwar.town.plans.description").withStyle(ChatFormatting.GRAY), 210));
            g.setTooltipForNextFrame(this.font, tip, mouseX, mouseY);
        }
    }

    /** Die eigenen Baupläne: Ansicht, Name, Größe, Baustoffe, Preis; Abschrift nehmen oder löschen. */
    private void drawPlans(GuiGraphicsExtractor g, int x0, int y0, int mouseX, int mouseY) {
        TownView v = this.view;
        this.woodButton(g, x0 + 2, y0 + 1, 16, 14, Component.literal("◀"), true, mouseX, mouseY, () -> this.showPlans = false,
                List.of(Component.translatable("gui.kingdomsatwar.town.plans.back")));
        Component title = Component.translatable("gui.kingdomsatwar.town.plans.title", this.plans.size()).withStyle(ChatFormatting.BOLD);
        g.text(this.font, title, x0 + 23, y0 + 4, TEXT, false);
        this.woodButton(g, x0 + CONTENT_W - 120, y0 + 1, 96, 14, Component.translatable("gui.kingdomsatwar.town.import"), true, mouseX, mouseY,
                () -> {
                    this.showImport = true;
                    this.importScroll = 0;
                    this.send(TownActions.IMPORT_LIST, 0, "");
                }, List.of(Component.translatable("gui.kingdomsatwar.town.import.hint").withStyle(ChatFormatting.GRAY)));
        if (v.isOwner()) {
            this.woodButton(g, x0 + CONTENT_W - 22, y0 + 1, 20, 14, Component.empty(), true, mouseX, mouseY,
                    () -> this.send(TownActions.TAKE_ROD, 0, ""), List.of(Component.translatable("gui.kingdomsatwar.town.plans.rod"),
                            Component.translatable("gui.kingdomsatwar.town.plans.rod.hint").withStyle(ChatFormatting.GRAY)));
            this.itemScaled(g, new ItemStack(ModItems.SURVEYORS_ROD.get()), x0 + CONTENT_W - 17, y0 + 4, 0.625f);
        }
        int y = y0 + 19;
        if (this.plans.isEmpty()) {
            this.itemScaled(g, new ItemStack(ModItems.SURVEYORS_ROD.get()), x0 + CONTENT_W / 2 - 16, y + 6, 2.0f);
            int ty = y + 42;
            for (FormattedCharSequence line : this.font.split(Component.translatable("gui.kingdomsatwar.town.plans.empty"), 270)) {
                g.text(this.font, line, x0 + (CONTENT_W - this.font.width(line)) / 2, ty, MUTED, false);
                ty += 10;
            }
            return;
        }
        var player = this.minecraft.player;
        int purse = player == null ? 0 : Coins.total(player);
        boolean creative = player != null && player.hasInfiniteMaterials();
        int max = Math.max(0, this.plans.size() - PLAN_ROWS);
        this.planScroll = Mth.clamp(this.planScroll, 0, max);
        int rowW = CONTENT_W - (max > 0 ? 10 : 4);
        for (int i = 0; i < PLAN_ROWS && this.planScroll + i < this.plans.size(); i++) {
            io.github.sirschrolli.kingdomsatwar.architect.PlanInfo plan = this.plans.get(this.planScroll + i);
            int ry = y + i * PLAN_ROW_H;
            int rx = x0 + 2;
            boolean hover = mouseX >= rx && mouseX < rx + rowW && mouseY >= ry && mouseY < ry + PLAN_ROW_H - 2;
            this.card(g, rx, ry, rowW, PLAN_ROW_H - 2, hover);
            // Ansicht auf Blaupausen-Papier
            io.github.sirschrolli.kingdomsatwar.client.architect.PlanTextures.drawPanel(g, plan.id() + "/front", plan.pictures().frontPicture(),
                    rx + 2, ry + 2, 44, PLAN_ROW_H - 6, 4);
            g.text(this.font, this.ellipsize(plan.name(), 120), rx + 50, ry + 3, TEXT, false);
            Component size = Component.translatable("gui.kingdomsatwar.town.plans.size", plan.shape().sizeX(), plan.height(), plan.shape().sizeZ(),
                    plan.costs().blocks());
            g.text(this.font, this.ellipsize(size.getString(), 120), rx + 50, ry + 13, MUTED, false);
            // Baustoffe (und kostbare Blöcke) klein darunter
            int ix = rx + 50;
            for (Material m : Material.values()) {
                int need = plan.costs().units(m);
                if (need <= 0) {
                    continue;
                }
                this.itemScaled(g, m.icon(), ix, ry + 21, 0.5f);
                String n = String.valueOf(need);
                g.text(this.font, n, ix + 9, ry + 22, v.stock(m) >= need ? GOOD : BAD, false);
                ix += 9 + this.font.width(n) + 5;
            }
            if (!plan.costs().precious().isEmpty()) {
                this.itemScaled(g, new ItemStack(plan.costs().precious().getFirst().item()), ix, ry + 21, 0.5f);
                g.text(this.font, "+" + plan.costs().precious().size(), ix + 9, ry + 22, 0xFF2A5C7A, false);
            }
            // Preis und Knöpfe
            int bx = rx + rowW - 86;
            int price = plan.price();
            int pw = this.priceWidth(price);
            this.price(g, bx - 6 - pw, ry + 4, price, creative || purse >= price ? TEXT : BAD);
            if (v.isOwner()) {
                this.woodButton(g, bx, ry + 3, 46, 14, Component.translatable("gui.kingdomsatwar.town.plans.take"), true, mouseX, mouseY,
                        () -> this.send(TownActions.TAKE_PLAN, 0, plan.id()),
                        List.of(Component.translatable(creative ? "gui.kingdomsatwar.town.plans.take.free" : "gui.kingdomsatwar.town.plans.take.hint")
                                .withStyle(ChatFormatting.GRAY)));
            }
            this.smallButton(g, bx + 48, ry + 3, 16, 14, Component.literal("↓"), true, mouseX, mouseY,
                    () -> this.send(TownActions.EXPORT, 0, plan.id()),
                    List.of(Component.translatable("gui.kingdomsatwar.town.export"),
                            Component.translatable("gui.kingdomsatwar.town.export.hint").withStyle(ChatFormatting.GRAY)));
            boolean confirm = plan.id().equals(this.confirmDelete);
            this.smallButton(g, bx + 66, ry + 3, 16, 14, Component.literal(confirm ? "!" : "✘"), true, mouseX, mouseY, () -> {
                if (plan.id().equals(this.confirmDelete)) {
                    this.send(TownActions.DELETE_PLAN, 0, plan.id());
                    this.confirmDelete = null;
                } else {
                    this.confirmDelete = plan.id();
                    this.confirmTicks = 60;
                }
            }, List.of(Component.translatable(confirm ? "gui.kingdomsatwar.town.plans.delete_confirm" : "gui.kingdomsatwar.town.plans.delete",
                    Component.literal(plan.name()))));
            // über der Ansicht: der ganze Bauplan als Tooltip (mit Grundriss)
            if (mouseX >= rx + 2 && mouseX < rx + 46 && mouseY >= ry + 2 && mouseY < ry + PLAN_ROW_H - 4) {
                g.setTooltipForNextFrame(this.font, io.github.sirschrolli.kingdomsatwar.item.BlueprintItem.of(plan), mouseX, mouseY);
            }
        }
        if (max > 0) {
            int sx = x0 + CONTENT_W - 6;
            int sh = PLAN_ROWS * PLAN_ROW_H - 4;
            g.fill(sx, y, sx + 3, y + sh, 0x40765A34);
            int knob = Math.max(10, sh * PLAN_ROWS / this.plans.size());
            int ky = y + (sh - knob) * this.planScroll / max;
            g.fill(sx, ky, sx + 3, ky + knob, 0xFF8A6A3E);
        }
    }

    /** Ein kreisender Pfeil (neu einlesen) – die Schrift des Spiels kennt kein solches Zeichen. */
    private static final String[] REFRESH_ICON = {
            "..####..",
            ".#....#.",
            "#....###",
            "#.....#.",
            "#.......",
            "#......#",
            ".#....#.",
            "..####.."};

    /** Eine Krone (für die eingebauten Pläne des Dragon Architect). */
    private static final String[] CROWN_ICON = {
            "#....#....#",
            "##..###..##",
            "###########",
            "###########",
            "###########"};

    /** Zeichnet ein kleines Pixelbild (Zeilen aus '#' und '.') mit Schatten wie die Schrift. */
    private void pixels(GuiGraphicsExtractor g, int x, int y, String[] rows, int color) {
        int shadow = 0xFF000000 | ((color >> 2) & 0x3F3F3F);
        for (int pass = 0; pass < 2; pass++) {
            int off = pass == 0 ? 1 : 0;
            for (int r = 0; r < rows.length; r++) {
                String row = rows[r];
                for (int c = 0; c < row.length(); c++) {
                    if (row.charAt(c) == '#') {
                        g.fill(x + c + off, y + r + off, x + c + off + 1, y + r + off + 1, pass == 0 ? shadow : color);
                    }
                }
            }
        }
    }

    /** So viele Schematiken passen untereinander. */
    private static final int IMPORT_ROWS = 6;
    private static final int IMPORT_ROW_H = 21;

    /** Die Schematiken in den Ordnern des Servers: Art, Name, Ordner, Größe; Einlesen als eigenen Plan. */
    private void drawImports(GuiGraphicsExtractor g, int x0, int y0, int mouseX, int mouseY) {
        this.woodButton(g, x0 + 2, y0 + 1, 16, 14, Component.literal("◀"), true, mouseX, mouseY, () -> this.showImport = false,
                List.of(Component.translatable("gui.kingdomsatwar.town.plans.back")));
        Component title = Component.translatable("gui.kingdomsatwar.town.import.title", this.imports.size()).withStyle(ChatFormatting.BOLD);
        g.text(this.font, title, x0 + 23, y0 + 4, TEXT, false);
        this.woodButton(g, x0 + CONTENT_W - 22, y0 + 1, 20, 14, Component.empty(), true, mouseX, mouseY,
                () -> this.send(TownActions.IMPORT_LIST, 0, ""), List.of(Component.translatable("gui.kingdomsatwar.town.import.refresh")));
        this.pixels(g, x0 + CONTENT_W - 16, y0 + 4, REFRESH_ICON, 0xFFF3E6C4);
        int y = y0 + 19;
        if (this.imports.isEmpty()) {
            Component text = Component.translatable(this.importsLoaded ? "gui.kingdomsatwar.town.import.empty" : "gui.kingdomsatwar.town.import.loading");
            int ty = y + 8;
            for (FormattedCharSequence line : this.font.split(text, 280)) {
                g.text(this.font, line, x0 + (CONTENT_W - this.font.width(line)) / 2, ty, MUTED, false);
                ty += 10;
            }
            return;
        }
        int max = Math.max(0, this.imports.size() - IMPORT_ROWS);
        this.importScroll = Mth.clamp(this.importScroll, 0, max);
        int rowW = CONTENT_W - (max > 0 ? 10 : 4);
        for (int i = 0; i < IMPORT_ROWS && this.importScroll + i < this.imports.size(); i++) {
            var file = this.imports.get(this.importScroll + i);
            int ry = y + i * IMPORT_ROW_H;
            int rx = x0 + 2;
            boolean hover = mouseX >= rx && mouseX < rx + rowW && mouseY >= ry && mouseY < ry + IMPORT_ROW_H - 2;
            this.card(g, rx, ry, rowW, IMPORT_ROW_H - 2, hover);
            // Art der Datei als farbiges Schild (die eingebauten Pläne mit einer Krone)
            boolean builtin = io.github.sirschrolli.kingdomsatwar.architect.io.SchematicFiles.BUILTIN.equals(file.format());
            String badge = switch (file.format()) {
                case "litematic" -> "LITE";
                case "schem" -> "SCHEM";
                case io.github.sirschrolli.kingdomsatwar.architect.io.SchematicFiles.BUILTIN -> "";
                default -> "NBT";
            };
            int color = switch (file.format()) {
                case "litematic" -> 0xFF2F6E9E;
                case "schem" -> 0xFF8A4FB0;
                case io.github.sirschrolli.kingdomsatwar.architect.io.SchematicFiles.BUILTIN -> 0xFFB07A1E;
                default -> 0xFF5E7E36;
            };
            g.fill(rx + 3, ry + 4, rx + 37, ry + 15, color);
            g.outline(rx + 3, ry + 4, 34, 11, 0x60000000);
            if (builtin) {
                this.pixels(g, rx + 14, ry + 7, CROWN_ICON, 0xFFFFE08A);
            } else {
                g.text(this.font, badge, rx + 20 - this.font.width(badge) / 2, ry + 6, 0xFFF3F7FF, false);
            }
            Component name = builtin ? Component.translatable("gui.kingdomsatwar.town.import.royal") : Component.literal(file.name());
            g.text(this.font, this.ellipsize(name.getString(), 150), rx + 42, ry + 2, builtin ? 0xFF7A4A08 : TEXT, false);
            String info = builtin ? Component.translatable("gui.kingdomsatwar.town.import.royal.info").getString()
                    : file.folder() + " · " + (file.bytes() >= 1024 ? (file.bytes() + 512) / 1024 + " KB" : file.bytes() + " B");
            g.text(this.font, this.ellipsize(info, rowW - 108), rx + 42, ry + 11, MUTED, false);
            List<Component> hint = builtin
                    ? List.of(Component.translatable("gui.kingdomsatwar.town.import.read.hint", name).withStyle(ChatFormatting.GOLD),
                            Component.translatable("gui.kingdomsatwar.town.import.royal.hint1").withStyle(ChatFormatting.GRAY),
                            Component.translatable("gui.kingdomsatwar.town.import.royal.hint2").withStyle(ChatFormatting.GRAY),
                            Component.translatable("gui.kingdomsatwar.town.import.royal.hint3").withStyle(ChatFormatting.GRAY))
                    : List.of(Component.translatable("gui.kingdomsatwar.town.import.read.hint", file.name()).withStyle(ChatFormatting.GRAY));
            this.woodButton(g, rx + rowW - 58, ry + 3, 54, 14, Component.translatable("gui.kingdomsatwar.town.import.read"), true, mouseX, mouseY,
                    () -> this.send(TownActions.IMPORT, 0, file.id()), hint);
        }
        if (max > 0) {
            int sx = x0 + CONTENT_W - 6;
            int sh = IMPORT_ROWS * IMPORT_ROW_H - 4;
            g.fill(sx, y, sx + 3, y + sh, 0x40765A34);
            int knob = Math.max(10, sh * IMPORT_ROWS / this.imports.size());
            int ky = y + (sh - knob) * this.importScroll / max;
            g.fill(sx, ky, sx + 3, ky + knob, 0xFF8A6A3E);
        }
    }

    // ---------------------------------------------------------------- Krone

    private void drawCrown(GuiGraphicsExtractor g, int x0, int y0, int mouseX, int mouseY) {
        TownView v = this.view;
        int x = x0 + 6;
        int y = y0 + 4;
        g.text(this.font, Component.translatable("gui.kingdomsatwar.town.crown.title").withStyle(ChatFormatting.BOLD), x, y, TEXT, false);
        y += 13;
        for (FormattedCharSequence line : this.font.split(Component.translatable("gui.kingdomsatwar.town.crown.text"), 206)) {
            g.text(this.font, line, x, y, MUTED, false);
            y += 10;
        }
        y += 4;
        int[] bits = {TownView.CROWN_SEAL, TownView.CROWN_CITY, TownView.CROWN_REPUTATION, TownView.CROWN_HALL, TownView.CROWN_CROWN};
        for (int bit : bits) {
            boolean ok = (v.crown() & bit) != 0;
            g.text(this.font, ok ? "✔" : "✘", x, y, ok ? GOOD : BAD, false);
            g.text(this.font, Component.translatable("gui.kingdomsatwar.town.crown." + Integer.numberOfTrailingZeros(bit)), x + 12, y,
                    ok ? MUTED : TEXT, false);
            y += 12;
        }
        // rechts: die Krone, groß
        int cx = x0 + 250;
        this.itemScaled(g, new ItemStack(ModItems.GEMSTONE_CROWN.get()), cx - 24, y0 + 10, 3.0f);
        if (v.crowned()) {
            Component title = Component.translatable(v.queen() ? "message.kingdomsatwar.crown.queen" : "message.kingdomsatwar.crown.king");
            this.centeredFit(g, Component.translatable("gui.kingdomsatwar.town.crown.done", title).withStyle(ChatFormatting.BOLD), cx, y0 + 64,
                    100, 0xFF8C5F16);
        }
        if (v.isOwner()) {
            g.text(this.font, Component.translatable("gui.kingdomsatwar.town.crown.address"), cx - 46, y0 + 84, MUTED, false);
            this.choice(g, cx - 46, y0 + 96, 44, 16, Component.translatable("message.kingdomsatwar.crown.king"), !v.queen(), mouseX, mouseY,
                    () -> this.send(TownActions.QUEEN, 0, ""));
            this.choice(g, cx + 2, y0 + 96, 44, 16, Component.translatable("message.kingdomsatwar.crown.queen"), v.queen(), mouseX, mouseY,
                    () -> this.send(TownActions.QUEEN, 1, ""));
        }
        if ((v.crown() & TownView.CROWN_DONE) == 0 && (v.crown() & 31) == 31) {
            for (FormattedCharSequence line : this.font.split(Component.translatable("gui.kingdomsatwar.town.crown.ready"), 206)) {
                g.text(this.font, line, x, y + 4, GOOD, false);
                y += 10;
            }
        }
    }

    // =====================================================================================
    // Bausteine
    // =====================================================================================

    /** Ein Gegenstand, verkleinert oder vergrößert ({@code scale} 1 = 16 Pixel). */
    private void itemScaled(GuiGraphicsExtractor g, ItemStack stack, int x, int y, float scale) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(scale, scale);
        g.item(stack, 0, 0);
        g.pose().popMatrix();
    }

    /** Das kleine Bild eines Bürgers (Kopf und Schultern in den Kleidern seines Berufs, tools/entitygen/rulers/truppen_bilder.py); die letzte Gesichtsvariante jedes Berufs ist eine Frau. */
    private void face(GuiGraphicsExtractor g, int x, int y, int size, Profession profession, int variant) {
        Identifier portrait = KingdomsAtWar.id("textures/gui/portrait/" + profession.id() + (variant >= profession.variants() - 1 ? "_f.png" : "_m.png"));
        g.fill(x - 1, y - 1, x + size + 1, y + size + 1, 0xFF5A4126);
        g.blit(RenderPipelines.GUI_TEXTURED, portrait, x, y, 0.0f, 0.0f, size, size, 64, 64, 64, 64);
    }

    /** Ein leicht aufgehelltes Feld mit dünnem Rand. */
    private void card(GuiGraphicsExtractor g, int x, int y, int w, int h, boolean hover) {
        float glow = UiMotion.hover(x, y, w, h, hover);
        g.fill(x, y, x + w, y + h, UiMotion.mix(CARD, CARD_HOVER, glow));
        g.outline(x, y, w, h, UiMotion.mix(CARD_BORDER, 0xFFAE8A52, glow));
    }

    /** Fortschrittsbalken (dunkle Rinne, farbige Füllung mit hellem Glanz oben). */
    private void bar(GuiGraphicsExtractor g, int x, int y, int w, int h, float fraction, int color) {
        g.fill(x, y, x + w, y + h, 0xFF8C7650);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0xFFC9B48A);
        int fw = Math.round((w - 2) * Mth.clamp(fraction, 0.0f, 1.0f));
        if (fw > 0) {
            g.fill(x + 1, y + 1, x + 1 + fw, y + h - 1, color);
            g.fill(x + 1, y + 1, x + 1 + fw, y + 2, (color & 0xFF000000) | (brighten(color) & 0xFFFFFF));
        }
    }

    private static int brighten(int color) {
        int r = Math.min(255, ((color >> 16) & 0xFF) + 50);
        int gr = Math.min(255, ((color >> 8) & 0xFF) + 50);
        int b = Math.min(255, (color & 0xFF) + 50);
        return (r << 16) | (gr << 8) | b;
    }

    /** Ein Betrag als kleine Münzen mit Anzahl (z. B. Gold 1, Silber 4, Bronze 5). */
    void price(GuiGraphicsExtractor g, int x, int y, int amount, int color) {
        int cx = x;
        int rest = Math.max(0, amount);
        boolean any = false;
        for (int i = Coin.values().length - 1; i >= 0; i--) {
            Coin coin = Coin.values()[i];
            int n = rest / coin.value();
            rest -= n * coin.value();
            if (n > 0 || (!any && i == 0)) {
                this.itemScaled(g, new ItemStack(coin.item()), cx, y, 0.625f);
                String s = String.valueOf(n);
                g.text(this.font, s, cx + 11, y + 2, color, false);
                cx += 11 + this.font.width(s) + 4;
                any = true;
            }
        }
    }

    int priceWidth(int amount) {
        int w = 0;
        int rest = Math.max(0, amount);
        boolean any = false;
        for (int i = Coin.values().length - 1; i >= 0; i--) {
            Coin coin = Coin.values()[i];
            int n = rest / coin.value();
            rest -= n * coin.value();
            if (n > 0 || (!any && i == 0)) {
                w += 11 + this.font.width(String.valueOf(n)) + 4;
                any = true;
            }
        }
        return Math.max(0, w - 4);
    }

    /** Text mittig; wird verkleinert, wenn er nicht in {@code maxWidth} passt. */
    private void centeredFit(GuiGraphicsExtractor g, Component text, int cx, int y, int maxWidth, int color) {
        int w = this.font.width(text);
        if (w <= maxWidth) {
            g.text(this.font, text, cx - w / 2, y, color, false);
            return;
        }
        float s = maxWidth / (float) w;
        g.pose().pushMatrix();
        g.pose().translate(cx - maxWidth / 2.0f, y + (1.0f - s) * 4.0f);
        g.pose().scale(s, s);
        g.text(this.font, text, 0, 0, color, false);
        g.pose().popMatrix();
    }

    /** Eine Zeile, die höchstens {@code width} breit wird: sonst etwas kleiner, notfalls gekürzt („…“). */
    private void fitted(GuiGraphicsExtractor g, Component text, int x, int y, int width, int color) {
        int w = this.font.width(text);
        if (w <= width) {
            g.text(this.font, text, x, y, color, false);
            return;
        }
        float scale = Math.max(0.8f, width / (float) w);
        g.pose().pushMatrix();
        g.pose().translate(x, y + 4.0f * (1.0f - scale));
        g.pose().scale(scale, scale);
        if (w * scale <= width) {
            g.text(this.font, text, 0, 0, color, false);
        } else {
            g.text(this.font, Component.literal(this.ellipsize(text.getString(), Math.round(width / scale))).withStyle(text.getStyle()), 0, 0, color,
                    false);
        }
        g.pose().popMatrix();
    }

    /** Eine kleine Zeile (drei Viertel der Größe; passt sie nicht in {@code width}, noch etwas kleiner, notfalls gekürzt). */
    private void small(GuiGraphicsExtractor g, Component text, int x, int y, int width, int color) {
        int w = Math.max(1, this.font.width(text));
        float scale = Mth.clamp(width / (float) w, 0.62f, 0.75f);
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(scale, scale);
        g.text(this.font, this.ellipsize(text.getString(), Math.round(width / scale)), 0, 0, color, false);
        g.pose().popMatrix();
    }

    /** Text mit Zeilenumbruch; gibt die Zeile unter dem Text zurück. */
    private int wrapped(GuiGraphicsExtractor g, Component text, int x, int y, int width, int color) {
        for (FormattedCharSequence line : this.font.split(text, width)) {
            g.text(this.font, line, x, y, color, false);
            y += 10;
        }
        return y;
    }

    private String ellipsize(String text, int maxWidth) {
        if (this.font.width(text) <= maxWidth) {
            return text;
        }
        return this.font.plainSubstrByWidth(text, maxWidth - this.font.width("…")) + "…";
    }

    /** Hölzerner Knopf (dunkles Holz, beim Darüberfahren mit Goldrand). */
    private void woodButton(GuiGraphicsExtractor g, int x, int y, int w, int h, Component label, boolean active, int mouseX, int mouseY,
            Runnable action, @Nullable List<Component> tooltip) {
        boolean hover = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
        // unter der Maus blendet der Knopf weich über (seit 1.12)
        float glow = UiMotion.hover(x, y, w, h, active && hover);
        g.fill(x, y, x + w, y + h, UiMotion.mix(0xFF2E1D10, 0xFFE0B04A, glow));
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, !active ? 0xFF8C826E : UiMotion.mix(0xFF74492A, 0xFF8E6038, glow));
        g.fill(x + 1, y + 1, x + w - 1, y + 2, !active ? 0xFFA49A86 : UiMotion.mix(0xFFA4744A, 0xFFC09060, glow));
        g.fill(x + 1, y + h - 2, x + w - 1, y + h - 1, !active ? 0xFF6E6656 : 0xFF4A2E18);
        int tw = this.font.width(label);
        int color = active ? UiMotion.mix(0xFFF3E6C4, 0xFFFFF4D6, glow) : 0xFFD5CCB6;
        if (tw > w - 4) {
            this.centeredFit(g, label, x + w / 2, y + (h - 8) / 2, w - 4, color);
        } else {
            g.text(this.font, label, x + (w - tw) / 2, y + (h - 8) / 2, color, active);
        }
        this.hotspots.add(new Hotspot(x, y, w, h, active, action));
        if (hover && tooltip != null && !tooltip.isEmpty()) {
            g.setComponentTooltipForNextFrame(this.font, tooltip, mouseX, mouseY);
        }
    }

    /** Auswahlknopf: der gewählte leuchtet golden, der andere ist ein gewöhnlicher Holzknopf. */
    private void choice(GuiGraphicsExtractor g, int x, int y, int w, int h, Component label, boolean selected, int mouseX, int mouseY,
            Runnable action) {
        if (!selected) {
            this.woodButton(g, x, y, w, h, label, true, mouseX, mouseY, action, null);
            return;
        }
        g.fill(x, y, x + w, y + h, 0xFF8C5F16);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0xFFE8BD52);
        g.fill(x + 1, y + 1, x + w - 1, y + 2, 0xFFF7DC80);
        g.fill(x + 1, y + h - 2, x + w - 1, y + h - 1, 0xFFC8932C);
        int tw = this.font.width(label);
        g.text(this.font, label, x + (w - tw) / 2, y + (h - 8) / 2, 0xFF3B2611, false);
    }

    private void smallButton(GuiGraphicsExtractor g, int x, int y, int w, int h, Component label, boolean active, int mouseX, int mouseY,
            Runnable action, @Nullable List<Component> tooltip) {
        this.woodButton(g, x, y, w, h, label, active, mouseX, mouseY, action, tooltip);
    }
}
