package o41i.iW.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.core.BlockPos;
import o41i.iW.api.blockentity.WireBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MultiPlayerGameMode.class)
public abstract class WireMiningClientMixin {
    @Inject(method = "destroyBlock", at = @At("HEAD"), cancellable = true)
    private void iwire$keepCluster(BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        var level = Minecraft.getInstance().level;
        if (level != null && level.getBlockEntity(pos) instanceof WireBlockEntity host
                && host.types().size() > 1) cir.setReturnValue(true);
    }
}
