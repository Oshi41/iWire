package o41i.uc.mixin;

import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.world.level.block.entity.BlockEntity;
import o41i.uc.api.blockentity.ConduitBlockEntity;
import o41i.uc.client.ConduitClusterRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Client-only renderer lookup shared by all three loaders. */
@Mixin(BlockEntityRenderDispatcher.class)
public abstract class ConduitRendererMixin {
    @Unique private static final ConduitClusterRenderer uc$renderer = new ConduitClusterRenderer();

    @Inject(method = "getRenderer(Lnet/minecraft/world/level/block/entity/BlockEntity;)Lnet/minecraft/client/renderer/blockentity/BlockEntityRenderer;",
            at = @At("HEAD"), cancellable = true)
    private <T extends BlockEntity> void uc$getRenderer(T entity, CallbackInfoReturnable<BlockEntityRenderer<T>> cir) {
        if (entity instanceof ConduitBlockEntity) {
            @SuppressWarnings("unchecked")
            BlockEntityRenderer<T> renderer = (BlockEntityRenderer<T>) (BlockEntityRenderer<?>) uc$renderer;
            cir.setReturnValue(renderer);
        }
    }
}
