package io.github.sirschrolli.kingdomsatwar.client.bounty;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.renderer.BanditRenderer;
import io.github.sirschrolli.kingdomsatwar.network.JailActionPayload;
import io.github.sirschrolli.kingdomsatwar.client.renderer.ruler.LordBars;
import io.github.sirschrolli.kingdomsatwar.network.JailLedgerPayload;
import io.github.sirschrolli.kingdomsatwar.war.RulerHead;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/**
 * Das Kerkerbuch (seit 3.2.4): ein aufgeschlagenes Buch, je Seite bis zu drei Gefangene – sein Bild, sein Name, wie lange er einsitzt,
 * darunter was seine Bande bietet und was der Richter zahlt, und die beiden Knöpfe „Lösegeld“ (erst nach einem Tag) und „Ausliefern“.
 */
public class JailLedgerScreen extends Screen {
    static final Identifier TEXTURE = KingdomsAtWar.id("textures/gui/jail_ledger.png");
    private static final int W = 320;
    private static final int H = 200;
    /** Linke Kante der beiden Seiten, ihre Breite, die erste Zeile und die Höhe einer Zeile. */
    private static final int[] PAGE_X = {18, 166};
    private static final int PAGE_W = 136;
    private static final int TOP = 34;
    private static final int ROW = 52;
    private static final int PER_PAGE = 3;

    private JailLedgerPayload payload;
    private int left;
    private int top;

    public JailLedgerScreen(JailLedgerPayload payload) {
        super(Component.translatable("gui.kingdomsatwar.jail.title"));
        this.payload = payload;
    }

