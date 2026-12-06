package o41i.uc.api.capability;

import it.unimi.dsi.fastutil.Function;

public class UniStack<T> {
    public final T stack;
    private final Function<T, Long> getAmount;
    private final Function<T, Boolean> isEmpty;

    public UniStack(T stack, Function<T, Long> getAmount, Function<T, Boolean> isEmpty) {
        this.stack = stack;
        this.getAmount = getAmount;
        this.isEmpty = isEmpty;
    }

    long getAmount() {
        return this.getAmount.apply(stack);
    }

    boolean isEmpty() {
        return this.getAmount() == 0 || this.isEmpty.apply(stack);
    }
}
