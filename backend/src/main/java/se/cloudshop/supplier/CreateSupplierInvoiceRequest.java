package se.cloudshop.supplier;

import java.time.LocalDate;

public record CreateSupplierInvoiceRequest(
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
    String approvalReference,
    Long totalAmountMinor,
    Long vatAmountMinor
) {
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
    this(
        supplierId,
        invoiceDate,
        dueDate,
        description,
        reference,
        totalAmount,
        vatAmount,
        category,
        false,
        "",
        "",
        "",
        null,
        null
    );
  }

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
    this(
        supplierId,
        invoiceDate,
        dueDate,
        description,
        reference,
        totalAmount,
        vatAmount,
        category,
        selfBilling,
        buyerName,
        buyerReference,
        approvalReference,
        null,
        null
    );
  }

  public long resolvedTotalAmountMinor() {
    return totalAmountMinor != null ? totalAmountMinor : Math.multiplyExact((long) totalAmount, 100L);
  }

  public long resolvedVatAmountMinor() {
    return vatAmountMinor != null ? vatAmountMinor : Math.multiplyExact((long) vatAmount, 100L);
  }
}
