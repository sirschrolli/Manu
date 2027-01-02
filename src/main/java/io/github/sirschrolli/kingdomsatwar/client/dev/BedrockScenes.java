package io.github.sirschrolli.kingdomsatwar.client.dev;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.boss.BossRenderState;
import io.github.sirschrolli.kingdomsatwar.client.boss.DragonBossModel;
import io.github.sirschrolli.kingdomsatwar.client.boss.DragonMotion;
import io.github.sirschrolli.kingdomsatwar.client.boss.DragonPose;
import io.github.sirschrolli.kingdomsatwar.client.boss.DragonRig;
import io.github.sirschrolli.kingdomsatwar.client.dev.BedrockExport.Rig;
import io.github.sirschrolli.kingdomsatwar.client.dev.BedrockExport.Sampler;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import io.github.sirschrolli.kingdomsatwar.client.renderer.DragonRenderState;
import io.github.sirschrolli.kingdomsatwar.entity.boss.BossAnims;
import io.github.sirschrolli.kingdomsatwar.entity.boss.DragonBossEntity;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Deque;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.renderer.OrderedSubmitNodeCollector;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.MovingBlockRenderState;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.gizmos.DrawableGizmoPrimitives;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.UvMapping;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.geometry.ItemQuads;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

/**
 * Für die Bedrock-Fassung, zweiter Teil: Was zeichnet das Spiel wirklich? Jedes Wesen wird in jeder seiner Gestalten (Rasse, Beruf, Rang,
 * Jungtier, mit Sattel und Panzer) einmal gezeichnet, aber statt auf den Bildschirm in eine Liste – Modell, Bild, Art des Zeichnens,
 * Farbe, Lage, sichtbare Teile. Dazu die Angriffe: Jede Nummer eines Angriffs wird von Anfang bis Ende abgetastet, und die Drachen
 * bewegen sich hier mit ihren echten Federn. Szene {@code bedrock_bilder}.
 */
final class BedrockScenes {
    private static final int FULL_BRIGHT = 0xF000F0;

    private BedrockScenes() {}

    static void export(Deque<Step> steps) {
        steps.add(Step.waitTicks(20));
        steps.add(Step.once(BedrockScenes::run));
        steps.add(Step.waitTicks(40));
    }

    private static void run(Minecraft minecraft) {
        Path out = BedrockExport.folder("bilder");
        JsonArray problems = new JsonArray();
        int done = 0;
        for (EntityType<?> type : BuiltInRegistries.ENTITY_TYPE) {
            Identifier id = BuiltInRegistries.ENTITY_TYPE.getKey(type);
            if (!id.getNamespace().equals(KingdomsAtWar.MODID)) {
                continue;
            }
            try {
                BedrockExport.write(out.resolve(id.getPath() + ".json"), new One(minecraft, type).json);
                done++;
            } catch (ReflectiveOperationException | RuntimeException | StackOverflowError e) {
                problems.add(id.getPath() + ": " + where(e));
            }
        }
        BedrockExport.write(out.resolve("_probleme.json"), problems);
        KingdomsAtWar.LOGGER.info("[Bedrock] {} Wesen gezeichnet, {} nicht ({})", done, problems.size(), out);
    }

    private static String where(Throwable e) {
        StringBuilder text = new StringBuilder(String.valueOf(e));
        for (int i = 0; i < Math.min(4, e.getStackTrace().length); i++) {
            text.append(" @ ").append(e.getStackTrace()[i]);
        }
        return text.toString();
    }

