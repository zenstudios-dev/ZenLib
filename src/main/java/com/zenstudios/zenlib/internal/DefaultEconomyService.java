package com.zenstudios.zenlib.internal;

import com.zenstudios.zenlib.api.economy.EconomyProvider;
import com.zenstudios.zenlib.api.economy.EconomyResult;
import com.zenstudios.zenlib.api.economy.EconomyService;
import java.util.Objects;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;
import net.milkbowl.vault.economy.Economy;
import net.milkbowl.vault.economy.EconomyResponse;
import org.bukkit.OfflinePlayer;
import org.bukkit.Server;
import org.bukkit.plugin.RegisteredServiceProvider;

/**
 * Runtime-detected Vault economy service. Vault types are strictly isolated in {@link
 * VaultEconomyAdapter} so ZenLib runs cleanly when Vault is not installed.
 */
public final class DefaultEconomyService implements EconomyService {

  private final Server server;
  private final Logger logger;
  private volatile EconomyProvider activeProvider;

  public DefaultEconomyService(Server server, Logger logger) {
    this.server = Objects.requireNonNull(server, "server");
    this.logger = Objects.requireNonNull(logger, "logger");
    refresh();
  }

  @Override
  public Optional<EconomyProvider> provider() {
    EconomyProvider current = activeProvider;
    return current != null && current.isAvailable() ? Optional.of(current) : Optional.empty();
  }

  @Override
  public void refresh() {
    if (server.getPluginManager().getPlugin("Vault") == null) {
      activeProvider = null;
      return;
    }
    try {
      activeProvider = VaultEconomyAdapter.discover(server).orElse(null);
      if (activeProvider != null) {
        logger.info("ZenLib hooked Vault economy provider: " + activeProvider.name());
      } else {
        logger.warning("Vault is installed but no economy provider is currently registered.");
      }
    } catch (LinkageError | RuntimeException error) {
      activeProvider = null;
      logger.log(Level.WARNING, "Unable to hook Vault economy provider", error);
    }
  }

  /** Loaded only when Vault is present on the server classpath. */
  private static final class VaultEconomyAdapter implements EconomyProvider {
    private final Economy economy;

    private VaultEconomyAdapter(Economy economy) {
      this.economy = economy;
    }

    static Optional<EconomyProvider> discover(Server server) {
      RegisteredServiceProvider<Economy> registration =
          server.getServicesManager().getRegistration(Economy.class);
      if (registration == null) {
        return Optional.empty();
      }
      Economy provider = registration.getProvider();
      return provider == null ? Optional.empty() : Optional.of(new VaultEconomyAdapter(provider));
    }

    @Override
    public String name() {
      String name = economy.getName();
      return name == null || name.isBlank() ? "Vault" : name;
    }

    @Override
    public boolean isAvailable() {
      return economy.isEnabled();
    }

    @Override
    public double balance(OfflinePlayer player) {
      Objects.requireNonNull(player, "player");
      return economy.getBalance(player);
    }

    @Override
    public boolean has(OfflinePlayer player, double amount) {
      Objects.requireNonNull(player, "player");
      if (!Double.isFinite(amount) || amount <= 0.0) {
        return true;
      }
      return economy.has(player, amount);
    }

    @Override
    public EconomyResult withdraw(OfflinePlayer player, double amount) {
      Objects.requireNonNull(player, "player");
      if (!Double.isFinite(amount) || amount < 0.0) {
        return EconomyResult.failed(amount, 0.0, "Amount must be finite and non-negative");
      }
      if (amount == 0.0) {
        return EconomyResult.success(0.0, balance(player));
      }
      if (!isAvailable()) {
        return EconomyResult.providerUnavailable(amount);
      }
      if (!economy.has(player, amount)) {
        return EconomyResult.insufficientFunds(amount, economy.getBalance(player));
      }
      EconomyResponse response = economy.withdrawPlayer(player, amount);
      if (response == null) {
        return EconomyResult.failed(amount, economy.getBalance(player), "Null economy response");
      }
      return response.transactionSuccess()
          ? EconomyResult.success(response.amount, response.balance)
          : EconomyResult.failed(amount, response.balance, response.errorMessage);
    }

    @Override
    public EconomyResult deposit(OfflinePlayer player, double amount) {
      Objects.requireNonNull(player, "player");
      if (!Double.isFinite(amount) || amount < 0.0) {
        return EconomyResult.failed(amount, 0.0, "Amount must be finite and non-negative");
      }
      if (amount == 0.0) {
        return EconomyResult.success(0.0, balance(player));
      }
      if (!isAvailable()) {
        return EconomyResult.providerUnavailable(amount);
      }
      EconomyResponse response = economy.depositPlayer(player, amount);
      if (response == null) {
        return EconomyResult.failed(amount, economy.getBalance(player), "Null economy response");
      }
      return response.transactionSuccess()
          ? EconomyResult.success(response.amount, response.balance)
          : EconomyResult.failed(amount, response.balance, response.errorMessage);
    }

    @Override
    public String format(double amount) {
      String formatted = economy.format(amount);
      return formatted != null ? formatted : String.valueOf(amount);
    }
  }
}
