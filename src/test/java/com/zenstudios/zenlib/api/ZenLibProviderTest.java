package com.zenstudios.zenlib.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

import com.zenstudios.zenlib.api.economy.EconomyService;
import com.zenstudios.zenlib.api.teleport.TeleportService;
import com.zenstudios.zenlib.internal.DefaultCooldownService;
import com.zenstudios.zenlib.internal.DefaultServiceRegistry;
import com.zenstudios.zenlib.internal.DefaultZenLibApi;
import com.zenstudios.zenlib.internal.LifecycleCoordinator;
import com.zenstudios.zenlib.internal.YamlConfigService;
import com.zenstudios.zenlib.internal.YamlMessageService;
import java.util.Set;
import java.util.logging.Logger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

final class ZenLibProviderTest {

  private ZenLibProvider.Registration registration;

  @AfterEach
  void tearDown() {
    if (registration != null) {
      registration.close();
      registration = null;
    }
  }

  @Test
  void throwsClearDiagnosticWhenUnloaded() {
    IllegalStateException error = assertThrows(IllegalStateException.class, ZenLibProvider::get);
    assertTrue(error.getMessage().contains("ZenLib is not loaded"));
    assertTrue(ZenLibProvider.find().isEmpty());
  }

  @Test
  void validatesApiCompatibilityAndExclusiveRegistrationHandle() {
    PlatformInfo platform =
        new PlatformInfo(PlatformType.PAPER, "26.4.1", "Paper", "26.4.1", 25, Set.of());
    DefaultServiceRegistry registry = new DefaultServiceRegistry();
    ZenScheduler scheduler = mock(ZenScheduler.class);
    ZenLibApi api =
        new DefaultZenLibApi(
            ZenVersion.parse("0.1.0-SNAPSHOT"),
            platform,
            scheduler,
            registry,
            new YamlConfigService(),
            new YamlMessageService(),
            new DefaultCooldownService(),
            mock(EconomyService.class),
            mock(TeleportService.class),
            new LifecycleCoordinator(registry, scheduler, Logger.getAnonymousLogger()));
    registration = ZenLibProvider.register(api);

    assertSame(api, ZenLibProvider.requireCompatible(ZenVersion.parse("0.1.0")));
    assertEquals(ZenVersion.parse("0.1.0-SNAPSHOT"), ZenLibProvider.get().apiVersion());
    assertThrows(IllegalStateException.class, () -> ZenLibProvider.register(api));

    IllegalStateException incompatible =
        assertThrows(
            IllegalStateException.class,
            () -> ZenLibProvider.requireCompatible(ZenVersion.parse("0.2.0")));
    assertTrue(incompatible.getMessage().contains("Incompatible ZenLib API version"));

    registration.close();
    assertTrue(ZenLibProvider.find().isEmpty());
  }
}
