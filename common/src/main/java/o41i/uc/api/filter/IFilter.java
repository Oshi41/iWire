package o41i.uc.api.filter;

import o41i.uc.api.capability.UniStack;
import o41i.uc.api.data.INbt;
import o41i.uc.api.network.IConnection;

public interface IFilter<T> extends INbt {
    boolean canProcess(IConnection<T> from, IConnection<T> to, UniStack<T> stack);
}
