package o41i.uc.api.network;

import o41i.uc.api.capability.UniStack;
import o41i.uc.api.Api;
import o41i.uc.api.conduit.ConnectionMode;
import o41i.uc.api.kind.IConduitKind;
import o41i.uc.Constants;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

final class ConduitTransfer {
    private ConduitTransfer() {}

    static void transfer(ConduitNetwork network) {
        if (network.conduits().isEmpty()) return;
        var type = network.conduits().get(0).conduitType();
        IConduitKind<?> kind = Api.CONDUIT_TYPES_REGISTRY.get(type);
        if (kind == null) return;
        transferTyped(network, kind.transferLimitPerTick(), kind);
    }

    static <T> void transferTyped(ConduitNetwork network, long transferLimit,
                                  IConduitKind<T> kind) {
        List<IConnection<?>> imports = new ArrayList<>();
        List<IConnection<?>> exports = new ArrayList<>();
        for (IConnection<?> connection : network.connections()) {
            if (connection.mode() == ConnectionMode.IMPORT) imports.add(connection);
            else if (connection.mode() == ConnectionMode.EXPORT) exports.add(connection);
        }

        exports.sort(Comparator.<IConnection<?>>comparingInt(IConnection::priority).reversed()
                .thenComparing(connection -> connection.pos().asLong())
                .thenComparingInt(connection -> connection.direction().ordinal())
                .thenComparingInt(IConnection::slot));

        for (IConnection<?> source : imports) {
            @SuppressWarnings("unchecked")
            IConnection<T> typedSource = (IConnection<T>) source;
            transferSlot(typedSource, source.slot(), exports, transferLimit, kind);
        }
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static <T> void transferSlot(IConnection<T> source, int sourceSlot,
                                         List<IConnection<?>> exports, long transferLimit,
                                         IConduitKind<T> kind) {
        var sourceCap = source.storageCap();
        UniStack<T> available = sourceCap.getStack(sourceSlot);
        if (available == null || available.isEmpty()) return;

        long remaining = Math.min(available.getAmount(), transferLimit);
        for (IConnection<?> rawDestination : exports) {
            IConnection<T> destination = (IConnection<T>) rawDestination;
            if (remaining <= 0 || source.pos().equals(destination.pos())) continue;

            var destinationCap = destination.storageCap();
            int destinationSlot = destination.slot();
            UniStack<T> current = destinationCap.getStack(destinationSlot);
            if (current != null && !current.isEmpty()
                    && !kind.matches(available, current)) continue;

            long requestedAmount = Math.min(remaining, transferLimit);
            UniStack<T> requested = available.withAmount(requestedAmount);
            long extractable = sourceCap.simulateExtract(sourceSlot, requested);
            if (extractable <= 0) break;
            requested = requested.withAmount(Math.min(requestedAmount, extractable));
            long insertable = destinationCap.simulateInsert(destinationSlot, requested);
            if (insertable <= 0) continue;
            requested = requested.withAmount(Math.min(requested.getAmount(), insertable));

            UniStack<T> extracted = sourceCap.extract(sourceSlot, requested);
            if (extracted == null || extracted.isEmpty()) break;

            UniStack<T> inserted = destinationCap.insert(destinationSlot, extracted);
            long insertedAmount = inserted == null || inserted.isEmpty()
                    ? 0 : Math.min(extracted.getAmount(), inserted.getAmount());
            long uninsertedAmount = extracted.getAmount() - insertedAmount;

            if (uninsertedAmount > 0) {
                UniStack<T> restored = sourceCap.insert(sourceSlot, extracted.withAmount(uninsertedAmount));
                long restoredAmount = restored == null || restored.isEmpty()
                        ? 0 : Math.min(uninsertedAmount, restored.getAmount());
                if (restoredAmount < uninsertedAmount) {
                    Constants.LOG.error("Could not restore {} units after a partial conduit transfer from {} to {}",
                            uninsertedAmount - restoredAmount, source.pos(), destination.pos());
                }
            }

            if (insertedAmount > 0) {
                source.recordTransfer(insertedAmount);
                destination.recordTransfer(insertedAmount);
                remaining -= insertedAmount;
            } else {
                break;
            }
        }
    }
}
