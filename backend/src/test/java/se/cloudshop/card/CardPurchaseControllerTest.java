package se.cloudshop.card;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import se.cloudshop.accounting.AccountingService;
import se.cloudshop.audit.AuditService;
import se.cloudshop.auth.AuthHeader;
import se.cloudshop.auth.JwtService;
import se.cloudshop.expense.Expense;
import se.cloudshop.expense.ExpenseRepository;

class CardPurchaseControllerTest {

  private final AuthHeader authHeader = new AuthHeader(new JwtService("test_secret"));
  private final CardPurchaseRepository cardPurchaseRepository = mock(CardPurchaseRepository.class);
  private final ExpenseRepository expenseRepository = mock(ExpenseRepository.class);
  private final AccountingService accountingService = mock(AccountingService.class);
  private final AuditService auditService = mock(AuditService.class);
  private final CardPurchaseController cardPurchaseController = new CardPurchaseController(
      authHeader,
      cardPurchaseRepository,
      expenseRepository,
      accountingService,
      auditService
  );

  @Test
  void createCardPurchaseRejectsVatGreaterThanTotal() {
    CreateCardPurchaseRequest request = new CreateCardPurchaseRequest(
        LocalDate.of(2026, 8, 17),
        "Adobe",
        "Ali",
        "1234",
        "card-1",
        100,
        125,
        "5420",
        "2890"
    );

    assertThatThrownBy(() -> cardPurchaseController.createCardPurchase(authorizationHeader(), request))
        .isInstanceOf(ResponseStatusException.class)
        .hasMessageContaining("VAT must be between zero and total amount");
  }

  @Test
  void bookCardPurchaseCreatesExpensePaidFromCardClearing() {
    String authorizationHeader = authorizationHeader();
    CardPurchase purchase = new CardPurchase(
        LocalDate.of(2026, 8, 17),
        "Adobe",
        "Ali",
        "123456789",
        "card-1",
        125,
        25,
        "5420",
        "2890"
    );
    when(cardPurchaseRepository.findById(1L)).thenReturn(Optional.of(purchase));
    when(expenseRepository.save(any(Expense.class))).thenAnswer(invocation -> invocation.getArgument(0));
    when(cardPurchaseRepository.save(any(CardPurchase.class))).thenAnswer(invocation -> invocation.getArgument(0));

    CardPurchase savedPurchase = cardPurchaseController.bookCardPurchaseAsExpense(authorizationHeader, 1L);

    assertThat(savedPurchase.getStatus()).isEqualTo("booked");
    assertThat(savedPurchase.getNetAmountMinor()).isEqualTo(10000L);
    assertThat(savedPurchase.getVatAmountMinor()).isEqualTo(2500L);
    assertThat(savedPurchase.getTotalAmountMinor()).isEqualTo(12500L);
    verify(accountingService).requireUnlockedAccountingDate(LocalDate.of(2026, 8, 17));
    verify(accountingService).createExpenseEntries(any(Expense.class));
    verify(auditService).record(
        eq("card_purchase"),
        eq("card_purchase"),
        any(),
        eq("booked"),
        eq("card-1"),
        org.mockito.ArgumentMatchers.contains("Card purchase booked as expense"),
        eq(125),
        eq(authorizationHeader)
    );
  }

  @Test
  void cardPurchaseWithOreIsStoredAndBookedExactly() {
    String authorizationHeader = authorizationHeader();
    when(cardPurchaseRepository.save(any(CardPurchase.class))).thenAnswer(invocation -> invocation.getArgument(0));
    CardPurchase purchase = cardPurchaseController.createCardPurchase(authorizationHeader, new CreateCardPurchaseRequest(
        LocalDate.of(2026, 8, 17), "Taxi", "Ali", "1234", "card-ore", new java.math.BigDecimal("61.60"),
        new java.math.BigDecimal("12.32"), "5800", "2890"));
    assertThat(purchase.getTotalAmount()).isEqualByComparingTo("61.60");
    assertThat(purchase.getNetAmountMinor()).isEqualTo(4928L);
    assertThat(purchase.getVatAmountMinor()).isEqualTo(1232L);
    verify(auditService).record(eq("card_purchase"), eq("card_purchase"), any(), eq("created"), eq("card-ore"),
        org.mockito.ArgumentMatchers.contains("(exact total 61.60 SEK)"), eq(62), eq(authorizationHeader));

    when(cardPurchaseRepository.findById(3L)).thenReturn(Optional.of(purchase));
    org.mockito.ArgumentCaptor<Expense> expense = org.mockito.ArgumentCaptor.forClass(Expense.class);
    when(expenseRepository.save(expense.capture())).thenAnswer(invocation -> invocation.getArgument(0));
    cardPurchaseController.bookCardPurchaseAsExpense(authorizationHeader, 3L);
    assertThat(expense.getValue().getNetAmountMinorValue()).isEqualTo(4928L);
    assertThat(expense.getValue().getVatAmountMinorValue()).isEqualTo(1232L);
    assertThat(expense.getValue().getTotalAmountMinorValue()).isEqualTo(6160L);
  }

  @Test
  void cardPurchaseWithThreeDecimalsIsRefusedNotRounded() {
    assertThatThrownBy(() -> cardPurchaseController.createCardPurchase(authorizationHeader(), new CreateCardPurchaseRequest(
        LocalDate.of(2026, 8, 17), "Taxi", "Ali", "1234", "card-3d", new java.math.BigDecimal("61.605"),
        java.math.BigDecimal.ZERO, "5800", "2890")))
        .isInstanceOf(ResponseStatusException.class)
        .hasMessageContaining("at most two decimals");
    verify(cardPurchaseRepository, never()).save(any(CardPurchase.class));
  }

  @Test
  void bookCardPurchaseStopsWhenMinorShadowContradictsAmount() {
    CardPurchase purchase = new CardPurchase(
        LocalDate.of(2026, 8, 17), "Adobe", "Ali", "1234", "card-ore", 125, 25, "5420", "2890");
    org.springframework.test.util.ReflectionTestUtils.setField(purchase, "totalAmountMinor", 12_501L);
    when(cardPurchaseRepository.findById(2L)).thenReturn(Optional.of(purchase));

    assertThatThrownBy(() -> cardPurchaseController.bookCardPurchaseAsExpense(authorizationHeader(), 2L))
        .isInstanceOfSatisfying(ResponseStatusException.class,
            exception -> assertThat(exception.getStatusCode().value()).isEqualTo(409))
        .hasMessageContaining("contradicting kronor and ore");

    verify(expenseRepository, never()).save(any(Expense.class));
    verify(accountingService, never()).createExpenseEntries(any(Expense.class));
  }

  private String authorizationHeader() {
    return "Bearer " + new JwtService("test_secret").createToken("test@example.com");
  }
}
