package com.zenstudios.zenlib.api;

/** Handle to a task scheduled through {@link ZenScheduler}. */
public interface ScheduledTask {

  /** Requests cancellation of this task if it has not already completed. */
  void cancel();

  /**
   * Returns whether this task has been cancelled.
   *
   * @return {@code true} if cancelled
   */
  boolean isCancelled();
}
