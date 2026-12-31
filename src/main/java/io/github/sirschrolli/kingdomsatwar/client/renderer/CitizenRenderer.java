package io.github.sirschrolli.kingdomsatwar.client.renderer;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.model.CitizenModel;
import io.github.sirschrolli.kingdomsatwar.client.model.ModModelLayers;
import io.github.sirschrolli.kingdomsatwar.client.model.creature.Anim;
import com.mojang.blaze3d.vertex.PoseStack;
import io.github.sirschrolli.kingdomsatwar.economy.citizen.CitizenEntity;
import io.github.sirschrolli.kingdomsatwar.economy.town.Material;
import io.github.sirschrolli.kingdomsatwar.economy.town.Profession;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** Zeichnet die Bürger – jeder Beruf mit eigener Kleidung, jeder Bürger mit eigenem Gesicht. */
public class CitizenRenderer extends HumanoidMobRenderer<CitizenEntity, CitizenRenderState, CitizenModel> {
    /** Bis zu dieser Entfernung (Blöcke, zum Quadrat) zeigt ein wartender Baumeister, was ihm fehlt. */
    private static final double LACKING_RANGE_SQ = 32.0 * 32.0;
    /** … und bis zu dieser jeder andere, was ihm fehlt. */
    private static final double WOE_RANGE_SQ = 16.0 * 16.0;
    /** Das Bild über dem Kopf leuchtet aus sich heraus (auch nachts zu lesen). */
    private static final int FULL_BRIGHT = 0xF000F0;

    private final net.minecraft.client.renderer.item.ItemModelResolver items;

    public CitizenRenderer(EntityRendererProvider.Context context) {
        super(context, new CitizenModel(context.bakeLayer(ModModelLayers.CITIZEN)), 0.5f);
        this.addLayer(new SkinReliefLayer<>(this));
        this.items = context.getItemModelResolver();
    }

    public static Identifier texture(Profession profession, int variant) {
        return KingdomsAtWar.id("textures/entity/citizen/" + profession.id() + "_" + (variant + 1) + ".png");
    }

    /** Was ein Bürger dieses Berufs trägt. */
    public static int parts(Profession profession) {
        return switch (profession) {
            case BUILDER -> CitizenModel.CAP | CitizenModel.POUCH;
            case FARMER -> CitizenModel.BRIM | CitizenModel.CROWN;
            case LUMBERJACK -> CitizenModel.CAP;
            case MINER -> CitizenModel.CROWN | CitizenModel.LAMP;
            case SMITH, INNKEEPER -> CitizenModel.APRON;
            case MERCHANT -> CitizenModel.CAP | CitizenModel.FEATHER | CitizenModel.POUCH;
            case CARTOGRAPHER -> CitizenModel.CAP | CitizenModel.QUIVER;
            case GLASSBLOWER -> CitizenModel.CAP | CitizenModel.APRON;
            case DRAGON_KEEPER -> CitizenModel.POUCH;
        };
    }

    @Override
    public CitizenRenderState createRenderState() {
        return new CitizenRenderState();
    }

    @Override
    public void extractRenderState(CitizenEntity citizen, CitizenRenderState state, float partialTicks) {
        super.extractRenderState(citizen, state, partialTicks);
        Profession profession = citizen.getProfession();
        int variant = Math.min(citizen.getVariant(), profession.variants() - 1);
        state.texture = texture(profession, variant);
        state.parts = parts(profession);
        state.feminine = citizen.isFeminine();
        state.working = citizen.isWorking();
        state.hammer = profession == Profession.SMITH;
        state.ready = Anim.follow(citizen, 0,
                state.working && state.hammer ? 1.0f : 0.0f, state.ageInTicks, 5.0f);
        state.rebel = Anim.follow(citizen, 1, citizen.isRebel() ? 1.0f : 0.0f, state.ageInTicks, 4.0f);
        state.yielded = Anim.follow(citizen, 2, citizen.hasSurrendered() ? 1.0f : 0.0f, state.ageInTicks, 3.0f);
        // seit 1.0 Beta 13: wartet der Baumeister auf einen Baustoff, schwebt der über seinem Kopf, darunter „Fehlt: …“
        // – und seit 1.0 Beta 17 über jedem, dem etwas anderes fehlt (Essen, ein Bett, ein Arbeitsplatz, Platz im Lager, ein Baum)
        ItemStack lacking = citizen.lacking();
        io.github.sirschrolli.kingdomsatwar.economy.citizen.Idle woe = citizen.woe();
        if (!lacking.isEmpty() && !state.isInvisible && state.distanceToCameraSq < LACKING_RANGE_SQ) {
            this.items.updateForNonLiving(state.lacking, lacking, ItemDisplayContext.GUI, citizen);
            state.lackingText = Component.translatable("entity.kingdomsatwar.citizen.lacking",
                    lackingName(lacking).copy().withStyle(ChatFormatting.YELLOW));
        } else if (!woe.icon().isEmpty() && !state.isInvisible && state.distanceToCameraSq < WOE_RANGE_SQ) {
            this.items.updateForNonLiving(state.lacking, woe.icon(), ItemDisplayContext.GUI, citizen);
            state.lackingText = Component.translatable("entity.kingdomsatwar.citizen.woe." + woe.name().toLowerCase(java.util.Locale.ROOT))
                    .withStyle(ChatFormatting.YELLOW);
        } else {
            state.lacking.clear();
            state.lackingText = null;
        }
        SkinReliefLayer.dress(state);
    }

