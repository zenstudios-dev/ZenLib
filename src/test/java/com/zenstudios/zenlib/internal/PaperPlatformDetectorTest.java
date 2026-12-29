package com.zenstudios.zenlib.internal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.zenstudios.zenlib.api.PlatformCapability;
import com.zenstudios.zenlib.api.PlatformInfo;
import com.zenstudios.zenlib.api.PlatformType;
import com.zenstudios.zenlib.api.SchedulerCapabilities;
import org.junit.jupiter.api.Test;

final class PaperPlatformDetectorTest {

  @Test
  void detectsPaperPurpurAndFoliaPlatformsWithCapabilities() {
    PlatformInfo paper =
        PaperPlatformDetector.detect("Paper", "git-Paper-93", "26.4.1", 25, false, true, true);
    assertEquals(PlatformType.PAPER, paper.type());
    assertTrue(paper.hasCapability(PlatformCapability.FOLIA_SCHEDULERS));
    assertFalse(paper.hasCapability(PlatformCapability.REGIONIZED_MULTITHREADING));
    assertTrue(paper.hasCapability(PlatformCapability.LIFECYCLE_EVENTS));
    assertTrue(paper.hasCapability(PlatformCapability.ASYNC_CHUNK_LOADING));

    SchedulerCapabilities paperCaps = PaperPlatformDetector.schedulerCapabilities(paper);
    assertTrue(paperCaps.regionScheduler());
    assertFalse(paperCaps.regionizedMultithreading());

    PlatformInfo purpur =
        PaperPlatformDetector.detect("Purpur", "git-Purpur-2669", "26.4.1", 25, false, true, true);
    assertEquals(PlatformType.PURPUR, purpur.type());
    assertFalse(purpur.hasCapability(PlatformCapability.REGIONIZED_MULTITHREADING));

    PlatformInfo folia =
        PaperPlatformDetector.detect("Folia", "git-Folia-31", "26.3", 25, true, true, true);
    assertEquals(PlatformType.FOLIA, folia.type());
    assertTrue(folia.hasCapability(PlatformCapability.REGIONIZED_MULTITHREADING));

    SchedulerCapabilities foliaCaps = PaperPlatformDetector.schedulerCapabilities(folia);
    assertTrue(foliaCaps.regionizedMultithreading());
    assertTrue(foliaCaps.entityScheduler());
  }

  @Test
  void handlesUnknownPlatformWithoutPaperCapabilities() {
    PlatformInfo unknown =
        PaperPlatformDetector.detect("Custom", "1.0", "1.21", 21, false, false, false);
    assertEquals(PlatformType.UNKNOWN, unknown.type());
    assertFalse(unknown.hasCapability(PlatformCapability.FOLIA_SCHEDULERS));
    assertFalse(unknown.hasCapability(PlatformCapability.ADVENTURE_NATIVE));
  }
}
