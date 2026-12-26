package io.github.sirschrolli.kingdomsatwar.loot;

import com.mojang.serialization.MapCodec;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Die eigenen Bedingungen der Beutetabellen (seit 3.2.7). */
public final class ModLootConditions {
    public static final DeferredRegister<MapCodec<? extends LootItemCondition>> CONDITIONS =
            DeferredRegister.create(Registries.LOOT_CONDITION_TYPE, KingdomsAtWar.MODID);

    /** Auf welcher Ebene und in welcher Art Dungeon eine Truhe steht (siehe {@link DungeonDepthCondition}). */
    public static final DeferredHolder<MapCodec<? extends LootItemCondition>, MapCodec<DungeonDepthCondition>> DUNGEON_DEPTH =
            CONDITIONS.register("dungeon_depth", () -> DungeonDepthCondition.MAP_CODEC);

    private ModLootConditions() {}
}
