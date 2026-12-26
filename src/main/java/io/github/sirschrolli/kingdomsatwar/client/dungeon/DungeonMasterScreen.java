package io.github.sirschrolli.kingdomsatwar.client.dungeon;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.gui.UiMotion;
import io.github.sirschrolli.kingdomsatwar.dungeon.DungeonMastery;
import io.github.sirschrolli.kingdomsatwar.entity.dungeon.DungeonMasterEntity;
import io.github.sirschrolli.kingdomsatwar.entity.dungeon.DungeonMasterTable;
import io.github.sirschrolli.kingdomsatwar.network.DungeonMasterChoicePayload;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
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

/**
 * Manuels Spieltisch (seit 3.2.8): das Fenster bei Manuel dem Dungeon Master vor einem Schlund. Auf violettem Samt liegen vier Karten,
 * eine je Stufe – was sie schwerer macht (rot) und was sie bringt (grün). Die gewählte Stufe trägt ein goldenes Band. Ein Klick auf eine
 * Karte (oder die Tasten 0 bis 3) wählt sie; die höchste Stufe will zweimal angeklickt sein – danach verschwindet Manuel und wartet am
 * Ende des Dungeons. Geht man fort oder ist Manuel nicht mehr da, schließt sich das Fenster.
 */
public class DungeonMasterScreen extends Screen {
    static final Identifier TEXTURE = KingdomsAtWar.id("textures/gui/dungeon_master.png");
    static final int TEX_W = 512;
    static final int TEX_H = 256;
    static final int W = 316;
    static final int H = 212;
    static final int CARD_W = 72;
    static final int CARD_H = 128;
    /** Wo im Bild die Würfelzeichen und das Band „gewählt“ liegen (siehe tools/dungeon_master_textures.py). */
    static final float ICONS_V = 132.0f;
    static final float RIBBON_V = 148.0f;
    static final int CARD_TOP = 46;
    static final int CARD_GAP = 4;
    static final int CARD_LEFT = (W - 4 * CARD_W - 3 * CARD_GAP) / 2;
    /** So lange (Millisekunden) gilt der erste Klick auf die höchste Stufe. */
    static final long CONFIRM_MS = 3500L;

    static final int TITLE = 0xFFFFD86A;
    static final int LAVENDER = 0xFFE4D6FF;
    static final int MUTED = 0xFFA898C8;
    static final int INK = 0xFF3B2611;
    static final int INK_MUTED = 0xFF7A6448;
    static final int RED = 0xFF8E1B12;
    static final int GREEN = 0xFF2E6B2E;
    static final int VIOLET = 0xFF5A2A9A;
    static final int DARK_TEXT = 0xFFEDE0FF;
    static final int DARK_RED = 0xFFFF8A7A;
    static final int DARK_GREEN = 0xFF9AE89A;
    static final int DARK_VIOLET = 0xFFD8B0FF;
    static final int WARN = 0xFFFF6A5A;

    private final int entity;
    private final int stage;
    private final Component theme;
    private final long openedAt = Util.getMillis();
    private long confirmUntil;
    private int left;
    private int top;

