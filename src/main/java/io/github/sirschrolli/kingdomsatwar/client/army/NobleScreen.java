package io.github.sirschrolli.kingdomsatwar.client.army;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.gui.UiMotion;
import io.github.sirschrolli.kingdomsatwar.client.gui.UiTheme;
import io.github.sirschrolli.kingdomsatwar.client.town.Parchment;
import io.github.sirschrolli.kingdomsatwar.client.town.WoodButton;
import io.github.sirschrolli.kingdomsatwar.court.Nobles;
import io.github.sirschrolli.kingdomsatwar.court.Plots;
import io.github.sirschrolli.kingdomsatwar.network.AccusePayload;
import io.github.sirschrolli.kingdomsatwar.network.NobleViewPayload;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/**
 * Die Adelshäuser am eigenen Hof (seit 2.0): je Haus Wappen, Oberhaupt, was es schickt, wie treu es ist und wann es wieder etwas will. Schmiedet jemand Ränke, gibt es ein zweites Blatt mit den
 * drei Verdächtigen, ihren Merkmalen und den Hinweisen; dort wird auch angeklagt (auf dem Thron, und erst nach einem zweiten Klick).
 */
public class NobleScreen extends Screen implements UiTheme.ParchmentStyle {
    private static final int WIDTH = ArmyWidgets.WIDTH;
    private static final int HEIGHT = ArmyWidgets.HEIGHT;
    private static final int ROW_H = 48;
    private static final int SUSPECT_W = (WIDTH - 24 - 8) / 3;

    private final NobleViewPayload view;
    private long openedAt;
    private int left;
    private int top;
    private boolean plot;
    /** Wen er gerade angeklagt hat, ohne es noch einmal zu bestätigen (−1: niemanden). */
    private int sure = -1;

    public NobleScreen(NobleViewPayload view, boolean plot) {
        super(Component.translatable("gui.kingdomsatwar.nobles.title"));
        this.view = view;
        this.plot = plot && view.plot() != null;
    }

    /** Das Wappen eines Hauses als Banner, {@code size}-mal so groß wie ein Gegenstand. */
    static void crest(GuiGraphicsExtractor g, HolderLookup.Provider registries, String house, int x, int y, float size) {
        Parchment.item(g, Nobles.house(house).banner(registries), x, y, size);
    }

    static void open(NobleViewPayload view) {
        Minecraft minecraft = Minecraft.getInstance();
        NobleScreen next = new NobleScreen(view, minecraft.gui.screen() instanceof NobleScreen old ? old.plot : view.plot() != null);
        if (minecraft.gui.screen() instanceof NobleScreen old) {
            next.openedAt = old.openedAt;
        }
        minecraft.gui.setScreen(next);
    }

    @Override
    protected void init() {
        if (this.openedAt == 0L) {
            this.openedAt = Util.getMillis();
        }
        this.left = (this.width - WIDTH) / 2;
        this.top = (this.height - HEIGHT) / 2;
        NobleViewPayload.Case open = this.view.plot();
        if (open == null) {
            return;
        }
        this.addRenderableWidget(new WoodButton(this.left + WIDTH / 2 - 70, this.top + 191, 140, 18, Component.translatable(this.plot ? "gui.kingdomsatwar.nobles.houses" : "gui.kingdomsatwar.nobles.plot"), b -> {
            this.plot = !this.plot;
            this.sure = -1;
            this.rebuildWidgets();
        }));
        if (!this.plot) {
            return;
        }
        for (int i = 0; i < open.suspects().size(); i++) {
            int number = i;
            boolean cleared = (open.wrong() >> i & 1) != 0;
            WoodButton button = this.addRenderableWidget(new WoodButton(this.left + 12 + i * (SUSPECT_W + 4), this.top + 126, SUSPECT_W, 16,
                    Component.translatable(cleared ? "gui.kingdomsatwar.nobles.innocent" : this.sure == i ? "gui.kingdomsatwar.nobles.sure" : "gui.kingdomsatwar.nobles.accuse"), b -> {
                if (this.sure == number) {
                    ClientPacketDistributor.sendToServer(new AccusePayload(number));
                    this.sure = -1;
                } else {
                    this.sure = number;
                    this.rebuildWidgets();
                }
            }));
            button.active = !cleared;
            button.setTooltip(Tooltip.create(Component.translatable("gui.kingdomsatwar.nobles.accuse.tip")));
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
            if (this.plot && this.view.plot() != null) {
                ArmyWidgets.header(g, this.font, this.left, this.top, new ItemStack(Items.IRON_SWORD), Component.translatable("gui.kingdomsatwar.nobles.who").withStyle(ChatFormatting.BOLD), Component.empty(), null, true);
                this.suspects(g, this.view.plot());
            } else {
                ArmyWidgets.header(g, this.font, this.left, this.top, new ItemStack(Items.GOLDEN_HELMET), this.title.copy().withStyle(ChatFormatting.BOLD),
                        Component.translatable("gui.kingdomsatwar.nobles.count", this.view.rows().size(), this.view.room()), null, true);
                this.houses(g);
            }
        } finally {
            UiMotion.end(g);
        }
    }

