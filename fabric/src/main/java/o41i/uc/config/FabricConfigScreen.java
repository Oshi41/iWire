package o41i.uc.config;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;
import net.fabricmc.loader.api.FabricLoader;
import o41i.uc.Constants;
import o41i.uc.api.network.NetworkSettings;
import o41i.uc.api.network.NetworkSettingsScreen;
import o41i.uc.platform.Services;

public final class FabricConfigScreen implements ModMenuApi {
    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return parent -> {
            NetworkSettings settings=Services.PLATFORM.getNetworkSettings();
            var file=FabricLoader.getInstance().getConfigDir()
                    .resolve("universal_conduits-network.properties");
            return new NetworkSettingsScreen(parent,settings,()->{
                try{NetworkSettings.save(file,settings);}
                catch(Exception e){Constants.LOG.error("Could not save Universal Conduits network configuration",e);}
            });
        };
    }
}
