package o41i.iW.mixin;

import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.world.level.block.entity.BlockEntity;
import o41i.iW.api.blockentity.WireBlockEntity;
import o41i.iW.client.WireClusterRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Client-only renderer lookup shared by all three loaders. */
@Mixin(BlockEntityRenderDispatcher.class)
public abstract class WireRendererMixin {
    @Unique private static final WireClusterRenderer iwire$renderer = new WireClusterRenderer();

    @Inject(method = "getRenderer(Lnet/minecraft/world/level/block/entity/BlockEntity;)Lnet/minecraft/client/renderer/blockentity/BlockEntityRenderer;",
            at = @At("HEAD"), cancellable = true)
    private <T extends BlockEntity> void iwire$getRenderer(T entity, CallbackInfoReturnable<BlockEntityRenderer<T>> cir) {
        if (entity instanceof WireBlockEntity) {
            @SuppressWarnings("unchecked")
            BlockEntityRenderer<T> renderer = (BlockEntityRenderer<T>) (BlockEntityRenderer<?>) iwire$renderer;
            cir.setReturnValue(renderer);
        }
    }
}
