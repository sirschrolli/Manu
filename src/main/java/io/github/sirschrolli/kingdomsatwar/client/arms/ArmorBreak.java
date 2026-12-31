package io.github.sirschrolli.kingdomsatwar.client.arms;

import com.google.common.reflect.TypeToken;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.arms.ArmorDebris;
import io.github.sirschrolli.kingdomsatwar.client.armor.ArmorPartsLayer;
import io.github.sirschrolli.kingdomsatwar.config.ModClientConfig;
import io.github.sirschrolli.kingdomsatwar.registry.HeroArms;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;

import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;

/**
 * Rüstung bricht sichtbar (seit 2.0): Je weniger Leben ein Gegner hat, desto weniger ist von seiner Rüstung übrig – erst Risse und lose Schultern, dann fliegt der
 * Helm davon, zuletzt zerspringt der Schild. Bei Spielern zählt, wie verbraucht das Stück ist ({@link CrackedArmor}). Alles nur auf dem Bildschirm: Schutz, Beute
 * und Haltbarkeit bleiben, wie sie sind. Abschaltbar in den Einstellungen der Mod.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID, value = Dist.CLIENT)
public final class ArmorBreak {
    /** Unter diesem Anteil seines Lebens beginnt die Stufe. */
    private static final float[] LIFE = {0.70f, 0.42f, 0.18f};
    /** Darüber gilt er als wieder heil (ein Heiler hat ihn versorgt, oder er hat sich erholt). */
    private static final float WHOLE = 0.97f;

    private static final class Worn {
        int stage = -1;
        /** Wann er zuletzt zu sehen war (Ticks der Welt). */
        long seen;
        final int[] pieces = {-1, -1, -1, -1};
        final ItemStack[] items = {ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY};
    }

    /** Wie zerbrochen seine Rüstung gerade ist und eben noch war (sind sie verschieden, fliegt gerade etwas davon). */
    public record Step(int now, int before) {
        static final Step NONE = new Step(0, 0);

        public boolean breaks() {
            return this.now > this.before;
        }
    }

    private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private static final double[] HEIGHTS = {0.92, 0.70, 0.40, 0.12};
    private static final String[] PLACES = {"head", "chest", "legs", "feet"};
    private static final String[] BONES = {"head", "left_arm", "right_arm", "left_leg", "right_leg"};
    private static final Map<LivingEntity, Worn> WORN = new WeakHashMap<>();
    /** Damit in einer Schlacht nicht hunderte Teile herumfliegen. */
    private static final int MOST = 60;
    private static final List<ArmorDebris> WAITING = new ArrayList<>();
    private static int flying;
    private static int number;

    private ArmorBreak() {}

    /** Wird in jedem Bild gefragt, in dem er zu sehen ist. */
    public static Step step(LivingEntity entity) {
        if (!ModClientConfig.ARMOR_BREAKS.get()) {
            return Step.NONE;
        }
        float share = entity.getHealth() / Math.max(1.0f, entity.getMaxHealth());
        int stage = share <= LIFE[2] ? 3 : share <= LIFE[1] ? 2 : share <= LIFE[0] ? 1 : 0;
        Worn worn = WORN.computeIfAbsent(entity, e -> new Worn());
        long now = entity.level().getGameTime();
        // (was außer Sicht zerbrach, ist einfach ab – es fliegt nicht erst, wenn man wieder hinschaut)
        boolean known = worn.stage >= 0 && now - worn.seen < 10L;
        int before = worn.stage < 0 ? stage : worn.stage;
        worn.seen = now;
        worn.stage = share >= WHOLE ? 0 : Math.max(stage, Math.max(0, worn.stage));
        return new Step(worn.stage, known ? Math.min(before, worn.stage) : worn.stage);
    }

    @SubscribeEvent
    static void registerModifiers(RegisterRenderStateModifiersEvent event) {
        event.registerEntityModifier(new TypeToken<LivingEntityRenderer<? extends LivingEntity, LivingEntityRenderState, ?>>() {}, ArmorBreak::mark);
    }

    /** Wer echte Rüstung trägt (Soldaten, Räuber, Zombies …): Risse nach seinem Leben, der Helm fliegt; Spieler: Risse nach dem Verbrauch. */
    private static void mark(LivingEntity entity, LivingEntityRenderState state) {
        if (!(state instanceof HumanoidRenderState human) || entity instanceof ArmorStand || !ModClientConfig.ARMOR_BREAKS.get()) {
            return;
        }
        if (entity instanceof Avatar) {
            pieces(entity);
            return;
        }
        ItemStack helmet = human.headEquipment;
        boolean armored = armor(helmet) || armor(human.chestEquipment) || armor(human.legsEquipment) || armor(human.feetEquipment);
        if (!armored) {
            return;
        }
        Step step = step(entity);
        if (step.now == 0) {
            return;
        }
        boolean hard = armor(helmet);
        if (step.now >= 2 && hard) {
            human.headEquipment = ItemStack.EMPTY;
        }
        human.chestEquipment = CrackedArmor.worn(human.chestEquipment, step.now);
        human.legsEquipment = CrackedArmor.worn(human.legsEquipment, step.now);
        human.feetEquipment = CrackedArmor.worn(human.feetEquipment, step.now);
        if (step.now < 2) {
            human.headEquipment = CrackedArmor.worn(human.headEquipment, step.now);
        }
        if (step.breaks()) {
            if (hard && step.before < 2 && step.now >= 2) {
                fly(entity, helmet.copy(), at(entity, 0.0, HEIGHTS[0], 0.0), 1.0f);
            }
            shells(entity, human.chestEquipment, 1, step.before, step.now);
            shells(entity, human.legsEquipment, 2, step.before, step.now);
            shells(entity, human.feetEquipment, 3, step.before, step.now);
            ItemStack from = armor(human.chestEquipment) ? human.chestEquipment : hard ? helmet : human.legsEquipment;
            crack(entity, from, HEIGHTS[1], step.now);
        }
    }

    /** Die 3D-Teile, die gerade abbrechen (Schulterstücke, Helmbusch, Kniebuckel …), fliegen davon. */
    private static void shells(LivingEntity entity, ItemStack stack, int slot, int before, int now) {
        for (String bone : BONES) {
            String part = CrackedArmor.gone(now, bone) && !CrackedArmor.gone(before, bone) ? ArmorPartsLayer.part(stack, PLACES[slot], bone) : null;
            if (part != null) {
                double side = bone.equals("head") ? 0.0 : (bone.startsWith("left_") ? -1.0 : 1.0) * (bone.endsWith("arm") ? 0.36 : 0.14);
                fly(entity, new DebrisRenderer.Shell(part), at(entity, side, HEIGHTS[slot], 0.0), 1.0f);
            }
        }
    }

    private static boolean armor(ItemStack stack) {
        return !stack.isEmpty() && stack.has(DataComponents.EQUIPPABLE) && stack.isDamageableItem();
    }

    /** Die Rüstung eines Spielers: Erreicht ein Stück die nächste Stufe, springen Splitter ab. */
    private static void pieces(LivingEntity player) {
        Worn worn = WORN.computeIfAbsent(player, e -> new Worn());
        for (int i = 0; i < SLOTS.length; i++) {
            ItemStack stack = player.getItemBySlot(SLOTS[i]);
            int stage = CrackedArmor.stage(stack);
            boolean same = worn.pieces[i] >= 0 && ItemStack.isSameItem(stack, worn.items[i]);
            if (same && stage > worn.pieces[i]) {
                crack(player, stack, HEIGHTS[i], stage);
                if (player != Minecraft.getInstance().player || !Minecraft.getInstance().options.getCameraType().isFirstPerson()) {
                    shells(player, stack, i, worn.pieces[i], stage);
                }
            }
            worn.pieces[i] = stage;
            worn.items[i] = stack;
        }
    }

    // =====================================================================================
    // Was davonfliegt
    // =====================================================================================

    /** Eine Stelle an ihm: zur Seite ({@code right}), so hoch (Anteil seiner Größe), nach vorn (Blöcke bei Größe 1). */
    public static Vec3 at(LivingEntity entity, double right, double high, double ahead) {
        Vec3 front = Vec3.directionFromRotation(0.0f, entity.yBodyRot);
        Vec3 side = Vec3.directionFromRotation(0.0f, entity.yBodyRot + 90.0f);
        double scale = entity.getScale();
        return entity.position().add(side.scale(right * scale)).add(front.scale(ahead * scale)).add(0.0, entity.getBbHeight() * high, 0.0);
    }

    /** Lässt ein Stück davonfliegen ({@code look}: ein {@link DebrisRenderer.Piece} oder ein Gegenstand). */
    public static void fly(LivingEntity from, Object look, Vec3 at, float size) {
        if (!(from.level() instanceof ClientLevel level) || flying >= MOST) {
            return;
        }
        RandomSource random = level.getRandom();
        ArmorDebris debris = new ArmorDebris(HeroArms.ARMOR_DEBRIS.get(), level);
        debris.setId(-1_600_000_000 - number++ % 1_000_000);
        debris.look = look;
        debris.size = size * from.getScale();
        // fort von dem, der zugeschlagen hat (das ist meistens der eigene Spieler), und nach oben
        Player viewer = Minecraft.getInstance().player;
        Vec3 away = viewer == null || viewer == from ? Vec3.directionFromRotation(0.0f, random.nextFloat() * 360.0f)
                : from.position().subtract(viewer.position()).multiply(1.0, 0.0, 1.0).normalize();
        Vec3 aside = at.subtract(from.position()).multiply(1.0, 0.0, 1.0);
        Vec3 speed = away.scale(0.10 + random.nextDouble() * 0.10).add(aside.scale(0.22)).add((random.nextDouble() - 0.5) * 0.14, 0.24 + random.nextDouble() * 0.12,
                (random.nextDouble() - 0.5) * 0.14);
        debris.fly(at, speed, (random.nextBoolean() ? 1.0f : -1.0f) * (16.0f + random.nextFloat() * 18.0f));
        // (gerade geht Minecraft die Wesen zum Zeichnen durch: Erst im nächsten Tick darf eines dazukommen)
        WAITING.add(debris);
        flying++;
    }

    /** Splitter, Funken und ein Klirren. */
    public static void crack(LivingEntity entity, ItemStack stack, double high, int stage) {
        if (!(entity.level() instanceof ClientLevel level)) {
            return;
        }
        RandomSource random = level.getRandom();
        Item chips = stack.isEmpty() ? Items.IRON_NUGGET : stack.getItem();
        Vec3 at = at(entity, 0.0, high, 0.0);
        double wide = entity.getBbWidth() * 0.55;
        for (int i = 0; i < 6 + stage * 5; i++) {
            double a = random.nextDouble() * Math.PI * 2.0;
            double x = Math.cos(a) * wide;
            double z = Math.sin(a) * wide;
            level.addParticle(new ItemParticleOption(ParticleTypes.ITEM, chips), at.x + x, at.y + (random.nextDouble() - 0.5) * 0.5, at.z + z,
                    x * 0.22, 0.10 + random.nextDouble() * 0.18, z * 0.22);
            if (i % 3 == 0) {
                level.addParticle(ParticleTypes.CRIT, at.x + x, at.y, at.z + z, x * 0.6, 0.25, z * 0.6);
            }
        }
        float loud = entity == Minecraft.getInstance().player ? 0.55f : 0.8f;
        level.playLocalSound(at.x, at.y, at.z, ModSounds.ARMOR_CRACK.get(), SoundSource.NEUTRAL, loud, 1.18f - 0.10f * stage + random.nextFloat() * 0.08f, false);
    }

    /** Die Truppen der Reiche verlieren die Stücke aus ihrem Kleiderschrank ({@code TroopRenderer}). */
    public static void shed(LivingEntity entity, List<String> bones, Identifier texture, int stage) {
        for (String bone : bones) {
            boolean left = bone.contains("_l") && !bone.contains("_r");
            Vec3 at = bone.endsWith("_head") ? at(entity, 0.0, 0.92, 0.0)
                    : bone.contains("shoulder") ? at(entity, left ? -0.36 : 0.36, 0.76, 0.0)
                    : bone.contains("weapon_l") ? at(entity, -0.42, 0.62, 0.35)
                    : at(entity, left ? -0.2 : 0.2, 0.48, 0.1);
            fly(entity, new DebrisRenderer.Piece(bone, texture), at, 1.0f);
        }
        if (!bones.isEmpty()) {
            crack(entity, ItemStack.EMPTY, stage == 2 ? 0.92 : 0.7, stage);
        }
    }

    // =====================================================================================
    // Der eigene Spieler, Aufräumen
    // =====================================================================================

    @SubscribeEvent
    static void onTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.player == null) {
            return;
        }
        for (ArmorDebris debris : WAITING) {
            if (debris.level() == minecraft.level) {
                minecraft.level.addEntity(debris);
            }
        }
        WAITING.clear();
        if (minecraft.level.getGameTime() % 10L == 0L) {
            int count = 0;
            for (var entity : minecraft.level.entitiesForRendering()) {
                count += entity instanceof ArmorDebris ? 1 : 0;
            }
            flying = count;
        }
        if (ModClientConfig.ARMOR_BREAKS.get() && minecraft.options.getCameraType().isFirstPerson()) {
            pieces(minecraft.player);                                                   // (sich selbst zeichnet man in der eigenen Sicht nicht)
        }
    }

    @SubscribeEvent
    static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        WORN.clear();
        WAITING.clear();
        flying = 0;
        CrackedArmor.clear();
    }
}
