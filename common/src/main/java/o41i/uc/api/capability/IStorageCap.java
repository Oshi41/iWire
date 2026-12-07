package o41i.uc.api.capability;

public interface IStorageCap<T> {
    int getSlotsCount();
    UniStack<T> getStack(int slot);

    long simulateInsert(int slot, UniStack<T> stack);
    long simulateExtract(int slot, UniStack<T> stack);

    UniStack<T> insert(int slot, UniStack<T> stack);
    UniStack<T> extract(int slot, UniStack<T> stack);
}
