package io.github.sirschrolli.kingdomsatwar.registry;

import io.github.sirschrolli.kingdomsatwar.sky.StarChartItem;
import io.github.sirschrolli.kingdomsatwar.sky.Stargazing;
import java.util.function.Supplier;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.Rarity;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * Die Sternkunde (seit 3.6.4): was ein Spieler am Himmel gefunden hat (eine Anlage am Spieler, die nur er selbst sieht) und die
 * {@link StarChartItem Sternkarte}, auf der es steht.
 */
public final class Starlore {
    private Starlore() {}

    /** Lädt die Klasse, damit sich alles anmeldet, bevor die Register gefüllt werden. */
    public static void init() {}

    /** Die gefundenen Sternbilder und der Segen dieser Nacht. */
    public static final Supplier<AttachmentType<Stargazing.Stargazer>> STARGAZER = ModAttachments.ATTACHMENTS.register("stargazer",
            () -> AttachmentType.builder(() -> Stargazing.Stargazer.NONE)
                    .serialize(Stargazing.Stargazer.CODEC.fieldOf("stargazer"))
                    .sync((holder, to) -> holder == to, Stargazing.Stargazer.STREAM_CODEC)
                    .copyOnDeath()
                    .build());

    /** Die Sternkarte: ein dunkelblaues Blatt mit allen Sternbildern (seit 3.7.3 achtzehn) – die gefundenen leuchten in ihrer Farbe. */
    public static final DeferredItem<StarChartItem> STAR_CHART = ModItems.ITEMS.registerItem("star_chart", StarChartItem::new,
            p -> p.stacksTo(1).rarity(Rarity.UNCOMMON).component(DataComponents.LORE, ModItems.lore("star_chart", 2)));

    static {
        ModItems.EQUIPMENT_TAB.add(STAR_CHART);
    }
}
