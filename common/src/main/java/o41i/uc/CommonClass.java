package o41i.uc;

import o41i.uc.api.Api;
import o41i.uc.platform.Services;

public class CommonClass {
    public static void init() {
        if (Services.PLATFORM.isModLoaded(Constants.MOD_ID)) {
            Api.init();
        }
    }

}
