package io.github.sirschrolli.kingdomsatwar.datagen;

import static io.github.sirschrolli.kingdomsatwar.datagen.BreweryModels.all;
import static io.github.sirschrolli.kingdomsatwar.datagen.BreweryModels.box;
import static io.github.sirschrolli.kingdomsatwar.datagen.BreweryModels.builder;
import static io.github.sirschrolli.kingdomsatwar.datagen.BreweryModels.fit;
import static io.github.sirschrolli.kingdomsatwar.datagen.BreweryModels.tex;

import io.github.sirschrolli.kingdomsatwar.registry.Trapping;
import io.github.sirschrolli.kingdomsatwar.trapping.AnimalTrapBlock;
import io.github.sirschrolli.kingdomsatwar.trapping.AnimalTrapBlock.Bait;
import io.github.sirschrolli.kingdomsatwar.trapping.PeltRugBlock;
import io.github.sirschrolli.kingdomsatwar.trapping.Prey;
import io.github.sirschrolli.kingdomsatwar.trapping.SnareBlock;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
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
import net.neoforged.neoforge.client.model.generators.template.ExtendedModelTemplateBuilder;

/**
 * Modelle des Fallenstellers (3.7.6), alle mit Blick nach Norden und über den Blockzustand gedreht:
 * <ul>
 * <li><b>Schlinge</b> – ein Pflock aus Fichte mit einem Knoten aus Schnur, daran hängt die offene Schlaufe eine Handbreit über dem Boden;
 * hat sie einen Hasen gefangen, sitzt er darin, die Schlaufe straff um den Hals.</li>
 * <li><b>Kastenfalle</b> – ein länglicher Kasten aus Fichtenbrettern mit einem langen Fenster aus Drahtgitter in jeder Seitenwand, vorn
 * zwei hohe Führungspfosten mit einem Querholz; die Falltür (Gitter in einem Holzrahmen) ist offen zwischen den Pfosten hochgezogen –
 * darunter der Eingang – und fällt zu, wenn ein Tier auf das Trittbrett hinten tritt. Darauf liegt der Köder (Karotte mit Kraut oder
 * Beeren auf einem Blatt); hinter der geschlossenen Tür sitzt der Fang. Auf dem Dach ein Tragegriff aus Eisen.</li>
 * <li><b>Der Fang</b> – ein sitzender Hase (lange Ohren, in der Falle angelegt, weiße Blume) oder ein liegender Fuchs mit erhobenem
 * Kopf (helle Brust und Schwanzspitze, beim Rotfuchs und Silberfuchs dunkle Pfoten, beim Wüstenfuchs riesige Ohren), aus Quadern
 * gebaut.</li>
 * <li><b>Fellteppich</b> – ein ausgebreitetes Fell auf Leder, flach auf dem Boden.</li>
 * </ul>
 */
final class TrappingModels {
    static final TextureSlot STAKE = TextureSlot.create("stake");
    static final TextureSlot CORD = TextureSlot.create("cord");
    static final TextureSlot LOOP = TextureSlot.create("loop");
    static final TextureSlot WOOD = TextureSlot.create("wood");
    static final TextureSlot POST = TextureSlot.create("post");
    static final TextureSlot MESH = TextureSlot.create("mesh");
    static final TextureSlot IRON = TextureSlot.create("iron");
    static final TextureSlot BOARD = TextureSlot.create("board");
    static final TextureSlot CARROT = TextureSlot.create("carrot");
    static final TextureSlot GREEN = TextureSlot.create("green");
    static final TextureSlot BERRY = TextureSlot.create("berry");
    static final TextureSlot FUR = TextureSlot.create("fur");
    static final TextureSlot LIGHT = TextureSlot.create("light");
    static final TextureSlot DARK = TextureSlot.create("dark");
    static final TextureSlot EAR = TextureSlot.create("ear");
    static final TextureSlot LEGS = TextureSlot.create("legs");
    static final TextureSlot RUG = TextureSlot.create("rug");

