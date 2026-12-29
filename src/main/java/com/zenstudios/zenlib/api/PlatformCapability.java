package com.zenstudios.zenlib.api;

/** Runtime server capabilities probed by ZenLib to guide compatibility adapters. */
public enum PlatformCapability {
  /** Paper and Folia global, region, entity, and async schedulers are available. */
  FOLIA_SCHEDULERS,
  /** Server executes worlds on regionized multithreaded tick loops (Folia). */
  REGIONIZED_MULTITHREADING,
  /** Paper LifecycleEvents command and plugin lifecycle APIs are available. */
  LIFECYCLE_EVENTS,
  /** Asynchronous chunk loading APIs are available on {@code World}. */
  ASYNC_CHUNK_LOADING,
  /** Native Adventure component support is provided by the server platform. */
  ADVENTURE_NATIVE
}
