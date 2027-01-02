package io.github.sirschrolli.kingdomsatwar.client.renderer.mirror;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.sirschrolli.kingdomsatwar.mirror.MirrorImageEntity;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.PlayerSkinRenderCache;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.ArmorModelSet;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.layers.PlayerItemInHandLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TridentItem;
import org.jspecify.annotations.Nullable;

/**
 * Zeichnet die Spiegelbilder (seit 3.2.2): mit der Haut des Spielers, den sie spiegeln (schmal oder breit wie seine), seiner
 * Rüstung und dem Gegenstand in der anderen Hand – und mit dem Glanz eines Spiegels, der über den ganzen Leib zieht und ihn ein
 * wenig silbern färbt.
 */
public class MirrorImageRenderer extends LivingEntityRenderer<MirrorImageEntity, AvatarRenderState, PlayerModel> {
    /** Silbrig-violett angehaucht: so sieht man, dass es nicht der Spieler selbst ist. */
    private static final int TINT = 0xFFC8C0F4;

    private final PlayerModel wide;
    private final PlayerModel slim;
    private final PlayerSkinRenderCache skins;

    public MirrorImageRenderer(EntityRendererProvider.Context context) {
        super(context, new PlayerModel(context.bakeLayer(ModelLayers.PLAYER), false), 0.5f);
        this.wide = this.model;
        this.slim = new PlayerModel(context.bakeLayer(ModelLayers.PLAYER_SLIM), true);
        this.skins = context.getPlayerSkinRenderCache();
        this.addLayer(new HumanoidArmorLayer<>(this, ArmorModelSet.bake(ModelLayers.PLAYER_ARMOR, context.getModelSet(),
                part -> new PlayerModel(part, false)), context.getEquipmentRenderer()));
        this.addLayer(new PlayerItemInHandLayer<>(this));
        // dieselben Gelenke wie bei den Spielern (seit 2.0), sonst verriete sich das Spiegelbild
        io.github.sirschrolli.kingdomsatwar.client.moves.HeroMoves.joint(this, io.github.sirschrolli.kingdomsatwar.client.renderer.monster.ZombieJoints.Build.GROWN);
        io.github.sirschrolli.kingdomsatwar.client.moves.HeroMoves.joint(this.slim, io.github.sirschrolli.kingdomsatwar.client.renderer.monster.ZombieJoints.Build.SLIM);
    }

    @Override
    public AvatarRenderState createRenderState() {
        return new AvatarRenderState();
    }

    @Override
    public void extractRenderState(MirrorImageEntity image, AvatarRenderState state, float partialTicks) {
        super.extractRenderState(image, state, partialTicks);
        HumanoidMobRenderer.extractHumanoidRenderState(image, state, partialTicks, this.itemModelResolver);
        state.leftArmPose = armPose(image, HumanoidArm.LEFT);
        state.rightArmPose = armPose(image, HumanoidArm.RIGHT);
        state.skin = this.skins.getOrDefault(image.profile()).playerSkin();
        state.id = image.getId();
    }

    /** Die Haltung der Arme: Bogen gespannt, Armbrust geladen oder beim Laden, Dreizack zum Wurf erhoben, sonst den Gegenstand halten. */
    private static HumanoidModel.ArmPose armPose(MirrorImageEntity image, HumanoidArm arm) {
        if (image.getMainArm() != arm) {
            return HumanoidModel.ArmPose.EMPTY;
        }
        ItemStack held = image.getMainHandItem();
        if (held.isEmpty()) {
            return HumanoidModel.ArmPose.EMPTY;
        }
        if (held.getItem() instanceof CrossbowItem) {
            if (image.isChargingCrossbow()) {
                return HumanoidModel.ArmPose.CROSSBOW_CHARGE;
            }
            return CrossbowItem.isCharged(held) ? HumanoidModel.ArmPose.CROSSBOW_HOLD : HumanoidModel.ArmPose.ITEM;
        }
        if (image.isUsingItem() && held.getItem() instanceof BowItem) {
            return HumanoidModel.ArmPose.BOW_AND_ARROW;
        }
        if (image.isAggressive() && held.getItem() instanceof TridentItem) {
            return HumanoidModel.ArmPose.THROW_TRIDENT;
        }
        return HumanoidModel.ArmPose.ITEM;
    }

    @Override
    public void submit(AvatarRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        this.model = state.skin.model() == PlayerModelType.SLIM ? this.slim : this.wide;
        super.submit(state, poseStack, collector, camera);
    }

    @Override
    public Identifier getTextureLocation(AvatarRenderState state) {
        return state.skin.body().texturePath();
    }

    /** Wie ein Spieler: ein klein wenig kleiner als ein Block-Modell. */
    @Override
    protected void scale(AvatarRenderState state, PoseStack poseStack) {
        poseStack.scale(0.9375f, 0.9375f, 0.9375f);
    }

    @Override
    protected int getModelTint(AvatarRenderState state) {
        return TINT;
    }

    /** Der Glanz eines Spiegels liegt über dem ganzen Leib. */
    @Override
    protected @Nullable RenderType getRenderType(AvatarRenderState state, boolean isBodyVisible, boolean forceTransparent, boolean appearGlowing) {
        if (isBodyVisible && !forceTransparent) {
            return RenderTypes.armorCutoutNoCullGlint(this.getTextureLocation(state));
        }
        return super.getRenderType(state, isBodyVisible, forceTransparent, appearGlowing);
    }
}
