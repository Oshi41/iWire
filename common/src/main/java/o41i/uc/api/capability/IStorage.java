package o41i.uc.api.capability;

public interface IStorage<T> {
    int getContainerSize();
    IUniStack<T> getStackInSlot(int slot);
}
