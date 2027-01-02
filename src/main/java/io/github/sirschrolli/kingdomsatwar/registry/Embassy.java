package io.github.sirschrolli.kingdomsatwar.registry;

import io.github.sirschrolli.kingdomsatwar.embassy.EmbassyBook;
import io.github.sirschrolli.kingdomsatwar.embassy.GiftChestEntity;
import java.util.function.Supplier;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredHolder;

/** Geschenke, Gesandtschaften und Mündel (seit 2.0). */
public final class Embassy {
    private Embassy() {}

    /** Lädt die Klasse, damit sich alles anmeldet, bevor die Register gefüllt werden. */
    public static void init() {}

    /** Die Prunktruhe (nicht gespeichert: Wer sie hingestellt hat, räumt sie auch weg). */
    public static final DeferredHolder<EntityType<?>, EntityType<GiftChestEntity>> GIFT_CHEST = ModEntities.ENTITIES.registerEntityType(
            "gift_chest", GiftChestEntity::new, MobCategory.MISC, builder -> builder.sized(1.15f, 1.05f).noLootTable().clientTrackingRange(10).updateInterval(1).fireImmune().noSave());

    /** Wer wem wann etwas geschenkt hat, wann wieder Gesandte kommen, und wessen Mündel wo leben (an der Oberwelt). */
    public static final Supplier<AttachmentType<EmbassyBook>> BOOK = ModAttachments.ATTACHMENTS.register("embassies",
            () -> AttachmentType.builder(EmbassyBook::new).serialize(EmbassyBook.CODEC.fieldOf("book")).build());
}
