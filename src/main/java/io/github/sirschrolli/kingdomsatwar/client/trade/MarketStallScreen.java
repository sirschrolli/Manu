package io.github.sirschrolli.kingdomsatwar.client.trade;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.economy.Coin;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.trade.MarketPrices;
import io.github.sirschrolli.kingdomsatwar.trade.MarketStallBlockEntity;
import io.github.sirschrolli.kingdomsatwar.trade.MarketStallMenu;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;

/**
 * Das Fenster des Marktstands (seit 2.3): oben die gestreifte Markise in der Farbe des Stands, darunter die Auslage, links die
 * Kasse und rechts, wie es auf dem Markt steht – offen oder geschlossen, wie viele Leute in der Nähe sind, was heute verkauft
 * wurde. Unter der Maus zeigt jede Ware ihren Marktpreis.
 */
public class MarketStallScreen extends AbstractContainerScreen<MarketStallMenu> {
    private static final Identifier BACKGROUND = KingdomsAtWar.id("textures/gui/market_stall.png");
    private static final int WIDTH = 176;
    private static final int HEIGHT = 186;
    /** Die Markise: Höhe der Streifen und Breite eines Streifens. */
    private static final int AWNING = 13;
    private static final int STRIPE = 8;

    public MarketStallScreen(MarketStallMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, WIDTH, HEIGHT);
        this.titleLabelY = 19;
        this.inventoryLabelY = MarketStallMenu.INVENTORY_Y - 11;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractBackground(g, mouseX, mouseY, a);
        int x = this.leftPos;
        int y = this.topPos;
        g.blit(RenderPipelines.GUI_TEXTURED, BACKGROUND, x, y, 0.0f, 0.0f, this.imageWidth, this.imageHeight, 256, 256);
        this.awning(g, x, y, this.menu.color());
    }

    /** Die Markise über dem Fenster: Streifen in der Farbe des Stands und Cremeweiß, unten Bögen, oben eine Stange. */
    private void awning(GuiGraphicsExtractor g, int x, int y, DyeColor color) {
        int dye = 0xFF000000 | color.getTextureDiffuseColor();
        int cloth = color == DyeColor.WHITE ? 0xFFD9D4C7 : dye;
        int cream = color == DyeColor.WHITE || color == DyeColor.LIGHT_GRAY || color == DyeColor.YELLOW ? 0xFFF4EFE2 : 0xFFF1E9D6;
        int dark = ARGB.scaleRGB(cloth, 0.72f);
        int creamDark = ARGB.scaleRGB(cream, 0.82f);
        int x0 = x + 3;
        int x1 = x + WIDTH - 3;
        for (int sx = x0, i = 0; sx < x1; sx += STRIPE, i++) {
            int ex = Math.min(x1, sx + STRIPE);
            boolean colored = i % 2 == 0;
            int main = colored ? cloth : cream;
            int shade = colored ? dark : creamDark;
            g.fill(sx, y + 3, ex, y + AWNING, main);
            // eine Falte an der rechten Kante jedes Streifens
            g.fill(ex - 1, y + 3, ex, y + AWNING, shade);
            // der Bogen unten: in der Mitte am tiefsten
            int w = ex - sx;
            g.fill(sx + 1, y + AWNING, ex - 1, y + AWNING + 1, main);
            g.fill(sx + 2, y + AWNING + 1, ex - 2, y + AWNING + 2, main);
            if (w >= 6) {
                g.fill(sx + 3, y + AWNING + 2, ex - 3, y + AWNING + 3, shade);
            }
        }
        // die Stange oben und ein Schatten unter dem Saum
        g.fill(x + 2, y + 2, x + WIDTH - 2, y + 4, 0xFF6B4A2B);
        g.fill(x + 2, y + 4, x + WIDTH - 2, y + 5, 0x40000000);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        super.extractLabels(g, mouseX, mouseY);
        // die Kasse
        g.text(this.font, Component.translatable("gui.kingdomsatwar.market_stall.till"), 8, MarketStallMenu.COINS_Y - 10, 0xFF404040, false);
        // wie es auf dem Markt steht
        int tx = 66;
        int ty = MarketStallMenu.COINS_Y - 10;
        int status = this.menu.status();
        int customers = this.menu.customers();
        Component line = switch (status) {
            case MarketStallBlockEntity.OPEN -> Component.translatable("gui.kingdomsatwar.market_stall.open", customers);
            case MarketStallBlockEntity.NO_CUSTOMERS -> Component.translatable("gui.kingdomsatwar.market_stall.no_customers");
            case MarketStallBlockEntity.EMPTY -> Component.translatable("gui.kingdomsatwar.market_stall.empty");
            default -> Component.translatable("gui.kingdomsatwar.market_stall.closed");
        };
        int color = switch (status) {
            case MarketStallBlockEntity.OPEN -> 0xFF2E7D32;
            case MarketStallBlockEntity.CLOSED -> 0xFF4A4A8A;
            default -> 0xFF9A5B12;
        };
        this.small(g, line, tx, ty, color);
        if (status == MarketStallBlockEntity.OPEN) {
            int wait = this.menu.waitSeconds();
            this.small(g, wait <= 0 ? Component.translatable("gui.kingdomsatwar.market_stall.coming")
                    : Component.translatable("gui.kingdomsatwar.market_stall.next", Math.max(1, (wait + 9) / 10 * 10)), tx, ty + 9, 0xFF555555);
        } else {
            Component hint = switch (status) {
                case MarketStallBlockEntity.NO_CUSTOMERS -> Component.translatable("gui.kingdomsatwar.market_stall.no_customers.hint");
                case MarketStallBlockEntity.EMPTY -> Component.translatable("gui.kingdomsatwar.market_stall.empty.hint");
                default -> Component.translatable("gui.kingdomsatwar.market_stall.closed.hint");
            };
            this.small(g, hint, tx, ty + 9, 0xFF555555);
        }
        this.small(g, Component.translatable("gui.kingdomsatwar.market_stall.today", this.menu.salesToday()), tx, ty + 20, 0xFF404040);
        this.small(g, Component.translatable("gui.kingdomsatwar.market_stall.earned").append(" ").append(onBoard(this.menu.earnedToday())),
                tx, ty + 29, 0xFF404040);
    }

    /** Ein Betrag auf dem hellen Schild: die Münzen in dunkleren Farben (die gewohnten sind für dunklen Grund gemacht). */
    private static Component onBoard(int amount) {
        net.minecraft.network.chat.MutableComponent text = Component.empty();
        int rest = Math.max(0, amount);
        boolean any = false;
        Coin[] coins = Coin.values();
        int[] dark = {0xFF8A4A1C, 0xFF4E5866, 0xFF8C6400};
        for (int i = coins.length - 1; i >= 0; i--) {
            int count = rest / coins[i].value();
            rest -= count * coins[i].value();
            if (count > 0 || i == 0 && !any) {
                if (any) {
                    text.append(" ");
                }
                text.append(Component.translatable("coin.kingdomsatwar." + coins[i].id(), count).withColor(dark[i] & 0xFFFFFF));
                any = true;
            }
        }
        return text;
    }

    /** Ein Preis: kleine Beträge mit einer Nachkommastelle (3,5 Bronze), sonst in Münzen. */
    private static Component price(double value) {
        if (value < Coin.SILVER.value() && Math.abs(value - Math.round(value)) >= 0.05) {
            return Component.translatable("coin.kingdomsatwar.bronze", io.github.sirschrolli.kingdomsatwar.client.hero.HeroGui.decimal(value))
                    .withColor(Coin.BRONZE.color());
        }
        return Coins.format((int) Math.round(value));
    }

    /** Ein Text in drei Viertel Größe. */
    private void small(GuiGraphicsExtractor g, Component text, int x, int y, int color) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(0.75f, 0.75f);
        g.text(this.font, text, 0, 0, color, false);
        g.pose().popMatrix();
    }

    /** Unter der Maus: der Marktpreis der Ware – in der Auslage und im Inventar. */
    @Override
    protected List<Component> getTooltipFromContainerItem(ItemStack stack) {
        List<Component> lines = new ArrayList<>(super.getTooltipFromContainerItem(stack));
        Slot slot = this.hoveredSlot;
        if (slot != null && slot.index >= MarketStallBlockEntity.GOODS && slot.index < MarketStallBlockEntity.SLOTS) {
            return lines;
        }
        MarketPrices.Lot lot = MarketPrices.lot(stack);
        if (lot == null) {
            lines.add(Component.translatable("gui.kingdomsatwar.market_stall.unsellable").withStyle(ChatFormatting.DARK_GRAY));
        } else {
            // im Spiel gilt immer die volle Härte (der Markt zahlt 70 %)
            double value = MarketPrices.value(stack.copyWithCount(lot.count()), lot.count(), true);
            lines.add(Component.translatable("gui.kingdomsatwar.market_stall.price", lot.count(), price(value)).withStyle(ChatFormatting.GOLD));
        }
        return lines;
    }
}
