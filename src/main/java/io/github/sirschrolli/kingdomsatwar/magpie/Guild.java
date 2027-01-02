package io.github.sirschrolli.kingdomsatwar.magpie;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.sirschrolli.kingdomsatwar.registry.MagpieGuild;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;

/**
 * Wie die Diebesgilde zu einem Spieler steht (seit 2.0): wann sie wieder kommt, was sie ihm gestohlen hat, wo ihr Nest ist und ob sie für ihn arbeitet. Tage zählt
 * {@link io.github.sirschrolli.kingdomsatwar.war.PlayerRealms#day}.
 */
public final class Guild {
    /** Sie bestehlen ihn. */
    public static final int THIEVES = 0;
    /** Sie arbeiten heimlich für ihn. */
    public static final int PACT = 1;
    /** Er hat sie vertrieben: eine Weile ist Ruhe. */
    public static final int GONE = 2;

    /** Ein Auftrag: was, gegen wen, und an welchem Tag es ein Ergebnis gibt. */
    public record Job(String kind, String realm, long due, boolean works, int reward) {
        static final Codec<Job> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("kind").forGetter(Job::kind), Codec.STRING.optionalFieldOf("realm", "").forGetter(Job::realm), Codec.LONG.fieldOf("due").forGetter(Job::due),
                Codec.BOOL.optionalFieldOf("works", true).forGetter(Job::works), Codec.INT.optionalFieldOf("reward", 0).forGetter(Job::reward)).apply(i, Job::new));
    }

    static final Codec<Guild> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.optionalFieldOf("state", THIEVES).forGetter(g -> g.state), Codec.LONG.optionalFieldOf("next", 0L).forGetter(g -> g.next),
            Codec.INT.optionalFieldOf("mercy", 0).forGetter(g -> g.mercy), BlockPos.CODEC.optionalFieldOf("nest").forGetter(g -> Optional.ofNullable(g.nest)),
            Codec.BOOL.optionalFieldOf("built", false).forGetter(g -> g.built), ItemStack.CODEC.listOf().optionalFieldOf("hoard", List.of()).forGetter(g -> List.copyOf(g.hoard)),
            Job.CODEC.optionalFieldOf("job").forGetter(g -> Optional.ofNullable(g.job)), Codec.STRING.listOf().optionalFieldOf("gates", List.of()).forGetter(g -> List.copyOf(g.gates)),
            Codec.INT.optionalFieldOf("raids", 0).forGetter(g -> g.raids)
    ).apply(i, Guild::new));

    int state = THIEVES;
    /** Der früheste Tag, an dem sie wieder kommen (oder, wenn er sie vertrieben hat, an dem sie zurück sind). */
    long next;
    /** So oft ließ er einen laufen. */
    int mercy;
    /** Der oberste Erdblock unter dem Baum ({@code null}: noch keins gesucht). */
    @org.jspecify.annotations.Nullable BlockPos nest;
    boolean built;
    /** Was sie ihm gestohlen haben und was noch nicht in der Truhe im Nest liegt. */
    final List<ItemStack> hoard = new ArrayList<>();
    @org.jspecify.annotations.Nullable Job job;
    /** Bei diesen Reichen steht einer bereit, der bei der nächsten Belagerung das Tor öffnet. */
    final List<String> gates = new ArrayList<>();
    /** So oft waren sie schon da. */
    int raids;

    Guild() {}

    private Guild(int state, long next, int mercy, Optional<BlockPos> nest, boolean built, List<ItemStack> hoard, Optional<Job> job, List<String> gates, int raids) {
        this.state = state;
        this.next = next;
        this.mercy = mercy;
        this.nest = nest.orElse(null);
        this.built = built;
        hoard.forEach(stack -> this.hoard.add(stack.copy()));
        this.job = job.orElse(null);
        this.gates.addAll(gates);
        this.raids = raids;
    }

    public int state() {
        return this.state;
    }

    public @org.jspecify.annotations.Nullable BlockPos nest() {
        return this.nest;
    }

    public List<ItemStack> hoard() {
        return this.hoard;
    }

    public @org.jspecify.annotations.Nullable Job job() {
        return this.job;
    }

    /** Was sich die Welt über alle merkt (an der Oberwelt). */
    public static final class Book {
        public static final Codec<Book> CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, Guild.CODEC).xmap(Book::new, book -> Map.copyOf(book.guilds));

        final Map<UUID, Guild> guilds = new HashMap<>();

        public Book() {}

        private Book(Map<UUID, Guild> guilds) {
            this.guilds.putAll(guilds);
        }
    }

    public static Book book(MinecraftServer server) {
        return server.overworld().getData(MagpieGuild.BOOK);
    }

    static void save(MinecraftServer server) {
        server.overworld().setData(MagpieGuild.BOOK, book(server));
    }

    /** Wie sie zu diesem Spieler steht. */
    public static Guild of(MinecraftServer server, UUID player) {
        return book(server).guilds.computeIfAbsent(player, id -> new Guild());
    }
}