    /** Der Name des Fehlenden: bei den Bildern der Baustoffe der Baustoff („Holz“, nicht „Eichenstamm“), sonst der Block. */
    private static Component lackingName(ItemStack stack) {
        for (Material m : Material.values()) {
            if (ItemStack.isSameItem(m.icon(), stack)) {
                return Component.translatable(m.translationKey());
            }
        }
        return stack.getHoverName();
    }

    @Override
    public void submit(CitizenRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        super.submit(state, poseStack, collector, camera);
        if (state.lackingText == null || state.lacking.isEmpty()) {
            return;
        }
        // über einem Namensschild (falls eins zu sehen ist) und dem Kopf: erst die Zeile (auf dunklem Grund, auch vor dem
        // hellen Himmel gut zu lesen), darüber das Bild, sacht auf und ab
        float base = state.boundingBoxHeight + (state.nameTag != null ? 0.26f : 0.0f);
        poseStack.pushPose();
        poseStack.translate(0.0f, base + 0.5f, 0.0f);
        poseStack.rotate(camera.orientation);
        poseStack.scale(0.025f, -0.025f, 0.025f);
        FormattedCharSequence line = state.lackingText.getVisualOrderText();
        float width = this.getFont().width(line);
        collector.submitTextBackground(poseStack, -width / 2.0f - 2.0f, -1.0f, width / 2.0f + 1.0f, 9.0f, 0x99000000,
                Font.DisplayMode.POLYGON_OFFSET, FULL_BRIGHT);
        collector.submitText(poseStack, -width / 2.0f, 0.0f, line, false, Font.DisplayMode.POLYGON_OFFSET, FULL_BRIGHT, 0xFFFFFFFF, 0, 0);
        poseStack.popPose();
        poseStack.pushPose();
        poseStack.translate(0.0f, base + 0.8f + 0.04f * Mth.sin(state.ageInTicks * 0.1f), 0.0f);
        poseStack.rotate(camera.orientation);
        poseStack.scale(0.42f, 0.42f, 0.42f);
        state.lacking.submit(poseStack, collector, FULL_BRIGHT, OverlayTexture.NO_OVERLAY, state.outlineColor);
        poseStack.popPose();
    }

    @Override
    protected HumanoidModel.ArmPose getArmPose(CitizenEntity citizen, HumanoidArm arm) {
        ItemStack held = citizen.getItemHeldByArm(arm);
        if (held.isEmpty()) {
            return HumanoidModel.ArmPose.EMPTY;
        }
        // Brot, Ale und andere Speisen tragen sie vor sich (seit 2.0)
        HumanoidModel.ArmPose serving = io.github.sirschrolli.kingdomsatwar.client.kitchen.ServePose.of(held);
        if (serving != null) {
            return serving;
        }
        return arm == citizen.getMainArm() ? HumanoidModel.ArmPose.ITEM : HumanoidModel.ArmPose.EMPTY;
    }

    @Override
    public Identifier getTextureLocation(CitizenRenderState state) {
        return state.texture != null ? state.texture : texture(Profession.BUILDER, 0);
    }
}
