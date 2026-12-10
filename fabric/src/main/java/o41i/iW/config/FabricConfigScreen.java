package o41i.iW.config;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;
import net.fabricmc.loader.api.FabricLoader;
import o41i.iW.Constants;
import o41i.iW.api.network.NetworkSettings;
import o41i.iW.api.network.NetworkSettingsScreen;
import o41i.iW.platform.Services;

public final class FabricConfigScreen implements ModMenuApi {
    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return parent -> {
            NetworkSettings settings=Services.PLATFORM.getNetworkSettings();
            var file=FabricLoader.getInstance().getConfigDir()
                    .resolve("iwire-network.properties");
            return new NetworkSettingsScreen(parent,settings,()->{
                try{NetworkSettings.save(file,settings);}
                catch(Exception e){Constants.LOG.error("Could not save Intelligent Wire network configuration",e);}
            });
        };
    }
}
