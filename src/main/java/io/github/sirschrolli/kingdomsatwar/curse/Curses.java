package io.github.sirschrolli.kingdomsatwar.curse;

import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.economy.Coin;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.registry.Cursed;
import io.github.sirschrolli.kingdomsatwar.rune.RuneEffects;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import org.jspecify.annotations.Nullable;

/**
 * Die verfluchten Gegenstände (seit 3.6.3). Waffen und Rüstungsteile aus den Truhen der Dungeons und Grüfte tragen mitunter einen
 * {@link Curse Fluch} – und sind dafür stärker: eine Waffe {@link #WEAPON_DAMAGE} Schaden mehr, ein Rüstungsteil {@link #ARMOR} Rüstung und
 * {@link #TOUGHNESS} Härte mehr. Lösen kann den Fluch nur ein {@link PriestEntity Priester} – für eine Goldmünze, für Diamant zwei, für
 * Netherit drei. Ein gelöstes Stück behält seine Kraft.
 */
public final class Curses {
    /** Was eine verfluchte Waffe mehr trifft. */
    public static final double WEAPON_DAMAGE = 3.0;
    /** Was ein verfluchtes Rüstungsteil mehr schützt: Rüstung … */
    public static final double ARMOR = 2.0;
    /** … und Härte. */
    public static final double TOUGHNESS = 1.0;
    /** Blutzoll: so viele Lebenspunkte kostet jeder Treffer (nie unter einen). */
    public static final float BLOOD_TOLL = 1.0f;
    /** Nimmersatt: so viel Erschöpfung je Sekunde und Stück (wie der Effekt Hunger). */
    public static final float HUNGER_EXHAUSTION = 0.1f;
    /** Finsternis: je Sekunde und Stück eine Aussicht von 1 zu so vielen … */
    public static final int DARKNESS_ODDS = 45;
    /** … auf so lange Dunkelheit (Takte). */
    public static final int DARKNESS_TICKS = 110;

    private static final EquipmentSlot[] ARMOR_SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    private Curses() {}

    // =====================================================================================
    // Was ein Stück trägt
    // =====================================================================================

    /** Der Fluch eines Stücks (wirkend oder gelöst), oder null. */
    public static @Nullable CursedItem of(ItemStack stack) {
        return stack.isEmpty() ? null : stack.get(Cursed.CURSE.get());
    }

    /** Trägt das Stück einen Fluch, der noch wirkt? */
    public static boolean cursed(ItemStack stack) {
        CursedItem curse = of(stack);
        return curse != null && curse.active();
    }

    /** Eine Nahkampfwaffe, die einen Fluch tragen kann (dieselben wie bei den Runen). */
    public static boolean weapon(ItemStack stack) {
        return RuneEffects.isWeapon(stack);
    }

    /** Ein Rüstungsteil, das einen Fluch tragen kann (dieselben wie bei den Runen). */
    public static boolean armor(ItemStack stack) {
        return RuneEffects.isArmor(stack);
    }

    /** Welche Flüche an diesem Stück haften können (keine, wenn es weder Waffe noch Rüstungsteil ist). */
    public static List<Curse> choices(ItemStack stack) {
        boolean weapon = weapon(stack);
        if (!weapon && !armor(stack)) {
            return List.of();
        }
        List<Curse> out = new ArrayList<>();
        for (Curse curse : Curse.values()) {
            if (curse.fits(weapon)) {
                out.add(curse);
            }
        }
        return out;
    }

    /** Das Stück mit diesem Fluch; die Bindung bringt den Fluch der Bindung von Minecraft mit (er hält die Rüstung am Leib). */
    public static ItemStack curse(ItemStack stack, Curse curse, HolderLookup.Provider registries) {
        ItemStack out = stack.copyWithCount(1);
        out.set(Cursed.CURSE.get(), new CursedItem(curse, false));
        // ein dunkler Schimmer – er bleibt, auch wenn der Fluch gelöst ist (die Kraft bleibt ja auch)
        out.set(net.minecraft.core.component.DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        if (curse == Curse.BINDING) {
            Holder<Enchantment> binding = registries.lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.BINDING_CURSE);
            EnchantmentHelper.updateEnchantments(out, enchantments -> enchantments.set(binding, 1));
        }
        return out;
    }

    /** Das Stück mit gelöstem Fluch: es behält seine Kraft, die Bindung fällt ab. */
    public static ItemStack lift(ItemStack stack) {
        CursedItem curse = of(stack);
        if (curse == null || !curse.active()) {
            return stack;
        }
        ItemStack out = stack.copy();
        out.set(Cursed.CURSE.get(), curse.lift());
        if (curse.curse() == Curse.BINDING) {
            EnchantmentHelper.updateEnchantments(out, enchantments -> enchantments.removeIf(e -> e.is(Enchantments.BINDING_CURSE)));
        }
        return out;
    }

    /** Was ein Priester für dieses Stück nimmt: eine Goldmünze, für Diamant zwei, für Netherit drei. */
    public static int price(ItemStack stack) {
        String path = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        int gold = path.contains("netherite") ? 3 : path.contains("diamond") ? 2 : 1;
        return gold * Coin.GOLD.value();
    }

