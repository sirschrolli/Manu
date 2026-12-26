package io.github.sirschrolli.kingdomsatwar.loot;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.sirschrolli.kingdomsatwar.kitchen.Dish;
import io.github.sirschrolli.kingdomsatwar.kitchen.Dishes;
import io.github.sirschrolli.kingdomsatwar.kitchen.KitchenRecipes;
import io.github.sirschrolli.kingdomsatwar.kitchen.RecipeCardItem;
import io.github.sirschrolli.kingdomsatwar.worldgen.site.SiteKind;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootModifier;
import org.jspecify.annotations.Nullable;

/**
 * Rezeptkarten in Truhen (seit 1.0 Beta 11): Wer in einer Welt eine Truhe öffnet (jede Beute-Tabelle {@code …:chests/…}, nur nicht die
 * der Dungeons), findet darin mit der Wahrscheinlichkeit {@code chance} eine Rezeptkarte eines Gerichts dieser Welt – am liebsten eines,
 * das man auf dieser Welt noch nicht kochen kann. In der Leere (sie hat keine eigene Küche) ist es ein Gericht irgendeiner Welt. Ganz
 * selten ({@code legend}) liegt irgendwo eine Legende.
 */
public class RecipeCardLootModifier extends LootModifier {
    public static final MapCodec<RecipeCardLootModifier> CODEC = RecordCodecBuilder.mapCodec(i -> codecStart(i)
            .and(Codec.floatRange(0.0f, 1.0f).fieldOf("chance").forGetter(m -> m.chance))
            .and(Codec.floatRange(0.0f, 1.0f).fieldOf("legend").forGetter(m -> m.legend))
            .apply(i, RecipeCardLootModifier::new));

    private final float chance;
    private final float legend;

    public RecipeCardLootModifier(Optional<Holder<LootItemCondition>> condition, int priority, float chance, float legend) {
        super(condition, priority);
        this.chance = chance;
        this.legend = legend;
    }

    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext context) {
        Identifier id = context.getQueriedLootTableId();
        if (id == null || !id.getPath().startsWith("chests/") || id.getPath().startsWith("chests/site/dungeon_")) {
            return loot;
        }
        SiteKind.World realm = RealmJewelLootModifier.worldOf(context.getLevel().dimension());
        if (realm == null) {
            return loot;
        }
        RandomSource random = context.getRandom();
        if (random.nextFloat() < this.legend) {
            for (Dish dish : Dishes.all()) {
                if (dish.world() == Dish.World.LEGEND) {
                    loot.add(RecipeCardItem.of(dish));
                    return loot;
                }
            }
        }
        if (random.nextFloat() >= this.chance) {
            return loot;
        }
        Dish.World world = kitchenOf(realm);
        if (world == null) {
            List<Dish.World> realms = Dish.World.realms();
            world = realms.get(random.nextInt(realms.size()));
        }
        Dish dish = KitchenRecipes.pick(context.getLevel().getServer(), world, random);
        if (dish != null) {
            loot.add(RecipeCardItem.of(dish));
        }
        return loot;
    }

    /** Die Küche einer Welt (die Leere hat keine). */
    public static Dish.@Nullable World kitchenOf(SiteKind.World realm) {
        return switch (realm) {
            case OVERWORLD -> Dish.World.OVERWORLD;
            case NETHER -> Dish.World.NETHER;
            case END -> Dish.World.END;
            case SHADOW -> Dish.World.SHADOW;
            case FAE -> Dish.World.FAE;
            case URMEER -> Dish.World.SEA;
            case ABYSS -> Dish.World.ABYSS;
            case VOID -> null;
        };
    }

    @Override
    public MapCodec<? extends IGlobalLootModifier> codec() {
        return ModLootModifiers.RECIPE_CARDS.get();
    }
}
