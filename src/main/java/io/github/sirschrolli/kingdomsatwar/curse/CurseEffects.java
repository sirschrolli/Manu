package io.github.sirschrolli.kingdomsatwar.curse;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.smithing.ForgeQuality;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.ItemAttributeModifierEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingEquipmentChangeEvent;
import net.neoforged.neoforge.event.entity.player.CanPlayerSleepEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Was die Flüche tun (seit 3.6.3) – und was ein verfluchtes Stück stärker macht. Die Kraft steht als Eigenschaft am Stück (sie bleibt auch,
 * wenn der Fluch gelöst ist); der Blutzoll folgt jedem Treffer, Nimmersatt und Finsternis wirken jede Sekunde, Ruhelos verwehrt den Schlaf,
 * die Bindung ist die von Minecraft. Im Tooltip steht der Fluch unter dem Namen.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class CurseEffects {
    /** Die Farbe der Flüche (Name und Zeile im Tooltip). */
    public static final int COLOR = 0xB86BE8;
    /** Die Farbe eines gelösten Fluchs. */
    public static final int LIFTED_COLOR = 0xF0D890;

    private static final DustParticleOptions BLOOD = new DustParticleOptions(0x8A1010, 0.9f);

    private CurseEffects() {}

    // =====================================================================================
    // Die Kraft
    // =====================================================================================

    @SubscribeEvent
    static void onAttributes(ItemAttributeModifierEvent event) {
        ItemStack stack = event.getItemStack();
        if (Curses.of(stack) == null) {
            return;
        }
        if (Curses.weapon(stack)) {
            event.addModifier(Attributes.ATTACK_DAMAGE, new AttributeModifier(KingdomsAtWar.id("curse_power"), Curses.WEAPON_DAMAGE,
                    AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND);
            return;
        }
        EquipmentSlot slot = ForgeQuality.armorSlot(stack);
        if (slot == null || !Curses.armor(stack)) {
            return;
        }
        // je Platz eine eigene Kennung – sonst zählte von vier verfluchten Teilen nur eines
        Identifier id = KingdomsAtWar.id("curse_power").withSuffix("/" + slot.getSerializedName());
        EquipmentSlotGroup group = EquipmentSlotGroup.bySlot(slot);
        event.addModifier(Attributes.ARMOR, new AttributeModifier(id, Curses.ARMOR, AttributeModifier.Operation.ADD_VALUE), group);
        event.addModifier(Attributes.ARMOR_TOUGHNESS, new AttributeModifier(id, Curses.TOUGHNESS, AttributeModifier.Operation.ADD_VALUE), group);
    }

    // =====================================================================================
    // Blutzoll
    // =====================================================================================

    /** Der Spieler hinter einem Nahkampftreffer mit einer Blutzoll-Waffe in der Hand (Geschosse und Dornen zählen nicht), oder null. */
    static @org.jspecify.annotations.Nullable Player bloodPayer(DamageSource source) {
        if (!(source.getEntity() instanceof Player player) || source.getDirectEntity() != player || source.is(DamageTypes.THORNS)) {
            return null;
        }
        CursedItem curse = Curses.of(player.getMainHandItem());
        return curse != null && curse.active() && curse.curse() == Curse.BLOOD && Curses.weapon(player.getMainHandItem()) ? player : null;
    }

    @SubscribeEvent
    static void onDamage(LivingDamageEvent.Post event) {
        if (event.getInflictedDamage() <= 0.0f || event.getEntity().level().isClientSide()) {
            return;
        }
        Player player = bloodPayer(event.getSource());
        if (player == null || player.isCreative() || player == event.getEntity()) {
            return;
        }
        toll(player);
    }

    /** Die Klinge trinkt: ein halber Herzpunkt (nie unter einen Lebenspunkt), ein paar dunkle Tropfen. */
    public static void toll(Player player) {
        float health = player.getHealth();
        if (health > 1.0f) {
            player.setHealth(Math.max(1.0f, health - Curses.BLOOD_TOLL));
        }
        if (player.level() instanceof ServerLevel level) {
            Vec3 hand = player.getEyePosition().add(player.getLookAngle().scale(0.4)).add(0.0, -0.5, 0.0);
            level.sendParticles(BLOOD, hand.x, hand.y, hand.z, 5, 0.12, 0.12, 0.12, 0.0);
        }
    }

    // =====================================================================================
    // Nimmersatt und Finsternis (jede Sekunde), ein dunkler Hauch um die verfluchte Waffe
    // =====================================================================================

    @SubscribeEvent
    static void onTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (player.level().isClientSide() || player.tickCount % 20 != 7 || player.isSpectator()) {
            return;
        }
        tick(player);
    }

    /** Eine Sekunde unter den Flüchen. */
    public static void tick(Player player) {
        int hunger = Curses.worn(player, Curse.HUNGER);
        if (hunger > 0 && !player.isCreative()) {
            player.causeFoodExhaustion(Curses.HUNGER_EXHAUSTION * hunger);
        }
        int dark = Curses.worn(player, Curse.DARKNESS);
        for (int i = 0; i < dark; i++) {
            if (player.getRandom().nextInt(Curses.DARKNESS_ODDS) == 0 && !player.hasEffect(MobEffects.DARKNESS)) {
                darken(player);
                break;
            }
        }
        if (player.level() instanceof ServerLevel level && Curses.cursed(player.getMainHandItem()) && Curses.weapon(player.getMainHandItem())
                && player.getRandom().nextInt(3) == 0) {
            Vec3 hand = player.getEyePosition().add(player.getLookAngle().scale(0.5)).add(0.0, -0.6, 0.0);
            level.sendParticles(ParticleTypes.WITCH, hand.x, hand.y, hand.z, 2, 0.15, 0.2, 0.15, 0.0);
        }
    }

    /** Dunkelheit legt sich über den Spieler, ein fernes Raunen. */
    public static void darken(Player player) {
        player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, Curses.DARKNESS_TICKS, 0, false, false, true));
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.AMBIENT_CAVE.value(), SoundSource.AMBIENT,
                0.6f, 0.7f);
    }

    // =====================================================================================
    // Ruhelos
    // =====================================================================================

    @SubscribeEvent
    static void onSleep(CanPlayerSleepEvent event) {
        if (event.getProblem() == null && Curses.carries(event.getEntity(), Curse.RESTLESS)) {
            event.setProblem(new Player.BedSleepingProblem(Component.translatable("message.kingdomsatwar.curse.restless")));
        }
    }

    // =====================================================================================
    // Anzeige und Erfolg
    // =====================================================================================

    /** Unter dem Namen der Fluch und was er tut (und wer ihn löst); ein gelöster Fluch als goldene Zeile. Der Name wird violett. */
    @SubscribeEvent
    static void onTooltip(ItemTooltipEvent event) {
        CursedItem curse = Curses.of(event.getItemStack());
        if (curse == null) {
            return;
        }
        List<Component> lines = event.getToolTip();
        if (lines.isEmpty()) {
            return;
        }
        int at = 1;
        if (curse.active()) {
            lines.set(0, lines.get(0).copy().withColor(COLOR));
            lines.add(at++, Component.translatable("tooltip.kingdomsatwar.curse", curse.curse().displayName()).withColor(COLOR));
            lines.add(at++, Component.literal("  ").append(curse.curse().effect()).withStyle(ChatFormatting.GRAY));
            lines.add(at, Component.literal("  ").append(Component.translatable("tooltip.kingdomsatwar.curse.priest"))
                    .withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
        } else {
            lines.add(at, Component.translatable("tooltip.kingdomsatwar.curse.lifted", curse.curse().displayName()).withColor(LIFTED_COLOR));
        }
    }

    /** Wer zum ersten Mal ein verfluchtes Stück führt oder anlegt: „Stark, aber verflucht“. */
    @SubscribeEvent
    static void onEquipment(LivingEquipmentChangeEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !Curses.cursed(event.getTo())) {
            return;
        }
        EquipmentSlot slot = event.getSlot();
        boolean worn = slot == EquipmentSlot.MAINHAND ? Curses.weapon(event.getTo()) : slot.getType() == EquipmentSlot.Type.HUMANOID_ARMOR;
        if (worn) {
            Achievements.grant(player, "adventure/cursed_item");
        }
    }
}
