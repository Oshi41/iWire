package o41i.iW.api.capability;

import net.minecraft.core.Direction;
import net.minecraft.world.Container;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.item.ItemStack;

import java.util.Objects;
import java.util.stream.IntStream;

public class ItemStorageCap implements IStorageCap<ItemStack> {

    private final Container container;
    private final Direction side;

    public ItemStorageCap(Container container) {
        this(container, null);
    }

    public ItemStorageCap(Container container, Direction side) {
        this.container = Objects.requireNonNull(container);
        this.side = side;
    }

    private int[] getAvailableSlots() {
        if (side != null
                && container instanceof WorldlyContainer sided) {
            return sided.getSlotsForFace(side);
        }

        return IntStream.range(
                0, container.getContainerSize()
        ).toArray();
    }

    private int resolveSlot(int slot) {
        return getAvailableSlots()[slot];
    }

    private boolean canInsert(int slot, ItemStack stack) {
        if (!container.canPlaceItem(slot, stack)) {
            return false;
        }

        if (side != null
                && container instanceof WorldlyContainer sided) {
            return sided.canPlaceItemThroughFace(
                    slot, stack, side
            );
        }

        return true;
    }

    private boolean canExtract(int slot, ItemStack stack) {
        if (side != null
                && container instanceof WorldlyContainer sided) {
            return sided.canTakeItemThroughFace(
                    slot, stack, side
            );
        }

        return true;
    }

    private static UniStack<ItemStack> wrap(ItemStack stack) {
        return new UniStack<>(
                stack,
                item -> (long) item.getCount(),
                ItemStack::isEmpty
        );
    }

    @Override
    public int getSlotsCount() {
        return getAvailableSlots().length;
    }

    @Override
    public UniStack<ItemStack> getStack(int slot) {
        slot = resolveSlot(slot);

        return wrap(container.getItem(slot).copy());
    }

    @Override
    public long simulateInsert(int slot, UniStack<ItemStack> toTransfer) {
        slot = resolveSlot(slot);
        if (toTransfer == null || toTransfer.isEmpty()) return 0;
        ItemStack incoming = toTransfer.stack;
        ItemStack existing = container.getItem(slot);
        if (!canInsert(slot, incoming)
                || (!existing.isEmpty() && !ItemStack.isSameItemSameComponents(existing, incoming))) return 0;
        int maxSize = Math.min(incoming.getMaxStackSize(), container.getMaxStackSize(incoming));
        int availableSpace = Math.max(0, maxSize - existing.getCount());
        return Math.min(availableSpace, Math.min(toTransfer.getAmount(), incoming.getCount()));
    }

    @Override
    public long simulateExtract(int slot, UniStack<ItemStack> toTransfer) {
        slot = resolveSlot(slot);
        if (toTransfer == null || toTransfer.isEmpty()) return 0;
        ItemStack existing = container.getItem(slot);
        if (existing.isEmpty() || !ItemStack.isSameItemSameComponents(existing, toTransfer.stack)
                || !canExtract(slot, existing)) return 0;
        return Math.min(existing.getCount(), toTransfer.getAmount());
    }

    @Override
    public UniStack<ItemStack> insert(
            int slot,
            UniStack<ItemStack> toTransfer
    ) {
        slot = resolveSlot(slot);

        if (toTransfer.isEmpty()) {
            return UniStack.EMPTY();
        }

        ItemStack incoming = toTransfer.stack;
        ItemStack existing = container.getItem(slot);

        if (!canInsert(slot, incoming)) {
            return UniStack.EMPTY();
        }

        // Do not merge items with different components.
        if (!existing.isEmpty()
                && !ItemStack.isSameItemSameComponents(
                existing, incoming
        )) {
            return UniStack.EMPTY();
        }

        int maxSize = Math.min(
                incoming.getMaxStackSize(),
                container.getMaxStackSize(incoming)
        );

        int availableSpace = Math.max(
                0, maxSize - existing.getCount()
        );

        int amount = (int) Math.min(
                availableSpace,
                Math.min(
                        toTransfer.getAmount(),
                        incoming.getCount()
                )
        );

        if (amount <= 0) {
            return UniStack.EMPTY();
        }

        ItemStack inserted = incoming.copyWithCount(amount);

        if (existing.isEmpty()) {
            container.setItem(slot, inserted.copy());
        } else {
            ItemStack merged = existing.copy();
            merged.grow(amount);

            container.setItem(slot, merged);
        }

        container.setChanged();

        return wrap(inserted);
    }

    @Override
    public UniStack<ItemStack> extract(
            int slot,
            UniStack<ItemStack> toTransfer
    ) {
        slot = resolveSlot(slot);

        if (toTransfer.isEmpty()) {
            return UniStack.EMPTY();
        }

        ItemStack existing = container.getItem(slot);

        if (existing.isEmpty()) {
            return UniStack.EMPTY();
        }

        // Requested resource must match the stored resource.
        if (!ItemStack.isSameItemSameComponents(
                existing, toTransfer.stack
        )) {
            return UniStack.EMPTY();
        }

        if (!canExtract(slot, existing)) {
            return UniStack.EMPTY();
        }

        int amount = (int) Math.min(
                existing.getCount(),
                toTransfer.getAmount()
        );

        if (amount <= 0) {
            return UniStack.EMPTY();
        }

        ItemStack extracted = container.removeItem(
                slot, amount
        );

        container.setChanged();

        return wrap(extracted);
    }
}