    /** Ein Wesen mit allem, was dazugehört. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static final class One {
        final JsonObject json = new JsonObject();
        private final JsonObject models = new JsonObject();
        private final Map<ModelPart, String> roots = new IdentityHashMap<>();
        private final Map<String, Rig> rigs = new LinkedHashMap<>();
        private final JsonArray drawings = new JsonArray();
        private final Map<String, Integer> known = new LinkedHashMap<>();
        private final JsonArray errors = new JsonArray();
        private final Entity entity;
        private final EntityRenderer renderer;
        private final EntityRenderState state;

        One(Minecraft minecraft, EntityType<?> type) throws ReflectiveOperationException {
            this.entity = type.create(minecraft.level, EntitySpawnReason.COMMAND);
            this.entity.setId(1_000_000 + BuiltInRegistries.ENTITY_TYPE.getId(type));
            this.entity.setPos(minecraft.player.getX(), minecraft.player.getY(), minecraft.player.getZ());
            this.renderer = minecraft.getEntityRenderDispatcher().getRenderer(this.entity);
            this.state = this.renderer.createRenderState(this.entity, 0.0f);
            JsonObject looks = new JsonObject();
            looks.addProperty("base", this.draw());
            this.looks(looks);
            this.extras(looks);
            this.json.add("looks", looks);
            this.json.add("drawings", this.drawings);
            if (this.renderer instanceof LivingEntityRenderer living && this.state instanceof LivingEntityRenderState livingState) {
                JsonObject clips = new JsonObject();
                try {
                    if (livingState instanceof BossRenderState boss) {
                        this.dragon(living, boss, clips);
                    } else {
                        this.attacks(living, livingState, clips);
                        this.toggles(living, livingState, clips);
                    }
                } catch (ReflectiveOperationException | RuntimeException e) {
                    this.errors.add("Bewegungen: " + where(e));
                }
                this.json.add("clips", clips);
            }
            this.json.add("models", this.models);
            if (!this.errors.isEmpty()) {
                this.json.add("errors", this.errors);
            }
        }

        // ------------------------------------------------------------------------- Zeichnen

        private int draw() {
            Recorder recorder = new Recorder(this);
            try {
                this.renderer.extractRenderState(this.entity, this.state, 0.0f);
                if (this.state instanceof LivingEntityRenderState living) {
                    BedrockExport.calm(living);
                    living.bodyRot = 180.0f;   // (dann schaut es in der aufgezeichneten Lage geradeaus)
                }
                if (this.state instanceof BossRenderState boss) {
                    boss.hidden = false;       // (zwei Drachen verbergen sich, bis sie erwachen)
                    boss.bossState = DragonBossEntity.State.FIGHT;
                }
                unveil(this.state);
                this.renderer.submit(this.state, new PoseStack(), recorder, new CameraRenderState());
            } catch (RuntimeException e) {
                this.errors.add("Zeichnen: " + where(e));
            }
            String text = recorder.nodes.toString();
            return this.known.computeIfAbsent(text, t -> {
                this.drawings.add(recorder.nodes);
                return this.drawings.size() - 1;
            });
        }

        /** Manches blendet sich erst ein (Pendel, schwebende Schwerter): hier ist es ganz da. */
        private static void unveil(EntityRenderState state) {
            if (state instanceof LivingEntityRenderState) {
                return;
            }
            for (Field field : state.getClass().getDeclaredFields()) {
                if (field.getType() == float.class && field.getName().equals("alpha")) {
                    try {
                        field.setAccessible(true);
                        field.setFloat(state, 1.0f);
                    } catch (ReflectiveOperationException e) {
                        KingdomsAtWar.LOGGER.warn("[Bedrock] {}: {}", state.getClass(), e.toString());
                    }
                }
            }
        }

        String modelKey(Model<?> model) {
            ModelPart root = model.root();
            return this.roots.computeIfAbsent(root, r -> {
                String key = "m" + this.roots.size();
                Rig rig = new Rig(r);
                this.rigs.put(key, rig);
                JsonObject entry = new JsonObject();
                entry.addProperty("class", model.getClass().getName().replace("io.github.sirschrolli.kingdomsatwar.", "kaw."));
                entry.add("geometry", rig.geometry());
                this.models.add(key, entry);
                return key;
            });
        }

        /** Jede Gestalt: alle Werte aller passenden Setter, Beruf und Rang gekreuzt mit der Spielart. */
        private void looks(JsonObject out) {
            Map<String, Method> setters = new LinkedHashMap<>();
            for (Class<?> c = this.entity.getClass(); c != null && c != Mob.class && c != Entity.class; c = c.getSuperclass()) {
                for (Method method : c.getDeclaredMethods()) {
                    String name = method.getName();
                    if (method.getParameterCount() == 1 && !Modifier.isStatic(method.getModifiers())
                            && name.matches("set(Look|Breed|Variant|Profession|Rank|CargoKind|Suit|Kind|Growth|Storeys|Color|CollarColor|Weathering\\w*)")) {
                        method.setAccessible(true);
                        setters.putIfAbsent(name.substring(3), method);
                    }
                }
            }
            JsonArray list = new JsonArray();
            Method first = setters.containsKey("Profession") ? setters.get("Profession") : setters.get("Rank");
            Method variant = setters.get("Variant");
            if (first != null && variant != null) {
                String name = setters.containsKey("Profession") ? "Profession" : "Rank";
                for (Object a : values(first)) {
                    int previous = -1;
                    for (Object b : values(variant)) {
                        if (!this.set(first, a) || !this.set(variant, b)) {
                            break;
                        }
                        int drawn = this.draw();
                        if (drawn == previous) {
                            break;   // mehr Spielarten hat dieser Beruf nicht
                        }
                        previous = drawn;
                        JsonObject entry = new JsonObject();
                        entry.addProperty(name, String.valueOf(a));
                        entry.addProperty("Variant", String.valueOf(b));
                        entry.addProperty("draw", drawn);
                        list.add(entry);
                    }
                }
                setters.remove("Variant");
                setters.remove(name);
            }
            setters.forEach((name, method) -> {
                for (Object value : values(method)) {
                    if (!this.set(method, value)) {
                        break;
                    }
                    JsonObject entry = new JsonObject();
                    entry.addProperty(name, String.valueOf(value));
                    entry.addProperty("draw", this.draw());
                    list.add(entry);
                }
                List<Object> all = values(method);
                if (!all.isEmpty()) {
                    this.set(method, all.getFirst());
                }
            });
            this.kinds(setters, list);
            out.add("list", list);
        }

