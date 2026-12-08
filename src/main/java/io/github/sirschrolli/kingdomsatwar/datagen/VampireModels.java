package io.github.sirschrolli.kingdomsatwar.datagen;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import io.github.sirschrolli.kingdomsatwar.vampire.CoffinBlock;
import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.MultiVariant;
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.client.data.models.blockstates.PropertyDispatch;
import net.minecraft.client.data.models.model.ItemModelUtils;
import net.minecraft.client.data.models.model.ModelTemplate;
import net.minecraft.client.data.models.model.TextureMapping;
import net.minecraft.client.data.models.model.TextureSlot;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.client.model.generators.template.ElementBuilder;
import net.neoforged.neoforge.client.model.generators.template.ExtendedModelTemplateBuilder;

/**
 * Modelle des Sargs (2.0): ein Sechskantsarg aus schwarzem Holz über zwei Blöcke, innen roter Samt und ein Seidenkissen,
 * Silbergriffe an den Seiten. Offen liegt der Deckel schräg verschoben über dem Fußende (wie eben beiseitegeschoben); ist
 * der Sarg belegt, liegt er geschlossen obenauf – mit erhabenem Mittelfeld und einem Rubin in Silber. Die Umrisse kommen
 * aus {@link CoffinBlock}; Blick nach Norden (das Kopfende liegt im Norden des Kopfblocks), gedreht über den Blockzustand.
 */
final class VampireModels {
    static final TextureSlot WOOD = TextureSlot.create("wood");
    static final TextureSlot RIM = TextureSlot.create("rim");
    static final TextureSlot VELVET = TextureSlot.create("velvet");
    static final TextureSlot SILK = TextureSlot.create("silk");
    static final TextureSlot LID = TextureSlot.create("lid");
    static final TextureSlot SILVER = TextureSlot.create("silver");
    static final TextureSlot RUBY = TextureSlot.create("ruby");

    /** So weit (Pixel) ist der offene Deckel zum Fußende hin verschoben, und so schräg (Grad) liegt er. */
    static final float OPEN_SHIFT = 7.0f;
    static final float OPEN_ANGLE = -10.0f;

    private VampireModels() {}

    private static ExtendedModelTemplateBuilder builder() {
        ExtendedModelTemplateBuilder b = ExtendedModelTemplateBuilder.builder()
                .parent(Identifier.withDefaultNamespace("block/block"))
                .requiredTextureSlot(TextureSlot.PARTICLE);
        for (TextureSlot slot : new TextureSlot[] {WOOD, RIM, VELVET, SILK, LID, SILVER, RUBY}) {
            b.requiredTextureSlot(slot);
        }
        return b;
    }

    /**
     * Ein Quader; die Seiten zeigen die Textur dort, wo der Quader im Block liegt (wie bei Vanilla), oben und unten
     * {@code top}, an den Seiten {@code side}. {@code dz}: Versatz in Blickrichtung (Fußteil im Gegenstandsmodell).
     */
    private static void box(ElementBuilder e, float x1, float y1, float z1, float x2, float y2, float z2, TextureSlot top, TextureSlot side) {
        box(e, x1, y1, z1, x2, y2, z2, direction -> direction.getAxis() == Direction.Axis.Y ? top : side);
    }

    private static void box(ElementBuilder e, float x1, float y1, float z1, float x2, float y2, float z2,
            java.util.function.Function<Direction, TextureSlot> texture) {
        float v1 = 16 - Math.min(16, y2);
        float v2 = Math.min(16, v1 + (y2 - y1));
        // die Textur wiederholt sich je Block: den Ausschnitt so legen, dass er ganz in einen Block passt
        float span = Math.min(16, z2 - z1);
        float m = ((z1 % 16) + 16) % 16;
        float zz1 = m + span > 16 ? 16 - span : m;
        float zz2 = zz1 + span;
        e.from(x1, y1, z1).to(x2, y2, z2).allFaces((direction, face) -> {
            switch (direction) {
                case DOWN -> face.uvs(x1, 16 - zz2, x2, 16 - zz1);
                case UP -> face.uvs(x1, zz1, x2, zz2);
                case NORTH -> face.uvs(16 - x2, v1, 16 - x1, v2);
                case SOUTH -> face.uvs(x1, v1, x2, v2);
                case WEST -> face.uvs(zz1, v1, zz2, v2);
                case EAST -> face.uvs(16 - zz2, v1, 16 - zz1, v2);
            }
            face.texture(texture.apply(direction));
        });
    }

