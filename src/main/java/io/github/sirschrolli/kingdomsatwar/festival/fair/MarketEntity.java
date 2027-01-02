package io.github.sirschrolli.kingdomsatwar.festival.fair;

import io.github.sirschrolli.kingdomsatwar.festival.Festival;
import io.github.sirschrolli.kingdomsatwar.festival.FestivalEntity;
import io.github.sirschrolli.kingdomsatwar.registry.Fairground;
import io.github.sirschrolli.kingdomsatwar.season.Seasons;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/** Ein Platz am Markttag (seit 2.0): geschmückt wie am Festtag, aber statt Tanz und Feuerwerk gibt es Buden ({@link Market}). */
public class MarketEntity extends FestivalEntity {
    public MarketEntity(EntityType<? extends MarketEntity> type, Level level) {
        super(type, level);
    }

    public static MarketEntity place(ServerLevel level, BlockPos center, String villageName) {
        return settle(new MarketEntity(Fairground.MARKET.get(), level), level, center, Festival.of(Seasons.of(Markets.day(level))), villageName);
    }

    @Override
    public boolean over(ServerLevel level) {
        return !Markets.active(level) || !this.stillToday(level);
    }

    @Override
    protected boolean rockets() {
        return false;
    }
}
