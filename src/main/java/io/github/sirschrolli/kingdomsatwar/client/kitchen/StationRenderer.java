package io.github.sirschrolli.kingdomsatwar.client.kitchen;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.sirschrolli.kingdomsatwar.kitchen.KitchenParts;
import io.github.sirschrolli.kingdomsatwar.kitchen.KitchenStationBlockEntity;
import io.github.sirschrolli.kingdomsatwar.kitchen.KitchenStationBlockEntity.Phase;
import io.github.sirschrolli.kingdomsatwar.kitchen.Served;
import io.github.sirschrolli.kingdomsatwar.kitchen.Station;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Was auf den Kochtischen geschieht (2.0): die Zutaten liegen da und garen – das Fleisch auf dem Rost wird gewendet, die Laibe im Steinofen gehen auf und bräunen, der
 * Spieß dreht sich, im Kessel zieht das Paddel seine Kreise durch die Suppe –, die Teile der Tische bewegen sich, und das fertige Gericht steht noch einen Moment da.
 *
 * <p>Alle Orte in Bildpunkten des Blocks, von vorn gesehen: x von links nach rechts, z von hinten nach vorn.
 */
public class StationRenderer implements BlockEntityRenderer<KitchenStationBlockEntity, StationRenderer.State> {
    private final ItemModelResolver items;
    private final Map<String, ItemStack> parts = new HashMap<>();

    /** Ein Ding auf dem Tisch: sein Modell, wo es steht, um welchen Punkt es sich dreht und wie groß es ist. */
    static final class Shown {
        final ItemStackRenderState item = new ItemStackRenderState();
        float x;
        float y;
        float z;
        /** Der Punkt des Modells, der bei x, y, z liegt (Bildpunkte im Modell, dessen Vorderseite nach Norden zeigt). */
        float px;
        float py;
        float pz;
        float yaw;
        float pitch;
        float roll;
        float sx;
        float sy;
        float sz;
        /** Ein flaches Bild (keine Speise): Es wird hingelegt. */
        boolean flat;

        Shown turn(float yaw, float pitch, float roll) {
            this.yaw = yaw;
            this.pitch = pitch;
            this.roll = roll;
            return this;
        }

        Shown size(float sx, float sy, float sz) {
            this.sx = sx;
            this.sy = sy;
            this.sz = sz;
            return this;
        }
    }

    public static class State extends BlockEntityRenderState {
        final List<Shown> things = new ArrayList<>();
        int count;
        float facing;
    }

