package o41i.uc.platform;

import net.fabricmc.fabric.api.event.registry.FabricRegistryBuilder;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import o41i.uc.platform.services.IPlatformHelper;
import net.fabricmc.loader.api.FabricLoader;

import java.util.function.Supplier;

public class FabricPlatformHelper extends IPlatformHelper {
    @Override
    public String platform() {
        return "Fabric";
    }

    @Override
    public boolean isModLoaded(String modID) {
        return FabricLoader.getInstance().isModLoaded(modID);
    }

    @Override
    public boolean isDevEnvironment() {
        return FabricLoader.getInstance().isDevelopmentEnvironment();
    }

    @Override
    protected <T> Registry<T> createRegistry(ResourceKey<Registry<T>> id) {
        return FabricRegistryBuilder.createSimple(id).buildAndRegister();
    }

    @Override
    protected <T, V extends T> Holder<T> registerVanilla(ResourceKey<Registry<T>> regKey,
                                                         ResourceLocation id,
                                                         Supplier<V> factory) {
        var registry = BuiltInRegistries.REGISTRY.get(regKey.location());
        if (registry != null) {
            var item = factory.get();
            return Registry.registerForHolder((Registry<T>) registry, id, item);
        }

        return null;
    }
}
