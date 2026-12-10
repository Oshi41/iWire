package o41i.iW.integration.jade;

import o41i.iW.api.block.MultipartWireBlock;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;

@WailaPlugin
public final class WireJadePlugin implements IWailaPlugin {
    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(WireTypeProvider.INSTANCE, MultipartWireBlock.class);
    }
}
