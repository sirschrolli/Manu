package io.github.sirschrolli.kingdomsatwar.event;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.brewing.BrewKettleBlock;
import io.github.sirschrolli.kingdomsatwar.brewing.BrewKind;
import io.github.sirschrolli.kingdomsatwar.camp.FieldKitchenBlock;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownFood;
import io.github.sirschrolli.kingdomsatwar.registry.Camps;
import io.github.sirschrolli.kingdomsatwar.trapping.AnimalTrapBlock;
import io.github.sirschrolli.kingdomsatwar.trapping.Prey;
import net.minecraft.util.TriState;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Wer schleicht und etwas in der Hand hält, baut an einen Block an, statt ihn zu benutzen – so überspringt Minecraft auch drei unserer Blöcke, die für
 * genau diesen Griff etwas versprechen: Braukessel und Feldküche nehmen dann den ganzen Stapel, die Falle lässt ihren Fang frei. Bis 1.1.2 geschah
 * dabei nichts. Mit allem, was der Block nicht haben will, baut man weiter an ihn an.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class SneakUse {
    private SneakUse() {}

    @SubscribeEvent
    static void onUseBlock(PlayerInteractEvent.RightClickBlock event) {
        if (event.getEntity().isSecondaryUseActive() && wants(event.getLevel().getBlockState(event.getPos()), event.getItemStack())) {
            event.setUseBlock(TriState.TRUE);
        }
    }

    /** Fängt dieser Block etwas mit dem an, was einer schleichend in der Hand hält? */
    public static boolean wants(BlockState state, ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        if (state.getBlock() instanceof BrewKettleBlock) {
            return BrewKind.isIngredient(stack.getItem());
        }
        if (state.getBlock() instanceof FieldKitchenBlock) {
            return TownFood.nutrition(stack) > 0 && !stack.is(Camps.FIELD_STEW.get());
        }
        return state.getBlock() instanceof AnimalTrapBlock && state.getValue(AnimalTrapBlock.PREY) != Prey.NONE;
    }
}
