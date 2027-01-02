package io.github.sirschrolli.kingdomsatwar.client.renderer.knight;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.util.Mth;

/**
 * Die Stechpuppe (seit 2.5.2): gekreuzte Füße mit vier Streben, ein Pfosten, oben die Nabe mit dem Querbalken – links der Schild,
 * rechts an einem Strick der Sandsack. Der Balken dreht sich um den Pfosten; kreist er schnell, fliegt der Sandsack nach außen und
 * schleift hinterher. Nach einem Stoß zittert der Pfosten nach. Bild: tools/lance_textures.py (128 × 64).
 */
public class QuintainModel extends Model<QuintainRenderer.State> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(KingdomsAtWar.id("quintain"), "main");

    private final ModelPart post;
    private final ModelPart head;
    private final ModelPart swing;

    public QuintainModel(ModelPart root) {
        super(root, RenderTypes::entityCutout);
        this.post = root.getChild("post");
        this.head = this.post.getChild("head");
        this.swing = this.head.getChild("swing");
    }

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        // die Füße: zwei gekreuzte Bohlen am Boden (die zweite eine Spur tiefer, damit sich die Oberseiten nicht schneiden)
        PartDefinition feet = root.addOrReplaceChild("feet", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-9.0f, -2.0f, -1.5f, 18.0f, 2.0f, 3.0f)
                .texOffs(0, 5).addBox(-1.5f, -1.98f, -9.0f, 3.0f, 1.98f, 18.0f), PartPose.offset(0.0f, 24.0f, 0.0f));
        // vier Streben von den Füßen schräg an den Pfosten
        CubeListBuilder brace = CubeListBuilder.create().texOffs(74, 18).addBox(-0.75f, -9.0f, -0.75f, 1.5f, 9.0f, 1.5f);
        feet.addOrReplaceChild("brace_east", brace, PartPose.offsetAndRotation(6.0f, -2.0f, 0.0f, 0.0f, 0.0f, -0.61f));
        feet.addOrReplaceChild("brace_west", brace, PartPose.offsetAndRotation(-6.0f, -2.0f, 0.0f, 0.0f, 0.0f, 0.61f));
        feet.addOrReplaceChild("brace_south", brace, PartPose.offsetAndRotation(0.0f, -2.0f, 6.0f, 0.61f, 0.0f, 0.0f));
        feet.addOrReplaceChild("brace_north", brace, PartPose.offsetAndRotation(0.0f, -2.0f, -6.0f, -0.61f, 0.0f, 0.0f));
        // der Pfosten, zweieinhalb Blöcke hoch
        PartDefinition post = root.addOrReplaceChild("post", CubeListBuilder.create().texOffs(44, 0)
                .addBox(-1.5f, -38.0f, -1.5f, 3.0f, 38.0f, 3.0f), PartPose.offset(0.0f, 22.0f, 0.0f));
        // oben: Nabe und Querbalken (drehbar)
        PartDefinition head = post.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(58, 18).addBox(-2.0f, -4.0f, -2.0f, 4.0f, 4.0f, 4.0f)
                .texOffs(58, 0).addBox(-13.0f, -3.5f, -1.0f, 26.0f, 2.0f, 2.0f), PartPose.offset(0.0f, -38.0f, 0.0f));
        // links der Schild, dem Reiter zugewandt
        head.addOrReplaceChild("shield", CubeListBuilder.create().texOffs(58, 4)
                .addBox(-5.0f, 0.0f, -0.5f, 10.0f, 13.0f, 1.0f), PartPose.offset(-9.0f, -1.5f, 0.0f));
        // rechts der Sandsack am Strick (mit Knoten)
        head.addOrReplaceChild("swing", CubeListBuilder.create()
                .texOffs(104, 4).addBox(-0.5f, 0.0f, -0.5f, 1.0f, 4.0f, 1.0f)
                .texOffs(108, 4).addBox(-1.5f, 4.0f, -1.5f, 3.0f, 1.5f, 3.0f)
                .texOffs(80, 4).addBox(-3.0f, 5.5f, -3.0f, 6.0f, 8.0f, 6.0f), PartPose.offset(11.5f, -1.5f, 0.0f));
        return LayerDefinition.create(mesh, 128, 64);
    }

    @Override
    public void setupAnim(QuintainRenderer.State state) {
        super.setupAnim(state);
        // (so herum wie QuintainEntity#shieldOffset: Spieler-Drehwinkel, Schild in Ruhe rechts der Puppe)
        this.head.yRot = state.spin * Mth.DEG_TO_RAD;
        // kreist der Balken, fliegt der Sandsack nach außen und schleift ein wenig hinterher
        float speed = state.spinSpeed;
        float out = Math.min(70.0f, speed * speed * 0.06f);
        this.swing.zRot = -out * Mth.DEG_TO_RAD;
        this.swing.xRot = Mth.clamp(speed * 0.6f, -25.0f, 25.0f) * Mth.DEG_TO_RAD;
        // nach einem Stoß zittert der Pfosten nach
        float t = state.sinceStrike;
        float shake = t < 30.0f ? Mth.sin(t * 1.3f) * (float) Math.exp(-t / 7.0f) * 2.5f : 0.0f;
        this.post.zRot = shake * Mth.DEG_TO_RAD;
        this.post.xRot = shake * 0.4f * Mth.DEG_TO_RAD;
    }
}
