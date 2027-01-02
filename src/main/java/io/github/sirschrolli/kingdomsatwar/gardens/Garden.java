package io.github.sirschrolli.kingdomsatwar.gardens;

import io.github.sirschrolli.kingdomsatwar.advancement.Achievements;
import io.github.sirschrolli.kingdomsatwar.architect.WonderSite;
import io.github.sirschrolli.kingdomsatwar.economy.Reputation;
import io.github.sirschrolli.kingdomsatwar.economy.town.Town;
import io.github.sirschrolli.kingdomsatwar.registry.HangingGardens;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Die Hängenden Gärten, solange jemand in der Nähe ist (seit 2.0): die Gärtnerin und was sie gerade tut, der Schwarm der Falter, der Blütenduft. Was in den Beeten wächst, steht im
 * {@link GardenBook}.
 */
public final class Garden {
    /** So lange (Ticks) duftet man noch, wenn man geht: je nachdem, wie viele Blumen blühen. */
    private static final int[] SCENT = {0, 1_200, 3_600, 7_200, 12_000, 18_000};
    /** Wer ihr etwas Neues mitbringt, den spricht sie von sich aus an; danach lässt sie ihn eine Weile in Ruhe (Ticks). */
    private static final int GREETS_AGAIN = 2_400;
    /** So lange braucht sie für eine Pflanze. */
    private static final int PER_PLANT = 28;
    private static final int POURS = 150;
    private static final int SMELLS = 72;

    final UUID id;
    final ServerLevel level;
    final Town.Building building;
    final WonderSite site;
    private final RandomSource random = RandomSource.create();
    private final Deque<Gift> gifts = new ArrayDeque<>();
    private final Map<UUID, Long> greeted = new HashMap<>();
    private @Nullable GardenerEntity gardener;
    private @Nullable ButterfliesEntity flock;
    private @Nullable Task task;
    private int talking;
    int lonely;

    /** Eine Blume, die sie noch einsetzen muss. */
    private record Gift(Bloom bloom, GardenBook.Giver giver) {}

    /** Etwas, das sie gerade tut; {@code true}: Sie ist fertig. */
    private interface Task {
        boolean tick(GardenerEntity who);
    }

    Garden(UUID id, ServerLevel level, Town.Building building) {
        this.id = id;
        this.level = level;
        this.building = building;
        this.site = new WonderSite(building);
    }

    // =====================================================================================
    // Jeden Augenblick
    // =====================================================================================

    void tick() {
        long now = this.level.getGameTime();
        if (now % 20L == 0L || this.flock == null) {
            this.furnish();
        }
        if (now % 40L == 0L) {
            this.scent();
        }
        if (now % 30L == 0L) {
            this.mend();
        }
        GardenerEntity who = this.gardener;
        if (who == null || who.isRemoved()) {
            return;
        }
        if (this.talking > 0 && !(this.task instanceof Planting)) {
            this.talking--;
            return;
        }
        if (this.task == null) {
            this.task = this.next(who);
        }
        if (this.task.tick(who)) {
            this.task = null;
            who.face(null);
            who.pose(null);
        }
    }

    private void furnish() {
        if (gone(this.flock)) {
            this.flock = ButterfliesEntity.gather(this.level, this.site.block(0, 0, 0), this.building.rotation());
        }
        this.flock.bloom(GardenBook.of(this.level.getServer()).mask(this.id));
        if (gone(this.gardener)) {
            this.task = null;
            this.gardener = GardenerEntity.call(this.level, this.id, this.site.at(this.night() ? GardenPlan.REST : GardenPlan.HOME), this.site.yaw(180.0f));
        }
    }

    private static boolean gone(@Nullable Entity entity) {
        return entity == null || entity.isRemoved();
    }

    void close() {
        for (Gift gift : this.gifts) {
            this.plantAll(gift.bloom);                                                         // (was man ihr schon gegeben hat, geht nicht verloren)
        }
        this.gifts.clear();
        for (Entity entity : new Entity[] {this.gardener, this.flock}) {
            if (entity != null) {
                entity.discard();
            }
        }
    }

    boolean night() {
        long time = Math.floorMod(this.level.getOverworldClockTime(), 24_000L);
        return time > 13_200L && time < 23_200L;
    }

    public boolean around(Entity who) {
        return who.level() == this.level && GardenPlan.inside(this.site.from(who.position()));
    }

    public @Nullable GardenerEntity gardener() {
        return this.gardener;
    }

