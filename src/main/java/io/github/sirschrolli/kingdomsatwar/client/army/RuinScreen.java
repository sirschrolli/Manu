package io.github.sirschrolli.kingdomsatwar.client.army;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.gui.UiMotion;
import io.github.sirschrolli.kingdomsatwar.client.gui.UiTheme;
import io.github.sirschrolli.kingdomsatwar.client.town.Parchment;
import io.github.sirschrolli.kingdomsatwar.client.town.WoodButton;
import io.github.sirschrolli.kingdomsatwar.network.RuinOrderPayload;
import io.github.sirschrolli.kingdomsatwar.network.RuinViewPayload;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.ruin.Ruins;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/** Ein geplündertes Dorf wieder aufbauen (Teil 10): oben das Dorf mit seinem Ältesten, darunter jedes Haus mit dem, was ihm noch fehlt, und was man geben kann. */
public class RuinScreen extends Screen implements UiTheme.ParchmentStyle {
    private static final Identifier PICTURE = KingdomsAtWar.id("textures/gui/ruin/ruinen.png");
    private static final int WIDTH = ArmyWidgets.WIDTH;
    private static final int HEIGHT = ArmyWidgets.HEIGHT;
    private static final ItemStack[] GOODS = {new ItemStack(Items.OAK_LOG), new ItemStack(Items.COBBLESTONE), new ItemStack(Items.BREAD)};

    private final RuinViewPayload view;
    private long openedAt;
    private int left;
    private int top;

    public RuinScreen(RuinViewPayload view) {
        this(view, 0L);
    }

    private RuinScreen(RuinViewPayload view, long openedAt) {
        super(Component.translatable("gui.kingdomsatwar.ruin.title"));
        this.view = view;
        this.openedAt = openedAt;
    }

    static void open(RuinViewPayload view) {
        Minecraft minecraft = Minecraft.getInstance();
        minecraft.gui.setScreen(new RuinScreen(view, minecraft.gui.screen() instanceof RuinScreen old && old.view.center().equals(view.center()) ? old.openedAt : 0L));
    }

    /** Das Haus, für das gerade gesammelt wird (−1: keinem fehlt etwas). */
    private int next() {
        for (int i = 0; i < this.view.houses().size(); i++) {
            if (!supplied(this.view.houses().get(i))) {
                return i;
            }
        }
        return -1;
    }

    private static boolean supplied(RuinViewPayload.House house) {
        for (int i = 0; i < 3; i++) {
            if (house.have()[i] < house.need()[i]) {
                return false;
            }
        }
        return true;
    }

    private void send(int order) {
        ClientPacketDistributor.sendToServer(new RuinOrderPayload(this.view.center(), order));
    }

    @Override
    protected void init() {
        if (this.openedAt == 0L) {
            this.openedAt = Util.getMillis();
        }
        this.left = (this.width - WIDTH) / 2;
        this.top = (this.height - HEIGHT) / 2;
        int next = this.next();
        if (next < 0) {
            return;
        }
        int y = this.top + 190;
        int half = (WIDTH - 24 - 4) / 2;
        RuinViewPayload.House house = this.view.houses().get(next);
        boolean any = false;
        for (int i = 0; i < 3; i++) {
            any |= house.have()[i] < house.need()[i] && this.view.mine()[i] > 0;
        }
        WoodButton give = this.addRenderableWidget(new WoodButton(this.left + 12, y, half, 18, Component.translatable("gui.kingdomsatwar.ruin.give"), b -> this.send(Ruins.GIVE)).icon(GOODS[0]));
        give.active = any;
        give.setTooltip(Tooltip.create(Component.translatable(any ? "gui.kingdomsatwar.ruin.give.tip" : "gui.kingdomsatwar.ruin.give.none")));
        WoodButton pay = this.addRenderableWidget(new WoodButton(this.left + 16 + half, y, half, 18, Component.translatable("gui.kingdomsatwar.ruin.pay"), b -> this.send(Ruins.PAY)).price(this.view.price()));
        pay.setTooltip(Tooltip.create(Component.translatable("gui.kingdomsatwar.ruin.pay.tip")));
    }

