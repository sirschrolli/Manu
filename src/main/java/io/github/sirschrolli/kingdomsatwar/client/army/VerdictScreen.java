package io.github.sirschrolli.kingdomsatwar.client.army;

import io.github.sirschrolli.kingdomsatwar.client.gui.UiMotion;
import io.github.sirschrolli.kingdomsatwar.client.gui.UiTheme;
import io.github.sirschrolli.kingdomsatwar.client.town.Parchment;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.entity.realm.ruler.RealmLordEntity;
import io.github.sirschrolli.kingdomsatwar.network.OpenVerdictPayload;
import io.github.sirschrolli.kingdomsatwar.network.VerdictPayload;
import io.github.sirschrolli.kingdomsatwar.registry.Jails;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.RulerHead;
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

/**
 * Das Urteil (seit 2.0, Pergament wie das Fenster des Gesandten): links kniet der besiegte Herrscher im Bilderrahmen, darunter hängt sein
 * Wappen; rechts drei Karten – begnadigen, absetzen, gefangen nehmen –, auf jeder steht, was daraus wird. Ein Klick auf eine Karte ist das
 * Urteil. Wer das Fenster schließt, kann ihn noch einmal ansprechen, solange er kniet.
 */
public class VerdictScreen extends Screen implements UiTheme.ParchmentStyle {
    private static final int WIDTH = ArmyWidgets.WIDTH;
    private static final int HEIGHT = ArmyWidgets.HEIGHT;
    private static final int PORTRAIT_X = 12;
    private static final int PORTRAIT_Y = 34;
    private static final int CARD_X = 88;
    private static final int CARD_Y = 48;
    private static final int CARD_W = WIDTH - CARD_X - 12;
    private static final int CARD_H = 49;
    private static final int GAP = 4;
    private static final String[] VERDICTS = {"pardon", "depose", "capture"};

    private final OpenVerdictPayload view;
    private final RulerHead head;
    private long openedAt;
    private int left;
    private int top;

    public VerdictScreen(OpenVerdictPayload view) {
        super(Component.translatable("gui.kingdomsatwar.verdict.title"));
        this.view = view;
        this.head = new RulerHead(Realm.byId(view.realm()), view.reign());
    }

    @Override
    protected void init() {
        if (this.openedAt == 0L) {
            this.openedAt = Util.getMillis();
        }
        this.left = (this.width - WIDTH) / 2;
        this.top = (this.height - HEIGHT) / 2;
        for (int i = 0; i < VERDICTS.length; i++) {
            int verdict = i;
            this.addRenderableWidget(new Card(this.left + CARD_X, this.top + CARD_Y + i * (CARD_H + GAP), i, b -> this.speak(verdict)));
        }
    }

    private void speak(int verdict) {
        ClientPacketDistributor.sendToServer(new VerdictPayload(this.view.lord(), verdict));
        this.onClose();
    }

    private Component text(int verdict) {
        String key = "gui.kingdomsatwar.verdict." + VERDICTS[verdict] + (this.view.conquered() && verdict < 2 ? ".conquered" : ".desc");
        return switch (verdict) {
            case 0 -> Component.translatable(key, ink(this.view.tribute()));
            case 2 -> Component.translatable(key, ink(this.view.ransom()));
            default -> Component.translatable(key);
        };
    }

    /** Eine Summe in Tinte: Silber wäre auf dem Pergament nicht zu lesen. */
    private static Component ink(int amount) {
        return Component.literal(Coins.format(amount).getString()).withColor(ArmyWidgets.LABEL & 0xFFFFFF);
    }

    private static ItemStack icon(int verdict) {
        return switch (verdict) {
            case 0 -> new ItemStack(Items.WRITABLE_BOOK);
            case 1 -> new ItemStack(Items.GOLDEN_HELMET);
            default -> new ItemStack(Jails.SHACKLES.get());
        };
    }

    /** Eine Karte: Bild, Name des Urteils und zwei, drei Zeilen, was daraus wird. */
    private final class Card extends Button {
        private final int verdict;

        Card(int x, int y, int verdict, OnPress press) {
            super(x, y, CARD_W, CARD_H, Component.translatable("gui.kingdomsatwar.verdict." + VERDICTS[verdict]), press, DEFAULT_NARRATION);
            this.verdict = verdict;
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
            boolean hover = this.isHovered() || this.isFocused() && Minecraft.getInstance().getLastInputType().isKeyboard();
            Parchment.card(g, this.getX(), this.getY(), this.getWidth(), this.getHeight(), hover, false);
            Parchment.item(g, icon(this.verdict), this.getX() + 5, this.getY() + 5, 1.0f);
            int x = this.getX() + 26;
            g.text(VerdictScreen.this.font, Component.translatable("gui.kingdomsatwar.verdict." + VERDICTS[this.verdict]).withStyle(ChatFormatting.BOLD), x, this.getY() + 5,
                    hover ? 0xFF7A3E08 : ArmyWidgets.LABEL, false);
            List<FormattedCharSequence> lines = VerdictScreen.this.font.split(text(this.verdict), CARD_W - 31);
            for (int i = 0; i < Math.min(3, lines.size()); i++) {
                g.text(VerdictScreen.this.font, lines.get(i), x, this.getY() + 17 + i * 10, ArmyWidgets.MUTED, false);
            }
        }
    }

    @Override
    public void tick() {
        if (this.minecraft.player == null || this.minecraft.level == null || !(this.minecraft.level.getEntity(this.view.lord()) instanceof RealmLordEntity lord)
                || lord.fate() != RealmLordEntity.KNEELS || this.minecraft.player.distanceToSqr(lord) > 9.0 * 9.0) {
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
            Realm realm = this.head.realm();
            ItemStack banner = this.minecraft.level == null ? new ItemStack(Items.BANNER.pick(net.minecraft.world.item.DyeColor.WHITE))
                    : realm.banner(this.minecraft.level.registryAccess());
            ArmyWidgets.header(g, this.font, x0, y0, banner, this.title.copy().withStyle(ChatFormatting.BOLD), Component.literal(realm.shortName().getString()), null, true);
            ArmyWidgets.portrait(g, x0 + PORTRAIT_X, y0 + PORTRAIT_Y);
            if (this.minecraft.level != null && this.minecraft.level.getEntity(this.view.lord()) instanceof RealmLordEntity lord) {
                // (er kniet: Sein Leib füllt den Rahmen, der Kopf steht im oberen Drittel)
                InventoryScreen.extractEntityInInventoryFollowsMouse(g, x0 + PORTRAIT_X + 4, y0 + PORTRAIT_Y + 4, x0 + PORTRAIT_X + 64, y0 + PORTRAIT_Y + 92, 42, -0.14f,
                        mouseX, mouseY, lord);
            }
            Parchment.item(g, banner, x0 + PORTRAIT_X + 18, y0 + PORTRAIT_Y + 102, 2.0f);
            Parchment.fitted(g, this.font, this.head.name().copy().withStyle(ChatFormatting.BOLD), x0 + CARD_X, y0 + 36, CARD_W, ArmyWidgets.LABEL);
        } finally {
            UiMotion.end(g);
        }
    }

    static void open(OpenVerdictPayload view) {
        Minecraft.getInstance().gui.setScreen(new VerdictScreen(view));
    }
}
