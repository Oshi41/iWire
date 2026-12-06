package o41i.uc.api.conduit;

import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.entity.BlockEntity;
import o41i.uc.api.filter.IFilter;
import o41i.uc.api.location.ISidedLocation;
import o41i.uc.api.speed.ISpeedUpgrade;

import java.util.List;

public interface IConduitSettings {
    DyeColor channel();
    int priority();
    ISidedLocation<BlockEntity> location();
    ConduitWorkMode workMode();
    RedstoneBehavior redstone();
    List<ISpeedUpgrade> speedUpgrades();
    List<IFilter> filters();
}