    public DungeonMasterScreen(int entity, int stage, String theme) {
        super(Component.translatable("screen.kingdomsatwar.dungeon_master.title"));
        this.entity = entity;
        this.stage = stage;
        this.theme = Component.translatable("dungeon.kingdomsatwar.theme." + theme);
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

    /** Ist Manuel nicht mehr da (oder zu weit weg), schließt sich das Fenster. */
    @Override
    public void tick() {
        super.tick();
        if (this.minecraft.level == null || this.minecraft.player == null) {
            return;
        }
        Entity manuel = this.minecraft.level.getEntity(this.entity);
        double range = DungeonMasterTable.TALK_RANGE + 2.0;
        if (!(manuel instanceof DungeonMasterEntity m) || !m.isAlive() || m.isInvisible() || m.mode() != DungeonMasterEntity.Mode.GATE
                || this.minecraft.player.distanceToSqr(m) > range * range) {
            this.onClose();
        }
    }

    // =====================================================================================
    // Wählen
    // =====================================================================================

    private int cardX(int stage) {
        return this.left + CARD_LEFT + stage * (CARD_W + CARD_GAP);
    }

    private int cardAt(double mx, double my) {
        for (int s = 0; s <= DungeonMastery.MAX; s++) {
            int x = this.cardX(s);
            int y = this.top + CARD_TOP;
            if (mx >= x && mx < x + CARD_W && my >= y && my < y + CARD_H) {
                return s;
            }
        }
        return -1;
    }

    private void choose(int stage) {
        if (stage >= DungeonMastery.MAX && Util.getMillis() > this.confirmUntil) {
            // die höchste Stufe: erst nachfragen
            this.confirmUntil = Util.getMillis() + CONFIRM_MS;
            this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 0.8f));
            this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.WITCH_AMBIENT, 0.7f, 0.4f));
            return;
        }
        this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0f));
        ClientPacketDistributor.sendToServer(new DungeonMasterChoicePayload(this.entity, stage));
        this.onClose();
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            int stage = this.cardAt(event.x(), event.y());
            if (stage >= 0) {
                this.choose(stage);
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (this.minecraft.options.keyInventory.matches(event)) {
            this.onClose();
            return true;
        }
        int key = event.key();
        if (key >= InputConstants.KEY_0 && key <= InputConstants.KEY_0 + DungeonMastery.MAX) {
            this.choose(key - InputConstants.KEY_0);
            return true;
        }
        return super.keyPressed(event);
    }

    // =====================================================================================
    // Zeichnen
    // =====================================================================================

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractBackground(g, mouseX, mouseY, a);
        UiMotion.begin(g, this.openedAt, this.left + W / 2.0f, this.top + H / 2.0f);
        g.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, this.left, this.top, 0.0f, 0.0f, W, H, TEX_W, TEX_H);
        UiMotion.end(g);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractRenderState(g, mouseX, mouseY, a);
        UiMotion.begin(g, this.openedAt, this.left + W / 2.0f, this.top + H / 2.0f);
        int x = this.left;
        int y = this.top;
        centered(g, this.title, x + W / 2, y + 9, TITLE, 1.1f);
        centered(g, Component.translatable("screen.kingdomsatwar.dungeon_master.greeting").withStyle(ChatFormatting.ITALIC), x + W / 2, y + 27,
                LAVENDER, 0.8f);
        centered(g, Component.translatable("screen.kingdomsatwar.dungeon_master.beyond", this.theme), x + W / 2, y + 36, MUTED, 0.7f);

        int hovered = this.cardAt(mouseX, mouseY);
        for (int s = 0; s <= DungeonMastery.MAX; s++) {
            this.card(g, s, s == hovered);
        }

        // unten: der Hinweis – oder die Nachfrage vor der höchsten Stufe
        boolean confirm = Util.getMillis() <= this.confirmUntil;
        Component hint = confirm ? Component.translatable("screen.kingdomsatwar.dungeon_master.confirm")
                : hovered >= DungeonMastery.MAX ? Component.translatable("screen.kingdomsatwar.dungeon_master.hint_max")
                : Component.translatable("screen.kingdomsatwar.dungeon_master.hint");
        int color = confirm ? WARN : hovered >= DungeonMastery.MAX ? DARK_VIOLET : MUTED;
        List<FormattedCharSequence> lines = this.font.split(hint, Math.round((W - 40) / 0.72f));
        int ly = y + H - 26 + (lines.size() == 1 ? 4 : 0);
        for (FormattedCharSequence line : lines) {
            g.pose().pushMatrix();
            g.pose().translate(x + W / 2.0f - this.font.width(line) * 0.72f / 2.0f, ly);
            g.pose().scale(0.72f, 0.72f);
            g.text(this.font, line, 0, 0, color, false);
            g.pose().popMatrix();
            ly += 8;
        }
        UiMotion.end(g);
    }

    /** Eine Karte: Name, Würfel, was sie schwerer macht, was sie bringt – die gewählte mit goldenem Band. */
    private void card(GuiGraphicsExtractor g, int stage, boolean hover) {
        boolean dark = stage >= DungeonMastery.MAX;
        float lift = UiMotion.hover(this.cardX(stage), this.top + CARD_TOP, CARD_W, CARD_H, hover);
        int x = this.cardX(stage);
        int y = this.top + CARD_TOP - Math.round(lift * 3.0f);
        g.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, x, y, dark ? 396.0f : 320.0f, 0.0f, CARD_W, CARD_H, TEX_W, TEX_H);
        boolean chosen = stage == this.stage;
        if (chosen || lift > 0.0f) {
            int frame = chosen ? 0xFFFFD86A : UiMotion.mix(0x00FFE9B0, dark ? 0xC0C79BFF : 0xC0FFE9B0, lift);
            g.fill(x + 1, y + 1, x + CARD_W - 1, y + 2, frame);
            g.fill(x + 1, y + CARD_H - 2, x + CARD_W - 1, y + CARD_H - 1, frame);
            g.fill(x + 1, y + 2, x + 2, y + CARD_H - 2, frame);
            g.fill(x + CARD_W - 2, y + 2, x + CARD_W - 1, y + CARD_H - 2, frame);
        }
        int text = dark ? DARK_TEXT : INK;
        int muted = dark ? DARK_VIOLET : INK_MUTED;
        int cx = x + CARD_W / 2;
        // Kopf: die Stufe und ihr Name
        centered(g, Component.translatable("screen.kingdomsatwar.dungeon_master.stage", stage), cx, y + 6, muted, 0.7f);
        List<FormattedCharSequence> name = this.font.split(Component.translatable("screen.kingdomsatwar.dungeon_master.stage." + stage)
                .withStyle(ChatFormatting.BOLD), Math.round((CARD_W - 8) / 0.75f));
        int ny = y + (name.size() > 1 ? 13 : 16);
        for (FormattedCharSequence line : name) {
            g.pose().pushMatrix();
            g.pose().translate(cx - this.font.width(line) * 0.75f / 2.0f, ny);
            g.pose().scale(0.75f, 0.75f);
            g.text(this.font, line, 0, 0, text, false);
            g.pose().popMatrix();
            ny += 7;
        }
        // die Würfel (so viele wie die Stufe; auf der ersten ein schlichter Sechser)
        int dy = y + 32;
        if (stage == 0) {
            g.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, cx - 6, dy, 352.0f, ICONS_V, 13, 13, TEX_W, TEX_H);
        } else {
            int total = stage * 13 + (stage - 1) * 2;
            for (int k = 0; k < stage; k++) {
                float bob = hover ? Mth.sin((Util.getMillis() / 160.0f) + k * 1.3f) * 1.2f : 0.0f;
                g.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, cx - total / 2 + k * 15, dy + Math.round(bob), dark ? 336.0f : 320.0f, ICONS_V,
                        13, 13, TEX_W, TEX_H);
            }
        }
        // was sie schwerer macht (rot), was sie bringt (grün), auf der höchsten Stufe: Manuel am Ende
        int ly = y + 50;
        for (Line line : lines(stage)) {
            int color = switch (line.kind) {
                case 0 -> dark ? DARK_RED : RED;
                case 1 -> dark ? DARK_GREEN : GREEN;
                case 2 -> dark ? DARK_VIOLET : VIOLET;
                default -> muted;
            };
            for (FormattedCharSequence part : this.font.split(line.text, Math.round((CARD_W - 10) / 0.66f))) {
                g.pose().pushMatrix();
                g.pose().translate(x + 6, ly);
                g.pose().scale(0.66f, 0.66f);
                g.text(this.font, part, 0, 0, color, false);
                g.pose().popMatrix();
                ly += 7;
            }
            ly += 1;
        }
        // das goldene Band der gewählten Stufe
        if (chosen) {
            g.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, cx - 28, y + CARD_H - 15, 320.0f, RIBBON_V, 56, 11, TEX_W, TEX_H);
            centered(g, Component.translatable("screen.kingdomsatwar.dungeon_master.chosen"), cx, y + CARD_H - 13, 0xFF4A2E08, 0.66f);
        }
    }

    /** Eine Zeile einer Karte: 0 schwerer, 1 Lohn, 2 Manuel, 3 schlicht. */
    private record Line(int kind, Component text) {}

    private static List<Line> lines(int stage) {
        List<Line> out = new ArrayList<>();
        String key = "screen.kingdomsatwar.dungeon_master.";
        int banes = DungeonMastery.extraBanes(stage);
        if (stage == 0) {
            out.add(new Line(3, Component.translatable(key + "effect.none")));
            out.add(new Line(3, Component.translatable(key + "reward.none")));
            return out;
        }
        out.add(new Line(0, Component.translatable(key + (banes == 1 ? "effect.bane_one" : "effect.bane_many"), banes)));
        // seit 1.0 Beta 6: schon ab Stufe 1 mehr Leben (als Vielfaches – so passt es auf die Karte), ab Stufe 2 auch mehr Schaden
        double health = DungeonMastery.health(stage);
        float harder = DungeonMastery.damage(stage);
        if (harder > 0.0f) {
            out.add(new Line(0, Component.translatable(key + "effect.health_damage", factor(1.0 + health), percent(harder))));
        } else if (health > 0.0) {
            out.add(new Line(0, Component.translatable(key + "effect.health", factor(1.0 + health))));
        }
        if (stage >= DungeonMastery.MAX) {
            out.add(new Line(2, Component.translatable(key + "effect.manuel")));
        }
        out.add(new Line(1, Component.translatable(key + "reward.xp", percent(DungeonMastery.experience(stage) - 1.0f))));
        out.add(new Line(1, Component.translatable(key + "reward.loot", percent(DungeonMastery.EXTRA_ROLL * stage))));
        if (stage >= DungeonMastery.MAX) {
            out.add(new Line(1, Component.translatable(key + "reward.die")));
        }
        return out;
    }

    private static int percent(float fraction) {
        return Math.round(fraction * 100.0f);
    }

    /** Ein Vielfaches wie „1,5“ oder „3“ – im Deutschen mit Komma. */
    private static String factor(double value) {
        String text = value == Math.rint(value) ? Long.toString(Math.round(value)) : Double.toString(Math.round(value * 100.0) / 100.0);
        return net.minecraft.client.Minecraft.getInstance().options.languageCode.startsWith("de") ? text.replace('.', ',') : text;
    }

    private void centered(GuiGraphicsExtractor g, Component text, int cx, int y, int color, float scale) {
        g.pose().pushMatrix();
        g.pose().translate(cx, y);
        g.pose().scale(scale, scale);
        g.text(this.font, text, -this.font.width(text) / 2, 0, color, false);
        g.pose().popMatrix();
    }
}