    /** Höhe von Dach (Unterkante) und Boden (Oberkante) der Kastenfalle. */
    static final float ROOF = 9.0f;
    static final float FLOOR = 1.0f;
    /** Das Fenster in den Seitenwänden: von … bis. */
    static final float WINDOW_LOW = 4.5f;
    static final float WINDOW_HIGH = 7.0f;
    /** Die Falltür: so hoch; offen ist sie so weit hochgezogen (Unterkante); die Führungspfosten reichen so hoch. */
    static final float DOOR = 8.0f;
    static final float DOOR_OPEN = 7.5f;
    static final float RAILS = 16.0f;

    private TrappingModels() {}

    private static final TextureSlot[] PREY_SLOTS = {FUR, LIGHT, DARK, EAR, LEGS};

    // =====================================================================================
    // Hilfen
    // =====================================================================================

    /** Ein Quader, um {@code dy}, {@code dz} verschoben. */
    private static void el(ExtendedModelTemplateBuilder b, float x1, float y1, float z1, float x2, float y2, float z2, float dy, float dz,
            Function<Direction, TextureSlot> texture) {
        b.element(e -> box(e, x1, y1 + dy, z1 + dz, x2, y2 + dy, z2 + dz, texture));
    }

    /** Ein gedrehter Quader (um {@code dy}, {@code dz} verschoben, auch der Drehpunkt). */
    private static void turned(ExtendedModelTemplateBuilder b, float x1, float y1, float z1, float x2, float y2, float z2, float dy, float dz,
            Function<Direction, TextureSlot> texture, float ox, float oy, float oz, Direction.Axis axis, float angle) {
        b.element(e -> box(e, x1, y1 + dy, z1 + dz, x2, y2 + dy, z2 + dz, texture)
                .rotation(r -> r.origin(ox, oy + dy, oz + dz).singleAxis(axis, angle)));
    }

    /**
     * Eine dünne Fläche (in einer Achse null breit), von beiden Seiten sichtbar: das Gitter, die Schlaufe. Die Textur liegt wie bei den
     * Quadern dort, wo die Fläche im Block liegt – oder ganz, wenn {@code whole}.
     */
    private static void plane(ExtendedModelTemplateBuilder b, float x1, float y1, float z1, float x2, float y2, float z2, TextureSlot slot,
            boolean whole) {
        Direction.Axis axis = x1 == x2 ? Direction.Axis.X : y1 == y2 ? Direction.Axis.Y : Direction.Axis.Z;
        b.element(e -> {
            e.from(x1, y1, z1).to(x2, y2, z2);
            for (Direction direction : Direction.values()) {
                if (direction.getAxis() != axis) {
                    continue;
                }
                float[] uv = whole ? new float[] {0, 0, 16, 16} : switch (direction) {
                    case DOWN -> new float[] {x1, 16 - z2, x2, 16 - z1};
                    case UP -> new float[] {x1, z1, x2, z2};
                    case NORTH -> new float[] {16 - x2, 16 - y2, 16 - x1, 16 - y1};
                    case SOUTH -> new float[] {x1, 16 - y2, x2, 16 - y1};
                    case WEST -> new float[] {z1, 16 - y2, z2, 16 - y1};
                    case EAST -> new float[] {16 - z2, 16 - y2, 16 - z1, 16 - y1};
                };
                if (!whole) {
                    float[] u = fit(uv[0], uv[2]);
                    float[] v = fit(uv[1], uv[3]);
                    uv = new float[] {u[0], v[0], u[1], v[1]};
                }
                float[] face = uv;
                e.face(direction, f -> f.uvs(face[0], face[1], face[2], face[3]).texture(slot));
            }
        });
    }

    // =====================================================================================
    // Der Fang
    // =====================================================================================

