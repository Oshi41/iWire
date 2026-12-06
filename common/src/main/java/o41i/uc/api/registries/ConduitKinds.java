package o41i.uc.api.registries;

import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import o41i.uc.Constants;
import o41i.uc.api.kind.EnergyKindConduit;
import o41i.uc.api.kind.FluidKindConduit;
import o41i.uc.api.kind.IConduitKind;
import o41i.uc.api.kind.ItemKindConduit;
import o41i.uc.platform.Services;

public class ConduitKinds {
    public static final Registry<IConduitKind<?>> REGISTRY = Services.PLATFORM.getRegistry(ResourceKey
            .createRegistryKey(ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, "conduit_kind")));


    public static final Holder<IConduitKind<?>> ITEMS = Registry.registerForHolder(REGISTRY,
            ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, "items"),
            new ItemKindConduit());

    public static final Holder<IConduitKind<?>> FLUID = Registry.registerForHolder(REGISTRY,
            ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, "fluid"),
            new FluidKindConduit());

    public static final Holder<IConduitKind<?>> ENERGY = Registry.registerForHolder(REGISTRY,
            ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, "energy"),
            new EnergyKindConduit());

}
