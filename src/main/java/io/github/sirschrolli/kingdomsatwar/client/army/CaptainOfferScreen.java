package io.github.sirschrolli.kingdomsatwar.client.army;

import io.github.sirschrolli.kingdomsatwar.client.gui.UiMotion;
import io.github.sirschrolli.kingdomsatwar.client.gui.UiTheme;
import io.github.sirschrolli.kingdomsatwar.client.town.Parchment;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity;
import io.github.sirschrolli.kingdomsatwar.network.CaptainAnswerPayload;
import io.github.sirschrolli.kingdomsatwar.network.OpenCaptainPayload;
import io.github.sirschrolli.kingdomsatwar.registry.Envoys;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.captain.CaptainBadge;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.Nullable;

/**
 * Ein Hauptmann kniet vor dir (Teil 10): links er selbst, rechts drei Karten – in Dienst nehmen, laufen lassen, sein Ehrenwort nehmen. Gebaut wie das
 * Fenster der Urteile über die Herrscher ({@link VerdictScreen}).
 */
public class CaptainOfferScreen extends Screen implements UiTheme.ParchmentStyle {
    private static final int WIDTH = ArmyWidgets.WIDTH;
    private static final int HEIGHT = ArmyWidgets.HEIGHT;
    private static final int PORTRAIT_X = 12;
    private static final int PORTRAIT_Y = 34;
    private static final int CARD_X = 88;
    private static final int CARD_Y = 60;
    private static final int CARD_W = WIDTH - CARD_X - 12;
    private static final int CARD_H = 45;
    private static final int GAP = 4;
    private static final String[] WAYS = {"hire", "spare", "parole"};

    private final OpenCaptainPayload view;
    private final @Nullable CaptainBadge badge;
    private final Realm realm;
    private long openedAt;
    private int left;
    private int top;

    public CaptainOfferScreen(OpenCaptainPayload view) {
        super(Component.translatable("gui.kingdomsatwar.captain.title"));
        this.view = view;
        this.badge = CaptainBadge.read(view.badge());
        this.realm = Realm.byId(view.realm());
    }

    @Override
    protected void init() {
        if (this.openedAt == 0L) {
            this.openedAt = Util.getMillis();
        }
        this.left = (this.width - WIDTH) / 2;
        this.top = (this.height - HEIGHT) / 2;
        for (int i = 0; i < WAYS.length; i++) {
            int way = i;
            Card card = this.addRenderableWidget(new Card(this.left + CARD_X, this.top + CARD_Y + i * (CARD_H + GAP), i, b -> this.answer(way)));
            card.active = i != 0 || this.affordable();
        }
    }

    private boolean affordable() {
        return this.minecraft.player != null && (this.minecraft.player.isCreative() || Coins.canAfford(this.minecraft.player, this.view.price()));
    }

    private void answer(int way) {
        ClientPacketDistributor.sendToServer(new CaptainAnswerPayload(this.view.entity(), way));
        this.onClose();
    }

    private static ItemStack icon(int way) {
        return switch (way) {
            case 0 -> new ItemStack(Items.GOLDEN_HELMET);
            case 1 -> new ItemStack(Items.WIND_CHARGE);
            default -> new ItemStack(Envoys.CHARTER.get());
        };
    }

    /** Eine Karte: Bild, was man tut und was daraus wird. */
    private final class Card extends Button {
        private final int way;

        Card(int x, int y, int way, OnPress press) {
            super(x, y, CARD_W, CARD_H, Component.translatable("gui.kingdomsatwar.captain." + WAYS[way]), press, DEFAULT_NARRATION);
            this.way = way;
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
            CaptainOfferScreen screen = CaptainOfferScreen.this;
            boolean hover = this.active && (this.isHovered() || this.isFocused() && Minecraft.getInstance().getLastInputType().isKeyboard());
            Parchment.card(g, this.getX(), this.getY(), this.getWidth(), this.getHeight(), hover, false);
            Parchment.item(g, icon(this.way), this.getX() + 5, this.getY() + 5, 1.0f);
            int x = this.getX() + 26;
            g.text(screen.font, this.getMessage().copy().withStyle(ChatFormatting.BOLD), x, this.getY() + 5, hover ? 0xFF7A3E08 : ArmyWidgets.LABEL, false);
            if (this.way == 0) {
                Parchment.price(g, screen.font, this.getX() + CARD_W - 6 - Parchment.priceWidth(screen.font, screen.view.price()), this.getY() + 5, screen.view.price(),
                        this.active ? ArmyWidgets.LABEL : ArmyWidgets.BAD);
            }
            Component text = switch (this.way) {
                case 0 -> screen.badge == null ? Component.empty() : Component.translatable("captain.kingdomsatwar.quirk." + screen.badge.quirk().id() + ".own");
                case 1 -> Component.translatable("gui.kingdomsatwar.captain.spare.desc", screen.view.days());
                default -> Component.translatable("gui.kingdomsatwar.captain.parole.desc");
            };
            List<FormattedCharSequence> lines = screen.font.split(text, CARD_W - 31);
            for (int i = 0; i < Math.min(2, lines.size()); i++) {
                g.text(screen.font, lines.get(i), x, this.getY() + 18 + i * 10, ArmyWidgets.MUTED, false);
            }
        }
    }

    @Override
    public void tick() {
        if (this.minecraft.player == null || this.minecraft.level == null || !(this.minecraft.level.getEntity(this.view.entity()) instanceof RealmWarriorEntity man)
                || this.minecraft.player.distanceToSqr(man) > 9.0 * 9.0) {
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
            int x0 = this.left;
            int y0 = this.top;
            ItemStack banner = CaptainsScreen.banner(this.realm);
            ArmyWidgets.header(g, this.font, x0, y0, banner, this.title.copy().withStyle(ChatFormatting.BOLD), Component.literal(this.realm.shortName().getString()), null, true);
            ArmyWidgets.portrait(g, x0 + PORTRAIT_X, y0 + PORTRAIT_Y);
            if (this.minecraft.level != null && this.minecraft.level.getEntity(this.view.entity()) instanceof RealmWarriorEntity man) {
                InventoryScreen.extractEntityInInventoryFollowsMouse(g, x0 + PORTRAIT_X + 4, y0 + PORTRAIT_Y + 4, x0 + PORTRAIT_X + 64, y0 + PORTRAIT_Y + 92, 40, -0.14f, mouseX, mouseY, man);
            }
            Parchment.item(g, banner, x0 + PORTRAIT_X + 18, y0 + PORTRAIT_Y + 102, 2.0f);
            if (this.badge != null) {
                Parchment.fitted(g, this.font, this.badge.fullName().withStyle(ChatFormatting.BOLD), x0 + CARD_X, y0 + 34, CARD_W, ArmyWidgets.LABEL);
                Parchment.fitted(g, this.font, Component.translatable("gui.kingdomsatwar.captain.rank", this.badge.title(), this.badge.level()), x0 + CARD_X, y0 + 46, CARD_W, ArmyWidgets.MUTED);
            }
        } finally {
            UiMotion.end(g);
        }
    }

    static void open(OpenCaptainPayload view) {
        Minecraft.getInstance().gui.setScreen(new CaptainOfferScreen(view));
    }
}
