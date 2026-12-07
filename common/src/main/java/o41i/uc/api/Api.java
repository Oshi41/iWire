package o41i.uc.api;

import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.ConduitBlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import o41i.uc.Constants;
import o41i.uc.api.block.MultipartConduitBlock;
import o41i.uc.api.item.ConduitItem;
import o41i.uc.api.kind.EnergyKindConduit;
import o41i.uc.api.kind.FluidKindConduit;
import o41i.uc.api.kind.IConduitKind;
import o41i.uc.api.kind.ItemKindConduit;
import o41i.uc.platform.Services;

import java.util.Arrays;
import java.util.Map;
import java.util.function.Supplier;

public class Api {
    public static class Registries {
        public static final Registry<IConduitKind<?>> CONDUIT_TYPES_REGISTRY = Services.PLATFORM.getRegistry(ResourceKey.createRegistryKey(ResourceLocation
                .fromNamespaceAndPath(Constants.MOD_ID, "conduit_kind")));
    }

    public static class ConduitTypes {
        public static final Holder<IConduitKind<?>> ITEMS = Services.PLATFORM.register(
                (ResourceKey<Registry<IConduitKind<?>>>) Registries.CONDUIT_TYPES_REGISTRY.key(),
                ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, "items"),
                ItemKindConduit::new);

        public static final Holder<IConduitKind<?>> FLUIDS = Services.PLATFORM.register(
                (ResourceKey<Registry<IConduitKind<?>>>) Registries.CONDUIT_TYPES_REGISTRY.key(),
                ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, "fluids"),
                FluidKindConduit::new);

        public static final Holder<IConduitKind<?>> ENERGY = Services.PLATFORM.register(
                (ResourceKey<Registry<IConduitKind<?>>>) Registries.CONDUIT_TYPES_REGISTRY.key(),
                ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, "energy"),
                EnergyKindConduit::new);

    }

    public static class Blocks {
        public static final Holder<Block> CONDUIT = registerBlock("conduit", () -> new MultipartConduitBlock(BlockBehaviour.Properties.of().strength(0.8f)));
        public static final Holder<BlockEntityType<?>> CONDUIT_BLOCK_ENTITY = registerBlockEntity(
                CONDUIT.unwrapKey().get().location().getPath(),
                ConduitBlockEntity::new,
                CONDUIT
        );

    }

    public static class Items {
        public static final Holder<Item> ITEM_CONDUIT = registerItem("item_conduit", () -> new ConduitItem(ConduitTypes.ITEMS.value()));
        public static final Holder<Item> FLUID_CONDUIT = registerItem("fluid_conduit", () -> new ConduitItem(ConduitTypes.FLUIDS.value()));
        public static final Holder<Item> ENERGY_CONDUIT = registerItem("energy_conduit", () -> new ConduitItem(ConduitTypes.ENERGY.value()));
    }

    public static class CreativeTabs {
        public static final Holder<CreativeModeTab> MAIN = Services.PLATFORM.register(net.minecraft.core.registries.Registries.CREATIVE_MODE_TAB,
                ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, "main"),
                () -> CreativeModeTab.builder(CreativeModeTab.Row.TOP, 2)
                        .title(Component.translatable("itemGroup.universal_conduits.conduits"))
                        .icon(() -> Items.ITEM_CONDUIT.value().getDefaultInstance())
                        .displayItems((p, o) -> {
                            BuiltInRegistries.ITEM.entrySet().stream()
                                    .filter(x -> x.getKey().location().getNamespace().equals(Constants.MOD_ID))
                                    .map(Map.Entry::getValue)
                                    .forEach(o::accept);
                        })
                        .build());
    }


    public static void init() {

    }

    //region helping methods

    private static Holder<Item> registerItem(String name, Supplier<Item> create) {
        var result = Services.PLATFORM.register(net.minecraft.core.registries.Registries.ITEM,
                ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, name),
                create);


        // todo register inside own creative item

        return result;
    }

    private static <T extends BlockEntity> Holder<BlockEntityType<?>> registerBlockEntity(String name,
                                                                                          BlockEntityType.BlockEntitySupplier<T> supplier,
                                                                                          Holder<Block>... blocks) {
        return Services.PLATFORM.register(
                net.minecraft.core.registries.Registries.BLOCK_ENTITY_TYPE,
                ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, name),
                () -> BlockEntityType.Builder.of(supplier, Arrays.stream(blocks).map(Holder::value).toArray(Block[]::new))
                        .build(null));
    }

    private static Holder<Block> registerBlock(String name, Supplier<Block> createItem) {
        return Services.PLATFORM.register(net.minecraft.core.registries.Registries.BLOCK,
                ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, name),
                createItem);
    }

    //endregion
}
