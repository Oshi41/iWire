package o41i.uc.platform.services;

import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import o41i.uc.Constants;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;

public abstract class IPlatformHelper {
    protected final Map<ResourceKey<? extends Registry<?>>, Registry<?>> registries = new HashMap<>();

    protected abstract <T> Registry<T> createRegistryInner(ResourceKey<Registry<T>> id);

    protected <T> Registry<T> find(ResourceKey<Registry<T>> id) {
        return (Registry<T>) this.registries.get(id);
    }

    public abstract String getPlatformName();

    public abstract boolean isModLoaded(String modId);

    public abstract boolean isDevelopmentEnvironment();
    public <T, V extends T> Holder.Reference<T> register(ResourceKey<Registry<T>> registry, ResourceLocation id, Supplier<V> factory) {
        var reg = this.find(registry);
        if (reg == null) {
            var other =  BuiltInRegistries.REGISTRY.get(registry.registry());
            if (other != null) {
                reg = (Registry<T>) other;
            }
        }

        if (reg == null) {
            Constants.LOG.error("Failed to find registry {}", registry);
            return null;
        }

        return Registry.registerForHolder(reg, id, factory.get());
    }

    public <T> Registry<T> createRegistry(ResourceKey<Registry<T>> id) {
        var existing = this.find(id);

        if (existing == null) {
            existing = this.createRegistryInner(id);
            this.registries.put(id, existing);
            Constants.LOG.info("Created registry {}", id);
        }

        return existing;
    }
}
