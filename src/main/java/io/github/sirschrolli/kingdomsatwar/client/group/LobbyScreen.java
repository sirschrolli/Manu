package io.github.sirschrolli.kingdomsatwar.client.group;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.hero.HeroButton;
import io.github.sirschrolli.kingdomsatwar.client.hero.HeroGui;
import io.github.sirschrolli.kingdomsatwar.network.LobbyActionPayload.Action;
import io.github.sirschrolli.kingdomsatwar.network.LobbyPayload;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.ARGB;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringUtil;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;

/**
 * Der Warteraum (seit 1.0 Beta 17): Alle, die da sind, stehen am Lagerfeuer; wer bereit ist, reckt sein Schwert in die Höhe. Darunter links,
 * wie Freunde dazukommen, und der Chat (Taste T oder ein Klick ins Feld), rechts die Knöpfe: „Bereit“ – oder für den Gastgeber „Gemeinsam
 * starten“, das freundlich nachfragt, wenn noch jemand fehlt. Esc führt ins Pausenmenü, und von dort geht es von selbst hierher zurück.
 * Ist der Start gedrückt, zählt es über dem Feuer herunter: drei, zwei, eins.
 */
public final class LobbyScreen extends Screen {
    private static final Identifier STAGE = KingdomsAtWar.id("textures/gui/start/lobby.png");
    private static final Identifier TICK = KingdomsAtWar.id("lobby/tick");
    private static final Identifier WAIT = KingdomsAtWar.id("lobby/wait");
    private static final Identifier CROWN = GroupClient.sprite("crown");
    private static final int WIDTH = 408;
    private static final int HEIGHT = 234;
    private static final int STAGE_X = 12;
    private static final int STAGE_Y = 32;
    private static final int STAGE_W = 384;
    private static final int STAGE_H = 102;
    /** Halber Platz fürs Feuer in der Mitte. */
    private static final int GAP = 25;
    private static final int LEFT_W = 216;
    private static final int RIGHT_X = 238;
    private static final int RIGHT_W = 158;
    private static final int CHAT_Y = 159;
    private static final int CHAT_LINES = 6;
    private static final int INPUT_Y = 211;
    /** So viele Figuren stehen am Feuer; sind es mehr, steht ihre Zahl daneben. */
    private static final int SHOWN = 8;
    /** Kleiner wird die Schrift der Namen nicht. */
    private static final float SMALLEST_NAME = 0.6f;
    /** So lange (Millisekunden) gilt die Nachfrage „Trotzdem starten?“. */
    private static final long SURE_MS = 6000L;

    private int left;
    private int top;
    private float fit = 1.0f;
    private String structure = "";
    private final Map<UUID, LobbyFigure> figures = new HashMap<>();
    /** Seit wann jemand bereit ist (für den Hüpfer). */
    private final Map<UUID, Long> readySince = new HashMap<>();
    private @Nullable EditBox input;
    private long swallowUntil;
    private long sureUntil;
    private long copiedAt = -10_000L;
    private List<FormattedCharSequence> chat = List.of();
    private int chatVersion = -1;
    private int chatScroll;
    /** Ticks bis zum nächsten Knistern des Feuers. */
    private int crackle = 10;

    public LobbyScreen() {
        super(Component.translatable("gui.kingdomsatwar.lobby.title"));
    }

    /** Die Welt läuft weiter (und der Countdown mit ihr). */
    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    private static LobbyPayload lobby() {
        return LobbyClient.lobby();
    }

    private static boolean everyoneReady() {
        return lobby().players().stream().allMatch(LobbyPayload.Entry::ready);
    }

    // =====================================================================================
    // Aufbau
    // =====================================================================================

