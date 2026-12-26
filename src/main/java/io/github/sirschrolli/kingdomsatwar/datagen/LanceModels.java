package io.github.sirschrolli.kingdomsatwar.datagen;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.registry.Knights;
import java.util.List;
import net.minecraft.client.color.item.Dye;
import net.minecraft.client.data.models.ItemModelGenerators;
import net.minecraft.client.data.models.model.ItemModelUtils;
import net.minecraft.client.data.models.model.ModelLocationUtils;
import net.minecraft.client.data.models.model.ModelTemplates;
import net.minecraft.client.data.models.model.TextureMapping;
import net.minecraft.client.data.models.model.TextureSlot;
import net.minecraft.client.renderer.item.ClientItem;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.renderer.item.properties.select.DisplayContext;
import net.minecraft.client.resources.model.UnbakedModel;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.neoforged.neoforge.client.model.generators.template.ExtendedModelTemplateBuilder;

/**
 * Die Ritterlanze (2.5.2) in der Hand: ein 3D-Modell, gut anderthalbmal so lang wie ein Speer und hinter der Brechscheibe gegriffen
 * – ein Fünftel hinter, vier Fünftel vor der Hand. Von hinten nach vorn: eiserne Kappe, Schaft, Lederwicklung, Eisenring, die
 * Brechscheibe als achteckiger Trichter in drei Stufen, der Schaft aus Eschenholz in drei Stufen schlanker, die Tülle und die
 * Spitze. Gefärbt läuft eine Spirale in der Farbe um den Schaft, und unter der Spitze weht ein Wimpel mit Schwalbenschwanz – immer
 * auf der Seite, die gerade unten ist (aus eigener Sicht und von außen, ruhend und eingelegt, rechte und linke Hand:
 * tools/lance_dirs.py und tools/opt_tp2.py). Im Inventar, am Boden und im Rahmen das Bild.
 */
final class LanceModels {
    private LanceModels() {}

    static final TextureSlot LANCE = TextureSlot.create("lance");
    static final TextureSlot PAINT = TextureSlot.create("paint");

    /** Höhe (y im Modell) des Griffs: nach der Drehung um 45° liegt er dort, wo die Speere von Minecraft gegriffen werden (9,5 | 6,5). */
    private static final float GRIP = 5.88f;
    /** Länge einer Windung der Spirale (das Bild der Spirale hat genau fünf auf 16). */
    private static final float PITCH = 3.2f;

    /**
     * Die Teile längs der Lanze: {von, bis (relativ zum Griff), halbe Breite, Seiten u0, v0, u1, v1, Stirn u0, v0, u1, v1,
     * achteckig (1) oder vierkant (0), bemalt (1: hier läuft die Spirale)}.
     */
    private static final float[][] PARTS = {
            {-6.0f, -5.2f, 0.64f, 2, 4, 3.5f, 4.8f, 2, 4, 3.5f, 5.5f, 0, 0},              // eiserne Kappe
            {-5.2f, -1.6f, 0.56f, 0, 0, 2, 3.6f, 12, 0, 13.5f, 1.5f, 0, 1},               // Schaft hinten
            {-1.6f, 1.3f, 0.47f, 2, 0, 3.5f, 2.9f, 2, 0, 3.5f, 1.25f, 0, 0},              // Lederwicklung
            {1.3f, 1.6f, 0.6f, 2, 5.6f, 3.5f, 5.9f, 2, 4, 3.5f, 5.5f, 0, 0},               // Eisenring
            {1.6f, 2.15f, 2.1f, 4.5f, 0, 8.7f, 0.55f, 4.5f, 1.5f, 8.7f, 5.7f, 1, 0},       // Brechscheibe, drei Stufen
            {2.15f, 2.75f, 1.55f, 5.05f, 0, 8.15f, 0.6f, 5.05f, 2.05f, 8.15f, 5.15f, 1, 0},
            {2.75f, 3.3f, 1.0f, 5.6f, 0, 7.6f, 0.55f, 5.6f, 2.6f, 7.6f, 4.6f, 1, 0},
            {3.3f, 10.5f, 0.6f, 0, 0, 2, 7.2f, 12, 0, 13.2f, 1.2f, 0, 1},                 // Schaft in drei Stufen
            {10.5f, 17.5f, 0.51f, 0, 7.2f, 2, 14.2f, 12, 0, 13.0f, 1.0f, 0, 1},
            {17.5f, 22.0f, 0.42f, 0, 1, 2, 5.5f, 12, 0, 12.8f, 0.8f, 0, 1},
            {22.0f, 22.7f, 0.48f, 2, 4, 3.5f, 4.7f, 2, 4, 3.5f, 5.3f, 0, 0},              // Tülle
            {22.7f, 23.9f, 0.5f, 10, 2.1f, 11.2f, 3.3f, 10, 2.1f, 11.2f, 3.3f, 0, 0},     // Spitze in vier Stufen
            {23.9f, 24.9f, 0.35f, 10.2f, 1.1f, 11, 2.1f, 10.2f, 1.1f, 11, 1.9f, 0, 0},
            {24.9f, 25.6f, 0.21f, 10.35f, 0.4f, 10.85f, 1.1f, 10.35f, 0.4f, 10.85f, 0.9f, 0, 0},
            {25.6f, 26.0f, 0.1f, 10.5f, 0, 10.7f, 0.4f, 10.5f, 0, 10.7f, 0.2f, 0, 0},
    };

