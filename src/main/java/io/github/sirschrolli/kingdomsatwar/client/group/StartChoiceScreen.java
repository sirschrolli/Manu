package io.github.sirschrolli.kingdomsatwar.client.group;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.gui.UiMotion;
import io.github.sirschrolli.kingdomsatwar.client.hero.HeroGui;
import io.github.sirschrolli.kingdomsatwar.network.LobbyActionPayload.Action;
import io.github.sirschrolli.kingdomsatwar.network.LobbyPayload.Phase;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Die Frage beim Betreten der eigenen Welt (seit 1.0 Beta 18): allein oder gemeinsam? Zwei große Karten – links steht man selbst auf dem
 * Hügel vor der Burg, rechts mit Freunden am Lagerfeuer. Man muss wählen: Esc schließt nichts, und im Einzelspieler steht das Spiel, bis die
 * Antwort da ist. „Für diese Welt merken“ erspart die Frage beim nächsten Mal (im Gruppenfenster lässt es sich wieder ändern).
 *
 * <p>Auf einem eigenen Server fragt dasselbe Fenster den ersten Spieler: sofort loslegen oder auf Freunde warten?
 */
public final class StartChoiceScreen extends Screen {
    private static final Identifier LOGO = KingdomsAtWar.id("textures/gui/intro_title.png");
    private static final int LOGO_W = 520;
    private static final int LOGO_H = 140;
    private static final Identifier SCENE_ALONE = KingdomsAtWar.id("textures/gui/start/alone.png");
    private static final Identifier SCENE_TOGETHER = KingdomsAtWar.id("textures/gui/start/together.png");
    private static final int WIDTH = 392;
    private static final int HEIGHT = 222;
    private static final int CARD_W = 188;
    private static final int CARD_H = 134;
    private static final int CARD_Y = 66;
    private static final int SCENE_W = 168;
    private static final int SCENE_H = 78;

    private final boolean server;
    private int left;
    private int top;
    private float fit = 1.0f;
    private long openedAt;
    private boolean remember;
    /** Gewählt: Jetzt richtet der Server alles ein, dann schließt sich das Fenster. */
    private boolean answered;
    private LobbyFigure me;
    private final LobbyFigure[] friends = new LobbyFigure[3];

    public StartChoiceScreen() {
        super(Component.translatable("gui.kingdomsatwar.start.title"));
        this.server = LobbyClient.lobby().phase() == Phase.ASK_SERVER;
    }

