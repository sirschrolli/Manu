package io.github.sirschrolli.kingdomsatwar.client.advancement;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.advancement.Catalogue;
import io.github.sirschrolli.kingdomsatwar.mixin.client.AdvancementToastAccess;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.toasts.AdvancementToast;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.client.gui.components.toasts.ToastManager;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ToastAddEvent;

/**
 * Der kleine Hinweis für die vielen Einträge zum Sammeln (seit 1.0 Beta 19): Kommen mehrere auf einmal, teilen sie sich ein Kärtchen, das
 * einen nach dem anderen zeigt – statt den halben Bildschirm mit Meldungen zu füllen. Sind es viele, nennt es zum Schluss nur noch ihre
 * Zahl. Ganze Gruppen, Stufen und Kunststücke behalten die große Meldung von Minecraft.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public final class CollectionToast implements Toast {
    private static final Identifier BACKGROUND = Identifier.withDefaultNamespace("toast/advancement");
    /** So viele Einträge zeigt das Kärtchen einzeln, der Rest ist nur noch eine Zahl. */
    private static final int SINGLE = 4;
    /** So lange (Millisekunden) steht jeder Eintrag, wenn noch einer folgt – und so lange der letzte. */
    private static final double EACH = 1_800.0;
    private static final double LAST = 3_600.0;
    /** Platz für den Text rechts vom Symbol. */
    private static final int TEXT_X = 30;
    private static final int TEXT_WIDTH = 124;
    private static final int GOLD = 0xFFFFD84A;
    private static final int GREY = 0xFFA8A8A8;
    private static final int WHITE = 0xFFFFFFFF;

    /** Ein Eintrag auf dem Kärtchen: Symbol, Name des Reiters, Name des Fortschritts. */
    private record Line(ItemStack icon, Component tab, Component title) {}

    private final List<Line> lines = new ArrayList<>();
    private int page;
    private long since;
    private Toast.Visibility wanted = Toast.Visibility.SHOW;

    private CollectionToast() {}

    /** Die Meldungen der Einträge zum Sammeln kommen hierher; alle anderen bleiben, wie sie sind. */
    @SubscribeEvent
    static void onToast(ToastAddEvent event) {
        if (!(event.getToast() instanceof AdvancementToast toast)) {
            return;
        }
        AdvancementHolder holder = ((AdvancementToastAccess) toast).kingdomsatwar$advancement();
        if (Catalogue.contains(holder.id()) && holder.value().display().isPresent()
                && holder.value().display().get().type() == AdvancementType.TASK) {
            event.setCanceled(true);
            add(Minecraft.getInstance().gui.toastManager(), holder);
        }
    }

    private static void add(ToastManager toasts, AdvancementHolder holder) {
        var display = holder.value().display().orElseThrow();
        Catalogue.Tab tab = Catalogue.index().tab(holder.id().getPath());
        Component name = tab == null ? CommonComponents.EMPTY : tab.root().title().component(tab.root().key() + ".title");
        CollectionToast toast = toasts.getToast(CollectionToast.class, NO_TOKEN);
        if (toast == null) {
            toast = new CollectionToast();
            toasts.addToast(toast);
        }
        toast.lines.add(new Line(display.icon().create(), name, display.title()));
    }

    /** Die letzte Seite: der letzte einzelne Eintrag oder die Zahl der übrigen. */
    private int last() {
        return Math.min(this.lines.size() - 1, SINGLE);
    }

    @Override
    public Toast.Visibility getWantedVisibility() {
        return this.wanted;
    }

    @Override
    public void update(ToastManager manager, long visibleFor) {
        double pace = manager.getNotificationDisplayTimeMultiplier();
        boolean more = this.page < this.last();
        if (visibleFor < this.since) {
            this.since = visibleFor;   // es war schon am Verschwinden und kommt noch einmal
        }
        if (visibleFor - this.since < (more ? EACH : LAST) * pace) {
            this.wanted = Toast.Visibility.SHOW;
        } else if (more) {
            this.page++;
            this.since = visibleFor;
            this.wanted = Toast.Visibility.SHOW;
        } else {
            this.wanted = Toast.Visibility.HIDE;
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, Font font, long visibleFor) {
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, BACKGROUND, 0, 0, this.width(), this.height());
        if (this.page >= SINGLE && this.lines.size() > SINGLE + 1) {   // bleibt nur einer übrig, zeigt es auch ihn
            graphics.fakeItem(new ItemStack(Items.KNOWLEDGE_BOOK), 8, 8);
            line(graphics, font, Component.translatable("toast.kingdomsatwar.advancements.more", this.lines.size() - SINGLE), 7, TEXT_WIDTH, GOLD);
            line(graphics, font, Component.translatable("toast.kingdomsatwar.advancements.more.hint", Component.keybind("key.advancements")), 18, TEXT_WIDTH,
                    WHITE);
            return;
        }
        Line shown = this.lines.get(this.page);
        int count = 0;
        if (this.lines.size() > 1) {
            // rechts oben, der wievielte es ist
            Component place = Component.literal((this.page + 1) + "/" + this.lines.size());
            count = font.width(place) + 4;
            graphics.text(font, place, TEXT_X + TEXT_WIDTH - count + 4, 7, GREY, false);
        }
        line(graphics, font, shown.tab(), 7, TEXT_WIDTH - count, GOLD);
        line(graphics, font, shown.title(), 18, TEXT_WIDTH, WHITE);
        graphics.fakeItem(shown.icon(), 8, 8);
    }

    /** Eine Zeile, notfalls gekürzt. */
    private static void line(GuiGraphicsExtractor graphics, Font font, Component text, int y, int width, int color) {
        if (font.width(text) <= width) {
            graphics.text(font, text, TEXT_X, y, color, false);
            return;
        }
        FormattedText cut = FormattedText.composite(font.substrByWidth(text, width - font.width(CommonComponents.ELLIPSIS)), CommonComponents.ELLIPSIS);
        FormattedCharSequence shown = Language.getInstance().getVisualOrder(cut);
        graphics.text(font, shown, TEXT_X, y, color, false);
    }
}
