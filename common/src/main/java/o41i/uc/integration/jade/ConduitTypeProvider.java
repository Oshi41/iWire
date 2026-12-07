package o41i.uc.integration.jade;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.Direction;
import o41i.uc.Constants;
import o41i.uc.api.Api;
import o41i.uc.api.blockentity.ConduitBlockEntity;
import o41i.uc.api.conduit.ConnectionMode;
import o41i.uc.api.conduit.IConduit;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

enum ConduitTypeProvider implements IBlockComponentProvider {
    INSTANCE;

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
        if (!(accessor.getBlockEntity() instanceof ConduitBlockEntity host)) return;
        host.types().stream().sorted().forEach(type -> {
            tooltip.add(Component.translatableWithFallback(
                    "conduit_kind." + type.getNamespace() + "." + type.getPath().replace('/', '.'),
                    type.toString()));
            IConduit conduit = host.getConduits().stream()
                    .filter(part -> part.conduitType().equals(type))
                    .findFirst().orElse(null);
            if (conduit == null) return;
            for (Direction direction : Direction.values()) {
                if (!conduit.connectionAvailable(direction)) continue;
                ConnectionMode mode = conduit.connectionMode(direction);
                tooltip.add(Component.translatable(
                        "tooltip.universal_conduits.connection_mode",
                        Component.translatable("direction.universal_conduits." + direction.getName()),
                        Component.translatable("connection_mode.universal_conduits."
                                + mode.name().toLowerCase(java.util.Locale.ROOT))
                ));
            }
            long rate = host.transferRate(type);
            var kind = Api.CONDUIT_TYPES_REGISTRY.get(type);
            if (kind != null) {
                tooltip.add(Component.translatable(
                        "tooltip.universal_conduits.transfer_rate", rate, kind.transferUnit()));
            }
        });
    }

    @Override
    public ResourceLocation getUid() {
        return ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, "conduit_types");
    }
}
