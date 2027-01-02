package io.github.sirschrolli.kingdomsatwar.client.dragon;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.sirschrolli.kingdomsatwar.client.beast.BeastModel;
import io.github.sirschrolli.kingdomsatwar.client.renderer.DragonRenderState;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.sprite.SpriteGetter;
import net.minecraft.client.resources.model.sprite.SpriteId;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.Mth;
import net.minecraft.world.item.BannerItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BannerPatternLayers;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * Das Wappen am Drachen (seit 2.0): Ein Banner am Mast hinter dem zweiten Sitz. Steht er, hängt es in Falten herab; je schneller er fliegt, desto straffer weht es nach hinten aus.
 * Der Mast gehört zum Sattel (tools/wesen/drachenzeug.py, Knochen {@code fahne}), das Tuch ist ein Gitter mit den Mustern eines gewöhnlichen Banners.
 */
public final class DragonBanner extends RenderLayer<DragonRenderState, BeastModel<DragonRenderState>> {
    private static final int ACROSS = 8;
    private static final int DOWN = 10;
    /** So hoch über dem Sitz hängt das Tuch am Mast (oben, unten; in Bildpunkten) und so breit ist es. */
    private static final float TOP = 66.0f;
    private static final float BOTTOM = 30.0f;
    private static final float WIDE = 20.0f;

    private final SpriteGetter sprites;

    public DragonBanner(RenderLayerParent<DragonRenderState, BeastModel<DragonRenderState>> renderer, SpriteGetter sprites) {
        super(renderer);
        this.sprites = sprites;
    }

    /** Das Tuch in diesem Bild: die Punkte seines Gitters (Ort und Senkrechte), Grundfarbe und Muster. */
    public record Cloth(float[] points, int color, BannerPatternLayers patterns) {}

    /** Wie das Banner {@code stack} an diesem Drachen gerade weht ({@code null}: Es ist keins). */
    public static @Nullable Cloth hang(DragonPoser poser, ItemStack stack) {
        if (!(stack.getItem() instanceof BannerItem banner) || poser.shape.measures.length < 16) {
            return null;
        }
        float seat = poser.shape.measures[14];
        Vector3f top = poser.seat(0.0f, (seat + TOP) / 16.0f, mast(TOP) / 16.0f, new Vector3f());
        Vector3f bottom = poser.seat(0.0f, (seat + BOTTOM) / 16.0f, mast(BOTTOM) / 16.0f, new Vector3f());
        Vector3f along = new Vector3f(bottom).sub(top);
        float flow = poser.flow;
        // schlaff hängt es fast senkrecht am Mast herunter, im Flug steht es waagrecht nach hinten
        float droop = Mth.lerp(flow, 0.72f, 0.05f);
        Vector3f out = new Vector3f(0.0f, -Mth.sin(droop), -Mth.cos(droop));
        float[] p = new float[(ACROSS + 1) * (DOWN + 1) * 6];
        float wide = WIDE / 16.0f;
        for (int j = 0; j <= DOWN; j++) {
            float v = (float) j / DOWN;
            for (int i = 0; i <= ACROSS; i++) {
                float s = (float) i / ACROSS;
                float free = s * (0.35f + 0.65f * s);
                float ripple = Mth.sin(s * Mth.lerp(flow, 7.5f, 9.0f) - poser.flutter + v * 1.3f) * Mth.lerp(flow, 0.17f, 0.13f)
                        + Mth.sin(s * 4.0f - poser.flutter * 0.63f - v * 2.1f + 1.0f) * 0.06f;
                float lift = Mth.sin(s * 5.0f - poser.flutter * 0.8f + v) * 0.05f * flow;
                int o = (j * (ACROSS + 1) + i) * 6;
                // (in den Falten braucht das Tuch seine Länge auf, sonst dehnte es sich)
                float reach = s * wide * Mth.lerp(flow, 0.80f, 0.94f);
                p[o] = top.x + along.x * v + ripple * free * wide * 1.5f;                       // (sein Links ist auch im Modell links: Sonst kippt das Tuch in der Kurve vom Mast weg)
                p[o + 1] = 1.501f - (top.y + along.y * v + out.y * reach + lift * free * wide);
                p[o + 2] = -(top.z + along.z * v + out.z * reach);
            }
        }
        normals(p);
        return new Cloth(p, banner.getColor().getTextureDiffuseColor(), stack.getOrDefault(DataComponents.BANNER_PATTERNS, BannerPatternLayers.EMPTY));
    }

