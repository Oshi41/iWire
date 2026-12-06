package o41i.uc;


import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import o41i.uc.platform.NeoForgePlatformHelper;
import o41i.uc.platform.Services;

@Mod(Constants.MOD_ID)
public class UniversalConduit {
    public UniversalConduit(IEventBus eventBus) {
        CommonClass.init();
        eventBus.register(Services.PLATFORM);
    }
}
