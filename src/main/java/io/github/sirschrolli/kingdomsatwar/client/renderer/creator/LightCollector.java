package io.github.sirschrolli.kingdomsatwar.client.renderer.creator;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.renderer.sky.GlowRenderTypes;
import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.gui.Font;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.OrderedSubmitNodeCollector;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.MovingBlockRenderState;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.gizmos.DrawableGizmoPrimitives;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.UvMapping;
import net.minecraft.client.resources.model.geometry.ItemQuads;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Quaternionf;
import org.jspecify.annotations.Nullable;

/**
 * Lässt den Zeichner eines beliebigen Wesens ein Bild aus Licht malen (die Abbilder alter Bosse, seit 2.0): Jedes Modell, das er abgibt, wird mit seiner eigenen Textur
 * aufhellend gezeichnet, in der Farbe des Schöpfers; Schatten, Namen, Leinen und Flammen entfallen.
 */
final class LightCollector implements SubmitNodeCollector {
    private static final int BRIGHT = 0xF000F0;
    private static final Identifier PLAIN = KingdomsAtWar.id("textures/entity/creator/white.png");
    private static final Map<RenderType, RenderType[]> TYPES = new WeakHashMap<>();
    /** So dunkel ist der Leib unter dem Licht: Auf weißem Marmor sähe man bloßes Licht nicht. */
    private static final int NIGHT = 0x2A3A78;
    private final SubmitNodeCollector real;
    private final int tint;
    /** Wie oft das Licht aufgetragen wird: Dunkle Felle brauchen mehr davon als helle Schuppen. */
    private final int coats;

    LightCollector(SubmitNodeCollector real, int tint, int coats) {
        this.real = real;
        this.tint = tint;
        this.coats = coats;
    }

    /** Dieselbe Textur wie {@code type}, aber einmal als Licht und einmal durchscheinend; ist sie nicht zu lesen, ein blankes Weiß. */
    private static RenderType[] light(RenderType type) {
        return TYPES.computeIfAbsent(type, t -> {
            Identifier texture = PLAIN;
            try {
                Field setup = RenderType.class.getDeclaredField("state");
                setup.setAccessible(true);
                Field textures = setup.getType().getDeclaredField("textures");
                textures.setAccessible(true);
                for (Object binding : ((Map<?, ?>) textures.get(setup.get(t))).values()) {
                    Field location = binding.getClass().getDeclaredField("location");
                    location.setAccessible(true);
                    if (location.get(binding) instanceof Identifier id) {
                        texture = id;
                        break;
                    }
                }
            } catch (ReflectiveOperationException | RuntimeException error) {
                KingdomsAtWar.LOGGER.warn("Abbild: Textur nicht lesbar", error);
            }
            return new RenderType[] {GlowRenderTypes.glow(texture), RenderTypes.entityTranslucent(texture)};
        });
    }

    @Override
    public OrderedSubmitNodeCollector order(int order) {
        return this;
    }

    @Override
    public <S> void submitModel(Model<? super S> model, S state, PoseStack pose, RenderType type, int light, int overlay, int tint, @Nullable UvMapping uv, int outline) {
        RenderType[] types = light(type);
        int shown = (this.tint >>> 24) * 7 / 8;
        this.real.order(1).submitModel(model, state, pose, types[1], BRIGHT, OverlayTexture.NO_OVERLAY, shown << 24 | NIGHT, uv, 0);
        for (int i = 0; i < this.coats; i++) {
            this.real.order(2 + i).submitModel(model, state, pose, types[0], BRIGHT, OverlayTexture.NO_OVERLAY, this.tint, uv, 0);
        }
    }

    @Override
    public void submitItem(PoseStack pose, ItemDisplayContext context, int light, int overlay, int outline, int[] tints, ItemQuads quads,
            ItemStackRenderState.FoilType foil) {
        this.real.order(1).submitItem(pose, context, BRIGHT, OverlayTexture.NO_OVERLAY, 0, tints, quads, foil);
    }

    @Override
    public void submitBlockModel(PoseStack pose, RenderType type, List<BlockStateModelPart> parts, int[] tints, int light, int overlay, int outline) {}

    @Override
    public void submitCustomGeometry(PoseStack pose, RenderType type, CustomGeometryRenderer renderer) {
        // (eigene Flächen: Ihr Aufbau ist nicht bekannt, darum mit ihrer eigenen Art)
        this.real.order(1).submitCustomGeometry(pose, type, renderer);
    }

    @Override
    public void submitShadow(PoseStack pose, float radius, List<EntityRenderState.ShadowPiece> pieces) {}

    @Override
    public void submitNameTag(PoseStack pose, @Nullable Vec3 at, int offset, Component name, boolean seeThrough, int light, CameraRenderState camera) {}

    @Override
    public void submitText(PoseStack pose, float x, float y, FormattedCharSequence text, boolean shadow, Font.DisplayMode mode, int light, int color, int background,
            int outline) {}

    @Override
    public void submitTextBackground(PoseStack pose, float x0, float y0, float x1, float y1, int color, Font.DisplayMode mode, int light) {}

    @Override
    public void submitFlame(PoseStack pose, EntityRenderState state, Quaternionf rotation) {}

    @Override
    public void submitLeash(PoseStack pose, EntityRenderState.LeashState leash) {}

    @Override
    public <S> void submitCrumblingOverlay(Model<? super S> model, S state, PoseStack pose, RenderType type, int light, int overlay, int tint,
            ModelFeatureRenderer.CrumblingOverlay crumbling) {}

    @Override
    public void submitMovingBlock(PoseStack pose, MovingBlockRenderState block, int outline) {}

    @Override
    public void submitBreakingBlockModel(PoseStack pose, List<BlockStateModelPart> parts, int progress, boolean flag) {}

    @Override
    public void submitShapeOutline(PoseStack pose, VoxelShape shape, RenderType type, int color, float width, boolean flag) {}

    @Override
    public void submitQuadParticleGroup(QuadParticleRenderState particles) {}

    @Override
    public void submitGizmoPrimitives(DrawableGizmoPrimitives.Group group, CameraRenderState camera, boolean flag) {}
}