    /** Wie weit vor der Mitte des Drachen der Mast in dieser Höhe über dem Sitz steht (er lehnt sich etwas zurück; Bildpunkte). */
    private static float mast(float high) {
        return -4.0f - 6.0f * (high - 1.0f) / 67.0f;
    }

    private static void normals(float[] p) {
        int w = ACROSS + 1;
        for (int j = 0; j <= DOWN; j++) {
            for (int i = 0; i <= ACROSS; i++) {
                int l = (j * w + Math.max(0, i - 1)) * 6;
                int r = (j * w + Math.min(ACROSS, i + 1)) * 6;
                int u = (Math.max(0, j - 1) * w + i) * 6;
                int d = (Math.min(DOWN, j + 1) * w + i) * 6;
                float ax = p[r] - p[l];
                float ay = p[r + 1] - p[l + 1];
                float az = p[r + 2] - p[l + 2];
                float bx = p[d] - p[u];
                float by = p[d + 1] - p[u + 1];
                float bz = p[d + 2] - p[u + 2];
                float nx = ay * bz - az * by;
                float ny = az * bx - ax * bz;
                float nz = ax * by - ay * bx;
                float n = Math.max(1.0e-6f, Mth.sqrt(nx * nx + ny * ny + nz * nz));
                int o = (j * w + i) * 6;
                p[o + 3] = nx / n;
                p[o + 4] = ny / n;
                p[o + 5] = nz / n;
            }
        }
    }

    @Override
    public void submit(PoseStack poses, SubmitNodeCollector collector, int light, DragonRenderState state, float yRot, float xRot) {
        Cloth cloth = state.banner;
        if (cloth == null || state.isInvisible) {
            return;
        }
        int overlay = LivingEntityRenderer.getOverlayCoords(state, 0.0f);
        // erst das feste Tuch, darauf Grund und Muster (die schreiben keine Tiefe)
        this.sheet(poses, collector, 0, Sheets.BANNER_BASE, true, cloth, light, overlay, -1);
        this.sheet(poses, collector, 1, Sheets.BANNER_PATTERN_BASE, false, cloth, light, OverlayTexture.NO_OVERLAY, 0xFF000000 | cloth.color);
        var layers = cloth.patterns.layers();
        for (int i = 0; i < 16 && i < layers.size(); i++) {
            BannerPatternLayers.Layer layer = layers.get(i);
            this.sheet(poses, collector, i + 2, Sheets.getBannerSprite(layer.pattern()), false, cloth, light, OverlayTexture.NO_OVERLAY, layer.color().getTextureDiffuseColor());
        }
    }

    private void sheet(PoseStack poses, SubmitNodeCollector collector, int order, SpriteId id, boolean solid, Cloth cloth, int light, int overlay, int color) {
        TextureAtlasSprite sprite = this.sprites.get(id);
        RenderType type = id.renderType(solid ? RenderTypes::entitySolid : RenderTypes::bannerPattern);
        collector.order(order).submitCustomGeometry(poses, type, (pose, buffer) -> {
            side(pose, buffer, sprite, cloth.points, 1.0f, light, overlay, color);
            side(pose, buffer, sprite, cloth.points, -1.0f, light, overlay, color);
        });
    }

    /** Eine Seite des Tuchs ({@code face} 1: rechts am Drachen, −1: links), eine Spur vor der anderen. Auf beiden Seiten steht das Wappen richtig herum. */
    private static void side(PoseStack.Pose pose, VertexConsumer buffer, TextureAtlasSprite sprite, float[] p, float face, int light, int overlay, int color) {
        int w = ACROSS + 1;
        for (int j = 0; j < DOWN; j++) {
            for (int i = 0; i < ACROSS; i++) {
                int a = j * w + i;
                int[] corners = face > 0 ? new int[] {a, a + 1, a + w + 1, a + w} : new int[] {a, a + w, a + w + 1, a + 1};
                for (int c : corners) {
                    int o = c * 6;
                    float s = (float) (c % w) / ACROSS;
                    float v = (float) (c / w) / DOWN;
                    float u = face > 0 ? 1.0f - s : s;
                    buffer.addVertex(pose, p[o] + p[o + 3] * face * 0.012f, p[o + 1] + p[o + 4] * face * 0.012f, p[o + 2] + p[o + 5] * face * 0.012f).setColor(color)
                            .setUv(sprite.getU((1.0f + 20.0f * u) / 64.0f), sprite.getV((1.0f + 40.0f * v) / 64.0f)).setOverlay(overlay).setLight(light)
                            .setNormal(pose, p[o + 3] * face, p[o + 4] * face, p[o + 5] * face);
                }
            }
        }
    }
}
