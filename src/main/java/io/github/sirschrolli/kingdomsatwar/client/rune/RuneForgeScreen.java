package io.github.sirschrolli.kingdomsatwar.client.rune;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.gui.UiMotion;
import io.github.sirschrolli.kingdomsatwar.client.gui.UiTheme;
import io.github.sirschrolli.kingdomsatwar.rune.Rune;
import io.github.sirschrolli.kingdomsatwar.rune.RuneEffects;
import io.github.sirschrolli.kingdomsatwar.rune.RuneForgeMenu;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.Inventory;

/**
 * Das Fenster der Runenschmiede: dunkler Tiefenschiefer mit Goldrand. Oben die Tafel mit der Rune im mittleren Fach – groß in ihrer
 * Farbe, daneben Name, Bedeutung und Wirkung –, darunter Stück, Runenstein und Ergebnis, und was das Einsetzen kostet.
 */
public class RuneForgeScreen extends AbstractContainerScreen<RuneForgeMenu> implements UiTheme.HeroStyle {
    static final Identifier TEXTURE = KingdomsAtWar.id("textures/gui/rune_forge.png");
    private static final int WIDTH = 176;
    private static final int HEIGHT = 166;
    // im Bild: der leuchtende Pfeil, das rote Kreuz, die großen Runen (weiß, gefärbt beim Zeichnen) und ihr Schein
    private static final int ARROW_U = 176;
    private static final int ARROW_V = 0;
    private static final int ARROW_W = 24;
    private static final int ARROW_H = 17;
    private static final int CROSS_U = 176;
    private static final int CROSS_V = 17;
    private static final int CROSS_SIZE = 16;
    private static final int GLYPH_V = 166;
    private static final int GLYPH_W = 16;
    private static final int GLYPH_H = 20;
    private static final int HALO_U = 200;
    private static final int HALO_V = 0;
    private static final int HALO_SIZE = 32;
    // die Tafel oben
    private static final int PLATE_X = 8;
    private static final int PLATE_Y = 15;
    private static final int PLATE_W = 160;
    private static final int TEXT_X = 36;
    private static final int ARROW_X = 101;
    private static final int ARROW_Y = 44;
    /** Die Zeile unter den Fächern: was es kostet, oder warum es nicht geht. */
    private static final int COST_Y = 65;

    private static final int GOLD = 0xFFE9C878;
    private static final int TEXT = 0xFFEDE6D6;
    private static final int MUTED = 0xFF9E978A;
    private static final int GOOD = 0xFF9CF08A;
    private static final int BAD = 0xFFFF7A6A;

    private long openedAt;

