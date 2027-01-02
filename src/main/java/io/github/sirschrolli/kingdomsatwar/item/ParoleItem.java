package io.github.sirschrolli.kingdomsatwar.item;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.sirschrolli.kingdomsatwar.registry.Envoys;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.WarriorRole;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

/**
 * Ein Ehrenwort (seit 3.0.2): Ein Ritter oder Hauptmann eines Reichs hat sich ergeben und sein Wort gegeben, sich zu stellen. Beim
 * Gesandten seines Reichs tauscht man es gegen einen eigenen Gefangenen oder fordert Lösegeld.
 */
public class ParoleItem extends Item {
    /** Wer sein Wort gegeben hat: das Reich, sein Rang und sein Name. */
    public record Parole(String realm, String role, String name) {
        public static final Codec<Parole> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.STRING.fieldOf("realm").forGetter(Parole::realm),
                Codec.STRING.fieldOf("role").forGetter(Parole::role),
                Codec.STRING.optionalFieldOf("name", "").forGetter(Parole::name)
        ).apply(instance, Parole::new));
        public static final StreamCodec<RegistryFriendlyByteBuf, Parole> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, Parole::realm,
                ByteBufCodecs.STRING_UTF8, Parole::role,
                ByteBufCodecs.STRING_UTF8, Parole::name,
                Parole::new);
    }

    public ParoleItem(Properties properties) {
        super(properties);
    }

    /** Ein Ehrenwort eines Kriegers (Ritter oder Hauptmann) des Reichs. */
    public static ItemStack of(Realm realm, WarriorRole role, String name) {
        ItemStack stack = new ItemStack(Envoys.PAROLE.get());
        stack.set(Envoys.PAROLE_INFO.get(), new Parole(realm.id(), role.id(), name));
        return stack;
    }

    /** Die Kennung des Reichs (leer, wenn es kein Ehrenwort ist). */
    public static String realm(ItemStack stack) {
        Parole parole = stack.get(Envoys.PAROLE_INFO.get());
        return parole == null ? "" : parole.realm();
    }

    public static WarriorRole role(ItemStack stack) {
        Parole parole = stack.get(Envoys.PAROLE_INFO.get());
        return parole == null ? WarriorRole.KNIGHT : WarriorRole.byId(parole.role());
    }

    @Override
    public Component getName(ItemStack stack) {
        Parole parole = stack.get(Envoys.PAROLE_INFO.get());
        if (parole == null || parole.name().isEmpty()) {
            return super.getName(stack);
        }
        return Component.translatable("item.kingdomsatwar.parole.named", Component.translatable("diplomacy.kingdomsatwar.rank." + parole.role()),
                parole.name());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
        Parole parole = stack.get(Envoys.PAROLE_INFO.get());
        if (parole != null) {
            tooltip.accept(Realm.byId(parole.realm()).displayName());
        }
        tooltip.accept(Component.translatable("item.kingdomsatwar.parole.lore").withStyle(ChatFormatting.GRAY));
    }
}
