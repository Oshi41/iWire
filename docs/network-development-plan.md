# Universal Conduits — network development and release gates

Base: [0565218a78c6f94427e0b8d08af65e58fa14124e](https://github.com/Oshi41/universal_conduits/commit/0565218a78c6f94427e0b8d08af65e58fa14124e), master, 2026-12-07 06:45:46 UTC. Apply the archive to that checkout. No upstream commit was made.

**Status: development patch, not a production release.** Real Minecraft compilation, loader startup, GameTests and multiplayer validation were blocked by unavailable dependencies/network access in the execution environment. Experimental transfers are disabled by default; use only disposable test worlds. The HTML wizard is a design draft, not an installed Minecraft screen or rule engine.

## Ordered implementation plan and current status

1. Audit repository (done). `WorldNetworkAccess.connections()` returned no endpoints. The manager rebuilt all loaded components on dirty events and discarded unloaded membership. Chunk lifecycle hooks were not wired. Forge and NeoForge item wrappers ignored the requested logical amount on insert, risking over-insertion. Fluid wrappers lost variant metadata. Fabric energy and the external conduit kinds have no transport adapter.
2. Separate topology from activity (implemented, isolated tests passed). Each `(dimension, position, resource kind)` belongs to exactly one physical network. A multipart block may contain several different resource networks; no conversion or cross-kind transfer is implied. Merge larger known membership first, oldest creation order on ties. On a confirmed split, the largest component retains the UUID; deterministic tie breaking. Unloaded members and edges remain in the persisted topology, but are never traversable for transfers. On load, reconcile against real loaded blocks. Recompute only affected components when edges disappear, with early exit for redundant edges. Never force-load a chunk for routing.
3. Cache and invalidate (implemented, isolated tests passed). Coalesce dirty positions, filter unrelated changes, index known positions/chunks, update local adjacency and affected network views. Cache bounded source-distance BFS results per component; invalidate on topology/activity changes. Bounds: 32 source maps and 65,536 cached distance entries per component, not a global memory budget. Chunk hooks plus tracked-chunk polling reconcile activity. Endpoint discovery is event-dirty at the individual conduit face; topology, block-state, and initial-load changes mark only affected faces. There is no periodic endpoint rescan or staggered whole-network wrapper rebuild. No whole-volume scanning; actual large-world CPU and memory measurements remain required.
4. External access and resource conservation (partial). Discover external storage via the registered kind, on the machine-facing side, only for loaded positions, excluding conduit hosts. Correct Forge/NeoForge item amount semantics; reject metadata-bearing fluids rather than silently strip metadata. Keep legacy source/destination mode semantics and route checks. Actual adapters, double chests, capability invalidation, modded Containers and opaque slot/tank mappings need real tests. Some Fabric storage implementations expose no stable slot or empty insertion view. Native-capability-first fallback policy needs review. The legacy scheduler remains potentially O(sources × destinations), with per-source-slot limits. Partial commit recovery is still unsafe when rollback fails or a handler throws after mutation. Implement durable escrow, quarantine and reconciliation, and prove conservation before enabling transfers in production. No claim that all external inventory types now work.
5. Save and diagnostics (implemented, simulated round-trip passed). Dimension SavedData persists graph membership, edges, identities, creation order and cumulative statistics. Restore members dormant until validated. Stats include route calls, cache hits, searches, visited nodes, route/BFS elapsed nanoseconds, transfer calls/time/units, endpoint scans/time, topology changes, creation and last activity timestamps. Transfer units are resource-kind-specific; energy uses the same timing infrastructure. Timings are elapsed wall-clock durations, not measured thread CPU time. Probe item displays stats in chat. Periodic dirty marking schedules normal vanilla saves; this is not synchronous fsync or guaranteed crash durability. Real world restart and corrupted-save recovery need testing.
6. Concurrency (deliberately conservative). Loader lifecycle notifications can be queued onto the server thread. Topology, capabilities and commits remain server-thread confined: arbitrary external handlers are not assumed thread safe. Do not start a thread per network or let worker threads mutate the world. After profiling, consider a bounded shared executor for pure graph/route calculations on immutable snapshots, tagged with topology revision; discard stale results and revalidate on server thread before transfer. Async transfer itself is not implemented. Measure snapshot copying and scheduling cost before adopting it.
7. Rule engine (design only). Persistent operation UUID; WHO selector, WHERE selector, WHAT filter expression, IF condition expression, HOW transfer policy. Endpoints represent machine identity plus sided capability and optional stable slot; deduplicate aliases where possible. Any-network source means explicitly authorized suppliers, not every attached inventory. Keep operations inert if either endpoint is unavailable; preserve rule identities through merges/splits, suspend disconnected cross-component rules, never silently duplicate modules. Implement versioned codecs, server permission checks, bounded packets, authoritative inventory module escrow, scheduling, stock accounting, fair distribution, reserve/priority constraints and cycle prevention. Speed upgrades must not bypass conservation or configured budgets. Validate source and destination port compatibility on commit. Mod-specific integration is separate.
8. GUI (offline draft provided). Physical network view; drag source to destination, single-click request, double-click offer; buttons as alternatives. WHO/WHERE pages support machine/group/network/side/slot with simulated crafted selector modules. WHAT includes 54 ghost slots, tags, enchanted, durability, energy and components, with inversion and AND/OR (AND precedes OR). IF includes redstone and source/destination/network quantity, combined with AND in draft. HOW includes round robin, balance, priority, reserve, maintain stock and speed modules. REVIEW confirms a draft once. Items/fluids/energy examples; chemical/mana/essence disabled until adapters exist. This is sample geometry and simulated data, not actual world rendering. Implement server snapshot/delta packets, loaded-only view within 20 blocks, logical endpoint grouping and a Minecraft Screen after engine contract is stable. Fast path: drag → WHAT → review/activate; other pages optional. Filter items, selector items and speed upgrades are UI concepts only, not registered items in this patch.
9. Release validation (blocked here). Run real builds and tests on every loader, then performance and multiplayer regression suites. Do not remove the transfer safety flag until release gates pass.

## Configuration and probe

Forge and NeoForge register `universal_conduits-network.toml` with native mod configs and an IConfigScreen/ConfigScreenHandler entry. Fabric uses ModMenu and a native Fabric config screen, saving `universal_conduits-network.properties` under Fabric's config directory.

```properties
maxPathHops=2048
maxVisited=65536
statsFlushTicks=200
enableExperimentalTransfers=false
```

`maxPathHops` counts conduit-to-conduit edges, not visited nodes or a radial distance. The separate visit budget can reject an otherwise valid path in an extremely branching network; increase only after profiling. `statsFlushTicks` is the interval for marking SavedData dirty (normal world save writes it). Topology persistence uses a separate dirty mark on changes. Probe: `/give @s universal_conduits:network_probe`; right-click a conduit to inspect its selected kind, sneak-right-click to inspect all kinds in the host. Probe registration, recipe and texture are included but not tested in a live game.

For disposable-world legacy transfer testing only, set `enableExperimentalTransfers=true` and restart. Existing mode names: IMPORT extracts from an attached source into the network, EXPORT inserts from the network into a destination. Current parts default to IMPORT. No new in-game rule editor or mode configuration mechanism is wired; use existing NBT configuration in a controlled test fixture. Restore flag to false before using real worlds. This is a conservative safety decision, not a complete transport release.

## Test evidence and release checklist

Executed using OpenJDK 21.0.12.1:

- `bash scripts/test-network-core.sh`: seven suites, 173,128 assertions, including randomized graph mutation differential checking.
- `bash scripts/test-item-adapter-contract.sh`: 15 assertions per Forge/NeoForge adapter, 30 total; minimal API doubles.
- `python3 scripts/test-network-manager-contract.py`: 22 assertions; simulated Minecraft APIs, sided discovery, transfers, unload/reload, split/reconnect, replacement and in-memory NBT round-trip.
- `python3 scripts/test-fluid-adapter-contract.py`: 13 assertions per loader, 39 total; minimal API doubles.
- Browser script parsed with `node --check`; not a real Minecraft GUI test.

Total executed Java assertions: 173,219. These are assertions, not separate test cases, and not proof of actual loader compatibility. The adapter/manager scripts need the unchanged repository sources after applying the ZIP. Locally those sources were staged from the pinned GitHub revision.

Required release commands: `./gradlew :common:test :fabric:build :forge:build :neoforge:build`. Then run dedicated server and client/GameTests for each loader on Minecraft 1.21 / Java 21. Record loader version, seed, reproduction steps, profiler traces and outcomes. **Not run here**:

| Area | Acceptance test |
|---|---|
| Build and startup | All three builds, mixin startup, registry/probe recipe/model, dedicated server without client classes |
| External inventory | Chest, double chest, hopper, furnace top/side/bottom, modded capability invalidation and replacement; no hidden-side insertion |
| Items | Components, partial amount, rejected insertion, handler exceptions, durable recovery and conservation including restart |
| Fluids | Tank limits, opaque multi-tank routing, metadata variants, unit conversion; reject unsupported variants without loss |
| Energy | Source/sink semantics, max rate, dynamic handler replacement, timing; Fabric adapter unavailable until implemented |
| Topology | Larger/older merges, split UUIDs, repeated cycles, 2048/2049 hops, disconnected sides, overlapping resource kinds |
| Chunks | Unload bridge, no new chunk tickets/loads, revalidate on reload including changed dormant path, restart |
| Persistence | NBT disk round-trip, schema validation, partial/crash save behavior, corruption recovery |
| Performance | 1/100/1000/10000-node networks, stable/dirty bursts, many endpoints, cache hit rates, allocations, p50/p95/p99 tick duration, path and transfer elapsed time, memory cap |
| Security | Permission and packet validation, server-authoritative snapshots, no unauthorized inventory reads or writes |
| Rule runtime (future) | Module conservation, shared filters, exact side/slot, stock accounting, competing rules, cycles, merge/split migration, atomic activation |
| Minecraft GUI (future) | Actual block models, viewport ray/pointer selection, drag/drop, keyboard, cancel, confirmation, multiplayer sync |

No speedup percentage or production readiness is asserted without real baseline and after-patch measurements.
