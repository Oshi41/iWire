package o41i.iW.mixin;

import net.minecraft.server.level.ServerLevel;
import o41i.iW.api.capability.INetworkLevel;
import o41i.iW.api.network.WireNetworkManager;
import o41i.iW.api.network.WorldNetworkAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.BooleanSupplier;

@Mixin(ServerLevel.class)
public abstract class ServerLevelMixin implements INetworkLevel {

    @Unique
    private WireNetworkManager networkManager;

    @Override
    public WireNetworkManager getNetworkManager() {
        if (networkManager == null) {
            networkManager = new WireNetworkManager(
                    (ServerLevel) (Object) this,
                    new WorldNetworkAccess()
            );
        }

        return networkManager;
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void tickNetwork(
            BooleanSupplier hasTimeLeft,
            CallbackInfo ci
    ) {
        getNetworkManager().tick();
    }
}