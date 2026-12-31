package io.github.sirschrolli.kingdomsatwar.entity.creature.spider;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import io.github.sirschrolli.kingdomsatwar.rules.Hardness;
import java.util.ArrayList;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShearsItem;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jspecify.annotations.Nullable;

/**
 * Gefangen in Spinnenseide (seit 2.0): Wer im Netz hängt oder eingesponnen ist, kommt nicht vom Fleck. Er strampelt sich frei – jedes Drücken der Sprung- oder
 * Schleichtaste reißt ein Stück –, oder ein Freund schneidet ihn los: mit Schwert, Axt oder Schere auf einen Hieb, mit der Hand in dreien (und ohne ihn zu
 * verletzen). Feuer verbrennt die Seide. Von selbst gibt sie nach ein paar Sekunden nach.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class Webbing {
    /** So viel reißt jedes Strampeln. */
    private static final float KICK = 0.085f;
    /** So viel reißt ein Hieb eines Freundes mit der bloßen Hand. */
    private static final float PULL = 0.4f;
    private static final Identifier SPEED = KingdomsAtWar.id("web_speed");
    private static final Identifier JUMP = KingdomsAtWar.id("web_jump");

    /** Wer gerade festhängt. */
    private static final Map<LivingEntity, Bound> BOUND = new WeakHashMap<>();

    private static final class Bound {
        Webbed.Kind kind;
        float strength = 1.0f;
        float fades;
        int calm;
        Input last = Input.EMPTY;
        boolean swung;
        float sent = -1.0f;
        @Nullable LivingEntity by;

        Bound(Webbed.Kind kind) {
            this.kind = kind;
        }
    }

    private Webbing() {}

    /**
     * Hüllt jemanden in Seide.
     *
     * @param ticks so lange hält sie, wenn er nichts tut
     * @return ob sie hält (Bosse und Spinnen zerreißen sie)
     */
    public static boolean wrap(LivingEntity victim, Webbed.Kind kind, int ticks, @Nullable LivingEntity by) {
        if (!(victim.level() instanceof ServerLevel level) || !victim.isAlive() || immune(victim) || victim instanceof Player player && (player.isCreative() || player.isSpectator())) {
            return false;
        }
        Bound bound = BOUND.get(victim);
        if (bound == null || bound.kind != kind && (kind.roots() || !bound.kind.roots())) {
            bound = new Bound(kind);
            BOUND.put(victim, bound);
        }
        bound.strength = 1.0f;
        bound.fades = 1.0f / Math.max(10, ticks);
        bound.by = by;
        if (victim instanceof ServerPlayer player) {
            bound.last = player.getLastClientInput();
        }
        if (kind.roots()) {
            victim.stopRiding();
        }
        modify(victim, Attributes.MOVEMENT_SPEED, SPEED, kind.roots() ? -1.0 : -0.55);
        modify(victim, Attributes.JUMP_STRENGTH, JUMP, kind.roots() ? -1.0 : -0.3);
        show(victim, bound, true);
        if (kind != Webbed.Kind.GRIP) {
            sound(level, victim, SoundEvents.COBWEB_PLACE, 1.2f, kind == Webbed.Kind.FROST ? 1.3f : 0.7f);
        }
        return true;
    }

    /** Wem Seide nichts anhaben kann. */
    public static boolean immune(LivingEntity victim) {
        return victim instanceof SilkWalker || victim instanceof net.minecraft.world.entity.Mob mob && Hardness.isBoss(mob) || victim.getMaxHealth() > 300.0f && !(victim instanceof Player);
    }

    public static boolean bound(LivingEntity victim) {
        return BOUND.containsKey(victim);
    }

    /** Wie fest er noch steckt (0: frei). */
    public static float strength(LivingEntity victim) {
        Bound bound = BOUND.get(victim);
        return bound == null ? 0.0f : bound.strength;
    }

    /** Womit er festgehalten wird ({@code null}: gar nicht). */
    public static Webbed.@Nullable Kind kind(LivingEntity victim) {
        Bound bound = BOUND.get(victim);
        return bound == null ? null : bound.kind;
    }

    /** Ein Stück reißt; ist es das letzte, ist er frei. */
    public static void tear(LivingEntity victim, float amount) {
        Bound bound = BOUND.get(victim);
        if (bound == null) {
            return;
        }
        bound.strength -= amount;
        if (bound.strength <= 0.0f) {
            free(victim);
        } else {
            show(victim, bound, true);
        }
    }

    /** Er ist frei. */
    public static void free(LivingEntity victim) {
        Bound bound = BOUND.remove(victim);
        if (bound == null) {
            return;
        }
        modify(victim, Attributes.MOVEMENT_SPEED, SPEED, 0.0);
        modify(victim, Attributes.JUMP_STRENGTH, JUMP, 0.0);
        victim.setData(ModAttachments.WEBBED.get(), Webbed.NONE);
        if (victim.level() instanceof ServerLevel level && bound.kind != Webbed.Kind.GRIP && victim.isAlive()) {
            sound(level, victim, SoundEvents.COBWEB_BREAK, 1.1f, 0.9f);
            shreds(level, victim, 26);
        }
    }

    private static void shreds(ServerLevel level, LivingEntity victim, int count) {
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.COBWEB.defaultBlockState()), victim.getX(), victim.getY() + victim.getBbHeight() * 0.55, victim.getZ(), count,
                victim.getBbWidth() * 0.35, victim.getBbHeight() * 0.3, victim.getBbWidth() * 0.35, 0.06);
    }

    private static void sound(ServerLevel level, LivingEntity at, SoundEvent sound, float volume, float pitch) {
        level.playSound(null, at.getX(), at.getY() + 0.5, at.getZ(), sound, SoundSource.HOSTILE, volume, pitch);
    }

    private static void modify(LivingEntity victim, Holder<Attribute> attribute, Identifier id, double share) {
        AttributeInstance instance = victim.getAttribute(attribute);
        if (instance != null) {
            if (share == 0.0) {
                instance.removeModifier(id);
            } else {
                instance.addOrUpdateTransientModifier(new AttributeModifier(id, share, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            }
        }
    }

    /** Sagt es denen, die ihn sehen (nicht jeden Tick). */
    private static void show(LivingEntity victim, Bound bound, boolean now) {
        if (now || Math.abs(bound.sent - bound.strength) > 0.06f) {
            bound.sent = bound.strength;
            victim.setData(ModAttachments.WEBBED.get(), new Webbed(bound.kind, Math.max(0.01f, bound.strength)));
        }
    }

    // =====================================================================================
    // Jeder Tick
    // =====================================================================================

    @SubscribeEvent
    static void onTick(ServerTickEvent.Post event) {
        if (BOUND.isEmpty() || !event.getServer().tickRateManager().runsNormally()) {
            return;                                                                    // (steht die Zeit still, hält auch die Seide)
        }
        for (Map.Entry<LivingEntity, Bound> entry : new ArrayList<>(BOUND.entrySet())) {
            LivingEntity victim = entry.getKey();
            if (victim != null) {
                tick(victim, entry.getValue());
            }
        }
    }

    private static void tick(LivingEntity victim, Bound bound) {
        if (!victim.isAlive() || victim.isRemoved()) {
            free(victim);
            return;
        }
        bound.calm++;
        bound.strength -= bound.fades;
        if (bound.kind != Webbed.Kind.GRIP && victim.isOnFire()) {
            bound.strength -= 0.05f;
        }
        if (victim instanceof ServerPlayer player) {
            Input now = player.getLastClientInput();
            Input was = bound.last;
            boolean kicks = now.jump() && !was.jump() || now.shift() && !was.shift() || now.left() && !was.left() || now.right() && !was.right();
            bound.last = now;
            if (kicks && bound.calm >= 2) {
                struggle(victim, bound);
            }
        } else if (bound.kind.roots() && victim.getRandom().nextInt(9) == 0) {
            struggle(victim, bound);                                                       // (wer kein Spieler ist, strampelt von selbst)
        }
        if (bound.strength <= 0.0f) {
            free(victim);
        } else {
            show(victim, bound, false);
        }
    }

    private static void struggle(LivingEntity victim, Bound bound) {
        bound.calm = 0;
        bound.strength -= bound.kind == Webbed.Kind.NET ? KICK * 1.5f : bound.kind == Webbed.Kind.FROST ? KICK * 0.6f : KICK;
        bound.sent = -1.0f;
        if (victim.level() instanceof ServerLevel level && bound.kind != Webbed.Kind.GRIP) {
            shreds(level, victim, 5);
            sound(level, victim, SoundEvents.COBWEB_STEP, 0.8f, 0.8f + victim.getRandom().nextFloat() * 0.5f);
        }
    }

    // =====================================================================================
    // Freunde
    // =====================================================================================

    /** Ein Freund schneidet ihn los – das tut nicht weh. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void onAttack(AttackEntityEvent event) {
        Entity target = event.getTarget();
        Player player = event.getEntity();
        // wer selbst eingesponnen ist, kann nicht zuschlagen
        if (event.getEntity().getExistingDataOrNull(ModAttachments.WEBBED.get()) instanceof Webbed web && web.holds() && web.kind() == Webbed.Kind.COCOON) {
            event.setCanceled(true);
            return;
        }
        if (target instanceof LivingEntity victim && victim.getExistingDataOrNull(ModAttachments.WEBBED.get()) instanceof Webbed web && web.holds() && web.kind() != Webbed.Kind.GRIP
                && (victim instanceof Player || victim.isAlliedTo(player) || victim instanceof net.minecraft.world.entity.OwnableEntity pet && player.getUUID().equals(ownerOf(pet)))) {
            event.setCanceled(true);
            cut(player, victim);
        }
    }

    private static java.util.@Nullable UUID ownerOf(net.minecraft.world.entity.OwnableEntity pet) {
        return pet.getOwnerReference() == null ? null : pet.getOwnerReference().getUUID();
    }

    @SubscribeEvent
    static void onInteract(PlayerInteractEvent.EntityInteract event) {
        if (event.getItemStack().getItem() instanceof ShearsItem && event.getTarget() instanceof LivingEntity victim
                && victim.getExistingDataOrNull(ModAttachments.WEBBED.get()) instanceof Webbed web && web.holds() && web.kind() != Webbed.Kind.GRIP) {
            cut(event.getEntity(), victim);
            event.setCanceled(true);
        }
    }

    private static void cut(Player friend, LivingEntity victim) {
        if (!(friend.level() instanceof ServerLevel level)) {
            return;
        }
        ItemStack tool = friend.getMainHandItem();
        boolean sharp = tool.is(ItemTags.SWORDS) || tool.is(ItemTags.AXES) || tool.getItem() instanceof ShearsItem;
        shreds(level, victim, sharp ? 18 : 8);
        sound(level, victim, sharp ? SoundEvents.SHEARS_SNIP : SoundEvents.COBWEB_HIT, 1.0f, 1.0f);
        tear(victim, sharp ? 2.0f : PULL);
    }
}
