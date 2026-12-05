package se.cloudshop.supplier;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Amounts in kronor with at most two decimals (ore); more decimals are refused, never rounded. */
public record CreateSupplierInvoiceRequest(
    Long supplierId,
    LocalDate invoiceDate,
    LocalDate dueDate,
    String description,
    String reference,
    BigDecimal totalAmount,
    BigDecimal vatAmount,
    String category,
    Boolean selfBilling,
    String buyerName,
    String buyerReference,
    String approvalReference
) {
  public CreateSupplierInvoiceRequest(
      Long supplierId,
      LocalDate invoiceDate,
      LocalDate dueDate,
      String description,
      String reference,
      int totalAmount,
      int vatAmount,
      String category,
      Boolean selfBilling,
      String buyerName,
      String buyerReference,
      String approvalReference
  ) {
    this(supplierId, invoiceDate, dueDate, description, reference, BigDecimal.valueOf(totalAmount),
        BigDecimal.valueOf(vatAmount), category, selfBilling, buyerName, buyerReference, approvalReference);
  }

  public CreateSupplierInvoiceRequest(
      Long supplierId,
      LocalDate invoiceDate,
      LocalDate dueDate,
      String description,
      String reference,
      int totalAmount,
      int vatAmount,
      String category
  ) {
    this(supplierId, invoiceDate, dueDate, description, reference, totalAmount, vatAmount, category, false, "", "", "");
  }
}
