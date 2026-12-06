package o41i.uc.impl.transfer;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import o41i.uc.api.conduit.ConduitWorkMode;
import o41i.uc.impl.block.MultipartConduitBlockEntity;
import o41i.uc.impl.network.ConduitNetworkCache;

import java.util.List;

/**
 * Actual item movement using vanilla inventories, including vanilla sided
 * inventory restrictions (WorldlyContainer).
 *
 * One successful operation of at most TRANSFER_AMOUNT items per source conduit
 * per transfer interval. Source inventories must be on an EXTRACT face and
 * destination inventories on an INSERT face, eliminating default ping-pong.
 */
public final class ItemConduitTransfer {
    private static final int TRANSFER_AMOUNT = 8;

    private ItemConduitTransfer() {}

    public static void transfer(ServerLevel level, MultipartConduitBlockEntity sourceConduit,
                                net.minecraft.resources.ResourceLocation type,
                                List<ConduitNetworkCache.Endpoint> endpoints) {
        BlockPos sourcePos = sourceConduit.getBlockPos();

        for (Direction sourceSide : Direction.values()) {
            if (!allowsExtract(sourceConduit.mode(type, sourceSide))) continue;
            BlockPos inventoryPos = sourcePos.relative(sourceSide);
            if (!level.hasChunkAt(inventoryPos)) continue;
            BlockEntity blockEntity = level.getBlockEntity(inventoryPos);
            if (!(blockEntity instanceof Container source)) continue;

            // The face of the inventory that touches the conduit.
            Direction extractionFace = sourceSide.getOpposite();
            for (int slot : slots(source, extractionFace)) {
                if (slot < 0 || slot >= source.getContainerSize()) continue;
                ItemStack available = source.getItem(slot);
                if (available.isEmpty() || !mayExtract(source, slot, available, extractionFace)) continue;

                for (ConduitNetworkCache.Endpoint endpoint : endpoints) {
                    if (endpoint.inventoryPos().equals(inventoryPos)) continue;
                    if (!level.hasChunkAt(endpoint.conduitPos())
                            || !level.hasChunkAt(endpoint.inventoryPos())) continue;

                    BlockEntity exit = level.getBlockEntity(endpoint.conduitPos());
                    if (!(exit instanceof MultipartConduitBlockEntity destinationConduit)
                            || !destinationConduit.parts().contains(type)
                            || !allowsInsert(destinationConduit.mode(type, endpoint.direction()))) continue;

                    BlockEntity destEntity = level.getBlockEntity(endpoint.inventoryPos());
                    if (!(destEntity instanceof Container destination)) continue;

                    int count = Math.min(TRANSFER_AMOUNT, available.getCount());
                    ItemStack proposed = available.copy();
                    proposed.setCount(count);
                    int inserted = insert(destination, endpoint.direction().getOpposite(), proposed);
                    if (inserted <= 0) continue;

                    // Sink insertion and source removal run synchronously on the
                    // server thread; inventory references are never cached.
                    source.removeItem(slot, inserted);
                    source.setChanged();
                    destination.setChanged();
                    return;
                }
            }
        }
    }

    private static boolean allowsExtract(ConduitWorkMode mode) {
        return mode == ConduitWorkMode.EXTRACT || mode == ConduitWorkMode.EXTRACT_INSERT;
    }

    private static boolean allowsInsert(ConduitWorkMode mode) {
        return mode == ConduitWorkMode.INSERT || mode == ConduitWorkMode.EXTRACT_INSERT;
    }

    private static int[] slots(Container container, Direction face) {
        if (container instanceof WorldlyContainer sided) return sided.getSlotsForFace(face);
        int[] all = new int[container.getContainerSize()];
        for (int i = 0; i < all.length; i++) all[i] = i;
        return all;
    }

    private static boolean mayExtract(Container source, int slot, ItemStack stack,
                                      Direction face) {
        return !(source instanceof WorldlyContainer sided)
                || sided.canTakeItemThroughFace(slot, stack, face);
    }

    private static boolean mayInsert(Container destination, int slot, ItemStack stack,
                                     Direction face) {
        return destination.canPlaceItem(slot, stack)
                && (!(destination instanceof WorldlyContainer sided)
                    || sided.canPlaceItemThroughFace(slot, stack, face));
    }

    /** Returns the number of items actually inserted, not an optimistic count. */
    private static int insert(Container destination, Direction face, ItemStack proposed) {
        int remaining = proposed.getCount();
        int inserted = 0;

        for (int slot : slots(destination, face)) {
            if (remaining == 0) break;
            if (slot < 0 || slot >= destination.getContainerSize()) continue;
            if (!mayInsert(destination, slot, proposed, face)) continue;

            ItemStack existing = destination.getItem(slot);
            int maximum = Math.min(destination.getMaxStackSize(), proposed.getMaxStackSize());
            if (existing.isEmpty()) {
                int moved = Math.min(remaining, maximum);
                if (moved <= 0) continue;
                ItemStack copy = proposed.copy();
                copy.setCount(moved);
                destination.setItem(slot, copy);
                remaining -= moved;
                inserted += moved;
            } else if (ItemStack.isSameItemSameComponents(existing, proposed)) {
                int available = Math.min(maximum, existing.getMaxStackSize()) - existing.getCount();
                if (available <= 0) continue;
                int moved = Math.min(remaining, available);
                existing.grow(moved);
                destination.setItem(slot, existing);
                remaining -= moved;
                inserted += moved;
            }
        }
        return inserted;
    }
}