    @Override
    protected void init() {
        this.fit = HeroGui.fit(WIDTH + 4, HEIGHT + 4);
        this.left = (Mth.floor(this.width / this.fit) - WIDTH) / 2;
        this.top = (Mth.floor(this.height / this.fit) - HEIGHT) / 2;
        this.structure = this.structure();
        LobbyPayload lobby = lobby();
        boolean hosts = LobbyClient.hosts();
        boolean calm = lobby.countdown() < 0;
        int x = this.left + RIGHT_X;
        int y = this.top + 151;
        if (hosts) {
            boolean sure = Util.getMillis() < this.sureUntil;
            HeroButton start = HeroButton.small(x, y, RIGHT_W, 21,
                    Component.translatable(sure ? "gui.kingdomsatwar.lobby.start.sure" : "gui.kingdomsatwar.lobby.start"), button -> this.start());
            start.active = calm;
            this.addRenderableWidget(start);
        } else {
            boolean ready = LobbyClient.ready();
            HeroButton button = HeroButton.small(x, y, RIGHT_W, 21,
                    Component.translatable(ready ? "gui.kingdomsatwar.lobby.unready" : "gui.kingdomsatwar.lobby.ready"),
                    pressed -> LobbyClient.send(Action.READY, !LobbyClient.ready()));
            button.active = calm;
            this.addRenderableWidget(button);
        }
        LobbyCheck intro = new LobbyCheck(x + 2, y + 25, Component.translatable("gui.kingdomsatwar.lobby.intro"), lobby.intro(),
                on -> LobbyClient.send(Action.INTRO, on));
        intro.active = hosts && calm;
        if (!hosts) {
            intro.setTooltip(Tooltip.create(Component.translatable("gui.kingdomsatwar.lobby.intro.host")));
        }
        this.addRenderableWidget(intro);
        boolean server = lobby.world().isEmpty();
        if (hosts) {
            // auf einem eigenen Server kommen Freunde über die Adresse – dort gibt es nichts einzuladen
            HeroButton invite = HeroButton.small(x, y + 38, RIGHT_W, 16,
                    Component.translatable(server ? "gui.kingdomsatwar.lobby.menu" : "gui.kingdomsatwar.lobby.invite"), button -> this.menu());
            if (!server) {
                invite.setTooltip(Tooltip.create(Component.translatable("gui.kingdomsatwar.lobby.invite.hint")));
            }
            invite.active = calm;
            this.addRenderableWidget(invite);
            boolean company = lobby.players().size() > 1;
            HeroButton alone = HeroButton.small(x, y + 56, RIGHT_W, 16,
                    Component.translatable(server ? "gui.kingdomsatwar.lobby.go" : "gui.kingdomsatwar.lobby.alone"),
                    button -> LobbyClient.send(Action.ALONE, false));
            alone.setTooltip(Tooltip.create(Component.translatable(company ? "gui.kingdomsatwar.lobby.alone.company"
                    : server ? "gui.kingdomsatwar.lobby.go.hint" : "gui.kingdomsatwar.lobby.alone.hint")));
            alone.active = calm && !company;
            this.addRenderableWidget(alone);
        } else {
            this.addRenderableWidget(HeroButton.small(x, y + 38, RIGHT_W, 16, Component.translatable("gui.kingdomsatwar.lobby.menu"), button -> this.menu()));
            if (server) {
                // auf einem eigenen Server hängt man nicht an einem Gastgeber, der gerade Kaffee kocht
                HeroButton go = HeroButton.small(x, y + 56, RIGHT_W, 16, Component.translatable("gui.kingdomsatwar.lobby.go"),
                        button -> LobbyClient.send(Action.ALONE, false));
                go.setTooltip(Tooltip.create(Component.translatable("gui.kingdomsatwar.lobby.go.hint")));
                go.active = calm;
                this.addRenderableWidget(go);
            }
        }
        if (this.input == null) {
            this.input = new EditBox(this.font, 0, 0, LEFT_W - 12, 10, Component.translatable("gui.kingdomsatwar.lobby.write"));
            this.input.setBordered(false);
            this.input.setMaxLength(256);
            this.input.setTextColor(HeroGui.TEXT);
            this.input.setHint(Component.translatable("gui.kingdomsatwar.lobby.write").withStyle(ChatFormatting.ITALIC).withColor(0x6E6880));
        }
        this.input.setX(this.left + STAGE_X + 6);
        this.input.setY(this.top + INPUT_Y + 3);
        this.addRenderableWidget(this.input);
    }

