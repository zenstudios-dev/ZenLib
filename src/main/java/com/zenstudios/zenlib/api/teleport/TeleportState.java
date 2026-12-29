package com.zenstudios.zenlib.api.teleport;

import com.zenstudios.zenlib.api.ExperimentalApi;

/** Explicit lifecycle states for asynchronous teleportation operations. */
@ExperimentalApi
public enum TeleportState {
  REQUESTED,
  VALIDATING,
  PREPARING,
  WARMING_UP,
  EXECUTING,
  COMPLETED,
  CANCELLED,
  FAILED
}
