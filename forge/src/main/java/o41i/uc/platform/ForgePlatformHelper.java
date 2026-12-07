package o41i.uc.platform;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Lifecycle;
import net.minecraft.core.*;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistry;
import net.minecraftforge.registries.RegisterEvent;
import net.minecraftforge.registries.RegistryObject;
import o41i.uc.Constants;
import o41i.uc.api.capability.IStorageCap;
import o41i.uc.platform.services.IPlatformHelper;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.loading.FMLLoader;
import o41i.uc.registry.CustomHolder;
import o41i.uc.registry.ForgeEnergyCap;
import o41i.uc.registry.ForgeFluidCap;
import o41i.uc.registry.ForgeItemCap;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Stream;

import static net.minecraftforge.common.capabilities.ForgeCapabilities.FLUID_HANDLER;

public class ForgePlatformHelper extends IPlatformHelper {
    private final List<Function<RegisterEvent, Boolean>> handlers = new ArrayList<>();

    @Override
    public String platform() {
        return "Forge";
    }

    @Override
    public boolean isModLoaded(String modID) {
        return ModList.get().isLoaded(modID);
    }

    @Override
    public boolean isDevEnvironment() {
        return !FMLLoader.isProduction();
    }


    @Override
    public IStorageCap<Fluid> getFluidCap(Level level, BlockPos pos, Direction side) {
        var entity = level.getBlockEntity(pos);
        if (entity != null){
            var cap = entity.getCapability(ForgeCapabilities.FLUID_HANDLER, side).resolve();
            if (cap.isPresent()){
                return new ForgeFluidCap(cap.get());
            }
        }
        for (Entity target : level.getEntities((Entity) null, new AABB(pos), EntitySelector.ENTITY_STILL_ALIVE)) {
            var cap = target.getCapability(ForgeCapabilities.FLUID_HANDLER, side).resolve();
            if (cap.isPresent()) return new ForgeFluidCap(cap.get());
        }

        return null;
    }

    @Override
    public IStorageCap<Long> getEnergyCap(Level level, BlockPos pos, Direction side) {
        var entity = level.getBlockEntity(pos);
        if (entity != null){
            var cap = entity.getCapability(ForgeCapabilities.ENERGY, side).resolve();
            if (cap.isPresent()){
                return new ForgeEnergyCap(cap.get());
            }
        }
        for (Entity target : level.getEntities((Entity) null, new AABB(pos), EntitySelector.ENTITY_STILL_ALIVE)) {
            var cap = target.getCapability(ForgeCapabilities.ENERGY, side).resolve();
            if (cap.isPresent()) return new ForgeEnergyCap(cap.get());
        }

        return null;
    }

    @Override
    public IStorageCap<ItemStack> getItemCap(Level level, BlockPos pos, Direction side) {
        var entity = level.getBlockEntity(pos);
        if (entity instanceof Container container) return new o41i.uc.api.capability.ItemStorageCap(container, side);
        if (entity != null) {
            var cap = entity.getCapability(ForgeCapabilities.ITEM_HANDLER, side).resolve();
            if (cap.isPresent()) return new ForgeItemCap(cap.get());
        }
        for (Entity target : level.getEntities((Entity) null, new AABB(pos), EntitySelector.ENTITY_STILL_ALIVE)) {
            if (target instanceof Container container) return new o41i.uc.api.capability.ItemStorageCap(container, side);
            var cap = target.getCapability(ForgeCapabilities.ITEM_HANDLER, side).resolve();
            if (cap.isPresent()) return new ForgeItemCap(cap.get());
        }
        return null;
    }

    @Override
    public CreativeModeTab.Builder creativeTabBuilder() {
        return CreativeModeTab.builder();
    }

    @Override
    protected <T> Registry<T> createRegistry(ResourceKey<Registry<T>> id) {
        return new MappedRegistry<>(id, Lifecycle.stable());
    }

    @Override
    protected <T, V extends T> Holder<T> registerVanilla(ResourceKey<Registry<T>> registry,
                                                         ResourceLocation id,
                                                         Supplier<V> factory) {
        var holder = new CustomHolder<>(RegistryObject.create(id, registry, Constants.MOD_ID));

        this.handlers.add(e -> {
            if (!e.getRegistryKey().equals(registry))
                return false;

            e.register(registry, id, factory::get);
            Constants.LOG.info("Registered {} with id {}", holder, id);
            return true;
        });


        return holder;
    }

    @SubscribeEvent
    public void onRegisterEvent(RegisterEvent event) {
        this.handlers.removeIf(x -> x.apply(event));
    }
}
