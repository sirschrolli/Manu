package io.github.sirschrolli.kingdomsatwar.client.dev;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import java.io.Reader;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Die Haltungsprüfung (seit 1.0 Beta 12, Szene {@code griff}): jeder Gegenstand der Mod, der eigens gehalten wird – 3D-Modell
 * „…_in_hand“, Relief, Bogen, Armbrust, Angel, Speer, Schild –, aus der eigenen Sicht und je vier auf Puppen von vorn, von der Seite
 * und von hinten; vor jeder Art die Gegenstücke von Minecraft zum Vergleich. Die Liste entsteht beim Spielen aus den Modellen.
 * Mit {@code -Dkingdomsatwar.grip=3d,waffe,…} nur diese Arten, mit {@code -Dkingdomsatwar.hold=…} nur diese Gegenstände, mit
 * {@code -Dkingdomsatwar.gripstep=n} von den übrigen Dingen (Reliefs) nur jedes n-te.
 */
final class GripShowcase {
    private GripShowcase() {}

    /** Ein Gegenstand und seine Art (wie er gehalten wird). */
    record Held(String id, String kind) {}

    /** Die Arten in der Reihenfolge der Bilder, je mit den Gegenstücken von Minecraft. */
    static final List<String> KINDS = List.of("3d", "waffe", "speer", "bogen", "armbrust", "angel", "schild", "ding");

    private static List<String> vanilla(String kind) {
        return switch (kind) {
            case "3d", "waffe" -> List.of("minecraft:iron_sword", "minecraft:iron_axe", "minecraft:iron_pickaxe", "minecraft:mace");
            case "speer" -> List.of("minecraft:trident", "minecraft:iron_spear");
            case "bogen" -> List.of("minecraft:bow");
            case "armbrust" -> List.of("minecraft:crossbow");
            case "angel" -> List.of("minecraft:fishing_rod");
            case "schild" -> List.of("minecraft:shield");
            default -> List.of("minecraft:apple", "minecraft:diamond", "minecraft:totem_of_undying");
        };
    }

    private static ServerPlayer player(ServerLevel any) {
        return any.getServer().getPlayerList().getPlayers().getFirst();
    }

