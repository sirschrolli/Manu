package io.github.sirschrolli.kingdomsatwar.client.army;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.gui.UiMotion;
import io.github.sirschrolli.kingdomsatwar.client.gui.UiTheme;
import io.github.sirschrolli.kingdomsatwar.client.town.Parchment;
import io.github.sirschrolli.kingdomsatwar.client.town.WoodButton;
import io.github.sirschrolli.kingdomsatwar.network.LeaguerRequestPayload;
import io.github.sirschrolli.kingdomsatwar.network.LeaguerViewPayload;
import io.github.sirschrolli.kingdomsatwar.registry.Camps;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.leaguer.Leaguers;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/** Eine Burg aushungern (Teil 10): links die Burg über dem eigenen Lager, rechts ihre Vorräte und ihre Leute, darunter, was man befehlen kann. */
public class LeaguerScreen extends Screen implements UiTheme.ParchmentStyle {
    private static final int WIDTH = ArmyWidgets.WIDTH;
    private static final int HEIGHT = ArmyWidgets.HEIGHT;
    private static final int PIC_X = 12;
    private static final int PIC_Y = 36;
    private static final int PIC_W = 104;
    private static final int PIC_H = 80;
    private static final int X = 128;
    private static final int W = WIDTH - X - 14;

    private final LeaguerViewPayload view;
    private final Realm realm;
    private long openedAt;
    private int left;
    private int top;
    private int refresh;

    public LeaguerScreen(LeaguerViewPayload view) {
        this(view, 0L);
    }

    private LeaguerScreen(LeaguerViewPayload view, long openedAt) {
        super(Component.translatable("gui.kingdomsatwar.leaguer.title"));
        this.view = view;
        this.realm = Realm.byId(view.realm());
        this.openedAt = openedAt;
    }

    @Override
    protected void init() {
        if (this.openedAt == 0L) {
            this.openedAt = Util.getMillis();
        }
        this.left = (this.width - WIDTH) / 2;
        this.top = (this.height - HEIGHT) / 2;
        int y = this.top + 188;
        if (!this.view.running()) {
            WoodButton begin = this.addRenderableWidget(new WoodButton(this.left + 60, y, WIDTH - 120, 18, Component.translatable("gui.kingdomsatwar.leaguer.begin"),
                    button -> this.send(Leaguers.BEGIN, button)).icon(new ItemStack(Camps.WAR_DRUM.get())));
            begin.active = this.view.tents() >= Leaguers.TENTS && this.view.soldiers() >= Leaguers.MEN;
        } else {
            WoodButton demand = this.addRenderableWidget(new WoodButton(this.left + 12, y, 172, 18, Component.translatable("gui.kingdomsatwar.leaguer.demand"),
                    button -> this.send(Leaguers.DEMAND, button)).icon(new ItemStack(Items.BANNER.pick(DyeColor.WHITE))));
            demand.active = this.view.demand();
            this.addRenderableWidget(new WoodButton(this.left + 190, y, WIDTH - 202, 18, Component.translatable("gui.kingdomsatwar.leaguer.lift"), button -> {
                this.send(Leaguers.LIFT, button);
                this.onClose();
            }));
        }
    }

    private void send(int action, net.minecraft.client.gui.components.Button button) {
        ClientPacketDistributor.sendToServer(new LeaguerRequestPayload(this.view.table(), action));
        button.active = false;
    }