    /** Woran man sieht, dass die Knöpfe neu gesetzt werden müssen. */
    private String structure() {
        LobbyPayload lobby = lobby();
        return lobby.host() + "/" + LobbyClient.ready() + "/" + lobby.intro() + "/" + (lobby.countdown() >= 0) + "/" + (lobby.players().size() > 1) + "/"
                + (Util.getMillis() < this.sureUntil);
    }

    /** Vom Server kam ein neuer Stand. */
    void changed() {
        if (everyoneReady()) {
            this.sureUntil = 0L;
        }
        this.refresh();
    }

    private void refresh() {
        if (!this.structure().equals(this.structure)) {
            boolean typing = this.input != null && this.input.isFocused();
            this.rebuildWidgets();
            if (typing) {
                this.setFocused(this.input);   // wer gerade schreibt, schreibt weiter
            }
        }
    }

    @Override
    public void tick() {
        this.refresh();
        // das Feuer knistert leise vor sich hin
        if (--this.crackle <= 0 && this.minecraft.player != null) {
            RandomSource random = this.minecraft.player.getRandom();
            this.crackle = Mth.randomBetweenInclusive(random, 25, 60);
            this.minecraft.getSoundManager().play(SimpleSoundInstance.forLocalAmbience(SoundEvents.CAMPFIRE_CRACKLE, 0.7f + random.nextFloat() * 0.5f, 0.35f));
        }
    }

    private void start() {
        if (everyoneReady() || Util.getMillis() < this.sureUntil) {
            this.sureUntil = 0L;
            LobbyClient.send(Action.START, true);
        } else {
            this.sureUntil = Util.getMillis() + SURE_MS;
            this.refresh();
        }
    }

    /** Das Pausenmenü (dort sitzt auch Essentials Einladung); danach öffnet sich der Warteraum von selbst wieder. */
    private void menu() {
        this.minecraft.gui.setScreen(new PauseScreen(true));
    }

    // =====================================================================================
    // Zeichnen
    // =====================================================================================

    private int virtual(double screen) {
        return Mth.floor(screen / this.fit);
    }

    private int real(double window) {
        return Mth.floor(window * this.fit);
    }

    private MouseButtonEvent virtual(MouseButtonEvent event) {
        return this.fit >= 1.0f ? event : new MouseButtonEvent(event.x() / this.fit, event.y() / this.fit, event.buttonInfo());
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractBackground(g, mouseX, mouseY, a);
        g.pose().pushMatrix();
        g.pose().scale(this.fit, this.fit);
        g.blitSprite(RenderPipelines.GUI_TEXTURED, HeroGui.PANEL, this.left, this.top, WIDTH, HEIGHT);
        g.fillGradient(this.left + 10, this.top + 10, this.left + WIDTH - 10, this.top + 32, 0x1AE2B24A, 0x00E2B24A);
        int sx = this.left + STAGE_X;
        int sy = this.top + STAGE_Y;
        g.fill(sx - 1, sy - 1, sx + STAGE_W + 1, sy + STAGE_H + 1, 0xFF7A521E);
        g.blit(RenderPipelines.GUI_TEXTURED, STAGE, sx, sy, 0.0f, 0.0f, STAGE_W, STAGE_H, STAGE_W, STAGE_H);
        // Chat und Eingabe liegen vertieft
        g.blitSprite(RenderPipelines.GUI_TEXTURED, HeroGui.INSET, sx, this.top + CHAT_Y, LEFT_W, CHAT_LINES * 8 + 3);
        g.blitSprite(RenderPipelines.GUI_TEXTURED, HeroGui.INSET, sx, this.top + INPUT_Y - 1, LEFT_W, 13);
        g.pose().popMatrix();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int realX, int realY, float a) {
        int mouseX = this.virtual(realX);
        int mouseY = this.virtual(realY);
        float time = HeroGui.seconds();
        g.pose().pushMatrix();
        g.pose().scale(this.fit, this.fit);
        this.header(g);
        this.stage(g, time);
        this.howToJoin(g, mouseX, mouseY);
        this.messages(g);
        this.status(g);
        super.extractRenderState(g, mouseX, mouseY, a);
        if (LobbyClient.countdown() >= 0.0f) {
            this.countdown(g, LobbyClient.countdown(), time);
        }
        if (this.fit < 1.0f) {
            g.extractDeferredElements(mouseX, mouseY, a);
        }
        g.pose().popMatrix();
        // zum Schluss wird alles schwarz: So beginnt das Intro
        float left = LobbyClient.countdown();
        if (left >= 0.0f && left < 0.4f && lobby().intro()) {
            g.fill(0, 0, this.width, this.height, ARGB.black(1.0f - left / 0.4f));
        }
    }

