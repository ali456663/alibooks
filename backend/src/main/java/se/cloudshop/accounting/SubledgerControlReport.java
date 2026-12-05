package se.cloudshop.accounting;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record SubledgerControlReport(LocalDate asOf, String accountingMethod, String status,
    List<AccountResult> accounts) {
  public record AccountResult(String accountNumber, BigDecimal subledgerBalance, BigDecimal ledgerBalance,
      BigDecimal difference, String status, int unlinkedEntryCount, int undatedEntryCount,
      List<InvoiceDifference> differences) {}

  public record InvoiceDifference(Long invoiceId, BigDecimal subledgerBalance, BigDecimal ledgerBalance, BigDecimal difference) {}
}
