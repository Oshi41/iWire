package o41i.uc.registry;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import o41i.uc.api.capability.IStorageCap;
import o41i.uc.api.capability.UniStack;

public final class ForgeItemCap implements IStorageCap<ItemStack> {
    private final IItemHandler storage;

    public ForgeItemCap(IItemHandler storage) {
        this.storage = storage;
    }

    private boolean valid(int slot) {
        return slot >= 0 && slot < storage.getSlots();
    }

    private static UniStack<ItemStack> wrap(ItemStack stack) {
        return stack.isEmpty() ? UniStack.EMPTY()
                : new UniStack<>(stack, item -> (long) item.getCount(), ItemStack::isEmpty);
    }

    @Override public int getSlotsCount() { return storage.getSlots(); }

    @Override public UniStack<ItemStack> getStack(int slot) {
        return valid(slot) ? wrap(storage.getStackInSlot(slot).copy()) : UniStack.EMPTY();
    }

    @Override public long simulateInsert(int slot, UniStack<ItemStack> stack) {
        if (!valid(slot) || stack == null || stack.isEmpty()
                || !storage.isItemValid(slot, stack.stack)) return 0;
        ItemStack remaining = storage.insertItem(slot, stack.stack.copy(), true);
        return Math.max(0, stack.stack.getCount() - remaining.getCount());
    }

    @Override public long simulateExtract(int slot, UniStack<ItemStack> stack) {
        if (!valid(slot) || stack == null || stack.isEmpty()) return 0;
        ItemStack existing = storage.getStackInSlot(slot);
        if (!ItemStack.isSameItemSameComponents(existing, stack.stack)) return 0;
        return storage.extractItem(slot, (int) Math.min(stack.getAmount(), Integer.MAX_VALUE), true).getCount();
    }

    @Override public UniStack<ItemStack> insert(int slot, UniStack<ItemStack> stack) {
        if (!valid(slot) || stack == null || stack.isEmpty()
                || !storage.isItemValid(slot, stack.stack)) return UniStack.EMPTY();
        ItemStack remainder = storage.insertItem(slot, stack.stack.copy(), false);
        return wrap(stack.stack.copyWithCount(stack.stack.getCount() - remainder.getCount()));
    }

    @Override public UniStack<ItemStack> extract(int slot, UniStack<ItemStack> stack) {
        if (!valid(slot) || stack == null || stack.isEmpty()) return UniStack.EMPTY();
        ItemStack existing = storage.getStackInSlot(slot);
        if (!ItemStack.isSameItemSameComponents(existing, stack.stack)) return UniStack.EMPTY();
        return wrap(storage.extractItem(slot, (int) Math.min(stack.getAmount(), Integer.MAX_VALUE), false));
    }
}
