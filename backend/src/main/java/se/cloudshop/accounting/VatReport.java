package se.cloudshop.accounting;

import java.time.LocalDate;

/**
 * The VAT return for a period. The int amounts are the declared boxes in whole kronor: each
 * exact amount in ore is rounded once with {@link se.cloudshop.money.OreMath#DECLARATION_ROUNDING},
 * outputVat is the sum of the three declared output boxes and vatToPay is outputVat - inputVat.
 * The *Minor amounts are the exact balances in ore that the settlement voucher clears.
 * roundingDifferenceMinor = exact VAT to pay - declared vatToPay * 100; the settlement books it
 * on the ore rounding account.
 */
public record VatReport(
    LocalDate periodFrom,
    LocalDate periodTo,
    int outputVat,
    int inputVat,
    int vatToPay,
    boolean settled,
    int salesBase25,
    int outputVat25,
    int salesBase12,
    int outputVat12,
    int salesBase6,
    int outputVat6,
    long outputVat25Minor,
    long outputVat12Minor,
    long outputVat6Minor,
    long inputVatMinor,
    long roundingDifferenceMinor
) {
  public VatReport(LocalDate periodFrom, LocalDate periodTo, int outputVat, int inputVat, int vatToPay, boolean settled,
      int salesBase25, int outputVat25, int salesBase12, int outputVat12, int salesBase6, int outputVat6) {
    this(periodFrom, periodTo, outputVat, inputVat, vatToPay, settled, salesBase25, outputVat25, salesBase12, outputVat12,
        salesBase6, outputVat6, outputVat25 * 100L, outputVat12 * 100L, outputVat6 * 100L, inputVat * 100L, 0L);
  }

  public VatReport(LocalDate periodFrom, LocalDate periodTo, int outputVat, int inputVat, int vatToPay, boolean settled) {
    this(periodFrom, periodTo, outputVat, inputVat, vatToPay, settled, 0, outputVat, 0, 0, 0, 0);
  }
}
