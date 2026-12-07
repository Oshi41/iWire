package o41i.uc.api;

import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import o41i.uc.Constants;
import o41i.uc.api.block.MultipartConduitBlock;
import o41i.uc.api.blockentity.ConduitBlockEntity;
import o41i.uc.api.item.ConduitItem;
import o41i.uc.api.kind.EnergyKindConduit;
import o41i.uc.api.kind.FluidKindConduit;
import o41i.uc.api.kind.IConduitKind;
import o41i.uc.api.kind.ItemKindConduit;
import o41i.uc.api.kind.ExternalConduitKind;
import o41i.uc.platform.Services;

import java.util.Arrays;
import java.util.function.Supplier;

public class Api {
    private static boolean initialized;

    public static ResourceKey<Registry<IConduitKind<?>>> CONDUIT_TYPES_KEY;
    public static Registry<IConduitKind<?>> CONDUIT_TYPES_REGISTRY;
    public static Holder<IConduitKind<?>> ITEMS;
    public static Holder<IConduitKind<?>> FLUIDS;
    public static Holder<IConduitKind<?>> ENERGY;
    public static Holder<IConduitKind<?>> HEAT, CHEMICAL, ESSENCE, MANA, AE2, RS;
    public static Holder<Block> CONDUIT;
    public static Holder<BlockEntityType<?>> CONDUIT_BLOCK_ENTITY;
    public static Holder<Item> ITEM_CONDUIT;
    public static Holder<Item> FLUID_CONDUIT;
    public static Holder<Item> ENERGY_CONDUIT;
    public static Holder<Item> HEAT_CONDUIT;
    public static Holder<Item> CHEMICAL_CONDUIT;
    public static Holder<Item> ESSENCE_CONDUIT;
    public static Holder<Item> MANA_CONDUIT;
    public static Holder<Item> AE2_CONDUIT;
    public static Holder<Item> RS_CONDUIT;
    public static Holder<CreativeModeTab> MAIN;

    public static synchronized void init() {
        if (initialized) return;

        CONDUIT_TYPES_KEY = ResourceKey.createRegistryKey(id("conduit_kind"));
        CONDUIT_TYPES_REGISTRY = Services.PLATFORM.getRegistry(CONDUIT_TYPES_KEY);
        ITEMS = Services.PLATFORM.register(CONDUIT_TYPES_KEY, id("items"), ItemKindConduit::new);
        FLUIDS = Services.PLATFORM.register(CONDUIT_TYPES_KEY, id("fluids"), FluidKindConduit::new);
        ENERGY = Services.PLATFORM.register(CONDUIT_TYPES_KEY, id("energy"), EnergyKindConduit::new);
        HEAT = registerExternal("heat", 0xFF9A32);
        CHEMICAL = registerExternal("chemical", 0xC8D92D);
        ESSENCE = registerExternal("essence", 0xA454D6);
        MANA = registerExternal("mana", 0x27C9CE);
        AE2 = registerExternal("ae2", 0x9467E8);
        RS = registerExternal("rs", 0xE2EAF4);

        CONDUIT = registerBlock("conduit", () -> new MultipartConduitBlock(
                BlockBehaviour.Properties.of().strength(0.8f).noOcclusion().dynamicShape()));
        CONDUIT_BLOCK_ENTITY = registerBlockEntity("conduit", ConduitBlockEntity::new, CONDUIT);

        ITEM_CONDUIT = registerItem("item_conduit", () -> new ConduitItem(ITEMS.value()));
        FLUID_CONDUIT = registerItem("fluid_conduit", () -> new ConduitItem(FLUIDS.value()));
        ENERGY_CONDUIT = registerItem("energy_conduit", () -> new ConduitItem(ENERGY.value()));
        HEAT_CONDUIT = registerItem("heat_conduit", () -> new ConduitItem(HEAT.value()));
        CHEMICAL_CONDUIT = registerItem("chemical_conduit", () -> new ConduitItem(CHEMICAL.value()));
        ESSENCE_CONDUIT = registerItem("essence_conduit", () -> new ConduitItem(ESSENCE.value()));
        MANA_CONDUIT = registerItem("mana_conduit", () -> new ConduitItem(MANA.value()));
        AE2_CONDUIT = registerItem("ae2_conduit", () -> new ConduitItem(AE2.value()));
        RS_CONDUIT = registerItem("rs_conduit", () -> new ConduitItem(RS.value()));

        MAIN = Services.PLATFORM.register(
                Registries.CREATIVE_MODE_TAB, id("main"),
                () -> Services.PLATFORM.creativeTabBuilder()
                        .title(Component.translatable("itemGroup.universal_conduits.conduits"))
                        .icon(() -> ITEM_CONDUIT.value().getDefaultInstance())
                        .displayItems((parameters, output) -> {
                            output.accept(ITEM_CONDUIT.value());
                            output.accept(FLUID_CONDUIT.value());
                            output.accept(ENERGY_CONDUIT.value());
                            CONDUIT_TYPES_REGISTRY.keySet().stream().sorted()
                                    .filter(type -> !type.equals(id("items")) && !type.equals(id("fluids")) && !type.equals(id("energy")))
                                    .map(ConduitItem::stackFor).forEach(output::accept);
                        })
                        .build());
        initialized = true;
    }

    private static Holder<IConduitKind<?>> registerExternal(String path, int color) {
        return Services.PLATFORM.register(CONDUIT_TYPES_KEY, id(path), () -> new ExternalConduitKind(color));
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, path);
    }

    private static Holder<Item> registerItem(String name, Supplier<Item> create) {
        return Services.PLATFORM.register(Registries.ITEM, id(name), create);
    }

    @SafeVarargs
    private static <T extends BlockEntity> Holder<BlockEntityType<?>> registerBlockEntity(
            String name, BlockEntityType.BlockEntitySupplier<T> supplier, Holder<Block>... blocks) {
        return Services.PLATFORM.register(Registries.BLOCK_ENTITY_TYPE, id(name),
                () -> BlockEntityType.Builder.of(supplier,
                        Arrays.stream(blocks).map(Holder::value).toArray(Block[]::new)).build(null));
    }

    private static Holder<Block> registerBlock(String name, Supplier<Block> create) {
        return Services.PLATFORM.register(Registries.BLOCK, id(name), create);
    }
}
