package io.github.sirschrolli.kingdomsatwar.client.accessory;

import io.github.sirschrolli.kingdomsatwar.accessory.Accessory;
import io.github.sirschrolli.kingdomsatwar.accessory.AccessoryItem;
import io.github.sirschrolli.kingdomsatwar.accessory.AccessoryMenu;
import io.github.sirschrolli.kingdomsatwar.accessory.AccessorySlot;
import io.github.sirschrolli.kingdomsatwar.accessory.AccessoryStat;
import io.github.sirschrolli.kingdomsatwar.accessory.Worn;
import io.github.sirschrolli.kingdomsatwar.backpack.BackpackItem;
import io.github.sirschrolli.kingdomsatwar.client.ModKeyMappings;
import io.github.sirschrolli.kingdomsatwar.client.gui.UiMotion;
import io.github.sirschrolli.kingdomsatwar.client.gui.UiTheme;
import io.github.sirschrolli.kingdomsatwar.client.hero.HeroGui;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Das Zubehörfenster (seit 2.0) im dunkelgoldenen Stil des Helden:
 * <ul>
 *     <li>in der Mitte der Held – er schaut der Maus nach, und mit gedrückter Maus lässt er sich drehen (so sieht man auch den
 *     Rucksack auf seinem Rücken);</li>
 *     <li>links von ihm zwei Amulette und zwei Ringe, rechts der Rücken, zwei Armreife und der Gürtel – leere Plätze zeigen den
 *     Umriss dessen, was hineingehört;</li>
 *     <li>unter ihm die Kleidung aus der Schneiderei (seit 2.2): Kapuze, Wappenrock und Umhang;</li>
 *     <li>rechts die Wirkungen von allem, was er trägt (zusammengezählt; gleiche Teile wirken nur einmal);</li>
 *     <li>unten das Inventar.</li>
 * </ul>
 */
public class AccessoryScreen extends AbstractContainerScreen<AccessoryMenu> implements UiTheme.HeroStyle {
    private static final int WIDTH = 338;
    private static final int HEIGHT = 226;
    private static final int DOLL_X0 = 30;
    private static final int DOLL_Y0 = 20;
    private static final int DOLL_X1 = 148;
    private static final int DOLL_Y1 = 102;
    private static final int PANEL_X = 180;
    private static final int PANEL_Y = 20;
    private static final int PANEL_W = 150;
    private static final int PANEL_H = 198;

    private static final int BAD = 0xFFFF7A6A;
    private static final int SPECIAL = 0xFFF2C14E;
    private static final int WARN = 0xFFFFB25C;

    private long openedAt;
    /** Wie weit der Held gedreht ist (Grad) und ob er gerade gedreht wird. */
    private float spin;
    private boolean dragging;

