package shop.model;

/**
 * Contract for mutable domain entities that expose detached snapshots
 * to prevent external callers from mutating stored state (LSP).
 */
public interface Snapshotable<T> {
    T snapshot();
}
