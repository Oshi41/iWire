package o41i.uc.api;

import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import o41i.uc.Constants;
import o41i.uc.api.block.DebugUniversalMachineBlock;
import o41i.uc.api.block.MultipartConduitBlock;
import o41i.uc.api.blockentity.ConduitBlockEntity;
import o41i.uc.api.item.ConduitItem;
import o41i.uc.api.item.NetworkProbeItem;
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
    private static boolean debugMachineEnabled;

    public static ResourceKey<Registry<IConduitKind<?>>> CONDUIT_TYPES_KEY;
    public static Registry<IConduitKind<?>> CONDUIT_TYPES_REGISTRY;
    public static Holder<IConduitKind<?>> ITEMS;
    public static Holder<IConduitKind<?>> FLUIDS;
    public static Holder<IConduitKind<?>> ENERGY;
    public static Holder<IConduitKind<?>> HEAT, CHEMICAL, ESSENCE, MANA, AE2, RS;
    public static Holder<Block> CONDUIT;
    public static Holder<Block> DEBUG_MACHINE;
    public static Holder<Item> DEBUG_MACHINE_ITEM;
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
    public static Holder<Item> NETWORK_PROBE;
    public static Holder<CreativeModeTab> MAIN;

    public static synchronized void init() {
        if (initialized) return;

        // Enabled in development only, unless explicitly requested on a test installation.
        // Both client and server must use the same setting when connecting remotely.
        debugMachineEnabled = Services.PLATFORM.isDevEnvironment()
                || Boolean.getBoolean("universal_conduits.debug_machine");

        CONDUIT_TYPES_KEY = ResourceKey.createRegistryKey(id("conduit_kind"));
        CONDUIT_TYPES_REGISTRY = Services.PLATFORM.getRegistry(CONDUIT_TYPES_KEY);
        ITEMS = Services.PLATFORM.register(CONDUIT_TYPES_KEY, id("items"), ItemKindConduit::new);
        FLUIDS = Services.PLATFORM.register(CONDUIT_TYPES_KEY, id("fluids"), FluidKindConduit::new);
        ENERGY = Services.PLATFORM.register(CONDUIT_TYPES_KEY, id("energy"), EnergyKindConduit::new);
        HEAT = registerExternal("heat", 0xFF961F, Constants.MEKANISM_ID);
        CHEMICAL = registerExternal("chemical", 0xD5D927, Constants.MEKANISM_ID);
        ESSENCE = registerExternal("essence", 0xA45DE2, Constants.THAUM_ID);
        MANA = registerExternal("mana", 0x18C9C1, Constants.BOTANIA_ID);
        AE2 = registerExternal("ae2", 0x3549BD, Constants.AE2_ID);
        RS = registerExternal("rs", 0xF0F0F0, Constants.RS_ID);

        CONDUIT = registerBlock("conduit", () -> new MultipartConduitBlock(
                BlockBehaviour.Properties.of().strength(0.8f).noOcclusion().dynamicShape()));
        CONDUIT_BLOCK_ENTITY = registerBlockEntity("conduit", ConduitBlockEntity::new, CONDUIT);
        if (debugMachineEnabled) {
            DEBUG_MACHINE = registerBlock("debug_machine", () -> new DebugUniversalMachineBlock(
                    BlockBehaviour.Properties.of().strength(0.8f).noLootTable()));
            DEBUG_MACHINE_ITEM = registerItem("debug_machine", () -> new BlockItem(
                    DEBUG_MACHINE.value(), new Item.Properties()));
        }

        ITEM_CONDUIT = registerItem("item_conduit", () -> new ConduitItem(ITEMS.value()));
        FLUID_CONDUIT = registerItem("fluid_conduit", () -> new ConduitItem(FLUIDS.value()));
        ENERGY_CONDUIT = registerItem("energy_conduit", () -> new ConduitItem(ENERGY.value()));
        if (HEAT != null) HEAT_CONDUIT = registerItem("heat_conduit", () -> new ConduitItem(HEAT.value()));
        if (CHEMICAL != null) CHEMICAL_CONDUIT = registerItem("chemical_conduit", () -> new ConduitItem(CHEMICAL.value()));
        if (ESSENCE != null) ESSENCE_CONDUIT = registerItem("essence_conduit", () -> new ConduitItem(ESSENCE.value()));
        if (MANA != null) MANA_CONDUIT = registerItem("mana_conduit", () -> new ConduitItem(MANA.value()));
        if (AE2 != null) AE2_CONDUIT = registerItem("ae2_conduit", () -> new ConduitItem(AE2.value()));
        if (RS != null) RS_CONDUIT = registerItem("rs_conduit", () -> new ConduitItem(RS.value()));
        NETWORK_PROBE = registerItem("network_probe", () -> new NetworkProbeItem(new Item.Properties().stacksTo(1)));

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
                            output.accept(NETWORK_PROBE.value());
                            if (DEBUG_MACHINE_ITEM != null) output.accept(DEBUG_MACHINE_ITEM.value());
                        })
                        .build());
        initialized = true;
    }

    private static Holder<IConduitKind<?>> registerExternal(String path, int color, String requiredMod) {
        // External kinds are inert topology nodes already. Register all six for visual
        // stress tests without requiring their optional mods; release behavior is unchanged.
        if (!debugMachineEnabled && !Services.PLATFORM.isModLoaded(requiredMod)) return null;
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