    /** Der Sargkörper eines Teils: Boden (oben Samt), zwei Längswände, Stirnwand, Griffe; {@code dz} verschiebt alles. */
    private static void body(ExtendedModelTemplateBuilder b, boolean head, float dz) {
        float[][] segments = head ? CoffinBlock.HEAD_SEGMENTS : CoffinBlock.FOOT_SEGMENTS;
        float floor = CoffinBlock.FLOOR;
        float walls = CoffinBlock.WALLS;
        for (float[] s : segments) {
            float z0 = s[0] + dz, z1 = s[1] + dz, x0 = s[2], x1 = s[3];
            b.element(e -> box(e, x0, 0, z0, x1, floor, z1, VELVET, WOOD));               // Boden, oben Samt
            // Längswände: oben die polierte Kante, innen roter Samt
            b.element(e -> box(e, x0, floor, z0, x0 + 1, walls, z1, d -> d == Direction.UP ? RIM : d == Direction.EAST ? VELVET : WOOD));
            b.element(e -> box(e, x1 - 1, floor, z0, x1, walls, z1, d -> d == Direction.UP ? RIM : d == Direction.WEST ? VELVET : WOOD));
        }
        if (head) {
            float[] end = segments[0];
            b.element(e -> box(e, end[2] + 1, floor, dz, end[3] - 1, walls, dz + 1,
                    d -> d == Direction.UP ? RIM : d == Direction.SOUTH ? VELVET : WOOD));                         // Stirnwand am Kopfende
            b.element(e -> box(e, 4.5f, floor, dz + 1, 11.5f, floor + 2.2f, dz + 6, SILK, SILK));        // Seidenkissen
            b.element(e -> box(e, 0.5f, 5.5f, dz + 6, 1, 6.5f, dz + 10, SILVER, SILVER));                 // Silbergriffe
            b.element(e -> box(e, 15, 5.5f, dz + 6, 15.5f, 6.5f, dz + 10, SILVER, SILVER));
        } else {
            float[] end = segments[segments.length - 1];
            b.element(e -> box(e, end[2] + 1, floor, dz + 15, end[3] - 1, walls, dz + 16,
                    d -> d == Direction.UP ? RIM : d == Direction.NORTH ? VELVET : WOOD));                         // Stirnwand am Fußende
            b.element(e -> box(e, 2.5f, 5.5f, dz + 5, 3, 6.5f, dz + 9, SILVER, SILVER));
            b.element(e -> box(e, 13, 5.5f, dz + 5, 13.5f, 6.5f, dz + 9, SILVER, SILVER));
        }
    }

    /**
     * Der Deckel eines Teils (im Koordinatensystem dieses Teils, {@code dz} = Lage des Kopfteils): die Abschnitte mit dem
     * erhabenen Mittelfeld, beim Kopfteil der Rubin. Offen ist alles um denselben Punkt gedreht und verschoben.
     */
    private static void lid(ExtendedModelTemplateBuilder b, boolean head, float dz, boolean open) {
        float[][] segments = head ? CoffinBlock.HEAD_SEGMENTS : CoffinBlock.FOOT_SEGMENTS;
        float shift = open ? OPEN_SHIFT : 0.0f;
        float y0 = CoffinBlock.WALLS, y1 = CoffinBlock.LID;
        // Drehpunkt: die Mitte des Sargs (die Fuge zwischen Kopf- und Fußteil)
        float pivotZ = head ? 16 + dz : dz;
        for (float[] s : segments) {
            float z0 = s[0] + dz + shift, z1 = s[1] + dz + shift, x0 = s[2], x1 = s[3];
            b.element(e -> rotated(box2(e, x0, y0, z0, x1, y1, z1, LID, WOOD), open, pivotZ));
            // erhabenes Mittelfeld: zwei Pixel eingerückt, an den Stirnseiten auch
            float pz0 = head && s == segments[0] ? z0 + 2 : z0;
            float pz1 = !head && s == segments[segments.length - 1] ? z1 - 2 : z1;
            b.element(e -> rotated(box2(e, x0 + 2, y1, pz0, x1 - 2, y1 + 0.75f, pz1, LID, RIM), open, pivotZ));
        }
        if (head) {
            float z = dz + shift;
            b.element(e -> rotated(box2(e, 6.5f, y1 + 0.75f, z + 6, 9.5f, y1 + 1.0f, z + 10, SILVER, SILVER), open, pivotZ));
            b.element(e -> rotated(box2(e, 7.25f, y1 + 1.0f, z + 6.75f, 8.75f, y1 + 1.5f, z + 9.25f, RUBY, RUBY), open, pivotZ));
        }
    }

