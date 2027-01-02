package io.github.sirschrolli.kingdomsatwar.curse;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.functions.LootItemConditionalFunction;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;

/**
 * Die Beutefunktion „kingdomsatwar:curse“ (seit 3.6.3): legt auf eine Waffe oder ein Rüstungsteil einen zufälligen, passenden
 * {@link Curse Fluch}. Was keinen Fluch tragen kann, bleibt, wie es ist.
 */
public final class CurseFunction extends LootItemConditionalFunction {
    public static final MapCodec<CurseFunction> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> commonFields(i).apply(i, CurseFunction::new));

    private CurseFunction(Optional<Holder<LootItemCondition>> condition) {
        super(condition);
    }

    @Override
    public MapCodec<CurseFunction> codec() {
        return MAP_CODEC;
    }

    @Override
    protected ItemStack run(ItemStack stack, LootContext context) {
        List<Curse> choices = Curses.choices(stack);
        if (choices.isEmpty()) {
            return stack;
        }
        Curse curse = choices.get(context.getRandom().nextInt(choices.size()));
        return Curses.curse(stack, curse, context.getLevel().registryAccess());
    }

    /** Für die Beutetabellen: verflucht das Stück. */
    public static LootItemConditionalFunction.Builder<?> curse() {
        return simpleBuilder(CurseFunction::new);
    }
}
