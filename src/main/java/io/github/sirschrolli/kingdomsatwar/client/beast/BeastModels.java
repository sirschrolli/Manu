package io.github.sirschrolli.kingdomsatwar.client.beast;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.util.ARGB;

/** Alle Modelle eines Zeichners: Sie entstehen erst, wenn sie zum ersten Mal gebraucht werden. */
public final class BeastModels<S extends EntityRenderState> {
    /** Volles Licht. */
    public static final int BRIGHT = 0xF000F0;

    private record Key(String name, int detail, BeastModel.Layer layer, boolean loose) {}

    private final Function<S, BeastPose> pose;
    private final Map<Key, BeastModel<S>> models = new HashMap<>();
    private final Map<Key, RenderType> types = new HashMap<>();

    public BeastModels(Function<S, BeastPose> pose) {
        this.pose = pose;
    }

    public BeastModel<S> get(BeastPose now, BeastModel.Layer layer) {
        return this.models.computeIfAbsent(new Key(now.shape.name, now.detail, layer, now.loose),
                key -> BeastModel.create(now.shape, key.detail(), layer, key.loose(), this.pose));
    }

    public RenderType body(BeastPose now) {
        return this.types.computeIfAbsent(new Key(now.shape.name, now.detail, BeastModel.Layer.BODY, false), key -> RenderTypes.entityCutoutCull(now.shape.texture(now.detail)));
    }

    public RenderType glow(BeastPose now) {
        return this.types.computeIfAbsent(new Key(now.shape.name, now.detail, BeastModel.Layer.GLOW, false), key -> RenderTypes.eyes(now.shape.glow(now.detail)));
    }

    /** Zeichnet Körper und Leuchten (für alles, was kein Lebewesen ist: Geschosse, Felder am Boden, Wurzeln). */
    public void submit(S state, PoseStack poses, SubmitNodeCollector collector, int light, int overlay, int color) {
        BeastPose now = this.pose.apply(state);
        collector.submitModel(this.get(now, BeastModel.Layer.BODY), state, poses, this.body(now), light, overlay, color, null, state.outlineColor);
        this.shine(state, poses, collector, overlay);
    }

    /** Zeichnet nur, was leuchtet. */
    public void shine(S state, PoseStack poses, SubmitNodeCollector collector, int overlay) {
        BeastPose now = this.pose.apply(state);
        int alpha = Math.clamp(Math.round(now.glow * 205.0f), 0, 255);
        if (alpha > 3) {
            collector.order(1).submitModel(this.get(now, BeastModel.Layer.GLOW), state, poses, this.glow(now), BRIGHT, overlay, ARGB.color(alpha, alpha, alpha, alpha), null, 0);
        }
    }
}
