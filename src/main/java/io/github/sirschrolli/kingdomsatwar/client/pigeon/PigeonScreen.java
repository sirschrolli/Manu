package io.github.sirschrolli.kingdomsatwar.client.pigeon;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.gui.UiMotion;
import io.github.sirschrolli.kingdomsatwar.client.town.Parchment;
import io.github.sirschrolli.kingdomsatwar.network.OpenPigeonPayload;
import io.github.sirschrolli.kingdomsatwar.network.SendPigeonPayload;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.PlayerSkin;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/**
 * Die Taubenpost (seit 3.4.9): ein Briefbogen mit Marke und Siegel. Oben, was die Taube tragen soll, darunter die Mitspieler als
 * Kärtchen – Gesicht, Name, wie weit fort und wie lange die Taube etwa braucht. Ein Klick auf einen Namen schickt sie los.
 */
public class PigeonScreen extends Screen {
    static final Identifier TEXTURE = KingdomsAtWar.id("textures/gui/pigeon_letter.png");
    static final int W = 232;
    static final int H = 196;
    /** Die Kärtchen: zwei Spalten, vier Reihen (mehr mit dem Mausrad). */
    static final int LIST_X = 18;
    static final int LIST_Y = 64;
    static final int CARD_W = 94;
    static final int CARD_H = 24;
    static final int GAP = 8;
    static final int ROWS = 4;
    static final int RED = 0xFF8E1B12;

    private final OpenPigeonPayload offer;
    private int left;
    private int top;
    private int scroll;

    public PigeonScreen(OpenPigeonPayload offer) {
        super(Component.translatable("gui.kingdomsatwar.pigeon.title"));
        this.offer = offer;
    }

