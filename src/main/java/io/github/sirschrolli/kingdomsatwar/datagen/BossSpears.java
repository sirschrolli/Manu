package io.github.sirschrolli.kingdomsatwar.datagen;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.registry.AbyssBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.CreatorBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.DungeonSpoils;
import io.github.sirschrolli.kingdomsatwar.registry.ForgeBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.Knights;
import io.github.sirschrolli.kingdomsatwar.registry.SeaBlocks;
import io.github.sirschrolli.kingdomsatwar.registry.StarBlocks;
import java.util.List;
import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.ItemModelGenerators;
import net.minecraft.client.data.models.model.ItemModelUtils;
import net.minecraft.client.data.models.model.ModelLocationUtils;
import net.minecraft.client.data.models.model.ModelTemplates;
import net.minecraft.client.data.models.model.TextureMapping;
import net.minecraft.client.data.models.model.TextureSlot;
import net.minecraft.client.renderer.item.ClientItem;
import net.minecraft.client.renderer.item.properties.select.DisplayContext;
import net.minecraft.client.resources.model.UnbakedModel;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.client.model.generators.template.ExtendedModelTemplateBuilder;
import org.joml.Matrix3d;
import org.joml.Vector3d;

/**
 * Die Speere der großen Gegner (seit 1.0 Beta 17 neu gebaut, vorher glatte, einfarbige Stufen): der Speer des Schöpfers, Glutspeer,
 * Gezeitenspeer, Sternenlanze und Weltenspeer, dazu die beiden Wurfspeere. Im Inventar das Bild, in der Hand das 3D-Modell aus {@link SpearShapes} (erzeugt von
 * tools/boss_spears.py). Gehalten werden sie wie bisher: die vier Speere wie die von Minecraft ({@link SpearHold}: die Spitze oben links,
 * also um +45° um Z gelegt), der Speer des Schöpfers in fremder Hand aufrecht wie ein Wanderstab.
 */
final class BossSpears {
    private BossSpears() {}

    /** Wie die Speere von Minecraft liegt das Modell schräg im Bild, die Spitze oben links. */
    private static final float[] TILT = {0.0f, 0.0f, 45.0f};
    private static final float[] MIDDLE = {8.0f, 8.0f, 8.0f};

    static void register(BlockModelGenerators blocks, ItemModelGenerators items) {
        spear(items, ForgeBlocks.GLUT_SPEAR.get(), "glut_spear", SpearShapes.GLUT_SPEAR);
        spear(items, SeaBlocks.TIDE_SPEAR.get(), "tide_spear", SpearShapes.TIDE_SPEAR);
        spear(items, StarBlocks.STAR_LANCE.get(), "star_lance", SpearShapes.STAR_LANCE);
        spear(items, AbyssBlocks.WORLD_SPEAR.get(), "world_spear", SpearShapes.WORLD_SPEAR);
        scepter(items);
        embedded(blocks);
        thrown(items, Knights.JAVELIN.get(), "javelin", SpearShapes.JAVELIN);
        thrown(items, DungeonSpoils.FROST_SPEAR.get(), "frost_spear", SpearShapes.FROST_SPEAR);
    }

