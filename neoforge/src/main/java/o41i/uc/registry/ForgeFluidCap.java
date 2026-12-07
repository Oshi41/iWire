package o41i.uc.registry;

import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import o41i.uc.api.capability.IStorageCap;
import o41i.uc.api.capability.UniStack;

public class ForgeFluidCap implements IStorageCap<Fluid> {

    private final IFluidHandler _storage;

    public ForgeFluidCap(IFluidHandler storage) {
        this._storage = storage;
    }

    private boolean isValidSlot(int slot) {
        return slot >= 0 && slot < this._storage.getTanks();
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

    private static UniStack<Fluid> wrap(FluidStack stack) {
        if (stack.isEmpty()) {
            return UniStack.EMPTY();
        }

        return wrap(stack.getFluid(), stack.getAmount());
    }

    @Override
    public int getSlotsCount() {
        return this._storage.getTanks();
    }

    @Override
    public UniStack<Fluid> getStack(int slot) {
        if (!isValidSlot(slot)) {
            return UniStack.EMPTY();
        }

        return wrap(this._storage.getFluidInTank(slot));
    }

    @Override
    public long simulateInsert(int slot, UniStack<Fluid> stack) {
        if (!isValidSlot(slot) || stack == null || stack.isEmpty()) return 0;
        var resource = new FluidStack(stack.stack, (int) Math.min(stack.getAmount(), Integer.MAX_VALUE));
        if (!this._storage.isFluidValid(slot, resource)) return 0;
        var current = this._storage.getFluidInTank(slot);
        if (!current.isEmpty() && current.getFluid() != resource.getFluid()) return 0;
        return this._storage.fill(resource, IFluidHandler.FluidAction.SIMULATE);
    }

    @Override
    public long simulateExtract(int slot, UniStack<Fluid> stack) {
        if (!isValidSlot(slot) || stack == null || stack.isEmpty()) return 0;
        var current = this._storage.getFluidInTank(slot);
        if (current.isEmpty() || current.getFluid() != stack.stack) return 0;
        var requested = new FluidStack(current.getFluid(), (int) Math.min(stack.getAmount(), current.getAmount()));
        return this._storage.drain(requested, IFluidHandler.FluidAction.SIMULATE).getAmount();
    }

    @Override
    public UniStack<Fluid> insert(
            int slot,
            UniStack<Fluid> stack
    ) {
        if (!isValidSlot(slot)) {
            return UniStack.EMPTY();
        }

        if (stack == null || stack.isEmpty()
                || stack.getAmount() <= 0) {
            return UniStack.EMPTY();
        }

        var current = this._storage.getFluidInTank(slot);

        int amount = (int) Math.min(
                stack.getAmount(),
                Integer.MAX_VALUE
        );

        var resource = new FluidStack(stack.stack, amount);

        if (!this._storage.isFluidValid(slot, resource)) {
            return UniStack.EMPTY();
        }

        if (!current.isEmpty() && !FluidStack.isSameFluid(current, resource)) {
            return UniStack.EMPTY();
        }

        int available = this._storage.getTankCapacity(slot)
                - current.getAmount();

        amount = Math.min(amount, available);

        if (amount <= 0) {
            return UniStack.EMPTY();
        }

        resource.setAmount(amount);

        int inserted = this._storage.fill(
                resource,
                IFluidHandler.FluidAction.EXECUTE
        );

        return wrap(stack.stack, inserted);
    }

    @Override
    public UniStack<Fluid> extract(
            int slot,
            UniStack<Fluid> stack
    ) {
        if (!isValidSlot(slot)) {
            return UniStack.EMPTY();
        }

        if (stack == null || stack.isEmpty()
                || stack.getAmount() <= 0) {
            return UniStack.EMPTY();
        }

        var current = this._storage.getFluidInTank(slot);

        if (current.isEmpty() || current.getFluid() != stack.stack) {
            return UniStack.EMPTY();
        }

        int amount = (int) Math.min(
                stack.getAmount(),
                current.getAmount()
        );

        // Preserve the original fluid's NBT.
        var resource = new FluidStack(current.getFluid(), amount);

        var extracted = this._storage.drain(
                resource,
                IFluidHandler.FluidAction.EXECUTE
        );

        return wrap(extracted);
    }
}