package io.github.sirschrolli.kingdomsatwar.client.dev;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.serialization.JsonOps;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.AABB;

/**
 * Für die Bedrock-Fassung (seit 22. Dezember 2026): schreibt alles, was sich aus den fertigen JSON-Dateien nicht ablesen lässt, in einen
 * Ordner – die Modelle aller Wesen mit ihren Bewegungen (abgetastet: das Modell stellt sich für viele Zeitpunkte hin, und jede
 * Änderung seiner Teile wird notiert), dazu Werte von Gegenständen, Blöcken und Wesen. Die Umwandler unter {@code bedrock/tools} lesen das.
 *
 * <p>Aufruf: Szene {@code bedrock} mit {@code -Dkingdomsatwar.bedrock=ORDNER} (Teile: {@code bedrock_modelle}, {@code bedrock_werte}).
 */
final class BedrockExport {
    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();
    private static final float EPSILON = 1.0e-4f;
    /** So lange wird das Stehen abgetastet (Ticks). */
    private static final int IDLE = 480;
    /** Schritte: so weit läuft das Wesen (Einheiten von {@code walkAnimationPos}) in so vielen Proben. */
    private static final float WALK = 37.699112f;
    private static final int WALK_SAMPLES = 128;
    private static final int GESTURE = 240;

    private BedrockExport() {}

    static void export(Deque<Step> steps, String part) {
        steps.add(Step.waitTicks(20));
        if (part.isEmpty() || part.equals("werte")) {
            steps.add(Step.server(BedrockExport::values));
        }
        if (part.isEmpty() || part.equals("modelle")) {
            steps.add(Step.once(minecraft -> models(minecraft)));
        }
        steps.add(Step.waitTicks(40));
    }

