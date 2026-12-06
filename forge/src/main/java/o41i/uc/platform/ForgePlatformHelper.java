package o41i.uc.platform;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Lifecycle;
import net.minecraft.core.*;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistry;
import net.minecraftforge.registries.RegisterEvent;
import net.minecraftforge.registries.RegistryObject;
import o41i.uc.Constants;
import o41i.uc.platform.services.IPlatformHelper;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.loading.FMLLoader;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Stream;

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
    protected <T> Registry<T> createRegistry(ResourceKey<Registry<T>> id) {
        return new MappedRegistry<>(id, Lifecycle.stable());
    }

    @Override
    protected <T, V extends T> Holder<T> registerVanilla(ResourceKey<Registry<T>> registry,
                                                         ResourceLocation id,
                                                         Supplier<V> factory) {
        RegistryObject<T> obj = RegistryObject.create(id, registry, Constants.MOD_ID);
        var holder = new Holder<T>() {
            @Override
            public T value() {
                return obj.get();
            }

            @Override
            public boolean isBound() {
                return !obj.getHolder().isEmpty();
            }

            @Override
            public boolean is(ResourceLocation p_205713_) {
                return obj.getKey().location().equals(p_205713_);
            }

            @Override
            public boolean is(ResourceKey<T> p_205712_) {
                return obj.get().equals(p_205712_);
            }

            /**
             * @param p_205711_
             * @return
             */
            @Override
            public boolean is(Predicate<ResourceKey<T>> p_205711_) {
                return obj.getHolder().map(x -> x.is(p_205711_)).orElse(false);
            }

            /**
             * @param p_205705_
             * @return
             */
            @Override
            public boolean is(TagKey<T> p_205705_) {
                return obj.getHolder().map(x -> x.is(p_205705_)).orElse(false);
            }

            /**
             * @param p_334336_
             * @return
             */
            @Override
            public boolean is(Holder<T> p_334336_) {
                return obj.getHolder().map(x -> x.is(p_334336_)).orElse(false);
            }

            /**
             * @return
             */
            @Override
            public Stream<TagKey<T>> tags() {
                return obj.getHolder().map(Holder::tags).orElse(Stream.empty());
            }

            /**
             * @return
             */
            @Override
            public Either<ResourceKey<T>, T> unwrap() {
                return Either.left(obj.getKey());
            }

            /**
             * @return
             */
            @Override
            public Optional<ResourceKey<T>> unwrapKey() {
                return Optional.of(obj.getKey());
            }

            /**
             * @return
             */
            @Override
            public Kind kind() {
                return obj.getHolder().map(Holder::kind).orElse(Kind.REFERENCE);
            }

            /**
             * @param p_255833_
             * @return
             */
            @Override
            public boolean canSerializeIn(HolderOwner<T> p_255833_) {
                var holder = obj.getHolder().orElse(null);
                return holder != null && holder.canSerializeIn(p_255833_);
            }
        };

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
