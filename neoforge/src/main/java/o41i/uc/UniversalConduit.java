package o41i.uc;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import o41i.uc.api.block.MultipartConduitBlock;
import o41i.uc.api.network.NetworkChunkEvents;
import o41i.uc.platform.Services;
import o41i.uc.config.NeoForgeNetworkConfig;
import o41i.uc.api.network.NetworkSettingsScreen;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

@Mod(Constants.MOD_ID)
public class UniversalConduit {
    public UniversalConduit(IEventBus eventBus, ModContainer modContainer) {
        CommonClass.init();
        modContainer.registerConfig(ModConfig.Type.COMMON,NeoForgeNetworkConfig.SPEC,
                "universal_conduits-network.toml");
        modContainer.registerExtensionPoint(IConfigScreenFactory.class,
                new IConfigScreenFactory() {
                    @Override
                    public Screen createScreen(Minecraft minecraft,Screen parent) {
                        return new NetworkSettingsScreen(parent,NeoForgeNetworkConfig.INSTANCE,()->{});
                    }
                });
        eventBus.register(Services.PLATFORM);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, this::onBreak);
        NeoForge.EVENT_BUS.addListener(this::onChunkLoad);
        NeoForge.EVENT_BUS.addListener(this::onChunkUnload);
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
