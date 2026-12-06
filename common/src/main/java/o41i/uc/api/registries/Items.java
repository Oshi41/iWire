package o41i.uc.api.registries;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import o41i.uc.Constants;
import o41i.uc.api.item.ConduitItem;
import o41i.uc.platform.Services;

import java.util.function.Supplier;

public class Items {
    public static final Holder<Item> ITEM_CONDUIT = create("item_conduit", () -> new ConduitItem(ConduitKinds.ITEMS.value()));
    public static final Holder<Item> FLUID_CONDUIT = create("fluid_conduit", () -> new ConduitItem(ConduitKinds.FLUID.value()));
    public static final Holder<Item> ENERGY_CONDUIT = create("energy_conduit", () -> new ConduitItem(ConduitKinds.ENERGY.value()));


    private static Holder<Item> create(String name, Supplier<Item> create) {
        return Services.PLATFORM.register(Registries.ITEM,
                ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, name),
                create);
    }
}