    /**
     * Ein sitzender Hase mit Blick nach Norden (Nase bei z 5,25, Blume bei z 14,75); die Ohren stehen bis 9 hoch – oder liegen angelegt
     * nach hinten ({@code folded}, in der engen Kastenfalle).
     */
    private static void hare(ExtendedModelTemplateBuilder b, float dy, float dz, boolean folded) {
        el(b, 6, 0, 8.5f, 10, 3.5f, 13.5f, dy, dz, d -> d == Direction.DOWN ? LIGHT : FUR);                 // Rumpf
        el(b, 5.5f, 0, 10.5f, 6.5f, 2.5f, 13.5f, dy, dz, all(FUR));                                          // Keulen
        el(b, 9.5f, 0, 10.5f, 10.5f, 2.5f, 13.5f, dy, dz, all(FUR));
        el(b, 5.5f, 0, 8.75f, 6.5f, 0.75f, 10.5f, dy, dz, all(LIGHT));                                      // Hinterpfoten
        el(b, 9.5f, 0, 8.75f, 10.5f, 0.75f, 10.5f, dy, dz, all(LIGHT));
        el(b, 6.75f, 0, 7, 7.75f, 1.5f, 8.5f, dy, dz, all(LIGHT));                                           // Vorderpfoten
        el(b, 8.25f, 0, 7, 9.25f, 1.5f, 8.5f, dy, dz, all(LIGHT));
        el(b, 6.5f, 2.5f, 5.5f, 9.5f, 5.5f, 8.5f, dy, dz, all(FUR));                                        // Kopf
        el(b, 7.25f, 2.5f, 5.25f, 8.75f, 3.75f, 5.5f, dy, dz, all(LIGHT));                                  // Kinn
        el(b, 7.6f, 3.75f, 5.3f, 8.4f, 4.35f, 5.5f, dy, dz, all(EAR));                                      // Nase (rosa)
        el(b, 6.4f, 4.25f, 6.25f, 6.5f, 5.0f, 7.0f, dy, dz, all(DARK));                                     // Augen
        el(b, 9.5f, 4.25f, 6.25f, 9.6f, 5.0f, 7.0f, dy, dz, all(DARK));
        for (float x : new float[] {6.75f, 8.25f}) {                                                         // Ohren
            if (folded) {
                turned(b, x, 5.5f, 7.25f, x + 1, 9, 8, dy, dz, d -> d == Direction.NORTH ? EAR : FUR, x + 0.5f, 5.5f, 7.6f,
                        Direction.Axis.X, 55);
            } else {
                el(b, x, 5.5f, 7.25f, x + 1, 9, 8, dy, dz, d -> d == Direction.NORTH ? EAR : FUR);
            }
        }
        el(b, 7.25f, 1.5f, 13.5f, 8.75f, 3, 14.75f, dy, dz, all(LIGHT));                                     // Blume
    }

    /**
     * Ein Fuchs, der mit erhobenem Kopf liegt (Blick nach Norden, die Vorderpfoten vor sich, der buschige Schwanz rechts am Körper entlang
     * nach vorn gelegt, die Spitze hell; die Ohren reichen bis 7 hoch). Der Wüstenfuchs hat riesige, schräg gestellte Ohren.
     */
    private static void fox(ExtendedModelTemplateBuilder b, float dy, float dz, boolean fennec) {
        el(b, 6, 0, 5.5f, 10, 3, 12.5f, dy, dz, d -> d == Direction.DOWN ? LIGHT : FUR);                     // Rumpf
        el(b, 6.25f, 0, 2.75f, 7.25f, 1, 5.5f, dy, dz, all(LEGS));                                           // Vorderpfoten
        el(b, 8.75f, 0, 2.75f, 9.75f, 1, 5.5f, dy, dz, all(LEGS));
        el(b, 6.75f, 0.25f, 5.25f, 9.25f, 2.75f, 5.5f, dy, dz, all(LIGHT));                                  // Brust
        el(b, 5.75f, 2, 2.5f, 10.25f, 5.25f, 5.75f, dy, dz, d -> d == Direction.DOWN ? LIGHT : FUR);        // Kopf
        el(b, 5.65f, 1.9f, 2.4f, 10.35f, 2.9f, 4.5f, dy, dz, all(LIGHT));                                   // Wangen
        el(b, 7, 2, 1.25f, 9, 3.5f, 2.5f, dy, dz, d -> d == Direction.UP ? FUR : LIGHT);                     // Schnauze
        el(b, 7.5f, 3, 1.0f, 8.5f, 3.75f, 1.25f, dy, dz, all(DARK));                                         // Nase
        el(b, 6.5f, 4, 2.4f, 7.5f, 4.5f, 2.5f, dy, dz, all(DARK));                                          // Augen
        el(b, 8.5f, 4, 2.4f, 9.5f, 4.5f, 2.5f, dy, dz, all(DARK));
        if (fennec) {
            turned(b, 5.25f, 5, 3.75f, 7.25f, 7.75f, 4.25f, dy, dz, d -> d == Direction.NORTH ? EAR : FUR, 6.25f, 5, 4,
                    Direction.Axis.Z, 18);
            turned(b, 8.75f, 5, 3.75f, 10.75f, 7.75f, 4.25f, dy, dz, d -> d == Direction.NORTH ? EAR : FUR, 9.75f, 5, 4,
                    Direction.Axis.Z, -18);
        } else {
            el(b, 6, 5.25f, 3.75f, 7.5f, 7, 4.5f, dy, dz, d -> d == Direction.NORTH ? EAR : FUR);           // Ohren
            el(b, 8.5f, 5.25f, 3.75f, 10, 7, 4.5f, dy, dz, d -> d == Direction.NORTH ? EAR : FUR);
        }
        // der Schwanz: aus dem Rumpf hinten heraus, dann rechts am Körper entlang nach vorn, die Spitze hell
        el(b, 8, 0.25f, 12.5f, 12, 2.5f, 14.25f, dy, dz, all(FUR));
        el(b, 10, 0, 7.5f, 12.25f, 2.25f, 12.5f, dy, dz, all(FUR));
        el(b, 10, 0, 5.75f, 12.25f, 2.25f, 7.5f, dy, dz, all(LIGHT));
    }

