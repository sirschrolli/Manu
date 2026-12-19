package io.github.sirschrolli.kingdomsatwar.client.renderer.monster;

import io.github.sirschrolli.kingdomsatwar.client.renderer.wild.WildRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.ToIntFunction;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.entity.SpiderRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.monster.spider.Spider;

/**
 * Spinnen, Höhlenspinne und Brutmutter (seit 1.0 Beta 2 naturgetreu): Kopfbrust und Hinterleib, acht gegliederte Beine im
 * echten Wechselschritt, eigene Bilder je Art und Augen, die im Dunkeln Licht zurückwerfen. An der Wand richtet sich die Spinne
 * auf und läuft hinauf; ist sie angriffslustig und steht still, droht sie mit erhobenen Vorderbeinen; im Sprung spreizt sie die
 * Beine, im Tod liegt sie mit eingekrümmten Beinen auf dem Rücken. In den Einstellungen der Mod lässt sich stattdessen
 * Minecrafts schlichte Spinne wählen – oder der Arachnophobie-Modus, in dem runde Mooslinge an die Stelle der Spinnen treten.
 */
public class WildSpiderRenderer<T extends Spider> extends WildRenderer<T, SpiderRenderState, RealSpiderModel> {
    /** Das Standard-Aussehen (Modell und Bild von Minecraft selbst, nichts davon in der Mod). */
    private final EntityRenderer<?, LivingEntityRenderState> classic;
    /** Arachnophobie-Modus: der Moosling an Stelle der Spinne. */
    private final EntityRenderer<?, LivingEntityRenderState> moosling;
    private final Identifier[] textures;
    private final RenderType[] glows;
    private final ToIntFunction<T> look;
    /** Die weichen Übergänge (Wand, Drohen, Sprung) je Spinne – nur im Client, die Spinne vergessen sie mit ihr. */
    private final Map<T, float[]> motion = new WeakHashMap<>();
    /** Die Größe des Modells (die Höhlenspinne ist kleiner gebaut). */
    private final float size;

    public WildSpiderRenderer(EntityRendererProvider.Context context, ModelLayerLocation layer, float shadow, String[] names,
            ToIntFunction<T> look, EntityRenderer<?, LivingEntityRenderState> classic, boolean cave) {
        super(context, new RealSpiderModel(context.bakeLayer(layer), cave ? 1.25f : 1.0f), shadow, new SpiderRenderer<T>(context));
        this.size = cave ? MonsterRenderers.CAVE_SPIDER_SCALE : 1.0f;
        this.classic = classic;
        this.moosling = new MooslingRenderer<T>(context, cave ? MooslingRenderer.Kind.HOEHLE : MooslingRenderer.Kind.MOOS);
        this.textures = MonsterRenderers.textures("spider", names);
        this.glows = MonsterRenderers.glows("spider", names);
        this.look = look;
        this.addLayer(new GlowLayer<>(this, state -> this.glows[Mth.clamp(state.look, 0, this.glows.length - 1)]));
    }

    @Override
    protected void extract(T spider, SpiderRenderState state, float partialTicks) {
        state.look = this.look.applyAsInt(spider);
        state.seed = spider.getId() * 31 + 7;
        state.bite = spider.getSwingAnimation(partialTicks);
        float[] m = this.motion.computeIfAbsent(spider, s -> new float[] {0.0f, 0.0f, 0.0f, state.ageInTicks, 0.0f, 0.0f});
        float dt = Mth.clamp(state.ageInTicks - m[3], 0.0f, 5.0f);
        m[3] = state.ageInTicks;
        float rate = 1.0f - (float) Math.exp(-dt * 0.22f);
        // (onGround kennt der Client bei fremden Wesen oft nicht – darum ein Blick unter die Füße)
        boolean ground = !spider.level().noCollision(spider, spider.getBoundingBox().move(0.0, -0.2, 0.0));
        double rise = spider.getY() - spider.yo;
        boolean climbing = spider.isClimbing() && (!ground || rise > 0.02);
        float calm = 1.0f - Math.min(1.0f, state.walkAnimationSpeed * 3.0f);
        boolean airborne = !ground && !spider.isClimbing() && !spider.isInWater() && !spider.isPassenger() && rise > -0.6;
        m[0] += ((climbing ? 1.0f : 0.0f) - m[0]) * rate;
        m[1] += ((spider.isAggressive() ? calm : 0.0f) - m[1]) * rate * 0.6f;
        m[2] += ((airborne ? 1.0f : 0.0f) - m[2]) * rate * 1.5f;
        // an der Wand zählt der Weg nach oben für den Schritt (Minecraft rechnet nur den Weg über den Boden)
        float vertical = climbing ? Math.min(1.0f, (float) Math.abs(rise) * 4.0f) : 0.0f;
        m[5] += (vertical - m[5]) * rate;
        m[4] += m[5] * dt;
        state.climb = m[0];
        state.threat = m[1];
        state.airborne = Mth.clamp(m[2], 0.0f, 1.0f);
        if (m[5] > state.walkAnimationSpeed) {
            state.walkAnimationSpeed = m[5];
            state.walkAnimationPos = m[4];
        }
    }

    /** Je nach Einstellung: das eigene Modell, Minecrafts schlichte Spinne oder (Arachnophobie-Modus) ein Moosling. */
    @Override
    public void submit(SpiderRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        switch (io.github.sirschrolli.kingdomsatwar.config.ModClientConfig.SPIDER_LOOK.get()) {
            case CLASSIC -> this.classic.submit(state, poseStack, collector, camera);
            case MOOSLING -> this.moosling.submit(state, poseStack, collector, camera);
            default -> super.submit(state, poseStack, collector, camera);
        }
    }

    /** (Der Posenstapel ist hier schon um die Größe des Wesens gestreckt – Längen also im Maß des Modells.) */
    @Override
    protected void setupRotations(SpiderRenderState state, PoseStack poseStack, float bodyRot, float scale) {
        if (state.deathTime > 0.0f) {
            // auf den Rücken rollen und dabei so weit anheben, dass der Leib auf dem Boden liegt statt darin zu versinken
            float fall = Math.min(1.0f, Mth.sqrt(Math.max(0.0f, (state.deathTime - 1.0f) / 20.0f * 1.6f)));
            poseStack.translate(0.0f, this.size * 0.66f * (1.0f - Mth.cos(fall * Mth.PI)) * 0.5f, 0.0f);
        }
        super.setupRotations(state, poseStack, bodyRot, scale);
        if (state.climb > 0.001f && state.deathTime <= 0.0f) {
            // an der Wand: um die Mitte des Leibs aufrichten (der Bauch zur Wand) und etwas an die Wand heran
            float k = state.climb;
            float mid = 0.5f * this.size;
            poseStack.translate(0.0f, mid, -0.22f * k * this.size);
            poseStack.rotate(Axis.XP.rotationDegrees(90.0f * k));
            poseStack.translate(0.0f, -mid, 0.0f);
        }
    }

    @Override
    protected float getFlipDegrees() {
        return 180.0f;
    }

    @Override
    public Identifier getTextureLocation(SpiderRenderState state) {
        return this.textures[Mth.clamp(state.look, 0, this.textures.length - 1)];
    }

    @Override
    public SpiderRenderState createRenderState() {
        return new SpiderRenderState();
    }
}