    public StationRenderer(BlockEntityRendererProvider.Context context) {
        this.items = context.itemModelResolver();
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    /** Der Spieß ragt über den Block hinaus, das Gericht steht darauf. */
    @Override
    public AABB getRenderBoundingBox(KitchenStationBlockEntity table) {
        return new AABB(table.getBlockPos()).inflate(0.4, 0.0, 0.4).expandTowards(0.0, 1.0, 0.0);
    }

    // =====================================================================================
    // Hinstellen
    // =====================================================================================

    private Shown next(State state) {
        if (state.things.size() <= state.count) {
            state.things.add(new Shown());
        }
        Shown shown = state.things.get(state.count++);
        shown.turn(0.0f, 0.0f, 0.0f).size(1.0f, 1.0f, 1.0f);
        shown.flat = false;
        return shown;
    }

    private void resolve(Shown shown, ItemStack stack, KitchenStationBlockEntity table) {
        this.items.updateForTopItem(shown.item, stack, ItemDisplayContext.NONE, table.getLevel(), null, 0);
    }

    /** Ein Teil des Tisches, das an seiner Stelle bleibt und sich um den Punkt (x, y, z) dreht oder verschiebt. */
    private Shown fixed(State state, KitchenStationBlockEntity table, String part, float x, float y, float z) {
        Shown shown = this.next(state);
        this.resolve(shown, this.parts.computeIfAbsent(part, KitchenParts::part), table);
        shown.x = x;
        shown.y = y;
        shown.z = z;
        shown.px = 16.0f - x;
        shown.py = y;
        shown.pz = 16.0f - z;
        return shown;
    }

    /** Ein loses Teil (sein Boden in der Mitte bei 8, 0, 8), hingestellt bei (x, y, z). */
    private Shown loose(State state, KitchenStationBlockEntity table, ItemStack part, float x, float y, float z, float scale) {
        Shown shown = this.next(state);
        this.resolve(shown, part, table);
        shown.x = x;
        shown.y = y;
        shown.z = z;
        shown.px = 8.0f;
        shown.py = 0.0f;
        shown.pz = 8.0f;
        return shown.size(scale, scale, scale);
    }

    private Shown loose(State state, KitchenStationBlockEntity table, String part, float x, float y, float z, float scale) {
        return this.loose(state, table, this.parts.computeIfAbsent(part, KitchenParts::part), x, y, z, scale);
    }

    /** Eine Zutat, etwa {@code size} Bildpunkte breit: Speisen stehen als 3D-Modell da, alles andere liegt flach. */
    private Shown thing(State state, KitchenStationBlockEntity table, ItemStack stack, float x, float y, float z, float size) {
        Served served = Served.of(stack);
        if (served != null) {
            return this.loose(state, table, stack, x, y, z, size / Math.max(served.width(), served.height()));
        }
        Shown shown = this.loose(state, table, stack, x, y, z, size / 16.0f);
        shown.py = 8.0f;
        shown.flat = true;
        return shown;
    }

    // =====================================================================================
    // Was geschieht
    // =====================================================================================

    @Override
    public void extractRenderState(KitchenStationBlockEntity table, State state, float partialTicks, Vec3 cameraPosition,
            ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(table, state, partialTicks, cameraPosition, breakProgress);
        state.count = 0;
        // (die Modelle schauen nach Norden)
        state.facing = 180.0f - table.facing().toYRot();
        Station station = table.station();
        boolean cooking = table.phase() == Phase.COOKING;
        float t = table.age(partialTicks);
        float done = cooking ? table.done(partialTicks) : 0.0f;
        switch (station) {
            case STOVE -> {
                float w = cooking ? t * 0.16f : 0.6f;
                if (cooking) {
                    this.pot(table, state, t, 11.4f, 17.9f, 5.2f, 0.46f, 1.7f);
                }
                this.loose(state, table, "spoon", 11.4f + Mth.cos(w) * 1.2f, 17.4f, 5.2f + Mth.sin(w) * 1.2f, 0.7f).turn(-w * Mth.RAD_TO_DEG, 0.0f, 0.0f);
            }
            case OVEN -> {
                if (cooking) {
                    this.thing(state, table, table.made(), 8.0f, 4.75f, 12.0f, 4.6f).turn(20.0f, 0.0f, 0.0f);
                }
            }
            case BOARD -> {
                this.lay(table, state, new float[][] {{4.6f, 7.0f}, {7.6f, 9.6f}, {10.6f, 7.2f}, {5.6f, 10.8f}, {11.6f, 10.4f}, {8.2f, 6.2f}}, 1.7f, 3.2f);
                if (cooking) {
                    float cut = Math.abs(Mth.sin(t * 0.32f));
                    this.loose(state, table, "knife", 8.0f + 3.0f * Mth.sin(t * 0.05f), 1.8f + cut * 2.6f, 9.0f, 0.62f).turn(90.0f, 0.0f, -cut * 14.0f);
                }
            }
            case GRILL -> this.grill(table, state, cooking, t, done);
            case CAULDRON -> {
                if (cooking) {
                    this.pot(table, state, t, 8.0f, 13.25f, 8.0f, 0.98f, 3.5f);
                    this.paddle(table, state, t * 0.085f, 3.4f, 1.0f);
                    float hit = table.sinceStir(partialTicks);
                    if (hit < 14.0f) {
                        this.paddle(table, state, t * 0.085f + Mth.PI + hit * 0.18f, 4.0f, Math.min(1.0f, (14.0f - hit) / 5.0f));
                    }
                }
            }
            case STONE_OVEN -> {
                if (cooking) {
                    String form = loaf(table.made());
                    float[][] spots = {{6.0f, 13.2f}, {10.0f, 13.2f}, {6.3f, 9.8f}, {9.7f, 9.8f}};
                    int count = form.equals("pie") || form.equals("flat") ? 2 : 4;
                    for (int i = 0; i < count; i++) {
                        float x = count == 2 ? 8.0f : spots[i][0];
                        float z = count == 2 ? 13.4f - i * 4.4f : spots[i][1];
                        // einer nach dem anderen fährt hinein, geht auf und bräunt
                        float in = Mth.clamp(t / 14.0f - i * 0.8f, 0.0f, 1.0f);
                        if (in <= 0.0f) {
                            continue;
                        }
                        float rise = 0.85f + 0.2f * Math.min(1.0f, done * 1.6f);
                        this.loose(state, table, "loaf_" + form + (done > 0.5f + i * 0.06f ? "" : "_raw"), x, 7.1f, z + (1.0f - in) * 6.0f, count == 2 ? 0.56f : 0.42f)
                                .turn(i * 37.0f, 0.0f, 0.0f);
                        Shown last = state.things.get(state.count - 1);
                        last.size(last.sx, last.sy * rise, last.sz);
                    }
                }
            }
            case SPIT -> {
                // (der fertige Braten bleibt am Spieß, bis abgeräumt ist, und dreht sich gemächlich weiter)
                String part = table.phase() == Phase.IDLE || table.roast().isEmpty() ? "spit_empty" : !cooking || done > 0.5f ? table.roast() : table.roast() + "_raw";
                this.fixed(state, table, part, 8.0f, 13.0f, 8.0f).turn(0.0f, cooking ? -t * 4.0f : table.phase() == Phase.SERVED ? -t * 1.6f : 0.0f, 0.0f);
            }
            case DOUGH_TABLE -> {
                float roll = cooking ? Mth.sin(t * 0.17f) : 0.0f;
                float wide = cooking ? 0.62f + 0.62f * done : 0.62f;
                if (table.phase() != Phase.SERVED) {
                    this.loose(state, table, "dough", 7.6f, 14.0f, 9.8f, wide).size(wide * 1.15f, cooking ? 0.8f - 0.55f * done : 0.8f, wide);
                }
                if (cooking) {
                    this.loose(state, table, "rolling_pin", 7.6f, 14.9f, 9.8f + roll * 3.4f, 0.9f);
                } else {
                    this.loose(state, table, "rolling_pin", 9.6f, 14.0f, 14.6f, 0.86f).turn(6.0f, 0.0f, 0.0f);
                }
                this.lay(table, state, new float[][] {{2.6f, 9.0f}, {13.6f, 9.4f}, {2.8f, 12.6f}, {13.4f, 12.8f}}, 14.0f, 2.8f);
            }
            case MILL -> {
                this.fixed(state, table, "mill_stone", 6.6f, 13.4f, 7.0f).turn(cooking ? -t * 7.0f : 0.0f, 0.0f, 0.0f);
                if (cooking && done > 0.05f) {
                    this.loose(state, table, "flour", 6.2f, 10.8f, 14.0f, 0.35f + 0.45f * done);
                }
                this.lay(table, state, new float[][] {{13.4f, 5.0f}, {11.6f, 14.2f}, {14.2f, 8.6f}}, 10.8f, 2.6f);
            }
            case CHURN -> {
                float down = cooking ? 0.5f - 0.5f * Mth.cos(t * 0.57f) : 0.0f;
                if (table.phase() != Phase.SERVED) {
                    // (zum Anrichten ist der Stampfer herausgezogen)
                    Shown dasher = this.fixed(state, table, "churn_dasher", 5.0f, 12.0f, 9.4f);
                    dasher.y -= down * 3.6f - (cooking ? 0.8f : 0.0f);
                }
                Shown press = this.fixed(state, table, "press_screw", 12.2f, 12.0f, 6.0f);
                press.y -= cooking ? done * 0.8f : 0.0f;
                press.turn(cooking ? -done * 540.0f : 0.0f, 0.0f, 0.0f);
            }
            case FISH_TABLE -> {
                if (cooking) {
                    float cut = Math.abs(Mth.sin(t * 0.24f));
                    this.loose(state, table, "knife", 4.4f + 7.6f * (t * 0.02f % 1.0f), 13.0f + cut * 2.8f, 7.4f, 0.72f).turn(76.0f, 0.0f, -cut * 12.0f);
                } else {
                    this.loose(state, table, "knife", 9.0f, 12.7f, 12.6f, 0.8f).turn(8.0f, 90.0f, 0.0f);
                }
                this.lay(table, state, new float[][] {{5.6f, 11.6f}, {8.6f, 12.2f}, {11.8f, 11.6f}, {13.4f, 4.2f}}, 12.3f, 2.8f);
            }
            case CONFECTIONERY -> this.lay(table, state, new float[][] {{10.4f, 9.4f}, {13.6f, 9.0f}, {11.8f, 12.6f}, {14.4f, 12.2f}, {8.6f, 13.6f}}, 14.1f, 2.7f);
            case COOLING_BARREL -> {
                if (cooking) {
                    this.loose(state, table, "can", 7.9f, 9.8f, 8.2f, 0.86f).turn(28.0f * Mth.sin(t * 0.2f), 0.0f, 0.0f);
                }
            }
            case JUICE_PRESS -> {
                float down = cooking ? 1.9f * Math.min(1.0f, done * 1.4f) : 0.0f;
                Shown screw = this.fixed(state, table, "juice_screw", 8.0f, 16.0f, 7.4f);
                screw.y += 1.1f - down;
                screw.turn(cooking ? -t * 5.0f : 0.0f, 0.0f, 0.0f);
                if (table.phase() != Phase.IDLE) {
                    this.loose(state, table, "jug", 8.0f, 0.0f, 15.6f, 0.62f);
                }
            }
            case HERB_TABLE -> {
                if (cooking) {
                    // was hineinkommt, kreist über dem Kessel und sinkt hinein
                    List<ItemStack> lying = table.lying();
                    for (int i = 0; i < lying.size(); i++) {
                        float sink = Mth.clamp(done * (lying.size() + 1) - i, 0.0f, 1.0f);
                        if (sink >= 1.0f) {
                            continue;
                        }
                        float w = t * 0.06f + i * Mth.TWO_PI / lying.size();
                        this.thing(state, table, lying.get(i), 7.4f + Mth.cos(w) * 4.2f * (1.0f - sink * 0.8f), 23.0f - sink * 4.0f + Mth.sin(t * 0.11f + i) * 0.4f,
                                8.6f + Mth.sin(w) * 4.2f * (1.0f - sink * 0.8f), 3.0f * (1.0f - sink * 0.5f)).turn(-w * Mth.RAD_TO_DEG, 0.0f, 0.0f);
                    }
                }
            }
        }
        if (table.phase() == Phase.SERVED && !table.made().isEmpty() && (station != Station.SPIT || table.roast().isEmpty())) {
            this.present(table, state, station, t);
        }
    }

    /** Das fertige Gericht: springt hervor und dreht sich langsam, bis es verschwindet. Wo der Tisch voll steht, schwebt es darüber. */
    private void present(KitchenStationBlockEntity table, State state, Station station, float t) {
        float in = Mth.clamp(t / 6.0f, 0.0f, 1.0f);
        float out = Mth.clamp((KitchenStationBlockEntity.SHOW - t) / 8.0f, 0.0f, 1.0f);
        float pop = in < 1.0f ? in * (1.0f + 0.35f * Mth.sin(in * Mth.PI)) : out;
        if (pop <= 0.02f) {
            return;
        }
        float x = switch (station) {
            case STOVE -> 6.4f;
            case CHURN -> 5.0f;
            case MILL -> 5.8f;
            case DOUGH_TABLE -> 7.0f;
            case HERB_TABLE -> 10.6f;
            default -> 8.0f;
        };
        float z = switch (station) {
            case STOVE, CONFECTIONERY -> 11.4f;
            case OVEN -> 9.0f;
            case STONE_OVEN -> 14.0f;
            case JUICE_PRESS -> 13.4f;
            case HERB_TABLE -> 12.0f;
            case CHURN, DOUGH_TABLE -> 9.6f;
            case MILL -> 6.4f;
            default -> 8.0f;
        };
        float above = switch (station) {
            case STOVE -> 2.6f;
            case BOARD, HERB_TABLE -> 3.0f;
            case FISH_TABLE -> 3.4f;
            case CONFECTIONERY -> 3.2f;
            case COOLING_BARREL -> 3.6f;
            default -> 0.0f;
        };
        float y = (float) KitchenStationBlockEntity.top(station) * 16.0f + 0.1f + (above > 0.0f ? above + 0.35f * Mth.sin(t * 0.13f) : 0.0f);
        this.thing(state, table, table.made(), x, y, z, station == Station.STONE_OVEN ? 6.0f : 8.4f).turn(t * 2.2f, 0.0f, 0.0f);
        Shown shown = state.things.get(state.count - 1);
        shown.size(shown.sx * pop, shown.sy * pop, shown.sz * pop);
    }

    /** Die Zutaten auf dem Tisch, jede an ihrem Platz; nach und nach verschwinden sie im Gericht. */
    private void lay(KitchenStationBlockEntity table, State state, float[][] spots, float y, float size) {
        if (table.phase() != Phase.COOKING) {
            return;
        }
        List<ItemStack> lying = table.lying();
        float done = table.done(0.0f);
        for (int i = 0; i < Math.min(spots.length, lying.size()); i++) {
            float left = Mth.clamp((0.55f + i * 0.09f - done) * 8.0f, 0.0f, 1.0f);
            if (left > 0.0f) {
                this.thing(state, table, lying.get(i), spots[i][0], y, spots[i][1], size * left).turn(i * 67.0f, 0.0f, 0.0f);
            }
        }
    }

    /** Die Suppe in ihrer Farbe, darin treiben die Zutaten im Kreis. */
    private void pot(KitchenStationBlockEntity table, State state, float t, float x, float y, float z, float scale, float radius) {
        float bob = Mth.sin(t * 0.13f) * 0.06f;
        String key = "soup" + table.soup();
        ItemStack soup = this.parts.computeIfAbsent(key, k -> KitchenParts.part("soup", table.soup()));
        this.loose(state, table, soup, x, y + bob, z, scale).turn(-t * 1.6f, 0.0f, 0.0f);
        List<ItemStack> lying = table.lying();
        for (int i = 0; i < Math.min(5, lying.size()); i++) {
            // sie fallen nacheinander hinein
            float in = Mth.clamp(t / 10.0f - i * 0.7f, 0.0f, 1.0f);
            if (in <= 0.0f) {
                continue;
            }
            float w = t * 0.045f + i * Mth.TWO_PI / Math.min(5, lying.size());
            float r = radius * (0.62f + 0.34f * (i % 2));
            this.thing(state, table, lying.get(i), x + Mth.cos(w) * r, y + bob + 0.25f * scale - 0.5f + Mth.sin(t * 0.11f + i * 2.0f) * 0.25f + (1.0f - in) * (1.0f - in) * 12.0f,
                    z + Mth.sin(w) * r, radius * 0.95f).turn(-w * Mth.RAD_TO_DEG + i * 40.0f, 0.0f, 0.0f);
        }
    }

    /** Das große Paddel zieht seine Kreise; oben hält es, wer rührt. */
    private void paddle(KitchenStationBlockEntity table, State state, float w, float radius, float size) {
        this.loose(state, table, "paddle", 8.0f + Mth.cos(w) * radius, 11.6f, 8.0f + Mth.sin(w) * radius, 0.95f * size).turn(-w * Mth.RAD_TO_DEG, 0.0f, 0.0f);
    }

    /** Sechs Stücke auf dem Rost: erst roh, dann wendet sie jemand, eines nach dem anderen. */
    private void grill(KitchenStationBlockEntity table, State state, boolean cooking, float t, float done) {
        if (!cooking) {
            return;
        }
        String form = piece(table.made());
        int rows = form.equals("ribs") ? 1 : 2;
        int count = rows * 3 - (form.equals("skewer") ? 2 : 0);
        for (int i = 0; i < count; i++) {
            float in = Mth.clamp(t / 6.0f - i * 0.6f, 0.0f, 1.0f);
            if (in <= 0.0f) {
                continue;
            }
            float x = form.equals("skewer") ? 5.0f + (i % 2) * 6.0f : 3.7f + (i % 3) * 4.3f;
            float z = rows == 1 ? 8.0f : 5.0f + (form.equals("skewer") ? i / 2 : i / 3) * 5.8f;
            float turn = Mth.clamp((done - 0.42f - i * 0.05f) * 14.0f, 0.0f, 1.0f);
            float hop = Mth.sin(turn * Mth.PI) * 3.4f + (1.0f - in) * 4.0f;
            boolean cooked = turn >= 0.5f;
            float scale = form.equals("ribs") ? 0.48f : 0.46f;
            Shown shown = this.loose(state, table, "grill_" + form + (cooked ? "" : "_raw"), x, 12.95f + hop, z, scale);
            shown.py = 0.6f;
            shown.turn(form.equals("skewer") ? 78.0f : i * 23.0f - 20.0f, 0.0f, turn > 0.0f && turn < 1.0f ? (cooked ? turn * 180.0f - 180.0f : turn * 180.0f) : 0.0f);
        }
    }

    /** Welche Form auf dem Rost liegt – wie im Minispiel. */
    private static String piece(ItemStack made) {
        String name = BuiltInRegistries.ITEM.getKey(made.getItem()).getPath();
        return name.contains("skewer") ? "skewer" : name.contains("fish") || name.contains("cod") || name.contains("salmon") ? "fish"
                : name.contains("sausage") || name.contains("wurst") ? "sausage" : name.contains("rib") ? "ribs" : "steak";
    }

    private static String loaf(ItemStack made) {
        String name = BuiltInRegistries.ITEM.getKey(made.getItem()).getPath();
        return name.contains("flamb") || name.contains("flatbread") || name.contains("pretzel") ? "flat" : name.contains("pie") || name.contains("tart") || name.contains("cake") ? "pie"
                : name.contains("braided") || name.contains("root_bread") ? "long" : "round";
    }

    // =====================================================================================
    // Zeichnen
    // =====================================================================================

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.count == 0) {
            return;
        }
        pose.pushPose();
        pose.translate(0.5f, 0.0f, 0.5f);
        pose.rotate(Axis.YP.rotationDegrees(state.facing));
        pose.translate(-0.5f, 0.0f, -0.5f);
        for (int i = 0; i < state.count; i++) {
            Shown shown = state.things.get(i);
            pose.pushPose();
            // (von vorn gesehen ist links dort, wo im nach Norden schauenden Modell rechts ist)
            pose.translate((16.0f - shown.x) / 16.0f, shown.y / 16.0f, (16.0f - shown.z) / 16.0f);
            if (shown.yaw != 0.0f) {
                pose.rotate(Axis.YP.rotationDegrees(shown.yaw));
            }
            if (shown.pitch != 0.0f) {
                pose.rotate(Axis.XP.rotationDegrees(shown.pitch));
            }
            if (shown.roll != 0.0f) {
                pose.rotate(Axis.ZP.rotationDegrees(shown.roll));
            }
            if (shown.flat) {
                pose.rotate(Axis.XP.rotationDegrees(90.0f));
            }
            pose.scale(shown.sx, shown.sy, shown.sz);
            pose.translate((8.0f - shown.px) / 16.0f, (8.0f - shown.py) / 16.0f, (8.0f - shown.pz) / 16.0f);
            shown.item.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
        }
        pose.popPose();
    }
}
