package io.github.sirschrolli.kingdomsatwar.client.dragon;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.sirschrolli.kingdomsatwar.client.gui.UiMotion;
import io.github.sirschrolli.kingdomsatwar.client.gui.UiTheme;
import io.github.sirschrolli.kingdomsatwar.client.hero.HeroButton;
import io.github.sirschrolli.kingdomsatwar.client.hero.HeroGui;
import io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonEntity;
import io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonMenu;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Das Drachenfenster (seit 2.0) im dunkelgoldenen Stil des Helden: links der Drache selbst – mit gedrückter Maus lässt er sich drehen – und daneben, was er trägt; rechts, wie
 * es ihm geht und was er tun soll; unten das eigene Inventar und die Satteltaschen.
 */
public class DragonScreen extends AbstractContainerScreen<DragonMenu> implements UiTheme.HeroStyle {
    private static final int VIEW_X0 = 36;
    private static final int VIEW_Y0 = 20;
    private static final int VIEW_X1 = 214;
    private static final int VIEW_Y1 = 132;
    private static final int HELP_X = 334;
    private static final int HELP_Y = 8;
    private static final int HELP = 7;
    private static final int CARD_X = 220;
    private static final int CARD_Y = 20;
    private static final int CARD_W = 122;
    private static final int CARD_H = 112;

    private long openedAt;
    private float spin = 40.0f;
    private boolean dragging;
    private final HeroButton[] orders = new HeroButton[3];

