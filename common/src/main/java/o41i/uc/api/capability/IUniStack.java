package o41i.uc.api.capability;

public interface IUniStack<T> {
    T getSource();
    long getAmount();
    boolean isEmpty();
}
