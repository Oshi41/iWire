package o41i.uc;

import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import o41i.uc.api.block.MultipartConduitBlock;
import o41i.uc.platform.Services;

@Mod(Constants.MOD_ID)
public class UniversalConduit {
    public UniversalConduit(IEventBus eventBus) {
        CommonClass.init();
        eventBus.register(Services.PLATFORM);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, this::onBreak);
    }

    private void onBreak(BlockEvent.BreakEvent event) {
        if (!event.isCanceled() && event.getLevel() instanceof ServerLevel level
                && MultipartConduitBlock.interceptBreak(level, event.getPos(), event.getPlayer())) {
            event.setCanceled(true);
        }
    }
}
