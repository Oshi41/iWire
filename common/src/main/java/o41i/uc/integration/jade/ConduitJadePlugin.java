package o41i.uc.integration.jade;

import o41i.uc.api.block.MultipartConduitBlock;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;

@WailaPlugin
public final class ConduitJadePlugin implements IWailaPlugin {
    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(ConduitTypeProvider.INSTANCE, MultipartConduitBlock.class);
    }
}
