package io.github.sirschrolli.kingdomsatwar.client.army;

import io.github.sirschrolli.kingdomsatwar.client.gui.UiMotion;
import io.github.sirschrolli.kingdomsatwar.client.gui.UiTheme;
import io.github.sirschrolli.kingdomsatwar.client.town.Parchment;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.network.FeudAnswerPayload;
import io.github.sirschrolli.kingdomsatwar.network.OpenTermsPayload;
import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.feud.MessengerEntity;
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

/** Ein Herold unter der weißen Fahne (Teil 10): Eine ausgehungerte Burg bietet ihre Übergabe an – oder das Heer vor der eigenen Siedlung nennt seinen Preis. */
public class TermsScreen extends Screen implements UiTheme.ParchmentStyle {
    private static final int WIDTH = ArmyWidgets.WIDTH;
    private static final int HEIGHT = ArmyWidgets.HEIGHT;
    private static final int PORTRAIT_X = 12;
    private static final int PORTRAIT_Y = 34;
    private static final int CARD_X = 88;
    private static final int CARD_W = WIDTH - CARD_X - 12;
    private static final int CARD_H = 36;
    private static final int GAP = 3;

    private final OpenTermsPayload view;
    private final Realm realm;
    private final boolean castle;
    private final String[] ways;
    private final int cardsY;
    private long openedAt;
    private int left;
    private int top;

    public TermsScreen(OpenTermsPayload view) {
        super(Component.translatable("gui.kingdomsatwar.terms.title"));
        this.view = view;
        this.realm = Realm.byId(view.realm());
        this.castle = view.kind() == OpenTermsPayload.CASTLE;
        this.ways = this.castle ? new String[] {"take", "submit", "merciless"} : new String[] {"pay", "defy"};
        this.cardsY = this.castle ? 86 : 108;
    }

    @Override
    protected void init() {
        if (this.openedAt == 0L) {
            this.openedAt = Util.getMillis();
        }
        this.left = (this.width - WIDTH) / 2;
        this.top = (this.height - HEIGHT) / 2;
        for (int i = 0; i < this.ways.length; i++) {
            int way = i;
            this.addRenderableWidget(new Card(this.left + CARD_X, this.top + this.cardsY + i * (CARD_H + GAP), i, button -> {
                ClientPacketDistributor.sendToServer(new FeudAnswerPayload(this.view.entity(), way));
                this.onClose();
            }));
        }
    }

    private ItemStack icon(int way) {
        if (!this.castle) {
            return new ItemStack(way == 0 ? Items.GOLD_INGOT : Items.SHIELD);
        }
        return switch (way) {
            case 0 -> CaptainsScreen.banner(this.realm);
            case 1 -> new ItemStack(Items.GOLD_INGOT);
            default -> new ItemStack(ModItems.STEEL_SWORD.get());
        };
    }

    /** Eine Karte: Bild, was man tut und was daraus wird. */
    private final class Card extends Button {
        private final int way;

        Card(int x, int y, int way, OnPress press) {
            super(x, y, CARD_W, CARD_H, Component.translatable("gui.kingdomsatwar.terms." + TermsScreen.this.ways[way]), press, DEFAULT_NARRATION);
            this.way = way;
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
            TermsScreen screen = TermsScreen.this;
            boolean hover = this.active && (this.isHovered() || this.isFocused() && Minecraft.getInstance().getLastInputType().isKeyboard());
            Parchment.card(g, this.getX(), this.getY(), this.getWidth(), this.getHeight(), hover, false);
            Parchment.item(g, screen.icon(this.way), this.getX() + 5, this.getY() + 6, 1.0f);
            int x = this.getX() + 26;
            g.text(screen.font, this.getMessage().copy().withStyle(ChatFormatting.BOLD), x, this.getY() + 4, hover ? 0xFF7A3E08 : ArmyWidgets.LABEL, false);
            if (screen.castle && this.way == 1 || !screen.castle && this.way == 0) {
                Parchment.price(g, screen.font, this.getX() + CARD_W - 6 - Parchment.priceWidth(screen.font, screen.view.gold()), this.getY() + 4, screen.view.gold(), ArmyWidgets.LABEL);
            }
            Component text = screen.castle && this.way == 1 ? Component.translatable("gui.kingdomsatwar.terms.submit.desc", Coins.format(screen.view.daily()).getString())
                    : Component.translatable("gui.kingdomsatwar.terms." + screen.ways[this.way] + ".desc", screen.realm.shortName(), screen.view.men());
            List<FormattedCharSequence> lines = screen.font.split(text, CARD_W - 31);
            for (int i = 0; i < Math.min(2, lines.size()); i++) {
                g.text(screen.font, lines.get(i), x, this.getY() + 14 + i * 10, ArmyWidgets.MUTED, false);
            }
        }
    }

    @Override
    public void tick() {
        if (this.minecraft.player == null || this.minecraft.level == null || !(this.minecraft.level.getEntity(this.view.entity()) instanceof MessengerEntity herald)
                || this.minecraft.player.distanceToSqr(herald) > 9.0 * 9.0) {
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
            ArmyWidgets.header(g, this.font, x0, y0, CaptainsScreen.banner(this.realm), Component.translatable("gui.kingdomsatwar.terms.from", this.realm.shortName()).withStyle(ChatFormatting.BOLD),
                    Component.translatable("gui.kingdomsatwar.terms.men", this.view.men()), null, true);
            ArmyWidgets.portrait(g, x0 + PORTRAIT_X, y0 + PORTRAIT_Y);
            if (this.minecraft.level != null && this.minecraft.level.getEntity(this.view.entity()) instanceof MessengerEntity herald) {
                InventoryScreen.extractEntityInInventoryFollowsMouse(g, x0 + PORTRAIT_X + 4, y0 + PORTRAIT_Y + 4, x0 + PORTRAIT_X + 64, y0 + PORTRAIT_Y + 92, 29, 0.42f, mouseX, mouseY, herald);     // (so passt auch die Fahne ins Bild)
            }
            int y = y0 + 34;
            Component speech = this.castle ? Component.translatable("gui.kingdomsatwar.terms.speech.castle", this.view.name())
                    : Component.translatable("gui.kingdomsatwar.terms.speech.town", this.view.name(), this.view.daily());
            for (FormattedCharSequence line : this.font.split(speech, CARD_W)) {
                if (y > y0 + this.cardsY - 12) {
                    break;
                }
                g.text(this.font, line, x0 + CARD_X, y, ArmyWidgets.LABEL, false);
                y += 10;
            }
        } finally {
            UiMotion.end(g);
        }
    }

    static void open(OpenTermsPayload view) {
        Minecraft.getInstance().gui.setScreen(new TermsScreen(view));
    }
}