    /** Der Wimpel: längs der Lanze von ... bis (relativ zum Griff) und vom Schaft nach außen von ... bis. */
    private static final float PENNANT_FROM = 11.0f;
    private static final float PENNANT_TO = 21.5f;
    private static final float PENNANT_IN = 0.42f;
    private static final float PENNANT_OUT = 4.0f;

    /** Nach welcher Seite (im Modell, vor dem Kippen um 45°) der Wimpel weht. */
    enum Side {
        Z_NEG, Z_POS, X_NEG, X_POS
    }

    static void register(ItemModelGenerators items) {
        Item lance = Knights.KNIGHT_LANCE.get();
        TextureMapping textures = new TextureMapping()
                .put(LANCE, tex("item/knight_lance_model"))
                .put(PAINT, tex("item/knight_lance_paint"))
                .put(TextureSlot.PARTICLE, tex("item/knight_lance"));
        ItemModel.Unbaked plain = ItemModelUtils.plainModel(model(false, null, false).build()
                .create(ModelLocationUtils.getModelLocation(lance, "_in_hand"), textures, items.modelOutput));
        ItemModel.Unbaked plainLowered = ItemModelUtils.plainModel(model(false, null, true).build()
                .create(ModelLocationUtils.getModelLocation(lance, "_lowered"), textures, items.modelOutput));
        ItemModel.Unbaked zn = dyed(items, lance, textures, Side.Z_NEG, false);
        ItemModel.Unbaked zp = dyed(items, lance, textures, Side.Z_POS, false);
        ItemModel.Unbaked xn = dyed(items, lance, textures, Side.X_NEG, false);
        ItemModel.Unbaked loweredZn = dyed(items, lance, textures, Side.Z_NEG, true);
        ItemModel.Unbaked loweredZp = dyed(items, lance, textures, Side.Z_POS, true);
        ItemModel.Unbaked loweredXp = dyed(items, lance, textures, Side.X_POS, true);
        ItemModel.Unbaked held = using(plainLowered, plain);
        // im Inventar: das Bild, gefärbt mit Wimpel als zweiter Ebene
        ItemModel.Unbaked flatPlain = ItemModelUtils.plainModel(items.createFlatItemModel(lance, ModelTemplates.FLAT_ITEM));
        Identifier flatDyedModel = ModelTemplates.TWO_LAYERED_ITEM.create(ModelLocationUtils.getModelLocation(lance, "_pennant"),
                TextureMapping.layered(tex("item/knight_lance"), tex("item/knight_lance_pennant")), items.modelOutput);
        ItemModel.Unbaked flat = ItemModelUtils.conditional(ItemModelUtils.hasComponent(DataComponents.DYED_COLOR),
                ItemModelUtils.tintedModel(flatDyedModel, ItemModelUtils.constantTint(-1), new Dye(0xFFFFFF)), flatPlain);
        // in der Hand: ruhend und eingelegt je ein Modell (von außen ruht sie aufrecht und liegt eingelegt leicht nach außen und
        // angehoben); der Wimpel immer auf der Seite, die unten ist (ruhend aus eigener Sicht zur Mitte des Bilds)
        items.itemModelOutput.accept(lance, ItemModelUtils.select(new DisplayContext(), dyedOr(zn, plain),
                ItemModelUtils.when(List.of(ItemDisplayContext.GUI, ItemDisplayContext.GROUND, ItemDisplayContext.FIXED,
                        ItemDisplayContext.ON_SHELF), flat),
                ItemModelUtils.when(ItemDisplayContext.FIRST_PERSON_RIGHT_HAND, dyedOr(using(loweredZp, zn), held)),
                ItemModelUtils.when(ItemDisplayContext.FIRST_PERSON_LEFT_HAND, dyedOr(using(loweredZn, zp), held)),
                ItemModelUtils.when(ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, dyedOr(using(loweredXp, zn), held)),
                ItemModelUtils.when(ItemDisplayContext.THIRD_PERSON_LEFT_HAND, dyedOr(using(loweredZn, xn), held))),
                new ClientItem.Properties(true, false, 1.95f));
    }

