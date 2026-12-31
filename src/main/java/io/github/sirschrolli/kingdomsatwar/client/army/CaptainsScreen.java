package io.github.sirschrolli.kingdomsatwar.client.army;

import io.github.sirschrolli.kingdomsatwar.client.gui.UiMotion;
import io.github.sirschrolli.kingdomsatwar.client.gui.UiTheme;
import io.github.sirschrolli.kingdomsatwar.client.town.Parchment;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity;
import io.github.sirschrolli.kingdomsatwar.network.CaptainListPayload;
import io.github.sirschrolli.kingdomsatwar.registry.ModEntities;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.WarriorRole;
import io.github.sirschrolli.kingdomsatwar.war.captain.CaptainBadge;
import io.github.sirschrolli.kingdomsatwar.war.captain.Flaw;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;

/**
 * Alle Hauptleute, die man kennt (Teil 10, am Feldherrentisch): links die Liste, rechts der Ausgewählte – sein Bild, was ihn ausmacht, seine Schwäche
 * (wenn man sie herausgefunden hat) und was man mit ihm erlebt hat.
 */
public class CaptainsScreen extends Screen implements UiTheme.ParchmentStyle {
    private static final int WIDTH = ArmyWidgets.WIDTH;
    private static final int HEIGHT = ArmyWidgets.HEIGHT;
    private static final int LIST_X = 10;
    private static final int LIST_Y = 34;
    private static final int LIST_W = 122;
    private static final int ROW = 28;
    private static final int ROWS = 6;
    private static final int INFO_X = LIST_X + LIST_W + 8;
    private static final int INFO_W = WIDTH - INFO_X - 12;

    private final List<CaptainListPayload.Entry> captains;
    private final Map<Integer, RealmWarriorEntity> figures = new HashMap<>();
    private final @Nullable Screen before;
    private long openedAt;
    private int left;
    private int top;
    private int chosen;
    private int scroll;

    public CaptainsScreen(CaptainListPayload view, @Nullable Screen before) {
        super(Component.translatable("gui.kingdomsatwar.captains.title"));
        this.captains = new ArrayList<>(view.captains());
        this.before = before;
    }

    @Override
    protected void init() {
        if (this.openedAt == 0L) {
            this.openedAt = Util.getMillis();
        }
        this.left = (this.width - WIDTH) / 2;
        this.top = (this.height - HEIGHT) / 2;
    }

    static ItemStack banner(Realm realm) {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft.level == null ? new ItemStack(Items.BANNER.pick(DyeColor.WHITE)) : realm.banner(minecraft.level.registryAccess());
    }

