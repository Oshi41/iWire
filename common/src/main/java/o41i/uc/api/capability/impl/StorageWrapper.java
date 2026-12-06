package o41i.uc.api.capability.impl;

import o41i.uc.api.capability.IStorage;
import o41i.uc.api.capability.IUniStack;

import java.util.function.IntFunction;
import java.util.function.IntSupplier;
import java.util.function.Predicate;
import java.util.function.ToLongFunction;

abstract class StorageWrapper<T> implements IStorage<T> {
    private final IntSupplier size;
    private final IntFunction<T> stackGetter;
    private final ToLongFunction<T> amount;
    private final Predicate<T> empty;

    public StorageWrapper(
            IntSupplier size,
            IntFunction<T> stackGetter,
            ToLongFunction<T> amount,
            Predicate<T> empty
    ) {
        this.size = size;
        this.stackGetter = stackGetter;
        this.amount = amount;
        this.empty = empty;
    }

    @Override
    public int getContainerSize() {
        return size.getAsInt();
    }

    @Override
    public IUniStack<T> getStackInSlot(int slot) {
        return new StackWrapper<>(
                () -> stackGetter.apply(slot),
                amount,
                empty
        );
    }
}