    private static ItemModel.Unbaked using(ItemModel.Unbaked lowered, ItemModel.Unbaked resting) {
        return ItemModelUtils.conditional(ItemModelUtils.isUsingItem(), lowered, resting);
    }

    private static ItemModel.Unbaked dyedOr(ItemModel.Unbaked dyed, ItemModel.Unbaked plain) {
        return ItemModelUtils.conditional(ItemModelUtils.hasComponent(DataComponents.DYED_COLOR), dyed, plain);
    }

    private static ItemModel.Unbaked dyed(ItemModelGenerators items, Item lance, TextureMapping textures, Side side, boolean lowered) {
        String suffix = (lowered ? "_lowered" : "_in_hand") + switch (side) {
            case Z_NEG -> "_pennant_zn";
            case Z_POS -> "_pennant_zp";
            case X_NEG -> "_pennant_xn";
            case X_POS -> "_pennant_xp";
        };
        Identifier id = model(true, side, lowered).build().create(ModelLocationUtils.getModelLocation(lance, suffix), textures, items.modelOutput);
        return ItemModelUtils.tintedModel(id, new Dye(0xFFFFFF));
    }

    private static Material tex(String path) {
        return new Material(KingdomsAtWar.id(path));
    }

    /**
     * Das Modell. Aus eigener Sicht gehalten wie die Speere von Minecraft (nicht flachgedrückt – die Lanze ist rund). Von außen
     * ruhend (der Arm wie bei jedem Gegenstand) aufrecht neben dem Kopf, ein wenig nach außen geneigt, und eingelegt (der Arm wie
     * beim Speer) um 10° nach außen und 16° angehoben – auf den Schild der Stechpuppe zur Rechten, und so, dass man sie auch von
     * hinten über der Schulter sieht (flacher verschwände sie hinter dem erhobenen Arm). Die Drehungen hält der Griff in der Hand fest (gerechnet mit tools/opt_tp2.py); für die linke
     * Hand gespiegelt.
     */
    private static ExtendedModelTemplateBuilder model(boolean painted, Side side, boolean lowered) {
        ExtendedModelTemplateBuilder b = ExtendedModelTemplateBuilder.builder()
                .requiredTextureSlot(LANCE).requiredTextureSlot(PAINT).requiredTextureSlot(TextureSlot.PARTICLE)
                .guiLight(UnbakedModel.GuiLight.FRONT)
                .transform(ItemDisplayContext.FIRST_PERSON_RIGHT_HAND, t -> t.rotation(-20, 90, -35).translation(3.13f, 2.0f, 0.13f).scale(1.36f))
                .transform(ItemDisplayContext.FIRST_PERSON_LEFT_HAND, t -> t.rotation(-20, -90, 35).translation(3.13f, 2.0f, 0.13f).scale(1.36f));
        if (lowered) {
            b.transform(ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, t -> t.rotation(15.7f, -1.1f, -33.3f).translation(-0.73f, 1.8f, 2.94f).scale(1.7f))
                    .transform(ItemDisplayContext.THIRD_PERSON_LEFT_HAND, t -> t.rotation(111.0f, -78.3f, 140.4f).translation(-0.73f, 1.8f, 2.94f).scale(1.7f));
        } else {
            b.transform(ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, t -> t.rotation(-131.5f, -118.6f, 114.1f).translation(0.62f, -0.22f, 5.27f).scale(1.7f))
                    .transform(ItemDisplayContext.THIRD_PERSON_LEFT_HAND, t -> t.rotation(72.0f, 27.9f, 29.8f).translation(0.84f, -0.11f, 5.17f).scale(1.7f));
        }
        for (float[] p : PARTS) {
            part(b, p, 0.0f);
            if (p[11] > 0) {
                part(b, p, 45.0f);
            }
            if (painted && p[12] > 0) {
                paint(b, p[0], p[1], p[2] + 0.035f);
            }
        }
        if (painted) {
            pennant(b, side);
        }
        return b;
    }

    private static float y(float r) {
        return GRIP + r;
    }