    /** „WARTERAUM“ in kleinen Lettern zwischen goldenen Linien, darunter der Name der Welt. */
    private void header(GuiGraphicsExtractor g) {
        float cx = this.left + WIDTH / 2.0f;
        StringBuilder spaced = new StringBuilder();
        this.title.getString().toUpperCase(java.util.Locale.ROOT).codePoints().forEach(c -> spaced.appendCodePoint(c).append(' '));
        Component small = Component.literal(spaced.toString().strip());
        float half = this.font.width(small) * 0.35f + 7.0f;
        int y = this.top + 9;
        for (int side = -1; side <= 1; side += 2) {
            for (int i = 0; i < 60; i++) {
                int x = Math.round(cx + side * (half + i));
                g.fill(x, y + 2, x + 1, y + 3, ARGB.color(Math.round(220 * (1.0f - i / 60.0f)), 0xE2B24A));
            }
            int x = Math.round(cx + side * half);
            g.fill(x - 1, y + 1, x + 2, y + 4, 0xFFFFE7A0);
        }
        HeroGui.centered(g, this.font, small, cx, y, HeroGui.GOLD_DARK, 0.7f);
        String world = this.font.plainSubstrByWidth(LobbyClient.world(), 280);
        HeroGui.centered(g, this.font, Component.literal(world), cx, y + 9, HeroGui.TEXT, 1.2f);
    }

    /** Alle am Feuer: abwechselnd links und rechts davon, die Ersten ihm am nächsten. */
    private void stage(GuiGraphicsExtractor g, float time) {
        List<LobbyPayload.Entry> players = lobby().players();
        int shown = Math.min(SHOWN, players.size());
        int sx = this.left + STAGE_X;
        int sy = this.top + STAGE_Y;
        float middle = sx + STAGE_W / 2.0f;
        g.enableScissor(sx, sy, sx + STAGE_W, sy + STAGE_H);
        LobbyFire.draw(g, middle, sy + 79.0f, 1.15f, time);
        // die Hinteren zuerst, damit die Vorderen davor stehen
        for (int i = shown - 1; i >= 0; i--) {
            this.player(g, players.get(i), i, shown, middle, sy, time);
        }
        g.disableScissor();
        // im Nachthimmel: dass man hier in Ruhe warten kann (auf einem eigenen Server läuft die Zeit weiter, sobald einer schon losgezogen ist)
        if (LobbyClient.countdown() < 0.0f) {
            Component calm = Component.translatable(lobby().world().isEmpty() ? "gui.kingdomsatwar.lobby.safe.server" : "gui.kingdomsatwar.lobby.safe");
            HeroGui.shade(g, middle, sy + 6.5f, this.font.width(calm) * 0.65f + 40.0f, 18.0f, 0.6f);
            HeroGui.centered(g, this.font, calm, middle, sy + 4.0f, 0xFFCFC5DE, 0.65f);
        }
        if (players.size() > SHOWN) {
            Component more = Component.translatable("gui.kingdomsatwar.lobby.more", players.size() - SHOWN);
            GroupHud.small(g, this.font, more, sx + STAGE_W - 5 - this.font.width(more) * 0.75f, sy + 4, 0.75f, HeroGui.GOLD);
        }
    }

