package io.github.sirschrolli.kingdomsatwar.client.dragon;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.sirschrolli.kingdomsatwar.client.beast.BeastModel;
import io.github.sirschrolli.kingdomsatwar.client.beast.BeastModels;
import io.github.sirschrolli.kingdomsatwar.client.beast.BeastPose;
import io.github.sirschrolli.kingdomsatwar.client.renderer.DragonRenderState;
import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * Was ein Drache trägt (seit 2.0): Panzer aus Stahl oder Drakonium und das Sattelzeug. Jedes Stück ist für seine Art und sein Alter geschmiedet
 * (tools/wesen/drachenzeug.py) und hängt an denselben Knochen wie sein Leib, geht also mit jeder Bewegung mit.
 */
public final class DragonGear extends RenderLayer<DragonRenderState, BeastModel<DragonRenderState>> {
    private static final BeastModels<DragonRenderState> ARMOR = new BeastModels<>(state -> state.armorPose);
    private static final BeastModels<DragonRenderState> SADDLE = new BeastModels<>(state -> state.saddlePose);
    private static final BeastModels<DragonRenderState> MARKS = new BeastModels<>(state -> state.marksPose);

    public DragonGear(RenderLayerParent<DragonRenderState, BeastModel<DragonRenderState>> renderer) {
        super(renderer);
    }

    /** Welcher Panzer das ist (Ende des Namens seiner Form), {@code null}: keiner. */
    public static @Nullable String armor(ItemStack stack) {
        return stack.is(ModItems.STEEL_DRAGON_ARMOR.get()) ? "stahl" : stack.is(ModItems.DRACONIUM_DRAGON_ARMOR.get()) ? "drakonium" : null;
    }

    @Override
    public void submit(PoseStack poses, SubmitNodeCollector collector, int light, DragonRenderState state, float yRot, float xRot) {
        if (state.isInvisible) {
            return;
        }
        int overlay = LivingEntityRenderer.getOverlayCoords(state, 0.0f);
        draw(ARMOR, state.armorPose, state, poses, collector, light, overlay);
        draw(SADDLE, state.saddlePose, state, poses, collector, light, overlay);
        draw(MARKS, state.marksPose, state, poses, collector, light, overlay);
    }

    private static void draw(BeastModels<DragonRenderState> models, @Nullable BeastPose pose, DragonRenderState state, PoseStack poses, SubmitNodeCollector collector,
            int light, int overlay) {
        if (pose == null) {
            return;
        }
        pose.detail = Math.min(state.pose.detail, pose.shape.details.length - 1);
        pose.cull = state.pose.cull;
        models.submit(state, poses, collector, light, overlay, -1);
    }
}
