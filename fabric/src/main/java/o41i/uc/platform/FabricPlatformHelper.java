package o41i.uc.platform;

import net.fabricmc.fabric.api.event.registry.FabricRegistryBuilder;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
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
import o41i.uc.Constants;
import o41i.uc.capability.FabricFluidCap;
import o41i.uc.capability.FabricItemCap;
import o41i.uc.platform.services.IPlatformHelper;

import java.util.function.Supplier;

public class FabricPlatformHelper extends IPlatformHelper {
    private NetworkSettings networkSettings;
    private java.nio.file.Path networkSettingsFile;

    @Override
    public NetworkSettings getNetworkSettings() {
        if(networkSettings!=null)return networkSettings;
        try {
            networkSettingsFile=FabricLoader.getInstance().getConfigDir()
                    .resolve("universal_conduits-network.properties");
            networkSettings=NetworkSettings.load(networkSettingsFile);
            return networkSettings;
        } catch (Exception e) {
            Constants.LOG.error("Invalid Universal Conduits network configuration; using defaults",e);
            return NetworkSettings.defaults();
        }
    }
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
    public IStorageCap<Fluid> getFluidCap(Level level, BlockPos pos, Direction side) {
        var storage = FluidStorage.SIDED.find(level, pos, side);
        return storage == null ? null : new FabricFluidCap(storage);
    }

    @Override
    public IStorageCap<Long> getEnergyCap(Level level, BlockPos pos, Direction side) {
        return null;
    }

    @Override
    public IStorageCap<ItemStack> getItemCap(Level level, BlockPos pos, Direction side) {
        var storage = ItemStorage.SIDED.find(level, pos, side);
        return storage == null ? null : new FabricItemCap(storage);
    }

    @Override
    public CreativeModeTab.Builder creativeTabBuilder() {
        return FabricItemGroup.builder();
    }

    @Override
    protected <T> Registry<T> createRegistry(ResourceKey<Registry<T>> id) {
        return FabricRegistryBuilder.createSimple(id).buildAndRegister();
    }

    @Override
    @SuppressWarnings("unchecked")
    protected <T, V extends T> Holder<T> registerVanilla(ResourceKey<Registry<T>> regKey,
                                                        ResourceLocation id, Supplier<V> factory) {
        Registry<T> registry = (Registry<T>) BuiltInRegistries.REGISTRY.get(regKey.location());
        if (registry == null) {
            throw new IllegalStateException("Unknown registry: " + regKey.location());
        }
        return Registry.registerForHolder(registry, id, factory.get());
    }
}