    private void houses(GuiGraphicsExtractor g) {
        int x = this.left + 12;
        int w = WIDTH - 24;
        int y = this.top + 35;
        for (NobleViewPayload.Row row : this.view.rows()) {
            Nobles.House house = Nobles.house(row.house());
            Parchment.card(g, x, y, w, ROW_H, false, row.next() == 0);
            if (this.minecraft.level != null) {
                Parchment.item(g, house.banner(this.minecraft.level.registryAccess()), x + 5, y + 7, 2.0f);
            }
            Parchment.fitted(g, this.font, Component.translatable("noble.kingdomsatwar.full", house.title()).withStyle(ChatFormatting.BOLD), x + 44, y + 5, 138, ArmyWidgets.LABEL);
            Parchment.fitted(g, this.font, Component.translatable("noble.kingdomsatwar.head" + (row.female() ? ".female" : ""), row.head(), house.title()), x + 44, y + 15, 138, ArmyWidgets.MUTED);
            int color = row.loyalty() >= 60 ? 0xFF6E9A3A : row.loyalty() >= Nobles.SULKY ? 0xFFD39A2C : 0xFFB2402C;
            Parchment.bar(g, x + 44, y + 28, 90, 6, row.loyalty() / 100.0f, color);
            g.text(this.font, String.valueOf(row.loyalty()), x + 139, y + 27, ArmyWidgets.LABEL, false);
            Parchment.fitted(g, this.font, Component.translatable("gui.kingdomsatwar.nobles.loyal." + (row.loyalty() >= 80 ? 4 : row.loyalty() >= 60 ? 3 : row.loyalty() >= 45 ? 2 : row.loyalty() >= Nobles.SULKY ? 1 : 0)),
                    x + 44, y + 37, 138, ArmyWidgets.MUTED);
            int rx = x + 190;
            int rw = w - 196;
            Parchment.fitted(g, this.font, Component.translatable(row.men() == 1 ? "gui.kingdomsatwar.nobles.man" : "gui.kingdomsatwar.nobles.men", row.men()), rx, y + 5, rw, ArmyWidgets.LABEL);
            Parchment.fitted(g, this.font, Component.translatable("noble.kingdomsatwar.gift." + house.gift().name().toLowerCase(java.util.Locale.ROOT)), rx, y + 15, rw, ArmyWidgets.MUTED);
            Component wants = row.war() >= 0 ? Component.translatable("gui.kingdomsatwar.nobles.war", row.war()) : row.next() == 0 ? Component.translatable("gui.kingdomsatwar.nobles.now")
                    : Component.translatable(row.next() == 1 ? "gui.kingdomsatwar.nobles.tomorrow" : "gui.kingdomsatwar.nobles.later", row.next());
            List<FormattedCharSequence> lines = this.font.split(wants, rw);
            for (int i = 0; i < Math.min(2, lines.size()); i++) {
                g.text(this.font, lines.get(i), rx, y + 27 + i * 10, row.next() == 0 || row.war() >= 0 ? 0xFF8A5A08 : ArmyWidgets.MUTED, false);
            }
            y += ROW_H + 3;
        }
        if (this.view.rows().size() < Math.max(1, this.view.room())) {
            List<FormattedCharSequence> lines = this.font.split(Component.translatable(this.view.room() == 0 ? "gui.kingdomsatwar.nobles.no_town" : "gui.kingdomsatwar.nobles.room"), w - 20);
            Parchment.card(g, x, y, w, 12 + lines.size() * 10, false, false);
            for (int i = 0; i < lines.size(); i++) {
                g.text(this.font, lines.get(i), x + 10, y + 7 + i * 10, ArmyWidgets.MUTED, false);
            }
        }
    }

    private void suspects(GuiGraphicsExtractor g, NobleViewPayload.Case open) {
        for (int i = 0; i < open.suspects().size(); i++) {
            Plots.Suspect who = open.suspects().get(i);
            int x = this.left + 12 + i * (SUSPECT_W + 4);
            int y = this.top + 34;
            boolean cleared = (open.wrong() >> i & 1) != 0;
            Parchment.card(g, x, y, SUSPECT_W, 90, false, this.sure == i);
            Identifier picture = KingdomsAtWar.id("textures/gui/portrait/" + who.look() + (who.female() ? "_f" : "_m") + ".png");
            g.fill(x + 4, y + 4, x + 38, y + 38, 0xFF5A4126);
            g.blit(RenderPipelines.GUI_TEXTURED, picture, x + 5, y + 5, 0.0f, 0.0f, 32, 32, 64, 64, 64, 64);
            if (cleared) {
                g.fill(x + 5, y + 5, x + 37, y + 37, 0x90E9D9B0);
            }
            Parchment.fitted(g, this.font, Component.literal(who.name()).withStyle(ChatFormatting.BOLD), x + 42, y + 7, SUSPECT_W - 46, ArmyWidgets.LABEL);
            List<FormattedCharSequence> title = this.font.split(who.title(), SUSPECT_W - 46);
            for (int k = 0; k < Math.min(2, title.size()); k++) {
                g.text(this.font, title.get(k), x + 42, y + 18 + k * 10, ArmyWidgets.MUTED, false);
            }
            String[] marks = {"hand." + who.hand(), "scent." + who.scent(), "wax." + who.wax()};
            for (int k = 0; k < marks.length; k++) {
                Parchment.fitted(g, this.font, Component.translatable("plot.kingdomsatwar.mark." + marks[k]), x + 6, y + 46 + k * 13, SUSPECT_W - 12, cleared ? ArmyWidgets.MUTED : ArmyWidgets.LABEL);
            }
        }
        int y = this.top + 147;
        for (int k = 0; k < open.hints().size(); k++) {
            boolean known = !open.hints().get(k).getString().isEmpty();
            Component line = known ? open.hints().get(k) : Component.translatable("gui.kingdomsatwar.nobles.missing." + k);
            g.text(this.font, known ? "•" : "?", this.left + 14, y + k * 13, known ? 0xFF7A3E08 : ArmyWidgets.MUTED, false);
            Parchment.fitted(g, this.font, line, this.left + 24, y + k * 13, WIDTH - 38, known ? ArmyWidgets.LABEL : ArmyWidgets.MUTED);
        }
    }
}