    private static void prey(ExtendedModelTemplateBuilder b, Prey prey, float dy, float dz) {
        if (prey.hare()) {
            hare(b, dy, dz, true);
        } else if (prey.fox()) {
            fox(b, dy, dz, prey == Prey.DESERT_FOX);
        }
    }

    /** Die Bilder eines Fangs: Fell, helles Fell, Schwarz, Ohren (innen), Läufe. */
    private static TextureMapping preyTextures(TextureMapping mapping, Prey prey) {
        String name = prey == Prey.NONE ? "field_hare" : prey.getSerializedName();
        Material fur = tex("prey_" + name + "_fur");
        Material light = tex("prey_" + name + "_light");
        Material dark = tex("prey_dark");
        Material ear = switch (prey) {
            case RED_FOX, ARCTIC_FOX -> light;
            case SILVER_FOX -> fur;
            default -> tex("prey_pink");
        };
        Material legs = prey == Prey.RED_FOX || prey == Prey.SILVER_FOX ? dark : fur;
        return mapping.put(FUR, fur).put(LIGHT, light).put(DARK, dark).put(EAR, ear).put(LEGS, legs);
    }

    // =====================================================================================
    // Schlinge
    // =====================================================================================

    static ModelTemplate snare(Prey prey) {
        boolean caught = prey != Prey.NONE;
        List<TextureSlot> slots = new ArrayList<>(List.of(STAKE, CORD, LOOP));
        if (caught) {
            slots.addAll(List.of(PREY_SLOTS));
        }
        ExtendedModelTemplateBuilder b = builder(slots.toArray(TextureSlot[]::new));
        b.element(e -> box(e, 3.5f, 0, 8, 4.5f, 9.5f, 9, all(STAKE)));                                   // der Pflock
        b.element(e -> box(e, 3.25f, 7.25f, 7.75f, 4.75f, 8.25f, 9.25f, all(CORD)));                      // der Knoten
        b.element(e -> box(e, 4.75f, 7.5f, 8.35f, 8.2f, 7.85f, 8.65f, all(CORD)));                        // die Schnur hinüber
        if (caught) {
            // straff um den Hals des Hasen
            b.element(e -> box(e, 7.8f, 6.6f, 8.35f, 8.2f, 7.5f, 8.65f, all(CORD)));
            plane(b, 5.5f, 1.6f, 8.2f, 10.5f, 6.6f, 8.2f, LOOP, true);
            hare(b, 0, 0, false);
        } else {
            plane(b, 5, 1.5f, 8.5f, 11, 7.5f, 8.5f, LOOP, true);                                             // offen, eine Handbreit hoch
        }
        return b.build();
    }

