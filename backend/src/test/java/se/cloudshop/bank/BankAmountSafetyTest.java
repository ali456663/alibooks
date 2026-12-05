package se.cloudshop.bank;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import se.cloudshop.accounting.Account;
import se.cloudshop.accounting.JournalEntry;
import se.cloudshop.accounting.JournalEntryRepository;

class BankAmountSafetyTest {
  private final JournalEntryRepository journal = mock(JournalEntryRepository.class);
  private final BankReconciliationEntryRepository bank = mock(BankReconciliationEntryRepository.class);
  private final BankReconciliationService service = new BankReconciliationService(bank, journal);

  @Test
  void totalsAboveTheOldIntegerLimitAreReportedExactly() {
    when(journal.findAll()).thenReturn(List.of(entry(Integer.MAX_VALUE), entry(1)));
    when(bank.findAll()).thenReturn(List.of(row(Integer.MAX_VALUE), row(1)));
    var report = service.createReport(null, null);
    assertThat(report.ledgerMovement()).isEqualByComparingTo(new BigDecimal("2147483648"));
    assertThat(report.reconciledMovement()).isEqualByComparingTo(new BigDecimal("2147483648"));
    assertThat(report.difference()).isEqualByComparingTo(BigDecimal.ZERO);
  }

  @Test
  void largeDifferenceIsReportedInsteadOfOverflowing() {
    when(journal.findAll()).thenReturn(List.of(entry(Integer.MAX_VALUE)));
    when(bank.findAll()).thenReturn(List.of(row(-1)));
    var report = service.createReport(null, null);
    assertThat(report.difference()).isEqualByComparingTo(new BigDecimal("2147483648"));
    assertThat(report.criticalIssueCount()).isPositive();
  }

  @Test
  void negativeMovementIsNotClampedToZero() {
    when(journal.findAll()).thenReturn(List.of(entry(-300)));
    BankReconciliationEntry bankRow = row(-300);
    when(bank.findAll()).thenReturn(List.of(bankRow));
    var report = service.createReport(null, null);
    assertThat(report.ledgerMovement()).isEqualByComparingTo("-300");
    assertThat(report.reconciledMovement()).isEqualByComparingTo("-300");
    assertThat(report.difference()).isEqualByComparingTo(BigDecimal.ZERO);
    assertThat(bankRow.getAmountMinor()).isEqualTo(-30000L);
  }

  @Test
  void oreInLedgerAndBankRowIsReconciledExactly() {
    JournalEntry ledger = JournalEntry.ofMinor(new Account("1930", "Bank"), "M-1", 0L, 10025L, "Lev", LocalDate.now());
    org.springframework.test.util.ReflectionTestUtils.setField(ledger, "id", 41L);
    when(journal.findAll()).thenReturn(List.of(ledger));
    BankReconciliationEntry bankRow = new BankReconciliationEntry(new CreateBankReconciliationEntryRequest(
        "test", LocalDate.now(), "Lev", "ref", new BigDecimal("-100.25"), "manual", "booked", "Test"));
    bankRow.linkJournalEntry(ledger);
    when(bank.findAll()).thenReturn(List.of(bankRow));
    var report = service.createReport(null, null);
    assertThat(report.ledgerMovement()).isEqualByComparingTo("-100.25");
    assertThat(report.reconciledMovement()).isEqualByComparingTo("-100.25");
    assertThat(report.difference()).isEqualByComparingTo(BigDecimal.ZERO);
    assertThat(report.criticalIssueCount()).isZero();
  }

  @Test
  void oreDifferenceIsReportedAsCritical() {
    when(journal.findAll()).thenReturn(List.of(entry(100)));
    BankReconciliationEntry bankRow = new BankReconciliationEntry(new CreateBankReconciliationEntryRequest(
        "test", LocalDate.now(), "Test", "ref", new BigDecimal("99.99"), "manual", "booked", "Test"));
    when(bank.findAll()).thenReturn(List.of(bankRow));
    var report = service.createReport(null, null);
    assertThat(report.difference()).isEqualByComparingTo("0.01");
    assertThat(report.criticalIssueCount()).isPositive();
  }

  @Test
  void stopsWhenBankShadowContradictsAmount() {
    when(journal.findAll()).thenReturn(List.of(entry(100)));
    BankReconciliationEntry bankRow = row(100);
    org.springframework.test.util.ReflectionTestUtils.setField(bankRow, "amountMinor", 10050L);
    when(bank.findAll()).thenReturn(List.of(bankRow));

    assertThatThrownBy(() -> service.createReport(null, null))
        .isInstanceOfSatisfying(ResponseStatusException.class,
            exception -> assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.CONFLICT));
  }

  private JournalEntry entry(int amount) {
    return new JournalEntry(null, new Account("1930", "Bank"), "M-1", Math.max(amount, 0), Math.max(-amount, 0), "Test", LocalDate.now());
  }

  private BankReconciliationEntry row(int amount) {
    return new BankReconciliationEntry(new CreateBankReconciliationEntryRequest("test", LocalDate.now(), "Test", "ref", amount, "manual", "booked", "Test"));
  }
}
