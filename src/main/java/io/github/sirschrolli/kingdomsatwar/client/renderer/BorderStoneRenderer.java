package io.github.sirschrolli.kingdomsatwar.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import io.github.sirschrolli.kingdomsatwar.block.BorderStoneBlock;
import io.github.sirschrolli.kingdomsatwar.block.entity.BorderStoneBlockEntity;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.RealmNames;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.sprite.SpriteGetter;
import net.minecraft.client.resources.model.sprite.SpriteId;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.entity.BannerPattern;
import net.minecraft.world.level.block.entity.BannerPatternLayers;
import net.minecraft.world.level.block.entity.BannerPatterns;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Malt auf beide breiten Seiten eines Grenzsteins (seit 3.0.1) das Wappen des Landes dahinter: einen Dreieckschild mit dunklem Rand,
 * darauf Feld und Muster wie auf den Schilden der Krieger (dieselben Bilder aus dem Schild-Atlas). Vorn liegt das Land, in das der
 * Stein blickt; hinten das andere.
 *
 * <p>Gezeichnet in Modelleinheiten (1/16 Block) über der Mitte des Blocks, vorn nach Norden; gedreht wie der Block.
 */
public class BorderStoneRenderer implements BlockEntityRenderer<BorderStoneBlockEntity, BorderStoneRenderer.State> {
    /** Die Vorderseite des Steins (Modelleinheiten vor der Mitte). */
    private static final float FACE = -3.5f;
    /** Höhe und Breite des Schilds (Modelleinheiten), oberer Rand. */
    private static final float HEIGHT = 8.8f;
    private static final float WIDTH = HEIGHT * 12.0f / 18.4f;
    private static final float TOP = 10.3f;
    /** Der Rand ist so viel größer als das Feld. */
    private static final float RIM = 1.14f;
    private static final int RIM_COLOR = 0xFF2E2A26;
    /** Umriss des Dreieckschilds im Bild des Schilds (u 0..12, v 0..18,4), gegen den Uhrzeigersinn von vorn gesehen. */
    private static final float[][] OUTLINE = outline();

    /** Ein Wappen: die Farbe des Felds und die Muster darauf. */
    record Arms(int field, List<SpriteId> sprites, int[] colors) {}

    public static class State extends BlockEntityRenderState {
        float yaw;
        @Nullable Arms front;
        @Nullable Arms back;
    }

    private final SpriteGetter sprites;

    public BorderStoneRenderer(BlockEntityRendererProvider.Context context) {
        this.sprites = context.sprites();
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(BorderStoneBlockEntity stone, State state, float partialTicks, Vec3 cameraPosition,
            ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(stone, state, partialTicks, cameraPosition, breakProgress);
        var blockState = stone.getBlockState();
        Direction facing = blockState.hasProperty(BorderStoneBlock.FACING) ? blockState.getValue(BorderStoneBlock.FACING) : Direction.NORTH;
        state.yaw = facing.toYRot();
        if (stone.getLevel() == null) {
            state.front = null;
            state.back = null;
            return;
        }
        RegistryAccess registries = stone.getLevel().registryAccess();
        state.front = arms(registries, stone.front());
        state.back = arms(registries, stone.back());
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.front == null && state.back == null) {
            return;
        }
        pose.pushPose();
        pose.translate(0.5f, 0.0f, 0.5f);
        pose.rotate(Axis.YP.rotationDegrees(180.0f - state.yaw));
        pose.scale(1.0f / 16.0f, 1.0f / 16.0f, 1.0f / 16.0f);
        if (state.front != null) {
            this.shield(pose, collector, state.front, state.lightCoords);
        }
        if (state.back != null) {
            pose.rotate(Axis.YP.rotationDegrees(180.0f));
            this.shield(pose, collector, state.back, state.lightCoords);
        }
        pose.popPose();
    }

    /** Ein Schild auf der Vorderseite (nach -z): erst der Rand, dann das Feld, dann jedes Muster in seiner Farbe. */
    private void shield(PoseStack pose, SubmitNodeCollector collector, Arms arms, int light) {
        TextureAtlasSprite base = this.sprites.get(Sheets.SHIELD_PATTERN_BASE);
        RenderType solid = RenderTypes.entitySolid(Sheets.SHIELD_SHEET);
        collector.order(0).submitCustomGeometry(pose, solid, (p, buffer) -> polygon(buffer, p, base, RIM, FACE - 0.05f, RIM_COLOR, light));
        collector.order(1).submitCustomGeometry(pose, solid, (p, buffer) -> polygon(buffer, p, base, 1.0f, FACE - 0.1f, arms.field(), light));
        RenderType patterns = RenderTypes.bannerPattern(Sheets.SHIELD_SHEET);
        for (int i = 0; i < arms.sprites().size(); i++) {
            TextureAtlasSprite sprite = this.sprites.get(arms.sprites().get(i));
            int color = arms.colors()[i];
            collector.order(2 + i).submitCustomGeometry(pose, patterns, (p, buffer) -> polygon(buffer, p, sprite, 1.0f, FACE - 0.1f, color, light));
        }
    }

