package o41i.iW.api;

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
import o41i.iW.Constants;
import o41i.iW.api.block.DebugUniversalMachineBlock;
import o41i.iW.api.block.MultipartWireBlock;
import o41i.iW.api.blockentity.WireBlockEntity;
import o41i.iW.api.item.WireItem;
import o41i.iW.api.item.NetworkProbeItem;
import o41i.iW.api.kind.EnergyKindWire;
import o41i.iW.api.kind.FluidKindWire;
import o41i.iW.api.kind.IWireKind;
import o41i.iW.api.kind.ItemKindWire;
import o41i.iW.api.kind.ExternalWireKind;
import o41i.iW.platform.Services;

import java.util.Arrays;
import java.util.function.Supplier;

public class Api {
    private static boolean initialized;
    private static boolean debugMachineEnabled;

    public static ResourceKey<Registry<IWireKind<?>>> WIRE_TYPES_KEY;
    public static Registry<IWireKind<?>> WIRE_TYPES_REGISTRY;
    public static Holder<IWireKind<?>> ITEMS;
    public static Holder<IWireKind<?>> FLUIDS;
    public static Holder<IWireKind<?>> ENERGY;
    public static Holder<IWireKind<?>> HEAT, CHEMICAL, ESSENCE, MANA, AE2, RS;
    public static Holder<Block> WIRE;
    public static Holder<Block> DEBUG_MACHINE;
    public static Holder<Item> DEBUG_MACHINE_ITEM;
    public static Holder<BlockEntityType<?>> WIRE_BLOCK_ENTITY;
    public static Holder<Item> ITEM_WIRE;
    public static Holder<Item> FLUID_WIRE;
    public static Holder<Item> ENERGY_WIRE;
    public static Holder<Item> HEAT_WIRE;
    public static Holder<Item> CHEMICAL_WIRE;
    public static Holder<Item> ESSENCE_WIRE;
    public static Holder<Item> MANA_WIRE;
    public static Holder<Item> AE2_WIRE;
    public static Holder<Item> RS_WIRE;
    public static Holder<Item> NETWORK_PROBE;
    public static Holder<CreativeModeTab> MAIN;

    public static synchronized void init() {
        if (initialized) return;

        // Enabled in development only, unless explicitly requested on a test installation.
        // Both client and server must use the same setting when connecting remotely.
        debugMachineEnabled = Services.PLATFORM.isDevEnvironment()
                || Boolean.getBoolean("iwire.debug_machine");

        WIRE_TYPES_KEY = ResourceKey.createRegistryKey(id("wire_kind"));
        WIRE_TYPES_REGISTRY = Services.PLATFORM.getRegistry(WIRE_TYPES_KEY);
        ITEMS = Services.PLATFORM.register(WIRE_TYPES_KEY, id("items"), ItemKindWire::new);
        FLUIDS = Services.PLATFORM.register(WIRE_TYPES_KEY, id("fluids"), FluidKindWire::new);
        ENERGY = Services.PLATFORM.register(WIRE_TYPES_KEY, id("energy"), EnergyKindWire::new);
        HEAT = registerExternal("heat", 0xFF961F, Constants.MEKANISM_ID);
        CHEMICAL = registerExternal("chemical", 0xD5D927, Constants.MEKANISM_ID);
        ESSENCE = registerExternal("essence", 0xA45DE2, Constants.THAUM_ID);
        MANA = registerExternal("mana", 0x18C9C1, Constants.BOTANIA_ID);
        AE2 = registerExternal("ae2", 0x3549BD, Constants.AE2_ID);
        RS = registerExternal("rs", 0xF0F0F0, Constants.RS_ID);

        WIRE = registerBlock("wire", () -> new MultipartWireBlock(
                BlockBehaviour.Properties.of().strength(0.8f).noOcclusion().dynamicShape()));
        WIRE_BLOCK_ENTITY = registerBlockEntity("wire", WireBlockEntity::new, WIRE);
        if (debugMachineEnabled) {
            DEBUG_MACHINE = registerBlock("debug_machine", () -> new DebugUniversalMachineBlock(
                    BlockBehaviour.Properties.of().strength(0.8f).noLootTable()));
            DEBUG_MACHINE_ITEM = registerItem("debug_machine", () -> new BlockItem(
                    DEBUG_MACHINE.value(), new Item.Properties()));
        }

        ITEM_WIRE = registerItem("item_wire", () -> new WireItem(ITEMS.value()));
        FLUID_WIRE = registerItem("fluid_wire", () -> new WireItem(FLUIDS.value()));
        ENERGY_WIRE = registerItem("energy_wire", () -> new WireItem(ENERGY.value()));
        if (HEAT != null) HEAT_WIRE = registerItem("heat_wire", () -> new WireItem(HEAT.value()));
        if (CHEMICAL != null) CHEMICAL_WIRE = registerItem("chemical_wire", () -> new WireItem(CHEMICAL.value()));
        if (ESSENCE != null) ESSENCE_WIRE = registerItem("essence_wire", () -> new WireItem(ESSENCE.value()));
        if (MANA != null) MANA_WIRE = registerItem("mana_wire", () -> new WireItem(MANA.value()));
        if (AE2 != null) AE2_WIRE = registerItem("ae2_wire", () -> new WireItem(AE2.value()));
        if (RS != null) RS_WIRE = registerItem("rs_wire", () -> new WireItem(RS.value()));
        NETWORK_PROBE = registerItem("network_probe", () -> new NetworkProbeItem(new Item.Properties().stacksTo(1)));

        MAIN = Services.PLATFORM.register(
                Registries.CREATIVE_MODE_TAB, id("main"),
                () -> Services.PLATFORM.creativeTabBuilder()
                        .title(Component.translatable("itemGroup.iwire.wires"))
                        .icon(() -> ITEM_WIRE.value().getDefaultInstance())
                        .displayItems((parameters, output) -> {
                            output.accept(ITEM_WIRE.value());
                            output.accept(FLUID_WIRE.value());
                            output.accept(ENERGY_WIRE.value());
                            WIRE_TYPES_REGISTRY.keySet().stream().sorted()
                                    .filter(type -> !type.equals(id("items")) && !type.equals(id("fluids")) && !type.equals(id("energy")))
                                    .map(WireItem::stackFor).forEach(output::accept);
                            output.accept(NETWORK_PROBE.value());
                            if (DEBUG_MACHINE_ITEM != null) output.accept(DEBUG_MACHINE_ITEM.value());
                        })
                        .build());
        initialized = true;
    }

    private static Holder<IWireKind<?>> registerExternal(String path, int color, String requiredMod) {
        // External kinds are inert topology nodes already. Register all six for visual
        // stress tests without requiring their optional mods; release behavior is unchanged.
        if (!debugMachineEnabled && !Services.PLATFORM.isModLoaded(requiredMod)) return null;
        return Services.PLATFORM.register(WIRE_TYPES_KEY, id(path), () -> new ExternalWireKind(color));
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