    /** Sein Bild: eine Figur nur für dieses Fenster. */
    private @Nullable RealmWarriorEntity figure(int index) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return null;
        }
        return this.figures.computeIfAbsent(index, i -> {
            RealmWarriorEntity man = ModEntities.REALM_WARRIORS.get(WarriorRole.CAPTAIN).get().create(minecraft.level, EntitySpawnReason.LOAD);
            if (man != null) {
                man.setId(-1_400_000_000 - i);                                                      // eine eigene Nummer: Ohne sie lässt er sich nicht zeichnen
                man.setRealm(Realm.byId(this.captains.get(i).realm()));
                man.showBadge(this.captains.get(i).badge());
            }
            return man;
        });
    }

    @Override
    public void tick() {
        RealmWarriorEntity man = this.figures.get(this.chosen);
        if (man != null) {
            man.tickCount++;
        }
    }

    private int rowAt(double x, double y) {
        double dx = x - this.left - LIST_X;
        double dy = y - this.top - LIST_Y;
        int row = Mth.floor(dy / ROW) + this.scroll;
        return dx >= 0 && dx < LIST_W && dy >= 0 && dy < ROWS * ROW && row < this.captains.size() ? row : -1;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean twice) {
        int row = this.rowAt(event.x(), event.y());
        if (row >= 0) {
            this.chosen = row;
            this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0f));
            return true;
        }
        return super.mouseClicked(event, twice);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double dx, double dy) {
        this.scroll = Mth.clamp(this.scroll - (int) Math.signum(dy), 0, Math.max(0, this.captains.size() - ROWS));
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (this.minecraft.options.keyInventory.matches(event)) {
            this.onClose();
            return true;
        }
        if (event.isDown() && this.chosen + 1 < this.captains.size()) {
            this.chosen++;
            this.scroll = Mth.clamp(this.scroll, Math.max(0, this.chosen - ROWS + 1), this.chosen);
            return true;
        }
        if (event.isUp() && this.chosen > 0) {
            this.chosen--;
            this.scroll = Mth.clamp(this.scroll, Math.max(0, this.chosen - ROWS + 1), this.chosen);
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void onClose() {
        this.minecraft.gui.setScreen(this.before);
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
            ArmyWidgets.header(g, this.font, this.left, this.top, new ItemStack(Items.GOLDEN_HELMET), this.title.copy().withStyle(ChatFormatting.BOLD),
                    Component.translatable("gui.kingdomsatwar.captains.count", this.captains.size()), null, true);
            if (this.captains.isEmpty()) {
                this.wrapped(g, Component.translatable("gui.kingdomsatwar.captains.none"), this.left + 24, this.top + 60, WIDTH - 48, ArmyWidgets.MUTED, 8);
                return;
            }
            for (int i = 0; i < ROWS && this.scroll + i < this.captains.size(); i++) {
                this.row(g, this.scroll + i, this.left + LIST_X, this.top + LIST_Y + i * ROW, this.rowAt(mouseX, mouseY) == this.scroll + i);
            }
            if (this.captains.size() > ROWS) {
                int h = ROWS * ROW - 2;
                int thumb = Math.max(12, h * ROWS / this.captains.size());
                int y = this.top + LIST_Y + (h - thumb) * this.scroll / Math.max(1, this.captains.size() - ROWS);
                ArmyWidgets.scrollbar(g, this.left + LIST_X + LIST_W + 1, this.top + LIST_Y, 4, h, y, thumb, false);
            }
            this.details(g, Mth.clamp(this.chosen, 0, this.captains.size() - 1), mouseX, mouseY);
        } finally {
            UiMotion.end(g);
        }
    }

    private void row(GuiGraphicsExtractor g, int index, int x, int y, boolean hover) {
        CaptainListPayload.Entry entry = this.captains.get(index);
        CaptainBadge badge = CaptainBadge.read(entry.badge());
        if (badge == null) {
            return;
        }
        Parchment.card(g, x, y, LIST_W, ROW - 2, hover, index == this.chosen);
        Parchment.item(g, banner(Realm.byId(entry.realm())), x + 3, y + 5, 1.0f);
        boolean gone = entry.status() == 5;
        Parchment.fitted(g, this.font, gone ? badge.fullName().withStyle(ChatFormatting.STRIKETHROUGH) : badge.fullName(), x + 21, y + 4, LIST_W - 25, gone ? ArmyWidgets.MUTED : ArmyWidgets.LABEL);
        Parchment.fitted(g, this.font, status(entry), x + 21, y + 14, LIST_W - 25, entry.status() == 3 ? ArmyWidgets.GOOD : ArmyWidgets.MUTED);
    }

    private static Component status(CaptainListPayload.Entry entry) {
        return entry.status() == 2 ? Component.translatable("gui.kingdomsatwar.captains.status.2", entry.days()) : Component.translatable("gui.kingdomsatwar.captains.status." + entry.status());
    }

    private void details(GuiGraphicsExtractor g, int index, int mouseX, int mouseY) {
        CaptainListPayload.Entry entry = this.captains.get(index);
        CaptainBadge badge = CaptainBadge.read(entry.badge());
        if (badge == null) {
            return;
        }
        int x = this.left + INFO_X;
        int y = this.top + LIST_Y;
        ArmyWidgets.portrait(g, x, y);
        RealmWarriorEntity man = this.figure(index);
        if (man != null) {
            InventoryScreen.extractEntityInInventoryFollowsMouse(g, x + 4, y + 4, x + 64, y + 92, 34, 0.0f, mouseX, mouseY, man);
        }
        int tx = x + 74;
        int tw = INFO_W - 74;
        Parchment.fitted(g, this.font, badge.fullName().withStyle(ChatFormatting.BOLD), tx, y + 2, tw, ArmyWidgets.LABEL);
        Parchment.fitted(g, this.font, badge.title(), tx, y + 13, tw, ArmyWidgets.MUTED);
        Parchment.fitted(g, this.font, Component.literal(Realm.byId(entry.realm()).shortName().getString()), tx, y + 23, tw, ArmyWidgets.MUTED);
        for (int i = 0; i < CaptainBadge.TOP; i++) {
            g.fill(tx + i * 8, y + 36, tx + i * 8 + 6, y + 42, i < badge.level() ? 0xFFB8860B : 0x40503418);
        }
        int line = y + 48;
        for (String key : new String[] {"met", "escaped", "beaten"}) {
            int count = key.equals("met") ? entry.met() : key.equals("escaped") ? entry.escaped() : entry.beaten();
            Parchment.fitted(g, this.font, Component.translatable("gui.kingdomsatwar.captains." + key, count), tx, line, tw, ArmyWidgets.LABEL);
            line += 11;
        }
        int at = y + 101;
        Parchment.hLine(g, x, at - 3, INFO_W);
        at = this.wrapped(g, Component.translatable("captain.kingdomsatwar.quirk." + badge.quirk().id() + (entry.status() == 3 ? ".own" : ".desc")), x, at, INFO_W, ArmyWidgets.LABEL, 3) + 4;
        Flaw flaw = Flaw.byId(entry.flaw());
        if (flaw != null) {
            g.text(this.font, Component.translatable("gui.kingdomsatwar.captains.flaw", flaw.title()).withStyle(ChatFormatting.BOLD), x, at, ArmyWidgets.BAD, false);
            this.wrapped(g, flaw.description(), x, at + 11, INFO_W, ArmyWidgets.LABEL, 3);
        } else if (entry.status() != 5) {
            g.text(this.font, Component.translatable("gui.kingdomsatwar.captains.flaw.unknown").withStyle(ChatFormatting.BOLD), x, at, ArmyWidgets.MUTED, false);
            this.wrapped(g, Component.translatable("gui.kingdomsatwar.captains.flaw.hint"), x, at + 11, INFO_W, ArmyWidgets.MUTED, 3);
        }
    }

    private int wrapped(GuiGraphicsExtractor g, Component text, int x, int y, int width, int color, int most) {
        List<FormattedCharSequence> lines = this.font.split(text, width);
        for (int i = 0; i < Math.min(most, lines.size()); i++) {
            g.text(this.font, lines.get(i), x, y, color, false);
            y += 10;
        }
        return y;
    }

    static void open(CaptainListPayload view) {
        Minecraft minecraft = Minecraft.getInstance();
        minecraft.gui.setScreen(new CaptainsScreen(view, minecraft.gui.screen() instanceof WarTableScreen table ? table : null));
    }
}
