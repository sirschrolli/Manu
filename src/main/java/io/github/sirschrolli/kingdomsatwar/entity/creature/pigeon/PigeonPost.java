package io.github.sirschrolli.kingdomsatwar.entity.creature.pigeon;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.network.ModNetwork;
import io.github.sirschrolli.kingdomsatwar.network.OpenPigeonPayload;
import io.github.sirschrolli.kingdomsatwar.registry.Legends;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
import io.github.sirschrolli.kingdomsatwar.registry.ModTags;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.jspecify.annotations.Nullable;

/**
 * Die Taubenpost (3.4.9; Anhang an der Oberwelt, wird mit dem Spielstand gespeichert): alle Brieftauben, die gerade unterwegs sind.
 * Eine Reise hat vier Abschnitte: unterwegs zum Empfänger ({@link #OUTBOUND} – bis sie ankommt und er da ist), beim Empfänger im
 * Anflug ({@link #DELIVERING}), auf dem Heimweg ({@link #HOMEWARD}) und daheim im Anflug ({@link #HOMECOMING}). Im Anflug ist die
 * Taube zu sehen (sie wird eigens dafür erschaffen); verschwindet sie dabei (der Spieler geht, die Gegend wird entladen), kehrt die
 * Reise in den Abschnitt davor zurück und die Taube kommt etwas später wieder.
 *
 * <p>Wie lange sie fliegt, hängt am Weg: gut einen Block je Takt (eine Brieftaube schafft 80 km/h), wenigstens fünf Sekunden, höchstens
 * fünf Minuten. Wer nicht in der Oberwelt ist, den findet sie nicht – sie wartet bis zu einem Tag und bringt die Post dann zurück.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class PigeonPost {
    /** Unterwegs zum Empfänger – oder sie wartet, bis er da ist. */
    public static final int OUTBOUND = 0;
    /** Fliegt eben beim Empfänger ein. */
    public static final int DELIVERING = 1;
    /** Auf dem Heimweg. */
    public static final int HOMEWARD = 2;
    /** Fliegt eben bei ihrem Herrn ein. */
    public static final int HOMECOMING = 3;
    /** Blöcke je Takt. */
    public static final double SPEED = 1.1;
    public static final int MIN_TRAVEL = 100;
    public static final int MAX_TRAVEL = 6000;
    /** So lange (Takte nach der Ankunft) sucht sie den Empfänger, dann bringt sie die Post zurück: ein Tag. */
    public static final int PATIENCE = 24000;
    /** So oft (Takte) sieht sie nach, ob er da ist. */
    public static final int RETRY = 200;
    /** Aus dieser Entfernung (waagrecht) fliegt sie beim Empfänger an. */
    static final double APPROACH = 16.0;

    public record Flight(int id, UUID owner, String ownerName, UUID recipient, String recipientName, int variant, String name, ItemStack cargo,
            int stage, long due, long giveUp, double fromX, double fromZ, Optional<UUID> carrier) {
        public static final Codec<Flight> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.fieldOf("id").forGetter(Flight::id),
                UUIDUtil.CODEC.fieldOf("owner").forGetter(Flight::owner),
                Codec.STRING.fieldOf("owner_name").forGetter(Flight::ownerName),
                UUIDUtil.CODEC.fieldOf("recipient").forGetter(Flight::recipient),
                Codec.STRING.fieldOf("recipient_name").forGetter(Flight::recipientName),
                Codec.INT.fieldOf("variant").forGetter(Flight::variant),
                Codec.STRING.optionalFieldOf("name", "").forGetter(Flight::name),
                ItemStack.OPTIONAL_CODEC.optionalFieldOf("cargo", ItemStack.EMPTY).forGetter(Flight::cargo),
                Codec.INT.fieldOf("stage").forGetter(Flight::stage),
                Codec.LONG.fieldOf("due").forGetter(Flight::due),
                Codec.LONG.fieldOf("give_up").forGetter(Flight::giveUp),
                Codec.DOUBLE.fieldOf("from_x").forGetter(Flight::fromX),
                Codec.DOUBLE.fieldOf("from_z").forGetter(Flight::fromZ),
                UUIDUtil.CODEC.optionalFieldOf("carrier").forGetter(Flight::carrier)).apply(i, Flight::new));

        /** Derselbe Abschnitt, aber erst später wieder an der Reihe. */
        public Flight withDue(long due) {
            return new Flight(this.id, this.owner, this.ownerName, this.recipient, this.recipientName, this.variant, this.name, this.cargo,
                    this.stage, due, this.giveUp, this.fromX, this.fromZ, Optional.empty());
        }

        Flight at(int stage, long due, @Nullable UUID carrier, ItemStack cargo) {
            return new Flight(this.id, this.owner, this.ownerName, this.recipient, this.recipientName, this.variant, this.name, cargo,
                    stage, due, this.giveUp, this.fromX, this.fromZ, Optional.ofNullable(carrier));
        }

        /** Von hier kommt sie (für den Anflug): beim Hinflug vom Absender, beim Heimflug vom Empfänger. */
        Flight from(double x, double z) {
            return new Flight(this.id, this.owner, this.ownerName, this.recipient, this.recipientName, this.variant, this.name, this.cargo,
                    this.stage, this.due, this.giveUp, x, z, this.carrier);
        }
    }

    public static final Codec<PigeonPost> CODEC = RecordCodecBuilder.create(i -> i.group(
            Flight.CODEC.listOf().fieldOf("flights").forGetter(p -> List.copyOf(p.flights)),
            Codec.INT.fieldOf("next").forGetter(p -> p.next)).apply(i, PigeonPost::new));

    private final List<Flight> flights = new ArrayList<>();
    private int next = 1;

    public PigeonPost() {}

    private PigeonPost(List<Flight> flights, int next) {
        this.flights.addAll(flights);
        this.next = Math.max(1, next);
    }

    public static PigeonPost of(MinecraftServer server) {
        return server.overworld().getData(ModAttachments.PIGEON_POST);
    }

    /** Merkt die Änderungen zum Speichern vor. */
    public void save(MinecraftServer server) {
        server.overworld().setData(ModAttachments.PIGEON_POST, this);
    }

    public List<Flight> all() {
        return List.copyOf(this.flights);
    }

    public @Nullable Flight get(int id) {
        for (Flight f : this.flights) {
            if (f.id() == id) {
                return f;
            }
        }
        return null;
    }

    /** Ersetzt eine Reise (gleiche Nummer) durch ihren neuen Stand. */
    public void put(Flight flight) {
        for (int i = 0; i < this.flights.size(); i++) {
            if (this.flights.get(i).id() == flight.id()) {
                this.flights.set(i, flight);
                return;
            }
        }
        this.flights.add(flight);
    }

    public void remove(int id) {
        this.flights.removeIf(f -> f.id() == id);
    }

    // =====================================================================================
    // Was sie trägt
    // =====================================================================================

    /** Post: Papier, Buch und Feder, ein beschriebenes Buch, eine Karte – oder ein Bündel (siehe Gegenstands-Etikett pigeon_mail). */
    public static boolean isMail(ItemStack stack) {
        return !stack.isEmpty() && stack.is(ModTags.Items.PIGEON_MAIL);
    }

    /** Ein Bündel trägt sie im Beutel, alles andere im Briefröhrchen. */
    public static int kindOf(ItemStack stack) {
        return stack.isEmpty() ? CarrierPigeon.CARGO_NONE : stack.is(ItemTags.BUNDLES) ? CarrierPigeon.CARGO_PACKAGE : CarrierPigeon.CARGO_LETTER;
    }

    /** So lange (Takte) ist sie für {@code distance} Blöcke unterwegs. */
    public static int travel(double distance) {
        return Mth.clamp((int) Math.round(distance / SPEED), MIN_TRAVEL, MAX_TRAVEL);
    }

    // =====================================================================================
    // Abschicken
    // =====================================================================================

    /** Wem sie etwas bringen kann: alle anderen Spieler auf dem Server (Zuschauer nicht), nach Namen sortiert. */
    public static List<OpenPigeonPayload.Recipient> recipients(ServerPlayer sender) {
        List<OpenPigeonPayload.Recipient> list = new ArrayList<>();
        for (ServerPlayer p : sender.level().getServer().getPlayerList().getPlayers()) {
            if (p == sender || p.isSpectator()) {
                continue;
            }
            int distance = p.level() == sender.level() ? (int) Math.round(Math.sqrt(p.distanceToSqr(sender))) : -1;
            list.add(new OpenPigeonPayload.Recipient(p.getUUID(), p.getName().getString(), distance));
        }
        list.sort(Comparator.comparing(r -> r.name().toLowerCase(java.util.Locale.ROOT)));
        return list;
    }

    /** Rechtsklick mit Post auf die eigene Taube: das Fenster mit den Mitspielern (oder warum es nicht geht). */
    static void offer(ServerLevel level, ServerPlayer player, CarrierPigeon pigeon, InteractionHand hand) {
        if (level.dimension() != Level.OVERWORLD) {
            player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.carrier_pigeon.lost_way").withStyle(ChatFormatting.GRAY));
            return;
        }
        List<OpenPigeonPayload.Recipient> list = recipients(player);
        if (list.isEmpty()) {
            player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.carrier_pigeon.nobody").withStyle(ChatFormatting.GRAY));
            pigeon.call();
            return;
        }
        ItemStack stack = player.getItemInHand(hand);
        ModNetwork.send(player, new OpenPigeonPayload(pigeon.getId(), hand == InteractionHand.MAIN_HAND, stack.copyWithCount(1), list));
    }

    /**
     * Aus dem Fenster: die Taube {@code pigeon} soll das Stück in der Hand {@code hand} zu {@code recipient} bringen. Prüft alles noch
     * einmal (das Fenster kann veraltet sein) und schickt sie los.
     */
    public static boolean send(ServerPlayer sender, CarrierPigeon pigeon, InteractionHand hand, UUID recipient) {
        if (!(sender.level() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD || !pigeon.isAlive() || pigeon.onErrand()
                || !pigeon.isOwnedBy(sender) || pigeon.level() != level || sender.distanceToSqr(pigeon) > 12.0 * 12.0) {
            return false;
        }
        ItemStack stack = sender.getItemInHand(hand);
        if (!isMail(stack)) {
            return false;
        }
        ServerPlayer to = level.getServer().getPlayerList().getPlayer(recipient);
        if (to == null || to == sender) {
            sender.sendOverlayMessage(Component.translatable("message.kingdomsatwar.carrier_pigeon.gone").withStyle(ChatFormatting.GRAY));
            return false;
        }
        ItemStack cargo = stack.copyWithCount(1);
        stack.consume(1, sender);
        dispatch(level, sender, pigeon, to.getUUID(), to.getName().getString(), cargo, to.level() == level ? to.position() : null);
        return true;
    }

    /**
     * Schickt die Taube los: Die Reise kommt in die Taubenpost, die Taube steigt mit der Post am Bein auf (in Richtung {@code toward},
     * wenn der Empfänger in derselben Welt ist) und ist bald fort.
     */
    public static Flight dispatch(ServerLevel level, ServerPlayer sender, CarrierPigeon pigeon, UUID recipient, String recipientName, ItemStack cargo,
            @Nullable Vec3 toward) {
        PigeonPost post = of(level.getServer());
        long now = level.getGameTime();
        double distance = toward == null ? 0.0 : Math.sqrt(Mth.square(toward.x - sender.getX()) + Mth.square(toward.z - sender.getZ()));
        long due = now + CarrierPigeon.DEPART_TICKS + travel(distance);
        String name = pigeon.hasCustomName() && pigeon.getCustomName() != null ? pigeon.getCustomName().getString() : "";
        Flight flight = new Flight(post.next++, sender.getUUID(), sender.getName().getString(), recipient, recipientName, pigeon.getVariant(), name,
                cargo.copy(), OUTBOUND, due, due + PATIENCE, sender.getX(), sender.getZ(), Optional.empty());
        post.put(flight);
        post.save(level.getServer());
        pigeon.depart(flight.id(), toward == null ? null : toward.subtract(pigeon.position()), kindOf(cargo));
        pigeon.call();
        sender.sendSystemMessage(Component.translatable("message.kingdomsatwar.carrier_pigeon.sent", recipientName, cargo.getDisplayName())
                .withStyle(ChatFormatting.GRAY));
        Achievements.grant(sender, "adventure/pigeon_send");
        return flight;
    }

    // =====================================================================================
    // Unterwegs
    // =====================================================================================

    @SubscribeEvent
    static void onLevelTick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level && level.dimension() == Level.OVERWORLD && level.getGameTime() % 20L == 11L) {
            tick(level);
        }
    }

    /** Sieht alle Reisen durch: wer ankommt, wer wartet, wer umkehrt, welche Taube im Anflug verloren ging. */
    public static void tick(ServerLevel level) {
        PigeonPost post = of(level.getServer());
        if (post.flights.isEmpty()) {
            return;
        }
        long now = level.getGameTime();
        boolean changed = false;
        for (Flight f : List.copyOf(post.flights)) {
            switch (f.stage()) {
                case OUTBOUND -> {
                    if (now < f.due()) {
                        continue;
                    }
                    ServerPlayer to = present(level, f.recipient());
                    CarrierPigeon pigeon = to == null ? null : arrive(level, f, to, f.cargo());
                    if (pigeon != null) {
                        post.put(f.at(DELIVERING, now, pigeon.getUUID(), f.cargo()));
                    } else if (now >= f.giveUp()) {
                        // niemand da: mit der Post zurück
                        post.put(f.at(HOMEWARD, now + MIN_TRAVEL * 3L, null, f.cargo()));
                        tell(level, f.owner(), Component.translatable("message.kingdomsatwar.carrier_pigeon.not_found", f.recipientName()));
                    } else {
                        post.put(f.withDue(now + RETRY));
                    }
                    changed = true;
                }
                case DELIVERING, HOMECOMING -> {
                    // die Taube im Anflug ist fort (Gegend entladen, Spieler gegangen): später noch einmal
                    if (f.carrier().isEmpty() || level.getEntity(f.carrier().get()) == null) {
                        post.put(f.at(f.stage() == DELIVERING ? OUTBOUND : HOMEWARD, now + MIN_TRAVEL, null, f.cargo()));
                        changed = true;
                    }
                }
                case HOMEWARD -> {
                    if (now < f.due()) {
                        continue;
                    }
                    ServerPlayer owner = present(level, f.owner());
                    CarrierPigeon pigeon = owner == null ? null : arrive(level, f, owner, f.cargo());
                    post.put(pigeon != null ? f.at(HOMECOMING, now, pigeon.getUUID(), f.cargo()) : f.withDue(now + RETRY));
                    changed = true;
                }
                default -> {
                    post.remove(f.id());
                    changed = true;
                }
            }
        }
        if (changed) {
            post.save(level.getServer());
        }
    }

    /** Der Spieler, wenn er in der Oberwelt ist (und lebt). */
    private static @Nullable ServerPlayer present(ServerLevel level, UUID id) {
        ServerPlayer p = level.getServer().getPlayerList().getPlayer(id);
        return p != null && p.isAlive() && !p.isSpectator() && p.level() == level ? p : null;
    }

    private static void tell(ServerLevel level, UUID id, Component message) {
        ServerPlayer p = level.getServer().getPlayerList().getPlayer(id);
        if (p != null) {
            p.sendSystemMessage(message.copy().withStyle(ChatFormatting.GRAY));
        }
    }

    /**
     * Die Taube fliegt bei {@code target} ein: aus der Richtung, aus der sie kommt, gut sechzehn Blöcke entfernt und hoch über dem
     * Boden – wo die Sicht frei ist (sonst kommt sie von oben oder flattert dicht neben ihm herab).
     */
    static @Nullable CarrierPigeon arrive(ServerLevel level, Flight f, ServerPlayer target, ItemStack cargo) {
        CarrierPigeon pigeon = Legends.CARRIER_PIGEON.get().create(level, EntitySpawnReason.EVENT);
        if (pigeon == null) {
            return null;
        }
        pigeon.setVariant(f.variant());
        pigeon.setTame(true, true);
        pigeon.setOwnerReference(EntityReference.of(f.owner()));
        if (!f.name().isEmpty()) {
            pigeon.setCustomName(Component.literal(f.name()));
        }
        Vec3 spot = approachSpot(level, f, target);
        pigeon.snapTo(spot.x, spot.y, spot.z, 0.0f, 0.0f);
        Vec3 to = target.position().subtract(spot);
        pigeon.setYRot((float) (Mth.atan2(to.z, to.x) * Mth.RAD_TO_DEG) - 90.0f);
        pigeon.yBodyRot = pigeon.getYRot();
        pigeon.approach(f.id(), target.getUUID(), kindOf(cargo));
        return level.addFreshEntity(pigeon) ? pigeon : null;
    }

    private static Vec3 approachSpot(ServerLevel level, Flight f, ServerPlayer target) {
        Vec3 eye = target.getEyePosition();
        // woher sie kommt: vom Absender her (auf dem Heimweg vom Empfänger her); sonst von schräg hinter ihm
        Vec3 from = new Vec3(f.fromX() - target.getX(), 0.0, f.fromZ() - target.getZ());
        if (from.lengthSqr() < 1.0) {
            from = Vec3.directionFromRotation(0.0f, target.getYRot() + 160.0f);
        }
        double base = Math.atan2(from.z, from.x);
        for (double dist : new double[] {APPROACH, 10.0, 6.0}) {
            for (int k = 0; k < 8; k++) {
                double a = base + (k % 2 == 0 ? 1 : -1) * ((k + 1) / 2) * (Math.PI / 4.0);
                double x = target.getX() + Math.cos(a) * dist;
                double z = target.getZ() + Math.sin(a) * dist;
                double ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(z));
                Vec3 spot = new Vec3(x, Math.max(eye.y + dist * 0.5, ground + 3.0), z);
                if (level.isPositionEntityTicking(net.minecraft.core.BlockPos.containing(spot))
                        && level.clip(new ClipContext(spot, eye, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()))
                        .getType() == HitResult.Type.MISS) {
                    return spot;
                }
            }
        }
        // drinnen oder unter Tage: dicht neben ihm, in Kopfhöhe
        Vec3 look = Vec3.directionFromRotation(0.0f, target.getYRot());
        return eye.add(look.x * 2.0, 0.3, look.z * 2.0);
    }

    /** Die Taube im Anflug hat ihr Ziel erreicht: Sie gibt dem Empfänger die Post – oder sie ist daheim. */
    static void reached(ServerLevel level, CarrierPigeon pigeon, Player player) {
        PigeonPost post = of(level.getServer());
        Flight f = post.get(pigeon.flight());
        long now = level.getGameTime();
        if (f == null) {
            pigeon.endErrand();
            return;
        }
        if (f.stage() == DELIVERING && player.getUUID().equals(f.recipient())) {
            ItemStack gift = f.cargo().copy();
            if (!gift.isEmpty()) {
                give(player, gift.copy());
                player.sendSystemMessage(Component.translatable("message.kingdomsatwar.carrier_pigeon.delivered", f.ownerName(), gift.getDisplayName())
                        .withStyle(ChatFormatting.GOLD));
                level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.4f, 1.2f);
            }
            pigeon.call();
            if (player instanceof ServerPlayer server) {
                Achievements.grant(server, "adventure/pigeon_receive");
            }
            tell(level, f.owner(), Component.translatable("message.kingdomsatwar.carrier_pigeon.arrived", f.recipientName()));
            double back = Math.sqrt(Mth.square(f.fromX() - player.getX()) + Mth.square(f.fromZ() - player.getZ()));
            post.put(f.at(HOMEWARD, now + CarrierPigeon.DEPART_TICKS + travel(back), null, ItemStack.EMPTY).from(player.getX(), player.getZ()));
            pigeon.depart(f.id(), new Vec3(f.fromX() - pigeon.getX(), 0.0, f.fromZ() - pigeon.getZ()), CarrierPigeon.CARGO_NONE);
        } else if (f.stage() == HOMECOMING && player.getUUID().equals(f.owner())) {
            if (!f.cargo().isEmpty()) {
                ItemStack back = f.cargo().copy();
                give(player, back.copy());
                player.sendSystemMessage(Component.translatable("message.kingdomsatwar.carrier_pigeon.returned", back.getDisplayName())
                        .withStyle(ChatFormatting.GRAY));
            } else {
                player.sendOverlayMessage(Component.translatable("message.kingdomsatwar.carrier_pigeon.home").withStyle(ChatFormatting.GRAY));
            }
            post.remove(f.id());
            pigeon.endErrand();
            pigeon.call();
        } else {
            return;
        }
        post.save(level.getServer());
    }

    /** Die Taube ist unterwegs umgekommen (nur mit Gewalt): Die Post fällt herab, die Reise ist aus. */
    static void lost(ServerLevel level, CarrierPigeon pigeon) {
        PigeonPost post = of(level.getServer());
        Flight f = post.get(pigeon.flight());
        if (f == null) {
            return;
        }
        if (!f.cargo().isEmpty()) {
            pigeon.spawnAtLocation(level, f.cargo().copy());
        }
        post.remove(f.id());
        post.save(level.getServer());
    }

    private static void give(Player player, ItemStack stack) {
        if (!player.getInventory().add(stack) && player.level() instanceof ServerLevel level) {
            player.spawnAtLocation(level, stack);
        }
    }
}
