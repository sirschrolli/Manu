package io.github.sirschrolli.kingdomsatwar.war.captain;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.entity.realm.RealmWarriorEntity;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierNames;
import io.github.sirschrolli.kingdomsatwar.network.CaptainListPayload;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;

import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.WarPlans;
import io.github.sirschrolli.kingdomsatwar.war.WarriorRole;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.jspecify.annotations.Nullable;

/**
 * Die Hauptleute mit eigenem Namen (Teil 10). Jedes Reich hat ein paar davon; sie stehen am Tor seiner Burg oder führen seine Heere. Jeder hat
 * eine Eigenart ({@link Quirk}, sie steht in seinem Beinamen), eine Schwäche ({@link Flaw}, die findet man erst heraus) und seine eigene Waffe
 * ({@link CaptainKit}). Wer entkommt, kehrt nach ein paar Tagen stärker zurück, mit einer Narbe, und erinnert sich, wem er sie verdankt. Wer
 * siegt, steigt auf. Fällt einer, rückt nach einer Weile ein neuer nach. Wer sich ergibt, tritt für gutes Geld in den Dienst des Siegers.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class Captains {
    /** So lange (Ticks) heilt einer, der entkommen ist, und so lange dauert es, bis ein Gefallener ersetzt ist. */
    public static final long HEALS = 3 * 24000L;
    public static final long VACANT = 4 * 24000L;
    /** So viele Gefallene behält das Verzeichnis je Reich. */
    private static final int GRAVES = 8;

    private Captains() {}

    /** Alle Hauptleute der Welt (an der Oberwelt gespeichert) und wann ein Reich den nächsten bekommt. */
    public static final class Book {
        public static final Codec<Book> CODEC = RecordCodecBuilder.create(i -> i.group(
                Captain.CODEC.listOf().optionalFieldOf("all", List.of()).forGetter(b -> List.copyOf(b.all)),
                Codec.unboundedMap(Codec.STRING, Codec.LONG).optionalFieldOf("vacant", Map.of()).forGetter(b -> Map.copyOf(b.vacant))).apply(i, Book::new));

        final List<Captain> all = new ArrayList<>();
        final Map<String, Long> vacant = new HashMap<>();

        public Book() {}

        private Book(List<Captain> all, Map<String, Long> vacant) {
            this.all.addAll(all);
            this.vacant.putAll(vacant);
        }

        public List<Captain> all() {
            return List.copyOf(this.all);
        }
    }

    public static Book book(ServerLevel level) {
        return level.getServer().overworld().getData(ModAttachments.CAPTAINS);
    }

    static void save(ServerLevel level) {
        ServerLevel overworld = level.getServer().overworld();
        overworld.setData(ModAttachments.CAPTAINS, book(level));
    }

    public static @Nullable Captain byId(ServerLevel level, @Nullable UUID id) {
        if (id != null) {
            for (Captain captain : book(level).all) {
                if (captain.id.equals(id)) {
                    return captain;
                }
            }
        }
        return null;
    }

    /** So viele Hauptleute mit Namen hat ein Reich. */
    public static int size(Realm realm) {
        return realm.great() ? 5 : switch (realm.seat()) {
            case KEEP -> 1;
            case CASTLE -> 2;
            default -> 3;
        };
    }

    /** Sein Reich gibt es nicht mehr (seit 2.0): Wer ihm diente, zieht in die Fremde. */
    public static void leave(ServerLevel level, Realm realm) {
        book(level).all.removeIf(c -> c.realm.equals(realm) && c.status != Captain.Status.FALLEN && c.status != Captain.Status.HIRED);
        book(level).vacant.remove(realm.id());
        save(level);
    }

    /** Wer diesem Reich gerade dient (die Gefallenen und die Übergelaufenen nicht). */
    public static List<Captain> serving(ServerLevel level, Realm realm) {
        return book(level).all.stream().filter(c -> c.realm.equals(realm) && c.status != Captain.Status.FALLEN && c.status != Captain.Status.HIRED).toList();
    }

    // =====================================================================================
    // Anwerben des Reichs
    // =====================================================================================

    /** Ein Neuer: Name, Eigenart, Schwäche und Waffe gewürfelt, alles anders als bei seinen Kameraden. */
    static Captain recruit(ServerLevel level, Realm realm, int rank, RandomSource random) {
        List<Captain> mates = serving(level, realm);
        boolean female = random.nextInt(4) == 0;
        String name = SoldierNames.random(random, female);
        for (int i = 0; i < 12 && taken(level, name); i++) {
            name = SoldierNames.random(random, female);
        }
        List<Quirk> quirks = new ArrayList<>(List.of(Quirk.values()));
        quirks.removeIf(q -> mates.stream().anyMatch(m -> m.quirk == q));
        Quirk quirk = quirks.isEmpty() ? Quirk.values()[random.nextInt(Quirk.values().length)] : quirks.get(random.nextInt(quirks.size()));
        List<CaptainKit> kits = new ArrayList<>(List.of(CaptainKit.values()));
        kits.removeIf(k -> mates.stream().anyMatch(m -> m.kit == k) || quirk == Quirk.HORN && !k.horn());
        CaptainKit kit = kits.isEmpty() ? CaptainKit.LONG : kits.get(random.nextInt(kits.size()));
        List<Flaw> flaws = new ArrayList<>(List.of(Flaw.values()));
        // (wer Hunde führt, fürchtet keine; wer mit Feuer kämpft, auch das nicht)
        flaws.removeIf(f -> quirk == Quirk.HOUNDS && f == Flaw.WOLVES || quirk == Quirk.TORCH && f == Flaw.FIRE);
        Captain captain = new Captain(UUID.randomUUID(), realm, name, female, quirk, flaws.get(random.nextInt(flaws.size())), kit, random.nextInt(96));
        captain.level = Math.clamp(rank, 1, CaptainBadge.TOP);
        book(level).all.add(captain);
        return captain;
    }

    private static boolean taken(ServerLevel level, String name) {
        return book(level).all.stream().anyMatch(c -> c.name.equals(name) && c.status != Captain.Status.FALLEN);
    }

    /** Füllt die Reihen eines Reichs auf (beim ersten Mal alle, später rückt nach jedem Gefallenen erst nach einer Weile einer nach). */
    static void fill(ServerLevel level, Realm realm, RandomSource random) {
        Book book = book(level);
        boolean first = book.all.stream().noneMatch(c -> c.realm.equals(realm));
        long now = level.getGameTime();
        int have = serving(level, realm).size();
        if (!first && now < book.vacant.getOrDefault(realm.id(), 0L)) {
            return;
        }
        int want = first ? size(realm) : Math.min(size(realm), have + 1);
        for (int i = have; i < want; i++) {
            recruit(level, realm, first && realm.great() ? 1 + random.nextInt(4) : 1 + random.nextInt(2), random);
        }
        if (have < want) {
            book.vacant.put(realm.id(), now + VACANT);
            save(level);
        }
    }

    /** Wer führt? Am liebsten einer, der mit diesem Spieler noch eine Rechnung offen hat, sonst der Erfahrenste, der frei ist. */
    static @Nullable Captain choose(ServerLevel level, Realm realm, @Nullable UUID player, boolean field, RandomSource random) {
        fill(level, realm, random);
        List<Captain> free = new ArrayList<>(serving(level, realm).stream().filter(c -> c.status == Captain.Status.READY).toList());
        if (free.isEmpty()) {
            return null;
        }
        Comparator<Captain> order = Comparator.comparingInt(c -> {
            Captain.Memory memory = player == null ? null : c.remembers(player);
            return (memory != null && memory.grudge() ? 100 : 0) + c.level;
        });
        free.sort(order.reversed());
        // ans Tor der Burg stellt man nicht den Besten: Der soll das nächste Heer führen
        return field ? free.getFirst() : free.getLast();
    }

    /** Ein namenloser Hauptmann einer Burg oder eines Heers bekommt (wenn einer frei ist) Namen und Gesicht. */
    public static void enlist(ServerLevel level, RealmWarriorEntity warrior) {
        if (warrior.role() != WarriorRole.CAPTAIN || warrior.captainId() != null) {
            return;
        }
        UUID player = warrior.raid() == null ? null : WarPlans.quarry(level, warrior.raid());
        Captain captain = choose(level, warrior.realm(), player, warrior.raid() != null, warrior.getRandom());
        if (captain == null) {
            return;
        }
        captain.status = Captain.Status.FIELD;
        captain.bearer = warrior.getUUID();
        captain.raid = warrior.raid();
        warrior.lead(level, captain);
        save(level);
    }

    // =====================================================================================
    // Was ihm widerfährt
    // =====================================================================================

    /** Er steht einem Spieler gegenüber. */
    public static void met(ServerLevel level, Captain captain, ServerPlayer player) {
        Captain.Memory memory = captain.memory(player.getUUID());
        long now = level.getGameTime();
        boolean fresh = memory.met == 0 || now - memory.last > 6000L;
        memory.last = now;
        if (!fresh) {
            return;
        }
        memory.met++;
        save(level);
        Component who = captain.fullName().withStyle(ChatFormatting.GOLD);
        if (memory.grudge()) {
            player.sendSystemMessage(Component.translatable("captain.kingdomsatwar.returns", who, captain.title()).withStyle(ChatFormatting.RED));
        } else {
            player.sendSystemMessage(Component.translatable("captain.kingdomsatwar.met", who, captain.title(), captain.realm.shortName()).withStyle(ChatFormatting.YELLOW));
        }
    }

    /** Der Spieler hat seine Schwäche entdeckt. {@code true}: Er kannte sie noch nicht. */
    public static boolean learn(ServerLevel level, Captain captain, ServerPlayer player) {
        Captain.Memory memory = captain.memory(player.getUUID());
        if (memory.flaw) {
            return false;
        }
        memory.flaw = true;
        save(level);
        player.sendSystemMessage(Component.translatable("captain.kingdomsatwar.learned", captain.fullName().withStyle(ChatFormatting.GOLD), captain.flaw.title().copy().withStyle(ChatFormatting.WHITE),
                captain.flaw.description()).withStyle(ChatFormatting.AQUA));
        level.playSound(null, player.blockPosition(), net.minecraft.sounds.SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 0.8f, 1.1f);
        Achievements.grant(player, "kingdoms/captain_flaw");
        return true;
    }

    /** Er ist tot: Das Reich braucht einen neuen. */
    public static void fallen(ServerLevel level, UUID id, @Nullable ServerPlayer by) {
        Captain captain = byId(level, id);
        if (captain == null || captain.status == Captain.Status.FALLEN) {
            return;
        }
        captain.status = Captain.Status.FALLEN;
        captain.bearer = null;
        captain.raid = null;
        captain.until = level.getGameTime();
        Book book = book(level);
        book.vacant.put(captain.realm.id(), level.getGameTime() + VACANT);
        // die Ältesten vergisst man
        List<Captain> graves = book.all.stream().filter(c -> c.status == Captain.Status.FALLEN && c.realm.equals(captain.realm)).sorted(Comparator.comparingLong(c -> c.until)).toList();
        for (int i = 0; i < graves.size() - GRAVES; i++) {
            book.all.remove(graves.get(i));
        }
        if (by != null) {
            by.sendSystemMessage(Component.translatable("captain.kingdomsatwar.fallen", captain.fullName().withStyle(ChatFormatting.GOLD)).withStyle(ChatFormatting.GRAY));
            Achievements.grant(by, "kingdoms/captain_slain");
        }
        save(level);
    }

    /** Er ist verwundet entkommen: In ein paar Tagen ist er wieder da – stärker, mit einer Narbe. {@code scar}: welche ({@code −1}: irgendeine). */
    public static void escaped(ServerLevel level, UUID id, @Nullable ServerPlayer from, int scar) {
        Captain captain = byId(level, id);
        if (captain == null) {
            return;
        }
        captain.status = Captain.Status.HEALING;
        captain.until = level.getGameTime() + HEALS;
        captain.stronger = true;
        captain.bearer = null;
        captain.raid = null;
        captain.scars |= 1 << (scar >= 0 && (captain.scars & 1 << scar) == 0 ? scar : fresh(captain.scars, level.getRandom()));
        if (from != null) {
            Captain.Memory memory = captain.memory(from.getUUID());
            memory.escaped++;
            memory.last = level.getGameTime();
            from.sendSystemMessage(Component.translatable("captain.kingdomsatwar.escaped", captain.fullName().withStyle(ChatFormatting.GOLD)).withStyle(ChatFormatting.RED));
        }
        save(level);
    }

    /** Eine Narbe, die er noch nicht hat (die Augenklappe erst als dritte). */
    private static int fresh(int scars, RandomSource random) {
        List<Integer> free = new ArrayList<>();
        int have = Integer.bitCount(scars);
        for (int i = 0; i < CaptainBadge.SCARS.length; i++) {
            if ((scars & 1 << i) == 0 && (i != 4 || have >= 2)) {
                free.add(i);
            }
        }
        return free.isEmpty() ? 0 : free.get(random.nextInt(free.size()));
    }

    /** Er hat gesiegt: eine Stufe höher. {@code over}: der Spieler, den er geschlagen hat. */
    public static void triumph(ServerLevel level, UUID id, @Nullable ServerPlayer over) {
        Captain captain = byId(level, id);
        if (captain == null) {
            return;
        }
        int before = CaptainBadge.rank(captain.level);
        captain.wins++;
        captain.level = Math.min(CaptainBadge.TOP, captain.level + 1);
        if (over != null) {
            captain.memory(over.getUUID()).beaten++;
            Component who = captain.fullName().withStyle(ChatFormatting.GOLD);
            over.sendSystemMessage((CaptainBadge.rank(captain.level) > before ? Component.translatable("captain.kingdomsatwar.promoted", who, captain.title())
                    : Component.translatable("captain.kingdomsatwar.triumph", who)).withStyle(ChatFormatting.RED));
        }
        if (captain.bearer != null && level.getEntity(captain.bearer) instanceof RealmWarriorEntity warrior) {
            warrior.lead(level, captain);
        }
        save(level);
    }

    /** Sie haben eine Siedlung geplündert: Jeder Hauptmann mit Namen, der dabei war, wächst daran (höchstens drei bei einem Krieg). */
    public static void triumph(ServerLevel level, List<RealmWarriorEntity> victors, UUID over) {
        ServerPlayer player = level.getServer().getPlayerList().getPlayer(over);
        int count = 0;
        for (RealmWarriorEntity man : victors) {
            if (man.captainId() != null && man.isAlive() && count++ < 3) {
                triumph(level, man.captainId(), player);
            }
        }
    }

    /** Der Krieg ist vorbei (oder sein Trupp zieht heim): Er ist wieder auf der Burg. */
    public static void release(ServerLevel level, UUID id) {
        Captain captain = byId(level, id);
        if (captain != null && captain.status == Captain.Status.FIELD) {
            captain.status = Captain.Status.READY;
            captain.bearer = null;
            captain.raid = null;
            save(level);
        }
    }

    /** Er hat sein Ehrenwort gegeben und zieht ab: eine Weile kämpft er nicht, dann ist er wieder da (ohne neue Narbe, ohne Groll). */
    public static void paroled(ServerLevel level, UUID id) {
        Captain captain = byId(level, id);
        if (captain != null) {
            captain.status = Captain.Status.HEALING;
            captain.until = level.getGameTime() + HEALS;
            captain.bearer = null;
            captain.raid = null;
            save(level);
        }
    }

    /** Er tritt in den Dienst eines Spielers. */
    static void hired(ServerLevel level, Captain captain, UUID lord) {
        captain.status = Captain.Status.HIRED;
        captain.lord = lord;
        captain.bearer = null;
        captain.raid = null;
        book(level).vacant.put(captain.realm.id(), level.getGameTime() + VACANT);
        save(level);
    }

    /** Alle, die dieser Spieler kennt: wen er getroffen hat, von wem er gehört hat, wer ihm dient. */
    public static CaptainListPayload known(ServerPlayer player) {
        ServerLevel level = player.level();
        long now = level.getGameTime();
        UUID me = player.getUUID();
        List<CaptainListPayload.Entry> out = new ArrayList<>();
        List<Captain> all = new ArrayList<>(book(level).all);
        all.sort(Comparator.comparingInt((Captain c) -> me.equals(c.lord) ? 0 : c.status == Captain.Status.FALLEN ? 2 : 1).thenComparing(c -> -c.level));
        for (Captain captain : all) {
            Captain.Memory memory = captain.remembers(me);
            boolean mine = captain.status == Captain.Status.HIRED && me.equals(captain.lord);
            if (memory == null && !mine) {
                continue;
            }
            int status = switch (captain.status) {
                case READY -> 0;
                case FIELD -> 1;
                case HEALING -> 2;
                case HIRED -> mine ? 3 : 4;
                case FALLEN -> 5;
            };
            int days = captain.status == Captain.Status.HEALING ? (int) Math.max(1, Math.ceil((captain.until - now) / 24000.0)) : 0;
            out.add(new CaptainListPayload.Entry(captain.realm.id(), captain.badge().write(), mine || memory != null && memory.flaw ? captain.flaw.id() : "", status, days,
                    memory == null ? 0 : memory.met, memory == null ? 0 : memory.escaped, memory == null ? 0 : memory.beaten, captain.wins));
        }
        return new CaptainListPayload(out);
    }

    /** Ein Spion (oder der Brief eines Spähers) erzählt von einem Hauptmann dieses Reichs: Den Namen kennt der Spieler jetzt, mit Glück auch die Schwäche. */
    public static @Nullable Captain rumour(ServerLevel level, Realm realm, ServerPlayer player, boolean flaw) {
        fill(level, realm, level.getRandom());
        UUID me = player.getUUID();
        List<Captain> men = new ArrayList<>(serving(level, realm));
        men.removeIf(c -> c.remembers(me) != null && c.remembers(me).flaw);
        if (men.isEmpty()) {
            return null;
        }
        Captain captain = men.get(level.getRandom().nextInt(men.size()));
        captain.memory(me);
        save(level);
        if (flaw) {
            learn(level, captain, player);
        }
        return captain;
    }

    // =====================================================================================
    // Die Zeit vergeht
    // =====================================================================================

    @SubscribeEvent
    static void onLevelTick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level && level.dimension() == Level.OVERWORLD && level.getGameTime() % 200 == 57) {
            pass(level);
        }
    }

    /** Wer geheilt ist, meldet sich zurück; wessen Heer es nicht mehr gibt, ist wieder daheim. */
    public static void pass(ServerLevel level) {
        long now = level.getGameTime();
        boolean changed = false;
        for (Captain captain : book(level).all) {
            if (captain.status == Captain.Status.HEALING && now >= captain.until) {
                captain.status = Captain.Status.READY;
                if (captain.stronger) {
                    captain.level = Math.min(CaptainBadge.TOP, captain.level + 1);
                    captain.stronger = false;
                }
                changed = true;
            } else if (captain.status == Captain.Status.FIELD && captain.raid != null && WarPlans.quarry(level, captain.raid) == null
                    && (captain.bearer == null || level.getEntity(captain.bearer) == null)) {
                captain.status = Captain.Status.READY;
                captain.bearer = null;
                captain.raid = null;
                changed = true;
            }
        }
        if (changed) {
            save(level);
        }
    }
}