    static Path folder(String name) {
        Path folder = Path.of(System.getProperty("kingdomsatwar.bedrock", "bedrock_export")).resolve(name);
        try {
            Files.createDirectories(folder);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        return folder;
    }

    static void write(Path file, JsonElement json) {
        try {
            Files.writeString(file, GSON.toJson(json), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    // =====================================================================================
    // Werte: Gegenstände, Blöcke, Wesen
    // =====================================================================================

    private static void values(ServerLevel level) {
        Path out = folder("werte");
        write(out.resolve("items.json"), items(level));
        write(out.resolve("blocks.json"), blocks());
        write(out.resolve("entities.json"), entities(level));
        write(out.resolve("tabs.json"), tabs(level));
        KingdomsAtWar.LOGGER.info("[Bedrock] Werte geschrieben nach {}", out);
    }

    private static JsonObject items(ServerLevel level) {
        JsonObject all = new JsonObject();
        var ops = RegistryOps.create(JsonOps.INSTANCE, level.registryAccess());
        for (Item item : BuiltInRegistries.ITEM) {
            Identifier id = BuiltInRegistries.ITEM.getKey(item);
            if (!id.getNamespace().equals(KingdomsAtWar.MODID)) {
                continue;
            }
            JsonObject json = new JsonObject();
            json.add("class", chain(item.getClass(), Item.class));
            json.addProperty("name", item.getDescriptionId());
            if (item instanceof BlockItem block) {
                json.addProperty("block", BuiltInRegistries.BLOCK.getKey(block.getBlock()).toString());
            }
            try {
                DataComponentMap.CODEC.encodeStart(ops, item.components()).result().ifPresent(c -> json.add("components", c));
            } catch (RuntimeException e) {
                json.addProperty("error", String.valueOf(e));
            }
            try {
                JsonArray lines = new JsonArray();
                List<Component> tooltip = new ItemStack(item).getTooltipLines(Item.TooltipContext.of(level), null, TooltipFlag.NORMAL);
                for (int i = 1; i < tooltip.size(); i++) {
                    ComponentSerialization.CODEC.encodeStart(ops, tooltip.get(i)).result().ifPresent(lines::add);
                }
                json.add("tooltip", lines);
            } catch (RuntimeException e) {
                json.addProperty("tooltip_error", String.valueOf(e));
            }
            all.add(id.toString(), json);
        }
        return all;
    }

    private static JsonArray tabs(ServerLevel level) {
        // (gefüllt werden die Reiter sonst erst, wenn jemand den Kreativ-Bildschirm öffnet)
        net.minecraft.world.item.CreativeModeTabs.tryRebuildTabContents(level.enabledFeatures(), true, level.registryAccess());
        JsonArray all = new JsonArray();
        for (CreativeModeTab tab : BuiltInRegistries.CREATIVE_MODE_TAB) {
            Identifier id = BuiltInRegistries.CREATIVE_MODE_TAB.getKey(tab);
            if (id == null || !id.getNamespace().equals(KingdomsAtWar.MODID)) {
                continue;
            }
            JsonObject json = new JsonObject();
            json.addProperty("id", id.toString());
            json.addProperty("title", tab.getDisplayName().getString());
            json.addProperty("icon", BuiltInRegistries.ITEM.getKey(tab.getIconItem().getItem()).toString());
            JsonArray list = new JsonArray();
            for (ItemStack stack : tab.getDisplayItems()) {
                list.add(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
            }
            json.add("items", list);
            all.add(json);
        }
        return all;
    }

    private static JsonObject blocks() {
        JsonObject all = new JsonObject();
        for (Block block : BuiltInRegistries.BLOCK) {
            Identifier id = BuiltInRegistries.BLOCK.getKey(block);
            if (!id.getNamespace().equals(KingdomsAtWar.MODID)) {
                continue;
            }
            JsonObject json = new JsonObject();
            BlockState base = block.defaultBlockState();
            json.add("class", chain(block.getClass(), Block.class));
            json.addProperty("name", block.getDescriptionId());
            json.addProperty("hardness", base.getDestroySpeed(EmptyBlockGetter.INSTANCE, BlockPos.ZERO));
            json.addProperty("resistance", block.getExplosionResistance());
            json.addProperty("needs_tool", base.requiresCorrectToolForDrops());
            json.addProperty("friction", block.getFriction());
            json.addProperty("speed", block.getSpeedFactor());
            json.addProperty("jump", block.getJumpFactor());
            json.addProperty("piston", String.valueOf(base.getPistonPushReaction()));
            json.addProperty("map_color", String.format("#%06x", base.getMapColor(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).col & 0xFFFFFF));
            json.addProperty("burns", base.ignitedByLava());
            json.addProperty("ticks", base.isRandomlyTicking());
            json.addProperty("block_entity", block instanceof EntityBlock);
            json.addProperty("render", String.valueOf(base.getRenderShape()));
            var sound = base.getSoundType();
            JsonObject sounds = new JsonObject();
            sounds.addProperty("break", sound(sound.getBreakSound()));
            sounds.addProperty("step", sound(sound.getStepSound()));
            sounds.addProperty("place", sound(sound.getPlaceSound()));
            sounds.addProperty("hit", sound(sound.getHitSound()));
            sounds.addProperty("volume", sound.getVolume());
            sounds.addProperty("pitch", sound.getPitch());
            json.add("sound", sounds);
            JsonObject properties = new JsonObject();
            for (Property<?> property : block.getStateDefinition().getProperties()) {
                JsonArray values = new JsonArray();
                possible(property).forEach(values::add);
                properties.add(property.getName(), values);
            }
            json.add("properties", properties);
            json.add("default", state(base));
            // Zustände, die sich in Form, Licht oder Deckkraft gleichen, stehen zusammen
            Map<String, JsonArray> groups = new LinkedHashMap<>();
            for (BlockState state : block.getStateDefinition().getPossibleStates()) {
                JsonObject look = new JsonObject();
                look.addProperty("light", state.getLightEmission());
                look.addProperty("occludes", state.canOcclude());
                look.add("shape", boxes(state, false));
                look.add("collision", boxes(state, true));
                groups.computeIfAbsent(GSON.toJson(look), k -> new JsonArray()).add(state(state));
            }
            JsonArray looks = new JsonArray();
            groups.forEach((look, states) -> {
                JsonObject entry = GSON.fromJson(look, JsonObject.class);
                if (groups.size() > 1) {
                    entry.add("states", states);
                }
                looks.add(entry);
            });
            json.add("looks", looks);
            all.add(id.toString(), json);
        }
        return all;
    }

    private static <T extends Comparable<T>> List<String> possible(Property<T> property) {
        return property.getPossibleValues().stream().map(property::getName).toList();
    }

    private static JsonObject state(BlockState state) {
        JsonObject json = new JsonObject();
        for (Property<?> property : state.getProperties()) {
            json.addProperty(property.getName(), value(state, property));
        }
        return json;
    }

    private static <T extends Comparable<T>> String value(BlockState state, Property<T> property) {
        return property.getName(state.getValue(property));
    }

    private static JsonArray boxes(BlockState state, boolean collision) {
        JsonArray list = new JsonArray();
        try {
            var shape = collision ? state.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO) : state.getShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
            for (AABB box : shape.toAabbs()) {
                JsonArray b = new JsonArray();
                for (double d : new double[] {box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ}) {
                    b.add(round(d * 16.0));
                }
                list.add(b);
            }
        } catch (RuntimeException e) {
            list.add("?");
        }
        return list;
    }

    private static JsonObject entities(ServerLevel level) {
        JsonObject all = new JsonObject();
        // je Lebewesen (auch die von Minecraft) ein Muster: Daran wird geprüft, wen ein Wesen angreift oder flieht
        List<LivingEntity> samples = new ArrayList<>();
        for (EntityType<?> type : BuiltInRegistries.ENTITY_TYPE) {
            try {
                if (type.create(level, EntitySpawnReason.COMMAND) instanceof LivingEntity living) {
                    samples.add(living);
                }
            } catch (RuntimeException e) {
                // dann eben ohne dieses
            }
        }
        for (EntityType<?> type : BuiltInRegistries.ENTITY_TYPE) {
            Identifier id = BuiltInRegistries.ENTITY_TYPE.getKey(type);
            if (!id.getNamespace().equals(KingdomsAtWar.MODID)) {
                continue;
            }
            JsonObject json = new JsonObject();
            json.addProperty("name", type.getDescriptionId());
            json.addProperty("category", String.valueOf(type.getCategory()));
            json.addProperty("width", type.getWidth());
            json.addProperty("height", type.getHeight());
            json.addProperty("fire_immune", type.fireImmune());
            type.getDefaultLootTable().ifPresent(key -> json.addProperty("loot", key.identifier().toString()));
            Entity entity = null;
            try {
                entity = type.create(level, EntitySpawnReason.COMMAND);
            } catch (RuntimeException e) {
                json.addProperty("error", String.valueOf(e));
            }
            if (entity != null) {
                json.add("class", chain(entity.getClass(), Entity.class));
                json.addProperty("eye", entity.getEyeHeight());
                json.add("interfaces", interfaces(entity.getClass()));
                json.add("data", fields(entity));
            }
            json.addProperty("no_gravity", entity != null && entity.isNoGravity());
            if (net.minecraft.world.entity.SpawnPlacements.hasPlacement(type)) {
                json.addProperty("placement", placement(net.minecraft.world.entity.SpawnPlacements.getPlacementType(type)));
                json.addProperty("heightmap", String.valueOf(net.minecraft.world.entity.SpawnPlacements.getHeightmapType(type)));
            }
            if (entity instanceof LivingEntity living) {
                json.addProperty("undead", living.typeHolder().is(net.minecraft.tags.EntityTypeTags.UNDEAD));
                json.addProperty("arthropod", living.typeHolder().is(net.minecraft.tags.EntityTypeTags.ARTHROPOD));
                json.addProperty("aquatic", living.typeHolder().is(net.minecraft.tags.EntityTypeTags.AQUATIC));
                json.addProperty("breathes_water", living.canBreatheUnderwater());
                JsonObject attributes = new JsonObject();
                @SuppressWarnings("unchecked")
                AttributeSupplier supplier = DefaultAttributes.hasSupplier(type) ? DefaultAttributes.getSupplier((EntityType<? extends LivingEntity>) type) : null;
                if (supplier != null) {
                    BuiltInRegistries.ATTRIBUTE.listElements().forEach(attribute -> {
                        if (living.getAttribute(attribute) != null) {
                            attributes.add(attribute.key().identifier().toString(), round(living.getAttributeBaseValue(attribute)));
                        }
                    });
                }
                json.add("attributes", attributes);
                JsonObject sounds = new JsonObject();
                sounds.addProperty("hurt", soundOf(living, "getHurtSound", level));
                sounds.addProperty("death", soundOf(living, "getDeathSound", level));
                sounds.addProperty("ambient", soundOf(living, "getAmbientSound", level));
                json.add("sounds", sounds);
            }
            if (entity instanceof Mob mob) {
                json.add("goals", goals(mob, "goalSelector", level, samples));
                json.add("targets", goals(mob, "targetSelector", level, samples));
                json.addProperty("navigation", mob.getNavigation().getClass().getSimpleName());
                json.addProperty("move_control", mob.getMoveControl().getClass().getSimpleName());
                json.addProperty("ambient_interval", mob.getAmbientSoundInterval());
                json.addProperty("cluster", mob.getMaxSpawnClusterSize());
                Field xp = find(mob.getClass(), "xpReward");
                try {
                    json.addProperty("xp", xp == null ? 0 : xp.getInt(mob));
                } catch (IllegalAccessException e) {
                    json.addProperty("xp", 0);
                }
                if (mob instanceof net.minecraft.world.entity.animal.Animal animal) {
                    json.add("food", matching(animal::isFood));
                }
                JsonObject hands = new JsonObject();
                try {
                    mob.finalizeSpawn(level, level.getCurrentDifficultyAt(BlockPos.ZERO), EntitySpawnReason.COMMAND, null);
                    for (var slot : net.minecraft.world.entity.EquipmentSlot.values()) {
                        ItemStack stack = mob.getItemBySlot(slot);
                        if (!stack.isEmpty()) {
                            hands.addProperty(slot.getName(), BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
                        }
                    }
                } catch (RuntimeException e) {
                    hands.addProperty("error", String.valueOf(e));
                }
                json.add("equipment", hands);
            }
            if (entity != null) {
                entity.discard();
            }
            all.add(id.toString(), json);
        }
        return all;
    }

    private static String placement(net.minecraft.world.entity.SpawnPlacementType type) {
        return type == net.minecraft.world.entity.SpawnPlacementTypes.IN_WATER ? "water"
                : type == net.minecraft.world.entity.SpawnPlacementTypes.IN_LAVA ? "lava"
                : type == net.minecraft.world.entity.SpawnPlacementTypes.ON_GROUND ? "ground" : "any";
    }

    /** Alle Gegenstände, die eine Bedingung erfüllen (Futter, Lockmittel). */
    private static JsonArray matching(java.util.function.Predicate<ItemStack> test) {
        JsonArray list = new JsonArray();
        for (Item item : BuiltInRegistries.ITEM) {
            try {
                if (test.test(new ItemStack(item))) {
                    list.add(BuiltInRegistries.ITEM.getKey(item).toString());
                }
            } catch (RuntimeException e) {
                break;
            }
        }
        return list;
    }

    /** Wen meint ein Ziel (angreifen, fliehen, anschauen)? Die Klasse und alle Muster, die sie und ihre Bedingung erfüllen. */
    private static void whom(Object goal, JsonObject json, Mob mob, ServerLevel level, List<LivingEntity> samples) {
        for (String name : new String[] {"targetType", "avoidClass", "lookAtType"}) {
            Field field = find(goal.getClass(), name);
            if (field == null) {
                continue;
            }
            try {
                Class<?> wanted = (Class<?>) field.get(goal);
                json.addProperty("whom", wanted.getName().replace("io.github.sirschrolli.kingdomsatwar.", "kaw."));
                if (name.equals("lookAtType")) {
                    continue;
                }
                Field conditions = find(goal.getClass(), name.equals("targetType") ? "targetConditions" : "avoidEntityTargeting");
                var test = conditions == null ? null : (net.minecraft.world.entity.ai.targeting.TargetingConditions) conditions.get(goal);
                JsonArray hits = new JsonArray();
                for (LivingEntity sample : samples) {
                    if (!wanted.isInstance(sample)) {
                        continue;
                    }
                    try {
                        sample.setPos(mob.position());
                        if (test == null || test.copy().ignoreLineOfSight().test(level, mob, sample)) {
                            hits.add(BuiltInRegistries.ENTITY_TYPE.getKey(sample.getType()).toString());
                        }
                    } catch (RuntimeException e) {
                        // Bedingung braucht mehr als ein Muster
                    }
                }
                json.add("hits", hits);
            } catch (ReflectiveOperationException | RuntimeException e) {
                json.addProperty("whom_error", String.valueOf(e));
            }
        }
        Field items = goal instanceof net.minecraft.world.entity.ai.goal.TemptGoal ? find(goal.getClass(), "items") : null;
        if (items != null) {
            try {
                @SuppressWarnings("unchecked")
                var test = (java.util.function.Predicate<ItemStack>) items.get(goal);
                json.add("items", matching(test));
            } catch (ReflectiveOperationException | RuntimeException e) {
                json.addProperty("items_error", String.valueOf(e));
            }
        }
    }

    private static JsonArray goals(Mob mob, String selector, ServerLevel level, List<LivingEntity> samples) {
        JsonArray list = new JsonArray();
        try {
            Field field = Mob.class.getDeclaredField(selector);
            field.setAccessible(true);
            var goals = (net.minecraft.world.entity.ai.goal.GoalSelector) field.get(mob);
            goals.getAvailableGoals().stream().sorted(java.util.Comparator.comparingInt(net.minecraft.world.entity.ai.goal.WrappedGoal::getPriority)).forEach(goal -> {
                JsonObject json = new JsonObject();
                json.addProperty("priority", goal.getPriority());
                json.add("class", chain(goal.getGoal().getClass(), Object.class));
                json.add("fields", fields(goal.getGoal()));
                whom(goal.getGoal(), json, mob, level, samples);
                list.add(json);
            });
        } catch (ReflectiveOperationException | RuntimeException e) {
            list.add(String.valueOf(e));
        }
        return list;
    }

    /** Zahlen, Wahrheitswerte und Texte in den Feldern eines Objekts (ohne die von Minecraft selbst). */
    private static JsonObject fields(Object object) {
        JsonObject json = new JsonObject();
        for (Class<?> c = object.getClass(); c != null && c != Entity.class && c != LivingEntity.class && c != Mob.class && c != Object.class; c = c.getSuperclass()) {
            for (Field field : c.getDeclaredFields()) {
                if (Modifier.isStatic(field.getModifiers()) || !(field.getType().isPrimitive() || field.getType().isEnum() || field.getType() == String.class)) {
                    continue;
                }
                try {
                    field.setAccessible(true);
                    Object value = field.get(object);
                    if (value instanceof Number number) {
                        json.addProperty(field.getName(), number);
                    } else if (value instanceof Boolean bool) {
                        json.addProperty(field.getName(), bool);
                    } else if (value != null) {
                        json.addProperty(field.getName(), String.valueOf(value));
                    }
                } catch (ReflectiveOperationException | RuntimeException e) {
                    // nicht wichtig genug
                }
            }
        }
        return json;
    }

    private static String soundOf(LivingEntity entity, String name, ServerLevel level) {
        for (Class<?> c = entity.getClass(); c != null; c = c.getSuperclass()) {
            for (Method method : c.getDeclaredMethods()) {
                if (!method.getName().equals(name) || method.getReturnType() != SoundEvent.class) {
                    continue;
                }
                try {
                    method.setAccessible(true);
                    Object sound = method.getParameterCount() == 0 ? method.invoke(entity) : method.invoke(entity, level.damageSources().generic());
                    return sound instanceof SoundEvent event ? sound(event) : "";
                } catch (ReflectiveOperationException | RuntimeException e) {
                    return "";
                }
            }
        }
        return "";
    }

    private static String sound(SoundEvent event) {
        return event == null ? "" : event.location().toString();
    }

    private static JsonArray chain(Class<?> type, Class<?> end) {
        JsonArray list = new JsonArray();
        for (Class<?> c = type; c != null && c != end; c = c.getSuperclass()) {
            list.add(c.getName().replace("io.github.sirschrolli.kingdomsatwar.", "kaw."));
        }
        return list;
    }

    private static JsonArray interfaces(Class<?> type) {
        Set<String> names = new LinkedHashSet<>();
        for (Class<?> c = type; c != null; c = c.getSuperclass()) {
            for (Class<?> i : c.getInterfaces()) {
                names.add(i.getSimpleName());
            }
        }
        JsonArray list = new JsonArray();
        names.forEach(list::add);
        return list;
    }

    // =====================================================================================
    // Modelle
    // =====================================================================================

    private static void models(Minecraft minecraft) {
        Path out = folder("modelle");
        JsonArray problems = new JsonArray();
        int done = 0;
        for (EntityType<?> type : BuiltInRegistries.ENTITY_TYPE) {
            Identifier id = BuiltInRegistries.ENTITY_TYPE.getKey(type);
            if (!id.getNamespace().equals(KingdomsAtWar.MODID)) {
                continue;
            }
            try {
                JsonObject json = model(minecraft, type);
                if (json != null) {
                    write(out.resolve(id.getPath() + ".json"), json);
                    done++;
                } else {
                    problems.add(id.getPath() + ": kein Modell");
                }
            } catch (ReflectiveOperationException | RuntimeException | StackOverflowError e) {
                StackTraceElement at = e.getStackTrace().length > 0 ? e.getStackTrace()[0] : null;
                problems.add(id.getPath() + ": " + e + " @ " + at);
            }
        }
        write(out.resolve("_probleme.json"), problems);
        KingdomsAtWar.LOGGER.info("[Bedrock] {} Modelle geschrieben, {} ohne ({})", done, problems.size(), out);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static JsonObject model(Minecraft minecraft, EntityType<?> type) throws ReflectiveOperationException {
        Entity entity = type.create(minecraft.level, EntitySpawnReason.COMMAND);
        if (entity == null) {
            return null;
        }
        entity.setId(1_000_000 + BuiltInRegistries.ENTITY_TYPE.getId(type));   // (nie in der Welt: Die Nummer vergibt sonst das Hinzufügen)
        entity.setPos(minecraft.player.getX(), minecraft.player.getY(), minecraft.player.getZ());
        EntityRenderer renderer = minecraft.getEntityRenderDispatcher().getRenderer(entity);
        JsonObject json = new JsonObject();
        json.addProperty("renderer", renderer.getClass().getName().replace("io.github.sirschrolli.kingdomsatwar.", "kaw."));
        EntityRenderState state = renderer.createRenderState(entity, 0.0f);
        json.addProperty("state", state.getClass().getName().replace("io.github.sirschrolli.kingdomsatwar.", "kaw."));
        if (!(renderer instanceof LivingEntityRenderer living) || !(state instanceof LivingEntityRenderState livingState)) {
            // Geschosse, Fahrzeuge, Zeichen am Boden: alle Modelle, die der Zeichner hält, in Ruhe
            JsonObject models = new JsonObject();
            held(renderer, models, state);
            json.add("models", models);
            json.add("state_fields", fields(state));
            return models.size() == 0 ? null : json;
        }
        EntityModel model = living.getModel();
        json.addProperty("model", model.getClass().getName().replace("io.github.sirschrolli.kingdomsatwar.", "kaw."));
        Object texture = living.getTextureLocation(livingState);
        json.addProperty("texture", String.valueOf(texture));
        json.add("textures", textures(living, livingState, entity));
        PoseStack pose = new PoseStack();
        Method scale = LivingEntityRenderer.class.getDeclaredMethod("scale", LivingEntityRenderState.class, PoseStack.class);
        scale.setAccessible(true);
        scale.invoke(living, livingState, pose);
        json.add("scale", round(pose.last().pose().m00()));
        json.add("state_scale", round(livingState.scale));
        calm(livingState);
        Rig rig = new Rig(model.root());
        model.setupAnim(livingState);
        json.add("geometry", rig.geometry());
        json.add("texture_size", rig.textureSize());

        JsonObject animations = new JsonObject();
        Sampler sampler = new Sampler(rig, model, livingState);
        animations.add("idle", sampler.series(IDLE, i -> livingState.ageInTicks = i));
        livingState.ageInTicks = 0.0f;
        for (float speed : new float[] {1.0f, 0.4f}) {
            animations.add(speed == 1.0f ? "walk" : "walk_slow", sampler.series(WALK_SAMPLES, i -> {
                livingState.walkAnimationPos = WALK * i / WALK_SAMPLES;
                livingState.walkAnimationSpeed = speed;
            }));
        }
        livingState.walkAnimationPos = 0.0f;
        livingState.walkAnimationSpeed = 0.0f;
        animations.add("look_yaw", sampler.series(3, i -> livingState.yRot = (i - 1) * 30.0f));
        livingState.yRot = 0.0f;
        animations.add("look_pitch", sampler.series(3, i -> livingState.xRot = (i - 1) * 30.0f));
        livingState.xRot = 0.0f;
        swing(livingState, sampler, animations);
        gestures(livingState, sampler, animations);
        switches(livingState, sampler, animations);
        json.add("animations", animations);

        Field layers = LivingEntityRenderer.class.getDeclaredField("layers");
        layers.setAccessible(true);
        JsonArray list = new JsonArray();
        for (Object layer : (List<?>) layers.get(living)) {
            JsonObject entry = new JsonObject();
            entry.addProperty("class", layer.getClass().getName().replace("io.github.sirschrolli.kingdomsatwar.", "kaw."));
            JsonObject models = new JsonObject();
            held(layer, models, livingState);
            if (models.size() > 0) {
                entry.add("models", models);
            }
            list.add(entry);
        }
        json.add("layers", list);
        json.add("state_fields", fields(livingState));
        return json;
    }

    static void calm(LivingEntityRenderState state) {
        state.ageInTicks = 0.0f;
        state.walkAnimationPos = 0.0f;
        state.walkAnimationSpeed = 0.0f;
        state.yRot = 0.0f;
        state.xRot = 0.0f;
        state.deathTime = 0.0f;
    }

    /** Welche Bilder es für dieses Wesen gibt: Spielarten über setVariant und dergleichen. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static JsonArray textures(LivingEntityRenderer renderer, LivingEntityRenderState state, Entity entity) {
        Set<String> found = new LinkedHashSet<>();
        found.add(String.valueOf(renderer.getTextureLocation(state)));
        for (Class<?> c = entity.getClass(); c != null && c != Mob.class; c = c.getSuperclass()) {
            for (Method method : c.getDeclaredMethods()) {
                String name = method.getName().toLowerCase(java.util.Locale.ROOT);
                if (method.getParameterCount() != 1 || !name.startsWith("set") || !(name.contains("variant") || name.contains("colo") || name.contains("look")
                        || name.contains("skin") || name.contains("coat") || name.contains("kind") || name.contains("profession") || name.contains("role")
                        || name.contains("stage") || name.contains("type"))) {
                    continue;
                }
                Class<?> argument = method.getParameterTypes()[0];
                List<Object> values = new ArrayList<>();
                if (argument == int.class) {
                    for (int i = 0; i < 24; i++) {
                        values.add(i);
                    }
                } else if (argument.isEnum()) {
                    values.addAll(List.of(argument.getEnumConstants()));
                }
                for (Object value : values) {
                    try {
                        method.setAccessible(true);
                        method.invoke(entity, value);
                        renderer.extractRenderState((LivingEntity) entity, state, 0.0f);
                        found.add(String.valueOf(renderer.getTextureLocation(state)));
                    } catch (ReflectiveOperationException | RuntimeException e) {
                        break;
                    }
                }
            }
        }
        JsonArray list = new JsonArray();
        found.forEach(list::add);
        return list;
    }

    private static void swing(LivingEntityRenderState state, Sampler sampler, JsonObject animations) throws ReflectiveOperationException {
        Field swing = find(state.getClass(), "swingAnimation");
        Field current = find(state.getClass(), "currentSwing");
        if (swing == null) {
            return;
        }
        if (current != null) {
            current.set(state, new LivingEntity.SwingDescription(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, 6));
        }
        animations.add("swing", sampler.series(21, i -> set(swing, state, i / 20.0f)));
        swing.set(state, 0.0f);
        if (current != null) {
            current.set(state, null);
        }
    }

    /** Jede {@link AnimationState} im Zustand (Biss, Stampfer, Brüllen …) von Anfang bis Ende. */
    private static void gestures(LivingEntityRenderState state, Sampler sampler, JsonObject animations) throws ReflectiveOperationException {
        for (Class<?> c = state.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
            for (Field field : c.getDeclaredFields()) {
                if (field.getType() != AnimationState.class || Modifier.isStatic(field.getModifiers())) {
                    continue;
                }
                field.setAccessible(true);
                AnimationState animation = (AnimationState) field.get(state);
                if (animation == null) {
                    continue;
                }
                animation.stop();
                JsonObject rest = sampler.series(GESTURE, i -> state.ageInTicks = i);
                animation.start(0);
                JsonObject run = sampler.series(GESTURE, i -> state.ageInTicks = i);
                animation.stop();
                JsonObject both = new JsonObject();
                both.add("rest", rest);
                both.add("run", run);
                animations.add("state:" + field.getName(), both);
                state.ageInTicks = 0.0f;
            }
        }
    }

    /** Schalter und Regler des Zustands (sitzt, fliegt, wütend, Fortschritt eines Angriffs): die Haltung bei „an“, bei Zahlen bei ½ und 1. */
    private static void switches(LivingEntityRenderState state, Sampler sampler, JsonObject animations) throws ReflectiveOperationException {
        Set<String> seen = new HashSet<>(List.of("ageInTicks", "walkAnimationPos", "walkAnimationSpeed", "yRot", "xRot", "bodyRot", "swingAnimation", "deathTime",
                "x", "y", "z", "scale", "ageScale", "boundingBoxWidth", "boundingBoxHeight", "eyeHeight", "partialTick", "distanceToCameraSq", "shadowRadius",
                "speedValue", "isBaby", "isUpsideDown"));
        for (Class<?> c = state.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
            for (Field field : c.getDeclaredFields()) {
                if (Modifier.isStatic(field.getModifiers()) || Modifier.isFinal(field.getModifiers()) || !seen.add(field.getName())) {
                    continue;
                }
                field.setAccessible(true);
                Object before = field.get(state);
                if (field.getType() == boolean.class) {
                    field.set(state, !(Boolean) before);
                    JsonObject pose = sampler.pose();
                    field.set(state, before);
                    if (pose.size() > 0) {
                        animations.add("flag:" + field.getName(), pose);
                    }
                } else if (field.getType() == float.class) {
                    float old = (Float) before;
                    JsonObject levels = sampler.series(9, i -> set(field, state, i / 8.0f));
                    field.set(state, old);
                    if (levels.size() > 0) {
                        animations.add("value:" + field.getName(), levels);
                    }
                } else if (field.getType() == int.class) {
                    JsonObject levels = sampler.series(64, i -> set(field, state, i));
                    field.set(state, before);
                    if (levels.size() > 0) {
                        animations.add("count:" + field.getName(), levels);
                    }
                } else if (field.getType().isEnum()) {
                    Object[] values = field.getType().getEnumConstants();
                    JsonObject levels = sampler.series(values.length, i -> set(field, state, values[i]));
                    field.set(state, before);
                    if (levels.size() > 0) {
                        JsonArray names = new JsonArray();
                        for (Object value : values) {
                            names.add(String.valueOf(value));
                        }
                        levels.add("_values", names);
                        animations.add("enum:" + field.getName(), levels);
                    }
                }
            }
        }
    }

    static void set(Field field, Object target, Object value) {
        try {
            field.set(target, value);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    static Field find(Class<?> type, String name) {
        for (Class<?> c = type; c != null; c = c.getSuperclass()) {
            try {
                Field field = c.getDeclaredField(name);
                field.setAccessible(true);
                return field;
            } catch (NoSuchFieldException e) {
                // weiter oben suchen
            }
        }
        return null;
    }

    /** Alle Modelle, die in Feldern stecken (auch in Listen, Feldern und Karten). */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void held(Object holder, JsonObject out, Object state) {
        for (Class<?> c = holder.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
            for (Field field : c.getDeclaredFields()) {
                if (Modifier.isStatic(field.getModifiers()) || field.getType().isPrimitive()) {
                    continue;
                }
                try {
                    field.setAccessible(true);
                    collect(field.getName(), field.get(holder), out, state);
                } catch (ReflectiveOperationException | RuntimeException e) {
                    // Felder fremder Module bleiben zu
                }
            }
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void collect(String name, Object value, JsonObject out, Object state) {
        if (value instanceof Model model) {
            Rig rig = new Rig(model.root());
            boolean posed = true;
            try {
                model.setupAnim(state);
            } catch (RuntimeException e) {
                posed = false;
            }
            JsonObject json = new JsonObject();
            json.addProperty("class", model.getClass().getName().replace("io.github.sirschrolli.kingdomsatwar.", "kaw."));
            json.addProperty("posed", posed);
            json.add("geometry", rig.geometry());
            json.add("texture_size", rig.textureSize());
            out.add(name, json);
        } else if (value instanceof ModelPart part) {
            Rig rig = new Rig(part);
            JsonObject json = new JsonObject();
            json.add("geometry", rig.geometry());
            json.add("texture_size", rig.textureSize());
            out.add(name, json);
        } else if (value instanceof Object[] array) {
            for (int i = 0; i < array.length; i++) {
                collect(name + "[" + i + "]", array[i], out, state);
            }
        } else if (value instanceof Map<?, ?> map) {
            map.forEach((key, entry) -> collect(name + "[" + key + "]", entry, out, state));
        } else if (value instanceof List<?> list && list.size() < 40) {
            for (int i = 0; i < list.size(); i++) {
                collect(name + "[" + i + "]", list.get(i), out, state);
            }
        }
    }

    // =====================================================================================
    // Die Teile eines Modells
    // =====================================================================================

    /** Ein Modell mit den Namen seiner Teile. */
    static final class Rig {
        final List<String> names = new ArrayList<>();
        final List<String> parents = new ArrayList<>();
        final List<ModelPart> parts = new ArrayList<>();
        private float textureWidth;
        private float textureHeight;

        Rig(ModelPart root) {
            this.walk("root", "", root);
        }

        @SuppressWarnings("unchecked")
        private void walk(String name, String parent, ModelPart part) {
            String unique = name;
            for (int i = 2; this.names.contains(unique); i++) {
                unique = name + "_" + i;
            }
            this.names.add(unique);
            this.parents.add(parent);
            this.parts.add(part);
            try {
                Field children = ModelPart.class.getDeclaredField("children");
                children.setAccessible(true);
                for (Map.Entry<String, ModelPart> child : ((Map<String, ModelPart>) children.get(part)).entrySet()) {
                    this.walk(child.getKey(), unique, child.getValue());
                }
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }

        @SuppressWarnings("unchecked")
        JsonArray geometry() {
            JsonArray list = new JsonArray();
            try {
                Field cubes = ModelPart.class.getDeclaredField("cubes");
                cubes.setAccessible(true);
                for (int i = 0; i < this.parts.size(); i++) {
                    ModelPart part = this.parts.get(i);
                    JsonObject json = new JsonObject();
                    json.addProperty("name", this.names.get(i));
                    if (!this.parents.get(i).isEmpty()) {
                        json.addProperty("parent", this.parents.get(i));
                    }
                    PartPose pose = part.getInitialPose();
                    json.add("at", numbers(pose.x(), pose.y(), pose.z()));
                    json.add("rot", numbers(pose.xRot(), pose.yRot(), pose.zRot()));
                    if (pose.xScale() != 1.0f || pose.yScale() != 1.0f || pose.zScale() != 1.0f) {
                        json.add("scale", numbers(pose.xScale(), pose.yScale(), pose.zScale()));
                    }
                    if (!part.visible) {
                        json.addProperty("hidden", true);
                    }
                    if (part.skipDraw) {
                        json.addProperty("skip", true);
                    }
                    JsonArray boxes = new JsonArray();
                    for (ModelPart.Cube cube : (List<ModelPart.Cube>) cubes.get(part)) {
                        boxes.add(this.cube(cube));
                    }
                    json.add("cubes", boxes);
                    list.add(json);
                }
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
            return list;
        }

        /** Ein Quader: Ecke, Maße und je Seite die vier Ecken mit ihrer Stelle in der Textur (0..1). */
        private JsonObject cube(ModelPart.Cube cube) throws ReflectiveOperationException {
            JsonObject json = new JsonObject();
            json.add("min", numbers(cube.minX, cube.minY, cube.minZ));
            json.add("max", numbers(cube.maxX, cube.maxY, cube.maxZ));
            JsonArray faces = new JsonArray();
            for (ModelPart.Polygon polygon : cube.polygons) {
                JsonObject face = new JsonObject();
                var normal = polygon.normal();
                face.add("n", numbers(normal.x(), normal.y(), normal.z()));
                JsonArray corners = new JsonArray();
                for (ModelPart.Vertex vertex : polygon.vertices()) {
                    corners.add(numbers(vertex.x(), vertex.y(), vertex.z(), vertex.u(), vertex.v()));
                }
                face.add("v", corners);
                faces.add(face);
            }
            json.add("faces", faces);
            return json;
        }

        /** (Die Maße der Textur stehen im gebackenen Modell nicht mehr; der Umwandler liest sie aus dem Bild.) */
        JsonArray textureSize() {
            return numbers(this.textureWidth, this.textureHeight);
        }
    }

    interface Setter {
        void set(int i);
    }

    /** Stellt das Modell hin und notiert, welche Werte sich von der Ruhestellung unterscheiden. */
    static final class Sampler {
        private static final String[] CHANNELS = {"x", "y", "z", "rx", "ry", "rz", "sx", "sy", "sz", "v"};
        private final Rig rig;
        @SuppressWarnings("rawtypes")
        private final EntityModel model;
        private final LivingEntityRenderState state;

        @SuppressWarnings("rawtypes")
        Sampler(Rig rig, EntityModel model, LivingEntityRenderState state) {
            this.rig = rig;
            this.model = model;
            this.state = state;
        }

        /** Wie ein Modell gerade steht: je Teil, was von der Ruhestellung abweicht (sonst nichts). */
        static JsonObject still(Rig rig) {
            float[] values = read(rig);
            JsonObject json = new JsonObject();
            for (int part = 0; part < rig.parts.size(); part++) {
                JsonObject channels = new JsonObject();
                for (int c = 0; c < CHANNELS.length; c++) {
                    float value = values[part * CHANNELS.length + c];
                    if (Math.abs(value - (c >= 6 ? 1.0f : 0.0f)) > EPSILON) {
                        channels.add(CHANNELS[c], round(value));
                    }
                }
                if (channels.size() > 0) {
                    json.add(rig.names.get(part), channels);
                }
            }
            return json;
        }

        @SuppressWarnings("unchecked")
        private float[] sample() {
            this.model.setupAnim(this.state);
            return read(this.rig);
        }

        private static float[] read(Rig rig) {
            float[] values = new float[rig.parts.size() * CHANNELS.length];
            for (int i = 0; i < rig.parts.size(); i++) {
                ModelPart p = rig.parts.get(i);
                PartPose at = p.getInitialPose();
                int o = i * CHANNELS.length;
                values[o] = p.x - at.x();
                values[o + 1] = p.y - at.y();
                values[o + 2] = p.z - at.z();
                values[o + 3] = p.xRot - at.xRot();
                values[o + 4] = p.yRot - at.yRot();
                values[o + 5] = p.zRot - at.zRot();
                values[o + 6] = p.xScale;
                values[o + 7] = p.yScale;
                values[o + 8] = p.zScale;
                values[o + 9] = p.visible && !p.skipDraw ? 1.0f : p.visible ? 0.5f : 0.0f;
            }
            return values;
        }

        /** Eine Reihe von Proben: je Teil und Kanal alle Werte, wenn sie sich ändern, sonst nur einer – und gar nichts, wenn er in Ruhe ist. */
        JsonObject series(int count, Setter setter) {
            float[][] all = new float[count][];
            for (int i = 0; i < count; i++) {
                setter.set(i);
                all[i] = this.sample();
            }
            JsonObject json = new JsonObject();
            for (int part = 0; part < this.rig.parts.size(); part++) {
                JsonObject channels = new JsonObject();
                for (int c = 0; c < CHANNELS.length; c++) {
                    int o = part * CHANNELS.length + c;
                    float rest = c >= 6 ? 1.0f : 0.0f;
                    float min = Float.MAX_VALUE;
                    float max = -Float.MAX_VALUE;
                    for (float[] values : all) {
                        min = Math.min(min, values[o]);
                        max = Math.max(max, values[o]);
                    }
                    if (max - min > EPSILON) {
                        JsonArray list = new JsonArray();
                        for (float[] values : all) {
                            list.add(round(values[o]));
                        }
                        channels.add(CHANNELS[c], list);
                    } else if (Math.abs(max - rest) > EPSILON) {
                        channels.add(CHANNELS[c], round(max));
                    }
                }
                if (channels.size() > 0) {
                    json.add(this.rig.names.get(part), channels);
                }
            }
            return json;
        }

        JsonObject pose() {
            return this.series(1, i -> { });
        }
    }

    static JsonArray numbers(float... values) {
        JsonArray list = new JsonArray();
        for (float value : values) {
            list.add(round(value));
        }
        return list;
    }

    static JsonPrimitive round(double value) {
        double rounded = Math.round(value * 10000.0) / 10000.0;
        return rounded == Math.rint(rounded) ? new JsonPrimitive((long) rounded) : new JsonPrimitive(rounded);
    }
}