    @Override
    public void tick() {
        if (this.minecraft.player == null || this.minecraft.player.distanceToSqr(Vec3.atCenterOf(this.view.table())) > 11.0 * 11.0) {
            this.onClose();
            return;
        }
        if (this.view.running() && ++this.refresh >= 60) {                                   // (die Zahlen bleiben frisch)
            this.refresh = 0;
            ClientPacketDistributor.sendToServer(new LeaguerRequestPayload(this.view.table(), Leaguers.VIEW));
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

    /** 0 satt, 1 knapp, 2 Hunger, 3 nichts mehr da. */
    private int hunger() {
        float share = this.view.full() <= 0.0f ? 0.0f : this.view.stores() / this.view.full();
        return !this.view.running() ? 0 : this.view.stores() <= 0.0f ? 3 : share <= 0.34f ? 2 : share <= 0.67f ? 1 : 0;
    }

    private static Identifier picture(String name) {
        return KingdomsAtWar.id("textures/gui/leaguer/" + name + ".png");
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        UiMotion.begin(g, this.openedAt, this.width / 2.0f, this.height / 2.0f);
        try {
            super.extractRenderState(g, mouseX, mouseY, a);
            int x0 = this.left;
            int y0 = this.top;
            ArmyWidgets.header(g, this.font, x0, y0, CaptainsScreen.banner(this.realm), Component.translatable("gui.kingdomsatwar.leaguer.of", this.realm.shortName()).withStyle(ChatFormatting.BOLD),
                    this.view.running() ? Component.translatable("gui.kingdomsatwar.leaguer.day", this.view.day()) : Component.translatable("gui.kingdomsatwar.leaguer.distance", this.view.distance()),
                    null, true);
            // das Bild im Rahmen
            g.fill(x0 + PIC_X - 3, y0 + PIC_Y - 3, x0 + PIC_X + PIC_W + 3, y0 + PIC_Y + PIC_H + 3, 0xFF3A2413);
            g.fill(x0 + PIC_X - 2, y0 + PIC_Y - 2, x0 + PIC_X + PIC_W + 2, y0 + PIC_Y + PIC_H + 2, 0xFFB98A3C);
            g.fill(x0 + PIC_X - 1, y0 + PIC_Y - 1, x0 + PIC_X + PIC_W + 1, y0 + PIC_Y + PIC_H + 1, 0xFF3A2413);
            int hunger = this.hunger();
            g.blit(RenderPipelines.GUI_TEXTURED, picture(this.view.flag() ? "fahne" : hunger == 0 ? "satt" : hunger == 1 ? "knapp" : "hunger"), x0 + PIC_X, y0 + PIC_Y, 0.0f, 0.0f, PIC_W,
                    PIC_H, PIC_W, PIC_H);
            Parchment.fitted(g, this.font, this.view.ruler().copy().withStyle(ChatFormatting.BOLD), x0 + PIC_X - 2, y0 + PIC_Y + PIC_H + 8, PIC_W + 6, ArmyWidgets.LABEL);
            int y = y0 + PIC_Y + PIC_H + 20;
            String mood = this.view.flag() ? "flag" : this.view.running() ? String.valueOf(hunger) : "calm";
            for (FormattedCharSequence line : this.font.split(Component.translatable("gui.kingdomsatwar.leaguer.mood." + mood).withStyle(ChatFormatting.ITALIC), PIC_W + 6)) {
                g.text(this.font, line, x0 + PIC_X - 2, y, ArmyWidgets.MUTED, false);
                y += 10;
            }
            // Vorräte und Besatzung
            y = y0 + 36;
            float share = this.view.full() <= 0.0f ? 0.0f : Mth.clamp(this.view.stores() / this.view.full(), 0.0f, 1.0f);
            this.line(g, new ItemStack(Items.BREAD), Component.translatable("gui.kingdomsatwar.leaguer.stores"), Component.translatable("gui.kingdomsatwar.leaguer.days",
                    String.format(Locale.GERMAN, "%.1f", Math.max(0.0f, this.view.stores()))), x0 + X, y);
            Parchment.bar(g, x0 + X, y + 18, W, 7, share, share > 0.67f ? 0xFF6E9A3A : share > 0.34f ? 0xFFC99A2E : 0xFFB03A2A);
            y += 32;
            float men = this.view.garrisonFull() <= 0 ? 0.0f : Mth.clamp(this.view.garrison() / (float) this.view.garrisonFull(), 0.0f, 1.0f);
            this.line(g, new ItemStack(Items.IRON_HELMET), Component.translatable("gui.kingdomsatwar.leaguer.garrison"),
                    Component.translatable("gui.kingdomsatwar.leaguer.count", this.view.garrison(), this.view.garrisonFull()), x0 + X, y);
            Parchment.bar(g, x0 + X, y + 18, W, 7, men, 0xFF5B7FB8);
            y += 33;
            Parchment.hLine(g, x0 + X, y, W);
            y += 6;
            if (this.view.running()) {
                y = this.entry(g, new ItemStack(Items.HAY_BLOCK), Component.translatable("gui.kingdomsatwar.leaguer.trains", this.view.came(), this.view.caught()), x0 + X, y);
                y = this.entry(g, new ItemStack(Items.TORCH), Component.translatable("gui.kingdomsatwar.leaguer.sorties", this.view.sorties()), x0 + X, y);
                this.entry(g, new ItemStack(Camps.TENT.get()), Component.translatable("gui.kingdomsatwar.leaguer.camp", this.view.tents(), this.view.soldiers()), x0 + X, y);
            } else {
                y = this.need(g, new ItemStack(Camps.TENT.get()), Component.translatable("gui.kingdomsatwar.leaguer.need.tents", Leaguers.TENTS, this.view.tents()),
                        this.view.tents() >= Leaguers.TENTS, x0 + X, y);
                y = this.need(g, new ItemStack(Items.IRON_SWORD), Component.translatable("gui.kingdomsatwar.leaguer.need.men", Leaguers.MEN, this.view.soldiers()),
                        this.view.soldiers() >= Leaguers.MEN, x0 + X, y);
                for (FormattedCharSequence line : this.font.split(Component.translatable("gui.kingdomsatwar.leaguer.need.hint"), W)) {
                    g.text(this.font, line, x0 + X, y + 2, ArmyWidgets.MUTED, false);
                    y += 10;
                }
            }
        } finally {
            UiMotion.end(g);
        }
    }

    private void line(GuiGraphicsExtractor g, ItemStack icon, Component name, Component value, int x, int y) {
        Parchment.item(g, icon, x, y, 1.0f);
        g.text(this.font, name.copy().withStyle(ChatFormatting.BOLD), x + 20, y + 5, ArmyWidgets.LABEL, false);
        g.text(this.font, value, x + W - this.font.width(value), y + 5, ArmyWidgets.LABEL, false);
    }

    private int entry(GuiGraphicsExtractor g, ItemStack icon, Component text, int x, int y) {
        Parchment.item(g, icon, x, y, 1.0f);
        Parchment.fitted(g, this.font, text, x + 20, y + 5, W - 20, ArmyWidgets.LABEL);
        return y + 19;
    }

    private int need(GuiGraphicsExtractor g, ItemStack icon, Component text, boolean met, int x, int y) {
        Parchment.item(g, icon, x, y, 1.0f);
        Parchment.fitted(g, this.font, text, x + 20, y + 5, W - 34, met ? ArmyWidgets.GOOD : ArmyWidgets.BAD);
        g.text(this.font, met ? "✔" : "✘", x + W - 10, y + 5, met ? ArmyWidgets.GOOD : ArmyWidgets.BAD, false);
        return y + 19;
    }

    static void open(LeaguerViewPayload view) {
        Minecraft minecraft = Minecraft.getInstance();
        // dieselbe Ansicht noch einmal: ohne dass sich das Fenster neu entfaltet
        minecraft.gui.setScreen(new LeaguerScreen(view, minecraft.gui.screen() instanceof LeaguerScreen old ? old.openedAt : 0L));
    }
}
