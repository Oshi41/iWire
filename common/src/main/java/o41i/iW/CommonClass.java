package o41i.iW;

import o41i.iW.api.Api;
import o41i.iW.platform.Services;

public class CommonClass {
    public static void init() {
        if (Services.PLATFORM.isModLoaded(Constants.MOD_ID)) {
            Api.init();
        }
    }

}