    public RuneForgeScreen(RuneForgeMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, WIDTH, HEIGHT);
        this.titleLabelX = 8;
        this.titleLabelY = 6;
        this.inventoryLabelX = 8;
        this.inventoryLabelY = 74;
    }

    @Override
    protected void init() {
        super.init();
        if (this.openedAt == 0L) {
            this.openedAt = Util.getMillis();
        }
    }

    @Override
    public void containerTick() {
        super.containerTick();
        this.minecraft.player.experienceDisplayStartTick = this.minecraft.player.tickCount;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        UiMotion.begin(g, this.openedAt, this.width / 2.0f, this.height / 2.0f);
        try {
            super.extractRenderState(g, mouseX, mouseY, a);
        } finally {
            UiMotion.end(g);
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractBackground(g, mouseX, mouseY, a);
        UiMotion.begin(g, this.openedAt, this.width / 2.0f, this.height / 2.0f);
        int x = this.leftPos;
        int y = this.topPos;
        g.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, x, y, 0.0f, 0.0f, WIDTH, HEIGHT, 256, 256);
        long now = Util.getMillis();
        Rune rune = this.menu.rune();
        if (rune != null) {
            // die Rune groß auf der Tafel, mit pulsierendem Schein
            float pulse = 0.5f + 0.5f * Mth.sin(now / 420.0f);
            int gx = x + PLATE_X + 5;
            int gy = y + PLATE_Y + 3;
            g.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, gx + GLYPH_W / 2 - HALO_SIZE / 2, gy + GLYPH_H / 2 - HALO_SIZE / 2, HALO_U, HALO_V,
                    HALO_SIZE, HALO_SIZE, 256, 256, ARGB.color(Math.round(90 + 90 * pulse), rune.color()));
            g.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, gx, gy, rune.ordinal() * GLYPH_W, GLYPH_V, GLYPH_W, GLYPH_H, 256, 256,
                    ARGB.color(255, ARGB.srgbLerp(0.25f * pulse, rune.color(), 0xFFFFFF)));
        }
        if (this.menu.cost() > 0) {
            float pulse = 0.82f + 0.18f * Mth.sin(now / 300.0f);
            int color = rune != null ? ARGB.srgbLerp(0.35f, rune.color(), 0xFFFFFF) : 0xFFFFFF;
            g.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, x + ARROW_X, y + ARROW_Y, ARROW_U, ARROW_V, ARROW_W, ARROW_H, 256, 256,
                    ARGB.color(Math.round(255 * pulse), color));
        } else if (this.menu.problem() != RuneForgeMenu.Problem.NONE) {
            g.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, x + ARROW_X + 4, y + ARROW_Y, CROSS_U, CROSS_V, CROSS_SIZE, CROSS_SIZE, 256, 256);
        }
        UiMotion.end(g);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int xm, int ym) {
        g.text(this.font, this.title, this.titleLabelX, this.titleLabelY, GOLD, false);
        g.text(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY, MUTED, false);
        Rune rune = this.menu.rune();
        int width = PLATE_W - (TEXT_X - PLATE_X) - 4;
        if (rune == null) {
            this.small(g, Component.translatable("gui.kingdomsatwar.rune_forge.hint"), TEXT_X, PLATE_Y + 5, width, MUTED, 3);
        } else {
            Component name = Component.empty().append(rune.displayName()).append(" – ").append(rune.meaning());
            g.text(this.font, name, TEXT_X, PLATE_Y + 4, ARGB.color(255, rune.color()), false);
            this.small(g, rune.effect(), TEXT_X, PLATE_Y + 13, width, TEXT, 2);
        }
        // darunter: was es kostet – oder warum es nicht geht
        RuneForgeMenu.Problem problem = this.menu.problem();
        Component line = null;
        int color = MUTED;
        if (this.menu.cost() > 0) {
            boolean free = this.minecraft.player.hasInfiniteMaterials();
            boolean enough = free || this.minecraft.player.experienceLevel >= this.menu.cost();
            line = Component.translatable("gui.kingdomsatwar.rune_forge.cost", this.menu.cost());
            color = enough ? GOOD : BAD;
            Rune old = RuneEffects.of(this.menu.item());
            if (old != null && old != rune) {
                Component replace = Component.translatable("gui.kingdomsatwar.rune_forge.replaces", Component.literal(old.glyph() + " ")
                        .append(old.displayName()));
                g.text(this.font, replace, PLATE_X, COST_Y, MUTED, false);
            }
        } else if (problem == RuneForgeMenu.Problem.WRONG_KIND && rune != null) {
            line = Component.translatable(rune.forWeapons() ? "gui.kingdomsatwar.rune_forge.weapon_only" : "gui.kingdomsatwar.rune_forge.armor_only");
            color = BAD;
        } else if (problem == RuneForgeMenu.Problem.SAME_RUNE) {
            line = Component.translatable("gui.kingdomsatwar.rune_forge.same");
            color = BAD;
        } else if (problem == RuneForgeMenu.Problem.CURSED) {
            line = Component.translatable("gui.kingdomsatwar.rune_forge.cursed");
            color = BAD;
        }
        if (line != null) {
            int w = this.font.width(line);
            g.text(this.font, line, WIDTH - 8 - w, COST_Y, color, false);
        }
    }

    /** Ein Text in drei Viertel der Größe, auf höchstens {@code lines} Zeilen umbrochen. */
    private void small(GuiGraphicsExtractor g, Component text, int x, int y, int width, int color, int lines) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(0.75f, 0.75f);
        List<FormattedCharSequence> split = this.font.split(text, Math.round(width / 0.75f));
        int ly = 0;
        for (FormattedCharSequence part : split.subList(0, Math.min(lines, split.size()))) {
            g.text(this.font, part, 0, ly, color, false);
            ly += 9;
        }
        g.pose().popMatrix();
    }
}
