package io.github.sirschrolli.kingdomsatwar.kitchen;

import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;

/**
 * Ein Gericht der einfachen Küche (seit 1.1): was es bis dahin aus Werkbank und Ofen gab – Steak, Brot, Kekse, Suppen, der goldene
 * Apfel … –, mit denselben Zutaten und demselben Ergebnis, aber an der Kochstelle, in beliebiger Menge und mit einem kurzen Minispiel.
 * Die Liste entsteht aus den Rezepten selbst ({@link HomeCooking}).
 *
 * @param id         die Kennung des Rezepts, aus dem es entstand
 * @param result     was eine Ladung gibt
 * @param experience so viel Erfahrung gibt eine Ladung (wie zuvor im Ofen)
 */
public record HomeDish(String id, Station station, CookGame game, List<Dish.Need> needs, ItemStack result, float experience) implements Meal {
    /** Höchstens so viele Ladungen auf einmal. */
    public static final int MOST = 64;

    private static final StreamCodec<RegistryFriendlyByteBuf, Dish.Need> NEED = StreamCodec.composite(
            Ingredient.CONTENTS_STREAM_CODEC, Dish.Need::ingredient, ByteBufCodecs.VAR_INT, Dish.Need::count, Dish.Need::of);
    public static final StreamCodec<RegistryFriendlyByteBuf, HomeDish> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, HomeDish::id, ByteBufCodecs.VAR_INT, dish -> dish.station().ordinal(),
            ByteBufCodecs.VAR_INT, dish -> dish.game().ordinal(), NEED.apply(ByteBufCodecs.list(16)), HomeDish::needs,
            ItemStack.STREAM_CODEC, HomeDish::result, ByteBufCodecs.FLOAT, HomeDish::experience,
            (id, station, game, needs, result, experience) -> new HomeDish(id, Station.byIndex(station),
                    CookGame.values()[Math.floorMod(game, CookGame.values().length)], needs, result, experience));

    @Override
    public List<CookGame> games() {
        return List.of(this.game);
    }

    @Override
    public int portions() {
        return this.result.getCount();
    }

    /** Das Minispiel ist hier nur halb so lang ({@code CookingGame.quick}). */
    @Override
    public int minTicks() {
        return Math.round(this.game.minSeconds * 0.4f * 20.0f);
    }

    /** So viele Ladungen gehen höchstens auf einmal: 64 – von Suppen, die sich nicht stapeln lassen, 16. */
    public int most() {
        return this.result.getMaxStackSize() == 1 ? 16 : MOST;
    }

    @Override
    public int most(Station station) {
        return this.most();
    }

    @Override
    public ItemStack icon() {
        return this.result.copyWithCount(1);
    }

    /** Der Name; seltsame Eintöpfe heißen alle gleich, dort steht dabei, welche Blume hineinkommt. */
    @Override
    public Component title() {
        if (this.result.has(DataComponents.SUSPICIOUS_STEW_EFFECTS)) {
            for (Dish.Need need : this.needs) {
                List<Item> items = need.examples();
                if (items.size() == 1 && items.get(0) != Items.BOWL) {
                    return Component.translatable("kitchen.kingdomsatwar.home.with", this.result.getHoverName(), new ItemStack(items.get(0)).getHoverName());
                }
            }
        }
        return this.result.getHoverName();
    }
}
