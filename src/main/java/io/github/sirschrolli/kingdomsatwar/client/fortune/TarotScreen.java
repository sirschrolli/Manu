package io.github.sirschrolli.kingdomsatwar.client.fortune;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.gui.UiMotion;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.fortune.FortuneTellerEntity;
import io.github.sirschrolli.kingdomsatwar.fortune.Tarot;
import io.github.sirschrolli.kingdomsatwar.fortune.TarotCard;
import io.github.sirschrolli.kingdomsatwar.network.DrawTarotPayload;
import io.github.sirschrolli.kingdomsatwar.network.OpenTarotPayload;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.Nullable;

/**
 * Die Lesung (seit 3.6.1): ein Tuch aus Samt mit Goldborte, darauf legt die Wahrsagerin drei verdeckte Karten aus – sie gleiten vom
 * Stapel an ihren Platz. Unter der Maus hebt sich eine Karte und schimmert; ein Klick zieht sie (und bezahlt). Dann dreht sie sich um:
 * ihr Bild, ein Schein in ihrer Farbe, darunter Name, Prophezeiung und was sie bis zum Morgen bewirkt. Die beiden anderen bleiben
 * verdeckt und dunkeln ab. Ein Klick schließt das Tuch.
 */
public class TarotScreen extends Screen {
    static final Identifier TABLE = KingdomsAtWar.id("textures/gui/tarot/table.png");
    static final Identifier BACK = KingdomsAtWar.id("textures/gui/tarot/back.png");
    static final Identifier GLOW = KingdomsAtWar.id("textures/gui/tarot/glow.png");
    static final int W = 248;
    static final int H = 228;
    static final int CARD_W = 64;
    static final int CARD_H = 104;
    static final int GLOW_W = 96;
    static final int GLOW_H = 136;
    static final int GAP = 14;
    static final int CARDS_Y = 45;
    static final int GOLD = 0xFFEACB72;
    static final int MUTED = 0xFFB9A7D6;
    static final int TEXT = 0xFFF2EAFF;
    /** So lange gleiten die Karten an ihren Platz, so lange dreht sich die gezogene um (Millisekunden). */
    static final float DEAL_MS = 300.0f;
    static final float FLIP_MS = 460.0f;
    /** So lange wartet das Tuch auf die Antwort des Servers, bevor es sich schließt (Millisekunden). */
    static final long WAIT_MS = 4000L;

    private final OpenTarotPayload offer;
    private long openedAt = -1L;
    private int left;
    private int top;
    private int chosen = -1;
    private long chosenAt;
    private @Nullable TarotCard card;
    private long revealedAt;

    public TarotScreen(OpenTarotPayload offer) {
        super(Component.translatable("gui.kingdomsatwar.tarot.title"));
        this.offer = offer;
    }

    @Override
    protected void init() {
        this.left = (this.width - W) / 2;
        this.top = (this.height - H) / 2;
        if (this.openedAt < 0L) {
            this.openedAt = Util.getMillis();
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void tick() {
        if (this.minecraft.player == null || this.minecraft.level == null) {
            this.onClose();
            return;
        }
        Entity teller = this.minecraft.level.getEntity(this.offer.entity());
        if (teller == null || !teller.isAlive() || teller.distanceToSqr(this.minecraft.player) > Tarot.REACH * Tarot.REACH) {
            this.onClose();
            return;
        }
        // keine Antwort (der Server hat abgelehnt – etwa weil das Geld inzwischen fehlt): zu
        if (this.chosen >= 0 && this.card == null && Util.getMillis() - this.chosenAt > WAIT_MS) {
            this.onClose();
        }
    }

    /** Die Antwort des Servers: die Karte an Platz {@code slot} ist {@code card}. */
    public void reveal(int slot, TarotCard card) {
        this.chosen = Mth.clamp(slot, 0, 2);
        this.card = card;
        this.revealedAt = Util.getMillis();
        this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 0.9f));
    }

    /** Der Name der Wahrsagerin („Madame Zora“). */
    private Component teller() {
        if (this.minecraft.level != null && this.minecraft.level.getEntity(this.offer.entity()) instanceof FortuneTellerEntity teller) {
            return teller.title();
        }
        return Component.translatable("entity.kingdomsatwar.fortune_teller");
    }