    private void player(GuiGraphicsExtractor g, LobbyPayload.Entry entry, int index, int count, float middle, int sy, float time) {
        int side = index % 2 == 0 ? -1 : 1;
        int step = index / 2;
        int beside = (count + (side < 0 ? 1 : 0)) / 2;
        float column = Math.min(58.0f, (STAGE_W / 2.0f - GAP) / Math.max(1, beside));
        float cx = middle + side * (GAP + column * (step + 0.5f));
        float feet = sy + 81.0f - step * 1.8f;
        float size = 29.0f - step * 0.8f;
        boolean ready = entry.ready() || lobby().countdown() >= 0;
        if (entry.ready()) {
            this.readySince.putIfAbsent(entry.id(), Util.getMillis());
        } else {
            this.readySince.remove(entry.id());
        }
        Long since = this.readySince.get(entry.id());
        float hop = 0.0f;
        if (since != null) {
            float t = (Util.getMillis() - since) / 380.0f;
            hop = t < 1.0f ? 0.32f * Mth.sin(t * Mth.PI) : 0.0f;
            HeroGui.lightRect(g, HeroGui.GLOW, cx, feet - 24.0f, 50.0f, 84.0f, HeroGui.GOLD, 0.26f + 0.05f * Mth.sin(time * 2.6f + index));
        }
        HeroGui.shade(g, cx, feet - 1.0f, size * 1.25f, 7.0f, 0.75f);
        LobbyFigure figure = this.figures.get(entry.id());
        if ((figure == null || !figure.belongsTo(this.minecraft.level)) && this.minecraft.level != null) {
            figure = new LobbyFigure(this.minecraft.level, entry.id(), entry.name(), 10 + index);
            this.figures.put(entry.id(), figure);
        }
        if (figure != null) {
            float w = Math.min(column * 1.15f, size * 1.8f);
            float h = size * 2.6f;
            figure.draw(g, this.real(cx - w / 2.0f), this.real(feet - h), this.real(cx + w / 2.0f), this.real(feet), size * this.fit,
                    -side * (14.0f + 7.0f * step), ready, hop, time);
        }

        // Name (der Gastgeber mit Krone) und darunter, ob er bereit ist
        boolean own = this.minecraft.player != null && entry.id().equals(this.minecraft.player.getUUID());
        boolean host = entry.id().equals(lobby().host());
        float crown = host ? 9.0f : 0.0f;
        float room = column - 3.0f - crown;
        // lange Namen werden erst kleiner und dann gekürzt – aber nie so klein, dass man sie nicht mehr lesen kann
        String called = entry.name();
        if (this.font.width(called) * SMALLEST_NAME > room) {
            called = this.font.plainSubstrByWidth(called, Math.round(room / SMALLEST_NAME) - this.font.width("…")) + "…";
        }
        Component name = Component.literal(called);
        float scale = Math.min(0.75f, room / Math.max(1, this.font.width(name)));
        float wide = this.font.width(name) * scale + crown;
        float nx = cx - wide / 2.0f;
        float ny = sy + 84.5f;
        if (host) {
            g.pose().pushMatrix();
            g.pose().translate(nx, ny - 0.5f);
            g.pose().scale(0.8f, 0.8f);
            g.blitSprite(RenderPipelines.GUI_TEXTURED, CROWN, 0, 0, 9, 7);
            g.pose().popMatrix();
        }
        GroupHud.small(g, this.font, name, nx + crown, ny + (0.75f - scale) * 4.0f, scale, own ? 0xFFFFE7A0 : HeroGui.TEXT);
        Component state = Component.translatable(host ? "gui.kingdomsatwar.lobby.host" : entry.ready() ? "gui.kingdomsatwar.lobby.is_ready"
                : column < 48.0f ? "gui.kingdomsatwar.lobby.is_waiting.short" : "gui.kingdomsatwar.lobby.is_waiting");
        float small = Math.min(0.62f, (column - 12.0f) / Math.max(1, this.font.width(state)));
        float stateWide = this.font.width(state) * small + 8.0f;
        float px = cx - stateWide / 2.0f;
        g.pose().pushMatrix();
        g.pose().translate(px, sy + 92.5f);
        g.pose().scale(0.8f, 0.8f);
        g.blitSprite(RenderPipelines.GUI_TEXTURED, entry.ready() ? TICK : WAIT, 0, 0, 8, 8);
        g.pose().popMatrix();
        int color = host ? HeroGui.GOLD : entry.ready() ? HeroGui.GOOD : ARGB.color(170 + Math.round(60.0f * Mth.sin(time * 3.0f + index)), 0xB9AFCB);
        GroupHud.small(g, this.font, state, px + 8.0f, sy + 93.5f, small, color);
    }