    private static ElementBuilder box2(ElementBuilder e, float x1, float y1, float z1, float x2, float y2, float z2, TextureSlot top, TextureSlot side) {
        box(e, x1, y1, z1, x2, y2, z2, top, side);
        return e;
    }

    private static void rotated(ElementBuilder e, boolean open, float pivotZ) {
        if (open) {
            e.rotation(r -> r.origin(8, CoffinBlock.WALLS, pivotZ).singleAxis(Direction.Axis.Y, OPEN_ANGLE));
        }
    }

    static ModelTemplate part(boolean head, boolean closed) {
        ExtendedModelTemplateBuilder b = builder();
        body(b, head, 0);
        lid(b, head, 0, !closed);
        return b.build();
    }

    /** Der ganze Sarg geschlossen für das Inventar (in der Mitte des Gegenstandsraums). */
    static ModelTemplate item() {
        ExtendedModelTemplateBuilder b = builder()
                .transform(ItemDisplayContext.GUI, t -> t.rotation(30, 135, 0).translation(0, 1.5f, 0).scale(0.5f))
                .transform(ItemDisplayContext.FIXED, t -> t.rotation(90, 0, 0).translation(0, 0, -4).scale(0.5f))
                .transform(ItemDisplayContext.GROUND, t -> t.translation(0, 2, 0).scale(0.25f))
                .transform(ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, t -> t.rotation(75, 45, 0).translation(0, 2.5f, 0).scale(0.25f))
                .transform(ItemDisplayContext.THIRD_PERSON_LEFT_HAND, t -> t.rotation(75, 45, 0).translation(0, 2.5f, 0).scale(0.25f))
                .transform(ItemDisplayContext.FIRST_PERSON_RIGHT_HAND, t -> t.rotation(0, 45, 0).translation(0, 1, 0).scale(0.3f))
                .transform(ItemDisplayContext.FIRST_PERSON_LEFT_HAND, t -> t.rotation(0, 225, 0).translation(0, 1, 0).scale(0.3f));
        body(b, true, -8);
        body(b, false, 8);
        lid(b, true, -8, false);
        lid(b, false, 8, false);
        return b.build();
    }

    static void register(BlockModelGenerators blocks) {
        Block coffin = ModBlocks.COFFIN.get();
        Material wood = tex("coffin_wood");
        TextureMapping mapping = new TextureMapping().put(WOOD, wood).put(RIM, tex("coffin_rim")).put(VELVET, tex("coffin_velvet"))
                .put(SILK, tex("coffin_silk")).put(LID, tex("coffin_lid")).put(SILVER, tex("coffin_silver")).put(RUBY, tex("coffin_ruby"))
                .put(TextureSlot.PARTICLE, wood);
        MultiVariant head = BlockModelGenerators.plainVariant(part(true, false).createWithSuffix(coffin, "_head", mapping, blocks.modelOutput));
        MultiVariant foot = BlockModelGenerators.plainVariant(part(false, false).createWithSuffix(coffin, "_foot", mapping, blocks.modelOutput));
        MultiVariant headClosed = BlockModelGenerators.plainVariant(part(true, true).createWithSuffix(coffin, "_head_closed", mapping, blocks.modelOutput));
        MultiVariant footClosed = BlockModelGenerators.plainVariant(part(false, true).createWithSuffix(coffin, "_foot_closed", mapping, blocks.modelOutput));
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(coffin)
                .with(PropertyDispatch.initial(BlockStateProperties.BED_PART, BlockStateProperties.OCCUPIED)
                        .select(BedPart.HEAD, false, head)
                        .select(BedPart.FOOT, false, foot)
                        .select(BedPart.HEAD, true, headClosed)
                        .select(BedPart.FOOT, true, footClosed))
                .with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
        Identifier item = item().createWithSuffix(coffin, "_item", mapping, blocks.modelOutput);
        blocks.itemModelOutput.accept(coffin.asItem(), ItemModelUtils.plainModel(item));
    }

    private static Material tex(String name) {
        return new Material(KingdomsAtWar.id("block/" + name));
    }
}
