package io.github.sirschrolli.kingdomsatwar.client.army;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.gui.UiMotion;
import io.github.sirschrolli.kingdomsatwar.client.gui.UiTheme;
import io.github.sirschrolli.kingdomsatwar.client.town.Parchment;
import io.github.sirschrolli.kingdomsatwar.client.town.WoodButton;
import io.github.sirschrolli.kingdomsatwar.network.RefugeeAnswerPayload;
import io.github.sirschrolli.kingdomsatwar.network.RefugeeViewPayload;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.ruin.Refugees;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/** Flüchtlinge bitten um Aufnahme (Teil 10): oben sie selbst vor ihrem brennenden Dorf, darunter ihre Bitte, und was man antworten kann. */
public class RefugeeScreen extends Screen implements UiTheme.ParchmentStyle {
    private static final Identifier PICTURE = KingdomsAtWar.id("textures/gui/ruin/familie.png");
    private static final int WIDTH = ArmyWidgets.WIDTH;
    private static final int HEIGHT = ArmyWidgets.HEIGHT;
    static final int PIC_W = 296;
    static final int PIC_H = 84;

    private final RefugeeViewPayload view;
    private long openedAt;
    private int left;
    private int top;

    public RefugeeScreen(RefugeeViewPayload view) {
        super(Component.translatable("gui.kingdomsatwar.refugees.title"));
        this.view = view;
    }

    static void open(RefugeeViewPayload view) {
        Minecraft.getInstance().gui.setScreen(new RefugeeScreen(view));
    }

    private void answer(int choice) {
        ClientPacketDistributor.sendToServer(new RefugeeAnswerPayload(this.view.group(), choice));
        this.onClose();
    }

    @Override
    protected void init() {
        if (this.openedAt == 0L) {
            this.openedAt = Util.getMillis();
        }
        this.left = (this.width - WIDTH) / 2;
        this.top = (this.height - HEIGHT) / 2;
        int y = this.top + 188;
        int third = (WIDTH - 24 - 8) / 3;
        WoodButton in = this.addRenderableWidget(new WoodButton(this.left + 12, y, third, 18, Component.translatable("gui.kingdomsatwar.refugees.take_in"), b -> this.answer(Refugees.TAKE_IN))
                .icon(new ItemStack(Items.BED.pick(net.minecraft.world.item.DyeColor.RED))));
        in.active = !this.view.guests();
        in.setTooltip(Tooltip.create(Component.translatable("gui.kingdomsatwar.refugees.take_in.tip")));
        WoodButton feed = this.addRenderableWidget(new WoodButton(this.left + 16 + third, y, third, 18, Component.translatable("gui.kingdomsatwar.refugees.feed"), b -> this.answer(Refugees.FEED))
                .icon(new ItemStack(Items.BREAD)));
        feed.active = this.view.have() >= this.view.need();
        feed.setTooltip(Tooltip.create(Component.translatable("gui.kingdomsatwar.refugees.feed.tip", this.view.need(), Math.min(this.view.have(), 999))));
        WoodButton away = this.addRenderableWidget(new WoodButton(this.left + 20 + 2 * third, y, third, 18, Component.translatable("gui.kingdomsatwar.refugees.send_away"), b -> this.answer(Refugees.SEND_AWAY)));
        away.setTooltip(Tooltip.create(Component.translatable("gui.kingdomsatwar.refugees.send_away.tip")));
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (this.minecraft.options.keyInventory.matches(event)) {
            this.onClose();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean isInGameUi() {
        return true;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractBackground(g, mouseX, mouseY, a);
        UiMotion.begin(g, this.openedAt, this.width / 2.0f, this.height / 2.0f);
        ArmyWidgets.window(g, this.left, this.top);
        UiMotion.end(g);
    }

    /** Ein gerahmtes Bild über die ganze Breite, {@code h} hoch (oben und unten gleich viel abgeschnitten). */
    static void picture(GuiGraphicsExtractor g, Identifier picture, int x, int y, int h) {
        g.fill(x - 2, y - 2, x + PIC_W + 2, y + h + 2, 0xFF3A2413);
        g.fill(x - 1, y - 1, x + PIC_W + 1, y + h + 1, 0xFFB88A3C);
        g.blit(RenderPipelines.GUI_TEXTURED, picture, x, y, 0.0f, (PIC_H - h) / 2.0f, PIC_W, h, PIC_W, PIC_H);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        UiMotion.begin(g, this.openedAt, this.width / 2.0f, this.height / 2.0f);
        try {
            super.extractRenderState(g, mouseX, mouseY, a);
            ArmyWidgets.header(g, this.font, this.left, this.top, CaptainsScreen.banner(Realm.byId(this.view.realm())), Component.translatable("gui.kingdomsatwar.refugees.from", this.view.village()).withStyle(
                    ChatFormatting.BOLD), Component.translatable("gui.kingdomsatwar.refugees.people", this.view.adults(), this.view.children()), null, true);
            int x = this.left + 12;
            int y = this.top + 33;
            picture(g, PICTURE, x, y, 76);
            y += 76 + 6;
            Realm foe = Realm.byId(this.view.foe());
            Component foes = foe == null ? Component.literal("?") : foe.shortName();
            for (FormattedCharSequence line : this.font.split(Component.translatable(this.view.guests() ? "gui.kingdomsatwar.refugees.waits" : "gui.kingdomsatwar.refugees.plea." + this.view.plea(), foes,
                    this.view.village()).withStyle(ChatFormatting.ITALIC), PIC_W)) {
                g.text(this.font, line, x, y, ArmyWidgets.LABEL, false);
                y += 10;
            }
            Parchment.fitted(g, this.font, Component.literal("– " + this.view.speaker()), x + PIC_W - Math.min(PIC_W, this.font.width("– " + this.view.speaker())), y, PIC_W, ArmyWidgets.MUTED);
            int line = this.top + 165;
            Parchment.hLine(g, x, line - 4, PIC_W);
            boolean room = this.view.beds() >= this.view.adults();
            Parchment.fitted(g, this.font, Component.translatable(room ? "gui.kingdomsatwar.refugees.beds" : "gui.kingdomsatwar.refugees.beds.missing", this.view.adults(), this.view.beds()), x, line, PIC_W,
                    room ? ArmyWidgets.GOOD : ArmyWidgets.BAD);
            Parchment.fitted(g, this.font, Component.translatable("gui.kingdomsatwar.refugees.where", this.view.where()), x, line + 10, PIC_W, ArmyWidgets.MUTED);
        } finally {
            UiMotion.end(g);
        }
    }
}
