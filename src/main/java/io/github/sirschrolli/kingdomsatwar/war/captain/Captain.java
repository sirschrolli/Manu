package io.github.sirschrolli.kingdomsatwar.war.captain;

import com.mojang.serialization.Codec;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import org.jspecify.annotations.Nullable;

/** Ein Hauptmann mit eigenem Namen (Teil 10): wer er ist, was er kann, wovor er sich fürchtet, wo er gerade steckt und an wen er sich erinnert. */
public final class Captain {
    static final Codec<Captain> CODEC = CompoundTag.CODEC.xmap(Captain::new, Captain::write);

    /** Wo er gerade steckt. */
    public enum Status {
        /** Auf der Burg seines Herrn, bereit für das nächste Heer. */
        READY,
        /** Im Feld oder auf seinem Posten ({@link Captain#bearer}). */
        FIELD,
        /** Er ist entkommen und lässt seine Wunden heilen. */
        HEALING,
        /** Er dient jetzt einem Spieler ({@link Captain#lord}). */
        HIRED,
        FALLEN;

        String id() {
            return this.name().toLowerCase(Locale.ROOT);
        }

        static Status byId(String id) {
            for (Status status : values()) {
                if (status.id().equals(id)) {
                    return status;
                }
            }
            return READY;
        }
    }

    /** Was ihn mit einem Spieler verbindet. */
    public static final class Memory {
        /** So oft standen sie sich gegenüber, so oft ist er ihm entkommen, so oft hat er ihn besiegt. */
        int met;
        int escaped;
        int beaten;
        /** Kennt der Spieler seine Schwäche? */
        boolean flaw;
        long last;

        public int met() {
            return this.met;
        }

        public int escaped() {
            return this.escaped;
        }

        public int beaten() {
            return this.beaten;
        }

        public boolean flaw() {
            return this.flaw;
        }

        /** Hat er noch eine Rechnung mit ihm offen? */
        public boolean grudge() {
            return this.escaped > 0;
        }
    }

    final UUID id;
    Realm realm;
    String name;
    boolean female;
    Quirk quirk;
    Flaw flaw;
    CaptainKit kit;
    int face;
    int level = 1;
    int scars;
    int wins;
    Status status = Status.READY;
    /** Bis dahin (Spielzeit) heilt er, und danach ist er stärker als zuvor (er ist entkommen, nicht auf Ehrenwort gegangen). */
    long until;
    boolean stronger;
    /** Das Lebewesen, das ihn gerade verkörpert, und der Heerhaufen, mit dem es zieht. */
    @Nullable UUID bearer;
    @Nullable UUID raid;
    @Nullable UUID lord;
    final Map<UUID, Memory> memories = new HashMap<>();

    Captain(UUID id, Realm realm, String name, boolean female, Quirk quirk, Flaw flaw, CaptainKit kit, int face) {
        this.id = id;
        this.realm = realm;
        this.name = name;
        this.female = female;
        this.quirk = quirk;
        this.flaw = flaw;
        this.kit = kit;
        this.face = face;
    }

    private Captain(CompoundTag tag) {
        this(tag.read("Id", UUIDUtil.CODEC).orElseGet(UUID::randomUUID), Realm.byId(tag.getStringOr("Realm", Realm.EISENMARK.id())), tag.getStringOr("Name", "Konrad"),
                tag.getBooleanOr("Female", false), java.util.Objects.requireNonNullElse(Quirk.byId(tag.getStringOr("Quirk", "")), Quirk.WALL),
                java.util.Objects.requireNonNullElse(Flaw.byId(tag.getStringOr("Flaw", "")), Flaw.REAR), CaptainKit.byId(tag.getStringOr("Kit", "")), tag.getIntOr("Face", 0));
        this.level = Math.clamp(tag.getIntOr("Level", 1), 1, CaptainBadge.TOP);
        this.scars = tag.getIntOr("Scars", 0);
        this.wins = tag.getIntOr("Wins", 0);
        this.status = Status.byId(tag.getStringOr("Status", ""));
        this.until = tag.getLongOr("Until", 0L);
        this.stronger = tag.getBooleanOr("Stronger", false);
        this.bearer = tag.read("Bearer", UUIDUtil.CODEC).orElse(null);
        this.raid = tag.read("Raid", UUIDUtil.CODEC).orElse(null);
        this.lord = tag.read("Lord", UUIDUtil.CODEC).orElse(null);
        for (CompoundTag one : tag.read("Memories", CompoundTag.CODEC.listOf()).orElse(List.of())) {
            one.read("Player", UUIDUtil.CODEC).ifPresent(player -> {
                Memory memory = new Memory();
                memory.met = one.getIntOr("Met", 0);
                memory.escaped = one.getIntOr("Escaped", 0);
                memory.beaten = one.getIntOr("Beaten", 0);
                memory.flaw = one.getBooleanOr("Flaw", false);
                memory.last = one.getLongOr("Last", 0L);
                this.memories.put(player, memory);
            });
        }
    }

