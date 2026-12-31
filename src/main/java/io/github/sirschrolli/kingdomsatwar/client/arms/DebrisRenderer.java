package io.github.sirschrolli.kingdomsatwar.client.arms;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.sirschrolli.kingdomsatwar.arms.ArmorDebris;
import io.github.sirschrolli.kingdomsatwar.client.armor.ArmorPartsLayer;
import io.github.sirschrolli.kingdomsatwar.client.model.ModModelLayers;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/** Zeichnet abgeplatzte Rüstungsteile (seit 2.0): ein Stück aus dem Kleiderschrank der Truppen ({@link Piece}) oder einen Gegenstand. */
public class DebrisRenderer extends EntityRenderer<ArmorDebris, DebrisRenderer.State> {
    /** Ein Knochen des Modells {@code TROOP_GEAR} in der Textur seines Reichs. */
    public record Piece(String bone, Identifier texture) {}

    /** Ein 3D-Teil einer getragenen Rüstung ({@link ArmorPartsLayer}). */
    public record Shell(String bone) {}

    /** Ein Teil, seine Mitte und seine halbe Höhe (Modelleinheiten). */
    private record Part(ModelPart part, Vector3f middle, float half) {}

    public static final class State extends EntityRenderState {
        @Nullable Part part;
        @Nullable Identifier texture;
        final ItemStackRenderState item = new ItemStackRenderState();
        float yaw;
        float spin;
        float size = 1.0f;
        float sinks;
        boolean lies;
        int number;
    }

    private final Function<String, @Nullable ModelPart> find;
    private final Function<String, @Nullable ModelPart> shells;
    private final Map<String, Part> parts = new HashMap<>();
    private final ItemModelResolver items;

    public DebrisRenderer(EntityRendererProvider.Context context) {
        super(context);
        // (ein eigener Abguss: Die Teile der Truppen gehören ihrem Zeichner)
        this.find = context.bakeLayer(ModModelLayers.TROOP_GEAR).createPartLookup();
        this.shells = context.bakeLayer(ArmorPartsLayer.LAYER).createPartLookup();
        this.items = context.getItemModelResolver();
        this.shadowRadius = 0.18f;
    }

    private @Nullable Part part(String bone, Function<String, @Nullable ModelPart> find) {
        Part known = this.parts.get(bone);
        if (known == null) {
            ModelPart part = find.apply(bone);
            if (part == null || part.getAllParts().stream().allMatch(ModelPart::isEmpty)) {
                return null;
            }
            part.x = part.y = part.z = part.xRot = part.yRot = part.zRot = 0.0f;
            float[] box = {99.0f, 99.0f, 99.0f, -99.0f, -99.0f, -99.0f};
            part.visit(new PoseStack(), (pose, path, index, cube) -> {
                for (int i = 0; i < 8; i++) {
                    Vector3f corner = pose.pose().transformPosition(new Vector3f((i & 1) == 0 ? cube.minX : cube.maxX, (i & 2) == 0 ? cube.minY : cube.maxY,
                            (i & 4) == 0 ? cube.minZ : cube.maxZ).div(16.0f)).mul(16.0f);
                    box[0] = Math.min(box[0], corner.x);
                    box[1] = Math.min(box[1], corner.y);
                    box[2] = Math.min(box[2], corner.z);
                    box[3] = Math.max(box[3], corner.x);
                    box[4] = Math.max(box[4], corner.y);
                    box[5] = Math.max(box[5], corner.z);
                }
            });
            known = new Part(part, new Vector3f(box[0] + box[3], box[1] + box[4], box[2] + box[5]).mul(0.5f), Math.min(box[4] - box[1], box[5] - box[2]) * 0.5f);
            this.parts.put(bone, known);
        }
        return known;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(ArmorDebris entity, State state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.part = entity.look instanceof Piece piece ? this.part(piece.bone, this.find) : entity.look instanceof Shell shell ? this.part(shell.bone, this.shells) : null;
        state.texture = entity.look instanceof Piece piece ? piece.texture : ArmorPartsLayer.texture();
        if (entity.look instanceof ItemStack stack) {
            this.items.updateForTopItem(state.item, stack, ItemDisplayContext.FIXED, entity.level(), null, entity.getId());
        } else {
            state.item.clear();
        }
        state.yaw = entity.getYRot();
        state.spin = entity.spin(partialTicks);
        state.size = entity.size;
        state.lies = entity.lies();
        state.number = entity.getId();
        state.sinks = Mth.clamp((entity.tickCount + partialTicks - ArmorDebris.LIFE + ArmorDebris.SINKS) / ArmorDebris.SINKS, 0.0f, 1.0f);
    }

    @Override
    public void submit(State state, PoseStack stack, SubmitNodeCollector collector, CameraRenderState camera) {
        stack.pushPose();
        Part part = state.part;
        float thick = (part != null ? part.half : 1.0f) / 16.0f * state.size;
        stack.translate(0.0f, thick - state.sinks * thick * 2.6f, 0.0f);
        stack.rotate(Axis.YP.rotationDegrees(state.yaw));
        if (part != null && state.texture != null) {
            stack.rotate(Axis.XP.rotationDegrees(state.lies ? (state.number & 1) == 0 ? 78.0f : 180.0f : state.spin));
            stack.rotate(Axis.ZP.rotationDegrees(state.lies ? 14.0f : state.spin * 0.37f));
            stack.scale(-state.size, -state.size, state.size);
            stack.translate(-part.middle.x / 16.0f, -part.middle.y / 16.0f, -part.middle.z / 16.0f);
            collector.submitModelPart(part.part, stack, RenderTypes.entityCutout(state.texture), state.lightCoords, OverlayTexture.NO_OVERLAY, null);
        } else if (!state.item.isEmpty()) {
            stack.rotate(Axis.XP.rotationDegrees(state.lies ? 90.0f : state.spin));
            stack.rotate(Axis.ZP.rotationDegrees(state.lies ? 0.0f : state.spin * 0.37f));
            stack.scale(0.62f * state.size, 0.62f * state.size, 0.62f * state.size);
            state.item.submit(stack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
        }
        stack.popPose();
        super.submit(state, stack, collector, camera);
    }
}
