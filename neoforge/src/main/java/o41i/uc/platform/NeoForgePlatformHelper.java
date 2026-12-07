package o41i.uc.platform;

import com.mojang.serialization.Lifecycle;
import net.minecraft.core.*;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.Container;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.RegisterEvent;
import o41i.uc.api.capability.IStorageCap;
import o41i.uc.platform.services.IPlatformHelper;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLLoader;
import o41i.uc.registry.ForgeEnergyCap;
import o41i.uc.registry.ForgeFluidCap;
import o41i.uc.registry.ForgeItemCap;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;

public class NeoForgePlatformHelper extends IPlatformHelper {
    private final List<Function<RegisterEvent, Boolean>> handlers = new ArrayList<>();

    @Override
    public String platform() { return "NeoForge"; }

    @Override
    public boolean isModLoaded(String modID) { return ModList.get().isLoaded(modID); }

    @Override
    public boolean isDevEnvironment() { return !FMLLoader.isProduction(); }

    @Override
    public IStorageCap<Fluid> getFluidCap(Level level, BlockPos pos, Direction side) {
        var blockCap = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, side);
        if (blockCap != null) return new ForgeFluidCap(blockCap);
        for (Entity entity : level.getEntities((Entity) null, new AABB(pos), EntitySelector.ENTITY_STILL_ALIVE)) {
            var cap = entity.getCapability(Capabilities.FluidHandler.ENTITY, side);
            if (cap != null) return new ForgeFluidCap(cap);
        }
        return null;
    }

    @Override
    public IStorageCap<Long> getEnergyCap(Level level, BlockPos pos, Direction side) {
        var blockCap = level.getCapability(Capabilities.EnergyStorage.BLOCK, pos, side);
        if (blockCap != null) return new ForgeEnergyCap(blockCap);
        for (Entity entity : level.getEntities((Entity) null, new AABB(pos), EntitySelector.ENTITY_STILL_ALIVE)) {
            var cap = entity.getCapability(Capabilities.EnergyStorage.ENTITY, side);
            if (cap != null) return new ForgeEnergyCap(cap);
        }
        return null;
    }

    @Override
    public IStorageCap<ItemStack> getItemCap(Level level, BlockPos pos, Direction side) {
        var container = level.getBlockEntity(pos);
        if (container instanceof Container vanilla) {
            return new o41i.uc.api.capability.ItemStorageCap(vanilla, side);
        }
        var handler = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, side);
        if (handler != null) return new ForgeItemCap(handler);
        for (Entity entity : level.getEntities((Entity) null, new AABB(pos), EntitySelector.ENTITY_STILL_ALIVE)) {
            if (entity instanceof Container vanilla) {
                return new o41i.uc.api.capability.ItemStorageCap(vanilla, side);
            }
            var entityHandler = entity.getCapability(Capabilities.ItemHandler.ENTITY);
            if (entityHandler != null) return new ForgeItemCap(entityHandler);
        }
        return null;
    }

    @Override
    public CreativeModeTab.Builder creativeTabBuilder() { return CreativeModeTab.builder(); }

    @Override
    protected <T> Registry<T> createRegistry(ResourceKey<Registry<T>> id) {
        return new MappedRegistry<>(id, Lifecycle.stable());
    }

    @Override
    protected <T, V extends T> Holder<T> registerVanilla(ResourceKey<Registry<T>> registry,
                                                        ResourceLocation id, Supplier<V> factory) {
        DeferredHolder<T, T> deferred = DeferredHolder.create(registry, id);
        this.handlers.add(event -> {
            if (!event.getRegistryKey().equals(registry)) return false;
            event.register(registry, id, factory::get);
            return true;
        });
        return deferred;
    }

    @SubscribeEvent
    public void onRegisterEvent(RegisterEvent event) {
        this.handlers.removeIf(handler -> handler.apply(event));
    }
}