    // =====================================================================================
    // Was auf einem Spieler liegt
    // =====================================================================================

    /** Wie viele Stücke mit diesem Fluch gerade wirken: die Waffe in der Hand, die Rüstung am Leib. */
    public static int worn(Player player, Curse curse) {
        int count = 0;
        ItemStack hand = player.getMainHandItem();
        CursedItem held = of(hand);
        if (held != null && held.active() && held.curse() == curse && weapon(hand)) {
            count++;
        }
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            CursedItem piece = of(player.getItemBySlot(slot));
            if (piece != null && piece.active() && piece.curse() == curse) {
                count++;
            }
        }
        return count;
    }

    /** Trägt der Spieler irgendwo (Inventar, Hände, Rüstung) ein Stück, auf dem dieser Fluch noch liegt? */
    public static boolean carries(Player player, @Nullable Curse curse) {
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            CursedItem item = of(inventory.getItem(slot));
            if (item != null && item.active() && (curse == null || item.curse() == curse)) {
                return true;
            }
        }
        return false;
    }

    // =====================================================================================
    // Beim Priester
    // =====================================================================================

    /** Wo das Stück liegt, das der Priester lösen soll: in der Hand oder am Leib. */
    private record Spot(@Nullable InteractionHand hand, @Nullable EquipmentSlot slot, ItemStack stack) {}

    /** Das Stück, das der Priester löst: das in der Hand, sonst eine verfluchte Rüstung am Leib (die man ja nicht ablegen kann). */
    private static @Nullable Spot target(Player player) {
        ItemStack hand = player.getMainHandItem();
        if (cursed(hand)) {
            return new Spot(InteractionHand.MAIN_HAND, null, hand);
        }
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            ItemStack piece = player.getItemBySlot(slot);
            if (cursed(piece)) {
                return new Spot(null, slot, piece);
            }
        }
        return null;
    }

    /**
     * Ein Spieler spricht den Priester an: Hält er ein verfluchtes Stück in der Hand oder trägt er eine verfluchte Rüstung, löst der
     * Priester den Fluch, wenn der Spieler zahlen kann (sonst nennt er den Preis). Trägt er nur irgendwo im Gepäck etwas Verfluchtes,
     * spürt der Priester es; sonst grüßt er. Vampiren hilft er nicht.
     *
     * @return ob ein Fluch gelöst wurde
     */
    public static boolean visit(ServerPlayer player, PriestEntity priest) {
        if (io.github.sirschrolli.kingdomsatwar.vampire.Vampirism.shunned(player)) {
            priest.refuse(player);
            player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.priest.vampire", priest.title())
                    .withStyle(ChatFormatting.DARK_RED));
            return false;
        }
        Spot spot = target(player);
        if (spot == null) {
            if (carries(player, null)) {
                player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.priest.sense", priest.title())
                        .withStyle(ChatFormatting.LIGHT_PURPLE));
            } else {
                CursedItem held = of(player.getMainHandItem());
                player.sendOverlayMessage(Component.translatable(held != null ? "message.kingdomsatwar.priest.clean"
                        : "message.kingdomsatwar.priest.greet", priest.title()).withStyle(ChatFormatting.GOLD));
            }
            priest.playSound(io.github.sirschrolli.kingdomsatwar.registry.ModSounds.human(priest.isFeminine()).ambient().get(), 0.6f,
                    priest.getVoicePitch());
            return false;
        }
        int price = price(spot.stack());
        if (!player.isCreative() && !Coins.canAfford(player, price)) {
            priest.refuse(player);
            player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.priest.price", priest.title(), Coins.format(price))
                    .withStyle(ChatFormatting.GOLD));
            return false;
        }
        if (!player.isCreative() && !Coins.pay(player, price)) {
            priest.refuse(player);
            return false;
        }
        ItemStack lifted = lift(spot.stack());
        if (spot.hand() != null) {
            player.setItemInHand(spot.hand(), lifted);
        } else if (spot.slot() != null) {
            player.setItemSlot(spot.slot(), lifted);
        }
        priest.bless(player);
        ServerLevel level = player.level();
        level.playSound(null, priest.getX(), priest.getY(), priest.getZ(), SoundEvents.BELL_RESONATE, SoundSource.NEUTRAL, 0.8f, 1.2f);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 1.2f, 0.8f);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0f, 1.3f);
        // der Fluch fährt als dunkle Seelen aus, Licht umgibt den Spieler
        level.sendParticles(ParticleTypes.SOUL, player.getX(), player.getY() + 1.0, player.getZ(), 8, 0.3, 0.5, 0.3, 0.04);
        level.sendParticles(ParticleTypes.WITCH, player.getX(), player.getY() + 1.2, player.getZ(), 10, 0.3, 0.4, 0.3, 0.1);
        level.sendParticles(ParticleTypes.WAX_OFF, player.getX(), player.getY() + 1.0, player.getZ(), 20, 0.5, 0.7, 0.5, 0.0);
        player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.priest.lifted", priest.title(), lifted.getHoverName())
                .withStyle(ChatFormatting.GOLD));
        Achievements.grant(player, "adventure/curse_lifted");
        return true;
    }
}
