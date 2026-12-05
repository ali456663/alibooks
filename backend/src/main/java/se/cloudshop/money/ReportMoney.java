package se.cloudshop.money;

import java.math.BigDecimal;

/**
 * Turns exact ore (long) into the kronor value a report shows. Reports sum in ore
 * and convert once, here; nothing is rounded, so 1250.50 SEK stays 1250.50.
 */
public final class ReportMoney {
  private ReportMoney() {
  }

  public static BigDecimal kronor(long amountMinor) {
    return BigDecimal.valueOf(amountMinor, 2);
  }

  /**
   * Text for messages, hashes and fingerprints that existed when reports were whole
   * kronor. Whole kronor keep their old form ("1250"), so earlier receipts still
   * verify; amounts with ore get the exact form ("1250.50").
   */
  public static String text(long amountMinor) {
    return amountMinor % 100L == 0L ? String.valueOf(amountMinor / 100L) : kronor(amountMinor).toPlainString();
  }

  public static String text(BigDecimal kronor) {
    return text(kronor.movePointRight(2).longValueExact());
  }

  /** SIE 4 amount: point as decimal separator, always two decimals. */
  public static String sieAmount(long amountMinor) {
    return kronor(amountMinor).toPlainString();
  }
}
