package io.github.sirschrolli.kingdomsatwar.client.spider;

import com.google.common.reflect.TypeToken;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.hero.HeroGui;
import io.github.sirschrolli.kingdomsatwar.client.renderer.spider.Silk;
import io.github.sirschrolli.kingdomsatwar.entity.creature.spider.Webbed;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;

/**
 * Was man davon sieht, in Spinnenseide zu stecken (seit 2.0): um jeden Gefangenen liegt das Gespinst; steckt man selbst darin, ziehen sich Fäden über den Rand
 * des Bildes, und eine Leiste zeigt, wie viel noch hält und womit man sich freistrampelt.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public final class WebClient {
    public static final Identifier LAYER = KingdomsAtWar.id("webbed");
    private static final Identifier SHROUD = KingdomsAtWar.id("textures/entity/seide/gespinst.png");
    private static final Identifier WEB = KingdomsAtWar.id("textures/entity/seide/netz.png");
    private static final ContextKey<Webbed> WEBBED = new ContextKey<>(KingdomsAtWar.id("webbed"));
    /** Was die Leiste zeigt (gleitet nach) und wie frisch der letzte Ruck ist. */
    private static float shown;
    private static float jolt;
    private static float was;
    private static float last;

    private WebClient() {}

    // =====================================================================================
    // Das Gespinst um jeden Gefangenen
    // =====================================================================================

    @SubscribeEvent
    static void registerModifiers(RegisterRenderStateModifiersEvent event) {
        event.registerEntityModifier(new TypeToken<LivingEntityRenderer<? extends LivingEntity, LivingEntityRenderState, ?>>() {}, WebClient::mark);
    }

    private static void mark(LivingEntity entity, LivingEntityRenderState state) {
        Webbed web = entity.getExistingDataOrNull(ModAttachments.WEBBED.get());
        state.setRenderData(WEBBED, web != null && web.holds() && web.kind() != Webbed.Kind.GRIP ? web : null);
    }

    @SubscribeEvent
    static void onRenderPost(RenderLivingEvent.Post<?, ?, ?> event) {
        LivingEntityRenderState state = event.getRenderState();
        Webbed web = state.getRenderData(WEBBED);
        if (web == null || state.isInvisible) {
            return;
        }
        float w = state.boundingBoxWidth;
        float h = state.boundingBoxHeight;
        int light = state.lightCoords;
        float strength = Mth.clamp(web.strength(), 0.0f, 1.0f);
        PoseStack poses = event.getPoseStack();
        switch (web.kind()) {
            case COCOON -> {
                event.getSubmitNodeCollector().submitCustomGeometry(poses, Silk.SHROUD, (pose, buffer) ->
                        shroud(pose, buffer, w * 0.5f + 0.17f, 0.0f, h * 0.90f, 1.0f, light, ARGB.white(0.55f + 0.45f * strength), state.ageInTicks));
                event.getSubmitNodeCollector().submitCustomGeometry(poses, Silk.SHROUD, (pose, buffer) ->
                        shroud(pose, buffer, w * 0.5f + 0.23f, h * 0.06f, h * 0.80f, -0.7f, light, ARGB.white(0.45f * strength), state.ageInTicks));
            }
            case NET -> event.getSubmitNodeCollector().submitCustomGeometry(poses, Silk.WEB, (pose, buffer) ->
                    drape(pose, buffer, w * 0.5f + 0.14f, h + 0.06f, light, ARGB.white(0.35f + 0.6f * strength)));
            case FROST -> event.getSubmitNodeCollector().submitCustomGeometry(poses, Silk.SHROUD, (pose, buffer) ->
                    shroud(pose, buffer, w * 0.5f + 0.12f, 0.0f, h * 0.52f, 1.0f, light, ARGB.color(Math.round(200.0f * strength), 0xBCE6FF), state.ageInTicks));
            case GRIP -> { }
        }
    }

    /** Eine Hülle ringsum, in der Mitte weiter als oben und unten, mit wulstigen Lagen. */
    private static void shroud(PoseStack.Pose pose, VertexConsumer buffer, float r, float y0, float y1, float turn, int light, int color, float time) {
        int sides = 12;
        int rows = 7;
        // (zweimal herum liegt dasselbe Bild; jedes Viereck bleibt innerhalb davon)
        int half = sides / 2;
        for (int j = 0; j < rows; j++) {
            float a = j / (float) rows;
            float b = (j + 1) / (float) rows;
            for (int i = 0; i < sides; i++) {
                float u0 = (i % half) / (float) half;
                float u1 = u0 + 1.0f / half;
                if (turn < 0.0f) {
                    u0 = 1.0f - u0;
                    u1 = 1.0f - u1;
                }
                corner(pose, buffer, r, y0, y1, i, a, sides, u0, light, color, time);
                corner(pose, buffer, r, y0, y1, i + 1, a, sides, u1, light, color, time);
                corner(pose, buffer, r, y0, y1, i + 1, b, sides, u1, light, color, time);
                corner(pose, buffer, r, y0, y1, i, b, sides, u0, light, color, time);
            }
        }
    }

    private static void corner(PoseStack.Pose pose, VertexConsumer buffer, float r, float y0, float y1, int i, float t, int sides, float u, int light, int color, float time) {
        float w = Mth.TWO_PI * (i % sides) / sides;
        float bulge = 0.72f + 0.34f * Mth.sin(Mth.PI * (0.10f + 0.82f * t));
        float lump = 1.0f + 0.05f * Mth.sin(w * 3.0f + t * 17.0f) + 0.012f * Mth.sin(time * 0.35f + t * 9.0f);
        float rr = r * bulge * lump;
        buffer.addVertex(pose, Mth.cos(w) * rr, Mth.lerp(t, y0, y1), Mth.sin(w) * rr).setColor(color).setUv(u, 1.0f - t)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0.0f, 1.0f, 0.0f);
    }

    /** Ein übergeworfenes Netz: oben auf dem Kopf die Mitte, ringsum fällt es herab. */
    private static void drape(PoseStack.Pose pose, VertexConsumer buffer, float r, float top, int light, int color) {
        int sides = 12;
        int rows = 5;
        for (int j = 0; j < rows; j++) {
            for (int i = 0; i < sides; i++) {
                fold(pose, buffer, r, top, i, j, sides, rows, light, color);
                fold(pose, buffer, r, top, i + 1, j, sides, rows, light, color);
                fold(pose, buffer, r, top, i + 1, j + 1, sides, rows, light, color);
                fold(pose, buffer, r, top, i, j + 1, sides, rows, light, color);
            }
        }
    }

    private static void fold(PoseStack.Pose pose, VertexConsumer buffer, float r, float top, int i, int j, int sides, int rows, int light, int color) {
        float w = Mth.TWO_PI * (i % sides) / sides;
        float t = j / (float) rows;
        // erst flach über den Kopf, dann hinab, unten ein wenig ausgestellt
        float rr = r * Math.min(1.0f, t * 3.2f) * (1.0f + 0.35f * t * t) * (1.0f + 0.07f * Mth.sin(w * 5.0f) * t);
        float y = top - Math.max(0.0f, t - 0.16f) / 0.84f * top * 0.94f;
        buffer.addVertex(pose, Mth.cos(w) * rr, y, Mth.sin(w) * rr).setColor(color).setUv(0.5f + 0.49f * t * Mth.cos(w), 0.47f + 0.46f * t * Mth.sin(w))
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0.0f, 1.0f, 0.0f);
    }

    // =====================================================================================
    // Der eigene Blick
    // =====================================================================================

    @SubscribeEvent
    static void registerLayers(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.CAMERA_OVERLAYS, LAYER, WebClient::render);
    }

    static void render(GuiGraphicsExtractor g, DeltaTracker delta) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) {
            return;
        }
        Webbed web = minecraft.player.getExistingDataOrNull(ModAttachments.WEBBED.get());
        float now = web == null || !web.holds() ? 0.0f : web.strength();
        if (now < was - 0.03f) {
            jolt = 1.0f;
        }
        was = now;
        float seconds = HeroGui.seconds();
        float dt = Mth.clamp((seconds - last) * 20.0f, 0.0f, 3.0f);
        last = seconds;
        jolt = Math.max(0.0f, jolt - dt * 0.16f);
        shown += (now - shown) * Math.min(1.0f, dt * 0.35f);
        if (web == null || !web.holds()) {
            shown = Math.min(shown, 0.98f);
            return;
        }
        int w = g.guiWidth();
        int h = g.guiHeight();
        if (minecraft.options.getCameraType().isFirstPerson() && web.kind() != Webbed.Kind.GRIP) {
            veil(g, w, h, web, now);
        }
        if (minecraft.gui.hud.isHidden() || !web.kind().roots()) {
            return;
        }
        // die Leiste: wie viel noch hält
        int bw = 132;
        int x = (w - bw) / 2;
        int y = h / 2 + 38;
        float shake = jolt * 2.2f * Mth.sin(HeroGui.seconds() * 60.0f);
        Component title = Component.translatable(web.kind() == Webbed.Kind.GRIP ? "gui.kingdomsatwar.web.gripped" : web.kind() == Webbed.Kind.NET ? "gui.kingdomsatwar.web.netted" : "gui.kingdomsatwar.web.cocooned");
        HeroGui.centered(g, minecraft.font, title, w / 2.0f + shake, y - 13, 0xFFF3ECD8, 1.1f);
        HeroGui.bar(g, x, y, bw, 7, shown, shown, jolt, web.kind() == Webbed.Kind.GRIP ? 0xFFC84A3A : 0xFFD8DCE4);
        boolean blink = HeroGui.seconds() % 0.7f < 0.4f;
        HeroGui.centered(g, minecraft.font, Component.translatable("gui.kingdomsatwar.web.struggle", minecraft.options.keyJump.getTranslatedKeyMessage()), w / 2.0f, y + 11,
                blink ? 0xFFFFE9A8 : 0xFFD8C48A, 0.95f);
    }

    /** Fäden über dem Rand des Bildes, je fester, desto dichter. */
    private static void veil(GuiGraphicsExtractor g, int w, int h, Webbed web, float strength) {
        boolean cocoon = web.kind() == Webbed.Kind.COCOON;
        int tint = web.kind() == Webbed.Kind.FROST ? 0xC4EAFF : 0xFFFFFF;
        float alpha = Mth.clamp(cocoon ? 0.30f + 0.62f * strength : 0.55f * strength, 0.0f, 0.95f);
        int color = ARGB.color(Math.round(255.0f * alpha), tint);
        int push = Math.round(jolt * 10.0f);
        int side = Math.round((cocoon ? 0.23f + 0.10f * strength : 0.14f) * w) - push;
        int band = Math.round((cocoon ? 0.25f + 0.12f * strength : 0.14f) * h) - push;
        if (web.kind() == Webbed.Kind.NET) {
            // die Maschen liegen vor den Augen
            g.blit(RenderPipelines.GUI_TEXTURED, WEB, w / 2 - h, -h / 2, 0.0f, 0.0f, h * 2, h * 2, h * 2, h * 2, ARGB.color(Math.round(150.0f * (0.3f + 0.7f * strength)), tint));
            return;
        }
        // links, rechts, oben, unten: Lagen aus Gespinst, nach innen gestaffelt
        for (int i = 0; i < 3; i++) {
            int s = Math.max(4, side * (3 - i) / 3);
            int b = Math.max(4, band * (3 - i) / 3);
            int c = ARGB.multiplyAlpha(color, 0.45f + 0.18f * i);
            g.blit(RenderPipelines.GUI_TEXTURED, SHROUD, 0, 0, 17.0f * i, 9.0f * i, s, h, 128, 128, c);
            g.blit(RenderPipelines.GUI_TEXTURED, SHROUD, w - s, 0, 41.0f * i, 23.0f * i, s, h, 128, 128, c);
            g.blit(RenderPipelines.GUI_TEXTURED, SHROUD, 0, 0, 29.0f * i, 13.0f * i, w, b, 128, 128, c);
            g.blit(RenderPipelines.GUI_TEXTURED, SHROUD, 0, h - b, 7.0f * i, 31.0f * i, w, b, 128, 128, c);
        }
    }
}
