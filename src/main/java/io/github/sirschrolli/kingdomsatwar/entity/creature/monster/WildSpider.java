package io.github.sirschrolli.kingdomsatwar.entity.creature.monster;

import io.github.sirschrolli.kingdomsatwar.entity.creature.farm.FarmAnimals;
import io.github.sirschrolli.kingdomsatwar.entity.creature.spider.CrawlingSpider;
import io.github.sirschrolli.kingdomsatwar.entity.creature.spider.SpiderKind;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/**
 * Spinne (statt Vanilla-Spinne): dunkelbraune, behaarte Waldspinne, sandfarbene Wüstenspinne, schwarz-rote
 * Dschungelspinne oder weißgraue Schneespinne – klettert, springt an und trägt manchmal ein Gerippe als Reiter.
 */
public class WildSpider extends CrawlingSpider implements Monsters.Varied {
    private static final EntityDataAccessor<Integer> DATA_LOOK = SynchedEntityData.defineId(WildSpider.class, EntityDataSerializers.INT);

    /**
     * Zehn Arten (seit 2.0), jede mit eigenem Körper: Wolfsspinne, Vogelspinne, Springspinne, Schneespinne, Jagdspinne, Wespenspinne, Krabbenspinne, Weberknecht,
     * unter Tage die Schwarze Witwe und ganz unten die Geißelspinne. (Nur anhängen: Gespeichert wird der Name, übertragen die Nummer.)
     */
    public enum Look implements FarmAnimals.Breed {
        WALD, WUESTE, DSCHUNGEL, SCHNEE, SUMPF, WIESE, BLUETE, DUNKEL, WITWE, TIEFE;

        public SpiderKind kind() {
            return SpiderKind.valueOf(this.name());
        }
    }

    public WildSpider(EntityType<? extends WildSpider> type, Level level) {
        super(type, level);
        this.suit();
    }

    @Override
    public SpiderKind kind() {
        return this.getLook().kind();
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> data) {
        super.onSyncedDataUpdated(data);
        if (DATA_LOOK.equals(data)) {
            this.refreshDimensions();
        }
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_LOOK, 0);
    }

    public Look getLook() {
        return FarmAnimals.byId(Look.values(), this.entityData.get(DATA_LOOK));
    }

    public void setLook(Look look) {
        this.entityData.set(DATA_LOOK, look.ordinal());
        this.suit();
        this.retrain();
    }

    @Override
    public void chooseLook(ServerLevelAccessor level, BlockPos pos) {
        this.setLook(Monsters.underground(level, pos) ? pos.getY() < 0 ? Look.TIEFE : Look.WITWE : lookFor(level.getBiome(pos)));
    }

    /** Welche Art über Tage hier zu Hause ist. */
    public static Look lookFor(net.minecraft.core.Holder<net.minecraft.world.level.biome.Biome> biome) {
        return Monsters.snowy(biome) ? Look.SCHNEE
                : Monsters.dry(biome) ? Look.WUESTE
                : Monsters.jungle(biome) ? Look.DSCHUNGEL
                : Monsters.wet(biome) ? Look.SUMPF
                : Monsters.blooming(biome) ? Look.BLUETE
                : Monsters.dark(biome) ? Look.DUNKEL
                : Monsters.open(biome) ? Look.WIESE
                : Look.WALD;
    }

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason,
            @Nullable SpawnGroupData groupData) {
        this.chooseLook(level, this.blockPosition());
        this.setHealth(this.getMaxHealth());
        // (oft sitzt sie schon in ihrer Röhre oder zwischen den Blumen, wenn man sie findet)
        this.lurks = (reason == EntitySpawnReason.NATURAL || reason == EntitySpawnReason.CHUNK_GENERATION) && this.random.nextFloat() < 0.7f;
        return super.finalizeSpawn(level, difficulty, reason, groupData);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putString("Look", this.getLook().id());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        // (die Grundwerte aus dem Spielstand können noch die von vor 2.0 sein: setLook gibt ihr die ihrer Art)
        this.setLook(FarmAnimals.byName(Look.values(), input.getStringOr("Look", "wald"), Look.WALD));
    }

    @Override
    protected Component getTypeName() {
        return Monsters.typeName(this.getType(), this.getLook());
    }
}