    // =====================================================================================
    // Kastenfalle
    // =====================================================================================

    /** Die Falle (mit {@code bait} und {@code prey}; die Tür ist zu, sobald etwas darin sitzt). */
    static ModelTemplate trap(Bait bait, Prey prey) {
        return trapBuilder(bait, prey).build();
    }

    private static ExtendedModelTemplateBuilder trapBuilder(Bait bait, Prey prey) {
        List<TextureSlot> slots = new ArrayList<>(List.of(WOOD, POST, MESH, IRON, BOARD));
        switch (bait) {
            case GREENS -> slots.addAll(List.of(CARROT, GREEN));
            case BERRIES -> slots.addAll(List.of(BERRY, GREEN));
            default -> {
            }
        }
        if (prey != Prey.NONE) {
            slots.addAll(List.of(PREY_SLOTS));
        }
        ExtendedModelTemplateBuilder b = builder(slots.toArray(TextureSlot[]::new));
        // Boden, Rückwand und Dach aus Brettern
        b.element(e -> box(e, 2, 0, 0, 14, FLOOR, 16, all(WOOD)));
        b.element(e -> box(e, 3, FLOOR, 15, 13, ROOF, 16, all(WOOD)));
        b.element(e -> box(e, 2, ROOF, 1, 14, ROOF + 1, 16, all(WOOD)));
        // die Seitenwände aus Brettern, mit einem langen Fenster aus Drahtgitter
        for (float x : new float[] {2, 13}) {
            b.element(e -> box(e, x, FLOOR, 1, x + 1, WINDOW_LOW, 16, all(WOOD)));
            b.element(e -> box(e, x, WINDOW_HIGH, 1, x + 1, ROOF, 16, all(WOOD)));
            b.element(e -> box(e, x, WINDOW_LOW, 1, x + 1, WINDOW_HIGH, 3, all(WOOD)));
            b.element(e -> box(e, x, WINDOW_LOW, 14, x + 1, WINDOW_HIGH, 16, all(WOOD)));
            plane(b, x + 0.5f, WINDOW_LOW, 3, x + 0.5f, WINDOW_HIGH, 14, MESH, false);
        }
        // vorn zwei hohe Pfosten als Führung der Falltür, oben ein Querholz
        for (float x : new float[] {2, 13}) {
            b.element(e -> box(e, x, FLOOR, 0, x + 1, RAILS, 1, all(POST)));
        }
        b.element(e -> box(e, 2, RAILS, 0, 14, RAILS + 1, 1, all(POST)));
        // der Tragegriff auf dem Dach und die Stange zum Trittbrett
        b.element(e -> box(e, 6, ROOF + 1, 7.75f, 6.75f, ROOF + 2.75f, 8.25f, all(IRON)));
        b.element(e -> box(e, 9.25f, ROOF + 1, 7.75f, 10, ROOF + 2.75f, 8.25f, all(IRON)));
        b.element(e -> box(e, 6, ROOF + 2.75f, 7.75f, 10, ROOF + 3.25f, 8.25f, all(IRON)));
        b.element(e -> box(e, 11.5f, ROOF + 1, 2, 12, ROOF + 1.4f, 14, all(IRON)));
        // das Trittbrett hinten
        b.element(e -> box(e, 4, FLOOR, 10, 12, FLOOR + 0.5f, 14.5f, all(BOARD)));
        // die Falltür: Gitter in einem Holzrahmen – offen hochgezogen zwischen den Pfosten (darunter der Eingang), zu ganz unten
        boolean closed = prey != Prey.NONE;
        float y0 = closed ? FLOOR : DOOR_OPEN;
        b.element(e -> box(e, 3, y0, 0.25f, 13, y0 + 0.75f, 0.75f, all(WOOD)));
        b.element(e -> box(e, 3, y0 + DOOR - 0.75f, 0.25f, 13, y0 + DOOR, 0.75f, all(WOOD)));
        plane(b, 3, y0 + 0.75f, 0.5f, 13, y0 + DOOR - 0.75f, 0.5f, MESH, false);
        // der Köder auf dem Trittbrett
        float bait0 = FLOOR + 0.5f;
        if (bait == Bait.GREENS) {
            b.element(e -> box(e, 7.25f, bait0, 10.5f, 8.75f, bait0 + 1.25f, 12.5f, all(CARROT)));         // die Karotte
            b.element(e -> box(e, 7.5f, bait0, 12.5f, 8.5f, bait0 + 0.75f, 13.75f, all(CARROT)));
            b.element(e -> box(e, 7.5f, bait0 + 0.25f, 9.25f, 8.5f, bait0 + 1, 10.5f, all(GREEN)));         // das Kraut
            turned(b, 6.75f, bait0 + 0.1f, 7.75f, 7.75f, bait0 + 0.6f, 9.75f, 0, 0, all(GREEN), 7.25f, bait0, 9.5f, Direction.Axis.Y, 25);
            turned(b, 8.25f, bait0 + 0.1f, 7.75f, 9.25f, bait0 + 0.6f, 9.75f, 0, 0, all(GREEN), 8.75f, bait0, 9.5f, Direction.Axis.Y, -25);
        } else if (bait == Bait.BERRIES) {
            b.element(e -> box(e, 6, bait0, 10.5f, 10, bait0 + 0.1f, 14, all(GREEN)));                     // das Blatt
            for (float[] berry : new float[][] {{7, 11.25f, 0}, {8.25f, 11.75f, 0}, {7.5f, 12.6f, 0}, {8.75f, 12.9f, 0}, {7.9f, 12.1f, 1}}) {
                float y = bait0 + 0.1f + berry[2] * 1.1f;
                b.element(e -> box(e, berry[0], y, berry[1], berry[0] + 1.25f, y + 1.25f, berry[1] + 1.25f, all(BERRY)));
            }
        }
        // der Fang hinter der Tür
        prey(b, prey, FLOOR, 0);
        return b;
    }