        /** Arten ohne eigenen Setter (Geschosse): Sie stehen nur in den abgeglichenen Daten, etwa DATA_KIND oder DATA_ELEMENT und DATA_STYLE. */
        private void kinds(Map<String, Method> setters, JsonArray list) {
            List<Field> found = new ArrayList<>();
            for (Class<?> c = this.entity.getClass(); c != null && c != Mob.class && c != Entity.class; c = c.getSuperclass()) {
                for (Field field : c.getDeclaredFields()) {
                    if (field.getType() == EntityDataAccessor.class && field.getName().matches("DATA_(KIND|ELEMENT|STYLE|VARIANT|TAMED|SEED)")
                            && !setters.containsKey(title(field))) {
                        field.setAccessible(true);
                        found.add(field);
                    }
                }
            }
            if (found.isEmpty() || this.entity instanceof LivingEntity) {
                return;
            }
            List<Integer> second = found.size() > 1 ? numbers(found.get(1), 8) : List.of(0);
            for (int a : numbers(found.getFirst(), 24)) {
                int previous = -1;
                for (int b : second) {
                    if (!this.data(found.getFirst(), a) || found.size() > 1 && !this.data(found.get(1), b)) {
                        break;
                    }
                    int drawn = this.draw();
                    if (drawn == previous) {
                        break;
                    }
                    previous = drawn;
                    JsonObject entry = new JsonObject();
                    entry.addProperty(title(found.getFirst()), this.kindName(found.getFirst(), a));
                    if (found.size() > 1) {
                        entry.addProperty(title(found.get(1)), String.valueOf(b));
                    }
                    entry.addProperty("draw", drawn);
                    list.add(entry);
                }
            }
        }

        private static String title(Field field) {
            String name = field.getName().substring(5).toLowerCase(Locale.ROOT);
            return name.substring(0, 1).toUpperCase(Locale.ROOT) + name.substring(1);
        }

        private List<Integer> numbers(Field field, int most) {
            Object[] constants = this.constants(field);
            List<Integer> list = new ArrayList<>();
            for (int i = 0; i < (constants == null ? most : constants.length); i++) {
                list.add(i);
            }
            return list;
        }

        private Object @Nullable [] constants(Field field) {
            for (Class<?> inner : field.getDeclaringClass().getDeclaredClasses()) {
                if (inner.isEnum() && inner.getSimpleName().equalsIgnoreCase(title(field))) {
                    return inner.getEnumConstants();
                }
            }
            return null;
        }

        private String kindName(Field field, int number) {
            Object[] constants = this.constants(field);
            return constants == null ? String.valueOf(number) : String.valueOf(constants[number]).toLowerCase(Locale.ROOT);
        }

        @SuppressWarnings("unchecked")
        private boolean data(Field field, int number) {
            try {
                EntityDataAccessor<Object> accessor = (EntityDataAccessor<Object>) field.get(null);
                Object now = this.entity.getEntityData().get(accessor);
                Object value = now instanceof Byte ? (Object) (byte) number : now instanceof Boolean ? (Object) (number > 0) : now instanceof Integer ? number : null;
                if (value == null) {
                    return false;
                }
                this.entity.getEntityData().set(accessor, value);
                return true;
            } catch (ReflectiveOperationException | RuntimeException e) {
                return false;
            }
        }

        private static List<Object> values(Method method) {
            Class<?> type = method.getParameterTypes()[0];
            List<Object> list = new ArrayList<>();
            if (type.isEnum()) {
                list.addAll(List.of(type.getEnumConstants()));
            } else if (type == int.class) {
                for (int i = 0; i < 24; i++) {
                    list.add(i);
                }
            }
            return list;
        }

        private boolean set(Method method, Object value) {
            try {
                method.invoke(this.entity, value);
                return true;
            } catch (ReflectiveOperationException | RuntimeException e) {
                return false;
            }
        }

