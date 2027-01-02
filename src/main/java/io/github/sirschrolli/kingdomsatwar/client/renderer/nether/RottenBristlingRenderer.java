package io.github.sirschrolli.kingdomsatwar.client.renderer.nether;

import io.github.sirschrolli.kingdomsatwar.client.renderer.monster.GlowLayer;
import io.github.sirschrolli.kingdomsatwar.client.renderer.monster.JointedArmorModel;
import io.github.sirschrolli.kingdomsatwar.client.renderer.monster.ZombieJoints;
import io.github.sirschrolli.kingdomsatwar.client.renderer.monster.ZombiePartsLayer;
import io.github.sirschrolli.kingdomsatwar.client.model.nether.RottenBristlingModel;
import io.github.sirschrolli.kingdomsatwar.entity.creature.nether.RottenBristling;
import io.github.sirschrolli.kingdomsatwar.entity.creature.zombie.Shambler;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.monster.piglin.ZombifiedPiglinModel;
import net.minecraft.client.renderer.entity.ArmorModelSet;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.PiglinRenderer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.state.ZombifiedPiglinRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;

/**
 * Moderborstlinge: das Modell der Borstlinge mit fauligem Bild je Gestalt und einem glimmenden Auge; seit 2.0 mit den Gelenken und Bewegungen der
 * Zombies.
 */
public class RottenBristlingRenderer extends HumanoidMobRenderer<RottenBristling, ZombifiedPiglinRenderState, ZombifiedPiglinModel> {
    private static final String[] LOOKS = {"moder_karmesin", "moder_aschen"};
    private static final Identifier[] ADULT = new Identifier[LOOKS.length];
    private static final Identifier[] BABY = new Identifier[LOOKS.length];
    private static final RenderType[] EYES = new RenderType[LOOKS.length];
    private static final RenderType[] BABY_EYES = new RenderType[LOOKS.length];

    static {
        for (int i = 0; i < LOOKS.length; i++) {
            ADULT[i] = NetherRenderers.texture("piglin", LOOKS[i]);
            BABY[i] = NetherRenderers.texture("piglin/baby", LOOKS[i]);
            EYES[i] = RenderTypes.eyes(NetherRenderers.texture("piglin", LOOKS[i] + "_glow"));
            BABY_EYES[i] = RenderTypes.eyes(NetherRenderers.texture("piglin/baby", LOOKS[i] + "_glow"));
        }
    }

    public static class State extends ZombifiedPiglinRenderState {
        public int look;
    }

    public RottenBristlingRenderer(EntityRendererProvider.Context context) {
        super(context, new RottenBristlingModel.Grown(context.bakeLayer(NetherRenderers.BORSTLING)), new RottenBristlingModel.Child(context.bakeLayer(NetherRenderers.BORSTLING_BABY)),
                0.5f, PiglinRenderer.PIGLIN_CUSTOM_HEAD_TRANSFORMS);
        ArmorModelSet<JointedArmorModel<ZombifiedPiglinRenderState>> grown = ArmorModelSet.bake(ModelLayers.ZOMBIFIED_PIGLIN_ARMOR, context.getModelSet(), JointedArmorModel::grown);
        ArmorModelSet<JointedArmorModel<ZombifiedPiglinRenderState>> child = ArmorModelSet.bake(ModelLayers.ZOMBIFIED_PIGLIN_BABY_ARMOR, context.getModelSet(),
                root -> new JointedArmorModel<>(root, ZombieJoints.Build.BRISTLING_CHILD));
        this.addLayer(new HumanoidArmorLayer<>(this, grown, child, context.getEquipmentRenderer()));
        this.addLayer(new GlowLayer<>(this, state -> state.isBaby ? BABY_EYES[look(state)] : EYES[look(state)]));
        this.addLayer(new ZombiePartsLayer<>(this, context, Shambler.Kind.BRISTLING, this::getTextureLocation));
    }

    private static int look(ZombifiedPiglinRenderState state) {
        return state instanceof State s ? Mth.clamp(s.look, 0, LOOKS.length - 1) : 0;
    }

    @Override
    public ZombifiedPiglinRenderState createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(RottenBristling entity, ZombifiedPiglinRenderState state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.isAggressive = entity.isAggressive();
        if (state instanceof State s) {
            s.look = entity.getLook().ordinal();
        }
    }

    /** Er kippt im Tod nicht zur Seite: Er fällt, wie es seine Bewegung sagt. */
    @Override
    protected float getFlipDegrees() {
        return 0.0f;
    }

    /** Wer fällt oder kriecht, ragt über seinen Kasten hinaus. */
    @Override
    protected AABB getBoundingBoxForCulling(RottenBristling entity, float partialTicks) {
        return super.getBoundingBoxForCulling(entity, partialTicks).inflate(1.2, 0.8, 1.2);
    }

    @Override
    public Identifier getTextureLocation(ZombifiedPiglinRenderState state) {
        return state.isBaby ? BABY[look(state)] : ADULT[look(state)];
    }
}
