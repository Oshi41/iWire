package o41i.uc.api.speed;

import o41i.uc.api.transfer.ITransferContext;

public interface ISpeedUpgrade {
    float getTicksDelayMultiplier(ITransferContext<?> ctx);
    float getTransferMultiplier(ITransferContext<?> ctx);
}
