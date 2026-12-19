package io.github.sirschrolli.kingdomsatwar.client.renderer.monster;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.config.ModClientConfig;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;

/**
 * Arachnophobie-Modus: Statt einer Spinne zeichnet dieser Renderer einen Moosling – einen runden, freundlichen Moosball mit
 * Kulleraugen auf vier Stummelfüßen. Seit 1.0 Beta 2 vertritt er jede Spinne der Mod, je mit eigenem Erkennungszeichen (siehe
 * {@link Kind}). Die Renderer der Spinnen reichen ihm im Arachnophobie-Modus ihren Zustand weiter ({@link #active()}).
 */
public class MooslingRenderer<T extends Mob> extends MobRenderer<T, LivingEntityRenderState, MooslingModel> {
    /** Welche Spinne der Moosling vertritt: Bild, Leuchten, Größe (1 = ein Block breit) und das Zeichen obenauf. */
    public enum Kind {
        /** die Spinnen über Tage */
        MOOS("moosling", false, 1.0f, "sprout"),
        /** die Höhlenspinne: blaugrauer Stein mit leuchtendem Moos */
        HOEHLE("moosling_hoehle", true, 0.7f, "sprout"),
        /** die Eisspinne: bereift, mit Eiskristallen */
        FROST("moosling_frost", true, 1.0f, "crystals"),
        /** der Spinnling: ein winziger Moossprössling */
        KLEIN("moosling_klein", false, 0.45f, "sprout"),
        /** die Netzweberin: Seidenmoos mit Strickmütze */
        WEBERIN("moosling_weberin", false, 0.95f, "knit_cap"),
        /** die Spinnenkönigin: groß (dazu ihre eigene Größe 1,8), königsviolett, mit Krone */
        KOENIGIN("moosling_koenigin", false, 1.35f, "crown"),
        /** der Spinnenritter: ein kleiner Ritter reitet obenauf (dazu seine eigene Größe 1,25) */
        RITTER("moosling_ritter", false, 1.15f, "rider"),
        /** der Sternspinnling */
        STERN_KLEIN("moosling_stern", true, 0.6f, "crystals"),
        /** die Sternenweberin: riesig, nachtblau voller Sterne */
        STERN("moosling_stern", true, 2.6f, "crystals");

        final Identifier texture;
        final RenderType glow;
        final float size;
        final String extra;

        Kind(String name, boolean glow, float size, String extra) {
            this.texture = KingdomsAtWar.id("textures/entity/moosling/" + name + ".png");
            this.glow = glow ? RenderTypes.eyes(KingdomsAtWar.id("textures/entity/moosling/" + name + "_glow.png")) : null;
            this.size = size;
            this.extra = extra;
        }

        /** Oberkante des Moosballs über den Füßen (Blöcke, ohne die Größe des Wesens). */
        public float top() {
            return 0.94f * this.size;
        }
    }

    private final Kind kind;

    public MooslingRenderer(EntityRendererProvider.Context context, Kind kind) {
        super(context, new MooslingModel(context.bakeLayer(MonsterRenderers.MOOSLING)), 0.55f * kind.size);
        this.kind = kind;
        this.model.show(kind.extra);
        if (kind.glow != null) {
            this.addLayer(new GlowLayer<>(this, state -> kind.glow));
        }
    }

    /** Ist der Arachnophobie-Modus eingeschaltet? */
    public static boolean active() {
        return ModClientConfig.SPIDER_LOOK.get() == ModClientConfig.SpiderLook.MOOSLING;
    }

    @Override
    protected void scale(LivingEntityRenderState state, PoseStack poseStack) {
        poseStack.scale(this.kind.size, this.kind.size, this.kind.size);
    }

    /** Im Tod kippt er auf die Seite – so weit angehoben, dass er auf dem Boden liegt, statt halb darin zu versinken. */
    @Override
    protected void setupRotations(LivingEntityRenderState state, PoseStack poseStack, float bodyRot, float scale) {
        if (state.deathTime > 0.0f) {
            float fall = Math.min(1.0f, Mth.sqrt(Math.max(0.0f, (state.deathTime - 1.0f) / 20.0f * 1.6f)));
            poseStack.translate(0.0f, 0.45f * this.kind.size * Mth.sin(fall * Mth.HALF_PI), 0.0f);
        }
        super.setupRotations(state, poseStack, bodyRot, scale);
    }

    @Override
    protected float getFlipDegrees() {
        return 90.0f;
    }

    @Override
    public Identifier getTextureLocation(LivingEntityRenderState state) {
        return this.kind.texture;
    }

    @Override
    public LivingEntityRenderState createRenderState() {
        return new LivingEntityRenderState();
    }
}
