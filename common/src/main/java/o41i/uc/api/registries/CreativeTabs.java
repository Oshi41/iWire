package o41i.uc.api.registries;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import o41i.uc.Constants;
import o41i.uc.platform.Services;

public final class CreativeTabs {
    public static final Holder<CreativeModeTab> MAIN = Services.PLATFORM.register(Registries.CREATIVE_MODE_TAB,
            ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, "main"),
            () -> CreativeModeTab.builder(CreativeModeTab.Row.TOP, 2)
                    .title(Component.translatable("itemGroup.universal_conduits.conduits"))
                    .icon(() -> new ItemStack(Items.ITEM_CONDUIT.value()))
                    .displayItems((parameters, output) -> {
                        output.accept(Items.ITEM_CONDUIT.value());
                        output.accept(Items.FLUID_CONDUIT.value());
                        output.accept(Items.ENERGY_CONDUIT.value());
                    }).build());

    public static void init() {
    }
}