    public int count() {
        return GardenBook.of(this.level.getServer()).count(this.id);
    }

    /** Ist diese Blume schon da (oder gerade unterwegs ins Beet)? */
    boolean has(Bloom bloom) {
        return GardenBook.of(this.level.getServer()).grown(this.id).containsKey(bloom) || this.gifts.stream().anyMatch(g -> g.bloom == bloom);
    }

    /** Die seltenen Blumen, die dieser Spieler dabeihat und die hier noch fehlen. */
    List<Bloom> news(ServerPlayer player) {
        List<Bloom> out = new ArrayList<>();
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            Bloom bloom = Bloom.of(player.getInventory().getItem(i));
            if (bloom != null && !out.contains(bloom) && !this.has(bloom)) {
                out.add(bloom);
            }
        }
        out.sort(null);
        return out;
    }

    // =====================================================================================
    // Die Gärtnerin
    // =====================================================================================

    /** Sie spricht gerade mit jemandem: So lange lässt sie alles liegen. */
    void talks(ServerPlayer player, int ticks) {
        this.talking = ticks;
        if (this.gardener != null && !(this.task instanceof Planting)) {
            this.gardener.halt();
            this.task = null;
            this.gardener.pose(null);
            this.gardener.face(player.position());
        }
    }

    /** Das Gespräch ist zu Ende: Gleich macht sie weiter. */
    void hush() {
        this.talking = Math.min(this.talking, 12);
    }

    /** Hat sie gerade die Hände in der Erde? */
    boolean busy() {
        return this.task instanceof Planting;
    }

    private Task next(GardenerEntity who) {
        if (!this.gifts.isEmpty()) {
            return new Planting(this.gifts.peek());
        }
        if (this.night()) {
            return new Resting();
        }
        ServerPlayer guest = this.guest(who);
        if (guest != null) {
            this.greeted.put(guest.getUUID(), this.level.getGameTime());
            return new Meeting(guest);
        }
        List<Bloom> grown = List.copyOf(GardenBook.of(this.level.getServer()).grown(this.id).keySet());
        int dice = this.random.nextInt(10);
        if (grown.isEmpty() || dice == 0) {
            return dice % 2 == 0 ? new Standing(this.site.at(GardenPlan.HOME), 260 + this.random.nextInt(200)) : new Tending(this.random.nextInt(4), false);
        }
        // (am liebsten geht sie zu einem Beet, das nicht weit weg ist)
        Bloom best = grown.get(this.random.nextInt(grown.size()));
        for (int i = 0; i < 2; i++) {
            Bloom other = grown.get(this.random.nextInt(grown.size()));
            if (this.far(who, other) < this.far(who, best)) {
                best = other;
            }
        }
        return new Tending(best.ordinal(), dice > 6);
    }

    private double far(GardenerEntity who, Bloom bloom) {
        return this.site.at(GardenPlan.beds().get(bloom.ordinal()).stand()).distanceToSqr(who.position());
    }

    /** Jemand mit einer Blume, die ihr noch fehlt. */
    private @Nullable ServerPlayer guest(GardenerEntity who) {
        for (ServerPlayer player : this.level.players()) {
            if (!player.isSpectator() && this.around(player) && player.distanceToSqr(who) < 30.0 * 30.0
                    && this.level.getGameTime() - this.greeted.getOrDefault(player.getUUID(), -100_000L) > GREETS_AGAIN && !this.news(player).isEmpty()) {
                return player;
            }
        }
        return null;
    }

    /** Sie steht irgendwo, die Kanne oder den Korb in der Hand. */
    private final class Standing implements Task {
        private final Vec3 at;
        private int left;
        private boolean there;

        Standing(Vec3 at, int ticks) {
            this.at = at;
            this.left = ticks;
        }

        @Override
        public boolean tick(GardenerEntity who) {
            if (!this.there) {
                if (this.left > 0 && who.arrived() && who.position().distanceToSqr(this.at) > 0.5) {
                    who.hold(Garden.this.random.nextBoolean() ? GardenerEntity.Tool.BASKET : GardenerEntity.Tool.CAN);
                    who.go(this.at);
                }
                this.there = who.arrived();
                return false;
            }
            if (this.left == 200) {
                who.face(null);
            }
            return --this.left <= 0 || !Garden.this.gifts.isEmpty() || this.left % 40 == 0 && Garden.this.guest(who) != null;
        }
    }

    /** Sie geht zu einem Beet und gießt es; manchmal beugt sie sich danach noch hinunter und riecht an den Blüten. */
    private final class Tending implements Task {
        private final GardenPlan.Bed bed;
        private final boolean smells;
        private int step = -1;

        Tending(int bed, boolean smells) {
            this.bed = GardenPlan.beds().get(bed);
            this.smells = smells;
        }

        @Override
        public boolean tick(GardenerEntity who) {
            if (this.step < 0) {
                who.hold(GardenerEntity.Tool.CAN);
                who.go(Garden.this.site.at(this.bed.stand()));
                this.step = 0;
                return false;
            }
            if (!who.arrived()) {
                return false;
            }
            this.step++;
            who.face(Garden.this.site.at(this.bed.middle()));
            if (this.step == 14) {
                who.pose(GardenerEntity.WATERS);
            }
            if (this.step >= 20 && this.step < 14 + POURS && (this.step - 20) % 44 == 0) {
                Garden.this.pour(who);
            }
            if (this.step == 14 + POURS) {
                who.pose(null);
                if (!this.smells) {
                    return true;
                }
                who.hold(GardenerEntity.Tool.NONE);
            }
            if (this.step == 26 + POURS) {
                who.act("riecht");
            }
            return this.step > 30 + POURS + SMELLS;
        }
    }

    private void pour(GardenerEntity who) {
        this.level.playSound(null, who.getX(), who.getY() + 0.6, who.getZ(), HangingGardens.POUR.get(), SoundSource.NEUTRAL, 0.55f, 0.95f + this.random.nextFloat() * 0.12f);
    }

    /** Nachts sitzt sie auf dem Platz vor der Treppe und sieht den Glühwürmchen zu. */
    private final class Resting implements Task {
        private boolean sits;

        @Override
        public boolean tick(GardenerEntity who) {
            if (!Garden.this.gifts.isEmpty() || !Garden.this.night()) {
                return true;
            }
            Vec3 at = Garden.this.site.at(GardenPlan.REST);
            if (who.arrived() && who.position().distanceToSqr(at) > 0.5) {
                this.sits = false;
                who.hold(GardenerEntity.Tool.BASKET);
                who.go(at);
            } else if (who.arrived() && !this.sits) {
                this.sits = true;
                who.hold(GardenerEntity.Tool.NONE);
                who.face(Garden.this.site.at(new Vec3(0.0, 0.0, 0.0)));
                who.pose(GardenerEntity.SITS);
            }
            return false;
        }
    }

    /** Jemand hat eine Blume dabei, die sie nicht kennt: Sie läuft ihm entgegen und winkt. */
    private final class Meeting implements Task {
        private final ServerPlayer guest;
        private int left = 400;
        private boolean waved;

        Meeting(ServerPlayer guest) {
            this.guest = guest;
        }

        @Override
        public boolean tick(GardenerEntity who) {
            if (--this.left <= 0 || this.guest.isRemoved() || !Garden.this.around(this.guest) || !Garden.this.gifts.isEmpty()) {
                who.halt();
                return true;
            }
            double far = who.distanceToSqr(this.guest);
            if (far > 3.2 * 3.2 && !this.waved) {
                if (this.left % 20 == 0 || who.arrived()) {
                    Vec3 away = who.position().subtract(this.guest.position()).multiply(1.0, 0.0, 1.0);
                    Vec3 to = this.guest.position().add(away.lengthSqr() < 0.01 ? Vec3.ZERO : away.normalize().scale(1.8));
                    who.hold(GardenerEntity.Tool.BASKET);
                    who.go(to);
                }
                return false;
            }
            who.halt();
            who.face(this.guest.position());
            if (!this.waved) {
                this.waved = true;
                who.act("winkt");
                this.left = 220;
                this.guest.sendOverlayMessage(Component.translatable("gardens.kingdomsatwar.curious"));
            }
            return far > 9.0 * 9.0;
        }
    }

    /** Sie setzt eine neue Blume ein: kniet sich hin, sechsmal gräbt sie ein Loch, dann gießt sie an und riecht daran. */
    private final class Planting implements Task {
        private final Gift gift;
        private final GardenPlan.Bed bed;
        private final List<BlockPos> cells;
        private int step = -1;

        Planting(Gift gift) {
            this.gift = gift;
            this.bed = GardenPlan.beds().get(gift.bloom.ordinal());
            this.cells = this.bed.cells();
        }

        @Override
        public boolean tick(GardenerEntity who) {
            if (this.step < 0) {
                who.hold(GardenerEntity.Tool.BASKET);
                who.go(Garden.this.site.at(this.bed.stand()));
                this.step = 0;
                return false;
            }
            if (!who.arrived()) {
                return false;
            }
            this.step++;
            who.face(Garden.this.site.at(this.bed.middle()));
            int kneels = 16;
            int done = kneels + 14 + this.cells.size() * PER_PLANT;
            if (this.step == kneels) {
                who.hold(GardenerEntity.Tool.NONE);
                who.pose(GardenerEntity.PLANTS);
            } else if (this.step > kneels + 14 && this.step < done && (this.step - kneels - 14) % PER_PLANT == 0 || this.step == done) {
                int number = (this.step - kneels - 14) / PER_PLANT - 1;
                if (number < this.cells.size()) {
                    Garden.this.plant(this.gift.bloom, this.cells.get(number), true);
                }
            }
            if (this.step == done + 12) {
                who.hold(GardenerEntity.Tool.CAN);
                who.pose(GardenerEntity.WATERS);
                Garden.this.pour(who);
            }
            if (this.step == done + 56) {
                Garden.this.pour(who);
            }
            if (this.step == done + 96) {
                who.pose(null);
                who.hold(GardenerEntity.Tool.NONE);
                Garden.this.bloomed(this.gift);
            }
            if (this.step == done + 108) {
                who.act("riecht");
            }
            return this.step > done + 112 + SMELLS;
        }
    }

    // =====================================================================================
    // Die Beete
    // =====================================================================================

    /** Jemand bringt ihr eine seltene Blume. */
    void receive(ServerPlayer player, Bloom bloom) {
        if (!this.has(bloom)) {
            this.gifts.add(new Gift(bloom, new GardenBook.Giver(player.getUUID(), player.getGameProfile().name())));
            if (!(this.task instanceof Planting)) {
                this.task = null;
            }
        }
    }

    /** Setzt eine Pflanze an diese Stelle der Zeichnung. */
    private void plant(Bloom bloom, BlockPos cell, boolean shown) {
        BlockPos pos = this.site.block(cell.getX(), cell.getY(), cell.getZ());
        int flags = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
        if (!this.level.getBlockState(pos.below()).is(bloom.soil().getBlock())) {
            this.level.setBlock(pos.below(), bloom.soil(), flags);
        }
        BlockState flower = bloom.block().defaultBlockState();
        if (bloom.tall()) {
            this.level.setBlock(pos, flower.setValue(DoublePlantBlock.HALF, DoubleBlockHalf.LOWER), flags);
            this.level.setBlock(pos.above(), flower.setValue(DoublePlantBlock.HALF, DoubleBlockHalf.UPPER), flags);
        } else {
            this.level.setBlock(pos, flower, flags);
        }
        if (shown) {
            this.level.playSound(null, pos, SoundEvents.ROOTED_DIRT_PLACE, SoundSource.BLOCKS, 0.8f, 1.1f + this.random.nextFloat() * 0.2f);
            this.level.playSound(null, pos, SoundEvents.AZALEA_LEAVES_PLACE, SoundSource.BLOCKS, 0.7f, 1.2f);
            this.level.sendParticles(ColorParticleOption.create(ParticleTypes.TINTED_LEAVES, 0xFF000000 | bloom.color), pos.getX() + 0.5, pos.getY() + 0.7, pos.getZ() + 0.5, 5, 0.25, 0.2, 0.25, 0.02);
        }
    }

    private void plantAll(Bloom bloom) {
        for (BlockPos cell : GardenPlan.beds().get(bloom.ordinal()).cells()) {
            this.plant(bloom, cell, false);
        }
    }

    /** Die Blume ist angewachsen: Alle, die da sind, sehen es. */
    private void bloomed(Gift gift) {
        this.gifts.remove(gift);
        GardenBook book = GardenBook.of(this.level.getServer());
        book.grow(this.level.getServer(), this.id, gift.bloom, gift.giver);
        int count = book.count(this.id);
        Vec3 at = this.site.at(GardenPlan.beds().get(gift.bloom.ordinal()).middle());
        this.level.playSound(null, at.x, at.y + 0.5, at.z, HangingGardens.BLOOMED.get(), SoundSource.NEUTRAL, 1.0f, 1.0f);
        this.level.sendParticles(ColorParticleOption.create(ParticleTypes.TINTED_LEAVES, 0xFF000000 | gift.bloom.color), at.x, at.y + 1.0, at.z, 40, 1.1, 0.5, 1.1, 0.05);

        if (this.flock != null) {
            this.flock.bloom(book.mask(this.id));
        }
        for (ServerPlayer player : this.level.players()) {
            if (this.around(player)) {
                player.sendOverlayMessage(Component.translatable("gardens.kingdomsatwar.bloomed", gift.bloom.block().getName(), count, Bloom.ALL.size()));
            }
        }
        ServerPlayer giver = this.level.getServer().getPlayerList().getPlayer(gift.giver.id());
        if (giver != null) {
            Reputation.add(giver, 4);
            Achievements.grant(giver, "kingdoms/garden_first");
            if (count >= 10) {
                Achievements.grant(giver, "kingdoms/garden_half");
            }
        }
        if (count >= Bloom.ALL.size()) {
            for (ServerPlayer player : this.level.players()) {
                if (this.around(player) && this.gave(player.getUUID())) {
                    Achievements.grant(player, "kingdoms/garden_full");
                }
            }
        }
    }

    /** Hat er selbst etwas beigetragen? */
    boolean gave(UUID player) {
        return GardenBook.of(this.level.getServer()).grown(this.id).values().stream().anyMatch(g -> g.id().equals(player));
    }

    /** Was im Herbarium steht, aber nicht mehr im Beet, wächst nach: jedes Mal eine Pflanze. */
    private void mend() {
        for (Bloom bloom : GardenBook.of(this.level.getServer()).grown(this.id).keySet()) {
            for (BlockPos cell : GardenPlan.beds().get(bloom.ordinal()).cells()) {
                BlockPos pos = this.site.block(cell.getX(), cell.getY(), cell.getZ());
                BlockState now = this.level.getBlockState(pos);
                if (!bloom.grows(now) && (now.isAir() || now.canBeReplaced())) {
                    this.plant(bloom, cell, this.level.getGameTime() % 300L < 30L);
                    return;
                }
            }
        }
    }

    // =====================================================================================
    // Der Duft
    // =====================================================================================

    private void scent() {
        int count = this.count();
        int ticks = count == 0 ? 0 : SCENT[Mth.clamp(1 + count / 5, 1, SCENT.length - 1)];
        if (ticks == 0) {
            return;
        }
        for (ServerPlayer player : this.level.players()) {
            if (!player.isSpectator() && this.around(player)) {
                player.addEffect(new MobEffectInstance(HangingGardens.SCENT, ticks, count >= Bloom.ALL.size() ? 1 : 0, true, false, true));
            }
        }
    }

    // =====================================================================================
    // Für Vorführungen, Prüfungen und Befehle
    // =====================================================================================

    /** Sofort alles einpflanzen, was hier genannt ist. */
    void fill(List<Bloom> blooms, GardenBook.Giver giver) {
        GardenBook book = GardenBook.of(this.level.getServer());
        for (Bloom bloom : blooms) {
            this.plantAll(bloom);
            book.grow(this.level.getServer(), this.id, bloom, giver);
        }
        if (this.flock != null) {
            this.flock.bloom(book.mask(this.id));
        }
    }

    /** Alle Beete leer. */
    void clear() {
        GardenBook.of(this.level.getServer()).clear(this.level.getServer(), this.id);
        for (GardenPlan.Bed bed : GardenPlan.beds()) {
            for (BlockPos cell : bed.cells()) {
                BlockPos pos = this.site.block(cell.getX(), cell.getY(), cell.getZ());
                int flags = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
                this.level.setBlock(pos.above(), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), flags);
                this.level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), flags);
                this.level.setBlock(pos.below(), net.minecraft.world.level.block.Blocks.COARSE_DIRT.defaultBlockState(), flags);
            }
        }
        this.gifts.clear();
        this.task = null;
        if (this.flock != null) {
            this.flock.bloom(0);
        }
    }

    boolean planting() {
        return !this.gifts.isEmpty();
    }

    void order(Bloom bloom, boolean smells) {
        this.talking = 0;
        this.task = new Tending(bloom.ordinal(), smells);
    }

    static ItemStack take(ServerPlayer player, Bloom bloom) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (Bloom.of(stack) == bloom) {
                return player.hasInfiniteMaterials() ? stack.copyWithCount(1) : stack.split(1);
            }
        }
        return ItemStack.EMPTY;
    }
}
