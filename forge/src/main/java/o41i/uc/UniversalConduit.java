package o41i.uc;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.config.ModConfig;
import o41i.uc.config.ForgeNetworkConfig;
import o41i.uc.api.network.NetworkSettingsScreen;
import o41i.uc.api.block.MultipartConduitBlock;
import o41i.uc.api.network.NetworkChunkEvents;
import o41i.uc.platform.Services;

@Mod(Constants.MOD_ID)
public class UniversalConduit {
    public UniversalConduit() {
        CommonClass.init();
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON,ForgeNetworkConfig.SPEC,
                "universal_conduits-network.toml");
        ModLoadingContext.get().registerExtensionPoint(ConfigScreenHandler.ConfigScreenFactory.class,
                ()->new ConfigScreenHandler.ConfigScreenFactory(
                        (minecraft,parent)->new NetworkSettingsScreen(parent,ForgeNetworkConfig.INSTANCE,()->{})));
        IEventBus eventBus = FMLJavaModLoadingContext.get().getModEventBus();
        eventBus.register(Services.PLATFORM);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, this::onBreak);
        MinecraftForge.EVENT_BUS.addListener(this::onChunkLoad);
        MinecraftForge.EVENT_BUS.addListener(this::onChunkUnload);
    }
    private void onChunkLoad(ChunkEvent.Load event) {
        if(event.getLevel() instanceof ServerLevel level && event.getChunk() instanceof LevelChunk chunk)NetworkChunkEvents.loaded(level,chunk);
    }
    private void onChunkUnload(ChunkEvent.Unload event) {
        if(event.getLevel() instanceof ServerLevel level && event.getChunk() instanceof LevelChunk chunk)NetworkChunkEvents.unloaded(level,chunk);
    }
    private void onBreak(BlockEvent.BreakEvent event) {
        if (!event.isCanceled() && event.getLevel() instanceof ServerLevel level
                && MultipartConduitBlock.interceptBreak(level, event.getPos(), event.getPlayer())) {
            event.setCanceled(true);
        }
    }
}