    /**
     * Die Wurfspeere: in der Hand wie die anderen Speere, beim Ausholen über der Schulter wie der Dreizack ({@link SpearHold#throwing}); im
     * Flug, am Boden, im Rahmen und im Regal liegt das Modell schräg wie sein Bild (die Spitze oben rechts).
     */
    private static void thrown(ItemModelGenerators items, Item item, String name, float[][] parts) {
        float lift = SpearHold.lift(parts);
        TextureMapping textures = textures("item/" + name + "_model", "item/" + name);
        ExtendedModelTemplateBuilder hand = SpearHold.hold(builder().guiLight(UnbakedModel.GuiLight.FRONT), parts);
        addParts(hand, parts, lift, MIDDLE, TILT);
        ExtendedModelTemplateBuilder throwing = SpearHold.throwing(builder().guiLight(UnbakedModel.GuiLight.FRONT), parts);
        addParts(throwing, parts, lift, MIDDLE, TILT);
        ExtendedModelTemplateBuilder lying = builder().parent(Identifier.withDefaultNamespace("item/handheld")).guiLight(UnbakedModel.GuiLight.FRONT);
        addParts(lying, parts, lift, MIDDLE, new float[] {-TILT[0], -TILT[1], -TILT[2]});
        var held = ItemModelUtils.conditional(ItemModelUtils.isUsingItem(),
                ItemModelUtils.plainModel(throwing.build().create(ModelLocationUtils.getModelLocation(item, "_throwing"), textures, items.modelOutput)),
                ItemModelUtils.plainModel(hand.build().create(ModelLocationUtils.getModelLocation(item, "_in_hand"), textures, items.modelOutput)));
        var solid = ItemModelUtils.plainModel(lying.build().create(ModelLocationUtils.getModelLocation(item, "_solid"), textures, items.modelOutput));
        var flat = ItemModelUtils.plainModel(items.createFlatItemModel(item, ModelTemplates.FLAT_ITEM));
        items.itemModelOutput.accept(item, ItemModelUtils.select(new DisplayContext(), held,
                ItemModelUtils.when(List.of(ItemDisplayContext.GUI), flat),
                ItemModelUtils.when(List.of(ItemDisplayContext.NONE, ItemDisplayContext.GROUND, ItemDisplayContext.FIXED, ItemDisplayContext.ON_SHELF,
                        ItemDisplayContext.HEAD), solid)), new ClientItem.Properties(true, false, 1.95f));
    }

    private static Material tex(String path) {
        return new Material(KingdomsAtWar.id(path));
    }

    private static ExtendedModelTemplateBuilder builder() {
        return ExtendedModelTemplateBuilder.builder().requiredTextureSlot(MonsterGearModels.MODEL).requiredTextureSlot(MonsterGearModels.MODEL_GLOW)
                .requiredTextureSlot(TextureSlot.PARTICLE);
    }

    private static TextureMapping textures(String model, String particle) {
        return new TextureMapping().put(MonsterGearModels.MODEL, tex(model)).put(MonsterGearModels.MODEL_GLOW, tex(model + "_glow"))
                .put(TextureSlot.PARTICLE, tex(particle));
    }

    /** Ein Speer, gehalten wie die Speere von Minecraft: auf die Mitte gesetzt und auf ihre Länge gebracht. */
    private static void spear(ItemModelGenerators items, Item item, String name, float[][] parts) {
        ExtendedModelTemplateBuilder hand = SpearHold.hold(builder().guiLight(UnbakedModel.GuiLight.FRONT), parts);
        addParts(hand, parts, SpearHold.lift(parts), MIDDLE, TILT);
        finish(items, item, name, hand, 1.95f);
    }

    private static void scepter(ItemModelGenerators items) {
        Item scepter = CreatorBlocks.CREATOR_SCEPTER.get();
        // in fremder Hand (seit 1.0 Beta 12) aufrecht wie ein Wanderstab, der Kopf oben – vorher steckte er der Figur im Gesicht
        ExtendedModelTemplateBuilder hand = builder().guiLight(UnbakedModel.GuiLight.FRONT)
                .transform(ItemDisplayContext.FIRST_PERSON_RIGHT_HAND, t -> t.rotation(0, -90, 25).translation(1.13f, 3.2f, 1.13f).scale(0.5f))
                .transform(ItemDisplayContext.FIRST_PERSON_LEFT_HAND, t -> t.rotation(0, 90, -25).translation(1.13f, 3.2f, 1.13f).scale(0.5f));
        MonsterGearModels.Held.CREATOR_SCEPTER.apply(hand);
        addParts(hand, SpearShapes.CREATOR_SCEPTER, 0.0f, MIDDLE, TILT);
        finish(items, scepter, "creator_scepter", hand, 1.6f);
    }

