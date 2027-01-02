package io.github.sirschrolli.kingdomsatwar.client.army;

import io.github.sirschrolli.kingdomsatwar.registry.Envoys;
import io.github.sirschrolli.kingdomsatwar.client.gui.UiMotion;
import io.github.sirschrolli.kingdomsatwar.client.gui.UiTheme;
import io.github.sirschrolli.kingdomsatwar.client.town.Parchment;
import io.github.sirschrolli.kingdomsatwar.client.town.WoodButton;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmEnvoyEntity;
import io.github.sirschrolli.kingdomsatwar.item.ParoleItem;
import io.github.sirschrolli.kingdomsatwar.network.EnvoyActionPayload;
import io.github.sirschrolli.kingdomsatwar.network.OpenEnvoyPayload;
import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.RulerHead;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.Nullable;

/**
 * Das Fenster des Gesandten (seit 3.0.2, Pergament wie die Söldnertafel): links der Gesandte im Bilderrahmen und darunter das Wappen
 * seines Reichs, rechts Reich, Herrscher, Stärke und Schwäche und wie man zueinander steht, darunter die Angebote – je eine Zeile mit
 * Bild, Name, einer Zeile dazu (oder warum es noch nicht geht) und einem Knopf mit dem Preis. Unten die eigene Börse und die Antwort des
 * Gesandten.
 */
public class EnvoyScreen extends Screen implements UiTheme.ParchmentStyle {
    private static final int WIDTH = ArmyWidgets.WIDTH;
    private static final int HEIGHT = ArmyWidgets.HEIGHT;
    private static final int PORTRAIT_X = 12;
    private static final int PORTRAIT_Y = 34;
    private static final int INFO_X = 88;
    private static final int INFO_W = WIDTH - INFO_X - 12;
    private static final int ROWS_Y = 86;
    private static final int ROW_H = 20;
    private static final int VISIBLE = 5;
    private static final int BUTTON_W = 70;
    private static final int BAR_Y = 192;

    private long openedAt;
    private OpenEnvoyPayload view;
    private int left;
    private int top;
    private int scroll;
    private final List<WoodButton> buttons = new ArrayList<>();
    private int feedbackTicks;

    public EnvoyScreen(OpenEnvoyPayload view) {
        super(Component.translatable("gui.kingdomsatwar.envoy.title"));
        this.view = view;
        this.feedbackTicks = view.feedback().getString().isEmpty() ? 0 : 90;
    }

    /** Der Server hat das Fenster aufgefrischt (nach einem Angebot). */
    public void update(OpenEnvoyPayload view) {
        this.view = view;
        this.feedbackTicks = view.feedback().getString().isEmpty() ? 0 : 90;
        this.scroll = Math.max(0, Math.min(this.scroll, view.offers().size() - VISIBLE));
        this.rebuildWidgets();
    }

    public int entity() {
        return this.view.entity();
    }

    @Override
    protected void init() {
        if (this.openedAt == 0L) {
            this.openedAt = Util.getMillis();
        }
        this.left = (this.width - WIDTH) / 2;
        this.top = (this.height - HEIGHT) / 2;
        this.buttons.clear();
        List<OpenEnvoyPayload.Line> offers = this.view.offers();
        for (int i = 0; i < Math.min(VISIBLE, offers.size() - this.scroll); i++) {
            OpenEnvoyPayload.Line line = offers.get(this.scroll + i);
            int y = this.top + ROWS_Y + i * ROW_H;
            // (kostet es etwas, steht nur der Preis darauf: Für beides ist der Knopf zu schmal)
            WoodButton button = new WoodButton(this.left + WIDTH - 12 - BUTTON_W, y + 1, BUTTON_W, ROW_H - 3,
                    line.price() > 0 ? Component.empty() : Component.translatable("gui.kingdomsatwar.envoy.do." + line.offer()), b -> this.accept(line));
            if (line.price() > 0) {
                button.price(line.price());
            }
            button.active = line.enabled();
            button.setTooltip(Tooltip.create(this.tooltip(line)));
            this.buttons.add(this.addRenderableWidget(button));
        }
    }

