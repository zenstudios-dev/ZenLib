package com.zenstudios.zenlib.api.economy;

import com.zenstudios.zenlib.api.ExperimentalApi;
import org.bukkit.OfflinePlayer;

/**
 * Platform-isolated economy provider facade.
 *
 * <p><strong>Folia guidance:</strong> Third-party economy plugins vary in thread-safety; prefer
 * invoking player-scoped balance checks and withdrawals from the owning player's entity scheduler
 * unless the underlying provider explicitly documents async safety.
 */
@ExperimentalApi
public interface EconomyProvider {

  /** Human-readable name of the active economy implementation. */
  String name();

  /** Returns whether the underlying provider is enabled and accepting transactions. */
  boolean isAvailable();

  /** Returns the player's current balance. */
  double balance(OfflinePlayer player);

  /** Returns whether the player can afford {@code amount}. */
  boolean has(OfflinePlayer player, double amount);

  /** Withdraws {@code amount} from {@code player}, checking the provider's response explicitly. */
  EconomyResult withdraw(OfflinePlayer player, double amount);

  /** Deposits (refunds) {@code amount} to {@code player}, checking the provider's response. */
  EconomyResult deposit(OfflinePlayer player, double amount);

  /** Formats {@code amount} according to the provider's currency formatting rules. */
  String format(double amount);
}
