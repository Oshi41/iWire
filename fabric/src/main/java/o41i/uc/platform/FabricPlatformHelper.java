package o41i.uc.platform;

import net.fabricmc.fabric.api.event.registry.FabricRegistryBuilder;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import o41i.uc.Constants;
import o41i.uc.platform.services.IPlatformHelper;
import net.fabricmc.loader.api.FabricLoader;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;

public class FabricPlatformHelper extends IPlatformHelper {
    @Override
    protected <T> Registry<T> createRegistryInner(ResourceKey<Registry<T>> id) {
        return FabricRegistryBuilder.createSimple(id).buildAndRegister();
    }
    @Override
    public String getPlatformName() {
        return "Fabric";
    }

    @Override
    public boolean isModLoaded(String modId) {
        return FabricLoader.getInstance().isModLoaded(modId);
    }

    @Override
    public boolean isDevelopmentEnvironment() {
        return FabricLoader.getInstance().isDevelopmentEnvironment();
    }
}
