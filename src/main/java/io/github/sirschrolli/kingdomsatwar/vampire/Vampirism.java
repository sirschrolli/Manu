package io.github.sirschrolli.kingdomsatwar.vampire;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.entity.monster.VampireEntity;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import io.github.sirschrolli.kingdomsatwar.registry.ModDamageTypes;
import io.github.sirschrolli.kingdomsatwar.rules.Hardness;
import io.github.sirschrolli.kingdomsatwar.rules.WorldModes;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.minecraft.world.clock.ClockTimeMarkers;
import net.neoforged.neoforge.common.util.ClockAdjustment;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.level.SleepFinishedTimeEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.jspecify.annotations.Nullable;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;

/**
 * Der Vampir in einem Spieler (seit 2.0, nur im Vampir-Modus, siehe {@link WorldModes}). Wen ein Vampir tötet – ein
 * {@link VampireEntity} oder ein Spieler, der selbst einer ist –, der kehrt als Vampir zurück, für immer:
 * <ul>
 *     <li><b>Kein Aufstieg mehr</b> – er bekommt keine Heldenerfahrung (Stufe und Talente bleiben, wie sie sind, und mit ihnen
 *     die ganze Heldenkraft: Tag und Nacht wirken seit 2.2.4 nur auf Faust und Waffe, nicht auf Heldenkraft und Stärke).</li>
 *     <li><b>Am Tag</b> ist er geschwächt (Faust und Waffe 25 % schwächer, 10 % langsamer); unter offenem Himmel brennt ihn die
 *     Sonne (jede Sekunde ein halbes Herz, durch jede Rüstung – nur Schatten, Regen und Wasser schützen).</li>
 *     <li><b>In der Nacht</b> ist er gestärkt (Faust und Waffe 25 % stärker, 12 % schneller) und sieht im Dunkeln.</li>
 *     <li><b>Blutpunkte</b> – jedes getötete Wesen gibt einen (ein Spieler, Dorfbewohner oder Soldat zwei, ein Boss fünf) und
 *     stillt ein Herz; jeder Punkt hält {@value #BLOOD_TICKS} Ticks (zwei Minuten), höchstens {@value #MAX_BLOOD}. Jeder Punkt
 *     stärkt mehr als der vorige: zusätzlicher Schaden {@code 0,15·p + 0,012·p²}, Tempo {@code 0,4 %·p + 0,03 %·p²}, und
 *     jeder Treffer stillt {@code 2 %·p} des Schadens als Leben.</li>
 * </ul>
 * In Welten ohne Tag und Nacht (Nether, End, die meisten Dimensionen der Mod) gibt es weder Schwäche noch Stärke der
 * Tageszeit – das Blut wirkt überall.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class Vampirism {
    /** So viele Blutpunkte kann ein Vampir höchstens tragen. */
    public static final int MAX_BLOOD = 20;
    /** So lange (Ticks) hält ein Blutpunkt. */
    public static final int BLOOD_TICKS = 2400;
    /** So viel Schaden macht die Sonne je Sekunde. */
    public static final float SUN_DAMAGE = 1.0f;
    public static final double DAY_DAMAGE = -0.25;
    public static final double DAY_SPEED = -0.10;
    public static final double NIGHT_DAMAGE = 0.25;
    public static final double NIGHT_SPEED = 0.12;
    /** So viel Leben stillt ein getötetes Wesen. */
    public static final float FEED_HEAL = 2.0f;

    static final Identifier PHASE_DAMAGE = KingdomsAtWar.id("vampire_time_damage");
    static final Identifier PHASE_SPEED = KingdomsAtWar.id("vampire_time_speed");
    static final Identifier BLOOD_DAMAGE = KingdomsAtWar.id("vampire_blood_damage");
    static final Identifier BLOOD_SPEED = KingdomsAtWar.id("vampire_blood_speed");

    /** Die Tageszeit, wie sie ein Vampir spürt. */
    public enum Phase {
        DAY, NIGHT, NONE
    }

    /**
     * Der Zustand: ist er ein Vampir, wann verfallen seine Blutpunkte (Spielzeit, aufsteigend), ist er eben erst
     * verwandelt (dann sieht er beim Wiedererscheinen den Titel).
     */
    public record State(boolean vampire, List<Long> blood, boolean fresh) {
        public static final State NONE = new State(false, List.of(), false);
        public static final Codec<State> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.BOOL.fieldOf("vampire").forGetter(State::vampire),
                Codec.LONG.listOf().optionalFieldOf("blood", List.of()).forGetter(State::blood),
                Codec.BOOL.optionalFieldOf("fresh", false).forGetter(State::fresh)).apply(i, State::new));
        public static final StreamCodec<RegistryFriendlyByteBuf, State> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.BOOL, State::vampire,
                ByteBufCodecs.VAR_LONG.apply(ByteBufCodecs.list()), State::blood,
                ByteBufCodecs.BOOL, State::fresh,
                State::new);

        public State {
            blood = List.copyOf(blood);
        }

        /** Wie viele Blutpunkte zu dieser Spielzeit noch halten. */
        public int points(long now) {
            int n = 0;
            for (long until : this.blood) {
                if (until > now) {
                    n++;
                }
            }
            return n;
        }

        /** Wie lange (Ticks) der nächste Blutpunkt noch hält (0: keiner). */
        public long nextExpiry(long now) {
            long best = Long.MAX_VALUE;
            for (long until : this.blood) {
                if (until > now) {
                    best = Math.min(best, until);
                }
            }
            return best == Long.MAX_VALUE ? 0 : best - now;
        }
    }

    private Vampirism() {}

    // =====================================================================================
    // Abfragen
    // =====================================================================================

    public static boolean isVampire(@Nullable Entity entity) {
        return entity instanceof Player player && player.getData(ModAttachments.VAMPIRE).vampire();
    }

    /**
     * Jagen die Dörfer der Menschen diesen Spieler davon (seit 2.1)? Einen Vampir – Wachen und Eisenwächter greifen ihn an,
     * die Bewohner fliehen und handeln nicht mit ihm (außer im Kreativ- und im Zuschauermodus).
     */
    public static boolean shunned(@Nullable Entity entity) {
        return entity instanceof Player player && !player.isCreative() && !player.isSpectator() && isVampire(player);
    }

    /** Die Blutpunkte eines Spielers jetzt. */
    public static int blood(Player player) {
        return player.getData(ModAttachments.VAMPIRE).points(player.level().getGameTime());
    }

    /** Die Tageszeit am Ort des Spielers (ohne Tag und Nacht: {@link Phase#NONE}). */
    public static Phase phase(Level level) {
        if (level.dimensionType().hasFixedTime()) {
            return Phase.NONE;
        }
        return level.isBrightOutside() ? Phase.DAY : Phase.NIGHT;
    }

    /** Steht er gerade in der Sonne? (Tag, freier Himmel über den Augen, kein Regen, kein Wasser.) */
    public static boolean inSun(Player player) {
        Level level = player.level();
        if (player.isInWaterOrRain() || !level.environmentAttributes().getValue(EnvironmentAttributes.MONSTERS_BURN, player.position())) {
            return false;
        }
        return level.canSeeSky(BlockPos.containing(player.getX(), player.getEyeY(), player.getZ()));
    }

    /** Zusätzlicher Schaden durch Blut: jeder Punkt mehr als der vorige ({@code 0,15·p + 0,012·p²}). */
    public static double bloodDamage(int points) {
        return 0.15 * points + 0.012 * points * points;
    }

    /** Mehr Tempo durch Blut (Anteil): {@code 0,004·p + 0,0003·p²}. */
    public static double bloodSpeed(int points) {
        return 0.004 * points + 0.0003 * points * points;
    }

    /** So viel des Schadens stillt ein Treffer als Leben (Anteil): 2 % je Punkt. */
    public static float bloodSteal(int points) {
        return 0.02f * points;
    }

    /** So viele Blutpunkte bringt dieses Opfer. */
    public static int bloodFor(LivingEntity victim) {
        if (Hardness.isBoss(victim)) {
            return 5;
        }
        if (victim instanceof Player || victim instanceof net.minecraft.world.entity.npc.villager.AbstractVillager
                || victim instanceof io.github.sirschrolli.kingdomsatwar.entity.villager.VillagerEntity
                || victim instanceof io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierEntity) {
            return 2;
        }
        return 1;
    }

    // =====================================================================================
    // Verwandlung und Blut
    // =====================================================================================

    /** Macht ihn zum Vampir (für immer); {@code fresh}: beim Wiedererscheinen sieht er den Titel. */
    public static void turn(ServerPlayer player, boolean fresh) {
        player.setData(ModAttachments.VAMPIRE, new State(true, List.of(), fresh));
        if (!fresh) {
            announce(player);
        }
        update(player);
        io.github.sirschrolli.kingdomsatwar.advancement.Achievements.grant(player, "hero/vampire");
    }

    /** Gibt ihm Blutpunkte (jeder hält {@link #BLOOD_TICKS} Ticks; die ältesten fallen weg, wenn es zu viele sind). */
    public static void feed(ServerPlayer player, int points) {
        State state = player.getData(ModAttachments.VAMPIRE);
        if (!state.vampire() || points <= 0) {
            return;
        }
        long now = player.level().getGameTime();
        List<Long> blood = new ArrayList<>();
        for (long until : state.blood()) {
            if (until > now) {
                blood.add(until);
            }
        }
        int ticks = BloodPath.bloodTicks(player);   // mit Blutdurst hält es länger (seit 2.3.1)
        for (int i = 0; i < points; i++) {
            blood.add(now + ticks);
        }
        blood.sort(Long::compare);
        while (blood.size() > MAX_BLOOD) {
            blood.removeFirst();
        }
        player.setData(ModAttachments.VAMPIRE, new State(true, blood, state.fresh()));
        // jeder aufgenommene Tropfen bringt ihn auf dem Blutpfad weiter (seit 2.3.1)
        BloodPath.gain(player, points);
        update(player);
        if (blood.size() >= MAX_BLOOD) {
            io.github.sirschrolli.kingdomsatwar.advancement.Achievements.grant(player, "hero/bloodlust");
        }
    }

    /**
     * Zieht ihm {@code points} Blutpunkte ab (seit 2.1.1, für die Fledermausgestalt) – die frischesten zuerst, damit es
     * wirklich etwas kostet; false (und nichts abgezogen), wenn er so viele nicht hat.
     */
    public static boolean spend(ServerPlayer player, int points) {
        State state = player.getData(ModAttachments.VAMPIRE);
        long now = player.level().getGameTime();
        List<Long> blood = new ArrayList<>();
        for (long until : state.blood()) {
            if (until > now) {
                blood.add(until);
            }
        }
        if (!state.vampire() || blood.size() < points) {
            return false;
        }
        blood.sort(Long::compare);
        for (int i = 0; i < points; i++) {
            blood.removeLast();
        }
        player.setData(ModAttachments.VAMPIRE, new State(true, blood, state.fresh()));
        update(player);
        return true;
    }

    /** Der Titel der Verwandlung, mit Klang und dunklem Nebel. */
    static void announce(ServerPlayer player) {
        player.connection.send(new ClientboundSetTitlesAnimationPacket(10, 70, 30));
        player.connection.send(new ClientboundSetTitleTextPacket(Component.translatable("vampire.kingdomsatwar.turned").withStyle(ChatFormatting.DARK_RED)));
        player.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("vampire.kingdomsatwar.turned.sub").withStyle(ChatFormatting.GRAY)));
        ServerLevel level = player.level();
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.WITHER_SPAWN, SoundSource.PLAYERS, 0.5f, 1.6f);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BAT_TAKEOFF, SoundSource.PLAYERS, 1.2f, 0.7f);
        level.sendParticles(new DustParticleOptions(0x7A0C1C, 1.4f), player.getX(), player.getY(1.0), player.getZ(), 60, 0.6, 0.9, 0.6, 0.0);
        level.sendParticles(ParticleTypes.SQUID_INK, player.getX(), player.getY(0.6), player.getZ(), 30, 0.5, 0.6, 0.5, 0.02);
        BatForm.hint(player);
    }

    // =====================================================================================
    // Jede Sekunde: Tag und Nacht, Sonne, Blut
    // =====================================================================================

    /** Setzt die Wirkungen von Tageszeit und Blut neu (auch gleich nach Verwandlung und Blut). */
    public static void update(ServerPlayer player) {
        State state = player.getData(ModAttachments.VAMPIRE);
        AttributeInstance damage = player.getAttribute(Attributes.ATTACK_DAMAGE);
        AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        if (damage == null || speed == null) {
            return;
        }
        if (!state.vampire()) {
            damage.removeModifier(PHASE_DAMAGE);
            damage.removeModifier(BLOOD_DAMAGE);
            speed.removeModifier(PHASE_SPEED);
            speed.removeModifier(BLOOD_SPEED);
            return;
        }
        Phase phase = phase(player.level());
        double phaseSpeed = phase == Phase.DAY ? DAY_SPEED : phase == Phase.NIGHT ? NIGHT_SPEED : 0.0;
        // Tag und Nacht wirken auf Faust und Waffe, nicht auf die Heldenkraft und die Stärke des Helden (seit 2.2.4)
        // dazu der Nachtjäger des Blutpfads (seit 2.3.1): nachts stärker, am Tag weniger geschwächt
        modifier(damage, PHASE_DAMAGE, (phaseDamage(phase) + BloodPath.hunter(player, phase)) * naturalDamage(damage),
                AttributeModifier.Operation.ADD_VALUE);
        modifier(speed, PHASE_SPEED, phaseSpeed, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        int points = state.points(player.level().getGameTime());
        modifier(damage, BLOOD_DAMAGE, bloodDamage(points), AttributeModifier.Operation.ADD_VALUE);
        modifier(speed, BLOOD_SPEED, bloodSpeed(points), AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
    }

    /** Um welchen Anteil die Tageszeit Faust und Waffe schwächt oder stärkt (am Tag −25 %, in der Nacht +25 %). */
    public static double phaseDamage(Phase phase) {
        return phase == Phase.DAY ? DAY_DAMAGE : phase == Phase.NIGHT ? NIGHT_DAMAGE : 0.0;
    }

    /**
     * Der Schaden aus Faust, Waffe und allem Übrigen – ohne die Heldenkraft, die Stärke des Helden und das Blut: Nur darauf
     * wirken Tag und Nacht. Was der Held erkämpft hat, bleibt dem Vampir ganz.
     */
    static double naturalDamage(AttributeInstance damage) {
        double natural = damage.getBaseValue();
        for (AttributeModifier modifier : damage.getModifiers()) {
            if (modifier.operation() == AttributeModifier.Operation.ADD_VALUE && !modifier.id().equals(PHASE_DAMAGE)
                    && !modifier.id().equals(BLOOD_DAMAGE) && !io.github.sirschrolli.kingdomsatwar.hero.HeroLevel.heroDamage(modifier.id())) {
                natural += modifier.amount();
            }
        }
        return Math.max(0.0, natural);
    }

    /** Spieler, deren Waffe eben gewechselt hat: im nächsten Tick neu rechnen (die neue Waffe wirkt erst nach dem Ereignis). */
    private static final java.util.Set<java.util.UUID> REWEIGH = java.util.concurrent.ConcurrentHashMap.newKeySet();

    /** Wechselt ein Vampir die Waffe, gilt die Tageszeit gleich für die neue (nicht erst in der nächsten Sekunde). */
    @SubscribeEvent
    static void onEquipment(net.neoforged.neoforge.event.entity.living.LivingEquipmentChangeEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getSlot() == net.minecraft.world.entity.EquipmentSlot.MAINHAND
                && isVampire(player)) {
            REWEIGH.add(player.getUUID());
        }
    }

    private static void modifier(AttributeInstance attribute, Identifier id, double amount, AttributeModifier.Operation operation) {
        AttributeModifier current = attribute.getModifier(id);
        if (Math.abs(amount) < 1.0e-6) {
            if (current != null) {
                attribute.removeModifier(id);
            }
            return;
        }
        if (current == null || current.amount() != amount || current.operation() != operation) {
            attribute.addOrUpdateTransientModifier(new AttributeModifier(id, amount, operation));
        }
    }

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            if (player.tickCount % 20 == 0) {
                REWEIGH.remove(player.getUUID());
                second(player);
            } else if (!REWEIGH.isEmpty() && REWEIGH.remove(player.getUUID())) {
                update(player);
            }
        }
    }

    /** Was jede Sekunde geschieht: Blut verfällt, Tag und Nacht wirken, die Sonne brennt (auch für Tests). */
    public static void second(ServerPlayer player) {
        State state = player.getData(ModAttachments.VAMPIRE);
        if (!state.vampire()) {
            return;
        }
        ServerLevel level = player.level();
        long now = level.getGameTime();
        // verfallene Blutpunkte fort
        if (!state.blood().isEmpty() && state.blood().getFirst() <= now) {
            player.setData(ModAttachments.VAMPIRE, new State(true, state.blood().stream().filter(until -> until > now).toList(), state.fresh()));
        }
        update(player);
        Phase phase = phase(level);
        // die Nacht gehört ihm: er sieht im Dunkeln
        if (phase == Phase.NIGHT) {
            MobEffectInstance sight = player.getEffect(MobEffects.NIGHT_VISION);
            if (sight == null || sight.getDuration() < 220) {
                player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 260, 0, true, false, false));
            }
        }
        // die Sonne brennt
        if (phase == Phase.DAY && !player.isCreative() && !player.isSpectator() && !player.isSleeping() && inSun(player)) {
            DamageSource sun = new DamageSource(level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.DAMAGE_TYPE)
                    .getOrThrow(ModDamageTypes.SUNLIGHT));
            player.hurtServer(level, sun, SUN_DAMAGE * BloodPath.sunFactor(player));
            level.sendParticles(ParticleTypes.SMOKE, player.getX(), player.getY(0.8), player.getZ(), 6, 0.3, 0.4, 0.3, 0.01);
            if (player.getRandom().nextInt(3) == 0) {
                level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.35f, 1.6f);
            }
        }
    }

    // =====================================================================================
    // Tod: Verwandlung und Blut
    // =====================================================================================

    @SubscribeEvent(priority = EventPriority.LOW)
    static void onDeath(LivingDeathEvent event) {
        if (event.isCanceled() || !(event.getEntity().level() instanceof ServerLevel level)) {
            return;
        }
        LivingEntity victim = event.getEntity();
        Entity killer = event.getSource().getEntity();
        // ein Vampir hat getötet: Blut für ihn
        if (killer instanceof ServerPlayer hunter && isVampire(hunter) && victim != hunter && !(victim instanceof ArmorStand)) {
            feed(hunter, bloodFor(victim));
            hunter.heal(FEED_HEAL);
            level.sendParticles(new DustParticleOptions(0x8A0A1A, 1.0f), victim.getX(), victim.getY(0.6), victim.getZ(), 14, 0.3, 0.4, 0.3, 0.0);
        }
        // wen ein Vampir tötet, der wird selbst einer (nur im Vampir-Modus)
        if (victim instanceof ServerPlayer player && !isVampire(player) && WorldModes.vampire(level)
                && (killer instanceof VampireEntity || isVampire(killer))) {
            player.setData(ModAttachments.VAMPIRE, new State(true, List.of(), true));
            KingdomsAtWar.LOGGER.info("[Vampir] {} wurde zum Vampir", player.getName().getString());
        }
    }

    /** Beim Wiedererscheinen: wer eben verwandelt wurde, sieht den Titel. */
    @SubscribeEvent
    static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            State state = player.getData(ModAttachments.VAMPIRE);
            if (state.vampire() && state.fresh()) {
                player.setData(ModAttachments.VAMPIRE, new State(true, state.blood(), false));
                announce(player);
            }
            update(player);
        }
    }

    @SubscribeEvent
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            if (isVampire(player)) {
                BloodPath.check(player);   // seit 2.3.1 braucht der Blutpfad mehr Blut: zu viele Ränge? Dann Punkte zurück
            }
            update(player);
        }
    }

    @SubscribeEvent
    static void onDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            update(player);
        }
    }

    // =====================================================================================
    // Knoblauch (seit 2.2)
    // =====================================================================================

    /** Riecht er nach Knoblauch (eingelegter Knoblauch)? Dann meiden ihn die Vampire, solange er sie nicht angreift. */
    public static boolean garlic(@Nullable Entity entity) {
        return entity instanceof LivingEntity living && living.hasEffect(io.github.sirschrolli.kingdomsatwar.registry.ModEffects.GARLIC_BREATH);
    }

    /** Knoblauch, Knoblauchbrot oder eingelegter Knoblauch? */
    public static boolean isGarlic(ItemStack stack) {
        return stack.is(io.github.sirschrolli.kingdomsatwar.registry.ModItems.GARLIC.get())
                || stack.is(io.github.sirschrolli.kingdomsatwar.registry.ModItems.GARLIC_BREAD.get())
                || stack.is(io.github.sirschrolli.kingdomsatwar.registry.Pantry.PICKLED_GARLIC.get());
    }

    /** Ein Vampir, der Knoblauch isst, dem wird speiübel: Übelkeit, Schwäche und Hunger; Knoblauchatem hilft ihm nicht. */
    @SubscribeEvent
    static void onEat(LivingEntityUseItemEvent.Finish event) {
        if (event.getEntity() instanceof ServerPlayer player && isVampire(player) && isGarlic(event.getItem())) {
            garlicSick(player);
        }
    }

    public static void garlicSick(ServerPlayer player) {
        player.removeEffect(io.github.sirschrolli.kingdomsatwar.registry.ModEffects.GARLIC_BREATH);
        player.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 240, 0));
        player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 600, 0));
        player.addEffect(new MobEffectInstance(MobEffects.HUNGER, 400, 1));
        player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.vampire.garlic").withStyle(ChatFormatting.DARK_GREEN));
    }

    /** Liegt er im Sarg (seit 2.0)? */
    public static boolean inCoffin(Player player) {
        return player.isSleeping() && player.getSleepingPos()
                .map(pos -> player.level().getBlockState(pos).getBlock() instanceof CoffinBlock).orElse(false);
    }

    /** Schläft ein Vampir im Sarg, bricht nach dem Schlaf die Nacht herein (statt des Morgens). */
    @SubscribeEvent
    static void onSleepFinished(SleepFinishedTimeEvent event) {
        if (event.getLevel() instanceof ServerLevel level && level.players().stream().anyMatch(Vampirism::inCoffin)) {
            event.setAdjustment(new ClockAdjustment.Marker(ClockTimeMarkers.NIGHT));
            for (ServerPlayer player : level.players()) {
                if (inCoffin(player)) {
                    io.github.sirschrolli.kingdomsatwar.advancement.Achievements.grant(player, "hero/coffin");
                }
            }
        }
    }

    /** Ein Treffer eines Vampirs stillt einen Teil des Schadens als Leben (je mehr Blut, desto mehr). */
    @SubscribeEvent
    static void onDamage(LivingDamageEvent.Post event) {
        if (event.getSource().getEntity() instanceof ServerPlayer hunter && isVampire(hunter) && event.getInflictedDamage() > 0.0f
                && event.getEntity() != hunter) {
            // Lebensraub aus dem Blut, dazu die Fähigkeit des Blutpfads (seit 2.3.1, auch ohne Blut)
            float steal = bloodSteal(blood(hunter)) + BloodPath.drain(hunter);
            if (steal > 0.0f) {
                hunter.heal(event.getInflictedDamage() * steal);
            }
        }
    }
}