    private CompoundTag write() {
        CompoundTag tag = new CompoundTag();
        tag.store("Id", UUIDUtil.CODEC, this.id);
        tag.putString("Realm", this.realm.id());
        tag.putString("Name", this.name);
        tag.putBoolean("Female", this.female);
        tag.putString("Quirk", this.quirk.id());
        tag.putString("Flaw", this.flaw.id());
        tag.putString("Kit", this.kit.id());
        tag.putInt("Face", this.face);
        tag.putInt("Level", this.level);
        tag.putInt("Scars", this.scars);
        tag.putInt("Wins", this.wins);
        tag.putString("Status", this.status.id());
        tag.putLong("Until", this.until);
        tag.putBoolean("Stronger", this.stronger);
        tag.storeNullable("Bearer", UUIDUtil.CODEC, this.bearer);
        tag.storeNullable("Raid", UUIDUtil.CODEC, this.raid);
        tag.storeNullable("Lord", UUIDUtil.CODEC, this.lord);
        tag.store("Memories", CompoundTag.CODEC.listOf(), this.memories.entrySet().stream().map(entry -> {
            CompoundTag one = new CompoundTag();
            one.store("Player", UUIDUtil.CODEC, entry.getKey());
            one.putInt("Met", entry.getValue().met);
            one.putInt("Escaped", entry.getValue().escaped);
            one.putInt("Beaten", entry.getValue().beaten);
            one.putBoolean("Flaw", entry.getValue().flaw);
            one.putLong("Last", entry.getValue().last);
            return one;
        }).toList());
        return tag;
    }

    Memory memory(UUID player) {
        return this.memories.computeIfAbsent(player, id -> new Memory());
    }

    public @Nullable Memory remembers(UUID player) {
        return this.memories.get(player);
    }

    public CaptainBadge badge() {
        return new CaptainBadge(this.name, this.female, this.quirk, this.level, this.scars, this.kit, this.face);
    }

    /** „Wulfram der Fuchs“. */
    public MutableComponent fullName() {
        return CaptainBadge.fullName(this.name, this.quirk, this.female);
    }

    public Component title() {
        return CaptainBadge.title(this.level, this.female);
    }

    public UUID id() {
        return this.id;
    }

    public Realm realm() {
        return this.realm;
    }

    public String name() {
        return this.name;
    }

    public boolean female() {
        return this.female;
    }

    public Quirk quirk() {
        return this.quirk;
    }

    public Flaw flaw() {
        return this.flaw;
    }

    public CaptainKit kit() {
        return this.kit;
    }

    public int level() {
        return this.level;
    }

    public int scars() {
        return this.scars;
    }

    public int wins() {
        return this.wins;
    }

    public Status status() {
        return this.status;
    }

    public @Nullable UUID lord() {
        return this.lord;
    }

    /** Verkörpert ihn gerade dieses Lebewesen? */
    public boolean isBorneBy(UUID entity) {
        return this.status == Status.FIELD && entity.equals(this.bearer);
    }

    /** Was es kostet, ihn in Dienst zu nehmen (Bronze). */
    public int price() {
        return 9 * (18 + 12 * this.level);
    }
}
