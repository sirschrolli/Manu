package io.github.sirschrolli.kingdomsatwar.dungeon;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.loot.ModLootTables;
import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.core.Holder;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingExperienceDropEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * Die Champions der Dungeons (seit 3.2.11): selten wird ein gewöhnlicher Gegner zum Champion – zweieinhalbmal so viel Leben, anderthalbmal
 * so viel Schaden, kaum zurückzustoßen und etwas besser gepanzert, mit goldenem Namen und einer leuchtenden Aura in den Farben seiner
 * Dungeonart (Seelenfeuer in der Gruft, Glut in der Schmiede, Schneeflocken im Eis, Leuchtfunken in den versunkenen Hallen). Höchstens
 * einer je Raum, nie ein Wächter oder Endgegner; je tiefer die Ebene, desto öfter. Besiegt ihn ein Spieler, lässt er eine Ziehung aus
 * den Dungeontruhen seiner Ebene fallen (ab der dritten Ebene aus den Schatzkammern), dazu Goldmünzen und dreimal so viel Erfahrung.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class DungeonChampions {
    public static final String TAG = "kaw_champion";
    private static final String THEME = "kaw_champion_theme_";
    private static final String FLOOR = "kaw_champion_floor_";
    public static final Identifier MODIFIER = KingdomsAtWar.id("dungeon_champion");
    public static final double HEALTH = 2.5;
    public static final double DAMAGE = 1.5;
    /** Ab dieser Ebene (0 = oberste) stammt die Beute aus den Schatzkammern. */
    public static final int TREASURE_FLOOR = 2;

    private DungeonChampions() {}

    /** Wie wahrscheinlich ein Raum mit Gegnern einen Champion hat: jeder zehnte, je Ebene tiefer zwei von hundert mehr (höchstens jeder fünfte). */
    public static float roomChance(int floor) {
        return Math.min(0.2f, 0.1f + 0.02f * Math.max(0, floor));
    }

    /** Wird in diesem Raum einer zum Champion (der Zufall des Raums)? */
    public static boolean roll(RandomSource random, int floor) {
        return random.nextFloat() < roomChance(floor);
    }

    public static boolean is(Entity entity) {
        return entity.entityTags().contains(TAG);
    }

    /** Macht {@code mob} zum Champion (vor dem Erscheinen). */
    public static void crown(Mob mob, DungeonTheme theme, int floor) {
        if (is(mob)) {
            return;
        }
        mob.addTag(TAG);
        mob.addTag(THEME + theme.name().toLowerCase(Locale.ROOT));
        mob.addTag(FLOOR + Math.max(0, floor));
        modify(mob, Attributes.MAX_HEALTH, HEALTH - 1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        modify(mob, Attributes.ATTACK_DAMAGE, DAMAGE - 1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        modify(mob, Attributes.KNOCKBACK_RESISTANCE, 0.5, AttributeModifier.Operation.ADD_VALUE);
        modify(mob, Attributes.ARMOR, 4.0, AttributeModifier.Operation.ADD_VALUE);
        mob.setHealth(mob.getMaxHealth());
        mob.setCustomName(Component.translatable("entity.kingdomsatwar.champion", mob.getType().getDescription()).withStyle(ChatFormatting.GOLD));
        mob.setPersistenceRequired();
    }

    private static void modify(Mob mob, Holder<Attribute> attribute, double amount, AttributeModifier.Operation operation) {
        var instance = mob.getAttribute(attribute);
        if (instance != null && !instance.hasModifier(MODIFIER)) {
            instance.addPermanentModifier(new AttributeModifier(MODIFIER, amount, operation));
        }
    }

    /** Die Dungeonart, aus der der Champion stammt (nach seinem Zeichen). */
    public static DungeonTheme theme(Entity entity) {
        for (String tag : entity.entityTags()) {
            if (tag.startsWith(THEME)) {
                try {
                    return DungeonTheme.valueOf(tag.substring(THEME.length()).toUpperCase(Locale.ROOT));
                } catch (IllegalArgumentException ignored) {
                    return DungeonTheme.CRYPT;
                }
            }
        }
        return DungeonTheme.CRYPT;
    }

    /** Die Ebene, auf der der Champion erschien. */
    public static int floor(Entity entity) {
        for (String tag : entity.entityTags()) {
            if (tag.startsWith(FLOOR)) {
                try {
                    return Integer.parseInt(tag.substring(FLOOR.length()));
                } catch (NumberFormatException ignored) {
                    return 0;
                }
            }
        }
        return 0;
    }

    /** Woraus seine Beute stammt. */
    public static ResourceKey<LootTable> lootTable(int floor) {
        return floor >= TREASURE_FLOOR ? ModLootTables.DUNGEON_TREASURE : ModLootTables.DUNGEON_ROOM;
    }

    // =====================================================================================
    // Aura, Beute, Erfahrung
    // =====================================================================================

    /** Die leuchtende Aura: ein Schimmer und die Funken seiner Dungeonart, ringsum aufsteigend. */
    @SubscribeEvent
    static void onEntityTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof Mob mob) || (mob.tickCount + mob.getId()) % 4 != 0 || !(mob.level() instanceof ServerLevel level)
                || !is(mob) || mob.isInvisible() || !mob.isAlive()) {
            return;
        }
        ParticleOptions spark = switch (theme(mob)) {
            case CRYPT -> ParticleTypes.SOUL_FIRE_FLAME;
            case FORGE -> ParticleTypes.FLAME;
            case ICE -> ParticleTypes.SNOWFLAKE;
            case SUNKEN -> ParticleTypes.GLOW;
            case TOMB -> ParticleTypes.WAX_ON;
            case NEST -> ParticleTypes.ITEM_COBWEB;
            case FUNGAL -> ParticleTypes.SPORE_BLOSSOM_AIR;
            case CLOCKWORK -> ParticleTypes.ELECTRIC_SPARK;
        };
        double w = mob.getBbWidth() * 0.6 + 0.2;
        double angle = (mob.tickCount * 0.35) % (Math.PI * 2.0);
        for (int k = 0; k < 2; k++) {
            double a = angle + k * Math.PI;
            level.sendParticles(spark, mob.getX() + Math.cos(a) * w, mob.getY() + 0.1 + level.getRandom().nextDouble() * mob.getBbHeight(),
                    mob.getZ() + Math.sin(a) * w, 1, 0.02, 0.04, 0.02, 0.01);
        }
        level.sendParticles(ParticleTypes.END_ROD, mob.getX(), mob.getY() + mob.getBbHeight() * 0.6, mob.getZ(), 1, w * 0.6,
                mob.getBbHeight() * 0.35, w * 0.6, 0.005);
    }

    /** Die bessere Beute: eine Ziehung aus den Dungeontruhen seiner Ebene und Goldmünzen – wenn ein Spieler ihn besiegt hat. */
    @SubscribeEvent
    static void onDrops(LivingDropsEvent event) {
        if (!(event.getEntity() instanceof Mob mob) || !is(mob) || !(mob.level() instanceof ServerLevel level)
                || !(event.getSource().getEntity() instanceof ServerPlayer player)) {
            return;
        }
        for (ItemStack stack : bonusLoot(level, mob, player.getLuck())) {
            event.getDrops().add(new ItemEntity(level, mob.getX(), mob.getY() + 0.5, mob.getZ(), stack));
        }
    }

    /** Was ein besiegter Champion zusätzlich fallen lässt (auch für den Test); {@code luck}: das Glück des Siegers. */
    public static java.util.List<ItemStack> bonusLoot(ServerLevel level, Mob mob, float luck) {
        java.util.List<ItemStack> out = new java.util.ArrayList<>();
        LootTable table = level.getServer().reloadableRegistries().getLootTable(lootTable(floor(mob)));
        LootParams params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, mob.position()).withLuck(luck)
                .create(LootContextParamSets.CHEST);
        for (ItemStack stack : table.getRandomItems(params)) {
            if (!stack.isEmpty()) {
                out.add(stack);
            }
        }
        out.add(new ItemStack(ModItems.GOLD_COIN.get(), 2 + level.getRandom().nextInt(4)));
        return out;
    }

    /** Dreimal so viel Erfahrung (vor dem Teilen der Erfahrung in der Gruppe). */
    @SubscribeEvent(priority = EventPriority.HIGH)
    static void onExperience(LivingExperienceDropEvent event) {
        if (is(event.getEntity()) && event.getDroppedExperience() > 0) {
            event.setDroppedExperience(event.getDroppedExperience() * 3);
        }
    }

    /** Fällt ein Champion, hört man es. */
    @SubscribeEvent
    static void onDeath(LivingDeathEvent event) {
        if (!is(event.getEntity()) || !(event.getEntity().level() instanceof ServerLevel level)) {
            return;
        }
        Entity dead = event.getEntity();
        level.playSound(null, dead.getX(), dead.getY(), dead.getZ(), SoundEvents.PLAYER_LEVELUP, SoundSource.HOSTILE, 1.0f, 0.6f);
        level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, dead.getX(), dead.getY() + dead.getBbHeight() * 0.5, dead.getZ(), 30, 0.4, 0.6, 0.4, 0.3);
        if (event.getSource().getEntity() instanceof ServerPlayer player) {
            player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.dungeon.champion_slain", dead.getDisplayName())
                    .withStyle(ChatFormatting.GOLD));
        }
    }
}
