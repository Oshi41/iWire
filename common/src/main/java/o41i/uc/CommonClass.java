package o41i.uc;

import com.mojang.datafixers.util.Function11;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.timers.FunctionCallback;
import o41i.uc.api.API;
import o41i.uc.api.conduit.IConduitType;
import o41i.uc.api.filter.IFilter;
import o41i.uc.api.route.IRoute;
import o41i.uc.api.speed.ISpeedUpgrade;
import o41i.uc.api.transfer.ITransferContext;
import o41i.uc.impl.block.MultipartConduitBlock;
import o41i.uc.impl.block.MultipartConduitBlockEntity;
import o41i.uc.impl.block.MultipartConduitItem;
import o41i.uc.impl.filter.EnchantedFilter;
import o41i.uc.impl.filter.HasEnergyFilter;
import o41i.uc.impl.routes.NearestRoute;
import o41i.uc.impl.routes.RandomRoute;
import o41i.uc.impl.routes.RoundRobinRoute;
import o41i.uc.platform.Services;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Items;

import java.util.function.Function;
import java.util.function.Supplier;

// This class is part of the common project meaning it is shared between all supported loaders. Code written here can only
// import and access the vanilla codebase, libraries used by vanilla, and optionally third party libraries that provide
// common compatible binaries. This means common code can not directly use loader specific concepts such as Forge events
// however it will be compatible with all supported mod loaders.
public class CommonClass {

    // The loader specific projects are able to import and use any code from the common project. This allows you to
    // write the majority of your code here and load it from your loader specific projects. This example has some
    // code that gets invoked by the entry point of the loader specific projects.
    public static void init() {
        // It is common for all supported loaders to provide a similar feature that can not be used directly in the
        // common code. A popular way to get around this is using Java's built-in service loader feature to create
        // your own abstraction layer. You can learn more about this in our provided services class. In this example
        // we have an interface in the common code and use a loader specific implementation to delegate our call to
        // the platform specific approach.
        if (Services.PLATFORM.isModLoaded(Constants.MOD_ID)) {
            initConduitTypes();
            initConduitRoutes();
            initSpeedUpgrade();
            initFilters();

            initBlocks();
        }
    }

    //region Registry

    private static void initConduitTypes() {
        API.CONDUIT_TYPES.ITEMS = create("items", 0x009B59);
        API.CONDUIT_TYPES.FLUIDS = create("fluids", 0x62CFFF);
        API.CONDUIT_TYPES.ENERGY = create("energy", 0xFF390F);
        API.CONDUIT_TYPES.REDSTONE = create("redstone", 0x777777);

        if (Services.PLATFORM.isModLoaded(Constants.BOTANIA_ID)) {
            API.CONDUIT_TYPES.MANA = create("mana", 0x18C9C1);
        }

        if (Services.PLATFORM.isModLoaded(Constants.THAUM_ID)) {
            API.CONDUIT_TYPES.ESSENCE = create("essence", 0xA45DE2);
        }

        if (Services.PLATFORM.isModLoaded(Constants.MEKANISM_ID)) {
            API.CONDUIT_TYPES.HEAT = create("heat", 0xFF961F);
            API.CONDUIT_TYPES.CHEMICALS = create("chemicals", 0xD5D927);
        }

        if (Services.PLATFORM.isModLoaded(Constants.AE2_ID)) {
            API.CONDUIT_TYPES.AE2 = create("ae2", 0xF0F0F0);
        }

        if (Services.PLATFORM.isModLoaded(Constants.RS_ID)) {
            API.CONDUIT_TYPES.RS = create("rs", 0xF0F0F0);
        }
    }

    private static void initConduitRoutes() {
        API.ROUTES.NEAREST = create("nearest", NearestRoute::new);
        API.ROUTES.ROUND_ROBIN = create("round_robin", RoundRobinRoute::new);
        API.ROUTES.RANDOM = create("random", RandomRoute::new);
    }

    private static void initSpeedUpgrade() {
        API.SPEED_UPGRADES.SLOW_4 = create("slow_4", 4f, 1 / 4f);
        API.SPEED_UPGRADES.SLOW_8 = create("slow_8", 8f, 1 / 8f);
        API.SPEED_UPGRADES.SPEEDUP_4 = create("speedup_4", 1 / 4f, 4);
        API.SPEED_UPGRADES.SPEEDUP_16 = create("speedup_16", 1 / 16f, 16);
        API.SPEED_UPGRADES.SPEEDUP_64 = create("speedup_64", 1 / 64f, 64);
    }

    private static void initFilters(){
        API.FILTERS.ENCHANTED_FILTER = createFilter("enchanted", EnchantedFilter::new);
        API.FILTERS.HAS_ENERGY_FILTER = createFilter("has_energy", HasEnergyFilter::new);
    }

    private static void initBlocks(){
        API.BLOCKS.CONDUIT = Services.PLATFORM.register(Registries.BLOCK,
                ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, "multiblock_conduit"),
                () -> new MultipartConduitBlock(BlockBehaviour.Properties.of().strength(0.8f)));

        API.ITEMS.CONDUIT = Services.PLATFORM.register(Registries.ITEM, API.BLOCKS.CONDUIT.key().location(),
                () -> new MultipartConduitItem(API.BLOCKS.CONDUIT.value(), new Item.Properties()));

        API.BLOCK_ENTITIES.CONDUIT = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE,
                API.BLOCKS.CONDUIT.key().location(),
                BlockEntityType.Builder.of(MultipartConduitBlockEntity::new, API.BLOCKS.CONDUIT.value())
                        .build(null));
    }

    //#endregion

    //region Helper methods

    private static Holder.Reference<IConduitType> create(String name, int color) {
        return Services.PLATFORM.register(API.REGISTRIES.CONDUIT_TYPES_REGISTRY_KEY,
                ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, name),
                () -> (IConduitType) () -> color);
    }

    private static Holder.Reference<IRoute<?>> create(String name, Supplier<IRoute<?>> routeSupplier) {
        return Services.PLATFORM.register(
                API.REGISTRIES.ROUTE_REGISTRY_KEY,
                ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, name),
                routeSupplier);
    }

    private static Holder.Reference<ISpeedUpgrade> create(String name, float delayMultiplayer, float transferMultiplier) {
        var item = new ISpeedUpgrade() {
            @Override
            public float getTicksDelayMultiplier(ITransferContext<?> ctx) {
                return delayMultiplayer;
            }

            @Override
            public float getTransferMultiplier(ITransferContext<?> ctx) {
                return transferMultiplier;
            }
        };

        return Services.PLATFORM.register(
                API.REGISTRIES.SPEED_UPGRADE_REGISTRY_KEY,
                ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, name),
                () -> item);
    }

    private static Holder.Reference<IFilter> createFilter(String name, Supplier<IFilter> filterSupplier) {
        return Services.PLATFORM.register(
                API.REGISTRIES.FILTER_REGISTRY_KEY,
                ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, name),
                filterSupplier);
    }

    //endregion
}
