package io.github.sirschrolli.kingdomsatwar.registry;

import io.github.sirschrolli.kingdomsatwar.entity.creature.monster.WildSpider;
import io.github.sirschrolli.kingdomsatwar.entity.creature.spider.Broodling;
import io.github.sirschrolli.kingdomsatwar.entity.creature.spider.OrbWeb;
import io.github.sirschrolli.kingdomsatwar.entity.creature.spider.SeveredLeg;
import io.github.sirschrolli.kingdomsatwar.entity.creature.spider.WebPatch;
import io.github.sirschrolli.kingdomsatwar.entity.creature.spider.WebShot;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.component.TypedEntityData;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * Alles um die Spinnen (seit 2.0): Fangbälle, klebrige Flecken, Radnetze, die Jungen der Wolfsspinne, das zuckende Bein des Weberknechts (nichts davon wird
 * gespeichert) und die Spawn-Eier der zehn Arten.
 */
public final class SpiderEntities {
    private SpiderEntities() {}

    /** Lädt die Klasse, damit sich alles anmeldet, bevor die Register gefüllt werden. */
    public static void init() {}

    public static final DeferredHolder<EntityType<?>, EntityType<WebShot>> WEB_SHOT = ModEntities.ENTITIES.registerEntityType(
            "spider_web_shot", WebShot::new, MobCategory.MISC,
            builder -> builder.sized(0.4f, 0.4f).noLootTable().noSave().noSummon().clientTrackingRange(5).updateInterval(1));

    public static final DeferredHolder<EntityType<?>, EntityType<WebPatch>> WEB_PATCH = ModEntities.ENTITIES.registerEntityType(
            "spider_web_patch", WebPatch::new, MobCategory.MISC,
            builder -> builder.sized(1.6f, 0.1f).noLootTable().noSave().noSummon().clientTrackingRange(5).updateInterval(20));

    public static final DeferredHolder<EntityType<?>, EntityType<OrbWeb>> ORB_WEB = ModEntities.ENTITIES.registerEntityType(
            "orb_web", OrbWeb::new, MobCategory.MISC,
            builder -> builder.sized(1.0f, 2.0f).noLootTable().noSave().noSummon().clientTrackingRange(4).updateInterval(20));

    public static final DeferredHolder<EntityType<?>, EntityType<SeveredLeg>> SEVERED_LEG = ModEntities.ENTITIES.registerEntityType(
            "severed_spider_leg", SeveredLeg::new, MobCategory.MISC,
            builder -> builder.sized(0.6f, 0.15f).noLootTable().noSave().noSummon().clientTrackingRange(4).updateInterval(10));

    public static final DeferredHolder<EntityType<?>, EntityType<Broodling>> BROODLING = ModEntities.ENTITIES.registerEntityType(
            "broodling", Broodling::new, MobCategory.MONSTER,
            builder -> builder.sized(0.36f, 0.24f).eyeHeight(0.18f).noLootTable().noSave().notInPeaceful().clientTrackingRange(5));

    private static final Map<WildSpider.Look, DeferredItem<SpawnEggItem>> EGGS = new EnumMap<>(WildSpider.Look.class);

    static {
        // je Art ein eigenes Ei (das alte Spinnen-Ei gibt weiter die, die dort zu Hause ist)
        for (WildSpider.Look look : WildSpider.Look.values()) {
            DeferredItem<SpawnEggItem> egg = ModItems.ITEMS.registerItem("spider_" + look.id() + "_spawn_egg", SpawnEggItem::new, p -> {
                CompoundTag tag = new CompoundTag();
                tag.putString("Look", look.id());
                return p.spawnEgg(ModEntities.SPIDER.get()).component(DataComponents.ENTITY_DATA, TypedEntityData.of(ModEntities.SPIDER.get(), tag));
            });
            ForgeBlocks.TAB.add(egg);
            EGGS.put(look, egg);
        }
    }

    /** Die Eier der zehn Arten. */
    public static Map<WildSpider.Look, DeferredItem<SpawnEggItem>> eggs() {
        return Collections.unmodifiableMap(EGGS);
    }

    public static void registerAttributes(EntityAttributeCreationEvent event) {
        event.put(BROODLING.get(), Broodling.createAttributes().build());
    }
}
