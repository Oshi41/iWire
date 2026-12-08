package o41i.uc.platform.services;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import o41i.uc.api.capability.IStorageCap;
import o41i.uc.api.network.NetworkSettings;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;

public abstract class IPlatformHelper {
    private final Map<ResourceKey<?>, Registry<?>> ownRegistries = new HashMap<>();

    //region Public Abstract
    public abstract String platform();

    public abstract boolean isModLoaded(String modID);

    public abstract boolean isDevEnvironment();

    public abstract IStorageCap<Fluid> getFluidCap(Level level, BlockPos pos, Direction side);
    public abstract IStorageCap<Long> getEnergyCap(Level level, BlockPos pos, Direction side);
    public abstract IStorageCap<ItemStack> getItemCap(Level level, BlockPos pos, Direction side);
    public abstract CreativeModeTab.Builder creativeTabBuilder();
    public abstract NetworkSettings getNetworkSettings();

    //endregion

    //region protected abstract

    protected abstract <T> Registry<T> createRegistry(ResourceKey<Registry<T>> id);

    protected abstract <T, V extends T> Holder<T> registerVanilla(
            ResourceKey<Registry<T>> registry,
            ResourceLocation id,
            Supplier<V> factory);

    //endregion


    public <T> Registry<T> getRegistry(ResourceKey<Registry<T>> id) {
        if (this.ownRegistries.containsKey(id)) {
            return (Registry<T>) this.ownRegistries.get(id);
        }

        var result = this.createRegistry(id);
        ownRegistries.put(id, result);
        return result;
    }

    public <T> Holder<T> register(
            ResourceKey<Registry<T>> registry,
            ResourceLocation id,
            Supplier<T> factory) {

        var registration = (Registry<T>) this.ownRegistries.get(registry);
        if (registration != null) {
            return Registry.registerForHolder(registration, id, factory.get());
        }

        registration = (Registry<T>) BuiltInRegistries.REGISTRY.get(registry.location());
        if (registration != null) {

            return this.registerVanilla(registry, id, factory);
        }

        return null;
    }
}