    // =====================================================================================
    // Zeichnen
    // =====================================================================================

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractBackground(g, mouseX, mouseY, a);
        g.blit(RenderPipelines.GUI_TEXTURED, TABLE, this.left, this.top, 0.0f, 0.0f, W, H, 256, 256);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractRenderState(g, mouseX, mouseY, a);
        long now = Util.getMillis();
        int cx = this.left + W / 2;
        this.centered(g, Component.translatable("gui.kingdomsatwar.tarot.title", this.teller()), cx, this.top + 12, GOLD, 1.25f);
        this.centered(g, Component.translatable("gui.kingdomsatwar.tarot.price", Coins.format(this.offer.price())), cx, this.top + 30, MUTED, 0.75f);
        // erst die verdeckten Karten, die gezogene zuletzt (sie liegt obenauf)
        for (int i = 0; i < 3; i++) {
            if (i != this.chosen) {
                this.card(g, i, mouseX, mouseY, now);
            }
        }
        if (this.chosen >= 0) {
            this.card(g, this.chosen, mouseX, mouseY, now);
        }
        int textY = this.top + CARDS_Y + CARD_H + 11;
        if (this.card == null) {
            // „Wähle eine Karte“ pulsiert leise, solange noch keine gezogen ist
            float pulse = this.chosen >= 0 ? 0.55f : 0.7f + 0.3f * Mth.sin(now / 320.0f);
            Component hint = Component.translatable(this.chosen >= 0 ? "gui.kingdomsatwar.tarot.wait" : "gui.kingdomsatwar.tarot.choose");
            this.centered(g, hint, cx, textY + 8, alpha(TEXT, pulse), 1.0f);
            return;
        }
        float q = Mth.clamp((now - this.revealedAt - FLIP_MS) / 380.0f, 0.0f, 1.0f);
        if (q <= 0.0f) {
            return;
        }
        int color = this.card.blessing() ? 0xFFFFD35A : 0xFFFF6E5E;
        Component name = Component.literal(this.card.numeral() + " · ").append(this.card.displayName()).withStyle(ChatFormatting.BOLD);
        this.centered(g, name, cx, textY, alpha(lighten(this.card.color()), q), 1.2f);
        int y = textY + 15;
        List<FormattedCharSequence> lines = this.font.split(this.card.prophecy().withStyle(ChatFormatting.ITALIC), W - 40);
        for (FormattedCharSequence line : lines) {
            g.text(this.font, line, cx - this.font.width(line) / 2, y, alpha(TEXT, q), false);
            y += 10;
        }
        this.centered(g, this.card.effectText(), cx, y + 2, alpha(color, q), 0.85f);
        if (q >= 1.0f) {
            this.centered(g, Component.translatable("gui.kingdomsatwar.tarot.close"), cx, this.top + H - 19, alpha(MUTED, 0.55f + 0.2f * Mth.sin(now / 400.0f)),
                    0.7f);
        }
    }

    /** Wo die Karte {@code i} liegt (links oben), wenn sie ausgeteilt ist. */
    private int slotX(int i) {
        return this.left + W / 2 + (i - 1) * (CARD_W + GAP) - CARD_W / 2;
    }

    private int slotY() {
        return this.top + CARDS_Y;
    }

    private boolean over(int i, double mouseX, double mouseY) {
        int x = this.slotX(i);
        int y = this.slotY();
        return mouseX >= x && mouseX < x + CARD_W && mouseY >= y - 6 && mouseY < y + CARD_H;
    }

    /** Eine Karte: vom Stapel ausgeteilt, unter der Maus angehoben, gezogen schimmernd, dann umgedreht. */
    private void card(GuiGraphicsExtractor g, int i, int mouseX, int mouseY, long now) {
        // austeilen: vom Stapel in der Mitte an ihren Platz, eine nach der anderen
        float k = Mth.clamp((now - this.openedAt - 110.0f * i) / DEAL_MS, 0.0f, 1.0f);
        float e = 1.0f - (1.0f - k) * (1.0f - k) * (1.0f - k);
        float x = Mth.lerp(e, this.slotX(1), this.slotX(i));
        float y = Mth.lerp(e, this.slotY() - 8, this.slotY());
        boolean free = this.chosen < 0 && k >= 1.0f;
        float hover = UiMotion.hover(this.slotX(i), this.slotY(), CARD_W, CARD_H, free && this.over(i, mouseX, mouseY));
        y -= 5.0f * hover;
        boolean mine = i == this.chosen;
        float lift = mine ? 8.0f : 0.0f;
        float flip = mine && this.card != null ? Mth.clamp((now - this.revealedAt) / FLIP_MS, 0.0f, 1.0f) : 0.0f;
        if (mine) {
            y -= lift + Mth.sin(flip * Mth.PI) * 6.0f;
        }
        float cardX = x + CARD_W / 2.0f;
        float cardY = y + CARD_H / 2.0f;
        // der Schein hinter der Karte: golden unter der Maus und solange sie gezogen wird, in ihrer Farbe, wenn sie aufgedeckt ist
        float glow = hover * 0.7f;
        int glowColor = GOLD;
        if (mine) {
            glow = this.card == null ? 0.6f + 0.25f * Mth.sin(now / 160.0f) : flip >= 1.0f ? 0.75f + 0.2f * Mth.sin(now / 420.0f) : 0.6f;
            glowColor = this.card != null && flip >= 0.5f ? lighten(this.card.color()) : GOLD;
        }
        if (glow > 0.01f) {
            g.blit(RenderPipelines.GUI_TEXTURED, GLOW, Math.round(cardX - GLOW_W / 2.0f), Math.round(cardY - GLOW_H / 2.0f), 0.0f, 0.0f,
                    GLOW_W, GLOW_H, GLOW_W, GLOW_H, alpha(glowColor, glow));
        }
        // die anderen beiden dunkeln ab, sobald eine gezogen ist
        int tint = 0xFFFFFFFF;
        if (this.chosen >= 0 && !mine) {
            float dim = Mth.clamp((now - this.chosenAt) / 400.0f, 0.0f, 1.0f);
            int v = Math.round(255 - 125 * dim);
            tint = 0xFF000000 | v << 16 | v << 8 | v;
        }
        // umdrehen: erst schmaler werden (Rücken), dann wieder breiter (Bild)
        float sx = flip < 0.5f ? Mth.cos(flip * Mth.PI) : -Mth.cos(flip * Mth.PI);
        Identifier texture = flip >= 0.5f && this.card != null ? face(this.card) : BACK;
        g.pose().pushMatrix();
        g.pose().translate(cardX, cardY);
        g.pose().scale(Math.max(0.02f, sx), 1.0f);
        g.blit(RenderPipelines.GUI_TEXTURED, texture, -CARD_W / 2, -CARD_H / 2, 0.0f, 0.0f, CARD_W, CARD_H, CARD_W, CARD_H, tint);
        g.pose().popMatrix();
    }

    static Identifier face(TarotCard card) {
        return KingdomsAtWar.id("textures/gui/tarot/" + card.id().toLowerCase(Locale.ROOT) + ".png");
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (this.card != null) {
            if (Util.getMillis() - this.revealedAt > FLIP_MS) {
                this.onClose();
            }
            return true;
        }
        if (this.chosen < 0 && Util.getMillis() - this.openedAt > DEAL_MS + 220.0f) {
            for (int i = 0; i < 3; i++) {
                if (this.over(i, event.x(), event.y())) {
                    this.chosen = i;
                    this.chosenAt = Util.getMillis();
                    this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1.2f));
                    ClientPacketDistributor.sendToServer(new DrawTarotPayload(this.offer.entity(), i));
                    return true;
                }
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    private void centered(GuiGraphicsExtractor g, Component text, int cx, int y, int color, float scale) {
        g.pose().pushMatrix();
        g.pose().translate(cx, y);
        g.pose().scale(scale, scale);
        g.text(this.font, text, -this.font.width(text) / 2, 0, color, false);
        g.pose().popMatrix();
    }

    /** Eine Farbe (RGB oder ARGB) mit der Deckkraft {@code a} (0..1). */
    static int alpha(int color, float a) {
        return Math.round(Mth.clamp(a, 0.0f, 1.0f) * 255.0f) << 24 | (color & 0xFFFFFF);
    }

    /** Die Farbe einer Karte etwas heller (für Schrift auf dem dunklen Samt). */
    static int lighten(int rgb) {
        int r = rgb >> 16 & 0xFF;
        int gr = rgb >> 8 & 0xFF;
        int b = rgb & 0xFF;
        r = r + (255 - r) / 4;
        gr = gr + (255 - gr) / 4;
        b = b + (255 - b) / 4;
        return 0xFF000000 | r << 16 | gr << 8 | b;
    }
}
