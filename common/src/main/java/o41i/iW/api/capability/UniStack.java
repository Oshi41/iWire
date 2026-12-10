package o41i.iW.api.capability;

import java.util.function.Function;

public class UniStack<T> {
    private static final UniStack<?> _empty = new UniStack<>(null, stack -> 0L, stack -> true);

    public static <T> UniStack<T> EMPTY() {
        return (UniStack<T>) _empty;
    }

    public final T stack;
    private final Function<T, Long> getAmount;
    private final Function<T, Boolean> isEmpty;

    public UniStack(T stack, Function<T, Long> getAmount, Function<T, Boolean> isEmpty) {
        this.stack = stack;
        this.getAmount = getAmount;
        this.isEmpty = isEmpty;
    }

    public long getAmount() {
        return this.getAmount.apply(stack);
    }

    public boolean isEmpty() {
        return this.getAmount() == 0 || this.isEmpty.apply(stack);
    }

    public UniStack<T> withAmount(long amount) {
        return new UniStack<>(stack, ignored -> amount, isEmpty);
    }
}
