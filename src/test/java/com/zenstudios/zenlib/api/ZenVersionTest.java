package com.zenstudios.zenlib.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

final class ZenVersionTest {

  @Test
  void parsesStandardAndPreReleaseVersions() {
    ZenVersion snapshot = ZenVersion.parse("0.1.0-SNAPSHOT");
    assertEquals(0, snapshot.major());
    assertEquals(1, snapshot.minor());
    assertEquals(0, snapshot.patch());
    assertEquals("SNAPSHOT", snapshot.preRelease());
    assertEquals("0.1.0-SNAPSHOT", snapshot.toString());

    ZenVersion tagged = ZenVersion.parse("v1.2.3+mc1.21");
    assertEquals(new ZenVersion(1, 2, 3, ""), tagged);
  }

  @Test
  void rejectsInvalidVersionStrings() {
    assertThrows(IllegalArgumentException.class, () -> ZenVersion.parse("1.2"));
    assertThrows(IllegalArgumentException.class, () -> ZenVersion.parse("invalid"));
    assertThrows(IllegalArgumentException.class, () -> new ZenVersion(-1, 0, 0, ""));
  }

  @Test
  void enforcesSemanticCompatibilityRules() {
    ZenVersion zeroOneZero = ZenVersion.parse("0.1.0");
    ZenVersion zeroOneTwo = ZenVersion.parse("0.1.2-SNAPSHOT");
    ZenVersion zeroTwoZero = ZenVersion.parse("0.2.0");

    assertTrue(zeroOneTwo.isCompatibleWith(zeroOneZero));
    assertFalse(zeroTwoZero.isCompatibleWith(zeroOneZero));
    assertFalse(zeroOneZero.isCompatibleWith(zeroOneTwo));

    ZenVersion oneTwoZero = ZenVersion.parse("1.2.0");
    ZenVersion oneZeroZero = ZenVersion.parse("1.0.0");
    ZenVersion twoZeroZero = ZenVersion.parse("2.0.0");

    assertTrue(oneTwoZero.isCompatibleWith(oneZeroZero));
    assertFalse(oneZeroZero.isCompatibleWith(oneTwoZero));
    assertFalse(twoZeroZero.isCompatibleWith(oneZeroZero));
  }

  @Test
  void ordersPreReleasesBeforeStableReleases() {
    ZenVersion snapshot = ZenVersion.parse("1.0.0-SNAPSHOT");
    ZenVersion stable = ZenVersion.parse("1.0.0");
    assertTrue(snapshot.compareTo(stable) < 0);
    assertTrue(stable.compareTo(snapshot) > 0);
  }
}
