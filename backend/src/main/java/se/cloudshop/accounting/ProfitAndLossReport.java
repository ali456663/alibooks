package se.cloudshop.accounting;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record ProfitAndLossReport(
    LocalDate periodFrom,
    LocalDate periodTo,
    List<ReportLine> revenue,
    List<ReportLine> expenses,
    BigDecimal totalRevenue,
    BigDecimal totalExpenses,
    BigDecimal result
) {
  public ProfitAndLossReport(List<ReportLine> revenue, List<ReportLine> expenses, BigDecimal totalRevenue, BigDecimal totalExpenses, BigDecimal result) {
    this(null, null, revenue, expenses, totalRevenue, totalExpenses, result);
  }
}
