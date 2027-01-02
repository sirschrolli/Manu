package io.github.sirschrolli.kingdomsatwar.client.army;

import io.github.sirschrolli.kingdomsatwar.client.gui.UiMotion;
import io.github.sirschrolli.kingdomsatwar.client.gui.UiTheme;
import io.github.sirschrolli.kingdomsatwar.client.town.Parchment;
import io.github.sirschrolli.kingdomsatwar.network.FeudAnswerPayload;
import io.github.sirschrolli.kingdomsatwar.network.OpenFeudPayload;
import io.github.sirschrolli.kingdomsatwar.registry.Envoys;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.feud.Feuds;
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

/** Ein Bote wirbt um dich (Teil 10): links er selbst, oben, worum es geht und wie stark beide sind, darunter drei Karten – annehmen, mehr verlangen, ablehnen. */
public class FeudOfferScreen extends Screen implements UiTheme.ParchmentStyle {
    private static final int WIDTH = ArmyWidgets.WIDTH;
    private static final int HEIGHT = ArmyWidgets.HEIGHT;
    private static final int PORTRAIT_X = 12;
    private static final int PORTRAIT_Y = 34;
    private static final int CARD_X = 88;
    private static final int CARD_Y = 91;
    private static final int CARD_W = WIDTH - CARD_X - 12;
    private static final int CARD_H = 35;
    private static final int GAP = 3;
    private static final String[] WAYS = {"accept", "haggle", "refuse"};

    private final OpenFeudPayload view;
    private final Realm realm;
    private final Realm foe;
    private long openedAt;
    private int left;
    private int top;

