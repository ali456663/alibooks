package se.cloudshop.accounting;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record BalanceReport(
    LocalDate asOfDate,
    List<ReportLine> assets,
    List<ReportLine> liabilitiesAndEquity,
    BigDecimal totalAssets,
    BigDecimal totalLiabilitiesAndEquity,
    BigDecimal difference
) {
  public BalanceReport(List<ReportLine> assets, List<ReportLine> liabilitiesAndEquity, BigDecimal totalAssets, BigDecimal totalLiabilitiesAndEquity, BigDecimal difference) {
    this(null, assets, liabilitiesAndEquity, totalAssets, totalLiabilitiesAndEquity, difference);
  }
}
