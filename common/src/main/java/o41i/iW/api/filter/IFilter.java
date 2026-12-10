package o41i.iW.api.filter;

import o41i.iW.api.capability.UniStack;
import o41i.iW.api.data.INbt;
import o41i.iW.api.network.IConnection;

public interface IFilter<T> extends INbt {
    boolean canProcess(IConnection<T> from, IConnection<T> to, UniStack<T> stack);
}