    /** Die Falle im Inventar und in der Hand: offen und leer, etwas kleiner (sie ist mit der offenen Tür höher als ein Block). */
    static ModelTemplate trapItem() {
        return trapBuilder(Bait.NONE, Prey.NONE)
                .transform(ItemDisplayContext.GUI, t -> t.rotation(30, 225, 0).translation(0, -0.75f, 0).scale(0.56f))
                .transform(ItemDisplayContext.GROUND, t -> t.translation(0, 3, 0).scale(0.24f))
                .transform(ItemDisplayContext.FIXED, t -> t.translation(0, -0.5f, 0).scale(0.46f))
                .transform(ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, t -> t.rotation(75, 45, 0).translation(0, 2, 0).scale(0.33f))
                .transform(ItemDisplayContext.THIRD_PERSON_LEFT_HAND, t -> t.rotation(75, 45, 0).translation(0, 2, 0).scale(0.33f))
                .transform(ItemDisplayContext.FIRST_PERSON_RIGHT_HAND, t -> t.rotation(0, 45, 0).translation(0, 3.5f, 0).scale(0.28f))
                .transform(ItemDisplayContext.FIRST_PERSON_LEFT_HAND, t -> t.rotation(0, 225, 0).translation(0, 3.5f, 0).scale(0.28f))
                .build();
    }

    // =====================================================================================
    // Fellteppich
    // =====================================================================================

    static ModelTemplate rug() {
        ExtendedModelTemplateBuilder b = builder(RUG);
        b.element(e -> e.from(0, 0, 0).to(16, 0.5f, 16)
                .face(Direction.UP, f -> f.uvs(0, 0, 16, 16).texture(RUG))
                .face(Direction.DOWN, f -> f.uvs(0, 0, 16, 16).texture(RUG)));
        return b.build();
    }

    // =====================================================================================
    // Anmelden
    // =====================================================================================

