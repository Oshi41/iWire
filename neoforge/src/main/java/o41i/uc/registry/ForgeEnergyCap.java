package o41i.uc.registry;

import net.neoforged.neoforge.energy.IEnergyStorage;
import o41i.uc.api.capability.IStorageCap;
import o41i.uc.api.capability.UniStack;

public class ForgeEnergyCap implements IStorageCap<Long> {

    private final IEnergyStorage _storage;

    public ForgeEnergyCap(IEnergyStorage storage) {
        this._storage = storage;
    }

    private static UniStack<Long> wrap(long amount) {
        if (amount <= 0) {
            return UniStack.EMPTY();
        }

        return new UniStack<>(
                amount,
                value -> value,
                value -> value <= 0
        );
    }

    @Override
    public int getSlotsCount() {
        return 1;
    }

    @Override
    public UniStack<Long> getStack(int slot) {
        if (slot != 0) {
            return UniStack.EMPTY();
        }

        return wrap(this._storage.getEnergyStored());
    }

    @Override
    public long simulateInsert(int slot, UniStack<Long> stack) {
        if (slot != 0 || stack == null || stack.isEmpty() || !this._storage.canReceive()) return 0;
        return this._storage.receiveEnergy((int) Math.min(stack.getAmount(), Integer.MAX_VALUE), true);
    }

    @Override
    public long simulateExtract(int slot, UniStack<Long> stack) {
        if (slot != 0 || stack == null || stack.isEmpty() || !this._storage.canExtract()) return 0;
        return this._storage.extractEnergy((int) Math.min(stack.getAmount(), Integer.MAX_VALUE), true);
    }

    @Override
    public UniStack<Long> insert(
            int slot,
            UniStack<Long> stack
    ) {
        if (slot != 0 || !this._storage.canReceive()) {
            return UniStack.EMPTY();
        }

        if (stack == null || stack.isEmpty()
                || stack.getAmount() <= 0) {
            return UniStack.EMPTY();
        }

        int amount = (int) Math.min(
                stack.getAmount(),
                Integer.MAX_VALUE
        );

        int inserted = this._storage.receiveEnergy(
                amount,
                false
        );

        return wrap(inserted);
    }

    @Override
    public UniStack<Long> extract(
            int slot,
            UniStack<Long> stack
    ) {
        if (slot != 0 || !this._storage.canExtract()) {
            return UniStack.EMPTY();
        }

        if (stack == null || stack.isEmpty()
                || stack.getAmount() <= 0) {
            return UniStack.EMPTY();
        }

        int amount = (int) Math.min(
                stack.getAmount(),
                Integer.MAX_VALUE
        );

        int extracted = this._storage.extractEnergy(
                amount,
                false
        );

        return wrap(extracted);
    }
}