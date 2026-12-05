package se.cloudshop.money;

import java.math.BigDecimal;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/**
 * Money at the API edge: request amounts in kronor with at most two decimals become
 * exact ore, and the whole-krona audit column gets the declaration-rounded amount
 * with the exact total kept in the audit message.
 */
public final class RequestMoney {

  private RequestMoney() {
  }

  /** Kronor with at most two decimals to ore; anything else is a 400, never rounded. */
  public static long minor(BigDecimal kronor, String field) {
    if (kronor == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, field + " is required.");
    }
    try {
      return OreMath.toMinor(kronor);
    } catch (IllegalArgumentException | ArithmeticException exception) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, field + " must have at most two decimals.");
    }
  }

  /** The audit log's amount column holds whole kronor: ore are rounded with the declaration rule. */
  public static int auditKronor(long amountMinor) {
    return Math.toIntExact(OreMath.declaredKronor(amountMinor));
  }

  /** " (exact total 123.40 SEK)" when the amount has ore, otherwise "". */
  public static String exactNote(long amountMinor) {
    return amountMinor % 100 == 0 ? "" : " (exact total " + ReportMoney.text(amountMinor) + " SEK)";
  }

  /** Kronor text for CSV exports: "125" for whole kronor, "125.50" with ore. */
  public static String csv(long amountMinor) {
    return ReportMoney.text(amountMinor);
  }
}
