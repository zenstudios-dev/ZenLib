package com.zenstudios.zenlib.api;

/**
 * Immutable snapshot describing the scheduling capabilities available on the active server runtime.
 *
 * <p>Thread-safe and immutable.
 *
 * @param globalScheduler whether the global region scheduler is available
 * @param regionScheduler whether the location/chunk region scheduler is available
 * @param entityScheduler whether per-entity schedulers are available
 * @param asyncScheduler whether the Paper asynchronous scheduler is available
 * @param regionizedMultithreading whether worlds tick on independent Folia regions
 */
public record SchedulerCapabilities(
    boolean globalScheduler,
    boolean regionScheduler,
    boolean entityScheduler,
    boolean asyncScheduler,
    boolean regionizedMultithreading) {}
