package o41i.iW.integration.jade;

import net.minecraft.network.chat.Component;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import o41i.iW.Constants;
import o41i.iW.api.Api;
import o41i.iW.api.block.WireLayout;
import o41i.iW.api.blockentity.WireBlockEntity;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

enum WireTypeProvider implements IBlockComponentProvider {
    INSTANCE;

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
        if (!(accessor.getBlockEntity() instanceof WireBlockEntity host)) return;
        var pos = accessor.getPosition();
        var hit = accessor.getHitResult();
        var selection = WireLayout.select(accessor.getLevel(), pos, host.types(),
                hit.getLocation().subtract(pos.getX(), pos.getY(), pos.getZ()));
        if (selection == null) return;
        var kind = Api.WIRE_TYPES_REGISTRY.get(selection.type());
        if (kind == null) return;
        tooltip.add(Component.translatableWithFallback(
                "wire_kind." + selection.type().getNamespace() + "."
                        + selection.type().getPath().replace('/', '.'),
                selection.type().toString()));
        for (Direction direction : Direction.values()) {
            var neighborPos = pos.relative(direction);
            if (!accessor.getLevel().hasChunkAt(neighborPos)
                    || accessor.getLevel().getBlockEntity(neighborPos) instanceof WireBlockEntity
                    || kind.createFrom(accessor.getLevel(), neighborPos, direction.getOpposite()) == null) continue;
            tooltip.add(Component.translatable(
                    "tooltip.iwire.external_inventory",
                    Component.translatable("direction.iwire." + direction.getName()),
                    accessor.getLevel().getBlockState(neighborPos).getBlock().getName()));
        }
    }

    @Override
    public ResourceLocation getUid() {
        return ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, "wire_types");
    }
}
