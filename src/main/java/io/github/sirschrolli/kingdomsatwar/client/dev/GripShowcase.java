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
                Set<String> views = filter("kingdomsatwar.gripviews");
                if (views.isEmpty() || views.contains("ich")) {
                    firstPerson(extra, kind, ids);
                }
                if (views.isEmpty() || views.contains("puppen")) {
                    mannequins(extra, kind, ids);
                }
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
        boolean use = Set.of("schild", "bogen", "armbrust", "speer", "angel").contains(kind);
        boolean swing = Set.of("3d", "waffe").contains(kind);
        for (int i = 0; i < ids.size(); i++) {
            String id = ids.get(i);
            String shot = String.format(Locale.ROOT, "griff_%s_%03d_%s", kind, i, name(id));
            steps.add(Step.server(any -> {
                ServerPlayer player = player(any);
                player.setItemInHand(InteractionHand.MAIN_HAND, shield(id) ? ItemStack.EMPTY : stack(id));
                player.setItemInHand(InteractionHand.OFF_HAND, shield(id) ? stack(id) : ItemStack.EMPTY);
                player.getInventory().add(new ItemStack(net.minecraft.world.item.Items.ARROW, 8));
            }));
            // (bis der Gegenstand ganz in der Hand liegt – das Heben nach dem Wechseln dauert einen Augenblick)
            steps.add(Step.waitTicks(30));
            steps.add(Step.once(minecraft -> minecraft.gui.hud.clearTitles()));
            steps.add(Step.screenshot(shot + "_1ich"));
            if (use) {
                // beim Benutzen: Schild hoch, Bogen und Armbrust spannen, Speer ausholen, Angel auswerfen
                steps.add(Step.once(minecraft -> minecraft.options.keyUse.setDown(true)));
                steps.add(Step.waitTicks(14));
                steps.add(Step.screenshot(shot + "_2benutzen"));
                steps.add(Step.once(minecraft -> minecraft.options.keyUse.setDown(false)));
                steps.add(Step.waitTicks(8));
                steps.add(Step.command("kill @e[type=!minecraft:player]"));
            } else if (swing) {
                // mitten im Schlag
                steps.add(Step.once(minecraft -> net.minecraft.client.KeyMapping.click(minecraft.options.keyAttack.getKey())));
                steps.add(Step.waitTicks(2));
                steps.add(Step.screenshot(shot + "_2schlag"));
                steps.add(Step.waitTicks(8));
            }
        }
        steps.add(Step.server(any -> {
            ServerPlayer player = player(any);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        }));
    }

    /**
     * Je vier Puppen in einer Reihe, die Namen darüber: von vorn, von ihrer rechten Seite (wo die Hand ist) und von hinten. (Als
     * Zuschauer, mit Anzeige – ohne sie fehlten die Namen –, aber ohne Chat.)
     */
    private static void mannequins(Deque<Step> steps, String kind, List<String> ids) {
        steps.add(Step.command("gamemode spectator"));
        steps.add(KitchenShowcase.handView());
        // ein enger Blick von weiter weg (fast ohne Fluchtpunkt: was gerade nach vorn zeigt, sieht man auch so)
        steps.add(Step.once(minecraft -> minecraft.options.fov().set(30)));
        for (int start = 0; start < ids.size(); start += 4) {
            List<String> group = ids.subList(start, Math.min(ids.size(), start + 4));
            int batch = start / 4;
            steps.add(Step.server(any -> {
                ServerLevel level = any.getServer().overworld();
                BlockPos top = origin(level);
                for (int i = 0; i < group.size(); i++) {
                    String id = group.get(i);
                    double x = top.getX() + 0.5 + (i - 1.5) * 1.6;
                    String slot = shield(id) ? "offhand" : "mainhand";
                    level.getServer().getCommands().performPrefixedCommand(level.getServer().createCommandSourceStack().withSuppressedOutput(),
                            String.format(Locale.ROOT, "summon minecraft:mannequin %.2f %d %.2f {Rotation:[0f,0f],immovable:1b,hide_description:1b,"
                                    + "Tags:[\"kaw_grip\"],CustomName:\"%s\",CustomNameVisible:1b,equipment:{%s:{id:\"%s\",count:1}}}",
                                    x, top.getY(), top.getZ() - 2.6, name(id), slot, id));
                }
                player(any).teleportTo(level, top.getX() + 0.5, top.getY() - 0.55, top.getZ() + 6.4, Set.of(), 180.0f, 0.0f, true);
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
        steps.add(Step.once(minecraft -> minecraft.options.fov().set(70)));
        steps.add(Step.command("gamemode creative"));
    }

    /**
     * Ein Versuch (Szene {@code griffprobe}): Puppen mit Gegenständen in Komponenten-SNBT aus {@code -Dkingdomsatwar.gripprobe}
     * (durch „;“ getrennt, je {@code slot|Gegenstand mit Komponenten|Name}), von vorn, von der Seite und von hinten.
     */
    static void probe(Deque<Step> steps) {
        String[] entries = System.getProperty("kingdomsatwar.gripprobe", "").split(";");
        for (String command : new String[] {"gamerule advance_time false", "time set 6000", "weather clear", "gamerule spawn_mobs false",
                "kill @e[type=!minecraft:player]", "gamemode spectator"}) {
            steps.add(Step.command(command));
        }
        steps.add(Step.server(any -> {
            ServerLevel level = any.getServer().overworld();
            BlockPos top = origin(level);
            Showcase.fill(level, top.offset(-16, -1, -16), top.offset(16, -1, 16), Blocks.SMOOTH_STONE.defaultBlockState());
            Showcase.fill(level, top.offset(-16, 0, -16), top.offset(16, 10, 16), Blocks.AIR.defaultBlockState());
            Showcase.fill(level, top.offset(-16, 0, -9), top.offset(16, 8, -9),
                    Blocks.CONCRETE.pick(net.minecraft.world.item.DyeColor.LIGHT_GRAY).defaultBlockState());
            for (int i = 0; i < entries.length; i++) {
                String[] parts = entries[i].split("\\|");
                double x = top.getX() + 0.5 + (i - (entries.length - 1) / 2.0) * 1.6;
                level.getServer().getCommands().performPrefixedCommand(level.getServer().createCommandSourceStack().withSuppressedOutput(),
                        String.format(Locale.ROOT, "summon minecraft:mannequin %.2f %d %.2f {Rotation:[0f,0f],immovable:1b,hide_description:1b,"
                                + "Tags:[\"kaw_grip\"],CustomName:\"%s\",CustomNameVisible:1b,equipment:{%s:%s}}",
                                x, top.getY(), top.getZ() - 2.6, parts.length > 2 ? parts[2] : "" + i, parts[0], parts[1]));
            }
            player(any).teleportTo(level, top.getX() + 0.5, top.getY() - 0.55, top.getZ() + 6.4, Set.of(), 180.0f, 0.0f, true);
        }));
        steps.add(KitchenShowcase.handView());
        steps.add(Step.once(minecraft -> minecraft.options.fov().set(30)));
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(400));
        steps.add(Step.screenshot("probe_1vorn"));
        steps.add(Step.command("execute as @e[tag=kaw_grip] at @s run tp @s ~ ~ ~ -90 0"));
        steps.add(Step.waitTicks(5));
        steps.add(Step.screenshot("probe_2seite"));
        steps.add(Step.command("execute as @e[tag=kaw_grip] at @s run tp @s ~ ~ ~ 180 0"));
        steps.add(Step.waitTicks(5));
        steps.add(Step.screenshot("probe_3hinten"));
        steps.add(Step.command("execute as @e[tag=kaw_grip] at @s run tp @s ~ ~ ~ 90 0"));
        steps.add(Step.waitTicks(5));
        steps.add(Step.screenshot("probe_4links"));
        steps.add(Step.once(minecraft -> minecraft.options.fov().set(70)));
        steps.add(Step.quit());
    }

    /** Die langen Waffen: Speere, Lanzen, Dreizacke, Hellebarde und Stäbe – vorweg Speer und Dreizack von Minecraft. */
    static final List<String> LONG = List.of("minecraft:iron_spear", "minecraft:trident",
            "kingdomsatwar:glut_spear", "kingdomsatwar:tide_spear", "kingdomsatwar:star_lance", "kingdomsatwar:world_spear",
            "kingdomsatwar:frost_spear", "kingdomsatwar:javelin", "kingdomsatwar:knight_lance", "kingdomsatwar:storm_trident",
            "kingdomsatwar:steel_halberd", "kingdomsatwar:aetherit_staff", "kingdomsatwar:sea_witch_staff",
            "kingdomsatwar:shepherd_crook", "kingdomsatwar:soul_scythe", "kingdomsatwar:creator_scepter");

    /**
     * Wie die eigene Figur lange Waffen hält (Szene {@code griff_f5}, seit 1.0 Beta 12): mit F5 von hinten und von vorn, dazu von
     * ihrer rechten Seite (die Kamera sitzt dann in einem unsichtbaren Rüstungsständer) – ruhig, beim Ausholen und mitten im Stoß.
     * Mit {@code -Dkingdomsatwar.hold=…} nur diese Gegenstände.
     */
    static void thirdPerson(Deque<Step> steps) {
        for (String command : new String[] {"gamerule advance_time false", "time set 6000", "weather clear", "gamerule spawn_mobs false",
                "kill @e[type=!minecraft:player]", "clear", "effect clear @s", "gamemode creative"}) {
            steps.add(Step.command(command));
        }
        steps.add(Step.server(any -> {
            ServerLevel level = any.getServer().overworld();
            BlockPos top = origin(level);
            Showcase.fill(level, top.offset(-16, -1, -16), top.offset(16, -1, 16), Blocks.SMOOTH_STONE.defaultBlockState());
            Showcase.fill(level, top.offset(-16, 0, -16), top.offset(16, 10, 16), Blocks.AIR.defaultBlockState());
            Showcase.fill(level, top.offset(-16, 0, -9), top.offset(16, 8, -9),
                    Blocks.CONCRETE.pick(net.minecraft.world.item.DyeColor.LIGHT_GRAY).defaultBlockState());
            Showcase.fill(level, top.offset(-9, 0, -16), top.offset(-9, 8, 16),
                    Blocks.CONCRETE.pick(net.minecraft.world.item.DyeColor.LIGHT_GRAY).defaultBlockState());
            // die Kamera für die Seite: ein unsichtbarer Rüstungsständer rechts neben der Figur, der zu ihr hinsieht (nach Westen)
            level.getServer().getCommands().performPrefixedCommand(level.getServer().createCommandSourceStack().withSuppressedOutput(),
                    String.format(Locale.ROOT, "summon minecraft:armor_stand %.2f %.2f %.2f {Invisible:1b,Marker:1b,NoGravity:1b,"
                            + "Tags:[\"kaw_cam\"],Rotation:[90f,0f]}", top.getX() + 3.4, top.getY() + 1.0, top.getZ() - 0.2));
            ServerPlayer player = player(any);
            player.teleportTo(level, top.getX() + 0.5, top.getY(), top.getZ() + 0.5, Set.of(), 180.0f, 8.0f, true);
        }));
        steps.add(Step.waitTicks(40));
        steps.add(Step.waitForChunks(400));
        steps.add(Step.once(minecraft -> ShowcaseRunner.hideHand = true));
        steps.add(Step.hud(false));
        Set<String> only = filter("kingdomsatwar.hold");
        List<String> ids = only.isEmpty() ? LONG
                : only.stream().map(id -> id.contains(":") ? id : KingdomsAtWar.MODID + ":" + id).sorted().toList();
        for (int i = 0; i < ids.size(); i++) {
            String id = ids.get(i);
            String shot = String.format(Locale.ROOT, "f5_%02d_%s", i, name(id));
            steps.add(Step.server(any -> {
                ServerPlayer player = player(any);
                ServerLevel level = any.getServer().overworld();
                BlockPos top = origin(level);
                player.teleportTo(level, top.getX() + 0.5, top.getY(), top.getZ() + 0.5, Set.of(), 180.0f, 8.0f, true);
                player.setItemInHand(InteractionHand.MAIN_HAND, stack(id));
                player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
            }));
            steps.add(view(CameraType.THIRD_PERSON_BACK, false));
            steps.add(Step.waitTicks(3));
            // der Körper folgt dem Kopf im Stehen nur träge – nach dem Versetzen gerade ausrichten (sonst steht er schräg im Bild)
            steps.add(Step.once(minecraft -> {
                minecraft.player.setYBodyRot(180.0f);
                minecraft.player.yBodyRotO = 180.0f;
                minecraft.player.setYHeadRot(180.0f);
                minecraft.player.yHeadRotO = 180.0f;
            }));
            steps.add(Step.waitTicks(27));
            steps.add(Step.screenshot(shot + "_1hinten"));
            steps.add(view(CameraType.THIRD_PERSON_FRONT, false));
            steps.add(Step.waitTicks(2));
            steps.add(Step.screenshot(shot + "_2vorn"));
            steps.add(view(CameraType.FIRST_PERSON, true));
            steps.add(Step.waitTicks(2));
            steps.add(Step.screenshot(shot + "_3seite"));
            // ausholen (die rechte Maustaste gedrückt halten; die Figur steuert dabei die Kamera, nicht der Rüstungsständer)
            steps.add(view(CameraType.THIRD_PERSON_BACK, false));
            steps.add(Step.once(minecraft -> minecraft.options.keyUse.setDown(true)));
            steps.add(Step.waitTicks(14));
            steps.add(Step.screenshot(shot + "_4hinten_ausholen"));
            steps.add(view(CameraType.FIRST_PERSON, true));
            steps.add(Step.waitTicks(1));
            steps.add(Step.screenshot(shot + "_5seite_ausholen"));
            // erst aus der Hand nehmen, dann loslassen – sonst flöge der Wurfspeer davon
            steps.add(Step.server(any -> player(any).setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY)));
            steps.add(Step.waitTicks(2));
            steps.add(Step.once(minecraft -> minecraft.options.keyUse.setDown(false)));
            steps.add(view(CameraType.THIRD_PERSON_BACK, false));
            steps.add(Step.server(any -> player(any).setItemInHand(InteractionHand.MAIN_HAND, stack(id))));
            steps.add(Step.waitTicks(30));
            // mitten im Stoß (die Figur zielt dabei ins Leere)
            steps.add(Step.once(minecraft -> net.minecraft.client.KeyMapping.click(minecraft.options.keyAttack.getKey())));
            steps.add(view(CameraType.FIRST_PERSON, true));
            steps.add(Step.waitTicks(2));
            steps.add(Step.screenshot(shot + "_6seite_stoss"));
            steps.add(view(CameraType.THIRD_PERSON_BACK, false));
            steps.add(Step.waitTicks(10));
            steps.add(Step.command("kill @e[type=!minecraft:player,tag=!kaw_cam]"));
            KingdomsAtWar.LOGGER.info("[Griff] F5 {}: {}", i, id);
        }
        steps.add(view(CameraType.FIRST_PERSON, false));
        steps.add(Step.command("kill @e[type=!minecraft:player]"));
        steps.add(Step.once(minecraft -> KingdomsAtWar.LOGGER.info("[Showcase] griff_f5 fertig")));
        steps.add(Step.quit());
    }

    /** Die Kamera: an der eigenen Figur (mit dieser Ansicht) oder im Rüstungsständer „kaw_cam“ rechts neben ihr. */
    private static Step view(CameraType type, boolean side) {
        return Step.once(minecraft -> {
            minecraft.options.setCameraType(type);
            net.minecraft.world.entity.Entity camera = minecraft.player;
            if (side && minecraft.level != null) {
                for (net.minecraft.world.entity.Entity entity : minecraft.level.entitiesForRendering()) {
                    if (entity instanceof net.minecraft.world.entity.decoration.ArmorStand stand && stand.isMarker()
                            && entity.distanceToSqr(minecraft.player) < 36.0) {
                        camera = entity;
                    }
                }
            }
            minecraft.setCameraEntity(camera);
        });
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
            String kind = shield(key.getPath()) ? "schild" : models.stream().anyMatch(m -> m.contains("_in_hand")) ? "3d" : null;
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
        // die Fälle nur fürs Inventar (auch zusammen mit Boden, Rahmen und Regal)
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