    private static BlockPos origin(ServerLevel level) {
        level.getChunk(0, 0);
        return level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, new BlockPos(0, 0, 0));
    }

    private static Set<String> filter(String property) {
        String value = System.getProperty(property, "");
        return value.isBlank() ? Set.of() : Set.of(value.split(","));
    }

    private static String name(String id) {
        return id.substring(id.indexOf(':') + 1).toLowerCase(Locale.ROOT);
    }

    private static ItemStack stack(String id) {
        return new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(id)));
    }

    private static boolean shield(String id) {
        return id.endsWith("shield") || id.endsWith("buckler");
    }

    static void grip(Deque<Step> steps) {
        steps.add(Step.once(minecraft -> ShowcaseRunner.hideHand = false));
        for (String command : new String[] {"gamerule advance_time false", "time set 6000", "weather clear", "gamerule spawn_mobs false",
                "kill @e[type=!minecraft:player]", "clear", "effect clear @s", "gamemode creative"}) {
            steps.add(Step.command(command));
        }
        steps.add(Step.server(any -> {
            ServerPlayer player = player(any);
            ServerLevel level = any.getServer().overworld();
            BlockPos top = origin(level);
            Showcase.fill(level, top.offset(-16, -1, -16), top.offset(16, -1, 16), Blocks.SMOOTH_STONE.defaultBlockState());
            Showcase.fill(level, top.offset(-16, 0, -16), top.offset(16, 10, 16), Blocks.AIR.defaultBlockState());
            // eine helle Wand im Norden als ruhiger Hintergrund
            Showcase.fill(level, top.offset(-16, 0, -9), top.offset(16, 8, -9),
                    Blocks.CONCRETE.pick(net.minecraft.world.item.DyeColor.LIGHT_GRAY).defaultBlockState());
            player.teleportTo(level, top.getX() + 0.5, top.getY(), top.getZ() + 0.5, Set.of(), 180.0f, 8.0f, true);
        }));
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(400));
        // erst beim Spielen: welche Gegenstände wie gehalten werden (aus den Modellen des Spiels)
        steps.add(Step.once(minecraft -> {
            List<Held> held = collect(minecraft);
            Deque<Step> extra = new ArrayDeque<>();
            Set<String> kinds = filter("kingdomsatwar.grip");
            for (String kind : KINDS) {
                if (!kinds.isEmpty() && !kinds.contains(kind)) {
                    continue;
                }
                List<String> ids = new ArrayList<>(vanilla(kind));
                held.stream().filter(h -> h.kind().equals(kind)).forEach(h -> ids.add(h.id()));
                KingdomsAtWar.LOGGER.info("[Griff] {}: {} Gegenstände: {}", kind, ids.size(), String.join(" ", ids));
                firstPerson(extra, kind, ids);
                mannequins(extra, kind, ids);
            }
            extra.add(Step.once(mc -> KingdomsAtWar.LOGGER.info("[Showcase] griff fertig")));
            ShowcaseRunner.insertSteps(extra);
        }));
        steps.add(Step.quit());
    }

    /** Aus der eigenen Sicht: der Gegenstand in der Hand (Schilde in der zweiten Hand), mit Anzeige – sonst fehlt die Hand. */
    private static void firstPerson(Deque<Step> steps, String kind, List<String> ids) {
        steps.add(Step.once(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON)));
        steps.add(Step.server(any -> {
            ServerPlayer player = player(any);
            ServerLevel level = any.getServer().overworld();
            BlockPos top = origin(level);
            player.teleportTo(level, top.getX() + 0.5, top.getY(), top.getZ() + 0.5, Set.of(), 180.0f, 8.0f, true);
        }));
        steps.add(KitchenShowcase.handView());
        for (int i = 0; i < ids.size(); i++) {
            String id = ids.get(i);
            String shot = String.format(Locale.ROOT, "griff_%s_%03d_%s_ich", kind, i, name(id));
            steps.add(Step.server(any -> {
                ServerPlayer player = player(any);
                player.setItemInHand(InteractionHand.MAIN_HAND, shield(id) ? ItemStack.EMPTY : stack(id));
                player.setItemInHand(InteractionHand.OFF_HAND, shield(id) ? stack(id) : ItemStack.EMPTY);
            }));
            steps.add(Step.waitTicks(12));
            steps.add(Step.screenshot(shot));
        }
        steps.add(Step.server(any -> {
            ServerPlayer player = player(any);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        }));
    }

    /** Je vier Puppen in einer Reihe, die Namen darüber: von vorn, von ihrer rechten Seite (wo die Hand ist) und von hinten. */
    private static void mannequins(Deque<Step> steps, String kind, List<String> ids) {
        steps.add(Step.command("gamemode spectator"));
        steps.add(Step.hud(false));
        for (int start = 0; start < ids.size(); start += 4) {
            List<String> group = ids.subList(start, Math.min(ids.size(), start + 4));
            int batch = start / 4;
            steps.add(Step.server(any -> {
                ServerLevel level = any.getServer().overworld();
                BlockPos top = origin(level);
                for (int i = 0; i < group.size(); i++) {
                    String id = group.get(i);
                    double x = top.getX() + 0.5 + (i - 1.5) * 1.9;
                    String slot = shield(id) ? "offhand" : "mainhand";
                    level.getServer().getCommands().performPrefixedCommand(level.getServer().createCommandSourceStack().withSuppressedOutput(),
                            String.format(Locale.ROOT, "summon minecraft:mannequin %.2f %d %.2f {Rotation:[0f,0f],immovable:1b,hide_description:1b,"
                                    + "Tags:[\"kaw_grip\"],CustomName:\"%s\",CustomNameVisible:1b,equipment:{%s:{id:\"%s\",count:1}}}",
                                    x, top.getY(), top.getZ() - 3.4, name(id), slot, id));
                }
                player(any).teleportTo(level, top.getX() + 0.5, top.getY() + 0.3, top.getZ() + 0.3, Set.of(), 180.0f, 14.0f, true);
            }));
            steps.add(Step.waitTicks(10));
            steps.add(Step.screenshot(String.format(Locale.ROOT, "griff_%s_puppen%02d_1vorn", kind, batch)));
            steps.add(Step.command("execute as @e[tag=kaw_grip] at @s run tp @s ~ ~ ~ -90 0"));
            steps.add(Step.waitTicks(5));
            steps.add(Step.screenshot(String.format(Locale.ROOT, "griff_%s_puppen%02d_2seite", kind, batch)));
            steps.add(Step.command("execute as @e[tag=kaw_grip] at @s run tp @s ~ ~ ~ 180 0"));
            steps.add(Step.waitTicks(5));
            steps.add(Step.screenshot(String.format(Locale.ROOT, "griff_%s_puppen%02d_3hinten", kind, batch)));
            // fort ohne Staubwolke (die stünde sonst im nächsten Bild)
            steps.add(Step.server(any -> {
                List<net.minecraft.world.entity.Entity> gone = new ArrayList<>();
                any.getServer().overworld().getEntities().getAll().forEach(e -> {
                    if (e.entityTags().contains("kaw_grip")) {
                        gone.add(e);
                    }
                });
                gone.forEach(net.minecraft.world.entity.Entity::discard);
            }));
            steps.add(Step.waitTicks(2));
            KingdomsAtWar.LOGGER.info("[Griff] {} Puppen {}: {}", kind, batch, String.join(" ", group));
        }
        steps.add(Step.hud(true));
        steps.add(Step.command("gamemode creative"));
    }

    /**
     * Alle Gegenstände der Mod, die anders gehalten werden als ein flaches Bild: ihr Modell für die Hand (alles außer der Ansicht im
     * Inventar) ist ein 3D-Modell, ein Relief oder hat einen besonderen Elternteil (Bogen, Armbrust, Angel, Speer) – dazu die Schilde.
     */
    private static List<Held> collect(Minecraft minecraft) {
        Set<String> only = filter("kingdomsatwar.hold");
        int step = Math.max(1, Integer.getInteger("kingdomsatwar.gripstep", 1));
        List<Held> out = new ArrayList<>();
        int things = 0;
        for (Item item : BuiltInRegistries.ITEM) {
            Identifier key = BuiltInRegistries.ITEM.getKey(item);
            if (!KingdomsAtWar.MODID.equals(key.getNamespace())) {
                continue;
            }
            String id = key.toString();
            if (!only.isEmpty() && !only.contains(id) && !only.contains(key.getPath())) {
                continue;
            }
            Set<String> models = new LinkedHashSet<>();
            JsonElement definition = json(minecraft, Identifier.fromNamespaceAndPath(key.getNamespace(), "items/" + key.getPath() + ".json"));
            if (definition == null) {
                continue;
            }
            models(definition, models);
            String kind = shield(key.getPath()) ? "schild" : null;
            for (String model : models) {
                if (kind != null) {
                    break;
                }
                if (model.contains("_in_hand")) {
                    kind = "3d";
                    break;
                }
                JsonElement file = json(minecraft, modelFile(model));
                if (file == null || !file.isJsonObject()) {
                    continue;
                }
                JsonObject object = file.getAsJsonObject();
                String parent = object.has("parent") ? object.get("parent").getAsString() : "";
                kind = switch (parent) {
                    case "minecraft:item/handheld" -> "waffe";
                    case "minecraft:item/bow" -> "bogen";
                    case "minecraft:item/crossbow" -> "armbrust";
                    case "minecraft:item/handheld_rod" -> "angel";
                    case "minecraft:item/spear_in_hand", "minecraft:item/trident_in_hand" -> "speer";
                    default -> model.contains("/relief/") || object.has("display") ? "ding" : null;
                };
            }
            if (kind == null) {
                continue;
            }
            if (kind.equals("ding") && things++ % step != 0) {
                continue;
            }
            out.add(new Held(id, kind));
        }
        out.sort(java.util.Comparator.comparing(Held::id));
        return out;
    }

    private static Identifier modelFile(String model) {
        Identifier id = Identifier.parse(model);
        return Identifier.fromNamespaceAndPath(id.getNamespace(), "models/" + id.getPath() + ".json");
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
        boolean gui = object.has("when") && object.get("when").isJsonPrimitive() && "gui".equals(object.get("when").getAsString());
        if (gui) {
            return;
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

    private static @org.jspecify.annotations.Nullable JsonElement json(Minecraft minecraft, Identifier file) {
        var resource = minecraft.getResourceManager().getResource(file);
        if (resource.isEmpty()) {
            return null;
        }
        try (Reader reader = resource.get().openAsReader()) {
            return JsonParser.parseReader(reader);
        } catch (Exception e) {
            return null;
        }
    }
}
