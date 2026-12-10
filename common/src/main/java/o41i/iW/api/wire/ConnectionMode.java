package o41i.iW.api.wire;

public enum ConnectionMode {
    NONE,
    EXPORT,
    IMPORT;

    public ConnectionMode next() {
        return switch (this) {
            case NONE -> IMPORT;
            case IMPORT -> EXPORT;
            case EXPORT -> NONE;
        };
    }
}
