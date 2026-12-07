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
    // Initialization state
    private static boolean initialized = false;

    // Registries
    public static ResourceKey<Registry<IConduitKind<?>>> CONDUIT_TYPES_KEY;
    public static Registry<IConduitKind<?>> CONDUIT_TYPES_REGISTRY;

    // Conduit types
    public static Holder<IConduitKind<?>> ITEMS;
    public static Holder<IConduitKind<?>> FLUIDS;
    public static Holder<IConduitKind<?>> ENERGY;

    // Blocks
    public static Holder<Block> CONDUIT;
    public static Holder<BlockEntityType<?>> CONDUIT_BLOCK_ENTITY;

    // Items
    public static Holder<Item> ITEM_CONDUIT;
    public static Holder<Item> FLUID_CONDUIT;
    public static Holder<Item> ENERGY_CONDUIT;

    // Creative tabs
    public static Holder<CreativeModeTab> MAIN;

    public static synchronized void init() {
        if (initialized) {
            return;
        }

        // Registries
        CONDUIT_TYPES_KEY = ResourceKey.createRegistryKey(
                id("conduit_kind")
        );

        CONDUIT_TYPES_REGISTRY = Services.PLATFORM.getRegistry(
                CONDUIT_TYPES_KEY
        );

        // Conduit types
        ITEMS = Services.PLATFORM.register(
                CONDUIT_TYPES_KEY,
                id("items"),
                ItemKindConduit::new
        );

        FLUIDS = Services.PLATFORM.register(
                CONDUIT_TYPES_KEY,
                id("fluids"),
                FluidKindConduit::new
        );

        ENERGY = Services.PLATFORM.register(
                CONDUIT_TYPES_KEY,
                id("energy"),
                EnergyKindConduit::new
        );

        // Blocks
        CONDUIT = registerBlock(
                "conduit",
                () -> new MultipartConduitBlock(
                        BlockBehaviour.Properties.of().strength(0.8f)
                )
        );

        CONDUIT_BLOCK_ENTITY = registerBlockEntity(
                "conduit",
                ConduitBlockEntity::new,
                CONDUIT
        );

        // Items
        ITEM_CONDUIT = registerItem(
                "item_conduit",
                () -> new ConduitItem(ITEMS.value())
        );

        FLUID_CONDUIT = registerItem(
                "fluid_conduit",
                () -> new ConduitItem(FLUIDS.value())
        );

        ENERGY_CONDUIT = registerItem(
                "energy_conduit",
                () -> new ConduitItem(ENERGY.value())
        );

        // Creative tabs
        MAIN = Services.PLATFORM.register(
                net.minecraft.core.registries.Registries.CREATIVE_MODE_TAB,
                id("main"),
                () -> Services.PLATFORM.creativeTabBuilder()
                        .title(Component.translatable(
                                "itemGroup.universal_conduits.conduits"
                        ))
                        .icon(() -> ITEM_CONDUIT.value().getDefaultInstance())
                        .displayItems((parameters, output) ->
                                BuiltInRegistries.ITEM.holders()
                                        .filter(holder -> holder.key()
                                                .location()
                                                .getNamespace()
                                                .equals(Constants.MOD_ID))
                                        .forEach(holder -> output.accept(holder.value()))
                        )
                        .build()
        );

        initialized = true;
    }

    //region helping methods

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(
                Constants.MOD_ID, path
        );
    }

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
