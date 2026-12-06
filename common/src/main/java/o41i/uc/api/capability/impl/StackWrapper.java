package o41i.uc.api.capability.impl;

import o41i.uc.api.capability.IUniStack;

import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.function.ToLongFunction;

public class StackWrapper<T> implements IUniStack<T> {
    private final Supplier<T> source;
    private final ToLongFunction<T> amount;
    private final Predicate<T> empty;

    public StackWrapper(
            Supplier<T> source,
            ToLongFunction<T> amount,
            Predicate<T> empty
    ) {
        this.source = source;
        this.amount = amount;
        this.empty = empty;
    }

    @Override
    public T getSource() {
        return source.get();
    }

    @Override
    public long getAmount() {
        return amount.applyAsLong(getSource());
    }

    @Override
    public boolean isEmpty() {
        return empty.test(getSource());
    }
}