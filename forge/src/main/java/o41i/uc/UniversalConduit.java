package o41i.uc;

import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import o41i.uc.platform.Services;

@Mod(Constants.MOD_ID)
public class UniversalConduit {

    public UniversalConduit() {
        CommonClass.init();

        IEventBus eventBus = FMLJavaModLoadingContext
                .get()
                .getModEventBus();
        eventBus.register(Services.PLATFORM);
    }
}
