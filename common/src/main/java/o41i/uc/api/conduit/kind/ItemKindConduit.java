package o41i.uc.api.conduit.kind;

import net.minecraft.core.BlockPos;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import o41i.uc.api.capability.IStorageCap;
import o41i.uc.api.capability.UniStack;

public class ItemKindConduit implements IConduitKind<ItemStack> {
    @Override
    public int color() {
        return 0x009B59;
    }


    @Override
    public IStorageCap<ItemStack> createFrom(Level level, BlockPos pos) {
        var container = level.getBlockEntity(pos) instanceof Container c ? c : null;
        if (container == null) {
            var player = level.getNearestPlayer(pos.getX(), pos.getY(), pos.getZ(), 1, true);
            if (player != null) {
                container = player.getInventory();
            }
        }

        if (container == null)
            return null;

        final Container _container = container;
        return new IStorageCap<>() {

            @Override
            public int getSlotsCount() {
                return _container.getContainerSize();
            }

            @Override
            public UniStack<ItemStack> getStack(int slot) {
                var stack = _container.getItem(slot);
                return new UniStack<>(stack, x -> (long) x.getCount(), ItemStack::isEmpty);
            }
        };
    }
}
