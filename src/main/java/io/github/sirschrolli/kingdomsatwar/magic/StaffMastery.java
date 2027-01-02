package io.github.sirschrolli.kingdomsatwar.magic;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.entity.dragon.DragonWar;
import io.github.sirschrolli.kingdomsatwar.hero.KillCredit;
import io.github.sirschrolli.kingdomsatwar.registry.ModDataComponents;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomModelData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityStruckByLightningEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import org.jspecify.annotations.Nullable;

/**
 * Meisterschaft des Aetherit-Stabs: Ein neuer Stab ist schwach – erst mit jedem Treffer auf einen Mob und jedem Mob, den er
 * bezwingt, wächst seine Kraft. Sechs Stufen (Lehrling, dann Stufe 1 bis 5: Adept, Magier, Magister, Erzmagier,
 * Aetherfürst bei 1.000, 2.000, 5.000, 10.000 und 100.000 Erfahrung) bestimmen Stärke (60 % bis 150 %), Abklingzeit, wie
 * schnell sich ein Zauber aufladen lässt und wie viel Mana man hat; mit jeder Stufe wird auch der Stab selbst
 * prächtiger.
 *
 * <p>Seit 1.1 lernt ein Stab nur noch im Kampf: {@value #HIT_XP} Erfahrung für jeden Treffer auf einen Mob (mit einem Zauber oder mit dem
 * Stab selbst), {@value #KILL_XP} für seinen Tod – auch wenn er erst an den Flammen, am Frost oder am Sturz danach stirbt oder (seit 1.1.2)
 * eine Wache oder ein Mitspieler den letzten Schlag setzt. Heilen bringt
 * {@value #HEAL_XP} für jeden, der dabei wirklich Leben zurückbekam. Zaubern ins Leere bringt nichts mehr, und alle Stäbe von früher fangen von vorn an ({@link #renew}).
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class StaffMastery {
    /** Höchstens so viel Kraft bringt das volle Aufladen (Rechtsklick halten). */
    public static final float CHARGE_BONUS = 0.5f;
    /** Erfahrung für einen Treffer auf einen Mob. */
    public static final int HIT_XP = 5;
    /** Erfahrung für den Tod eines Mobs. */
    public static final int KILL_XP = 20;
    /** Erfahrung für jeden, den ein Heilzauber wirklich geheilt hat. */
    public static final int HEAL_XP = 5;
    /** So lange nach dem letzten Treffer des Stabs zählt ein Tod ohne Täter (Flammen, Frost, Sturz) noch für ihn (Ticks). */
    private static final int AFTERMATH = 100;
    /** Wer den Mob zuletzt mit seinem Stab traf und wann (am Mob gespeichert). */
    private static final String STRUCK_BY = "kingdomsatwar.staff_by";
    private static final String STRUCK_AT = "kingdomsatwar.staff_at";
    /** Am Blitz, den ein Stab gerufen hat. */
    private static final String BOLT = "kingdomsatwar.staff_bolt";

    public enum Rank {
        APPRENTICE(0, 0.6f, 24, 1.25f),
        ADEPT(1_000, 0.75f, 22, 1.15f),
        MAGE(2_000, 0.9f, 19, 1.05f),
        MAGISTER(5_000, 1.05f, 16, 1.0f),
        ARCHMAGE(10_000, 1.2f, 13, 0.9f),
        AETHERLORD(100_000, 1.5f, 10, 0.8f);

        private final int xp;
        private final float power;
        private final int chargeTicks;
        private final float cooldown;

        Rank(int xp, float power, int chargeTicks, float cooldown) {
            this.xp = xp;
            this.power = power;
            this.chargeTicks = chargeTicks;
            this.cooldown = cooldown;
        }

        public String id() {
            return this.name().toLowerCase(Locale.ROOT);
        }

        /** Stufe 0 (Lehrling) bis 5 (Aetherfürst). */
        public int level() {
            return this.ordinal();
        }

        /** Ab so viel Erfahrung gilt der Rang. */
        public int xp() {
            return this.xp;
        }

        /** Stärke der Zauber (Schaden, Heilung, Rückstoß). */
        public float power() {
            return this.power;
        }

        /** So viele Ticks dauert das volle Aufladen. */
        public int chargeTicks() {
            return this.chargeTicks;
        }

        /** Faktor auf die Abklingzeit. */
        public float cooldown() {
            return this.cooldown;
        }

        public @Nullable Rank next() {
            return this.ordinal() + 1 < values().length ? values()[this.ordinal() + 1] : null;
        }

        public MutableComponent displayName() {
            return Component.translatable("staff.kingdomsatwar.rank." + this.id());
        }

        public static Rank of(int xp) {
            Rank rank = APPRENTICE;
            for (Rank r : values()) {
                if (xp >= r.xp) {
                    rank = r;
                }
            }
            return rank;
        }
    }

    private StaffMastery() {}

    public static int xp(ItemStack staff) {
        return staff.getOrDefault(ModDataComponents.STAFF_XP.get(), 0);
    }

    public static Rank rank(ItemStack staff) {
        return Rank.of(xp(staff));
    }

    /** Stärke eines Zaubers aus diesem Stab: Rang mal Ladung (0–1). */
    public static float power(ItemStack staff, float charge) {
        return rank(staff).power() * (1.0f + CHARGE_BONUS * Mth.clamp(charge, 0.0f, 1.0f));
    }

    /** Fortschritt bis zum nächsten Rang (0–1; beim höchsten Rang 1). */
    public static float progress(ItemStack staff) {
        int xp = xp(staff);
        Rank rank = Rank.of(xp);
        Rank next = rank.next();
        return next == null ? 1.0f : Mth.clamp((xp - rank.xp()) / (float) (next.xp() - rank.xp()), 0.0f, 1.0f);
    }

    /** Setzt die Erfahrung (Tests, Befehle) und passt das Aussehen an. */
    public static void setXp(ItemStack staff, int xp) {
        staff.remove(ModDataComponents.STAFF_MASTERY.get());
        if (xp <= 0) {
            staff.remove(ModDataComponents.STAFF_XP.get());
        } else {
            staff.set(ModDataComponents.STAFF_XP.get(), xp);
        }
        syncLook(staff);
    }

    /** Ein Stab von vor 1.1 fängt von vorn an (seine Zauber behält er); wer ihn trägt, erfährt es. */
    static void renew(ItemStack staff, @Nullable ServerPlayer owner) {
        Integer old = staff.remove(ModDataComponents.STAFF_MASTERY.get());
        syncLook(staff);
        if (old != null && old >= Rank.ADEPT.xp() && owner != null) {
            owner.sendSystemMessage(Component.translatable("staff.kingdomsatwar.renewed", HIT_XP, KILL_XP, HEAL_XP).withStyle(ChatFormatting.LIGHT_PURPLE));
        }
    }

    /** Erfahrung für den Stab; beim Aufstieg leuchtet er auf und der Spieler erfährt es. */
    public static void award(ServerPlayer player, ItemStack staff, int amount) {
        if (amount <= 0 || staff.isEmpty()) {
            return;
        }
        Rank before = rank(staff);
        setXp(staff, xp(staff) + amount);
        Rank after = rank(staff);
        if (after != before) {
            ServerLevel level = player.level();
            player.sendSystemMessage(Component.translatable("staff.kingdomsatwar.rank_up", after.level(),
                    after.displayName().withStyle(ChatFormatting.LIGHT_PURPLE)).withStyle(ChatFormatting.GOLD));
            player.sendOverlayMessage(Component.translatable("staff.kingdomsatwar.rank_up.overlay", after.level(), after.displayName())
                    .withColor(Spell.AETHER_COLOR));
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.8f, 1.4f);
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.2f, 0.8f);
            for (int i = 0; i < 40; i++) {
                double a = i * Mth.TWO_PI / 40;
                level.sendParticles(new DustParticleOptions(Spell.AETHER_COLOR, 1.2f), player.getX() + Math.cos(a) * 1.2, player.getY() + 0.1 + i * 0.05,
                        player.getZ() + Math.sin(a) * 1.2, 1, 0, 0, 0, 0);
            }
            level.sendParticles(ParticleTypes.END_ROD, player.getX(), player.getY(1.0), player.getZ(), 30, 0.6, 0.8, 0.6, 0.08);
        }
    }

    /**
     * Aussehen des Stabs: Rang (Stufe des Modells) und Farbe des gewählten Zaubers (der Kristall leuchtet in ihr) als
     * {@link DataComponents#CUSTOM_MODEL_DATA}.
     */
    public static void syncLook(ItemStack staff) {
        CustomModelData wanted = new CustomModelData(List.of((float) rank(staff).ordinal()), List.of(), List.of(),
                List.of(KnownSpells.of(staff).selected().color()));
        if (!wanted.equals(staff.get(DataComponents.CUSTOM_MODEL_DATA))) {
            staff.set(DataComponents.CUSTOM_MODEL_DATA, wanted);
        }
    }

    /** Jeder Treffer des Stabs auf einen Mob bringt ihn voran. */
    @SubscribeEvent
    static void onDamage(LivingDamageEvent.Post event) {
        DamageSource source = event.getSource();
        ServerPlayer player = null;
        if (source.getEntity() instanceof ServerPlayer hitter) {
            player = isStaff(source) ? hitter : null;
        } else if (source.getEntity() == null && source.is(DamageTypes.LIGHTNING_BOLT)) {
            player = struckBy(event.getEntity(), 0);          // der Blitz eines Stabs, in diesem Augenblick (onLightning)
        }
        if (player == null || event.getInflictedDamage() <= 0.0f || !counts(event.getEntity(), player)) {
            return;
        }
        ItemStack staff = AetheritStaffItem.heldStaff(player);
        if (staff.isEmpty()) {
            return;
        }
        struck(event.getEntity(), player);
        award(player, staff, HIT_XP);
    }

    /** Merkt an einem Blitz, dass er aus einem Stab kam. */
    public static void mark(LightningBolt bolt) {
        bolt.getPersistentData().putBoolean(BOLT, true);
    }

    /** Minecrafts Blitz nennt in seinem Schaden keinen Täter: Wen der Blitz eines Stabs trifft, der merkt sich vorher, von wem er kam. */
    @SubscribeEvent
    static void onLightning(EntityStruckByLightningEvent event) {
        ServerPlayer player = event.getLightning().getCause();
        if (player != null && event.getLightning().getPersistentData().getBooleanOr(BOLT, false) && event.getEntity() instanceof LivingEntity target
                && counts(target, player)) {
            struck(target, player);
        }
    }

    private static void struck(LivingEntity target, ServerPlayer player) {
        CompoundTag data = target.getPersistentData();
        data.store(STRUCK_BY, UUIDUtil.CODEC, player.getUUID());
        data.putLong(STRUCK_AT, player.level().getGameTime());
        KillCredit.struckByStaff(target, player);
    }

    /** Wer {@code target} in den letzten {@code within} Ticks mit seinem Stab traf (und noch im Spiel ist). */
    private static @Nullable ServerPlayer struckBy(LivingEntity target, long within) {
        CompoundTag data = target.getPersistentData();
        java.util.UUID by = data.read(STRUCK_BY, UUIDUtil.CODEC).orElse(null);
        return by != null && target.level() instanceof ServerLevel level && level.getGameTime() - data.getLongOr(STRUCK_AT, 0L) <= within
                ? level.getServer().getPlayerList().getPlayer(by) : null;
    }

    /**
     * Stirbt ein Mob durch den Stab (oder gleich danach an den Flammen, am Frost, am Sturz), bringt das noch mehr. Seit 1.1.2 auch dem, der ihn
     * mit dem Stab getroffen hat, wenn ein anderer den letzten Schlag setzt: eine Wache, ein Soldat, ein Mitspieler.
     */
    @SubscribeEvent
    static void onDeath(LivingDeathEvent event) {
        net.minecraft.world.entity.Entity killer = event.getSource().getEntity();
        java.util.Set<ServerPlayer> mages = new java.util.LinkedHashSet<>();
        if (killer == null) {
            ServerPlayer player = struckBy(event.getEntity(), AFTERMATH);
            if (player != null) {
                mages.add(player);
            }
        } else {
            mages.addAll(KillCredit.mages(event));
            // wer ihn am Ende selbst mit etwas anderem erschlägt, dem lernt der Stab daraus nichts
            mages.remove(killer);
            if (killer instanceof ServerPlayer slayer && isStaff(event.getSource())) {
                mages.add(slayer);
            }
        }
        for (ServerPlayer player : mages) {
            ItemStack staff = counts(event.getEntity(), player) ? AetheritStaffItem.heldStaff(player) : ItemStack.EMPTY;
            if (!staff.isEmpty()) {
                award(player, staff, KILL_XP);
            }
        }
    }

    /** Ein Heilzauber hat so viele Verletzte geheilt (den Zaubernden mitgezählt): Auch daran wächst der Stab. */
    static void healed(ServerPlayer player, int count) {
        ItemStack staff = AetheritStaffItem.heldStaff(player);
        if (!staff.isEmpty()) {
            award(player, staff, HEAL_XP * count);
        }
    }

    /** Nur Mobs zählen, und nicht die eigenen Tiere (auch Pferde), Drachen und Soldaten. */
    private static boolean counts(LivingEntity target, ServerPlayer player) {
        return target instanceof Mob && !Spell.isAlly(player, target) && !player.getUUID().equals(DragonWar.ownerOf(target));
    }

    /** Kam der Schaden von einem Zauber oder von einem Schlag mit dem Stab? */
    private static boolean isStaff(DamageSource source) {
        return source.is(DamageTypes.INDIRECT_MAGIC) || source.is(DamageTypes.MAGIC) || source.is(DamageTypes.FIREBALL)
                || source.is(DamageTypes.LIGHTNING_BOLT) || source.is(DamageTypes.FREEZE)
                || source.getWeaponItem() != null && source.getWeaponItem().getItem() instanceof AetheritStaffItem;
    }
}
