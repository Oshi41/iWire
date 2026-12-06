package o41i.uc.api.capability.impl;

import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;

public class ContainerWrapper extends StorageWrapper<ItemStack> {
    public ContainerWrapper(Container container) {
        super(container::getContainerSize,
                container::getItem,
                ItemStack::getCount,
                ItemStack::isEmpty);
    }
}