package io.github.sirschrolli.kingdomsatwar.gametest;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.item.HeldLikeSpear;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import org.jspecify.annotations.Nullable;

/** Was die 1.0 Beta 12 bringt: jeder Gegenstand liegt so in der Hand, wie die Figur ihn hält. */
final class Beta12GameTests {
    private static final Identifier ARENA = KingdomsAtWar.id("test_arena");

    static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> HELD_LIKE_MODEL =
            ModGameTests.TEST_FUNCTIONS.register("held_like_model", () -> Beta12GameTests::heldLikeModel);

    private Beta12GameTests() {}

    static void init() {}

    static void register(RegisterGameTestsEvent event, Holder<TestEnvironmentDefinition<?>> environment) {
        for (var test : List.of(HELD_LIKE_MODEL)) {
            event.registerTest(test.getId(), new FunctionGameTestInstance(test.key(),
                    new TestData<>(environment, Level.OVERWORLD, ARENA, 200, 0, true, Rotation.NONE, false, 1, 1, true, 0)));
        }
    }

    /**
     * Speere: Hat ein Gegenstand der Mod ein Modell für die Hand mit der Haltung der Speere von Minecraft (Elternmodell
     * {@code minecraft:item/spear_in_hand} oder dieselbe Drehung in fremder Hand), muss die Figur dafür auch den Arm heben wie für
     * einen Speer (Tag {@code minecraft:spears} oder {@link HeldLikeSpear}) – sonst hängt der Arm herab und der Speer steckt hinten
     * im Boden (so bis zur Beta 11 der Wurfspeer und der Frostspeer). Und umgekehrt: Wer den Arm hebt, muss auch so im Modell liegen.
     */
    private static void heldLikeModel(GameTestHelper helper) {
        List<String> wrong = new ArrayList<>();
        int spears = 0;
        int checked = 0;
        for (Item item : BuiltInRegistries.ITEM) {
            Identifier key = BuiltInRegistries.ITEM.getKey(item);
            if (!KingdomsAtWar.MODID.equals(key.getNamespace())) {
                continue;
            }
            JsonObject definition = json("/assets/" + KingdomsAtWar.MODID + "/items/" + key.getPath() + ".json");
            if (definition == null) {
                continue;
            }
            checked++;
            Set<String> models = new LinkedHashSet<>();
            models(definition, models);
            boolean spearModel = models.stream().anyMatch(Beta12GameTests::spearDisplay);
            boolean posed = HeldLikeSpear.posedLikeSpear(new ItemStack(item));
            if (spearModel) {
                spears++;
            }
            if (spearModel != posed) {
                wrong.add(key.getPath() + (spearModel ? " (liegt wie ein Speer, aber der Arm hängt)" : " (Arm wie beim Speer, liegt aber anders)"));
            }
        }
        helper.assertTrue(checked > 400, "Gegenstandsdefinitionen nicht gefunden: " + checked);
        helper.assertTrue(spears >= 6, "zu wenige Speere gefunden: " + spears);
        helper.assertTrue(wrong.isEmpty(), "Haltung passt nicht zum Modell: " + String.join(", ", wrong));
        helper.succeed();
    }

    /** Ob das Modell (samt seinen Eltern) in fremder Hand liegt wie ein Speer von Minecraft. */
    private static boolean spearDisplay(String model) {
        String ref = model.contains(":") ? model : "minecraft:" + model;
        for (int depth = 0; depth < 8; depth++) {
            if (ref.equals("minecraft:item/spear_in_hand")) {
                return true;
            }
            Identifier id = Identifier.parse(ref);
            if (!KingdomsAtWar.MODID.equals(id.getNamespace())) {
                return false;
            }
            JsonObject json = json("/assets/" + id.getNamespace() + "/models/" + id.getPath() + ".json");
            if (json == null) {
                return false;
            }
            if (json.has("display") && json.getAsJsonObject("display").has("thirdperson_righthand")) {
                // die Drehung der Speere (5/270/-40, Spitze im Bild oben links) – oder 90° mehr um Z für ein Modell, dessen Kopf wie
                // bei einem Schwert oben rechts liegt (die Hellebarde: 5/270/50)
                JsonArray rotation = json.getAsJsonObject("display").getAsJsonObject("thirdperson_righthand").getAsJsonArray("rotation");
                return rotation != null && rotation.size() == 3 && rotation.get(0).getAsFloat() == 5.0f
                        && rotation.get(1).getAsFloat() == 270.0f
                        && (rotation.get(2).getAsFloat() == -40.0f || rotation.get(2).getAsFloat() == 50.0f);
            }
            if (!json.has("parent")) {
                return false;
            }
            String parent = json.get("parent").getAsString();
            ref = parent.contains(":") ? parent : "minecraft:" + parent;
        }
        return false;
    }

    /** Alle Modelle, auf die eine Gegenstandsdefinition verweist, außer denen nur für das Inventar. */
    private static void models(JsonElement element, Set<String> out) {
        if (element.isJsonArray()) {
            element.getAsJsonArray().forEach(e -> models(e, out));
            return;
        }
        if (!element.isJsonObject()) {
            return;
        }
        JsonObject object = element.getAsJsonObject();
        if (object.has("when")) {
            JsonElement when = object.get("when");
            boolean gui = when.isJsonPrimitive() ? "gui".equals(when.getAsString())
                    : when.isJsonArray() && when.getAsJsonArray().asList().stream().anyMatch(w -> w.isJsonPrimitive() && "gui".equals(w.getAsString()));
            if (gui) {
                return;
            }
        }
        if (object.has("type") && object.has("model") && object.get("model").isJsonPrimitive()) {
            out.add(object.get("model").getAsString());
        }
        for (var entry : object.entrySet()) {
            if (!entry.getValue().isJsonPrimitive()) {
                models(entry.getValue(), out);
            }
        }
    }

    private static @Nullable JsonObject json(String resource) {
        try (InputStream in = Beta12GameTests.class.getResourceAsStream(resource)) {
            if (in == null) {
                return null;
            }
            JsonElement element = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            return element.isJsonObject() ? element.getAsJsonObject() : null;
        } catch (java.io.IOException | RuntimeException e) {
            return null;
        }
    }
}
