package o41i.uc.integration.jade;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.Direction;
import o41i.uc.Constants;
import o41i.uc.api.block.ConduitLayout;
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
        var pos = accessor.getPosition();
        var hit = accessor.getHitResult();
        var selection = ConduitLayout.select(accessor.getLevel(), pos, host.types(),
                hit.getLocation().subtract(pos.getX(), pos.getY(), pos.getZ()));
        if (selection == null) return;

        IConduit conduit = host.getConduits().stream()
                .filter(part -> part.conduitType().equals(selection.type()))
                .findFirst().orElse(null);
        if (conduit == null) return;
        tooltip.add(Component.translatableWithFallback(
                "conduit_kind." + selection.type().getNamespace() + "."
                        + selection.type().getPath().replace('/', '.'),
                selection.type().toString()));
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
    }

    @Override
    public ResourceLocation getUid() {
        return ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, "conduit_types");
    }
}
