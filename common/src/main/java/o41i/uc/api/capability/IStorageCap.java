package o41i.uc.api.capability;

public interface IStorageCap<T> {
    int getSlotsCount();
    UniStack<T> getStack(int slot);
}