    // ------------------------------------------------------------------------------------- unten links

    /** Die Adresse, unter der man direkt dazukommt (leer: gibt es nicht). */
    private String address() {
        LobbyPayload lobby = lobby();
        if (lobby.world().isEmpty()) {
            ServerData server = this.minecraft.getCurrentServer();
            return server == null ? "" : server.ip;
        }
        return lobby.port() <= 0 || lobby.address().isEmpty() ? "" : lobby.address() + ":" + lobby.port();
    }

    private void howToJoin(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        LobbyPayload lobby = lobby();
        int x = this.left + STAGE_X + 1;
        int y = this.top + 139;
        boolean server = lobby.world().isEmpty();
        String key = server ? "join.server" : lobby.port() > 0 ? "join.lan" : lobby.failed() ? "join.failed" : "join.opening";
        Component first = Component.translatable("gui.kingdomsatwar.lobby." + key);
        this.fitted(g, first, x, y, LEFT_W - 2, 0.75f, lobby.failed() && lobby.port() <= 0 ? 0xFFFF9A6A : 0xFFCFC5DE);
        String address = this.address();
        if (!address.isEmpty()) {
            boolean copied = Util.getMillis() - this.copiedAt < 1800L;
            boolean hover = this.overAddress(mouseX, mouseY);
            Component second = copied ? Component.translatable("gui.kingdomsatwar.lobby.copied").withStyle(ChatFormatting.GREEN)
                    : Component.translatable(server ? "gui.kingdomsatwar.lobby.address.server" : "gui.kingdomsatwar.lobby.address",
                            Component.literal(address).withColor(hover ? 0xFFFFE7A0 : HeroGui.GOLD));
            this.fitted(g, second, x, y + 9, LEFT_W - 2, 0.75f, 0xFFCFC5DE);
            if (hover && !copied) {
                g.setTooltipForNextFrame(this.font, Component.translatable("gui.kingdomsatwar.lobby.copy"), mouseX, mouseY);
            }
        } else if (lobby.failed() && lobby.port() <= 0) {
            this.fitted(g, Component.translatable("gui.kingdomsatwar.lobby.join.failed.hint"), x, y + 9, LEFT_W - 2, 0.75f, 0xFFCFC5DE);
        }
    }

    /** Eine Zeile, die zur Not kleiner wird, statt über den Rand zu laufen. */
    private void fitted(GuiGraphicsExtractor g, Component text, float x, float y, float width, float scale, int color) {
        float s = Math.min(scale, width / Math.max(1, this.font.width(text)));
        GroupHud.small(g, this.font, text, x, y + (scale - s) * 4.0f, s, color);
    }

    private boolean overAddress(int mouseX, int mouseY) {
        return !this.address().isEmpty() && mouseX >= this.left + STAGE_X && mouseX < this.left + STAGE_X + LEFT_W && mouseY >= this.top + 147
                && mouseY < this.top + 157;
    }