        /** Jungtier, gezähmt, mit Sattel, mit jedem Panzer, der diesem Wesen passt. */
        private void extras(JsonObject out) {
            if (!(this.entity instanceof Mob mob)) {
                return;
            }
            JsonObject extra = new JsonObject();
            try {
                mob.setBaby(true);
                if (mob.isBaby()) {
                    extra.addProperty("baby", this.draw());
                }
                mob.setBaby(false);
            } catch (RuntimeException e) {
                this.errors.add("Jungtier: " + where(e));
            }
            if (mob instanceof net.minecraft.world.entity.TamableAnimal tamable) {
                try {
                    tamable.setTame(true, false);
                    extra.addProperty("tame", this.draw());
                    tamable.setTame(false, false);
                } catch (RuntimeException e) {
                    this.errors.add("Gezähmt: " + where(e));
                }
            }
            for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.SADDLE, EquipmentSlot.BODY}) {
                for (var item : BuiltInRegistries.ITEM) {
                    ItemStack stack = new ItemStack(item);
                    var equippable = stack.get(DataComponents.EQUIPPABLE);
                    if (equippable == null || equippable.slot() != slot || !equippable.canBeEquippedBy(mob.typeHolder())) {
                        continue;
                    }
                    try {
                        ItemStack before = mob.getItemBySlot(slot);
                        mob.setItemSlot(slot, stack);
                        extra.addProperty(slot.getName() + ":" + BuiltInRegistries.ITEM.getKey(item), this.draw());
                        mob.setItemSlot(slot, before);
                    } catch (RuntimeException e) {
                        this.errors.add(slot + " " + item + ": " + where(e));
                    }
                }
            }
            out.add("extra", extra);
        }

        // ------------------------------------------------------------------------- Angriffe

        /** Zahl (welcher Angriff) und Uhr (wie lange er läuft): Ticks oder Sekunden. */
        private record Clock(String number, String time, float step) {}

        private static final List<Clock> CLOCKS = List.of(new Clock("attack", "attackTime", 1.0f), new Clock("special", "specialTicks", 1.0f),
                new Clock("gesture", "gestureTime", 0.05f));

        private void attacks(LivingEntityRenderer living, LivingEntityRenderState state, JsonObject clips) throws ReflectiveOperationException {
            this.renderer.extractRenderState(this.entity, state, 0.0f);
            BedrockExport.calm(state);
            EntityModel model = living.getModel();
            Sampler sampler = new Sampler(new Rig(model.root()), model, state);
            for (Clock clock : CLOCKS) {
                Field number = BedrockExport.find(state.getClass(), clock.number());
                Field time = BedrockExport.find(state.getClass(), clock.time());
                if (number == null || time == null || time.getType() != float.class || number.getType() != int.class && number.getType() != byte.class) {
                    continue;
                }
                Object before = number.get(state);
                Object timeBefore = time.get(state);
                String rest = null;
                for (int i = 0; i < 64; i++) {
                    if (number.getType() == byte.class) {
                        number.setByte(state, (byte) i);
                    } else {
                        number.setInt(state, i);
                    }
                    JsonObject series = sampler.series(240, t -> BedrockExport.set(time, state, t * clock.step()));
                    String text = series.toString();
                    if (i == 0) {
                        rest = text;
                        clips.add(clock.number() + ":rest", series);
                    } else if (!text.equals(rest)) {
                        clips.add(clock.number() + ":" + i, series);
                    }
                }
                number.set(state, before);
                time.set(state, timeBefore);
            }
            for (Class<?> c = state.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
                for (Field field : c.getDeclaredFields()) {
                    if (field.getType() != AnimationState[].class || Modifier.isStatic(field.getModifiers())) {
                        continue;
                    }
                    field.setAccessible(true);
                    AnimationState[] states = (AnimationState[]) field.get(state);
                    Field active = BedrockExport.find(state.getClass(), "activeSkill");
                    for (int i = 0; i < states.length; i++) {
                        states[i].stop();
                        JsonObject rest = sampler.series(240, t -> state.ageInTicks = t);
                        states[i].start(0);
                        if (active != null) {
                            active.setInt(state, i);
                        }
                        JsonObject run = sampler.series(240, t -> state.ageInTicks = t);
                        states[i].stop();
                        if (active != null) {
                            active.setInt(state, -1);
                        }
                        state.ageInTicks = 0.0f;
                        JsonObject both = new JsonObject();
                        both.add("rest", rest);
                        both.add("run", run);
                        clips.add(field.getName() + ":" + i, both);
                    }
                }
            }
        }

        /** Regler, die selbst eine Uhr sind (Flügelschlag, Schwimmzug, Zahnräder): Sie laufen hier mit, statt zu stehen. */
        private static final java.util.Set<String> PHASES = java.util.Set.of("flapTime", "swimPhase", "gears", "drift", "offset", "spin", "stride");

        /**
         * Schalter und Regler, während das Wesen steht und die Zeit läuft: Ein Vogel mit „fliegt = 1“ schlägt mit den Flügeln, ein Fisch mit
         * „schwimmt = 1“ schlängelt sich. Aufgezeichnet wird nur, was sich dabei anders bewegt als im gewöhnlichen Stehen.
         */
        private void toggles(LivingEntityRenderer living, LivingEntityRenderState state, JsonObject clips) throws ReflectiveOperationException {
            this.renderer.extractRenderState(this.entity, state, 0.0f);
            BedrockExport.calm(state);
            EntityModel model = living.getModel();
            Sampler sampler = new Sampler(new Rig(model.root()), model, state);
            JsonObject rest = sampler.series(240, t -> state.ageInTicks = t);
            java.util.Set<String> seen = new java.util.HashSet<>(List.of("ageInTicks", "walkAnimationPos", "walkAnimationSpeed", "yRot", "xRot", "bodyRot",
                    "swingAnimation", "deathTime", "x", "y", "z", "scale", "ageScale", "boundingBoxWidth", "boundingBoxHeight", "eyeHeight", "partialTick",
                    "distanceToCameraSq", "shadowRadius", "speedValue", "isUpsideDown", "wornHeadAnimationPos", "attackTime", "specialTicks", "gestureTime",
                    "ticksSinceKineticHitFeedback", "elytraRotX", "elytraRotY", "elytraRotZ", "maxCrossbowChargeDuration", "ticksUsingItem", "swimAmount"));
            for (Class<?> c = state.getClass(); c != null && c != LivingEntityRenderState.class && c != Object.class; c = c.getSuperclass()) {
                for (Field field : c.getDeclaredFields()) {
                    if (Modifier.isStatic(field.getModifiers()) || Modifier.isFinal(field.getModifiers()) || !seen.add(field.getName())) {
                        continue;
                    }
                    field.setAccessible(true);
                    Object before = field.get(state);
                    if (field.getType() == boolean.class) {
                        field.setBoolean(state, !(Boolean) before);
                        this.compare(clips, "on:" + field.getName(), rest, sampler.series(240, t -> state.ageInTicks = t));
                    } else if (field.getType() == float.class) {
                        if (PHASES.contains(field.getName())) {
                            this.compare(clips, "phase:" + field.getName(), rest, sampler.series(240, t -> {
                                state.ageInTicks = 0.0f;
                                BedrockExport.set(field, state, t * 0.05f);
                            }));
                        }
                        field.setFloat(state, (Float) before == 1.0f ? 0.0f : 1.0f);
                        this.compare(clips, "on:" + field.getName(), rest, sampler.series(240, t -> state.ageInTicks = t));
                        // … und dabei gehen (Vögel, die mit angelegten Flügeln anders laufen; Schwimmer, deren Zug vom Tempo abhängt)
                        state.ageInTicks = 0.0f;
                        this.compare(clips, "walk_on:" + field.getName(), null, sampler.series(128, t -> {
                            state.walkAnimationPos = 37.699112f * t / 128.0f;
                            state.walkAnimationSpeed = 1.0f;
                        }));
                        state.walkAnimationPos = state.walkAnimationSpeed = 0.0f;
                    }
                    field.set(state, before);
                    state.ageInTicks = 0.0f;
                }
            }
        }

        private void compare(JsonObject clips, String name, @Nullable JsonObject rest, JsonObject series) {
            // nur, was sich mit der Zeit bewegt (reine Haltungen stehen schon in „flag:“ und „value:“)
            boolean moves = false;
            for (var part : series.entrySet()) {
                for (var channel : part.getValue().getAsJsonObject().entrySet()) {
                    moves |= channel.getValue().isJsonArray();
                }
            }
            if (moves && (rest == null || !series.equals(rest))) {
                clips.add(name, series);
            }
        }

        // ------------------------------------------------------------------------- Drachen

        /** Ein Drache vor der Kamera: Seine Haltungslehre und seine Federn laufen wie im Spiel, nur die Eingaben kommen von hier. */
        private final class Puppet {
            final BossRenderState state;
            final Sampler sampler;
            final DragonMotion motion;
            final DragonPose pose;
            final java.util.function.Supplier<DragonRig> rigs;
            DragonRig rig;
            float time;

            Puppet(LivingEntityRenderer living, BossRenderState state) throws ReflectiveOperationException {
                this.state = state;
                EntityModel model = living.getModel();
                this.sampler = new Sampler(new Rig(model.root()), model, state);
                this.motion = (DragonMotion) BedrockExport.find(living.getClass(), "motion").get(living);
                this.pose = (DragonPose) BedrockExport.find(living.getClass(), "pose").get(living);
                this.rigs = model instanceof DragonBossModel boss ? boss::createRig : () -> new DragonRig(3, 6);
                this.reset();
            }

            /** Zurück in den ruhigen Stand, die Federn eingeschwungen. */
            void reset() {
                BedrockExport.calm(this.state);
                this.state.bossState = DragonBossEntity.State.FIGHT;
                this.state.moveMode = DragonBossEntity.MoveMode.GROUND;
                this.state.attack = BossAnims.NONE;
                this.state.attackTime = this.state.stateTime = this.state.deathSeconds = 0.0f;
                this.state.phase = 1;
                this.state.rage = 0.0f;
                this.state.hidden = this.state.empowered = false;
                this.state.flapPhase = this.state.airBlend = this.state.bank = this.state.flightPitch = 0.0f;
                this.state.idleEvent = 0;
                this.state.idleTime = 0.0f;
                this.state.idleSide = 1.0f;
                if (this.state instanceof DragonRenderState d) {
                    d.flying = d.sitting = d.breathing = d.ridden = false;
                    d.sit = d.stride = d.strideSpeed = d.biteDip = 0.0f;
                    d.breathTime = -1.0f;
                    d.roarAnimation.stop();
                    d.biteAnimation.stop();
                }
                this.rig = this.rigs.get();
                this.time = 0.0f;
            }

            void step(float seconds) {
                int parts = 3;
                for (int i = 0; i < parts; i++) {
                    this.time += seconds / parts;
                    this.state.ageInTicks = this.time * 20.0f;
                    this.motion.pose(this.state, this.pose);
                    this.rig.update(this.state, this.pose, this.time, 0.0f, 0);
                }
            }

            /** {@code warm} Sekunden laufen lassen, dann {@code count} Proben im Abstand {@code step} Sekunden aufzeichnen. */
            JsonObject film(float warm, int count, float step, Input input) {
                for (float t = 0.0f; t < warm; t += 0.05f) {
                    input.at(t - warm, 0.05f);
                    this.step(0.05f);
                }
                return this.sampler.series(count, i -> {
                    input.at(i * step, step);
                    if (i > 0) {
                        this.step(step);
                    }
                });
            }
        }

        private interface Input {
            /** Stellt die Eingaben für die Zeit {@code t} (Sekunden seit Beginn der Aufnahme, vorher negativ); {@code dt} Schrittweite. */
            void at(float t, float dt);
        }

        private void dragon(LivingEntityRenderer living, BossRenderState state, JsonObject clips) throws ReflectiveOperationException {
            this.renderer.extractRenderState(this.entity, state, 0.0f);
            Puppet puppet = new Puppet(living, state);
            boolean tamed = state instanceof DragonRenderState;
            float flap = 0.3f * 20.0f;      // Bogenmaß je Sekunde
            clips.add("idle", puppet.film(3.0f, 400, 0.05f, (t, dt) -> { }));
            // Ruhe mit demselben Vorlauf wie bei den Angriffen: Was davon abweicht, ist der Angriff
            for (boolean air : new boolean[] {false, true}) {
                puppet.reset();
                this.lift(puppet, air);
                clips.add(air ? "base_air" : "base", puppet.film(2.0f, 240, 0.05f, (t, dt) -> this.beat(puppet, air, dt)));
            }
            // Fliegen: Ein Flügelschlag dauert 2π / 6 ≈ 1,047 Sekunden – 32 Proben, das Ende trifft wieder den Anfang
            float beat = (float) (2.0 * Math.PI) / flap;
            for (int pitch : new int[] {0, 25, -25}) {
                puppet.reset();
                state.airBlend = 1.0f;
                state.moveMode = DragonBossEntity.MoveMode.AIR;
                if (state instanceof DragonRenderState d) {
                    d.flying = true;
                }
                state.flightPitch = pitch;
                clips.add(pitch == 0 ? "fly" : pitch > 0 ? "climb" : "dive", puppet.film(beat * 3.0f, 33, beat / 32.0f, (t, dt) -> state.flapPhase += dt * flap));
            }
            puppet.reset();
            state.airBlend = 1.0f;
            state.moveMode = DragonBossEntity.MoveMode.AIR;
            if (state instanceof DragonRenderState d) {
                d.flying = true;
            }
            clips.add("glide", puppet.film(3.0f, 160, 0.05f, (t, dt) -> state.flapPhase += dt * 0.07f * 20.0f));
            if (state instanceof DragonRenderState d) {
                for (float speed : new float[] {0.3f, 1.0f}) {
                    puppet.reset();
                    d.strideSpeed = speed;
                    // eine Schrittfolge in 32 Proben; so schnell, wie der Drache bei dieser Geschwindigkeit wirklich läuft
                    float seconds = io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonGait.length(1.0f, speed) / (speed * 0.26f * 20.0f);
                    clips.add(speed < 0.5f ? "walk" : "run", puppet.film(seconds * 3.0f, 33, seconds / 32.0f, (t, dt) -> d.stride += dt / seconds));
                    JsonObject note = new JsonObject();
                    note.addProperty("blocks", io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonGait.length(1.0f, speed));
                    note.addProperty("seconds", seconds);
                    clips.add(speed < 0.5f ? "_walk" : "_run", note);
                }
                puppet.reset();
                d.sitting = true;
                d.sit = 1.0f;
                clips.add("sit", puppet.film(3.0f, 240, 0.05f, (t, dt) -> { }));
                for (boolean air : new boolean[] {false, true}) {
                    puppet.reset();
                    this.lift(puppet, air);
                    clips.add(air ? "breath_air" : "breath", puppet.film(2.0f, 120, 0.05f, (t, dt) -> {
                        this.beat(puppet, air, dt);
                        d.breathing = t >= 0.0f;
                        d.breathTime = t >= 0.0f ? t : -1.0f;
                    }));
                    for (String gesture : new String[] {"roar", "bite"}) {
                        puppet.reset();
                        this.lift(puppet, air);
                        AnimationState animation = gesture.equals("roar") ? d.roarAnimation : d.biteAnimation;
                        clips.add(gesture + (air ? "_air" : ""), puppet.film(2.0f, gesture.equals("roar") ? 70 : 36, 0.05f, (t, dt) -> {
                            this.beat(puppet, air, dt);
                            if (t == 0.0f) {
                                animation.start((int) (puppet.time * 20.0f));
                            }
                        }));
                        animation.stop();
                    }
                }
            } else {
                puppet.reset();
                clips.add("walk", puppet.film(3.0f, 129, 0.05f, (t, dt) -> {
                    // wie im Spiel: walkAnimationPos wächst je Tick um die Geschwindigkeit (hier 0,4)
                    state.walkAnimationSpeed = 0.4f;
                    state.walkAnimationPos += dt * 20.0f * 0.4f;
                }));
                for (int attack = 1; attack <= 16; attack++) {
                    for (boolean air : new boolean[] {false, true}) {
                        puppet.reset();
                        this.lift(puppet, air);
                        int number = attack;
                        clips.add("attack:" + attack + (air ? "_air" : ""), puppet.film(2.0f, 160, 0.05f, (t, dt) -> {
                            this.beat(puppet, air, dt);
                            state.attack = t >= 0.0f ? number : 0;
                            state.attackTime = Math.max(0.0f, t);
                        }));
                    }
                }
                puppet.reset();
                for (DragonBossEntity.State value : DragonBossEntity.State.values()) {
                    if (value == DragonBossEntity.State.FIGHT) {
                        continue;
                    }
                    puppet.reset();
                    clips.add("state:" + value.name().toLowerCase(Locale.ROOT), puppet.film(2.0f, 240, 0.05f, (t, dt) -> {
                        state.bossState = value;
                        state.stateTime = Math.max(0.0f, t);
                    }));
                }
                puppet.reset();
                clips.add("death", puppet.film(2.0f, 200, 0.05f, (t, dt) -> state.deathSeconds = Math.max(0.0f, t)));
            }
            for (int mood = 1; mood < BossAnims.MOOD_TICKS.length; mood++) {
                puppet.reset();
                int number = mood;
                clips.add("mood:" + mood, puppet.film(2.0f, BossAnims.MOOD_TICKS[mood] + 20, 0.05f, (t, dt) -> {
                    boolean on = t >= 0.0f && t * 20.0f < BossAnims.MOOD_TICKS[number];
                    state.idleEvent = on ? number : 0;
                    state.idleTime = on ? t : 0.0f;
                }));
            }
            clips.addProperty("_tamed", tamed);
        }

        private void lift(Puppet puppet, boolean air) {
            if (air) {
                puppet.state.airBlend = 1.0f;
                puppet.state.moveMode = DragonBossEntity.MoveMode.AIR;
                if (puppet.state instanceof DragonRenderState d) {
                    d.flying = true;
                }
            }
        }

        private void beat(Puppet puppet, boolean air, float dt) {
            if (air) {
                puppet.state.flapPhase += dt * 6.0f;
            }
        }
    }

    /** Nimmt alles auf, was ein Zeichner abgibt. */
    private static final class Recorder implements SubmitNodeCollector {
        final JsonArray nodes = new JsonArray();
        private final One owner;

        Recorder(One owner) {
            this.owner = owner;
        }

        @Override
        public OrderedSubmitNodeCollector order(int order) {
            return this;
        }

        private static JsonArray matrix(PoseStack stack) {
            Matrix4f m = stack.last().pose();
            JsonArray list = new JsonArray();
            // Spalten: x-Achse, y-Achse, z-Achse, Verschiebung
            for (float v : new float[] {m.m00(), m.m01(), m.m02(), m.m10(), m.m11(), m.m12(), m.m20(), m.m21(), m.m22(), m.m30(), m.m31(), m.m32()}) {
                list.add(BedrockExport.round(v));
            }
            return list;
        }

        private static void type(JsonObject node, @Nullable RenderType type) {
            if (type == null) {
                return;
            }
            try {
                Field name = RenderType.class.getDeclaredField("name");
                name.setAccessible(true);
                node.addProperty("type", String.valueOf(name.get(type)));
                Field setup = RenderType.class.getDeclaredField("state");
                setup.setAccessible(true);
                Field textures = setup.getType().getDeclaredField("textures");
                textures.setAccessible(true);
                for (Object binding : ((Map<?, ?>) textures.get(setup.get(type))).values()) {
                    Field location = binding.getClass().getDeclaredField("location");
                    location.setAccessible(true);
                    node.addProperty("tex", String.valueOf(location.get(binding)));
                    break;
                }
                if (type.hasBlending()) {
                    node.addProperty("blend", true);
                }
            } catch (ReflectiveOperationException e) {
                node.addProperty("type", String.valueOf(type));
            }
        }

        @Override
        @SuppressWarnings({"unchecked", "rawtypes"})
        public <S> void submitModel(Model<? super S> model, S state, PoseStack pose, RenderType type, int light, int overlay, int tint, @Nullable UvMapping uv,
                int outline) {
            JsonObject node = new JsonObject();
            node.addProperty("k", "model");
            String key = this.owner.modelKey(model);
            node.addProperty("m", key);
            type(node, type);
            if (tint != -1) {
                node.addProperty("tint", String.format("%08x", tint));
            }
            if (light == FULL_BRIGHT) {
                node.addProperty("bright", true);
            }
            if (uv != null) {
                node.addProperty("sprite", String.valueOf(uv));
            }
            node.add("at", matrix(pose));
            JsonObject parts = new JsonObject();
            try {
                ((Model) model).setupAnim(state);
                parts = Sampler.still(this.owner.rigs.get(key));
            } catch (RuntimeException e) {
                node.addProperty("error", String.valueOf(e));
            }
            node.add("parts", parts);
            this.nodes.add(node);
        }

        @Override
        public void submitItem(PoseStack pose, ItemDisplayContext context, int light, int overlay, int outline, int[] tints, ItemQuads quads,
                ItemStackRenderState.FoilType foil) {
            JsonObject node = new JsonObject();
            node.addProperty("k", "item");
            node.addProperty("context", context.getSerializedName());
            node.add("at", matrix(pose));
            JsonArray list = new JsonArray();
            quads.all().forEach(quad -> list.add(quad(quad, tints)));
            node.add("quads", list);
            this.nodes.add(node);
        }

        @Override
        public void submitBlockModel(PoseStack pose, RenderType type, List<BlockStateModelPart> parts, int[] tints, int light, int overlay, int outline) {
            JsonObject node = new JsonObject();
            node.addProperty("k", "block");
            type(node, type);
            node.add("at", matrix(pose));
            JsonArray list = new JsonArray();
            for (BlockStateModelPart part : parts) {
                part.getQuads(null).forEach(quad -> list.add(quad(quad, tints)));
                for (Direction side : Direction.values()) {
                    part.getQuads(side).forEach(quad -> list.add(quad(quad, tints)));
                }
            }
            node.add("quads", list);
            this.nodes.add(node);
        }

        /** Eine fertige Fläche: Bild (Name im Atlas), Farbe und vier Ecken mit ihrer Stelle im Bild (0 bis 1). */
        private static JsonObject quad(BakedQuad quad, int[] tints) {
            TextureAtlasSprite sprite = quad.materialInfo().sprite();
            JsonObject json = new JsonObject();
            json.addProperty("tex", String.valueOf(sprite.contents().name()));
            int tint = quad.materialInfo().tintIndex();
            if (tint >= 0 && tint < tints.length) {
                json.addProperty("tint", String.format("%08x", tints[tint]));
            }
            JsonArray corners = new JsonArray();
            for (int i = 0; i < 4; i++) {
                Vector3fc at = quad.position(i);
                float u = (UVPair.unpackU(quad.packedUV(i)) - sprite.getU0()) / (sprite.getU1() - sprite.getU0());
                float v = (UVPair.unpackV(quad.packedUV(i)) - sprite.getV0()) / (sprite.getV1() - sprite.getV0());
                corners.add(BedrockExport.numbers(at.x(), at.y(), at.z(), u, v));
            }
            json.add("v", corners);
            return json;
        }

        @Override
        public void submitCustomGeometry(PoseStack pose, RenderType type, CustomGeometryRenderer renderer) {
            JsonObject node = new JsonObject();
            node.addProperty("k", "mesh");
            type(node, type);
            node.addProperty("shape", String.valueOf(type.primitiveTopology()));
            Catcher catcher = new Catcher();
            try {
                renderer.render(pose.last(), catcher);
            } catch (RuntimeException e) {
                node.addProperty("error", String.valueOf(e));
            }
            node.addProperty("vertices", catcher.count);
            node.add("v", catcher.list);
            this.nodes.add(node);
        }

        @Override
        public void submitShadow(PoseStack pose, float radius, List<EntityRenderState.ShadowPiece> pieces) {}

        @Override
        public void submitNameTag(PoseStack pose, @Nullable Vec3 at, int offset, Component name, boolean seeThrough, int light, CameraRenderState camera) {}

        @Override
        public void submitText(PoseStack pose, float x, float y, FormattedCharSequence text, boolean shadow, Font.DisplayMode mode, int light, int color,
                int background, int outline) {}

        @Override
        public void submitTextBackground(PoseStack pose, float x0, float y0, float x1, float y1, int color, Font.DisplayMode mode, int light) {}

        @Override
        public void submitFlame(PoseStack pose, EntityRenderState state, Quaternionf rotation) {}

        @Override
        public void submitLeash(PoseStack pose, EntityRenderState.LeashState leash) {}

        @Override
        public <S> void submitCrumblingOverlay(Model<? super S> model, S state, PoseStack pose, RenderType type, int light, int overlay, int tint,
                ModelFeatureRenderer.CrumblingOverlay crumbling) {}

        @Override
        public void submitMovingBlock(PoseStack pose, MovingBlockRenderState block, int outline) {}

        @Override
        public void submitBreakingBlockModel(PoseStack pose, List<BlockStateModelPart> parts, int progress, boolean flag) {}

        @Override
        public void submitShapeOutline(PoseStack pose, VoxelShape shape, RenderType type, int color, float width, boolean flag) {}

        @Override
        public void submitQuadParticleGroup(QuadParticleRenderState particles) {}

        @Override
        public void submitGizmoPrimitives(DrawableGizmoPrimitives.Group group, CameraRenderState camera, boolean flag) {}
    }

    /** Fängt die Ecken frei gezeichneter Flächen auf: x, y, z, u, v, Farbe. */
    private static final class Catcher implements VertexConsumer {
        final JsonArray list = new JsonArray();
        int count;
        private @Nullable JsonArray last;

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            this.last = null;
            if (this.count++ < 3000) {
                this.last = BedrockExport.numbers(x, y, z, 0.0f, 0.0f);
                this.last.add("ffffffff");
                this.list.add(this.last);
            }
            return this;
        }

        @Override
        public VertexConsumer setColor(int r, int g, int b, int a) {
            return this.setColor(a << 24 | r << 16 | g << 8 | b);
        }

        @Override
        public VertexConsumer setColor(int color) {
            if (this.last != null) {
                this.last.set(5, new com.google.gson.JsonPrimitive(String.format("%08x", color)));
            }
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            if (this.last != null) {
                this.last.set(3, BedrockExport.round(u));
                this.last.set(4, BedrockExport.round(v));
            }
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer setUv3(float u, float v) {
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            return this;
        }

        @Override
        public VertexConsumer setLineWidth(float width) {
            return this;
        }
    }
}
