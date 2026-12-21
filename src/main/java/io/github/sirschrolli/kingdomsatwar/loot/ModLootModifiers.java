package io.github.sirschrolli.kingdomsatwar.loot;

import com.mojang.serialization.MapCodec;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** Die eigenen Arten globaler Loot-Modifier. */
public final class ModLootModifiers {
    public static final DeferredRegister<MapCodec<? extends IGlobalLootModifier>> SERIALIZERS =
            DeferredRegister.create(NeoForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, KingdomsAtWar.MODID);

    /** Karge Truhen (siehe {@link LeanLootModifier}). */
    public static final DeferredHolder<MapCodec<? extends IGlobalLootModifier>, MapCodec<LeanLootModifier>> LEAN =
            SERIALIZERS.register("lean_chests", () -> LeanLootModifier.CODEC);

    /** Seltenere Monsterbeute (siehe {@link LeanDropsLootModifier}, seit 1.3). */
    public static final DeferredHolder<MapCodec<? extends IGlobalLootModifier>, MapCodec<LeanDropsLootModifier>> LEAN_DROPS =
            SERIALIZERS.register("lean_drops", () -> LeanDropsLootModifier.CODEC);

    /** Die Funde der Welten (siehe {@link RealmJewelLootModifier}, seit 1.0 Beta 11). */
    public static final DeferredHolder<MapCodec<? extends IGlobalLootModifier>, MapCodec<RealmJewelLootModifier>> REALM_JEWELS =
            SERIALIZERS.register("realm_jewels", () -> RealmJewelLootModifier.CODEC);

    /** Rezeptkarten in Truhen (siehe {@link RecipeCardLootModifier}, seit 1.0 Beta 11). */
    public static final DeferredHolder<MapCodec<? extends IGlobalLootModifier>, MapCodec<RecipeCardLootModifier>> RECIPE_CARDS =
            SERIALIZERS.register("recipe_cards", () -> RecipeCardLootModifier.CODEC);

    private ModLootModifiers() {}
}