    private void messages(GuiGraphicsExtractor g) {
        if (this.chatVersion != LobbyClient.chatVersion()) {
            this.chatVersion = LobbyClient.chatVersion();
            List<FormattedCharSequence> lines = new ArrayList<>();
            for (Component message : LobbyClient.chat()) {
                lines.addAll(this.font.split(message, Math.round((LEFT_W - 12) / 0.75f)));
            }
            this.chat = lines;
        }
        int x = this.left + STAGE_X + 5;
        int y = this.top + CHAT_Y + 3;
        if (this.chat.isEmpty()) {
            GroupHud.small(g, this.font, Component.translatable("gui.kingdomsatwar.lobby.quiet").withStyle(ChatFormatting.ITALIC), x, y, 0.75f, 0xFF6E6880);
            return;
        }
        int most = Math.max(0, this.chat.size() - CHAT_LINES);
        this.chatScroll = Mth.clamp(this.chatScroll, 0, most);
        int from = most - this.chatScroll;
        for (int i = from; i < Math.min(this.chat.size(), from + CHAT_LINES); i++) {
            g.pose().pushMatrix();
            g.pose().translate(x, y + (i - from) * 8);
            g.pose().scale(0.75f, 0.75f);
            g.text(this.font, this.chat.get(i), 0, 0, HeroGui.TEXT, true);
            g.pose().popMatrix();
        }
        if (most > 0) {
            int track = CHAT_LINES * 8 - 3;
            int bar = Math.max(6, track * CHAT_LINES / this.chat.size());
            int at = (track - bar) * from / most;
            int bx = this.left + STAGE_X + LEFT_W - 4;
            g.fill(bx, y, bx + 1, y + track, 0x30F2C14E);
            g.fill(bx, y + at, bx + 1, y + at + bar, 0xB0F2C14E);
        }
    }

    // ------------------------------------------------------------------------------------- unten rechts

    /** Über dem großen Knopf, wie viele bereit sind (sind es alle, leuchtet er). */
    private void status(GuiGraphicsExtractor g) {
        LobbyPayload lobby = lobby();
        int count = lobby.players().size();
        int ready = (int) lobby.players().stream().filter(LobbyPayload.Entry::ready).count();
        boolean all = ready == count;
        boolean sure = Util.getMillis() < this.sureUntil;
        Component text = sure ? Component.translatable("gui.kingdomsatwar.lobby.not_all", count - ready)
                : count == 1 ? Component.translatable("gui.kingdomsatwar.lobby.alone_here")
                : all ? Component.translatable("gui.kingdomsatwar.lobby.all_ready") : Component.translatable("gui.kingdomsatwar.lobby.count", ready, count);
        int x = this.left + RIGHT_X;
        this.fitted(g, text, x + 1, this.top + 140.5f, RIGHT_W - 2, 0.85f, sure ? 0xFFFFB45A : all && count > 1 ? HeroGui.GOOD : 0xFFCFC5DE);
        if (all && count > 1 && LobbyClient.hosts() && lobby.countdown() < 0) {
            HeroGui.lightRect(g, HeroGui.GLOW, x + RIGHT_W / 2.0f, this.top + 161.5f, RIGHT_W * 1.5f, 62.0f, HeroGui.GOLD,
                    0.32f + 0.14f * Mth.sin(HeroGui.seconds() * 3.4f));
        }
    }

    // ------------------------------------------------------------------------------------- drei, zwei, eins