    private Component tooltip(OpenEnvoyPayload.Line line) {
        Component text = Component.translatable("gui.kingdomsatwar.envoy.offer." + line.offer() + ".desc");
        if (!line.note().getString().isEmpty()) {
            text = text.copy().append("\n").append(line.note().copy().withStyle(line.enabled() ? ChatFormatting.GRAY : ChatFormatting.RED));
        }
        return text;
    }

    private void accept(OpenEnvoyPayload.Line line) {
        ClientPacketDistributor.sendToServer(new EnvoyActionPayload(this.view.entity(), line.offer()));
    }

    /** Für Vorführungen: das Angebot {@code offer} annehmen, als hätte man den Knopf gedrückt. */
    public boolean press(String offer) {
        for (OpenEnvoyPayload.Line line : this.view.offers()) {
            if (line.offer().equals(offer) && line.enabled()) {
                this.accept(line);
                return true;
            }
        }
        return false;
    }

    @Override
    public void tick() {
        if (this.feedbackTicks > 0) {
            this.feedbackTicks--;
        }
        if (this.minecraft.player == null || this.minecraft.level == null
                || !(this.minecraft.level.getEntity(this.view.entity()) instanceof RealmEnvoyEntity envoy) || !envoy.isAlive()
                || this.minecraft.player.distanceToSqr(envoy) > RealmEnvoyEntity.TALK_RANGE * RealmEnvoyEntity.TALK_RANGE * 1.5) {
            this.onClose();
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int max = Math.max(0, this.view.offers().size() - VISIBLE);
        int next = Math.max(0, Math.min(max, this.scroll - (int) Math.signum(scrollY)));
        if (next != this.scroll) {
            this.scroll = next;
            this.rebuildWidgets();
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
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

    // =====================================================================================
    // Zeichnen
    // =====================================================================================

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
            this.extractWindow(g, mouseX, mouseY, a);
        } finally {
            UiMotion.end(g);
        }
    }

    private void extractWindow(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractRenderState(g, mouseX, mouseY, a);
        int x0 = this.left;
        int y0 = this.top;
        RulerHead head = RulerHead.byKey(this.view.realm());                                // (seit 2.0 kann es auch ein Erbe sein)
        Realm realm = head.realm();
        ItemStack banner = this.minecraft.level == null ? new ItemStack(Items.BANNER.pick(net.minecraft.world.item.DyeColor.WHITE))
                : realm.banner(this.minecraft.level.registryAccess());
        Component title = Component.translatable("gui.kingdomsatwar.envoy.title.realm", realm.shortName().copy().withStyle(ChatFormatting.BOLD));
        // (seit dem Hofball steht dahinter, wie gern das Reich ihn hat)
        Component standing = Component.translatable("gui.kingdomsatwar.envoy.standing." + this.view.standing()).append(" · ")
                .append(Component.translatable("goodwill.kingdomsatwar." + io.github.sirschrolli.kingdomsatwar.war.Goodwill.mood(this.view.goodwill()).name().toLowerCase(java.util.Locale.ROOT)));
        boolean feedback = this.feedbackTicks > 0;
        Component answer = null;
        if (feedback) {
            // die Antwort im Band: höchstens so breit, dass der Titel daneben noch Platz hat
            String text = this.view.feedback().getString();
            int room = WIDTH - 31 - 12 - 8 - Math.min(this.font.width(title), 110);
            answer = this.font.width(text) <= room ? this.view.feedback()
                    : Component.literal(Parchment.ellipsize(this.font, text, room)).withStyle(this.view.feedback().getStyle());
        }
        ArmyWidgets.header(g, this.font, x0, y0, banner, title, standing, answer, this.view.good());

        // links: der Gesandte im Rahmen, darunter das Wappen seines Reichs
        ArmyWidgets.portrait(g, x0 + PORTRAIT_X, y0 + PORTRAIT_Y);
        if (this.minecraft.level != null && this.minecraft.level.getEntity(this.view.entity()) instanceof RealmEnvoyEntity envoy) {
            InventoryScreen.extractEntityInInventoryFollowsMouse(g, x0 + PORTRAIT_X + 4, y0 + PORTRAIT_Y + 4, x0 + PORTRAIT_X + 64,
                    y0 + PORTRAIT_Y + 92, 33, 0.0625f, mouseX, mouseY, envoy);
        }
        Parchment.item(g, banner, x0 + PORTRAIT_X + 18, y0 + PORTRAIT_Y + 102, 2.0f);

        // rechts: Reich, Herrscher, Stärke und Schwäche, wie man zueinander steht
        int ix = x0 + INFO_X;
        int iy = y0 + PORTRAIT_Y;
        Parchment.fitted(g, this.font, realm.displayName().copy().withStyle(ChatFormatting.BOLD), ix, iy + 1, INFO_W, ArmyWidgets.LABEL);
        Parchment.fitted(g, this.font, Component.translatable("gui.kingdomsatwar.envoy.ruler", head.name()), ix, iy + 12, INFO_W, ArmyWidgets.MUTED);
        Component traits = Component.empty().append(realm.strength().displayName().copy().withColor(ArmyWidgets.GOOD))
                .append(Component.literal(" · ").withColor(ArmyWidgets.MUTED))
                .append(realm.weakness().displayName().copy().withColor(ArmyWidgets.BAD));
        Parchment.fitted(g, this.font, traits, ix, iy + 23, INFO_W, ArmyWidgets.LABEL);
        Parchment.fitted(g, this.font, this.situation(), ix, iy + 34, INFO_W, this.standingColor());
        Parchment.hLine(g, ix, y0 + ROWS_Y - 5, INFO_W);

        // die Angebote
        List<OpenEnvoyPayload.Line> offers = this.view.offers();
        if (offers.isEmpty()) {
            List<net.minecraft.util.FormattedCharSequence> lines = this.font.split(Component.translatable("gui.kingdomsatwar.envoy.nothing"),
                    INFO_W);
            for (int i = 0; i < Math.min(5, lines.size()); i++) {
                g.text(this.font, lines.get(i), ix, y0 + ROWS_Y + 2 + i * 10, ArmyWidgets.MUTED, false);
            }
        }
        for (int i = 0; i < Math.min(VISIBLE, offers.size() - this.scroll); i++) {
            OpenEnvoyPayload.Line line = offers.get(this.scroll + i);
            int ry = y0 + ROWS_Y + i * ROW_H;
            Parchment.item(g, this.icon(line.offer()), ix, ry + 2, 1.0f);
            int textW = INFO_W - 20 - BUTTON_W - 4;
            Parchment.fitted(g, this.font, Component.translatable("gui.kingdomsatwar.envoy.offer." + line.offer()).withStyle(ChatFormatting.BOLD),
                    ix + 20, ry + 1, textW, line.enabled() ? ArmyWidgets.LABEL : ArmyWidgets.MUTED);
            Component note = line.price() < 0 ? Component.translatable("gui.kingdomsatwar.envoy.receive", Coins.format(-line.price()))
                    .append(line.note().getString().isEmpty() ? Component.empty() : Component.literal(" · ").append(line.note())) : line.note();
            if (!note.getString().isEmpty()) {
                // (ohne die Farben der Münzen: Silber ist auf Pergament nicht zu lesen)
                Parchment.fitted(g, this.font, Component.literal(note.getString()), ix + 20, ry + 11, textW, line.enabled() ? ArmyWidgets.MUTED : ArmyWidgets.BAD);
            }
        }
        if (offers.size() > VISIBLE) {
            // (mit dem Mausrad geht es weiter; wie viel noch kommt, steht links unter dem Wappen)
            int below = offers.size() - VISIBLE - this.scroll;
            Component more = Component.literal(this.scroll > 0 ? "▲ " : "").append(below > 0 ? Component.translatable("gui.kingdomsatwar.envoy.more", below) : Component.empty());
            int mw = this.font.width(more);
            if (mw > 0) {
                g.text(this.font, more, x0 + PORTRAIT_X + 34 - mw / 2, y0 + BAR_Y - 15, ArmyWidgets.LABEL, false);
            }
        }

        // unten: die eigene Börse und die Ehrenworte dieses Reichs
        Parchment.hLine(g, x0 + 12, y0 + BAR_Y - 5, WIDTH - 24);
        Component purse = Component.translatable("gui.kingdomsatwar.town.purse");
        g.text(this.font, purse, x0 + 14, y0 + BAR_Y + 3, ArmyWidgets.MUTED, false);
        if (this.minecraft.player != null) {
            Parchment.price(g, this.font, x0 + 18 + this.font.width(purse), y0 + BAR_Y + 1, Coins.total(this.minecraft.player), ArmyWidgets.LABEL);
            int paroles = 0;
            for (ItemStack stack : this.minecraft.player.getInventory().getNonEquipmentItems()) {
                if (stack.is(Envoys.PAROLE.get()) && realm.id().equals(ParoleItem.realm(stack))) {
                    paroles += stack.getCount();
                }
            }
            Component prisoners = Component.translatable("gui.kingdomsatwar.envoy.prisoners", this.view.captives(), paroles);
            g.text(this.font, prisoners, x0 + WIDTH - 14 - this.font.width(prisoners), y0 + BAR_Y + 3, ArmyWidgets.MUTED, false);
        }
    }

    /** Eine Zeile dazu, wie es steht: im Krieg die Verluste des Reichs, sonst der Vertrag und ob es Tribut zahlt. */
    private Component situation() {
        String standing = this.view.standing();
        if (standing.equals("war")) {
            return Component.translatable("gui.kingdomsatwar.envoy.situation.war", this.view.losses());
        }
        Component base = Component.translatable("gui.kingdomsatwar.envoy.situation." + standing);
        if (this.view.tributary()) {
            base = base.copy().append(" · ").append(Component.translatable("gui.kingdomsatwar.envoy.situation.tributary"));
        }
        // (seit 2.0 kann ein Reich auch zerfallen: Ob es wankt, merkt man bei Hofe zuerst)
        return this.view.hold() == 0 ? base : base.copy().append(Component.literal(" · ").withColor(ArmyWidgets.MUTED))
                .append(Component.translatable("fall.kingdomsatwar.hold." + io.github.sirschrolli.kingdomsatwar.war.fall.Hold.Mood.of(this.view.hold()).id()).withColor(ArmyWidgets.BAD));
    }

    private int standingColor() {
        return switch (this.view.standing()) {
            case "war" -> ArmyWidgets.BAD;
            case "trade", "alliance" -> ArmyWidgets.GOOD;
            default -> ArmyWidgets.LABEL;
        };
    }

    private ItemStack icon(String offer) {
        return new ItemStack(switch (offer) {
            case "peace" -> Items.BANNER.pick(net.minecraft.world.item.DyeColor.WHITE);
            case "submit" -> Items.GOLDEN_HELMET;
            case "tribute" -> ModItems.SILVER_COIN.get();
            case "trade" -> Items.EMERALD;
            case "alliance" -> Items.SHIELD;
            case "aid" -> Items.IRON_SWORD;
            case "exchange", "ransom" -> Envoys.PAROLE.get();
            case "gift_purse" -> ModItems.GOLD_COIN.get();
            case "gift_wish" -> Items.ROSE_BUSH;
            case "gift_chest" -> Items.CHEST;
            case "ward" -> Items.WRITABLE_BOOK;
            case "pledge" -> Items.LEATHER_HELMET;
            case "embargo", "embargo_lift", "embargo_join" -> Items.BARREL;
            default -> Items.LEAD;
        });
    }

    /** Für das Spiel: das Fenster des Gesandten öffnen oder (wenn es schon offen ist) auffrischen. */
    public static void open(OpenEnvoyPayload payload) {
        net.minecraft.client.Minecraft minecraft = net.minecraft.client.Minecraft.getInstance();
        if (minecraft.gui.screen() instanceof EnvoyScreen screen && screen.entity() == payload.entity()) {
            screen.update(payload);
        } else {
            minecraft.gui.setScreen(new EnvoyScreen(payload));
        }
    }

    static @Nullable EnvoyScreen current() {
        return net.minecraft.client.Minecraft.getInstance().gui.screen() instanceof EnvoyScreen screen ? screen : null;
    }
}
