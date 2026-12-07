package o41i.uc.integration.jade;

import net.minecraft.network.chat.Component;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import o41i.uc.Constants;
import o41i.uc.api.block.ConduitLayout;
import o41i.uc.api.blockentity.ConduitBlockEntity;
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
            var neighborPos = pos.relative(direction);
            if (!accessor.getLevel().hasChunkAt(neighborPos)
                    || !(accessor.getLevel().getBlockEntity(neighborPos) instanceof ConduitBlockEntity neighbor)
                    || !neighbor.contains(selection.type())) continue;
            tooltip.add(Component.translatable(
                    "tooltip.universal_conduits.conduit_link",
                    Component.translatable("direction.universal_conduits." + direction.getName()),
                    Component.translatable(conduit.connectionDisconnected(direction)
                            ? "connection_status.universal_conduits.disconnected"
                            : "connection_status.universal_conduits.connected")));
        }
    }

    @Override
    public ResourceLocation getUid() {
        return ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, "conduit_types");
    }
}
