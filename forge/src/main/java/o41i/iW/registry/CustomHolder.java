package o41i.iW.registry;

import com.mojang.datafixers.util.Either;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderOwner;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraftforge.registries.RegistryObject;

import java.util.Optional;
import java.util.function.Predicate;
import java.util.stream.Stream;

public class CustomHolder<T> implements Holder<T> {
    private final RegistryObject<T> obj;

    public CustomHolder(RegistryObject<T> obj) {
        this.obj = obj;
    }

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
    public Holder.Kind kind() {
        return obj.getHolder().map(Holder::kind).orElse(Holder.Kind.REFERENCE);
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
}