    public AccessoryScreen(AccessoryMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, WIDTH, HEIGHT);
        this.titleLabelX = (8 + 170) / 2;
        this.titleLabelY = 8;
        this.inventoryLabelX = 8;
        this.inventoryLabelY = AccessoryMenu.INVENTORY_Y - 11;
    }

    @Override
    protected void init() {
        super.init();
        if (this.openedAt == 0L) {
            this.openedAt = Util.getMillis();
        }
    }

    // =====================================================================================
    // Zeichnen
    // =====================================================================================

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
        g.blitSprite(RenderPipelines.GUI_TEXTURED, HeroGui.PANEL, x, y, WIDTH, HEIGHT);
        // der Held in seinem Rahmen, dahinter ein warmes Licht und ein Schatten unter den Füßen
        g.blitSprite(RenderPipelines.GUI_TEXTURED, HeroGui.INSET, x + DOLL_X0, y + DOLL_Y0, DOLL_X1 - DOLL_X0, DOLL_Y1 - DOLL_Y0);
        float cx = x + (DOLL_X0 + DOLL_X1) / 2.0f;
        float pulse = 0.5f + 0.5f * Mth.sin(HeroGui.seconds() * 1.3f);
        HeroGui.light(g, HeroGui.GLOW, cx, y + DOLL_Y0 + 38.0f, 104.0f, 0.0f, 0xFFD9A0, 0.16f + 0.05f * pulse);
        HeroGui.shade(g, cx, y + DOLL_Y1 - 12.0f, 54.0f, 12.0f, 0.55f);
        // die Wirkungen
        g.blitSprite(RenderPipelines.GUI_TEXTURED, HeroGui.CARD, x + PANEL_X, y + PANEL_Y, PANEL_W, PANEL_H);
        // die Plätze
        for (Slot slot : this.menu.slots) {
            slotFrame(g, x + slot.x - 1, y + slot.y - 1, slot instanceof AccessoryMenu.WornSlot);
        }
        UiMotion.end(g);
        this.drawHero(g, mouseX, mouseY);
    }

    /** Ein Platz: dunkel eingelassen, oben links Schatten, unten rechts Licht; die Zubehörplätze mit goldenem Saum. */
    private static void slotFrame(GuiGraphicsExtractor g, int x, int y, boolean accessory) {
        if (accessory) {
            g.fill(x - 1, y - 1, x + 19, y + 19, 0x66B5832C);
        }
        g.fill(x, y, x + 18, y + 18, accessory ? 0xFF6E5530 : 0xFF3B3450);
        g.fill(x, y, x + 17, y + 17, 0xFF0B0910);
        g.fill(x + 1, y + 1, x + 17, y + 17, accessory ? 0xFF221A2E : 0xFF1A1623);
    }

    /**
     * Der Held: wie im Inventar von Minecraft, aber drehbar. Während das Fenster aufgeht, wächst er mit (das Bild des Helden
     * folgt der Bewegung des Fensters nicht von selbst).
     */
    private void drawHero(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        LivingEntity player = this.minecraft.player;
        if (player == null) {
            return;
        }
        float e = UiMotion.open(this.openedAt);
        float s = 0.93f + 0.07f * e;
        float midX = this.width / 2.0f;
        float midY = this.height / 2.0f;
        float lift = 10.0f * (1.0f - e);
        int x0 = Math.round(midX + (this.leftPos + DOLL_X0 + 1 - midX) * s);
        int y0 = Math.round(midY + lift + (this.topPos + DOLL_Y0 + 1 - midY) * s);
        int x1 = Math.round(midX + (this.leftPos + DOLL_X1 - 1 - midX) * s);
        int y1 = Math.round(midY + lift + (this.topPos + DOLL_Y1 - 1 - midY) * s);
        float centerX = (x0 + x1) / 2.0f;
        float centerY = (y0 + y1) / 2.0f;
        float lookX = (float) Math.atan((centerX - mouseX) / 40.0f);
        float lookY = (float) Math.atan((centerY - 18.0f - mouseY) / 40.0f);
        Quaternionf rotation = new Quaternionf().rotateZ(Mth.PI);
        Quaternionf camera = new Quaternionf().rotateX(lookY * 20.0f * Mth.DEG_TO_RAD);
        rotation.mul(camera);
        EntityRenderer<? super LivingEntity, ?> renderer = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(player);
        EntityRenderState state = renderer.createRenderState(player, 1.0f);
        state.shadowPieces.clear();
        state.outlineColor = 0;
        if (state instanceof LivingEntityRenderState living) {
            // von hinten (gedreht) schaut er nicht mehr der Maus nach
            float facing = Mth.cos(this.spin * Mth.DEG_TO_RAD);
            living.bodyRot = 180.0f + this.spin + lookX * 12.0f * facing;
            living.yRot = lookX * 22.0f * facing;
            living.xRot = living.pose != Pose.FALL_FLYING ? -lookY * 20.0f * Math.max(0.0f, facing) : 0.0f;
            living.boundingBoxWidth = living.boundingBoxWidth / living.scale;
            living.boundingBoxHeight = living.boundingBoxHeight / living.scale;
            living.scale = 1.0f;
        }
        Vector3f translation = new Vector3f(0.0f, state.boundingBoxHeight / 2.0f + 0.0625f, 0.0f);
        g.entity(state, 37.0f * s, translation, rotation, camera, x0, y0, x1, y1);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int xm, int ym) {
        HeroGui.shade(g, this.titleLabelX, this.titleLabelY + 4.0f, this.font.width(this.title) + 26.0f, 14.0f, 0.5f);
        g.centeredText(this.font, this.title, this.titleLabelX, this.titleLabelY, HeroGui.GOLD);
        g.text(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY, HeroGui.MUTED, false);
        this.drawEffects(g);
    }

    /** Eine Zeile der Wirkungen: Text und Farbe. */
    private record Line(Component text, int color) {}

    /** Die Wirkungen rechts: Kopf, die Zeilen (passen sie nicht, werden sie kleiner) und unten der Hinweis. */
    private void drawEffects(GuiGraphicsExtractor g) {
        int x = PANEL_X + 9;
        int top = PANEL_Y + 8;
        int w = PANEL_W - 18;
        g.text(this.font, Component.translatable("gui.kingdomsatwar.accessories.effects"), x, top, HeroGui.GOLD, false);
        g.fill(x, top + 11, x + w, top + 12, 0x55F2C14E);
        List<ItemStack> stacks = new ArrayList<>();
        for (int i = 0; i < AccessorySlot.SIZE; i++) {
            stacks.add(this.menu.worn(i));
        }
        List<Line> lines = new ArrayList<>();
        ItemStack back = stacks.get(AccessorySlot.BACK.first());
        if (back.getItem() instanceof BackpackItem backpack) {
            lines.add(new Line(Component.translatable("gui.kingdomsatwar.accessories.backpack", backpack.rows() * 9,
                    Component.keybind(ModKeyMappings.BACKPACK.getName())), SPECIAL));
        }
        // die Kleidung aus der Schneiderei (seit 2.2): ohne Wirkung, aber mit Wappen
        for (AccessorySlot clothes : new AccessorySlot[] {AccessorySlot.HOOD, AccessorySlot.TABARD, AccessorySlot.CLOAK}) {
            ItemStack worn = stacks.get(clothes.first());
            if (!worn.isEmpty()) {
                boolean arms = !io.github.sirschrolli.kingdomsatwar.tailoring.GarmentItem.patterns(worn).layers().isEmpty();
                lines.add(new Line(Component.translatable(arms ? "gui.kingdomsatwar.accessories.garment_arms" : "gui.kingdomsatwar.accessories.garment",
                        worn.getHoverName()), HeroGui.MUTED));
            }
        }
        Map<AccessoryStat, Double> totals = Worn.totals(Worn.active(stacks));
        for (Map.Entry<AccessoryStat, Double> entry : totals.entrySet()) {
            AccessoryStat stat = entry.getKey();
            double value = entry.getValue();
            if (Math.abs(value) < 1e-9) {
                continue;
            }
            int color = stat.attribute() == null ? SPECIAL : stat.good(value) ? HeroGui.GOOD : BAD;
            lines.add(new Line(stat.describe(value), color));
        }
        int listTop = top + 18;
        int footer = PANEL_Y + PANEL_H - 9;
        // unten: gleiche Teile wirken nur einmal (orange, wenn gerade eins doppelt getragen wird)
        boolean twice = twice(stacks);
        Component note = Component.translatable(twice ? "gui.kingdomsatwar.accessories.twice" : "gui.kingdomsatwar.accessories.once");
        List<FormattedCharSequence> noteLines = this.font.split(note, w);
        int noteTop = footer - noteLines.size() * 9;
        if (lines.isEmpty()) {
            int yy = listTop;
            for (FormattedCharSequence part : this.font.split(Component.translatable("gui.kingdomsatwar.accessories.none"), w)) {
                g.text(this.font, part, x, yy, HeroGui.MUTED, false);
                yy += 10;
            }
        } else {
            // erst umbrechen, dann messen: passt es nicht, wird der Block kleiner gezeichnet
            List<FormattedCharSequence> parts = new ArrayList<>();
            List<Integer> colors = new ArrayList<>();
            List<Boolean> first = new ArrayList<>();
            for (Line line : lines) {
                List<FormattedCharSequence> split = this.font.split(line.text(), w - 8);
                for (int k = 0; k < split.size(); k++) {
                    parts.add(split.get(k));
                    colors.add(line.color());
                    first.add(k == 0);
                }
            }
            int lineH = 10;
            int available = noteTop - 6 - listTop;
            float scale = Math.min(1.0f, available / (float) (parts.size() * lineH));
            g.pose().pushMatrix();
            g.pose().translate(x, listTop);
            g.pose().scale(scale, scale);
            for (int k = 0; k < parts.size(); k++) {
                int yy = k * lineH;
                if (first.get(k)) {
                    // ein kleiner Rhombus als Aufzählungszeichen
                    int c = colors.get(k);
                    g.fill(1, yy + 3, 4, yy + 4, c);
                    g.fill(2, yy + 2, 3, yy + 5, c);
                }
                g.text(this.font, parts.get(k), 8, yy, colors.get(k), false);
            }
            g.pose().popMatrix();
        }
        int ny = noteTop;
        g.fill(x, ny - 4, x + w, ny - 3, 0x33F2C14E);
        for (FormattedCharSequence part : noteLines) {
            g.text(this.font, part, x, ny, twice ? WARN : HeroGui.MUTED, false);
            ny += 9;
        }
    }

    /** Trägt der Held ein Teil doppelt? */
    private static boolean twice(List<ItemStack> stacks) {
        Map<Accessory, Integer> count = new EnumMap<>(Accessory.class);
        for (ItemStack stack : stacks) {
            if (stack.getItem() instanceof AccessoryItem item && count.merge(item.accessory(), 1, Integer::sum) > 1) {
                return true;
            }
        }
        return false;
    }

    @Override
    protected void extractTooltip(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        super.extractTooltip(g, mouseX, mouseY);
        if (!this.menu.getCarried().isEmpty()) {
            return;
        }
        if (this.hoveredSlot instanceof AccessoryMenu.WornSlot slot && !slot.hasItem()) {
            g.setTooltipForNextFrame(this.font, Component.translatable(slot.type().translationKey()), mouseX, mouseY);
        } else if (this.hoveredSlot == null && this.overDoll(mouseX, mouseY) && !this.dragging) {
            g.setTooltipForNextFrame(this.font, Component.translatable("gui.kingdomsatwar.accessories.turn"), mouseX, mouseY);
        }
    }

    // =====================================================================================
    // Eingaben
    // =====================================================================================

    private boolean overDoll(double mouseX, double mouseY) {
        double rx = mouseX - this.leftPos;
        double ry = mouseY - this.topPos;
        return rx >= DOLL_X0 && rx < DOLL_X1 && ry >= DOLL_Y0 && ry < DOLL_Y1;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        // (seit Minecraft 26 zählen die Maustasten ab 1 – die linke ist MOUSE_BUTTON_LEFT, nicht mehr 0)
        if (event.button() == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT && this.overDoll(event.x(), event.y())
                && this.menu.getCarried().isEmpty()) {
            this.dragging = true;
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (this.dragging) {
            this.spin = (this.spin + (float) dx * 2.2f) % 360.0f;
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (this.dragging) {
            this.dragging = false;
            return true;
        }
        return super.mouseReleased(event);
    }

    /** Dreht den Helden (für die Vorführung, sonst mit der Maus). */
    public void turn(float degrees) {
        this.spin = degrees;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (ModKeyMappings.ACCESSORIES.matches(event)) {
            this.onClose();
            return true;
        }
        return super.keyPressed(event);
    }
}