    /** Das Buch öffnen – oder, wenn es schon offen ist, auffrischen. */
    static void show(JailLedgerPayload payload) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.gui.screen() instanceof JailLedgerScreen screen && screen.payload.ledger().equals(payload.ledger())) {
            screen.payload = payload;
            screen.rebuildWidgets();
        } else {
            minecraft.gui.setScreen(new JailLedgerScreen(payload));
        }
    }

    @Override
    protected void init() {
        this.left = (this.width - W) / 2;
        this.top = (this.height - H) / 2;
        List<JailLedgerPayload.Prisoner> prisoners = this.payload.prisoners();
        for (int i = 0; i < prisoners.size() && i < PER_PAGE * 2; i++) {
            JailLedgerPayload.Prisoner prisoner = prisoners.get(i);
            int x = this.left + PAGE_X[i / PER_PAGE];
            int y = this.top + TOP + (i % PER_PAGE) * ROW;
            Button ransom = this.addRenderableWidget(Button.builder(Component.translatable("gui.kingdomsatwar.jail.ransom"),
                    b -> ClientPacketDistributor.sendToServer(new JailActionPayload(this.payload.ledger(), prisoner.id(), true)))
                    .bounds(x + 2, y + 33, 64, 14).build());
            ransom.active = prisoner.offered();
            ransom.setTooltip(Tooltip.create(Component.translatable(prisoner.offered() ? "gui.kingdomsatwar.jail.ransom.hint"
                    : "gui.kingdomsatwar.jail.ransom.wait")));
            Button hand = this.addRenderableWidget(Button.builder(Component.translatable("gui.kingdomsatwar.jail.hand_over"),
                    b -> ClientPacketDistributor.sendToServer(new JailActionPayload(this.payload.ledger(), prisoner.id(), false)))
                    .bounds(x + 70, y + 33, 64, 14).build());
            hand.setTooltip(Tooltip.create(Component.translatable("gui.kingdomsatwar.jail.hand_over.hint")));
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractBackground(g, mouseX, mouseY, a);
        g.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, this.left, this.top, 0.0f, 0.0f, W, H, 512, 256);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractRenderState(g, mouseX, mouseY, a);
        WantedArt.centered(g, this.font, this.title, this.left + PAGE_X[0] + PAGE_W / 2, this.top + 12, WantedArt.INK, 1.0f);
        WantedArt.centered(g, this.font, Component.translatable("gui.kingdomsatwar.jail.subtitle"), this.left + PAGE_X[0] + PAGE_W / 2,
                this.top + 23, WantedArt.MUTED, 0.65f);
        List<JailLedgerPayload.Prisoner> prisoners = this.payload.prisoners();
        if (prisoners.size() <= PER_PAGE) {
            this.rules(g, this.left + PAGE_X[1]);
        }
        if (prisoners.isEmpty()) {
            int cx = this.left + PAGE_X[0] + PAGE_W / 2;
            WantedArt.centered(g, this.font, Component.translatable("gui.kingdomsatwar.jail.empty"), cx, this.top + 70, WantedArt.BROWN, 0.85f);
            this.hint(g, Component.translatable("gui.kingdomsatwar.jail.empty.hint"), this.left + PAGE_X[0] + 6, this.top + 88, PAGE_W - 12);
            return;
        }
        for (int i = 0; i < prisoners.size() && i < PER_PAGE * 2; i++) {
            this.prisoner(g, prisoners.get(i), this.left + PAGE_X[i / PER_PAGE], this.top + TOP + (i % PER_PAGE) * ROW);
        }
    }

    /** Solange die rechte Seite frei ist: die Kerkerordnung – was Lösegeld und Ausliefern bringen. */
    private void rules(GuiGraphicsExtractor g, int x) {
        WantedArt.centered(g, this.font, Component.translatable("gui.kingdomsatwar.jail.rules"), x + PAGE_W / 2, this.top + 12, WantedArt.INK, 1.0f);
        int y = this.top + TOP + 4;
        for (String key : new String[] {"ransom", "hand_over", "captain"}) {
            Component head = Component.translatable("gui.kingdomsatwar.jail.rules." + key + ".title");
            WantedArt.text(g, this.font, head, x + 6, y, WantedArt.RED, 0.75f);
            y += 9;
            y += this.hint(g, Component.translatable("gui.kingdomsatwar.jail.rules." + key), x + 6, y, PAGE_W - 12) * 8 + 8;
        }
    }

    /** Ein Gefangener: Bild, Name, Tage; darunter, was es für ihn gibt. */
    private void prisoner(GuiGraphicsExtractor g, JailLedgerPayload.Prisoner prisoner, int x, int y) {
        Identifier skin = switch (prisoner.kind()) {
            case JailLedgerPayload.CAPTAIN -> BanditCaptainRenderer.texture(prisoner.face());
            case JailLedgerPayload.ARCHER -> BanditRenderer.texture(true, prisoner.face());
            default -> BanditRenderer.texture(false, prisoner.face());
        };
        if (prisoner.kind() == JailLedgerPayload.LORD) {
            lord(g, RulerHead.byKey(prisoner.lord()), x + 3, y + 2);
        } else {
            WantedArt.portrait(g, skin, x + 4, y + 3, 22);
        }
        WantedArt.text(g, this.font, prisoner.name(), x + 32, y + 3, WantedArt.INK, this.scale(prisoner.name(), PAGE_W - 36, 0.8f));
        Component days = switch (prisoner.days()) {
            case 0 -> Component.translatable("gui.kingdomsatwar.jail.today");
            case 1 -> Component.translatable("gui.kingdomsatwar.jail.day");
            default -> Component.translatable("gui.kingdomsatwar.jail.days", prisoner.days());
        };
        WantedArt.text(g, this.font, days, x + 32, y + 13, WantedArt.MUTED, 0.65f);
        // was die Bande bietet (sobald sie es tut) und was der Richter zahlt
        // (unter dem Bild, über den Knöpfen)
        if (prisoner.offered()) {
            int width = WantedArt.coinsWidth(this.font, prisoner.ransom(), 0.7f);
            WantedArt.coins(g, this.font, x + 34 - width / 2, y + 26, prisoner.ransom(), 0.7f);
        } else {
            WantedArt.centered(g, this.font, Component.translatable("gui.kingdomsatwar.jail.no_offer"), x + 34, y + 27, WantedArt.MUTED, 0.6f);
        }
        int width = WantedArt.coinsWidth(this.font, prisoner.bounty(), 0.7f);
        WantedArt.coins(g, this.font, x + 102 - width / 2, y + 26, prisoner.bounty(), 0.7f);
        if (prisoner.kind() == JailLedgerPayload.CAPTAIN) {
            WantedArt.stamp(g, this.font, Component.translatable("gui.kingdomsatwar.jail.captain"), x + PAGE_W - 18, y + 9, WantedArt.RED, 0.6f);
        }
        if (prisoner.kind() == JailLedgerPayload.LORD) {
            WantedArt.stamp(g, this.font, Component.translatable("gui.kingdomsatwar.jail.lord"), x + PAGE_W - 18, y + 11, WantedArt.RED, 0.6f);
        }
    }

    /** Seit 2.0: das Bildnis eines Herrschers (ohne Rüstung) aus seiner Bossleiste. */
    private static void lord(GuiGraphicsExtractor g, RulerHead head, int x, int y) {
        LordBars.Look look = head.great() ? null : LordBars.get(head);
        Identifier texture = head.great() ? KingdomsAtWar.id("textures/gui/boss_bar/ruler_" + head.look().id() + ".png") : look == null ? null : look.texture();
        if (texture != null) {
            g.blit(RenderPipelines.GUI_TEXTURED, texture, x, y, 0.0f, 192.0f, 24, 24, 64, 64, 256, 256);
        }
    }

    /** Ein Hinweis über mehrere Zeilen; wie viele es sind. */
    private int hint(GuiGraphicsExtractor g, Component text, int x, int y, int width) {
        int line = 0;
        for (var part : this.font.split(text, Math.round(width / 0.7f))) {
            g.pose().pushMatrix();
            g.pose().translate(x, y + line * 8);
            g.pose().scale(0.7f, 0.7f);
            g.text(this.font, part, 0, 0, WantedArt.BROWN, false);
            g.pose().popMatrix();
            line++;
        }
        return line;
    }

    /** So klein, dass der Text höchstens {@code maxWidth} breit ist (höchstens {@code scale}). */
    private float scale(Component text, int maxWidth, float scale) {
        int width = this.font.width(text);
        return width * scale > maxWidth ? maxWidth / (float) width : scale;
    }
}
