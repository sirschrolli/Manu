package io.github.sirschrolli.kingdomsatwar.iridia;

import io.github.sirschrolli.kingdomsatwar.registry.Iridia;
import io.github.sirschrolli.kingdomsatwar.registry.ModParticles;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.Vec3;

/** Die kleine Raupe zum Mitnehmen: zuerst ein schillerndes Ei, später sie selbst, ihre Puppe oder ihr Falter. Hingesetzt gehört sie dem, der sie hinsetzt. */
public class LittleIridiaItem extends Item {
    public LittleIridiaItem(Properties properties) {
        super(properties);
    }

    @Override
    public Component getName(ItemStack stack) {
        LittleIridia data = LittleIridia.of(stack);
        return data.stage() == LittleIridia.BUTTERFLY ? Component.translatable("item.kingdomsatwar.little_iridia.butterfly", Component.translatable("color.kingdomsatwar.little_iridia." + data.look()))
                : Component.translatable("item.kingdomsatwar.little_iridia." + data.look());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
        LittleIridia data = LittleIridia.of(stack);
        String key = switch (data.stage()) {
            case LittleIridia.EGG -> "egg";
            case LittleIridia.CATERPILLAR -> "caterpillar";
            case LittleIridia.CHRYSALIS -> "chrysalis";
            default -> "butterfly";
        };
        for (int i = 1; i <= 3; i++) {
            Component line = Component.translatable("lore.kingdomsatwar.little_iridia." + key + "." + i, data.growth(), LittleIridia.GROWN);
            lines.accept(line.copy().withStyle(ChatFormatting.GRAY));
        }
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null) {
            return InteractionResult.PASS;
        }
        if (!(context.getLevel() instanceof ServerLevel level)) {
            return InteractionResult.SUCCESS;
        }
        BlockPos pos = context.getClickedPos();
        BlockPos spot = level.getBlockState(pos).getCollisionShape(level, pos).isEmpty() ? pos : pos.relative(context.getClickedFace());
        LittleIridiaEntity little = Iridia.LITTLE_IRIDIA.get().create(level, EntitySpawnReason.MOB_SUMMONED);
        if (little == null || !level.getBlockState(spot).getCollisionShape(level, spot).isEmpty()) {
            return InteractionResult.FAIL;
        }
        ItemStack stack = context.getItemInHand();
        LittleIridia data = LittleIridia.of(stack);
        Vec3 at = Vec3.atBottomCenterOf(spot);
        little.snapTo(at.x, at.y, at.z, player.getYRot() + 180.0f, 0.0f);
        little.become(data);
        little.tame(player);
        if (stack.has(DataComponents.CUSTOM_NAME)) {
            little.setCustomName(stack.getHoverName());
        }
        if (data.stage() == LittleIridia.CHRYSALIS) {
            little.setOrderedToSit(true);
        }
        level.addFreshEntity(little);
        little.playSound(data.stage() == LittleIridia.EGG ? Iridia.FLITTER_BREAK.get() : Iridia.LITTLE_CHIRP.get(), 0.6f, 1.4f);
        level.sendParticles(ModParticles.FAE_SPARK.get(), at.x, at.y + 0.3, at.z, 16, 0.3, 0.2, 0.3, 0.03);
        if (data.stage() == LittleIridia.EGG) {
            player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.little_iridia.born").withStyle(ChatFormatting.LIGHT_PURPLE));
        }
        stack.consume(1, player);
        return InteractionResult.SUCCESS_SERVER;
    }
}
