package io.github.sirschrolli.kingdomsatwar.hero;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.magic.Mana;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.DustColorTransitionOptions;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.player.ArrowLooseEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Die Kronen des Talentbaums (seit 3.9.0): Ganz außen trägt jeder der zwanzig Äste einen Knoten mit einer besonderen Kraft – ein Punkt,
 * erst auf hoher Heldenstufe offen. Wer eine Krone erringt, dem gehört eine kleine Feier, und alle hören davon; wer einen Ast ganz füllt,
 * dessen Ast leuchtet golden. Und wer Kronen trägt, trägt eine <b>Aura</b> in den Farben seiner Äste (ein voller Ast golden) – abschaltbar.
 *
 * <ul>
 *   <li><b>Pfeilhagel</b> (Waldläufer): Ein voll gespannter Bogen schießt zwei Pfeile mehr im Fächer.</li>
 *   <li><b>Flammenklinge</b> (Krieger): Hiebe setzen in Brand; Brennende trifft man härter.</li>
 *   <li><b>Dornenpanzer</b> (Wächter): Wer den Helden im Nahkampf trifft, nimmt einen Teil selbst.</li>
 *   <li><b>Arkane Klinge</b> (Runenritter): Hiebe treffen mit einem Hundertstel des höchsten Manas mehr.</li>
 *   <li><b>Kettenblitz</b> (Sturmrufer): Hiebe und Zauber rufen mitunter einen Blitz, der von Feind zu Feind springt.</li>
 *   <li><b>Seelenquell</b> (Mystiker): Fällt der Held unter ein Viertel seiner Lebenspunkte, wird Mana zu Leben (einmal je Minute).</li>
 *   <li><b>Sternschnuppe</b> (Sterndeuter): Nachts fällt mitunter ein Stern auf den Feind.</li>
 *   <li><b>Goldregen</b> (Glücksritter): Erschlagene Monster lassen mitunter alles doppelt fallen, und Münzen regnen.</li>
 *   <li><b>Ewiger Trank</b> (Alchemist): Tränke wirken doppelt so lange, und mitunter bleibt die Flasche voll.</li>
 *   <li><b>Weisheit der Alten</b> (Verzauberer): Erfahrungskugeln bringen doppelt so viel (in {@link HeroSkills}).</li>
 *   <li><b>Meisterstück</b> (Schmied): Jedes gelungene Stück gerät eine Güte besser (in {@link HeroSkills#masterSmith}).</li>
 *   <li><b>Erzader</b> (Bergmann) und <b>Baumfäller</b> (Holzfäller): ganze Adern und ganze Bäume auf einmal (nicht geduckt).</li>
 *   <li><b>Festmahl</b> (Koch): Jede Mahlzeit stärkt eine Minute lang.</li>
 *   <li><b>Fruchtbare Herde</b> (Hirte): immer Zwillinge, die Jungen wachsen doppelt so schnell (in {@link HeroSkills#onBaby}).</li>
 *   <li><b>Große Ernte</b> (Bauer): Wer Reifes mit der Hacke erntet, erntet ringsum mit und sät immer neu.</li>
 *   <li><b>Wurzelkraft</b> (Druide): Auf natürlichem Boden heilt der Held, und Pflanzen ringsum wachsen.</li>
 *   <li><b>Kind des Meeres</b> (Angler): Unter Wasser atmet der Held ewig, sieht klar und schwimmt wie ein Delfin.</li>
 *   <li><b>Rudelführer</b> (Tierbändiger): Die Eigenen treffen härter, nehmen weniger und heilen sich.</li>
 *   <li><b>Blutspur</b> (Jäger): Treffer lassen bluten; Blutende trifft man härter.</li>
 * </ul>
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class HeroCrowns {
    // ---------------------------------------------------------------- was die Kronen bringen
    public static final float FLAME_BONUS = 0.15f;
    public static final int FLAME_SECONDS = 4;
    public static final float THORNS_SHARE = 0.3f;
    public static final float ARCANE_SHARE = 0.01f;
    public static final float CHAIN_CHANCE = 0.2f;
    public static final int CHAIN_TARGETS = 3;
    public static final float CHAIN_DAMAGE = 6.0f;
    public static final double CHAIN_RANGE = 8.0;
    /** Kettenblitz: so lange (Ticks) ruht er nach einem Sprung. */
    public static final int CHAIN_REST = 30;
    public static final float SOUL_THRESHOLD = 0.25f;
    public static final float SOUL_MANA = 5.0f;
    public static final int SOUL_REST = 1200;
    public static final float STAR_CHANCE = 0.12f;
    public static final float STAR_DAMAGE = 10.0f;
    public static final double STAR_RADIUS = 3.0;
    public static final int STAR_REST = 160;
    /** Sternschnuppe: so viele Ticks fällt der Stern (länger als die Schonzeit nach einem Treffer). */
    public static final int STAR_FALL = 12;
    public static final float GOLDEN_CHANCE = 0.2f;
    public static final float ETERNAL_KEEP = 0.25f;
    public static final int VEIN_MAX = 24;
    public static final int TIMBER_MAX = 96;
    public static final int HARVEST_RADIUS = 2;
    public static final int FEAST_TICKS = 1200;
    /** Fruchtbare Herde: so jung sind die Jungen (halb so lange wie sonst bis zum Erwachsensein). */
    public static final int HERD_AGE = -12000;
    public static final float PACK_DAMAGE = 0.25f;
    public static final float PACK_ARMOR = 0.2f;
    public static final float BLOOD_BONUS = 0.15f;
    public static final int BLOOD_TICKS = 80;
    /** Pfeilhagel: so weit (Grad) fächern die beiden Pfeile mehr auf. */
    public static final float HAIL_SPREAD = 8.0f;
    public static final float ROOT_HEAL = 2.0f;
    public static final float PACK_HEAL = 1.0f;

    private static final List<Holder<MobEffect>> FEAST = List.of(MobEffects.STRENGTH, MobEffects.SPEED, MobEffects.REGENERATION,
            MobEffects.RESISTANCE, MobEffects.HASTE, MobEffects.JUMP_BOOST, MobEffects.FIRE_RESISTANCE);
    /** Wann Kettenblitz, Seelenquell und Sternschnuppe wieder bereit sind (Spielzeit) – je Held, nur auf dem Server. */
    private static final Map<UUID, Long> CHAIN_READY = new HashMap<>();
    private static final Map<UUID, Long> SOUL_READY = new HashMap<>();
    private static final Map<UUID, Long> STAR_READY = new HashMap<>();
    /** Sterne im Fall. */
    private static final List<Star> STARS = new ArrayList<>();
    /**
     * Solange eine Krone selbst Schaden tut oder Blöcke abbaut, wirkt sie nicht noch einmal (seit 1.0 Beta 4 auch für die Kleinode: was
     * eine Krone abbaut oder trifft, löst kein Kleinod aus, und umgekehrt).
     */
    static boolean busy;
    /** Nur für Vorführungen: Der Held sieht seine Aura und seine Feier so, wie die anderen sie sehen. */
    public static volatile boolean devSelf;

    private record Star(ServerLevel level, Vec3 from, Vec3 to, UUID owner, int[] left) {}

    private HeroCrowns() {}

    private static boolean has(ServerPlayer player, HeroSkill crown) {
        return HeroLevel.of(player).rank(crown) > 0;
    }

    /** Die Kronen, die der Held trägt. */
    public static List<HeroSkill> worn(HeroLevel.Hero hero) {
        List<HeroSkill> out = new ArrayList<>();
        for (HeroSkill crown : HeroSkill.crowns()) {
            if (hero.rank(crown) > 0) {
                out.add(crown);
            }
        }
        return out;
    }

    // ------------------------------------------------------------------------------------------------ Feiern

    /** Eine Krone ist errungen: Klang, Licht, eine Nachricht – und alle anderen hören davon. */
    static void crowned(ServerPlayer player, HeroSkill crown) {
        ServerLevel level = player.level();
        int color = crown.color() & 0xFFFFFF;
        Component branch = Component.translatable(crown.branch().translationKey()).withColor(color);
        Component name = Component.translatable(crown.translationKey()).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);
        player.sendSystemMessage(Component.translatable("hero.kingdomsatwar.crown.won", branch, name).withStyle(ChatFormatting.YELLOW));
        player.sendSystemMessage(Component.translatable(crown.translationKey() + ".desc").withStyle(ChatFormatting.GRAY));
        Component announce = Component.translatable("hero.kingdomsatwar.crown.announce", player.getDisplayName(), branch, name)
                .withStyle(ChatFormatting.YELLOW);
        for (ServerPlayer other : level.getServer().getPlayerList().getPlayers()) {
            if (other != player) {
                other.sendSystemMessage(announce);
            }
        }
        double x = player.getX();
        double y = player.getY();
        double z = player.getZ();
        level.playSound(null, x, y, z, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 0.9f, 1.0f);
        level.playSound(null, x, y, z, SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1.0f, 1.2f);
        level.playSound(null, x, y, z, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.0f, 0.7f);
        burst(player, color, true);
    }

    /** Ein Ast ist ganz voll: er leuchtet golden – eine Nachricht, ein Klang, goldenes Licht. */
    static void completed(ServerPlayer player, HeroSkill.Branch branch) {
        Component name = Component.translatable(branch.translationKey()).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);
        player.sendSystemMessage(Component.translatable("hero.kingdomsatwar.crown.full", name).withStyle(ChatFormatting.YELLOW));
        Component announce = Component.translatable("hero.kingdomsatwar.crown.full_announce", player.getDisplayName(), name)
                .withStyle(ChatFormatting.YELLOW);
        for (ServerPlayer other : player.level().getServer().getPlayerList().getPlayers()) {
            if (other != player) {
                other.sendSystemMessage(announce);
            }
        }
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 1.0f, 0.6f);
        burst(player, 0xF2C14E, false);
    }

    /**
     * Licht um den Helden: ein doppelter Ring zu seinen Füßen – in der Farbe und in Gold (für ihn selbst weiter draußen, vor den Augen
     * flöge sonst alles vorbei); für die anderen dazu eine dreifache Spirale, die von der Farbe in Gold übergeht, eine Säule aus Licht
     * und Totem-Funken und, für eine Krone, ein Feuerwerk über dem Kopf.
     */
    private static void burst(ServerPlayer player, int color, boolean fireworks) {
        ServerLevel level = player.level();
        double x = player.getX();
        double y = player.getY();
        double z = player.getZ();
        DustParticleOptions dust = new DustParticleOptions(color, 1.6f);
        DustParticleOptions gold = new DustParticleOptions(0xF2C14E, 1.3f);
        DustColorTransitionOptions spiral = new DustColorTransitionOptions(color, 0xFFE08A, 1.5f);
        for (ServerPlayer viewer : level.players()) {
            if (viewer.distanceToSqr(player) > 64.0 * 64.0) {
                continue;
            }
            boolean self = viewer == player && !devSelf;
            double r = self ? 2.0 : 1.3;
            for (int i = 0; i < 48; i++) {
                double a = i * Mth.TWO_PI / 48.0;
                level.sendParticles(viewer, dust, true, false, x + Math.cos(a) * r, y + 0.1, z + Math.sin(a) * r, 1, 0.0, 0.0, 0.0, 0.0);
                level.sendParticles(viewer, gold, true, false, x + Math.cos(a + 0.07) * (r + 0.35), y + 0.1, z + Math.sin(a + 0.07) * (r + 0.35), 1,
                        0.0, 0.0, 0.0, 0.0);
            }
            if (self) {
                continue;
            }
            for (int i = 0; i < 40; i++) {
                double t = i / 40.0;
                double a = t * Mth.TWO_PI * 2.5;
                double rr = 1.1 - t * 0.6;
                for (int k = 0; k < 3; k++) {
                    double b = a + k * Mth.TWO_PI / 3.0;
                    level.sendParticles(viewer, spiral, true, false, x + Math.cos(b) * rr, y + 0.1 + t * 3.0, z + Math.sin(b) * rr, 1, 0.0, 0.0, 0.0,
                            0.0);
                }
            }
            level.sendParticles(viewer, ParticleTypes.END_ROD, true, false, x, y + 1.2, z, 40, 0.15, 1.0, 0.15, 0.03);
            level.sendParticles(viewer, ParticleTypes.TOTEM_OF_UNDYING, true, false, x, y + 1.2, z, 30, 0.4, 0.6, 0.4, 0.3);
            if (fireworks) {
                level.sendParticles(viewer, ParticleTypes.FIREWORK, true, false, x, y + 3.2, z, 40, 0.1, 0.1, 0.1, 0.12);
            }
        }
    }

    /** Die Aura an- oder ausschalten (aus dem Charakterfenster). */
    public static void toggleAura(ServerPlayer player) {
        boolean on = !player.getData(ModAttachments.HERO_AURA);
        player.setData(ModAttachments.HERO_AURA, on);
        player.sendOverlayMessage(Component.translatable(on ? "hero.kingdomsatwar.aura.on" : "hero.kingdomsatwar.aura.off")
                .withStyle(on ? ChatFormatting.GOLD : ChatFormatting.GRAY));
    }

    // ------------------------------------------------------------------------------------------------ Treffer

    /** Ein Treffer des Helden hat Schaden getan: Flammenklinge, Blutspur, Kettenblitz, Sternschnuppe. */
    static void hit(ServerPlayer player, HeroLevel.Hero hero, LivingEntity target, DamageSource source, boolean melee, float damage) {
        if (busy) {
            return;
        }
        boolean projectile = source.getDirectEntity() instanceof Projectile;
        boolean spell = HeroSkills.spell(source);
        if (melee && hero.rank(HeroSkill.FLAME_BLADE) > 0 && target.isAlive() && !target.fireImmune()) {
            target.igniteForSeconds(FLAME_SECONDS);
        }
        if ((melee || projectile) && hero.rank(HeroSkill.BLOOD_TRAIL) > 0 && target.isAlive()) {
            io.github.sirschrolli.kingdomsatwar.fletching.Bleeding.inflict(target, BLOOD_TICKS, player);
        }
        long now = player.level().getGameTime();
        if ((melee || spell) && hero.rank(HeroSkill.CHAIN_LIGHTNING) > 0 && ready(CHAIN_READY, player, now)
                && player.getRandom().nextFloat() < CHAIN_CHANCE) {
            CHAIN_READY.put(player.getUUID(), now + CHAIN_REST);
            chain(player, target);
        }
        if ((melee || projectile) && hero.rank(HeroSkill.SHOOTING_STAR) > 0 && HeroSkills.night(player) && ready(STAR_READY, player, now)
                && player.getRandom().nextFloat() < STAR_CHANCE) {
            STAR_READY.put(player.getUUID(), now + STAR_REST);
            star(player, target);
        }
    }

    private static boolean ready(Map<UUID, Long> rest, ServerPlayer player, long now) {
        Long next = rest.get(player.getUUID());
        return next == null || now >= next || next - now > 100000L;
    }

    /** Ein Feind, den die Krone treffen darf: nicht der Held, nichts von ihm (Tiere, Drachen, Soldaten), kein anderer Spieler. */
    private static boolean foe(ServerPlayer player, LivingEntity entity) {
        return entity.isAlive() && entity != player && !(entity instanceof net.minecraft.world.entity.player.Player)
                && !(entity instanceof OwnableEntity pet && pet.getOwner() == player)
                && (entity instanceof Enemy || entity == player.getLastHurtMob() || entity.getLastHurtByMob() == player);
    }

    /** Kettenblitz: vom Ziel zu bis zu drei Feinden ringsum, Funken entlang des Sprungs. */
    private static void chain(ServerPlayer player, LivingEntity first) {
        ServerLevel level = player.level();
        List<LivingEntity> near = level.getEntitiesOfClass(LivingEntity.class, first.getBoundingBox().inflate(CHAIN_RANGE),
                e -> e != first && foe(player, e));
        near.sort(java.util.Comparator.comparingDouble(e -> e.distanceToSqr(first)));
        LivingEntity from = first;
        busy = true;
        try {
            for (int i = 0; i < Math.min(CHAIN_TARGETS, near.size()); i++) {
                LivingEntity to = near.get(i);
                arc(level, from.position().add(0.0, from.getBbHeight() * 0.6, 0.0), to.position().add(0.0, to.getBbHeight() * 0.6, 0.0));
                to.hurtServer(level, player.damageSources().indirectMagic(player, player), CHAIN_DAMAGE);
                from = to;
            }
        } finally {
            busy = false;
        }
        level.playSound(null, first.getX(), first.getY(), first.getZ(), SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, 0.6f, 1.7f);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, first.getX(), first.getY(0.6), first.getZ(), 12, 0.3, 0.4, 0.3, 0.3);
    }

    /** Ein Blitzbogen aus Funken von a nach b (leicht gezackt). */
    private static void arc(ServerLevel level, Vec3 a, Vec3 b) {
        RandomSource random = level.getRandom();
        int steps = Math.max(4, (int) (a.distanceTo(b) * 3.0));
        for (int i = 0; i <= steps; i++) {
            Vec3 p = a.lerp(b, i / (double) steps);
            double j = i == 0 || i == steps ? 0.0 : 0.25;
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, p.x + (random.nextDouble() - 0.5) * j, p.y + (random.nextDouble() - 0.5) * j,
                    p.z + (random.nextDouble() - 0.5) * j, 1, 0.0, 0.0, 0.0, 0.0);
        }
    }

    /** Sternschnuppe: Ein Stern fällt schräg vom Himmel auf das Ziel – er schlägt erst ein, wenn das Ziel wieder getroffen werden kann. */
    private static void star(ServerPlayer player, LivingEntity target) {
        Vec3 to = target.position().add(0.0, target.getBbHeight() * 0.5, 0.0);
        double side = player.getRandom().nextBoolean() ? 1.0 : -1.0;
        Vec3 from = to.add(side * 5.0, 16.0, player.getRandom().nextDouble() * 4.0 - 2.0);
        STARS.add(new Star(player.level(), from, to, player.getUUID(), new int[] {STAR_FALL}));
        player.level().playSound(null, to.x, to.y, to.z, SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.PLAYERS, 1.0f, 0.6f);
    }

    /** Jeden Tick: die fallenden Sterne – eine Spur aus Licht, dann der Einschlag. */
    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        if (STARS.isEmpty()) {
            return;
        }
        Iterator<Star> it = STARS.iterator();
        while (it.hasNext()) {
            Star star = it.next();
            int left = --star.left()[0];
            double k = 1.0 - left / (double) STAR_FALL;
            Vec3 at = star.from().lerp(star.to(), k);
            Vec3 back = star.from().lerp(star.to(), Math.max(0.0, k - 0.18));
            ServerLevel level = star.level();
            for (int i = 0; i < 6; i++) {
                Vec3 p = back.lerp(at, i / 5.0);
                level.sendParticles(i == 5 ? ParticleTypes.FIREWORK : ParticleTypes.END_ROD, p.x, p.y, p.z, 1, 0.02, 0.02, 0.02, 0.0);
            }
            if (left > 0) {
                continue;
            }
            it.remove();
            Vec3 to = star.to();
            level.sendParticles(ParticleTypes.EXPLOSION, to.x, to.y, to.z, 1, 0.0, 0.0, 0.0, 0.0);
            level.sendParticles(ParticleTypes.FIREWORK, to.x, to.y, to.z, 40, 0.3, 0.3, 0.3, 0.2);
            level.sendParticles(new DustParticleOptions(0xFFF0B0, 1.4f), to.x, to.y, to.z, 30, 0.8, 0.4, 0.8, 0.0);
            level.playSound(null, to.x, to.y, to.z, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, SoundSource.PLAYERS, 1.2f, 0.8f);
            if (!(level.getPlayerByUUID(star.owner()) instanceof ServerPlayer player) || player.level() != level) {
                continue;
            }
            busy = true;
            try {
                for (LivingEntity hit : level.getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(to, to).inflate(STAR_RADIUS),
                        e -> foe(player, e))) {
                    hit.hurtServer(level, player.damageSources().indirectMagic(player, player), STAR_DAMAGE);
                }
            } finally {
                busy = false;
            }
        }
    }

    /** Der Held wurde getroffen: Dornenpanzer und Seelenquell. */
    static void hurt(ServerPlayer player, DamageSource source, float damage) {
        HeroLevel.Hero hero = HeroLevel.of(player);
        if (hero.rank(HeroSkill.THORN_ARMOR) > 0 && !busy && source.getDirectEntity() instanceof LivingEntity attacker && attacker != player
                && attacker.isAlive() && !source.is(DamageTypes.THORNS)) {
            busy = true;
            try {
                attacker.hurtServer(player.level(), player.damageSources().thorns(player), damage * THORNS_SHARE);
            } finally {
                busy = false;
            }
            player.level().sendParticles(ParticleTypes.CRIT, attacker.getX(), attacker.getY(0.6), attacker.getZ(), 8, 0.3, 0.3, 0.3, 0.2);
        }
        if (hero.rank(HeroSkill.SOUL_WELL) > 0 && player.isAlive() && player.getHealth() < player.getMaxHealth() * SOUL_THRESHOLD) {
            long now = player.level().getGameTime();
            float mana = Mana.get(player);
            if (ready(SOUL_READY, player, now) && mana >= SOUL_MANA) {
                float heal = Math.min(player.getMaxHealth() * 0.5f - player.getHealth(), mana / SOUL_MANA);
                if (heal > 0.0f) {
                    Mana.set(player, mana - heal * SOUL_MANA);
                    player.heal(heal);
                    SOUL_READY.put(player.getUUID(), now + SOUL_REST);
                    player.level().sendParticles(ParticleTypes.SOUL, player.getX(), player.getY(0.5), player.getZ(), 24, 0.4, 0.6, 0.4, 0.05);
                    player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SOUL_ESCAPE, SoundSource.PLAYERS, 1.2f,
                            0.9f);
                    player.sendOverlayMessage(Component.translatable("hero.kingdomsatwar.crown.soul_well").withStyle(ChatFormatting.AQUA));
                }
            }
        }
    }

    /** Goldregen: Ein erschlagenes Monster (kein Boss, kein Drache) lässt mitunter alles noch einmal fallen, dazu regnen Münzen. */
    static void loot(ServerPlayer player, LivingEntity dead, Collection<ItemEntity> drops) {
        if (!(dead instanceof Enemy) || !has(player, HeroSkill.GOLDEN_RAIN) || HeroSkills.mighty(dead)
                || player.getRandom().nextFloat() >= GOLDEN_CHANCE) {
            return;
        }
        for (ItemEntity drop : List.copyOf(drops)) {
            ItemStack stack = drop.getItem();
            if (!stack.isEmpty() && stack.isStackable()) {
                ItemEntity more = new ItemEntity(dead.level(), drop.getX(), drop.getY(), drop.getZ(), stack.copy());
                more.setDefaultPickUpDelay();
                drops.add(more);
            }
        }
        RandomSource random = player.getRandom();
        int coins = 2 + random.nextInt(4);
        for (int i = 0; i < coins; i++) {
            io.github.sirschrolli.kingdomsatwar.economy.Coin coin = random.nextInt(5) == 0 ? io.github.sirschrolli.kingdomsatwar.economy.Coin.SILVER
                    : io.github.sirschrolli.kingdomsatwar.economy.Coin.BRONZE;
            ItemEntity drop = new ItemEntity(dead.level(), dead.getX(), dead.getY(0.8), dead.getZ(), new ItemStack(coin.item()));
            drop.setDeltaMovement((random.nextDouble() - 0.5) * 0.25, 0.3 + random.nextDouble() * 0.2, (random.nextDouble() - 0.5) * 0.25);
            drop.setDefaultPickUpDelay();
            drops.add(drop);
        }
        ((ServerLevel) dead.level()).sendParticles(new DustParticleOptions(0xFFD84A, 1.2f), dead.getX(), dead.getY(0.8), dead.getZ(), 20, 0.5,
                0.5, 0.5, 0.0);
        dead.level().playSound(null, dead.getX(), dead.getY(), dead.getZ(), SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 0.8f, 1.6f);
    }

    /** Festmahl: Jede Mahlzeit stärkt eine Minute lang mit einer guten Wirkung. */
    static void ate(ServerPlayer player) {
        if (!has(player, HeroSkill.FEAST)) {
            return;
        }
        Holder<MobEffect> effect = FEAST.get(player.getRandom().nextInt(FEAST.size()));
        player.addEffect(new MobEffectInstance(effect, FEAST_TICKS, 0));
        player.sendOverlayMessage(Component.translatable("hero.kingdomsatwar.crown.feast", Component.translatable(effect.value().getDescriptionId()))
                .withStyle(ChatFormatting.GOLD));
    }

    /** Trankkunde und Ewiger Trank: Was der Held trinkt, wirkt länger – und mitunter bleibt die Flasche voll. */
    static void drank(LivingEntityUseItemEvent.Finish event, ServerPlayer player, ItemStack used, PotionContents potion) {
        HeroLevel.Hero hero = HeroLevel.of(player);
        boolean eternal = hero.rank(HeroSkill.ETERNAL_DRAUGHT) > 0;
        float bonus = HeroSkill.POTION_TIME_BONUS * hero.rank(HeroSkill.POTION_TIME) + (eternal ? 1.0f : 0.0f);
        if (bonus > 0.0f) {
            for (MobEffectInstance effect : potion.getAllEffects()) {
                if (effect.getEffect().value().isInstantaneous() ||effect.getEffect().value().getCategory() == MobEffectCategory.HARMFUL) {
                    continue;
                }
                MobEffectInstance now = player.getEffect(effect.getEffect());
                if (now != null && now.getAmplifier() == effect.getAmplifier() && !now.isInfiniteDuration()) {
                    player.addEffect(new MobEffectInstance(effect.getEffect(), Math.round(effect.getDuration() * (1.0f + bonus)), effect.getAmplifier(),
                            effect.isAmbient(), effect.isVisible(), effect.showIcon()));
                }
            }
        }
        if (eternal && !player.hasInfiniteMaterials() && player.getRandom().nextFloat() < ETERNAL_KEEP) {
            event.setResultStack(used.copyWithCount(1));
            player.sendOverlayMessage(Component.translatable("hero.kingdomsatwar.crown.eternal").withStyle(ChatFormatting.LIGHT_PURPLE));
        }
    }

    // ------------------------------------------------------------------------------------------------ Pfeilhagel

    /** Pfeilhagel: Ein voll gespannter Bogen schießt zwei Pfeile mehr im Fächer (aufheben kann man sie nicht). */
    @SubscribeEvent
    static void onLoose(ArrowLooseEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !event.hasAmmo() || !has(player, HeroSkill.HAIL)) {
            return;
        }
        float power = BowItem.getPowerForTime(event.getCharge());
        if (power < 1.0f) {
            return;
        }
        ServerLevel level = player.level();
        for (int side = -1; side <= 1; side += 2) {
            Arrow arrow = new Arrow(level, player, new ItemStack(Items.ARROW), event.getBow().copy());
            arrow.shootFromRotation(player, player.getXRot(), player.getYRot() + side * HAIL_SPREAD, 0.0f, power * 3.0f, 1.0f);
            arrow.setCritArrow(true);
            arrow.pickup = AbstractArrow.Pickup.CREATIVE_ONLY;
            level.addFreshEntity(arrow);
        }
    }

    // ------------------------------------------------------------------------------------------------ Erzader, Baumfäller, Große Ernte

    /**
     * Erzader: Eine Spitzhacke baut die ganze Ader ab (bis {@value #VEIN_MAX} Erze derselben Art, die sich berühren). Baumfäller: Eine
     * Axt fällt den ganzen Baum (bis {@value #TIMBER_MAX} Stämme – nur, wenn natürliches Laub daran hängt, kein Haus). Große Ernte: Wer
     * Reifes mit der Hacke erntet, erntet alles Reife ringsum mit. Geduckt nur der eine Block; das Werkzeug nutzt sich für jeden ab.
     */
    @SubscribeEvent
    static void onBreak(BreakBlockEvent event) {
        if (busy || !(event.getPlayer() instanceof ServerPlayer player) || player.isCrouching() || player.isSpectator()
                || !(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        BlockState state = event.getState();
        ItemStack tool = player.getMainHandItem();
        BlockPos origin = event.getPos();
        List<BlockPos> more;
        if (state.is(Tags.Blocks.ORES) && tool.is(ItemTags.PICKAXES) && has(player, HeroSkill.ORE_VEIN) && player.hasCorrectToolForDrops(state)) {
            more = connected(level, origin, s -> s.is(state.getBlock()), VEIN_MAX, true);
        } else if (state.is(BlockTags.LOGS) && tool.is(ItemTags.AXES) && has(player, HeroSkill.TIMBER)) {
            more = connected(level, origin, s -> s.is(BlockTags.LOGS), TIMBER_MAX, true);
            if (!natural(level, origin, more)) {
                return;
            }
        } else if (HeroCraft.ripe(state) && tool.is(ItemTags.HOES) && has(player, HeroSkill.HARVEST)) {
            more = new ArrayList<>();
            for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-HARVEST_RADIUS, -1, -HARVEST_RADIUS), origin.offset(HARVEST_RADIUS, 1,
                    HARVEST_RADIUS))) {
                if (!pos.equals(origin) && HeroCraft.ripe(level.getBlockState(pos))) {
                    more.add(pos.immutable());
                }
            }
        } else {
            return;
        }
        if (more.isEmpty()) {
            return;
        }
        busy = true;
        try {
            for (BlockPos pos : more) {
                if (player.getMainHandItem().isEmpty() || player.getMainHandItem().getItem() != tool.getItem()) {
                    break;   // das Werkzeug ist zerbrochen
                }
                player.gameMode.destroyBlock(pos);
            }
        } finally {
            busy = false;
        }
    }

    /**
     * Die Blöcke, die mit {@code origin} zusammenhängen (auch über Ecken) und {@code match} erfüllen – ohne {@code origin}, nah zuerst
     * (auch für Neues Grün, {@link HeroJewels}).
     */
    static List<BlockPos> connected(ServerLevel level, BlockPos origin, java.util.function.Predicate<BlockState> match, int max,
            boolean diagonal) {
        List<BlockPos> out = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        queue.add(origin);
        seen.add(origin);
        while (!queue.isEmpty() && out.size() < max) {
            BlockPos at = queue.poll();
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        if (dx == 0 && dy == 0 && dz == 0 || !diagonal && Math.abs(dx) + Math.abs(dy) + Math.abs(dz) != 1) {
                            continue;
                        }
                        BlockPos next = at.offset(dx, dy, dz);
                        if (seen.add(next) && match.test(level.getBlockState(next))) {
                            queue.add(next);
                            out.add(next);
                            if (out.size() >= max) {
                                return out;
                            }
                        }
                    }
                }
            }
        }
        return out;
    }

    /** Ein gewachsener Baum (natürliches Laub hängt an den Stämmen) – kein Haus aus Stämmen? (auch für Neues Grün) */
    static boolean natural(ServerLevel level, BlockPos origin, List<BlockPos> logs) {
        List<BlockPos> all = new ArrayList<>(logs);
        all.add(origin);
        for (BlockPos log : all) {
            for (BlockPos near : BlockPos.betweenClosed(log.offset(-1, -1, -1), log.offset(1, 1, 1))) {
                BlockState state = level.getBlockState(near);
                if (state.is(BlockTags.LEAVES) && state.hasProperty(LeavesBlock.PERSISTENT) && !state.getValue(LeavesBlock.PERSISTENT)) {
                    return true;
                }
            }
        }
        return false;
    }

    // ------------------------------------------------------------------------------------------------ was jede Sekunde geschieht

    /**
     * Sternenglück, Nachtauge, Selbstheilung, Grüner Daumen, Wurzelkraft, Kind des Meeres, Rudelführer – und die Aura: alle zehn Ticks
     * ein Ring aus Staub zu den Füßen in den Farben der Kronen (ein voller Ast golden), für die anderen dazu ein leiser Schimmer.
     */
    @SubscribeEvent
    static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.isSpectator() || !player.isAlive()) {
            return;
        }
        int tick = player.tickCount;
        HeroLevel.Hero hero = HeroLevel.of(player);
        if (tick % 2 == 0) {
            aura(player, hero);
        }
        if (tick % 20 == 0) {
            HeroLevel.starLuck(player, hero.rank(HeroSkill.STAR_LUCK) > 0 && HeroSkills.night(player)
                    ? HeroSkill.STAR_LUCK_LUCK * hero.rank(HeroSkill.STAR_LUCK) : 0.0);
            boolean dark = HeroSkills.night(player) || !player.level().canSeeSky(player.blockPosition().above())
                    && player.getY() < player.level().getSeaLevel();
            boolean underwater = player.isEyeInFluid(FluidTags.WATER);
            boolean sea = hero.rank(HeroSkill.SEA_CHILD) > 0;
            sight(player, hero.rank(HeroSkill.STARSIGHT) > 0 && dark || sea && underwater);
            if (sea && player.isInWater()) {
                player.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 300, 0, true, false, false));
                player.addEffect(new MobEffectInstance(MobEffects.DOLPHINS_GRACE, 60, 0, true, false, false));
            }
        }
        if (tick % 100 == 0) {
            int mending = hero.rank(HeroSkill.MENDING_FLESH);
            if (mending > 0 && player.getHealth() < player.getMaxHealth()) {
                player.heal(HeroSkill.MENDING_HEAL * mending);
            }
        }
        if (tick % 40 == 0) {
            boolean roots = hero.rank(HeroSkill.ROOT_POWER) > 0;
            int growth = HeroSkill.GROWTH_TICKS * hero.rank(HeroSkill.GROWTH) + (roots ? 3 : 0);
            if (growth > 0) {
                grow(player, growth);
            }
            if (roots && tick % 80 == 0 && player.getHealth() < player.getMaxHealth() && natural(player.level().getBlockState(player.blockPosition()
                    .below()))) {
                player.heal(ROOT_HEAL);
                player.level().sendParticles(ParticleTypes.HAPPY_VILLAGER, player.getX(), player.getY() + 0.1, player.getZ(), 4, 0.4, 0.05, 0.4, 0.0);
            }
            if (hero.rank(HeroSkill.PACK_LEADER) > 0) {
                for (LivingEntity pet : player.level().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(24.0),
                        e -> e instanceof OwnableEntity own && own.getOwner() == player && e.isAlive() && e.getHealth() < e.getMaxHealth())) {
                    pet.heal(PACK_HEAL);
                }
            }
        }
    }

    /**
     * Natürlicher Boden (Gras, Erde, Moos, Myzel, Schlamm …)? Seit 1.0 Beta 4 über {@code #substrate_overworld}: In 26.3 gehört Gras
     * nicht mehr zu {@code #dirt} – auf Gras heilte die Wurzelkraft bis dahin nicht.
     */
    public static boolean natural(BlockState ground) {
        return ground.is(BlockTags.SUBSTRATE_OVERWORLD) || ground.is(BlockTags.DIRT);
    }

    /** Pflanzen ringsum (vier Blöcke) wachsen ein Stück – so oft, wie {@code times} sagt. */
    private static void grow(ServerPlayer player, int times) {
        ServerLevel level = player.level();
        RandomSource random = player.getRandom();
        BlockPos at = player.blockPosition();
        for (int i = 0; i < times * 4; i++) {
            BlockPos pos = at.offset(random.nextInt(9) - 4, random.nextInt(3) - 1, random.nextInt(9) - 4);
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof BonemealableBlock && state.isRandomlyTicking() && !state.is(BlockTags.LEAVES)) {
                state.randomTick(level, pos, random);
            }
        }
    }

    /**
     * Nachtauge und Kind des Meeres: Nachtsicht, solange es dunkel ist (oder unter Wasser) – leise, ohne Bild, immer nur ein Stück
     * weit; danach verklingt sie von selbst (genommen wird nichts – auch keine Nachtsicht, die von woanders kommt, wie die Katzenaugen
     * eines Dungeons).
     */
    private static void sight(ServerPlayer player, boolean on) {
        if (!on) {
            return;
        }
        MobEffectInstance night = player.getEffect(MobEffects.NIGHT_VISION);
        if (night == null || night.isAmbient() && !night.isVisible() && !night.isInfiniteDuration() && night.getDuration() < 240) {
            player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 320, 0, true, false, false));
        }
    }

    /**
     * Die Aura (alle zwei Ticks): ein kreisender Ring aus Licht zu den Füßen, je Krone in der Farbe ihres Asts (ein voller Ast golden) –
     * für alle, die nahe sind, auch für ihn selbst (er sieht ihn, wenn er nach unten schaut); für die anderen dazu Funken in denselben
     * Farben, die am Helden aufsteigen, und mit einem vollen Ast ab und zu ein goldener Lichtpunkt.
     */
    private static void aura(ServerPlayer player, HeroLevel.Hero hero) {
        if (!player.getData(ModAttachments.HERO_AURA) || player.isInvisible()) {
            return;
        }
        List<Integer> colors = new ArrayList<>();
        for (HeroSkill crown : worn(hero)) {
            colors.add(crown.color() & 0xFFFFFF);
        }
        if (colors.isEmpty()) {
            return;   // (ohne Krone auch kein voller Ast – die Krone gehört dazu)
        }
        boolean golden = false;
        for (HeroSkill.Branch branch : HeroSkill.Branch.values()) {
            if (!branch.trunk() && HeroLevel.full(hero, branch)) {
                golden = true;
                break;
            }
        }
        ServerLevel level = player.level();
        double x = player.getX();
        double y = player.getY();
        double z = player.getZ();
        long time = level.getGameTime();
        int count = Math.max(1, colors.size());
        RandomSource random = level.getRandom();
        for (ServerPlayer viewer : level.players()) {
            if (viewer.distanceToSqr(player) > 32.0 * 32.0) {
                continue;
            }
            for (int k = 0; k < 3; k++) {
                double a = time * 0.3 + k * Mth.TWO_PI / 3.0;
                int color = colors.isEmpty() ? 0xF2C14E : colors.get((int) ((time / 8 + k) % count));
                level.sendParticles(viewer, new DustParticleOptions(color, 1.0f), false, false, x + Math.cos(a) * 0.8, y + 0.06,
                        z + Math.sin(a) * 0.8, 1, 0.0, 0.0, 0.0, 0.0);
            }
            if (viewer == player && !devSelf) {
                continue;
            }
            int color = colors.isEmpty() ? 0xF2C14E : colors.get(random.nextInt(count));
            double a = random.nextDouble() * Mth.TWO_PI;
            double r = 0.35 + random.nextDouble() * 0.25;
            level.sendParticles(viewer, ColorParticleOption.create(ParticleTypes.ENTITY_EFFECT, ARGB.color(220, color)), false, false,
                    x + Math.cos(a) * r, y + 0.2 + random.nextDouble() * 1.4, z + Math.sin(a) * r, 1, 0.0, 0.0, 0.0, 0.0);
            if (golden && time % 6 == 0) {
                level.sendParticles(viewer, ParticleTypes.END_ROD, false, false, x + (random.nextDouble() - 0.5) * 0.9, y + 0.3 + random.nextDouble() * 1.4,
                        z + (random.nextDouble() - 0.5) * 0.9, 0, 0.0, 1.0, 0.0, 0.015);
            }
        }
    }
}