    /** Der Schild als Fächer um seine Mitte (je Dreieck ein Viereck mit doppelter Ecke), vergrößert um {@code scale}. */
    private static void polygon(VertexConsumer buffer, PoseStack.Pose pose, TextureAtlasSprite sprite, float scale, float z, int color, int light) {
        float cu = 6.0f;
        float cv = 8.0f;
        for (int i = 0; i < OUTLINE.length; i++) {
            float[] a = OUTLINE[i];
            float[] b = OUTLINE[(i + 1) % OUTLINE.length];
            vertex(buffer, pose, sprite, cu, cv, cu, cv, z, color, light);
            vertex(buffer, pose, sprite, a[0], a[1], cu + (a[0] - cu) * scale, cv + (a[1] - cv) * scale, z, color, light);
            vertex(buffer, pose, sprite, b[0], b[1], cu + (b[0] - cu) * scale, cv + (b[1] - cv) * scale, z, color, light);
            vertex(buffer, pose, sprite, b[0], b[1], cu + (b[0] - cu) * scale, cv + (b[1] - cv) * scale, z, color, light);
        }
    }

    /**
     * Eine Ecke: (u, v) im Bild des Schilds (die Platte beginnt bei Pixel 1/2 der 64er-Textur), (su, sv) wo sie auf dem Stein liegt.
     * u = 0 ist von vorn gesehen links – im Modell +x.
     */
    private static void vertex(VertexConsumer buffer, PoseStack.Pose pose, TextureAtlasSprite sprite, float u, float v, float su, float sv,
            float z, int color, int light) {
        float x = WIDTH / 2.0f - su * WIDTH / 12.0f;
        float y = TOP - sv * HEIGHT / 18.4f;
        buffer.addVertex(pose, x, y, z).setColor(color).setUv(sprite.getU((1.0f + u) / 64.0f), sprite.getV((2.0f + v) / 64.0f))
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0.0f, 0.0f, -1.0f);
    }

    /** Oben gerade, die Seiten bis 8 senkrecht, unten zwei Bögen (Halbmesser 12) zur Spitze bei 18,4. */
    private static float[][] outline() {
        List<float[]> points = new ArrayList<>();
        points.add(new float[] {12.0f, 0.0f});
        points.add(new float[] {0.0f, 0.0f});
        points.add(new float[] {0.0f, 8.0f});
        for (int deg = 168; deg >= 120; deg -= 12) {
            double a = Math.toRadians(deg);
            points.add(new float[] {(float) (12.0 + 12.0 * Math.cos(a)), (float) (8.0 + 12.0 * Math.sin(a))});
        }
        for (int deg = 48; deg >= 0; deg -= 12) {
            double a = Math.toRadians(deg);
            points.add(new float[] {(float) (12.0 * Math.cos(a)), (float) (8.0 + 12.0 * Math.sin(a))});
        }
        return points.toArray(new float[0][]);
    }

    // =====================================================================================
    // Wappen
    // =====================================================================================

    private static final Map<String, Arms> CACHE = new HashMap<>();
    private static @Nullable RegistryAccess cachedFor;

    /** Das Wappen einer Seite: ein Reich nach seiner Kennung, das Land einer Siedlung im Wappen der Spieler, leer: keins. */
    static @Nullable Arms arms(RegistryAccess registries, String side) {
        if (side.isEmpty()) {
            return null;
        }
        if (cachedFor != registries) {
            CACHE.clear();
            cachedFor = registries;
        }
        Arms known = CACHE.get(side);
        if (known != null) {
            return known;
        }
        HolderGetter<BannerPattern> patterns = registries.lookupOrThrow(Registries.BANNER_PATTERN);
        DyeColor field;
        BannerPatternLayers layers;
        if (side.startsWith(BorderStoneBlockEntity.TOWN_PREFIX)) {
            // das Wappen der Spieler: blau mit goldener Krone und goldenem Rand
            field = DyeColor.BLUE;
            layers = new BannerPatternLayers.Builder().addIfRegistered(patterns, RealmNames.charge("crown"), DyeColor.YELLOW)
                    .addIfRegistered(patterns, BannerPatterns.BORDER, DyeColor.YELLOW).build();
        } else {
            Realm realm = Realm.byId(side);
            field = realm.field();
            layers = realm.heraldry(patterns);
        }
        List<SpriteId> sprites = new ArrayList<>();
        int[] colors = new int[layers.layers().size()];
        for (int i = 0; i < layers.layers().size(); i++) {
            BannerPatternLayers.Layer layer = layers.layers().get(i);
            sprites.add(Sheets.getShieldSprite(layer.pattern()));
            colors[i] = layer.color().getTextureDiffuseColor();
        }
        Arms arms = new Arms(field.getTextureDiffuseColor(), List.copyOf(sprites), colors);
        CACHE.put(side, arms);
        return arms;
    }
}
