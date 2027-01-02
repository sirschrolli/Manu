package io.github.sirschrolli.kingdomsatwar.client.glass;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.glass.GlassBenchMenu;
import io.github.sirschrolli.kingdomsatwar.glass.StainedWindowItem;
import io.github.sirschrolli.kingdomsatwar.glass.WindowPattern;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;

/**
 * Das Fenster des Glasbläsertischs (seit 3.2.14): links die Scheiben und die beiden Farbstoffe, in der Mitte die zwölf Muster – jedes
 * schon in den Farben, die gerade bereitliegen –, rechts die fertigen Fenster.
 */
public class GlassBenchScreen extends AbstractContainerScreen<GlassBenchMenu> {
    private static final Identifier BACKGROUND = KingdomsAtWar.id("textures/gui/glass_bench.png");
    /** Linke obere Ecke des ersten Musterknopfs; vier Knöpfe je Reihe, je 18 Pixel. */
    private static final int GRID_X = 49;
    private static final int GRID_Y = 15;
    private static final int CELL = 18;
    private static final int COLUMNS = 4;

    public GlassBenchScreen(GlassBenchMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 176, 166);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractBackground(g, mouseX, mouseY, a);
        int x = this.leftPos;
        int y = this.topPos;
        g.blit(RenderPipelines.GUI_TEXTURED, BACKGROUND, x, y, 0.0f, 0.0f, this.imageWidth, this.imageHeight, 256, 256);
        // Schattenbilder der leeren Plätze
        this.ghost(g, GlassBenchMenu.GLASS, 176);
        this.ghost(g, GlassBenchMenu.GROUND, 192);
        this.ghost(g, GlassBenchMenu.FIGURE, 208);
        // die Muster, jedes in den Farben, die bereitliegen
        WindowPattern selected = this.menu.selected();
        int hovered = this.cellAt(mouseX, mouseY);
        for (WindowPattern pattern : WindowPattern.values()) {
            int i = pattern.ordinal();
            int cx = x + GRID_X + (i % COLUMNS) * CELL;
            int cy = y + GRID_Y + (i / COLUMNS) * CELL;
            float u = pattern == selected ? 36.0f : i == hovered ? 18.0f : 0.0f;
            g.blit(RenderPipelines.GUI_TEXTURED, BACKGROUND, cx, cy, u, 166.0f, CELL, CELL, 256, 256);
            g.item(this.preview(pattern), cx + 1, cy + 1);
        }
    }

    private void ghost(GuiGraphicsExtractor g, int index, int u) {
        Slot slot = this.menu.getSlot(index);
        if (!slot.hasItem()) {
            g.blit(RenderPipelines.GUI_TEXTURED, BACKGROUND, this.leftPos + slot.x, this.topPos + slot.y, (float) u, 0.0f, 16, 16, 256, 256);
        }
    }

    /** Das Muster in den Farben der bereitliegenden Farbstoffe (fehlt einer, in den Farben des Musters). */
    private ItemStack preview(WindowPattern pattern) {
        DyeColor ground = GlassBenchMenu.dye(this.menu.ground());
        DyeColor figure = GlassBenchMenu.dye(this.menu.figure());
        return StainedWindowItem.of(pattern, ground != null ? ground : pattern.ground(), figure != null ? figure : pattern.figure(), 1);
    }

    /** Welcher Musterknopf unter der Maus liegt (oder -1). */
    private int cellAt(double mouseX, double mouseY) {
        double mx = mouseX - this.leftPos - GRID_X;
        double my = mouseY - this.topPos - GRID_Y;
        if (mx < 0 || my < 0) {
            return -1;
        }
        int col = (int) (mx / CELL);
        int row = (int) (my / CELL);
        int i = row * COLUMNS + col;
        return col < COLUMNS && i < WindowPattern.values().length ? i : -1;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        int i = this.cellAt(event.x(), event.y());
        // (seit Minecraft 26 zählen die Maustasten ab 1 – die linke ist MOUSE_BUTTON_LEFT, nicht mehr 0)
        if (i >= 0 && event.button() == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT) {
            this.choose(WindowPattern.values()[i]);
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    /** Ein Muster wählen (auch für Vorführungen ohne Maus). */
    public void choose(WindowPattern pattern) {
        if (this.menu.clickMenuButton(this.minecraft.player, pattern.ordinal())) {
            this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, pattern.ordinal());
            this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_STONECUTTER_SELECT_RECIPE, 1.0f));
        }
    }

    @Override
    protected void extractTooltip(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        super.extractTooltip(g, mouseX, mouseY);
        if (!this.menu.getCarried().isEmpty()) {
            return;
        }
        int i = this.cellAt(mouseX, mouseY);
        if (i >= 0) {
            WindowPattern pattern = WindowPattern.values()[i];
            g.setTooltipForNextFrame(this.font, List.of(Component.translatable(pattern.translationKey()).getVisualOrderText(),
                    Component.translatable("gui.kingdomsatwar.glass_bench.choose").withStyle(ChatFormatting.GRAY).getVisualOrderText()),
                    mouseX, mouseY);
            return;
        }
        if (this.hoveredSlot != null && !this.hoveredSlot.hasItem() && this.hoveredSlot.index <= GlassBenchMenu.FIGURE) {
            String key = switch (this.hoveredSlot.index) {
                case GlassBenchMenu.GLASS -> "gui.kingdomsatwar.glass_bench.glass";
                case GlassBenchMenu.GROUND -> "gui.kingdomsatwar.glass_bench.ground";
                default -> "gui.kingdomsatwar.glass_bench.figure";
            };
            g.setTooltipForNextFrame(this.font, Component.translatable(key), mouseX, mouseY);
        }
    }
}