    public DragonScreen(DragonMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, DragonMenu.WIDTH, DragonMenu.HEIGHT);
        this.titleLabelX = (VIEW_X0 + VIEW_X1) / 2;
        this.titleLabelY = 7;
        this.inventoryLabelX = DragonMenu.INVENTORY_X;
        this.inventoryLabelY = DragonMenu.INVENTORY_Y - 11;
    }

    @Override
    protected void init() {
        super.init();
        if (this.openedAt == 0L) {
            this.openedAt = Util.getMillis();
        }
        for (int i = 0; i < 3; i++) {
            int order = i;
            this.orders[i] = this.addRenderableWidget(HeroButton.small(this.leftPos + CARD_X + 6, this.topPos + CARD_Y + 58 + i * 17, CARD_W - 12, 15,
                    Component.translatable("gui.kingdomsatwar.dragon.order." + i), button -> {
                        if (this.minecraft.gameMode != null) {
                            this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, order);
                        }
                    }));
        }
    }

    // =====================================================================================
    // Zeichnen
    // =====================================================================================

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        for (int i = 0; i < this.orders.length; i++) {
            if (this.orders[i] != null) {
                this.orders[i].active = this.menu.mayChange() && this.menu.mode() != i;
            }
        }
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
        g.blitSprite(RenderPipelines.GUI_TEXTURED, HeroGui.PANEL, x, y, DragonMenu.WIDTH, DragonMenu.HEIGHT);
        g.blitSprite(RenderPipelines.GUI_TEXTURED, HeroGui.INSET, x + VIEW_X0, y + VIEW_Y0, VIEW_X1 - VIEW_X0, VIEW_Y1 - VIEW_Y0);
        float cx = x + (VIEW_X0 + VIEW_X1) / 2.0f;
        DragonEntity dragon = this.menu.dragon();
        int glow = dragon == null ? 0xFFD9A0 : dragon.getBreed().color();
        float pulse = 0.5f + 0.5f * Mth.sin(HeroGui.seconds() * 1.3f);
        HeroGui.light(g, HeroGui.GLOW, cx, y + VIEW_Y0 + 56.0f, 150.0f, 0.0f, glow, 0.14f + 0.05f * pulse);
        HeroGui.shade(g, cx, y + VIEW_Y1 - 20.0f, 120.0f, 18.0f, 0.55f);
        g.blitSprite(RenderPipelines.GUI_TEXTURED, HeroGui.CARD, x + CARD_X, y + CARD_Y, CARD_W, CARD_H);
        for (Slot slot : this.menu.slots) {
            if (slot instanceof DragonMenu.BagSlot && !slot.isActive()) {
                continue;
            }
            frame(g, x + slot.x - 1, y + slot.y - 1, slot instanceof DragonMenu.WornSlot);
        }
        if (dragon != null) {
            this.drawDragon(g, dragon, a);
        }
        UiMotion.end(g);
    }

    private static void frame(GuiGraphicsExtractor g, int x, int y, boolean worn) {
        if (worn) {
            g.fill(x - 1, y - 1, x + 19, y + 19, 0x66B5832C);
        }
        g.fill(x, y, x + 18, y + 18, worn ? 0xFF6E5530 : 0xFF3B3450);
        g.fill(x, y, x + 17, y + 17, 0xFF0B0910);
        g.fill(x + 1, y + 1, x + 17, y + 17, worn ? 0xFF221A2E : 0xFF1A1623);
    }

    /** Der Drache, so wie er gerade steht oder fliegt, in seinem Rahmen; er wächst mit dem Fenster auf. */
    private void drawDragon(GuiGraphicsExtractor g, DragonEntity dragon, float a) {
        float e = UiMotion.open(this.openedAt);
        float s = 0.93f + 0.07f * e;
        float midX = this.width / 2.0f;
        float midY = this.height / 2.0f;
        float lift = 10.0f * (1.0f - e);
        int x0 = Math.round(midX + (this.leftPos + VIEW_X0 + 1 - midX) * s);
        int y0 = Math.round(midY + lift + (this.topPos + VIEW_Y0 + 1 - midY) * s);
        int x1 = Math.round(midX + (this.leftPos + VIEW_X1 - 1 - midX) * s);
        int y1 = Math.round(midY + lift + (this.topPos + VIEW_Y1 - 1 - midY) * s);
        Quaternionf rotation = new Quaternionf().rotateZ(Mth.PI);
        Quaternionf camera = new Quaternionf().rotateX(-12.0f * Mth.DEG_TO_RAD);
        rotation.mul(camera);
        EntityRenderer<? super DragonEntity, ?> renderer = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(dragon);
        // (derselbe Augenblick wie in der Welt dahinter, sonst ruckte er dort)
        EntityRenderState state = renderer.createRenderState(dragon, this.minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false));
        state.shadowPieces.clear();
        state.outlineColor = 0;
        float size = 1.0f;
        if (state instanceof LivingEntityRenderState living) {
            living.bodyRot = 180.0f + this.spin;
            living.nameTag = null;
            size = Math.max(0.05f, living.scale);
            living.boundingBoxWidth = living.boundingBoxWidth / size;
            living.boundingBoxHeight = living.boundingBoxHeight / size;
            living.scale = 1.0f;
        }
        Vector3f translation = new Vector3f(0.0f, dragon.isFlying() ? 2.0f : 2.15f, 0.0f);
        g.entity(state, (dragon.isFlying() ? 11.5f : 16.5f) * s, translation, rotation, camera, x0, y0, x1, y1);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int xm, int ym) {
        HeroGui.shade(g, this.titleLabelX, this.titleLabelY + 4.0f, this.font.width(this.title) + 26.0f, 14.0f, 0.5f);
        g.centeredText(this.font, this.title, this.titleLabelX, this.titleLabelY, HeroGui.GOLD);
        g.text(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY, HeroGui.MUTED, false);
        g.text(this.font, Component.translatable(this.menu.hasBags() ? "gui.kingdomsatwar.dragon.bags" : "gui.kingdomsatwar.dragon.no_bags"), DragonMenu.BAG_X,
                this.inventoryLabelY, HeroGui.MUTED, false);
        // oben rechts: was man alles mit ihm machen kann
        g.centeredText(this.font, Component.literal("?"), HELP_X, HELP_Y, this.overHelp(xm + this.leftPos, ym + this.topPos) ? 0xFFFFFFFF : HeroGui.GOLD);
        DragonEntity dragon = this.menu.dragon();
        if (dragon != null) {
            this.drawState(g, dragon);
            // sein Wesen, wie ein Schildchen unter dem Bild
            Component character = Component.translatable(dragon.character().translationKey());
            float middle = (VIEW_X0 + VIEW_X1) / 2.0f;
            HeroGui.shade(g, middle, VIEW_Y1 - 8.0f, this.font.width(character) + 30.0f, 14.0f, 0.6f);
            g.centeredText(this.font, character, (VIEW_X0 + VIEW_X1) / 2, VIEW_Y1 - 12, HeroGui.GOLD);
        }
        if (!this.menu.hasBags()) {
            int y = DragonMenu.BAG_Y + 4;
            for (net.minecraft.util.FormattedCharSequence line : this.font.split(Component.translatable("gui.kingdomsatwar.dragon.bags_hint"), 158)) {
                g.text(this.font, line, DragonMenu.BAG_X, y, 0xFF6F677F, false);
                y += 10;
            }
        }
    }

    /** Alter und Art, Leben, Wachstum. */
    private void drawState(GuiGraphicsExtractor g, DragonEntity dragon) {
        int x = CARD_X + 7;
        int y = CARD_Y + 6;
        int w = CARD_W - 14;
        Component kind = Component.translatable("gui.kingdomsatwar.dragon.stage." + dragon.getStage().number());
        g.text(this.font, kind, x, y, HeroGui.TEXT, false);
        Component life = Component.translatable("gui.kingdomsatwar.dragon.life", Math.round(dragon.getHealth()), Math.round(dragon.getMaxHealth()));
        g.text(this.font, life, x, y + 11, HeroGui.MUTED, false);
        float share = dragon.getHealth() / Math.max(1.0f, dragon.getMaxHealth());
        HeroGui.bar(g, x, y + 21, w, 7, share, share, 0.0f, share < 0.3f ? 0xFFE0503C : 0xFF6BC45A);
        boolean grown = dragon.getStage().isLast();
        Component growth = grown ? Component.translatable("gui.kingdomsatwar.dragon.grown")
                : Component.translatable("gui.kingdomsatwar.dragon.growth", Math.round(this.menu.growth() * 100.0f));
        g.text(this.font, growth, x, y + 31, HeroGui.MUTED, false);
        HeroGui.bar(g, x, y + 41, w, 6, this.menu.growth(), this.menu.growth(), 0.0f, HeroGui.GOLD);
    }

    @Override
    protected void extractTooltip(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        super.extractTooltip(g, mouseX, mouseY);
        if (!this.menu.getCarried().isEmpty()) {
            return;
        }
        if (this.overHelp(mouseX, mouseY)) {
            java.util.List<Component> lines = new java.util.ArrayList<>();
            lines.add(Component.translatable("gui.kingdomsatwar.dragon.help").withStyle(net.minecraft.ChatFormatting.GOLD));
            for (int i = 1; i <= HELP; i++) {
                lines.add(Component.translatable("gui.kingdomsatwar.dragon.help." + i).withStyle(net.minecraft.ChatFormatting.GRAY));
            }
            String fly = "gui.kingdomsatwar.dragon.help.fly";
            lines.add(Component.empty());
            lines.add(Component.translatable(fly, Component.keybind("key.sprint")).withStyle(net.minecraft.ChatFormatting.GOLD));
            lines.add(Component.translatable(fly + ".1", Component.keybind("key.forward")).withStyle(net.minecraft.ChatFormatting.GRAY));
            lines.add(Component.translatable(fly + ".2", Component.keybind("key.left"), Component.keybind("key.right")).withStyle(net.minecraft.ChatFormatting.GRAY));
            lines.add(Component.translatable(fly + ".3", Component.keybind("key.back")).withStyle(net.minecraft.ChatFormatting.GRAY));
            lines.add(Component.translatable(fly + ".4", Component.keybind("key.jump")).withStyle(net.minecraft.ChatFormatting.GRAY));
            lines.add(Component.empty());
            lines.add(Component.translatable("gui.kingdomsatwar.dragon.help.leap", Component.keybind("key.jump")).withStyle(net.minecraft.ChatFormatting.GRAY));
            g.setComponentTooltipForNextFrame(this.font, lines, mouseX, mouseY);
        } else if (this.hoveredSlot instanceof DragonMenu.WornSlot slot && !slot.hasItem()) {
            g.setTooltipForNextFrame(this.font, Component.translatable("gui.kingdomsatwar.dragon.slot." + slot.kind()), mouseX, mouseY);
        } else if (this.hoveredSlot == null && this.overDragon(mouseX, mouseY) && !this.dragging && this.menu.dragon() != null
                && mouseY - this.topPos >= VIEW_Y1 - 16) {
            DragonEntity dragon = this.menu.dragon();
            String key = dragon.character().translationKey();
            java.util.List<Component> lines = new java.util.ArrayList<>(java.util.List.of(Component.translatable(key).withStyle(net.minecraft.ChatFormatting.GOLD),
                    Component.translatable(key + ".does").withStyle(net.minecraft.ChatFormatting.GRAY),
                    Component.translatable(key + ".likes").withStyle(net.minecraft.ChatFormatting.GRAY)));
            if (dragon.scars() > 0) {
                lines.add(Component.translatable("gui.kingdomsatwar.dragon.scars", dragon.scars()).withStyle(net.minecraft.ChatFormatting.WHITE));
            }
            if (dragon.rings() > 0) {
                lines.add(Component.translatable("gui.kingdomsatwar.dragon.rings", dragon.rings()).withStyle(net.minecraft.ChatFormatting.WHITE));
            }
            g.setComponentTooltipForNextFrame(this.font, lines, mouseX, mouseY);
        } else if (this.hoveredSlot == null && this.overDragon(mouseX, mouseY) && !this.dragging) {
            g.setTooltipForNextFrame(this.font, Component.translatable("gui.kingdomsatwar.dragon.turn"), mouseX, mouseY);
        } else if (this.menu.dragon() != null && mouseX - this.leftPos >= CARD_X && mouseX - this.leftPos < CARD_X + CARD_W && mouseY - this.topPos >= CARD_Y
                && mouseY - this.topPos < CARD_Y + 56) {
            DragonEntity dragon = this.menu.dragon();
            g.setComponentTooltipForNextFrame(this.font, java.util.List.of(
                    Component.translatable("gui.kingdomsatwar.dragon.attack", Math.round(dragon.getAttributeValue(Attributes.ATTACK_DAMAGE))),
                    Component.translatable("gui.kingdomsatwar.dragon.armor", Math.round(dragon.getAttributeValue(Attributes.ARMOR)))), mouseX, mouseY);
        }
    }

    // =====================================================================================
    // Eingaben
    // =====================================================================================

    private boolean overHelp(double mouseX, double mouseY) {
        return Math.abs(mouseX - this.leftPos - HELP_X) < 7.0 && Math.abs(mouseY - this.topPos - HELP_Y - 4) < 7.0;
    }

    private boolean overDragon(double mouseX, double mouseY) {
        double rx = mouseX - this.leftPos;
        double ry = mouseY - this.topPos;
        return rx >= VIEW_X0 && rx < VIEW_X1 && ry >= VIEW_Y0 && ry < VIEW_Y1;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT && this.overDragon(event.x(), event.y()) && this.menu.getCarried().isEmpty()) {
            this.dragging = true;
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (this.dragging) {
            this.spin = (this.spin + (float) dx * 1.6f) % 360.0f;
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
}
