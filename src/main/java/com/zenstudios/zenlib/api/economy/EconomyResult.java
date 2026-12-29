package com.zenstudios.zenlib.api.economy;

import com.zenstudios.zenlib.api.ExperimentalApi;
import java.util.Objects;

/**
 * Immutable outcome of an economy withdrawal or refund operation.
 *
 * @param status categorical transaction status
 * @param amount requested transaction amount
 * @param balance resulting player balance (if reported by provider)
 * @param errorMessage diagnostic message on failure (empty on success)
 */
@ExperimentalApi
public record EconomyResult(Status status, double amount, double balance, String errorMessage) {

  public enum Status {
    SUCCESS,
    INSUFFICIENT_FUNDS,
    PROVIDER_UNAVAILABLE,
    TRANSACTION_FAILED
  }

  public EconomyResult {
    Objects.requireNonNull(status, "status");
    errorMessage = errorMessage == null ? "" : errorMessage;
  }

  public boolean isSuccess() {
    return status == Status.SUCCESS;
  }

  public static EconomyResult success(double amount, double balance) {
    return new EconomyResult(Status.SUCCESS, amount, balance, "");
  }

  public static EconomyResult insufficientFunds(double amount, double balance) {
    return new EconomyResult(Status.INSUFFICIENT_FUNDS, amount, balance, "Insufficient funds");
  }

  public static EconomyResult providerUnavailable(double amount) {
    return new EconomyResult(
        Status.PROVIDER_UNAVAILABLE, amount, 0.0, "No economy provider is available");
  }

  public static EconomyResult failed(double amount, double balance, String message) {
    return new EconomyResult(
        Status.TRANSACTION_FAILED,
        amount,
        balance,
        message == null || message.isBlank() ? "Economy transaction failed" : message);
  }
}