    static void register(BlockModelGenerators blocks) {
        Material stripped = new Material(Identifier.withDefaultNamespace("block/stripped_spruce_log"));

        // die Schlinge
        Block snare = Trapping.SNARE.get();
        Map<Prey, MultiVariant> snares = new EnumMap<>(Prey.class);
        for (Prey prey : SnareBlock.PREY.getPossibleValues()) {
            TextureMapping mapping = preyTextures(new TextureMapping(), prey).put(STAKE, stripped).put(CORD, tex("snare_cord"))
                    .put(LOOP, tex("snare_loop")).put(TextureSlot.PARTICLE, stripped);
            Identifier model = prey == Prey.NONE ? snare(prey).create(snare, mapping, blocks.modelOutput)
                    : snare(prey).createWithSuffix(snare, "_" + prey.getSerializedName(), mapping, blocks.modelOutput);
            snares.put(prey, BlockModelGenerators.plainVariant(model));
        }
        PropertyDispatch.C1<MultiVariant, Prey> snareStates = PropertyDispatch.initial(SnareBlock.PREY);
        for (Prey prey : SnareBlock.PREY.getPossibleValues()) {
            snareStates.select(prey, snares.get(prey));
        }
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(snare).with(snareStates).with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
        blocks.registerSimpleFlatItemModel(snare.asItem());

        // die Kastenfalle
        Block trap = Trapping.ANIMAL_TRAP.get();
        Map<Bait, MultiVariant> open = new EnumMap<>(Bait.class);
        Map<Prey, MultiVariant> full = new EnumMap<>(Prey.class);
        for (Bait bait : Bait.values()) {
            String suffix = bait == Bait.NONE ? "" : "_" + bait.getSerializedName();
            open.put(bait, BlockModelGenerators.plainVariant(trap(bait, Prey.NONE).createWithSuffix(trap, suffix, trapTextures(Prey.NONE),
                    blocks.modelOutput)));
        }
        for (Prey prey : Prey.values()) {
            if (prey != Prey.NONE) {
                full.put(prey, BlockModelGenerators.plainVariant(trap(Bait.NONE, prey).createWithSuffix(trap, "_" + prey.getSerializedName(),
                        trapTextures(prey), blocks.modelOutput)));
            }
        }
        PropertyDispatch.C2<MultiVariant, Bait, Prey> trapStates = PropertyDispatch.initial(AnimalTrapBlock.BAIT, AnimalTrapBlock.PREY);
        for (Bait bait : Bait.values()) {
            for (Prey prey : Prey.values()) {
                trapStates.select(bait, prey, prey == Prey.NONE ? open.get(bait) : full.get(prey));
            }
        }
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(trap).with(trapStates).with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
        Identifier item = trapItem().createWithSuffix(trap, "_item", trapTextures(Prey.NONE), blocks.modelOutput);
        blocks.itemModelOutput.accept(trap.asItem(), ItemModelUtils.plainModel(item));

        // die Fellteppiche (als Gegenstand das Bild des Teppichs – mit dem Leder darunter, so unterscheidet er sich vom Fell)
        for (var holder : Trapping.rugs()) {
            PeltRugBlock rug = holder.get();
            Material texture = tex(holder.getId().getPath());
            Identifier model = rug().create(rug, new TextureMapping().put(RUG, texture).put(TextureSlot.PARTICLE, texture), blocks.modelOutput);
            blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(rug, BlockModelGenerators.plainVariant(model))
                    .with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
            blocks.registerSimpleItemModel(rug.asItem(), blocks.createFlatItemModelWithBlockTexture(rug.asItem(), rug));
        }
    }

    private static TextureMapping trapTextures(Prey prey) {
        Material spruce = new Material(Identifier.withDefaultNamespace("block/spruce_planks"));
        return preyTextures(new TextureMapping(), prey).put(WOOD, spruce)
                .put(POST, new Material(Identifier.withDefaultNamespace("block/stripped_spruce_log")))
                .put(MESH, tex("trap_mesh")).put(IRON, tex("trap_iron"))
                .put(BOARD, new Material(Identifier.withDefaultNamespace("block/birch_planks")))
                .put(CARROT, tex("trap_carrot")).put(GREEN, tex("trap_greens")).put(BERRY, tex("trap_berry"))
                .put(TextureSlot.PARTICLE, spruce);
    }
}
