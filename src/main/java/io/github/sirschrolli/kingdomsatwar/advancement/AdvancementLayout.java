package io.github.sirschrolli.kingdomsatwar.advancement;

import io.github.sirschrolli.kingdomsatwar.advancement.Catalogue.Entry;
import io.github.sirschrolli.kingdomsatwar.advancement.Catalogue.Group;
import io.github.sirschrolli.kingdomsatwar.advancement.Catalogue.Tab;
import java.util.List;
import net.minecraft.advancements.AdvancementNode;
import net.minecraft.advancements.AdvancementTree;

/**
 * Wo die Fortschritte des {@link Catalogue} im Fenster stehen: links die Wurzel, daneben untereinander die Köpfe der Gruppen, rechts davon
 * ihre Einträge in Reihen zu sechst – so breit wie das Fenster, man blättert nur nach unten. Über jeder Gruppe bleibt Platz für ihren
 * Namen. Minecraft selbst würde Hunderte Einträge in eine einzige Spalte stellen.
 */
public final class AdvancementLayout {
    /** Einträge je Reihe. */
    public static final int COLUMNS = 6;
    /** Platz über jeder Gruppe (in Reihen) für die Zeile mit ihrem Namen. */
    public static final float CAPTION = 0.5f;

    private AdvancementLayout() {}

    /** Stellt die Reiter des Verzeichnisses auf (die anderen bleiben, wie Minecraft sie ordnet). */
    public static void arrange(AdvancementTree tree) {
        for (Tab tab : Catalogue.tabs()) {
            if (tree.get(tab.root().identifier()) != null) {
                arrange(tree, tab);
            }
        }
    }

    private static void arrange(AdvancementTree tree, Tab tab) {
        float y = CAPTION;
        put(tree, tab.root(), 0.0f, y);
        for (Group group : tab.groups()) {
            put(tree, group.head(), 1.0f, y);
            List<Entry> entries = group.entries();
            for (int i = 0; i < entries.size(); i++) {
                put(tree, entries.get(i), 2.0f + i % COLUMNS, y + i / COLUMNS);
            }
            y += Math.max(1, (entries.size() + COLUMNS - 1) / COLUMNS) + CAPTION;
        }
        put(tree, tab.complete(), 1.0f, y);
    }

    private static void put(AdvancementTree tree, Entry entry, float x, float y) {
        AdvancementNode node = tree.get(entry.identifier());
        if (node != null) {
            node.setLocation(x, y);
        }
    }
}