    @Override
    public void tick() {
        if (this.minecraft.player == null || this.minecraft.player.distanceToSqr(Vec3.atCenterOf(this.view.center())) > 60.0 * 60.0) {
            this.onClose();
        }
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

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        UiMotion.begin(g, this.openedAt, this.width / 2.0f, this.height / 2.0f);
        try {
            super.extractRenderState(g, mouseX, mouseY, a);
            int stand = (int) this.view.houses().stream().filter(h -> h.built() >= 100).count();
            ArmyWidgets.header(g, this.font, this.left, this.top, CaptainsScreen.banner(Realm.byId(this.view.realm())), Component.literal(this.view.name()).withStyle(ChatFormatting.BOLD),
                    Component.translatable("gui.kingdomsatwar.ruin.stand", stand, this.view.houses().size()), null, true);
            int x = this.left + 12;
            int y = this.top + 33;
            // (das Bild nur zur oberen Hälfte: Darunter brauchen fünf Häuser Platz)
            g.fill(x - 2, y - 2, x + RefugeeScreen.PIC_W + 2, y + 50, 0xFF3A2413);
            g.fill(x - 1, y - 1, x + RefugeeScreen.PIC_W + 1, y + 49, 0xFFB88A3C);
            g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, PICTURE, x, y, 0.0f, 9.0f, RefugeeScreen.PIC_W, 48, RefugeeScreen.PIC_W, RefugeeScreen.PIC_H);
            Realm foe = Realm.byId(this.view.foe());
            Parchment.fitted(g, this.font, Component.translatable(this.view.days() == 0 ? "gui.kingdomsatwar.ruin.today" : this.view.days() == 1 ? "gui.kingdomsatwar.ruin.yesterday" : "gui.kingdomsatwar.ruin.days",
                    foe == null ? Component.literal("?") : foe.shortName(), this.view.days()), x, this.top + 87, RefugeeScreen.PIC_W, ArmyWidgets.LABEL);
            int next = this.next();
            for (int i = 0; i < Math.min(5, this.view.houses().size()); i++) {
                this.row(g, this.view.houses().get(i), x, this.top + 99 + i * 17, i == next);
            }
            if (next < 0) {
                Parchment.fitted(g, this.font, Component.translatable("gui.kingdomsatwar.ruin.enough").withStyle(ChatFormatting.BOLD), x, this.top + 194, RefugeeScreen.PIC_W, ArmyWidgets.GOOD);
            }
        } finally {
            UiMotion.end(g);
        }
    }

    /** Eine Zeile: das Haus, und entweder was fehlt oder wie weit der Bau ist. */
    private void row(GuiGraphicsExtractor g, RuinViewPayload.House house, int x, int y, boolean now) {
        int w = RefugeeScreen.PIC_W;
        Parchment.card(g, x, y, w, 16, false, now);
        Parchment.fitted(g, this.font, Component.translatable("gui.kingdomsatwar.ruin.house." + house.kind()).withStyle(now ? ChatFormatting.BOLD : ChatFormatting.RESET), x + 6, y + 4, 100, now ? 0xFF5A3608 : ArmyWidgets.LABEL);
        if (house.built() >= 100) {
            Parchment.fitted(g, this.font, Component.translatable("gui.kingdomsatwar.ruin.done"), x + 112, y + 4, w - 118, ArmyWidgets.GOOD);
            return;
        }
        if (supplied(house)) {
            Parchment.bar(g, x + 112, y + 5, 104, 6, house.built() / 100.0f, 0xFF6E9A3A);
            Parchment.fitted(g, this.font, Component.translatable("gui.kingdomsatwar.ruin.building", house.built()), x + 222, y + 4, w - 228, ArmyWidgets.GOOD);
            return;
        }
        for (int i = 0; i < 3; i++) {
            int at = x + 112 + i * 61;
            Parchment.item(g, GOODS[i], at, y + 2, 0.75f);
            int have = Mth.clamp(house.have()[i], 0, house.need()[i]);
            boolean full = have >= house.need()[i];
            boolean could = now && !full && this.view.mine()[i] > 0;
            Parchment.fitted(g, this.font, Component.literal(have + " / " + house.need()[i]), at + 14, y + 4, 45, full ? ArmyWidgets.GOOD : could ? 0xFF8A5A08 : ArmyWidgets.MUTED);
        }
    }
}
