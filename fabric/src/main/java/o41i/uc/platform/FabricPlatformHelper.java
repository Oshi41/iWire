package o41i.uc.platform;

import net.fabricmc.fabric.api.event.registry.FabricRegistryBuilder;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import o41i.uc.api.capability.IStorageCap;
import o41i.uc.capability.FabricFluidCap;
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
    public IStorageCap<Fluid> getFluidCap(Level level, BlockPos pos) {
        for (Direction side : Direction.values()) {
            var storage = FluidStorage.SIDED.find(level, pos, side);
            if (storage != null) {
                return new FabricFluidCap(storage);
            }
        }

        return null;
    }

    @Override
    public IStorageCap<Long> getEnergyCap(Level level, BlockPos pos) {
        return null;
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