    @Override
    public boolean isPauseScreen() {
        return true;
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    private String key(String name) {
        return "gui.kingdomsatwar.start." + (this.server ? "server." : "") + name;
    }

    @Override
    protected void init() {
        this.fit = HeroGui.fit(WIDTH + 4, HEIGHT + 4);
        this.left = (Mth.floor(this.width / this.fit) - WIDTH) / 2;
        this.top = (Mth.floor(this.height / this.fit) - HEIGHT) / 2;
        if (this.openedAt == 0L) {
            this.openedAt = Util.getMillis();
        }
        if (this.me == null && this.minecraft.player != null && this.minecraft.level != null) {
            this.me = new LobbyFigure(this.minecraft.level, this.minecraft.player.getUUID(), this.minecraft.player.getGameProfile().name(), 0);
            String[] names = {"Alina", "Bruno", "Cedric"};
            for (int i = 0; i < names.length; i++) {
                UUID id = UUID.nameUUIDFromBytes(("OfflinePlayer:" + names[i]).getBytes(StandardCharsets.UTF_8));
                this.friends[i] = new LobbyFigure(this.minecraft.level, id, names[i], i + 1);
            }
            this.friends[0].wear(ItemStack.EMPTY, new ItemStack(Items.IRON_CHESTPLATE), new ItemStack(Items.CHAINMAIL_LEGGINGS), new ItemStack(Items.IRON_BOOTS));
            this.friends[1].wear(ItemStack.EMPTY, new ItemStack(Items.LEATHER_CHESTPLATE), ItemStack.EMPTY, new ItemStack(Items.LEATHER_BOOTS));
            this.friends[2].wear(new ItemStack(Items.IRON_HELMET), new ItemStack(Items.CHAINMAIL_CHESTPLATE), new ItemStack(Items.IRON_LEGGINGS), ItemStack.EMPTY);
        }
        this.addRenderableWidget(new Card(this.left, this.top + CARD_Y, false));
        this.addRenderableWidget(new Card(this.left + WIDTH - CARD_W, this.top + CARD_Y, true));
        if (!this.server) {
            Component label = Component.translatable("gui.kingdomsatwar.start.remember");
            this.addRenderableWidget(new LobbyCheck(this.left + (WIDTH - LobbyCheck.width(label)) / 2, this.top + CARD_Y + CARD_H + 8, label, this.remember,
                    on -> this.remember = on));
        }
    }

    /** Die Antwort (auch für die Zwei-Spieler-Probe). */
    public void choose(boolean together) {
        if (!this.answered) {
            this.answered = true;
            LobbyClient.send(together ? Action.TOGETHER : Action.ALONE, this.remember);
        }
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
        // die Welt dahinter tritt zurück: oben und unten dunkler
        g.fillGradient(0, 0, this.width, this.height / 2, 0xB0080510, 0x50080510);
        g.fillGradient(0, this.height / 2, this.width, this.height, 0x50080510, 0xC0080510);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int realX, int realY, float a) {
        int mouseX = this.virtual(realX);
        int mouseY = this.virtual(realY);
        g.pose().pushMatrix();
        g.pose().scale(this.fit, this.fit);
        float cx = this.left + WIDTH / 2.0f;
        float open = UiMotion.open(this.openedAt);
        HeroGui.light(g, HeroGui.RAYS, cx, this.top + 22, 150.0f, HeroGui.seconds() * 0.12f, HeroGui.GOLD, 0.20f * open);
        HeroGui.lightRect(g, HeroGui.GLOW, cx, this.top + 22, 240.0f, 90.0f, HeroGui.GOLD, 0.22f * open);
        int logoW = 172;
        int logoH = logoW * LOGO_H / LOGO_W;
        g.blit(RenderPipelines.GUI_TEXTURED, LOGO, Math.round(cx - logoW / 2.0f), this.top, 0.0f, 0.0f, logoW, logoH, LOGO_W, LOGO_H, LOGO_W, LOGO_H,
                ARGB.white(open));
        this.heading(g, Component.translatable(this.key("title")), cx, this.top + 51);
        super.extractRenderState(g, mouseX, mouseY, a);
        if (this.answered) {
            HeroGui.centered(g, this.font, Component.translatable("gui.kingdomsatwar.start.moment"), cx, this.top + CARD_Y + CARD_H + (this.server ? 9 : 23),
                    ARGB.color(Math.round(150 + 100 * Mth.sin(HeroGui.seconds() * 5.0f)), 0xF2C14E), 0.85f);
        }
        if (this.fit < 1.0f) {
            g.extractDeferredElements(mouseX, mouseY, a);
        }
        g.pose().popMatrix();
    }

    /** Eine Zeile zwischen zwei goldenen Linien mit Rauten. */
    private void heading(GuiGraphicsExtractor g, Component text, float cx, int y) {
        float half = this.font.width(text) * 1.2f / 2.0f + 10.0f;
        for (int side = -1; side <= 1; side += 2) {
            int near = Math.round(cx + side * half);
            int far = Math.round(cx + side * (half + 74.0f));
            for (int i = 0; i < 74; i++) {
                int x = near + side * i;
                g.fill(x, y + 4, x + 1, y + 5, ARGB.color(Math.round(230 * (1.0f - i / 74.0f)), 0xE2B24A));
            }
            g.fill(near - 1, y + 3, near + 2, y + 6, 0xFFFFE7A0);
            g.fill(near, y + 2, near + 1, y + 7, 0xFFFFE7A0);
            if (far == near) {
                return;
            }
        }
        HeroGui.centered(g, this.font, text, cx, y, HeroGui.GOLD, 1.2f);
    }

    /** Eine der beiden Karten: Bild mit Figuren, Überschrift, ein Satz. */
    private final class Card extends AbstractButton {
        private final boolean together;
        private final Component text;

        Card(int x, int y, boolean together) {
            super(x, y, CARD_W, CARD_H, Component.translatable(StartChoiceScreen.this.key(together ? "together" : "alone")));
            this.together = together;
            this.text = Component.translatable(StartChoiceScreen.this.key(together ? "together.text" : "alone.text"));
        }

        @Override
        public void onPress(InputWithModifiers input) {
            StartChoiceScreen.this.choose(this.together);
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
            StartChoiceScreen screen = StartChoiceScreen.this;
            boolean hover = !screen.answered && (this.isHovered() || this.isFocused() && Minecraft.getInstance().getLastInputType().isKeyboard());
            float k = UiMotion.hover(this.getX(), this.getY(), this.getWidth(), this.getHeight(), hover);
            float time = HeroGui.seconds();
            int x = this.getX();
            int y = this.getY() - Math.round(2.0f * k);
            float cx = x + CARD_W / 2.0f;
            if (k > 0.01f) {
                HeroGui.lightRect(g, HeroGui.GLOW, cx, y + CARD_H / 2.0f, CARD_W * 1.55f, CARD_H * 1.7f, HeroGui.GOLD, (0.42f + 0.06f * Mth.sin(time * 3.0f)) * k);
            }
            g.blitSprite(RenderPipelines.GUI_TEXTURED, HeroGui.PANEL, x, y, CARD_W, CARD_H);

            int sx = x + (CARD_W - SCENE_W) / 2;
            int sy = y + 10;
            g.blit(RenderPipelines.GUI_TEXTURED, this.together ? SCENE_TOGETHER : SCENE_ALONE, sx, sy, 0.0f, 0.0f, SCENE_W, SCENE_H, SCENE_W, SCENE_H, SCENE_W,
                    SCENE_H, 0xFFFFFFFF);
            if (this.together) {
                this.camp(g, sx, sy, time, hover);
            } else {
                this.hill(g, sx, sy, time, hover);
            }
            // was man gerade nicht ansieht, liegt im Halbdunkel; unten geht das Bild weich in die Karte über
            g.fill(sx, sy, sx + SCENE_W, sy + SCENE_H, ARGB.color(Math.round(70 * (1.0f - k)), 0x08, 0x05, 0x10));
            g.fillGradient(sx, sy + SCENE_H - 10, sx + SCENE_W, sy + SCENE_H, 0x00151020, 0xE0151020);

            HeroGui.centered(g, screen.font, this.getMessage(), cx, y + 91, UiMotion.mix(HeroGui.GOLD, 0xFFFFF0B8, k), 1.2f);
            int line = 0;
            for (FormattedCharSequence part : screen.font.split(this.text, Math.round((CARD_W - 26) / 0.75f))) {
                float lx = cx - screen.font.width(part) * 0.375f;
                g.pose().pushMatrix();
                g.pose().translate(lx, y + 105.5f + line * 8.5f);
                g.pose().scale(0.75f, 0.75f);
                g.text(screen.font, part, 1, 1, 0xFF0B0910, false);
                g.text(screen.font, part, 0, 0, UiMotion.mix(0xFFB9AFCB, HeroGui.TEXT, k), false);
                g.pose().popMatrix();
                line++;
            }
        }

        private void figure(GuiGraphicsExtractor g, LobbyFigure figure, float feetX, float feetY, float size, float turn, boolean ready, float time) {
            StartChoiceScreen screen = StartChoiceScreen.this;
            if (figure != null) {
                // ein Rechteck um die Figur, die Füße unten in seiner Mitte (der Ausschnitt ist höher, damit das Schwert hineinpasst)
                float w = size * 1.7f;
                float h = size * 2.5f;
                figure.draw(g, screen.real(feetX - w / 2.0f), screen.real(feetY - h), screen.real(feetX + w / 2.0f), screen.real(feetY), size * screen.fit,
                        turn, ready, 0.0f, time);
            }
        }

        /** Allein: man selbst auf dem Hügel, der Wind treibt Glut vorbei. */
        private void hill(GuiGraphicsExtractor g, int sx, int sy, float time, boolean hover) {
            HeroGui.shade(g, sx + 112.0f, sy + 67.0f, 34.0f, 7.0f, 0.75f);
            this.figure(g, StartChoiceScreen.this.me, sx + 112.0f, sy + 68.0f, 27.0f, 24.0f, hover, time);
        }

        /** Gemeinsam: vier am Lagerfeuer, der Schein flackert auf ihnen. */
        private void camp(GuiGraphicsExtractor g, int sx, int sy, float time, boolean hover) {
            float[][] at = {{30.0f, 63.0f, 22.0f, -30.0f}, {138.0f, 63.0f, 22.0f, 30.0f}, {112.0f, 70.0f, 26.0f, 18.0f}};
            for (float[] spot : at) {
                HeroGui.shade(g, sx + spot[0], sy + spot[1] - 1.0f, spot[2] * 1.2f, 7.0f, 0.7f);
            }
            HeroGui.shade(g, sx + 56.0f, sy + 69.0f, 32.0f, 7.0f, 0.7f);
            this.figure(g, StartChoiceScreen.this.friends[0], sx + at[0][0], sy + at[0][1], at[0][2], at[0][3], hover, time);
            this.figure(g, StartChoiceScreen.this.friends[1], sx + at[1][0], sy + at[1][1], at[1][2], at[1][3], hover, time);
            this.figure(g, StartChoiceScreen.this.friends[2], sx + at[2][0], sy + at[2][1], at[2][2], at[2][3], hover, time);
            this.figure(g, StartChoiceScreen.this.me, sx + 56.0f, sy + 70.0f, 26.0f, -18.0f, hover, time);
            LobbyFire.draw(g, sx + 84.0f, sy + 70.0f, 1.0f, time);
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            this.defaultButtonNarrationText(output);
        }
    }

    // =====================================================================================
    // Klicken (das Fenster kann kleiner gezeichnet sein als der Bildschirm)
    // =====================================================================================

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        return !this.answered && super.mouseClicked(this.virtual(event), doubleClick);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        return super.mouseReleased(this.virtual(event));
    }

    /** Für die Vorführung: als stünde die Maus auf dem Häkchen – gemerkt oder nicht. */
    public void remember(boolean on) {
        this.remember = on;
        this.rebuildWidgets();
    }
}