    private static void finish(ItemModelGenerators items, Item item, String name, ExtendedModelTemplateBuilder hand, float swap) {
        Identifier inHand = hand.build().create(ModelLocationUtils.getModelLocation(item, "_in_hand"), textures("item/" + name + "_model", "item/" + name),
                items.modelOutput);
        var flat = ItemModelUtils.plainModel(items.createFlatItemModel(item, ModelTemplates.FLAT_ITEM));
        items.itemModelOutput.accept(item, ItemModelGenerators.createFlatModelDispatch(flat, ItemModelUtils.plainModel(inHand)),
                new ClientItem.Properties(true, false, swap));
    }

    /** Der Gezeitenspeer im Hügel des Atolls: schräg nach hinten geneigt (sein Bild liegt dazu auch im Atlas der Blöcke). */
    private static void embedded(BlockModelGenerators blocks) {
        Block embedded = SeaBlocks.EMBEDDED_TIDE_SPEAR.get();
        ExtendedModelTemplateBuilder stuck = builder().parent(Identifier.withDefaultNamespace("block/block")).ambientOcclusion(false);
        addParts(stuck, SpearShapes.TIDE_SPEAR, 2.0f, new float[] {8, 0, 8}, new float[] {-22, 30, 12});
        Identifier model = stuck.build().create(embedded, textures("block/embedded_tide_spear", "block/embedded_tide_spear"), blocks.modelOutput);
        blocks.blockStateOutput.accept(BlockModelGenerators.createSimpleBlock(embedded, BlockModelGenerators.plainVariant(model)));
    }

    /**
     * Alle Teile eines Speers, um {@code lift} angehoben und als Ganzes um {@code origin} gedreht ({@code angles}: Grad um X, Y, Z, in dieser
     * Reihenfolge). Ein Quader kennt nur eine Drehung um einen Punkt: Die eigene Drehung des Teils und die des Ganzen werden zu einer
     * zusammengefasst, und der Drehpunkt wandert mit.
     */
    static void addParts(ExtendedModelTemplateBuilder builder, float[][] parts, float lift, float[] origin, float[] angles) {
        Matrix3d whole = rotation(angles[0], angles[1], angles[2]);
        Vector3d middle = new Vector3d(origin[0], origin[1], origin[2]);
        for (float[] p : parts) {
            boolean glow = p[18] > 0;
            Vector3d turned = new Matrix3d(whole).mul(rotation(p[19], p[20], p[21])).getEulerAnglesZYX(new Vector3d());
            Vector3d pivot = whole.transform(new Vector3d(p[22], p[23] + lift, p[24]).sub(middle)).add(middle);
            float dx = (float) (pivot.x - p[22]);
            float dy = (float) (pivot.y - p[23]);
            float dz = (float) (pivot.z - p[24]);
            builder.element(e -> {
                e.from(p[0] + dx, p[1] + dy, p[2] + dz).to(p[3] + dx, p[4] + dy, p[5] + dz);
                e.allFaces((direction, face) -> {
                    face.texture(glow ? MonsterGearModels.MODEL_GLOW : MonsterGearModels.MODEL);
                    int i = switch (direction.getAxis()) {
                        case Y -> 14;
                        case X -> 10;
                        case Z -> 6;
                    };
                    // vorn und hinten zeigt die Textur gleich herum (links im Bild = -x)
                    if (direction == Direction.NORTH) {
                        face.uvs(p[i + 2], p[i + 1], p[i], p[i + 3]);
                    } else {
                        face.uvs(p[i], p[i + 1], p[i + 2], p[i + 3]);
                    }
                });
                if (glow) {
                    e.lightEmission(15);
                }
                e.rotation(r -> r.origin((float) pivot.x, (float) pivot.y, (float) pivot.z)
                        .eulerXYZ(degrees(turned.x), degrees(turned.y), degrees(turned.z)));
            });
        }
    }

    /** Erst um X, dann um Y, zuletzt um Z – wie die Drehung eines Quaders im Modell. */
    private static Matrix3d rotation(float x, float y, float z) {
        return new Matrix3d().rotationZYX(Math.toRadians(z), Math.toRadians(y), Math.toRadians(x));
    }

    private static float degrees(double radians) {
        return Math.round(Math.toDegrees(radians) * 1000.0) / 1000.0f;
    }
}
