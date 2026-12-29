package com.zenstudios.zenlib.internal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.zenstudios.zenlib.api.economy.EconomyResult;
import java.util.logging.Logger;
import org.bukkit.Server;
import org.bukkit.plugin.PluginManager;
import org.junit.jupiter.api.Test;

final class EconomyServiceTest {

  @Test
  void degradesGracefullyWhenVaultIsAbsent() {
    Server server = mock(Server.class);
    PluginManager pm = mock(PluginManager.class);
    when(server.getPluginManager()).thenReturn(pm);
    when(pm.getPlugin("Vault")).thenReturn(null);

    DefaultEconomyService service = new DefaultEconomyService(server, Logger.getAnonymousLogger());
    assertFalse(service.isAvailable());
    assertTrue(service.provider().isEmpty());
  }

  @Test
  void constructsAccurateEconomyResultStatuses() {
    EconomyResult ok = EconomyResult.success(25.0, 75.0);
    assertTrue(ok.isSuccess());
    assertEquals(EconomyResult.Status.SUCCESS, ok.status());

    EconomyResult low = EconomyResult.insufficientFunds(50.0, 10.0);
    assertFalse(low.isSuccess());
    assertEquals(EconomyResult.Status.INSUFFICIENT_FUNDS, low.status());

    EconomyResult unavailable = EconomyResult.providerUnavailable(10.0);
    assertEquals(EconomyResult.Status.PROVIDER_UNAVAILABLE, unavailable.status());
  }
}
