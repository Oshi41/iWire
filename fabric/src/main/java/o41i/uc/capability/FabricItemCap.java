package o41i.uc.capability;

import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageView;
import net.fabricmc.fabric.api.transfer.v1.storage.base.SingleSlotStorage;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.world.item.ItemStack;
import o41i.uc.api.capability.IStorageCap;
import o41i.uc.api.capability.UniStack;

public final class FabricItemCap implements IStorageCap<ItemStack> {
    private final Storage<ItemVariant> storage;

    public FabricItemCap(Storage<ItemVariant> storage) {
        this.storage = storage;
    }

    private StorageView<ItemVariant> view(int slot) {
        int index = 0;
        for (StorageView<ItemVariant> view : storage) {
            if (index++ == slot) return view;
        }
        return null;
    }

    private static UniStack<ItemStack> wrap(ItemStack stack) {
        return stack.isEmpty() ? UniStack.EMPTY()
                : new UniStack<>(stack, item -> (long) item.getCount(), ItemStack::isEmpty);
    }

    @Override public int getSlotsCount() {
        int count = 0;
        for (StorageView<ItemVariant> ignored : storage) count++;
        return count;
    }

    @Override public UniStack<ItemStack> getStack(int slot) {
        var view = view(slot);
        if (view == null || view.isResourceBlank()) return UniStack.EMPTY();
        return wrap(view.getResource().toStack((int) Math.min(view.getAmount(), Integer.MAX_VALUE)));
    }

    @Override public long simulateInsert(int slot, UniStack<ItemStack> stack) {
        var view = view(slot);
        if (view == null || stack == null || stack.isEmpty() || !storage.supportsInsertion()) return 0;
        long inserted;
        try (var transaction = Transaction.openOuter()) {
            inserted = view instanceof SingleSlotStorage<ItemVariant> singleSlot
                    ? singleSlot.insert(ItemVariant.of(stack.stack), stack.getAmount(), transaction)
                    : storage.insert(ItemVariant.of(stack.stack), stack.getAmount(), transaction);
        }
        return inserted;
    }

    @Override public long simulateExtract(int slot, UniStack<ItemStack> stack) {
        var view = view(slot);
        if (view == null || stack == null || stack.isEmpty() || !storage.supportsExtraction()
                || view.isResourceBlank() || !view.getResource().matches(stack.stack)) return 0;
        try (var transaction = Transaction.openOuter()) {
            return view.extract(view.getResource(), Math.min(stack.getAmount(), view.getAmount()), transaction);
        }
    }

    @Override public UniStack<ItemStack> insert(int slot, UniStack<ItemStack> stack) {
        var view = view(slot);
        if (view == null || stack == null || stack.isEmpty() || !storage.supportsInsertion()) {
            return UniStack.EMPTY();
        }
        ItemVariant variant = ItemVariant.of(stack.stack);
        long inserted;
        try (var transaction = Transaction.openOuter()) {
            if (view instanceof SingleSlotStorage<ItemVariant> singleSlot) {
                inserted = singleSlot.insert(variant, stack.getAmount(), transaction);
            } else {
                inserted = storage.insert(variant, stack.getAmount(), transaction);
            }
            if (inserted > 0) transaction.commit();
        }
        return wrap(stack.stack.copyWithCount((int) Math.min(inserted, Integer.MAX_VALUE)));
    }

    @Override public UniStack<ItemStack> extract(int slot, UniStack<ItemStack> stack) {
        var view = view(slot);
        if (view == null || stack == null || stack.isEmpty() || !storage.supportsExtraction()
                || view.isResourceBlank()) {
            return UniStack.EMPTY();
        }
        ItemVariant variant = view.getResource();
        if (!variant.matches(stack.stack)) return UniStack.EMPTY();
        long extracted;
        try (var transaction = Transaction.openOuter()) {
            extracted = view.extract(variant, Math.min(stack.getAmount(), view.getAmount()), transaction);
            if (extracted > 0) transaction.commit();
        }
        return wrap(variant.toStack((int) Math.min(extracted, Integer.MAX_VALUE)));
    }
}
