package o41i.uc.platform;

import com.mojang.serialization.Lifecycle;
import net.minecraft.core.Holder;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.RegisterEvent;
import o41i.uc.platform.services.IPlatformHelper;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLLoader;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;


public class NeoForgePlatformHelper extends IPlatformHelper {
    private final List<Function<RegisterEvent, Boolean>> handlers = new ArrayList<>();

    @Override
    public String platform() {
        return "NeoForge";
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
    protected <T> Registry<T> createRegistry(ResourceKey<Registry<T>> id) {
        return new MappedRegistry<>(id, Lifecycle.stable());
    }

    @Override
    protected <T, V extends T> Holder<T> registerVanilla(ResourceKey<Registry<T>> registry, ResourceLocation id, Supplier<V> factory) {
        var item = factory.get();
        var deferred = DeferredHolder.create(registry, id);

        this.handlers.add(e -> {
            if (!e.getRegistryKey().equals(registry))
                return false;

            e.register(registry, id, () -> item);
            return true;
        });

        return deferred;
    }


    @SubscribeEvent
    public void onRegisterEvent(RegisterEvent e){
        this.handlers.removeIf(x -> x.apply(e));
    }
}