    /** Ein Teil längs der Lanze: vierkant um die Achse, gegebenenfalls um {@code spin} um die Achse gedreht, dann gekippt. */
    private static void part(ExtendedModelTemplateBuilder b, float[] p, float spin) {
        float h = p[2];
        b.element(e -> {
            e.from(8 - h, y(p[0]), 8 - h).to(8 + h, y(p[1]), 8 + h);
            e.allFaces((direction, face) -> {
                face.texture(LANCE);
                if (direction.getAxis() == Direction.Axis.Y) {
                    face.uvs(p[7], p[8], p[9], p[10]);
                } else {
                    face.uvs(p[3], p[4], p[5], p[6]);
                }
            });
            e.rotation(r -> r.origin(8, 8, 8).eulerXYZ(0, spin, 45));
        });
    }

    /**
     * Die Spirale um ein Stück Schaft: ein Hauch über dem Holz, je Seite eine Spalte des Bilds (die Streifen um eine Viertelwindung
     * versetzt), längs so angesetzt, dass die Windungen über die Stöße der Stücke hinweg weiterlaufen.
     */
    private static void paint(ExtendedModelTemplateBuilder b, float r0, float r1, float h) {
        float v0 = ((r0 % PITCH) + PITCH) % PITCH;
        float v1 = v0 + (r1 - r0);
        b.element(e -> {
            e.from(8 - h, y(r0), 8 - h).to(8 + h, y(r1), 8 + h);
            for (Direction d : Direction.values()) {
                e.face(d, face -> {
                    face.texture(PAINT).tintindex(0);
                    int column = switch (d) {
                        case NORTH -> 0;
                        case EAST -> 1;
                        case SOUTH -> 2;
                        case WEST -> 3;
                        default -> -1;
                    };
                    if (column < 0) {
                        face.uvs(15, 15, 16, 16);
                    } else {
                        // das Bild ist oben (v = 0) dort, wo die Lanze vorn ist: v läuft gegen y
                        face.uvs(column, 16 - v1, column + 1, 16 - v0);
                    }
                });
            }
            e.rotation(r -> r.origin(8, 8, 8).eulerXYZ(0, 0, 45));
        });
    }

    /**
     * Der Wimpel: eine dünne Fläche längs des Schafts, vom Schaft nach außen ({@code side}); das Bild (Schwalbenschwanz) liegt mit
     * der Kante am Schaft links (u = 4) und der Spitze der Lanze oben (v = 0). Auf beiden Seiten so aufgelegt, dass die Kante am
     * Schaft am Schaft liegt.
     */
    private static void pennant(ExtendedModelTemplateBuilder b, Side side) {
        float lo = y(PENNANT_FROM);
        float hi = y(PENNANT_TO);
        float thin = 0.04f;
        float near = 4.0f;
        float far = near + (PENNANT_OUT - PENNANT_IN);
        b.element(e -> {
            switch (side) {
                case Z_NEG -> e.from(8 - thin, lo, 8 - PENNANT_OUT).to(8 + thin, hi, 8 - PENNANT_IN);
                case Z_POS -> e.from(8 - thin, lo, 8 + PENNANT_IN).to(8 + thin, hi, 8 + PENNANT_OUT);
                case X_NEG -> e.from(8 - PENNANT_OUT, lo, 8 - thin).to(8 - PENNANT_IN, hi, 8 + thin);
                case X_POS -> e.from(8 + PENNANT_IN, lo, 8 - thin).to(8 + PENNANT_OUT, hi, 8 + thin);
            }
            for (Direction d : Direction.values()) {
                e.face(d, face -> {
                    face.texture(PAINT).tintindex(0);
                    // die großen Flächen: links im Bild das, was links auf der Fläche liegt (von außen gesehen)
                    Boolean nearLeft = switch (side) {
                        case Z_NEG -> d == Direction.WEST ? Boolean.FALSE : d == Direction.EAST ? Boolean.TRUE : null;
                        case Z_POS -> d == Direction.WEST ? Boolean.TRUE : d == Direction.EAST ? Boolean.FALSE : null;
                        case X_NEG -> d == Direction.SOUTH ? Boolean.FALSE : d == Direction.NORTH ? Boolean.TRUE : null;
                        case X_POS -> d == Direction.SOUTH ? Boolean.TRUE : d == Direction.NORTH ? Boolean.FALSE : null;
                    };
                    if (nearLeft == null) {
                        face.uvs(15, 15, 16, 16);
                    } else if (nearLeft) {
                        face.uvs(near, 0, far, PENNANT_TO - PENNANT_FROM);
                    } else {
                        face.uvs(far, 0, near, PENNANT_TO - PENNANT_FROM);
                    }
                });
            }
            e.rotation(r -> r.origin(8, 8, 8).eulerXYZ(0, 0, 45));
        });
    }
}