    public FeudOfferScreen(OpenFeudPayload view) {
        super(Component.translatable("gui.kingdomsatwar.feud.title"));
        this.view = view;
        this.realm = Realm.byId(view.realm());
        this.foe = Realm.byId(view.foe());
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
            card.active = i != Feuds.HAGGLE || !this.view.haggled();
        }
    }

    private void answer(int way) {
        ClientPacketDistributor.sendToServer(new FeudAnswerPayload(this.view.entity(), way));
        if (way != Feuds.HAGGLE) {
            this.onClose();                                                                  // (nach dem Feilschen kommt sein neues Angebot – oder er geht)
        } else {
            this.children().forEach(child -> {
                if (child instanceof Card card) {
                    card.active = false;
                }
            });
        }
    }

    private static ItemStack icon(int way) {
        return switch (way) {
            case 0 -> new ItemStack(Items.IRON_SWORD);
            case 1 -> new ItemStack(Items.GOLD_INGOT);
            default -> new ItemStack(Envoys.CHARTER.get());
        };
    }

    /** Eine Karte: Bild, was man tut und was daraus wird. */
    private final class Card extends Button {
        private final int way;

        Card(int x, int y, int way, OnPress press) {
            super(x, y, CARD_W, CARD_H, Component.translatable("gui.kingdomsatwar.feud." + WAYS[way]), press, DEFAULT_NARRATION);
            this.way = way;
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
            FeudOfferScreen screen = FeudOfferScreen.this;
            boolean hover = this.active && (this.isHovered() || this.isFocused() && Minecraft.getInstance().getLastInputType().isKeyboard());
            Parchment.card(g, this.getX(), this.getY(), this.getWidth(), this.getHeight(), hover, false);
            Parchment.item(g, icon(this.way), this.getX() + 5, this.getY() + 5, 1.0f);
            int x = this.getX() + 26;
            int ink = !this.active ? ArmyWidgets.MUTED : hover ? 0xFF7A3E08 : ArmyWidgets.LABEL;
            g.text(screen.font, this.getMessage().copy().withStyle(ChatFormatting.BOLD), x, this.getY() + 4, ink, false);
            if (this.way == 0) {
                Parchment.price(g, screen.font, this.getX() + CARD_W - 6 - Parchment.priceWidth(screen.font, screen.view.price()), this.getY() + 4, screen.view.price(), ArmyWidgets.LABEL);
            }
            Component text = switch (this.way) {
                case 0 -> screen.view.both() ? Component.translatable("gui.kingdomsatwar.feud.accept.both", screen.foe.shortName())
                        : Component.translatable(screen.view.war() ? "gui.kingdomsatwar.feud.accept.peace" : screen.view.cause() >= io.github.sirschrolli.kingdomsatwar.war.feud.Feud.CIVIL
                                ? "fall.kingdomsatwar.accept" : "gui.kingdomsatwar.feud.accept.desc", screen.realm.shortName());
                case 1 -> Component.translatable(screen.view.haggled() ? "gui.kingdomsatwar.feud.haggle.done" : "gui.kingdomsatwar.feud.haggle.desc");
                default -> Component.translatable("gui.kingdomsatwar.feud.refuse.desc");
            };
            List<FormattedCharSequence> lines = screen.font.split(text, CARD_W - 31);
            for (int i = 0; i < Math.min(2, lines.size()); i++) {
                g.text(screen.font, lines.get(i), x, this.getY() + 14 + i * 10, this.way == 0 && screen.view.both() ? ArmyWidgets.BAD : ArmyWidgets.MUTED, false);
            }
        }
    }

    @Override
    public void tick() {
        if (this.minecraft.player == null || this.minecraft.level == null || !(this.minecraft.level.getEntity(this.view.entity()) instanceof MessengerEntity messenger)
                || this.minecraft.player.distanceToSqr(messenger) > 9.0 * 9.0) {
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
            ArmyWidgets.header(g, this.font, x0, y0, banner, Component.translatable("gui.kingdomsatwar.feud.from", this.realm.shortName()).withStyle(ChatFormatting.BOLD),
                    Component.translatable("gui.kingdomsatwar.feud.distance", this.view.distance()), null, true);
            ArmyWidgets.portrait(g, x0 + PORTRAIT_X, y0 + PORTRAIT_Y);
            if (this.minecraft.level != null && this.minecraft.level.getEntity(this.view.entity()) instanceof MessengerEntity messenger) {
                InventoryScreen.extractEntityInInventoryFollowsMouse(g, x0 + PORTRAIT_X + 4, y0 + PORTRAIT_Y + 4, x0 + PORTRAIT_X + 64, y0 + PORTRAIT_Y + 92, 40, 0.06f, mouseX, mouseY, messenger);
            }
            // wie stark beide sind: je Seite das Banner und so viele Schilde, wie das Reich zählt
            this.strength(g, x0 + PORTRAIT_X, y0 + PORTRAIT_Y + 104, banner, this.view.strength());
            this.strength(g, x0 + PORTRAIT_X, y0 + PORTRAIT_Y + 124, CaptainsScreen.banner(this.foe), this.view.foeStrength());
            int y = y0 + 34;
            for (FormattedCharSequence line : this.font.split(this.plea(), CARD_W)) {
                g.text(this.font, line, x0 + CARD_X, y, ArmyWidgets.LABEL, false);
                y += 10;
                if (y > y0 + 34 + 30) {
                    break;
                }
            }
            Parchment.fitted(g, this.font, Component.translatable("gui.kingdomsatwar.feud.ask", this.foe.shortName()).withStyle(ChatFormatting.ITALIC), x0 + CARD_X, Math.max(y + 2, y0 + 76), CARD_W,
                    ArmyWidgets.MUTED);
        } finally {
            UiMotion.end(g);
        }
    }

    /** Womit er kommt. Geht es um einen Thron, spricht der Bote des Anwärters anders als der des Herrschers (und der Anwärter stammt nicht aus der Burg, um die es geht). */
    private Component plea() {
        int cause = this.view.cause();
        if (cause < io.github.sirschrolli.kingdomsatwar.war.feud.Feud.CIVIL) {
            return Component.translatable("feud.kingdomsatwar.plea." + Math.floorMod(cause, 8), this.foe.shortName());
        }
        // (wer den Thron schon hat, dessen Bote kommt mit einem doppelt so großen Grund, siehe Feuds)
        boolean rebel = cause < 2 * io.github.sirschrolli.kingdomsatwar.war.feud.Feud.CIVIL;
        return Component.translatable("fall.kingdomsatwar.plea." + (rebel ? "rebel" : "ruler"), this.foe.shortName(),
                io.github.sirschrolli.kingdomsatwar.war.fall.Hold.reason(cause % io.github.sirschrolli.kingdomsatwar.war.feud.Feud.CIVIL));
    }

    private void strength(GuiGraphicsExtractor g, int x, int y, ItemStack banner, int count) {
        Parchment.item(g, banner, x, y, 1.0f);
        for (int i = 0; i < 4; i++) {
            int sx = x + 19 + i * 12;
            int color = i < count ? 0xFF7A5420 : 0x407A5420;
            g.fill(sx, y + 4, sx + 8, y + 9, color);
            g.fill(sx + 1, y + 9, sx + 7, y + 11, color);
            g.fill(sx + 3, y + 11, sx + 5, y + 13, color);
        }
    }

    static void open(OpenFeudPayload view) {
        Minecraft.getInstance().gui.setScreen(new FeudOfferScreen(view));
    }
}
