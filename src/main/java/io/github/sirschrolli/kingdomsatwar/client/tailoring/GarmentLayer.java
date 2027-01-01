package io.github.sirschrolli.kingdomsatwar.client.tailoring;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.accessory.BackpackLayer;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.sprite.SpriteGetter;
import net.minecraft.client.resources.model.sprite.SpriteId;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.util.Unit;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BannerPatternLayers;
import org.jspecify.annotations.Nullable;

/**
 * Die Kleidung am Spieler (seit 2.2): der Umhang auf dem Rücken (er weht wie der Umhang von Minecraft), der Wappenrock vorn und
 * hinten über der Rüstung (im Lauf schwingt er mit den Beinen) und die Kapuze um den Kopf mit Kragen und Zipfel. Umhang und
 * Wappenrock tragen das Wappen: Sie sind gebaut wie das Tuch eines Banners (dieselben Muster, nur kleiner).
 */
public class GarmentLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    /** Was er trägt – beim Erfassen des Spielers gesetzt (null: nichts). */
    public static final ContextKey<Clothes> CLOTHES = new ContextKey<>(KingdomsAtWar.id("clothes"));
    public static final ModelLayerLocation FLAG = new ModelLayerLocation(KingdomsAtWar.id("garment_flag"), "main");
    public static final ModelLayerLocation HOOD = new ModelLayerLocation(KingdomsAtWar.id("garment_hood"), "main");
    public static final ModelLayerLocation COLLAR = new ModelLayerLocation(KingdomsAtWar.id("garment_collar"), "main");
    private static final Identifier HOOD_TEXTURE = KingdomsAtWar.id("textures/entity/garment/hood.png");

    /** Ein Stück Stoff: Farbe und Wappen. */
    public record Cloth(int color, BannerPatternLayers patterns) {}

    /** Was der Spieler trägt (je Stück null: nichts). */
    public record Clothes(@Nullable Cloth hood, @Nullable Cloth tabard, @Nullable Cloth cloak, boolean backpack) {
        public boolean isEmpty() {
            return this.hood == null && this.tabard == null && this.cloak == null;
        }
    }

    private final Model.Simple flag;
    private final Model.Simple hood;
    private final Model.Simple collar;
    private final SpriteGetter sprites;

    public GarmentLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent, ModelPart flag, ModelPart hood, ModelPart collar, SpriteGetter sprites) {
        super(parent);
        this.flag = new Model.Simple(flag, RenderTypes::entityCutout);
        this.hood = new Model.Simple(hood, RenderTypes::entityCutout);
        this.collar = new Model.Simple(collar, RenderTypes::entityCutout);
        this.sprites = sprites;
    }

    /** Das Tuch eines Banners (20 × 40, dieselben Texturkoordinaten), oben in der Mitte aufgehängt. */
    public static LayerDefinition createFlag() {
        MeshDefinition mesh = new MeshDefinition();
        mesh.getRoot().addOrReplaceChild("flag", CubeListBuilder.create().texOffs(0, 0).addBox(-10.0f, 0.0f, -0.5f, 20.0f, 40.0f, 1.0f), PartPose.ZERO);
        return LayerDefinition.create(mesh, 64, 64);
    }

    /**
     * Die Kapuze (Textur 64 × 32): ein Kasten etwas größer als der Kopf, vorn offen (das Gesicht bleibt frei), hinten ein Zipfel,
     * der nach unten fällt.
     */
    public static LayerDefinition createHood() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("hood", CubeListBuilder.create().texOffs(0, 0).addBox(-4.0f, -8.0f, -4.0f, 8.0f, 8.0f, 8.0f, new CubeDeformation(0.7f)),
                PartPose.ZERO);
        root.addOrReplaceChild("tip", CubeListBuilder.create().texOffs(32, 0).addBox(-1.5f, 0.0f, 0.0f, 3.0f, 2.0f, 5.0f),
                PartPose.offsetAndRotation(0.0f, -8.2f, 3.6f, -0.95f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 64, 32);
    }

    /** Der Kragen der Kapuze auf den Schultern (an den Körper gebunden, nicht an den Kopf). */
    public static LayerDefinition createCollar() {
        MeshDefinition mesh = new MeshDefinition();
        // etwas weiter als der Körper: er liegt über Wappenrock und Umhang
        mesh.getRoot().addOrReplaceChild("collar", CubeListBuilder.create().texOffs(0, 16).addBox(-4.5f, -0.4f, -2.6f, 9.0f, 3.0f, 5.2f,
                new CubeDeformation(0.55f)), PartPose.ZERO);
        return LayerDefinition.create(mesh, 64, 32);
    }

    @Override
    public void submit(PoseStack pose, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot) {
        Clothes clothes = state.getRenderData(CLOTHES);
        if (clothes == null || clothes.isEmpty() || state.isInvisible) {
            return;
        }
        boolean armored = !state.chestEquipment.isEmpty();
        PlayerModel model = this.getParentModel();
        // der Umhang: nicht unter einem Rucksack und nicht mit Elytren
        if (clothes.cloak() != null && !clothes.backpack() && !state.chestEquipment.is(Items.ELYTRA)) {
            pose.pushPose();
            model.body.translateAndRotate(pose);
            // über einem Wappenrock hängt der Umhang ein Stück weiter außen
            float back = (armored ? 3.15f : 2.1f) + (clothes.tabard() != null ? 0.9f : 0.0f);
            pose.translate(0.0f, armored ? -0.03f : 0.0f, back / 16.0f);
            pose.rotate(Axis.XP.rotationDegrees(6.0f + state.capeLean / 2.0f + state.capeFlap));
            pose.rotate(Axis.ZP.rotationDegrees(state.capeLean2 / 2.0f));
            pose.rotate(Axis.YP.rotationDegrees(180.0f - state.capeLean2 / 2.0f));
            // 10 × 20 Pixel: bis in die Kniekehlen
            pose.scale(0.5f, 0.5f, 0.6f);
            this.submitCloth(pose, collector, light, clothes.cloak(), state.outlineColor);
            pose.popPose();
        }
        // der Wappenrock: vorn und hinten eine Bahn, die mit den Beinen schwingt
        if (clothes.tabard() != null) {
            float forward = Math.max(0.0f, -Math.min(model.leftLeg.xRot, model.rightLeg.xRot));
            float backward = Math.max(0.0f, Math.max(model.leftLeg.xRot, model.rightLeg.xRot));
            float out = armored ? 1.15f : 0.2f;
            pose.pushPose();
            model.body.translateAndRotate(pose);
            pose.pushPose();
            pose.translate(0.0f, 0.0f, -(2.25f + out) / 16.0f);
            pose.rotate(Axis.XP.rotation(-swing(forward)));
            pose.scale(0.4f, 0.475f, 0.5f);
            this.submitCloth(pose, collector, light, clothes.tabard(), state.outlineColor);
            pose.popPose();
            pose.pushPose();
            pose.translate(0.0f, 0.0f, (2.25f + out) / 16.0f);
            pose.rotate(Axis.XP.rotation(swing(backward)));
            pose.rotate(Axis.YP.rotationDegrees(180.0f));
            pose.scale(0.4f, 0.475f, 0.5f);
            this.submitCloth(pose, collector, light, clothes.tabard(), state.outlineColor);
            pose.popPose();
            pose.popPose();
        }
        // die Kapuze (unter einem Helm nicht)
        if (clothes.hood() != null && state.headEquipment.isEmpty() && state.getRenderData(io.github.sirschrolli.kingdomsatwar.client.renderer.festival.RoyalCrownLayer.CROWN) == null) {
            int color = 0xFF000000 | clothes.hood().color();
            pose.pushPose();
            model.head.translateAndRotate(pose);
            collector.submitModel(this.hood, Unit.INSTANCE, pose, this.hood.renderType(HOOD_TEXTURE), light, OverlayTexture.NO_OVERLAY, color, null,
                    state.outlineColor);
            pose.popPose();
            if (!armored) {
                pose.pushPose();
                model.body.translateAndRotate(pose);
                collector.submitModel(this.collar, Unit.INSTANCE, pose, this.collar.renderType(HOOD_TEXTURE), light, OverlayTexture.NO_OVERLAY, color, null,
                        state.outlineColor);
                pose.popPose();
            }
        }
    }

    /** Wie weit die Bahn ausschwingt, damit das Bein nicht hindurchsticht (die Bahn hängt von den Schultern, das Bein von der Hüfte). */
    private static float swing(float legAngle) {
        float reach = 7.0f * Mth.sin(Math.min(legAngle, 1.2f)) + 0.6f;
        return Math.min(0.42f, (float) Math.asin(Math.min(1.0f, reach / 19.0f)) * (legAngle > 0.02f ? 1.0f : 0.0f));
    }

    /**
     * Ein Tuch wie ein Banner: erst das Tuch selbst (fest, es verdeckt, was dahinter liegt), darauf der Grund in seiner Farbe und
     * die Muster des Wappens (diese Schichten schreiben keine Tiefe – ohne das feste Tuch darunter verschwänden sie hinter dem
     * Hemd des Spielers).
     */
    private void submitCloth(PoseStack pose, SubmitNodeCollector collector, int light, Cloth cloth, int outline) {
        SpriteId fabric = Sheets.BANNER_BASE;
        collector.submitModel(this.flag, Unit.INSTANCE, pose, fabric.renderType(RenderTypes::entitySolid), light, OverlayTexture.NO_OVERLAY, -1,
                this.sprites.get(fabric), outline);
        SpriteId base = Sheets.BANNER_PATTERN_BASE;
        collector.order(1).submitModel(this.flag, Unit.INSTANCE, pose, base.renderType(RenderTypes::bannerPattern), light, OverlayTexture.NO_OVERLAY,
                0xFF000000 | cloth.color(), this.sprites.get(base), outline);
        var layers = cloth.patterns().layers();
        for (int i = 0; i < 16 && i < layers.size(); i++) {
            BannerPatternLayers.Layer layer = layers.get(i);
            SpriteId sprite = Sheets.getBannerSprite(layer.pattern());
            collector.order(i + 2).submitModel(this.flag, Unit.INSTANCE, pose, sprite.renderType(RenderTypes::bannerPattern), light,
                    OverlayTexture.NO_OVERLAY, layer.color().getTextureDiffuseColor(), this.sprites.get(sprite), outline);
        }
    }

    /** Für den Rucksack: Liegt etwas auf dem Rücken? (Dann bleibt der Umhang weg.) */
    static boolean backpack(AvatarRenderState state) {
        return state.getRenderData(BackpackLayer.BACK) != null;
    }
}