    private void countdown(GuiGraphicsExtractor g, float left, float time) {
        int sx = this.left + STAGE_X;
        int sy = this.top + STAGE_Y;
        float cx = sx + STAGE_W / 2.0f;
        float cy = sy + 47.0f;
        int number = Math.max(1, Mth.ceil(left));
        float passed = number - left;     // 0 bis 1 innerhalb einer Zahl
        g.fill(sx, sy, sx + STAGE_W, sy + STAGE_H, 0x60080510);
        HeroGui.shade(g, cx, cy, 190.0f, 130.0f, 0.75f);
        HeroGui.light(g, HeroGui.RAYS, cx, cy, 190.0f, time * 0.6f, HeroGui.GOLD, 0.45f);
        HeroGui.light(g, HeroGui.GLOW, cx, cy, 130.0f, 0.0f, 0xFFFFB84A, 0.55f * (1.0f - 0.5f * passed));
        HeroGui.light(g, HeroGui.RING, cx, cy, 40.0f + 150.0f * HeroGui.easeOutCubic(passed), 0.0f, 0xFFFFE7A0, 0.8f * (1.0f - passed));
        float pop = 5.6f * (1.0f + 0.7f * (1.0f - HeroGui.easeOutBack(Math.min(1.0f, passed / 0.28f))));
        int alpha = Math.round(255.0f * Math.min(1.0f, passed / 0.08f));
        String text = String.valueOf(number);
        g.pose().pushMatrix();
        g.pose().translate(cx, cy);
        g.pose().scale(pop, pop);
        g.pose().translate(-this.font.width(text) / 2.0f + 0.5f, -3.5f);
        g.text(this.font, text, 1, 1, ARGB.color(alpha, 0x3A1E08), false);
        g.text(this.font, text, 0, 0, ARGB.color(alpha, 0xFFE28A), false);
        g.pose().popMatrix();
        // im Himmel, damit es niemandes Namen verdeckt
        HeroGui.centered(g, this.font, Component.translatable("gui.kingdomsatwar.lobby.soon"), cx, sy + 5.0f, 0xFFFFE7A0, 0.9f);
    }

    // =====================================================================================
    // Bedienen
    // =====================================================================================

    @Override
    public boolean mouseClicked(MouseButtonEvent real, boolean doubleClick) {
        MouseButtonEvent event = this.virtual(real);
        if (this.overAddress(Mth.floor(event.x()), Mth.floor(event.y()))) {
            this.minecraft.keyboardHandler.setClipboard(this.address());
            this.copiedAt = Util.getMillis();
            this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0f));
            return true;
        }
        if (super.mouseClicked(event, doubleClick)) {
            return true;
        }
        this.setFocused(null);
        return false;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        return super.mouseReleased(this.virtual(event));
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        this.chatScroll = Math.max(0, this.chatScroll + (int) Math.signum(scrollY));
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        boolean typing = this.input != null && this.input.isFocused();
        if (event.isEscape()) {
            if (typing) {
                this.setFocused(null);
            } else {
                this.menu();
            }
            return true;
        }
        if (typing && event.isConfirmation()) {
            this.say();
            return true;
        }
        boolean command = !typing && this.minecraft.options.keyCommand.matches(event);
        if (this.input != null && (command || !typing && this.minecraft.options.keyChat.matches(event))) {
            this.setFocused(this.input);
            if (command) {
                this.input.setValue("/");
            }
            this.swallowUntil = Util.getMillis() + 90L;   // das Zeichen der Taste selbst gehört nicht (noch einmal) ins Feld
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        if (Util.getMillis() < this.swallowUntil) {
            this.swallowUntil = 0L;
            return true;
        }
        return super.charTyped(event);
    }

    private void say() {
        if (this.input == null || this.minecraft.player == null) {
            return;
        }
        String text = StringUtil.trimChatMessage(this.input.getValue().strip().replaceAll("\\s+", " "));
        this.input.setValue("");
        this.chatScroll = 0;
        if (text.isEmpty()) {
            return;
        }
        this.minecraft.gui.hud.getChat().addRecentChat(text);
        if (text.startsWith("/")) {
            this.minecraft.player.connection.sendCommand(text.substring(1));
        } else {
            this.minecraft.player.connection.sendChat(text);
        }
    }

    /** Für die Vorführung und die Zwei-Spieler-Probe: drückt „Gemeinsam starten“. */
    public void pressStart() {
        this.start();
    }
}
