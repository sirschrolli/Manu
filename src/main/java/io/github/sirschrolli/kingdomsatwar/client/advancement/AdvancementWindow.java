package io.github.sirschrolli.kingdomsatwar.client.advancement;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.advancement.Catalogue;
import io.github.sirschrolli.kingdomsatwar.mixin.client.AdvancementWidgetAccess;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementNode;
import net.minecraft.advancements.AdvancementProgress;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.advancements.AdvancementWidget;
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

/**
 * Was das Fenster der Fortschritte für die großen Reiter mehr kann (seit 1.0 Beta 19; eingehängt mit Mixins): Die Reiter stehen immer in
 * derselben Reihenfolge, über jeder Gruppe steht ihr Name mit dem Stand („Wald und Flur 5/12“), und was außerhalb des Fensters liegt,
 * wird gar nicht erst gezeichnet – bei fast fünfhundert Symbolen in einem Reiter macht das den Unterschied.
 */
public final class AdvancementWindow {
    /** Die gewohnten Reiter zuerst; dahinter die großen in der Reihenfolge des Verzeichnisses, dann, was andere Mods mitbringen. */
    private static final List<String> FIRST = List.of("kingdoms/root", "hero/root", "adventure/root", "worlds/root", "bosses/root", "dragons/root");
    /** Farben der Gruppennamen: offen und vollständig; dahinter ein dunkler Streifen, damit man sie auf jedem Grund lesen kann. */
    private static final int OPEN = 0xFFF1E6CC;
    private static final int DONE = 0xFFFFCF4A;
    private static final int SHADE = 0x90000000;
    /** Der Name steht neben der Linie, die von der Wurzel zu den Köpfen führt, und so weit über dem Kopf. */
    private static final int CAPTION_X = 7;
    private static final int CAPTION_UP = 11;
    private static final int ICON = 28;

    private AdvancementWindow() {}

    public static List<AdvancementNode> order(Iterable<AdvancementNode> roots) {
        List<AdvancementNode> ordered = new ArrayList<>();
        roots.forEach(ordered::add);
        List<Identifier> places = new ArrayList<>();
        FIRST.forEach(id -> places.add(KingdomsAtWar.id(id)));
        Catalogue.tabs().forEach(tab -> places.add(tab.root().identifier()));
        ordered.sort(Comparator.comparingInt(node -> {
            int place = places.indexOf(node.holder().id());
            return place < 0 ? places.size() : place;
        }));
        return ordered;
    }

    /** Ist das einer der großen Reiter? */
    public static boolean isOurs(AdvancementWidget root) {
        return Catalogue.contains(root.getAdvancement().id());
    }

    /** Liegt ein Symbol an dieser Stelle (Ecke links oben, im Fenster gemessen) wenigstens ein Stück weit im Fenster? */
    public static boolean inView(int x, int y) {
        return x > -ICON && x < AdvancementsScreen.WINDOW_INSIDE_WIDTH && y > -ICON && y < AdvancementsScreen.WINDOW_INSIDE_HEIGHT;
    }

    /** Wie weit der Spieler bei jedem Fortschritt ist. */
    public static Map<AdvancementHolder, AdvancementProgress> progress() {
        ClientPacketListener connection = Minecraft.getInstance().getConnection();
        return connection == null ? Map.of() : connection.getAdvancements().progress();
    }

    /** Die Köpfe der Gruppen unter den Symbolen eines Reiters. */
    public static List<AdvancementWidget> heads(Collection<AdvancementWidget> widgets) {
        List<AdvancementWidget> heads = new ArrayList<>();
        for (AdvancementWidget widget : widgets) {
            Identifier id = widget.getAdvancement().id();
            Catalogue.Group group = Catalogue.contains(id) ? Catalogue.index().group(id.getPath()) : null;
            if (group != null && group.head().identifier().equals(id)) {
                heads.add(widget);
            }
        }
        return heads;
    }

    /** Schreibt über jede sichtbare Gruppe ihren Namen und wie viel davon erreicht ist. */
    public static void captions(GuiGraphicsExtractor graphics, List<AdvancementWidget> heads, int scrollX, int scrollY) {
        Font font = Minecraft.getInstance().font;
        for (AdvancementWidget head : heads) {
            int y = scrollY + head.getY() - CAPTION_UP;
            if (y <= -font.lineHeight || y >= AdvancementsScreen.WINDOW_INSIDE_HEIGHT) {
                continue;
            }
            int total = head.getAdvancement().value().requirements().size();
            int done = achieved(((AdvancementWidgetAccess) head).kingdomsatwar$progress());
            Component text = counted(head.getDisplay().title(), done, total);
            int x = scrollX + head.getX() + CAPTION_X;
            graphics.fill(x - 2, y - 1, x + font.width(text) + 2, y + font.lineHeight, SHADE);
            graphics.text(font, text, x, y, done >= total ? DONE : OPEN);
        }
    }

    /** Der Name eines Reiters mit seinem Stand – so steht er oben im Fenster und am Mauszeiger ({@code waiting}: noch nicht aufgestellt). */
    public static Component title(Component name, Collection<AdvancementWidget> widgets, Collection<AdvancementNode> waiting) {
        int done = 0;
        for (AdvancementWidget widget : widgets) {
            done += isDone(((AdvancementWidgetAccess) widget).kingdomsatwar$progress()) ? 1 : 0;
        }
        if (!waiting.isEmpty()) {
            Map<AdvancementHolder, AdvancementProgress> progress = progress();
            for (AdvancementNode node : waiting) {
                done += isDone(progress.get(node.holder())) ? 1 : 0;
            }
        }
        return counted(name, done, widgets.size() + waiting.size());
    }

    private static Component counted(Component name, int done, int total) {
        return Component.translatable("gui.kingdomsatwar.advancements.caption", name, done, total);
    }

    private static boolean isDone(@Nullable AdvancementProgress progress) {
        return progress != null && progress.isDone();
    }

    private static int achieved(@Nullable AdvancementProgress progress) {
        int count = 0;
        if (progress != null) {
            for (String ignored : progress.getCompletedCriteria()) {
                count++;
            }
        }
        return count;
    }
}
