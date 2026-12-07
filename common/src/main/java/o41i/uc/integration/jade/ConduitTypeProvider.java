package o41i.uc.integration.jade;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import o41i.uc.Constants;
import o41i.uc.api.blockentity.ConduitBlockEntity;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

enum ConduitTypeProvider implements IBlockComponentProvider {
    INSTANCE;

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
        if (!(accessor.getBlockEntity() instanceof ConduitBlockEntity host)) return;
        host.types().stream().sorted().forEach(type -> tooltip.add(Component.translatableWithFallback(
                "conduit_kind." + type.getNamespace() + "." + type.getPath().replace('/', '.'),
                type.toString())));
    }

    @Override
    public ResourceLocation getUid() {
        return ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, "conduit_types");
    }
}
