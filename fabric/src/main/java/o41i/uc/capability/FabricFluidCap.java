package o41i.uc.capability;

import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageView;
import net.fabricmc.fabric.api.transfer.v1.storage.base.SingleSlotStorage;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import o41i.uc.api.capability.IStorageCap;
import o41i.uc.api.capability.UniStack;

import java.lang.reflect.Array;

public class FabricFluidCap implements IStorageCap<Fluid> {

    private final Storage<FluidVariant> _storage;

    public FabricFluidCap(Storage<FluidVariant> storage) {
        this._storage = storage;
    }

    private StorageView<FluidVariant> getView(int slot) {
        int current = 0;

        for (var view : this._storage) {
            if (current++ == slot) {
                return view;
            }
        }

        return null;
    }

    private static UniStack<Fluid> wrap(Fluid fluid, long amount) {
        if (fluid == Fluids.EMPTY || amount <= 0) {
            return UniStack.EMPTY();
        }

        return new UniStack<>(
                fluid,
                f -> amount,
                f -> f == Fluids.EMPTY
        );
    }

    @Override
    public int getSlotsCount() {
        int count = 0;

        for (var ignored : this._storage) {
            count++;
        }

        return count;
    }

    @Override
    public UniStack<Fluid> getStack(int slot) {
        var view = getView(slot);

        if (view == null || view.isResourceBlank()) {
            return UniStack.EMPTY();
        }

        return wrap(
                view.getResource().getFluid(),
                view.getAmount()
        );
    }

    @Override
    public long simulateInsert(int slot, UniStack<Fluid> stack) {
        if (!this._storage.supportsInsertion() || stack == null || stack.isEmpty()) {
            return 0;
        }
        var view = getView(slot);
        if (view == null) return 0;
        var variant = FluidVariant.of(stack.stack);
        try (var transaction = Transaction.openOuter()) {
            if (view instanceof SingleSlotStorage<FluidVariant> tank) {
                return tank.insert(variant, stack.getAmount(), transaction);
            }
            return this._storage.insert(variant, stack.getAmount(), transaction);
        }
    }

    @Override
    public long simulateExtract(int slot, UniStack<Fluid> stack) {
        if (!this._storage.supportsExtraction() || stack == null || stack.isEmpty()) {
            return 0;
        }
        var view = getView(slot);
        if (view == null || view.isResourceBlank()
                || view.getResource().getFluid() != stack.stack) return 0;
        try (var transaction = Transaction.openOuter()) {
            return view.extract(view.getResource(), Math.min(stack.getAmount(), view.getAmount()), transaction);
        }
    }

    @Override
    public UniStack<Fluid> insert(
            int slot,
            UniStack<Fluid> stack
    ) {
        if (!this._storage.supportsInsertion()) {
            return UniStack.EMPTY();
        }

        if (stack == null || stack.isEmpty()) {
            return UniStack.EMPTY();
        }

        var view = getView(slot);

        if (view == null) {
            return UniStack.EMPTY();
        }

        var variant = FluidVariant.of(stack.stack);

        long inserted;

        try (var transaction = Transaction.openOuter()) {

            if (view instanceof SingleSlotStorage<FluidVariant> tank) {
                inserted = tank.insert(
                        variant,
                        stack.getAmount(),
                        transaction
                );
            } else {
                inserted = this._storage.insert(
                        variant,
                        stack.getAmount(),
                        transaction
                );
            }

            if (inserted > 0) {
                transaction.commit();
            }
        }

        return wrap(stack.stack, inserted);
    }

    @Override
    public UniStack<Fluid> extract(
            int slot,
            UniStack<Fluid> stack
    ) {
        if (!this._storage.supportsExtraction()) {
            return UniStack.EMPTY();
        }

        if (stack == null || stack.isEmpty()) {
            return UniStack.EMPTY();
        }

        var view = getView(slot);

        if (view == null || view.isResourceBlank()) {
            return UniStack.EMPTY();
        }

        var variant = view.getResource();

        if (variant.getFluid() != stack.stack) {
            return UniStack.EMPTY();
        }

        long extracted;

        try (var transaction = Transaction.openOuter()) {
            extracted = view.extract(
                    variant,
                    Math.min(stack.getAmount(), view.getAmount()),
                    transaction
            );

            if (extracted > 0) {
                transaction.commit();
            }
        }

        return wrap(variant.getFluid(), extracted);
    }
}