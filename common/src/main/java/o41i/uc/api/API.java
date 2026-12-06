package o41i.uc.api;

import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ConduitBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import o41i.uc.Constants;
import o41i.uc.api.conduit.IConduit;
import o41i.uc.api.conduit.IConduitType;
import o41i.uc.api.filter.IFilter;
import o41i.uc.api.route.IRoute;
import o41i.uc.api.speed.ISpeedUpgrade;
import o41i.uc.impl.block.MultipartConduitBlockEntity;
import o41i.uc.impl.multipart.ConduitParts;
import o41i.uc.platform.Services;

import java.util.function.Supplier;

public class API {
    public static UcRegistries REGISTRIES = new UcRegistries();
    public static ConduitTypes CONDUIT_TYPES = new ConduitTypes();
    public static Routes ROUTES = new Routes();
    public static SpeedUpgrades SPEED_UPGRADES = new SpeedUpgrades();
    public static Filters FILTERS = new Filters();
    public static Blocks BLOCKS = new Blocks();
    public static Items ITEMS = new Items();
    public static BlockEntities BLOCK_ENTITIES = new BlockEntities();

    public static class UcRegistries {
        public final ResourceKey<Registry<IConduitType>> CONDUIT_TYPES_REGISTRY_KEY = create("conduit_type");
        public final ResourceKey<Registry<IConduit<?>>> CONDUIT_REGISTRY_KEY = create("conduit");
        public final ResourceKey<Registry<IFilter>> FILTER_REGISTRY_KEY = create("filter");
        public final ResourceKey<Registry<IRoute<?>>> ROUTE_REGISTRY_KEY = create("route");
        public final ResourceKey<Registry<ISpeedUpgrade>> SPEED_UPGRADE_REGISTRY_KEY = create("speed_upgrade");

        private UcRegistries() {
        }

        private static <T> ResourceKey<Registry<T>> create(String name) {
            ResourceKey<Registry<T>> key = ResourceKey.createRegistryKey(ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, name));
            // call create registry
            Services.PLATFORM.createRegistry(key);
            return key;
        }
    }

    public static class ConduitTypes {
        public Holder.Reference<IConduitType> ITEMS;
        public Holder.Reference<IConduitType> FLUIDS;
        public Holder.Reference<IConduitType> ENERGY;
        public Holder.Reference<IConduitType> REDSTONE;
        public Holder.Reference<IConduitType> MANA;
        public Holder.Reference<IConduitType> ESSENCE;
        public Holder.Reference<IConduitType> HEAT;
        public Holder.Reference<IConduitType> CHEMICALS;
        public Holder.Reference<IConduitType> AE2;
        public Holder.Reference<IConduitType> RS;

        public ResourceLocation firstMissing(ConduitParts parts) {
            for (ResourceLocation id : Services.PLATFORM.createRegistry(API.REGISTRIES.CONDUIT_TYPES_REGISTRY_KEY).keySet()) {
                if (!parts.contains(id))
                    return id;
            }

            return null;
        }

        private ConduitTypes() {
        }
    }

    public static class Routes {
        public Holder.Reference<IRoute<?>> ROUND_ROBIN;
        public Holder.Reference<IRoute<?>> RANDOM;
        public Holder.Reference<IRoute<?>> NEAREST;

        private Routes() {
        }
    }

    public static class SpeedUpgrades {
        public Holder.Reference<ISpeedUpgrade> SLOW_4;
        public Holder.Reference<ISpeedUpgrade> SLOW_8;
        public Holder.Reference<ISpeedUpgrade> SPEEDUP_4;
        public Holder.Reference<ISpeedUpgrade> SPEEDUP_16;
        public Holder.Reference<ISpeedUpgrade> SPEEDUP_64;

        private SpeedUpgrades() {
        }
    }

    public static class Filters {
        public Holder.Reference<IFilter> ENCHANTED_FILTER;
        public Holder.Reference<IFilter> HAS_ENERGY_FILTER;

        private Filters() {
        }
    }

    public static class Blocks {
        public Holder.Reference<Block> CONDUIT;

        private Blocks() {
        }
    }

    public static class Items {
        public Holder.Reference<Item> CONDUIT;

        private Items() {
        }
    }

    public static class BlockEntities {
        public BlockEntityType<MultipartConduitBlockEntity> CONDUIT;

        private BlockEntities() {
        }
    }
}
