package se.cloudshop.accounting;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import se.cloudshop.settings.SettingsService;

@Service
public class BalanceMinorService {
  private static final long MAX_JSON_INTEGER = 9_007_199_254_740_991L;
  static final String UNCLOSED_PRIOR_YEARS_LABEL = "Resultat fran tidigare ar utan bokslutsverifikat";
  private final TrialBalanceMinorService trialBalance;
  private final SettingsService settings;

  public BalanceMinorService(TrialBalanceMinorService trialBalance, SettingsService settings) {
    this.trialBalance = trialBalance;
    this.settings = settings;
  }

  @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
  public BalanceMinorReport create(LocalDate asOfDate) {
    int year = asOfDate == null ? LocalDate.now().getYear() : asOfDate.getYear();
    // Opening balances end before the report year; period movements cover the report year.
    TrialBalanceMinorReport balance = trialBalance.create(LocalDate.of(year, 1, 1), asOfDate);
    trialBalance.requireBalancedPeriodVouchers(null, asOfDate);
    List<BalanceMinorReport.Line> assets = new ArrayList<>();
    List<BalanceMinorReport.Line> liabilitiesAndEquity = new ArrayList<>();
    try {
      long totalAssets = 0;
      long totalLiabilitiesAndEquity = 0;
      long yearResult = 0;
      long unclosedPriorYearsResult = 0;
      for (TrialBalanceMinorReport.Line line : balance.lines()) {
        long debitBalance = Math.subtractExact(line.closingDebitMinor(), line.closingCreditMinor());
        char accountClass = line.accountNumber().charAt(0);
        if (accountClass == '1') {
          long amount = exact(debitBalance);
          assets.add(new BalanceMinorReport.Line(line.accountNumber(), line.accountName(), amount));
          totalAssets = exact(Math.addExact(totalAssets, amount));
        } else if (accountClass == '2') {
          long amount = exact(Math.negateExact(debitBalance));
          liabilitiesAndEquity.add(new BalanceMinorReport.Line(line.accountNumber(), line.accountName(), amount));
          totalLiabilitiesAndEquity = exact(Math.addExact(totalLiabilitiesAndEquity, amount));
        } else if (accountClass >= '3' && accountClass <= '8') {
          // Booked annual result vouchers (8999) net closed years to zero, so only
          // results that have not been moved to equity remain here.
          long openingDebitBalance = Math.subtractExact(line.openingDebitMinor(), line.openingCreditMinor());
          long periodDebitBalance = Math.subtractExact(line.periodDebitMinor(), line.periodCreditMinor());
          unclosedPriorYearsResult = exact(Math.subtractExact(unclosedPriorYearsResult, openingDebitBalance));
          yearResult = exact(Math.subtractExact(yearResult, periodDebitBalance));
        }
      }
      boolean limitedCompany = "LIMITED_COMPANY".equals(settings.getSettings().getCompanyType());
      if (unclosedPriorYearsResult != 0) {
        liabilitiesAndEquity.add(new BalanceMinorReport.Line(limitedCompany ? "2098" : "2010",
            UNCLOSED_PRIOR_YEARS_LABEL, unclosedPriorYearsResult));
        totalLiabilitiesAndEquity = exact(Math.addExact(totalLiabilitiesAndEquity, unclosedPriorYearsResult));
      }
      if (yearResult != 0) {
        liabilitiesAndEquity.add(new BalanceMinorReport.Line(limitedCompany ? "2099" : "2019",
            "Arets resultat", yearResult));
        totalLiabilitiesAndEquity = exact(Math.addExact(totalLiabilitiesAndEquity, yearResult));
      }
      return new BalanceMinorReport(asOfDate, balance.currencyCode(), balance.minorUnitExponent(),
          assets, liabilitiesAndEquity, totalAssets, totalLiabilitiesAndEquity,
          exact(Math.subtractExact(totalAssets, totalLiabilitiesAndEquity)));
    } catch (ArithmeticException exception) {
      throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
          "Balansrapportens belopp overskrider den exakta beloppsgransen. Rapporten har stoppats.");
    }
  }

  private static long exact(long amount) {
    if (amount < -MAX_JSON_INTEGER || amount > MAX_JSON_INTEGER) {
      throw new ArithmeticException("Amount cannot be represented as an exact JSON integer.");
    }
    return amount;
  }
}
