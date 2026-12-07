package o41i.uc;

import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import o41i.uc.api.block.MultipartConduitBlock;
import o41i.uc.platform.Services;

@Mod(Constants.MOD_ID)
public class UniversalConduit {
    public UniversalConduit() {
        CommonClass.init();
        IEventBus eventBus = FMLJavaModLoadingContext.get().getModEventBus();
        eventBus.register(Services.PLATFORM);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, this::onBreak);
    }

    private void onBreak(BlockEvent.BreakEvent event) {
        if (!event.isCanceled() && event.getLevel() instanceof ServerLevel level
                && MultipartConduitBlock.interceptBreak(level, event.getPos(), event.getPlayer())) {
            event.setCanceled(true);
        }
    }
}