    @Override
    protected void init() {
        this.left = (this.width - W) / 2;
        this.top = (this.height - H) / 2;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void tick() {
        // die Taube ist fort oder man ist zu weit weggegangen: zu
        if (this.minecraft.player == null || this.minecraft.level == null) {
            this.onClose();
            return;
        }
        Entity pigeon = this.minecraft.level.getEntity(this.offer.entity());
        if (pigeon == null || !pigeon.isAlive() || pigeon.distanceToSqr(this.minecraft.player) > 12.0 * 12.0) {
            this.onClose();
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractBackground(g, mouseX, mouseY, a);
        g.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, this.left, this.top, 0.0f, 0.0f, W, H, 256, 256);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractRenderState(g, mouseX, mouseY, a);
        int x = this.left;
        int y = this.top;
        centered(g, this.title, x + W / 2, y + 13, RED, 1.5f);
        g.fill(x + 62, y + 29, x + W - 62, y + 30, 0x705C4128);
        // was sie tragen soll
        Parchment.item(g, this.offer.cargo(), x + LIST_X + 2, y + 37, 1.0f);
        g.text(this.font, Component.translatable("gui.kingdomsatwar.pigeon.question"), x + LIST_X + 24, y + 37, Parchment.TEXT, false);
        Parchment.fitted(g, this.font, this.offer.cargo().getHoverName(), x + LIST_X + 24, y + 47, W - 2 * LIST_X - 24, Parchment.MUTED);
        // die Mitspieler
        List<OpenPigeonPayload.Recipient> list = this.offer.recipients();
        int first = this.scroll * 2;
        for (int i = first; i < Math.min(list.size(), first + ROWS * 2); i++) {
            int slot = i - first;
            int cx = x + LIST_X + (slot % 2) * (CARD_W + GAP);
            int cy = y + LIST_Y + (slot / 2) * (CARD_H + 4);
            this.card(g, list.get(i), cx, cy, mouseX, mouseY);
        }
        int rows = (list.size() + 1) / 2;
        if (rows > ROWS) {
            // ein schmaler Balken rechts: wie weit man geblättert hat
            int track = ROWS * (CARD_H + 4) - 4;
            int bar = Math.max(10, track * ROWS / rows);
            int pos = (track - bar) * this.scroll / Math.max(1, rows - ROWS);
            g.fill(x + W - 13, y + LIST_Y, x + W - 11, y + LIST_Y + track, 0x40705C41);
            g.fill(x + W - 13, y + LIST_Y + pos, x + W - 11, y + LIST_Y + pos + bar, 0xC08A6A44);
        }
        centered(g, Component.translatable("gui.kingdomsatwar.pigeon.hint"), x + W / 2, y + H - 22, Parchment.MUTED, 0.75f);
    }

    /** Ein Kärtchen: Gesicht, Name, darunter in zwei kleinen Zeilen die Entfernung und die ungefähre Flugzeit (oder „andere Welt“). */
    private void card(GuiGraphicsExtractor g, OpenPigeonPayload.Recipient r, int x, int y, int mouseX, int mouseY) {
        boolean hover = mouseX >= x && mouseX < x + CARD_W && mouseY >= y && mouseY < y + CARD_H;
        Parchment.card(g, x, y, CARD_W, CARD_H, hover, false);
        PlayerInfo info = this.minecraft.getConnection() == null ? null : this.minecraft.getConnection().getPlayerInfo(r.id());
        PlayerSkin skin = info != null ? info.getSkin() : DefaultPlayerSkin.get(r.id());
        g.fill(x + 3, y + 3, x + 21, y + 21, 0xFF5C4527);
        PlayerFaceExtractor.extractRenderState(g, skin, x + 4, y + 4, 16);
        int glow = UiMotion.mix(Parchment.TEXT, 0xFF6A2A10, UiMotion.hover(x, y, CARD_W, CARD_H, hover));
        Parchment.fitted(g, this.font, Component.literal(r.name()), x + 25, y + 3, CARD_W - 28, glow);
        Component first = r.distance() < 0 ? Component.translatable("gui.kingdomsatwar.pigeon.elsewhere")
                : Component.translatable("gui.kingdomsatwar.pigeon.blocks", r.distance());
        Component second = r.distance() < 0 ? Component.translatable("gui.kingdomsatwar.pigeon.waits")
                : Component.translatable("gui.kingdomsatwar.pigeon.about", duration(r.distance()));
        small(g, first, x + 25, y + 12.5f, CARD_W - 28);
        small(g, second, x + 25, y + 18.0f, CARD_W - 28);
    }

    /** Eine kleine, blasse Zeile (notfalls gekürzt). */
    private void small(GuiGraphicsExtractor g, Component text, int x, float y, int width) {
        float scale = 0.6f;
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(scale, scale);
        g.text(this.font, Component.literal(Parchment.ellipsize(this.font, text.getString(), Math.round(width / scale))), 0, 0, Parchment.MUTED,
                false);
        g.pose().popMatrix();
    }

    /** Wie lange die Taube etwa braucht (gerundet; so rechnet auch die Taubenpost). */
    static Component duration(int distance) {
        int seconds = Mth.clamp(Math.round(distance / 1.1f), 100, 6000) / 20 + 3;
        if (seconds < 60) {
            return Component.translatable("gui.kingdomsatwar.pigeon.seconds", Math.max(5, Math.round(seconds / 5.0f) * 5));
        }
        return Component.translatable("gui.kingdomsatwar.pigeon.minutes", Math.max(1, Math.round(seconds / 60.0f)));
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        List<OpenPigeonPayload.Recipient> list = this.offer.recipients();
        int first = this.scroll * 2;
        for (int i = first; i < Math.min(list.size(), first + ROWS * 2); i++) {
            int slot = i - first;
            int cx = this.left + LIST_X + (slot % 2) * (CARD_W + GAP);
            int cy = this.top + LIST_Y + (slot / 2) * (CARD_H + 4);
            if (event.x() >= cx && event.x() < cx + CARD_W && event.y() >= cy && event.y() < cy + CARD_H) {
                this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0f));
                ClientPacketDistributor.sendToServer(new SendPigeonPayload(this.offer.entity(), this.offer.mainHand(), list.get(i).id()));
                this.onClose();
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int rows = (this.offer.recipients().size() + 1) / 2;
        this.scroll = Mth.clamp(this.scroll - (int) Math.signum(scrollY), 0, Math.max(0, rows - ROWS));
        return true;
    }

    private void centered(GuiGraphicsExtractor g, Component text, int cx, int y, int color, float scale) {
        g.pose().pushMatrix();
        g.pose().translate(cx, y);
        g.pose().scale(scale, scale);
        g.text(this.font, text, -this.font.width(text) / 2, 0, color, false);
        g.pose().popMatrix();
    }
}
