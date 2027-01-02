package io.github.sirschrolli.kingdomsatwar.kitchen;

import io.github.sirschrolli.kingdomsatwar.registry.Kitchen;
import io.github.sirschrolli.kingdomsatwar.registry.ModDataComponents;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/**
 * Eine Rezeptkarte (seit 1.0 Beta 11): sie lehrt ein Gericht der großen Küche. Rechtsklick liest sie – dann kann jeder auf dieser Welt
 * das Gericht kochen ({@link KitchenRecipes}), und die Karte ist verbraucht. Kennt man es schon, bleibt sie (zum Tauschen oder
 * Weitergeben). Zu kaufen beim Wirt und bei den Händlern der anderen Welten, zu finden in den Truhen der Bauwerke jeder Welt.
 */
public class RecipeCardItem extends Item {
    public RecipeCardItem(Properties properties) {
        super(properties);
    }

    /** Die Karte für {@code dish}. */
    public static ItemStack of(Dish dish) {
        ItemStack stack = new ItemStack(Kitchen.RECIPE_CARD.get());
        stack.set(ModDataComponents.DISH.get(), dish.id());
        stack.set(net.minecraft.core.component.DataComponents.RARITY, rarity(dish));
        return stack;
    }

    /** Das Gericht der Karte (oder {@code null}, wenn keines darauf steht). */
    public static @Nullable Dish dish(ItemStack stack) {
        String id = stack.get(ModDataComponents.DISH.get());
        return id == null ? null : Dishes.byId(id);
    }

    /** Wie selten eine Karte ist: die der Oberwelt gewöhnlich, die der anderen Welten ungewöhnlich, die Legenden episch. */
    public static Rarity rarity(Dish dish) {
        return switch (dish.world()) {
            case OVERWORLD -> Rarity.COMMON;
            case LEGEND -> Rarity.EPIC;
            default -> Rarity.UNCOMMON;
        };
    }

    @Override
    public Component getName(ItemStack stack) {
        Dish dish = dish(stack);
        return dish == null ? super.getName(stack) : Component.translatable("item.kingdomsatwar.recipe_card.named", Component.translatable(dish.translationKey()));
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        Dish dish = dish(stack);
        if (dish == null) {
            return InteractionResult.PASS;
        }
        if (level instanceof ServerLevel server && player instanceof ServerPlayer reader) {
            MinecraftServer minecraft = server.getServer();
            if (KitchenRecipes.learn(minecraft, dish)) {
                stack.consume(1, player);
                Component name = Component.translatable(dish.translationKey());
                // alle erfahren es: Das Rezept kann jetzt jeder kochen
                for (ServerPlayer each : minecraft.getPlayerList().getPlayers()) {
                    each.sendSystemMessage(Component.translatable("message.kingdomsatwar.recipe.learned", reader.getDisplayName(), name)
                            .withStyle(ChatFormatting.GOLD));
                }
                server.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1.0f, 1.0f);
                server.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.4f, 1.6f);
                server.sendParticles(ParticleTypes.ENCHANT, player.getX(), player.getY(1.2), player.getZ(), 24, 0.4, 0.4, 0.4, 0.6);
            } else {
                reader.sendOverlayMessage(Component.translatable("message.kingdomsatwar.recipe.known", Component.translatable(dish.translationKey()))
                        .withStyle(ChatFormatting.GRAY));
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
        Dish dish = dish(stack);
        if (dish == null) {
            return;
        }
        builder.accept(Component.translatable("item.kingdomsatwar.recipe_card.where", Component.translatable(dish.station().translationKey()),
                Component.translatable(dish.world().translationKey())).withStyle(ChatFormatting.GRAY));
        builder.accept(Component.translatable("item.kingdomsatwar.recipe_card.hint").withStyle(ChatFormatting.DARK_GRAY));
    }
}
