package o41i.uc;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.server.level.ServerLevel;
import o41i.uc.api.block.MultipartConduitBlock;

public class UniversalConduit implements ModInitializer {
    @Override public void onInitialize() {
        CommonClass.init();
        PlayerBlockBreakEvents.BEFORE.register((world, player, pos, state, entity) ->
                !(world instanceof ServerLevel server) || !MultipartConduitBlock.interceptBreak(server, pos, player));
    }
}
