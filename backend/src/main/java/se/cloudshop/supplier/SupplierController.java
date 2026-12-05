package se.cloudshop.supplier;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import se.cloudshop.accounting.AccountingService;
import se.cloudshop.accounting.JournalEntry;
import se.cloudshop.audit.AuditService;
import se.cloudshop.auth.AuthHeader;
import se.cloudshop.export.CsvEscaper;

@RestController
public class SupplierController {

  private final AuthHeader authHeader;
  private final SupplierRepository supplierRepository;
  private final SupplierInvoiceRepository supplierInvoiceRepository;
  private final AuditService auditService;
  private final AccountingService accountingService;

  public SupplierController(
      AuthHeader authHeader,
      SupplierRepository supplierRepository,
      SupplierInvoiceRepository supplierInvoiceRepository,
      AuditService auditService,
      AccountingService accountingService
  ) {
    this.authHeader = authHeader;
    this.supplierRepository = supplierRepository;
    this.supplierInvoiceRepository = supplierInvoiceRepository;
    this.auditService = auditService;
    this.accountingService = accountingService;
  }

  @GetMapping("/suppliers")
  public List<Supplier> getSuppliers(
      @RequestHeader(value = "Authorization", required = false) String authorizationHeader
  ) {
    authHeader.requireValidToken(authorizationHeader);
    return supplierRepository.findAllByOrderByNameAsc();
  }

  @PostMapping("/suppliers")
  @ResponseStatus(HttpStatus.CREATED)
  public Supplier createSupplier(
      @RequestHeader(value = "Authorization", required = false) String authorizationHeader,
      @RequestBody CreateSupplierRequest request
  ) {
    authHeader.requireValidToken(authorizationHeader);

    if (request.name() == null || request.name().trim().length() < 2) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Supplier name is required.");
    }

    Supplier supplier = supplierRepository.save(new Supplier(
        request.name().trim(),
        clean(request.email()),
        clean(request.orgNumber()),
        clean(request.phone()),
        clean(request.paymentInfo())
    ));

    auditService.record("supplier", "supplier", supplier.getId(), "created", supplier.getName(), "Supplier created", 0, authorizationHeader);
    return supplier;
  }

  @GetMapping("/supplier-invoices")
  public List<SupplierInvoice> getSupplierInvoices(
      @RequestHeader(value = "Authorization", required = false) String authorizationHeader
  ) {
    authHeader.requireValidToken(authorizationHeader);
    return supplierInvoiceRepository.findAllByOrderByDueDateAscIdAsc();
  }

  @PostMapping("/supplier-invoices")
  @ResponseStatus(HttpStatus.CREATED)
  @Transactional
  public SupplierInvoice createSupplierInvoice(
      @RequestHeader(value = "Authorization", required = false) String authorizationHeader,
      @RequestBody CreateSupplierInvoiceRequest request
  ) {
    authHeader.requireValidToken(authorizationHeader);

    if (request == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Supplier invoice request is required.");
    }

    if (request.supplierId() == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Supplier is required.");
    }

    Supplier supplier = supplierRepository.findById(request.supplierId())
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Supplier not found."));

    if (request.description() == null || request.description().isBlank()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Description is required.");
    }

    long totalMinor = request.resolvedTotalAmountMinor();
    long vatMinor = request.resolvedVatAmountMinor();
    if (totalMinor <= 0L || vatMinor < 0L || vatMinor > totalMinor) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Check total amount and VAT.");
    }

    if (request.invoiceDate() == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Supplier invoice date is required.");
    }
    LocalDate invoiceDate = request.invoiceDate();
    LocalDate dueDate = request.dueDate() == null ? invoiceDate.plusDays(30) : request.dueDate();
    if (dueDate.isBefore(invoiceDate)) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Due date cannot be before supplier invoice date.");
    }

    accountingService.requireUnlockedAccountingDate(invoiceDate);
    String reference = clean(request.reference());
    boolean selfBilling = Boolean.TRUE.equals(request.selfBilling());
    String buyerName = clean(request.buyerName());
    String buyerReference = clean(request.buyerReference());
    String approvalReference = clean(request.approvalReference());

    if (selfBilling) {
      if (buyerName.length() < 2) {
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Buyer name is required for self-billing invoices.");
      }
      if (approvalReference.length() < 3) {
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Approval or agreement reference is required for self-billing invoices.");
      }
    }

    if (!reference.isBlank() && supplierInvoiceRepository.existsBySupplier_IdAndReferenceIgnoreCase(supplier.getId(), reference)) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "Supplier invoice reference already exists for this supplier.");
    }

    SupplierInvoice invoice = supplierInvoiceRepository.save(SupplierInvoice.ofMinor(
        supplier,
        invoiceDate,
        dueDate,
        request.description().trim(),
        reference,
        totalMinor,
        vatMinor,
        request.category() == null || request.category().isBlank() ? "5420" : request.category(),
        selfBilling,
        buyerName,
        buyerReference,
        approvalReference
    ));

    accountingService.createSupplierInvoiceEntries(invoice);
    auditService.record("supplier_invoice", "supplier_invoice", invoice.getId(), "created", invoice.getReference(), selfBilling ? "Self-billing supplier invoice created" : "Supplier invoice created",
        Math.toIntExact(invoice.getTotalAmountMinor() / 100L), authorizationHeader);
    return invoice;
  }

  @PatchMapping("/supplier-invoices/{id}/status")
  @Transactional
  public SupplierInvoice updateSupplierInvoiceStatus(
      @RequestHeader(value = "Authorization", required = false) String authorizationHeader,
      @PathVariable Long id,
      @RequestBody UpdateSupplierInvoiceStatusRequest request
  ) {
    authHeader.requireValidToken(authorizationHeader);
    if (request == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Supplier invoice status request is required.");
    }
    supplierInvoiceRepository.lockById(id);
    SupplierInvoice invoice = supplierInvoiceRepository.findById(id)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Supplier invoice not found."));

    String status = normalizeStatus(request == null ? "" : request.status());
    requireSupplierInvoiceStatusChangeAllowed(invoice, status);
    if ("paid".equals(status)) {
      if (request.paidAt() == null) {
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Supplier payment date is required.");
      }
      String paymentReference = request.paymentReference() == null ? "" : request.paymentReference().trim();
      if (paymentReference.isBlank()) {
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Payment reference is required for manual supplier payments.");
      }
      if (paymentReference.length() > 255 || java.util.regex.Pattern.compile("\\R").matcher(paymentReference).find()) {
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Payment reference must be a single line of max 255 characters.");
      }
      LocalDate paymentDate = request.paidAt();
      // The payable is booked on its invoice date, but the cash movement is
      // booked on the payment date. A closed invoice period must not prevent
      // a valid payment in a later open period.
      accountingService.requireUnlockedAccountingDate(paymentDate);
      Long requestedPaidMinor = request.resolvedPaidAmountMinor();
      long paidAmountMinor = requestedPaidMinor == null ? invoice.getRemainingAmountMinor() : requestedPaidMinor;
      if (paidAmountMinor <= 0L) {
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Paid amount must be greater than zero.");
      }
      if (paidAmountMinor > invoice.getRemainingAmountMinor()) {
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Paid amount cannot be greater than remaining amount.");
      }
      if (invoice.hasPaymentMinor(paymentDate, paidAmountMinor, paymentReference)) {
        throw new ResponseStatusException(HttpStatus.CONFLICT, "This supplier payment is already registered on the invoice.");
      }
      accountingService.createSupplierInvoiceEntries(invoice);
      accountingService.createSupplierInvoicePaymentEntriesMinor(invoice, paymentDate, paidAmountMinor, paymentReference);
      invoice.registerPaymentMinor(paymentDate, paidAmountMinor, paymentReference);
    } else {
      // Non-payment status changes affect the invoice lifecycle on its invoice date.
      accountingService.requireUnlockedAccountingDate(invoice.getInvoiceDate());
      invoice.updateStatus(status, request.paidAt());
    }
    if ("booked".equals(status)) {
      accountingService.createSupplierInvoiceEntries(invoice);
    }
    SupplierInvoice savedInvoice;
    try {
      // Flush here so a concurrent duplicate payment becomes a controlled 409,
      // not a late transaction error after the HTTP response has been built.
      savedInvoice = supplierInvoiceRepository.saveAndFlush(invoice);
    } catch (DataIntegrityViolationException exception) {
      throw new ResponseStatusException(HttpStatus.CONFLICT,
          "This supplier payment is already registered on the invoice.", exception);
    }
    auditService.record("supplier_invoice", "supplier_invoice", savedInvoice.getId(), "status_updated", status, "Supplier invoice status updated",
        savedInvoice.getTotalAmount(), authorizationHeader);
    return savedInvoice;
  }

  private void requireSupplierInvoiceStatusChangeAllowed(SupplierInvoice invoice, String nextStatus) {
    if ("cancelled".equals(nextStatus)) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "Use the cancellation endpoint with an effective cancellation date.");
    }
    if ("cancelled".equals(invoice.getStatus())) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "Cancelled supplier invoices cannot be reactivated or paid.");
    }
    long paidMinor = invoice.getPaidAmountMinor() == null ? Math.multiplyExact((long) invoice.getPaidAmount(), 100L) : invoice.getPaidAmountMinor();
    if ("booked".equals(nextStatus) && paidMinor > 0L) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "Supplier invoice has payments. Keep its payment status.");
    }
    if ("paid".equals(nextStatus) || "booked".equals(nextStatus)) {
      return;
    }

    boolean hasPayments = accountingWholeKrona(invoice.getPaidAmountMinor(), invoice.getPaidAmount(), "leverantörsfakturans betalda belopp") > 0
        || "paid".equals(invoice.getStatus()) || "partial".equals(invoice.getStatus());
    if (hasPayments) {
      throw new ResponseStatusException(
          HttpStatus.CONFLICT,
          "Supplier invoice has payments. Register a correction instead of moving the status backwards."
      );
    }

    boolean hasBookkeeping = accountingService.hasSupplierInvoiceEntries(invoice);
    if (hasBookkeeping && ("cancelled".equals(nextStatus) || "unpaid".equals(nextStatus) || "prepared".equals(nextStatus))) {
      throw new ResponseStatusException(
          HttpStatus.CONFLICT,
          "Supplier invoice has bookkeeping. Create a correction instead of changing the status backwards."
      );
    }
  }

  @PostMapping("/supplier-invoices/{id}/cancel")
  @Transactional
  public SupplierInvoice cancelSupplierInvoice(
      @RequestHeader(value = "Authorization", required = false) String authorizationHeader,
      @PathVariable Long id,
      @RequestBody(required = false) CancelSupplierInvoiceRequest request
  ) {
    authHeader.requireValidToken(authorizationHeader);
    supplierInvoiceRepository.lockById(id);
    SupplierInvoice invoice = supplierInvoiceRepository.findById(id)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Supplier invoice not found."));

    if ("cancelled".equals(invoice.getStatus())) {
      return invoice;
    }

    if (accountingWholeKrona(invoice.getPaidAmountMinor(), invoice.getPaidAmount(), "leverantörsfakturans betalda belopp") > 0
        || "paid".equals(invoice.getStatus()) || "partial".equals(invoice.getStatus())) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "Paid supplier invoices cannot be cancelled without a payment correction.");
    }

    if (request == null || request.cancellationDate() == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Supplier cancellation date is required.");
    }
    LocalDate cancellationDate = request.cancellationDate();
    if (invoice.getInvoiceDate() != null && cancellationDate.isBefore(invoice.getInvoiceDate())) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cancellation date cannot be before supplier invoice date.");
    }
    accountingService.requireUnlockedAccountingDate(cancellationDate);
    List<JournalEntry> correctionEntries = accountingService.hasSupplierInvoiceEntries(invoice)
        ? accountingService.createSupplierInvoiceCancellationEntries(
            invoice,
            cancellationDate
        )
        : List.of();
    String correctionVoucherNumber = correctionEntries.isEmpty() ? "" : correctionEntries.get(0).getVoucherNumber();
    invoice.markCancelled(cancellationDate, correctionVoucherNumber);
    SupplierInvoice savedInvoice = supplierInvoiceRepository.save(invoice);
    auditService.record("supplier_invoice", "supplier_invoice", savedInvoice.getId(), "cancelled", correctionVoucherNumber, "Supplier invoice cancelled with correction voucher",
        accountingWholeKrona(savedInvoice.getTotalAmountMinor(), savedInvoice.getTotalAmount(), "leverantörsfakturans totalbelopp"), authorizationHeader);
    return savedInvoice;
  }

  @GetMapping("/supplier-invoices/export")
  public ResponseEntity<byte[]> exportSupplierInvoices(
      @RequestHeader(value = "Authorization", required = false) String authorizationHeader
  ) {
    authHeader.requireValidToken(authorizationHeader);

    StringBuilder csv = new StringBuilder();
    csv.append("Fakturadatum;Forfallodatum;Status;Typ;Leverantor;E-post;Org/personnummer;Kopare;Koparreferens;Godkannande/avtal;Referens;Beskrivning;Kategori;Netto;Moms;Totalt;Betalt;Kvar;Betaldatum;Betalreferens;Betalhistorik;Makulerad datum;Rattelseverifikat\r\n");
    List<SupplierInvoice> invoices = supplierInvoiceRepository.findAllByOrderByDueDateAscIdAsc();
    invoices.forEach(invoice -> csv.append(String.join(";",
        cell(invoice.getInvoiceDate()),
        cell(invoice.getDueDate()),
        cell(invoice.getStatus()),
        cell(invoice.isSelfBilling() ? "Sjalvfaktura" : "Leverantorsfaktura"),
        cell(invoice.getSupplierName()),
        cell(invoice.getSupplierEmail()),
        cell(invoice.getSupplierOrgNumber()),
        cell(invoice.getBuyerName()),
        cell(invoice.getBuyerReference()),
        cell(invoice.getApprovalReference()),
        cell(invoice.getReference()),
        cell(invoice.getDescription()),
        cell(invoice.getCategory()),
        cell(accountingWholeKrona(invoice.getNetAmountMinor(), invoice.getNetAmount(), "leverantörsfakturans nettobelopp")),
        cell(accountingWholeKrona(invoice.getVatAmountMinor(), invoice.getVatAmount(), "leverantörsfakturans momsbelopp")),
        cell(accountingWholeKrona(invoice.getTotalAmountMinor(), invoice.getTotalAmount(), "leverantörsfakturans totalbelopp")),
        cell(accountingWholeKrona(invoice.getPaidAmountMinor(), invoice.getPaidAmount(), "leverantörsfakturans betalda belopp")),
        cell(invoice.getRemainingAmount()),
        cell(invoice.getPaidAt()),
        cell(invoice.getPaymentReference()),
        cell(invoice.getPaymentHistory()),
        cell(invoice.getCancelledAt()),
        cell(invoice.getCancellationVoucherNumber())
    )).append("\r\n"));
    int totalAmount = se.cloudshop.accounting.ReportAmounts.reportAmount(invoices.stream()
        .mapToLong(invoice -> accountingWholeKrona(invoice.getTotalAmountMinor(), invoice.getTotalAmount(), "leverantörsfakturans totalbelopp"))
        .sum());

    auditService.record(
        "export",
        "supplier_invoices",
        "supplier_invoices",
        "supplier_invoices_exported",
        "supplier_invoices",
        "Supplier invoices exported. Rows: " + invoices.size() + ".",
        totalAmount,
        authorizationHeader
    );

    HttpHeaders headers = new HttpHeaders();
    headers.setContentType(new MediaType("text", "csv", StandardCharsets.UTF_8));
    headers.setContentDisposition(ContentDisposition.attachment().filename("leverantorsfakturor.csv").build());
    return new ResponseEntity<>(("\uFEFF" + csv).getBytes(StandardCharsets.UTF_8), headers, HttpStatus.OK);
  }

  @DeleteMapping("/supplier-invoices/{id}")
  @Transactional
  public void deleteSupplierInvoice(
      @RequestHeader(value = "Authorization", required = false) String authorizationHeader,
      @PathVariable Long id
  ) {
    authHeader.requireValidToken(authorizationHeader);
    supplierInvoiceRepository.lockById(id);
    SupplierInvoice invoice = supplierInvoiceRepository.findById(id)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Supplier invoice not found."));

    if (accountingService.hasSupplierInvoiceEntries(invoice)
        || accountingWholeKrona(invoice.getPaidAmountMinor(), invoice.getPaidAmount(), "leverantörsfakturans betalda belopp") > 0
        || "paid".equals(invoice.getStatus()) || "partial".equals(invoice.getStatus())) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "Supplier invoice has bookkeeping or payments. Create a correction or cancellation instead of deleting it.");
    }

    throw new ResponseStatusException(HttpStatus.CONFLICT,
        "Registered supplier invoices must be retained for dated balances. Create a correction or cancellation instead of deleting it.");
  }

  private String normalizeStatus(String status) {
    String normalized = status == null ? "" : status.trim().toLowerCase();
    if (List.of("unpaid", "partial", "paid", "prepared", "booked", "cancelled").contains(normalized)) {
      return normalized;
    }

    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid supplier invoice status.");
  }

  private String clean(String value) {
    return value == null ? "" : value.trim();
  }

  private String cell(Object value) {
    return CsvEscaper.escape(String.valueOf(value == null ? "" : value));
  }

  private int accountingWholeKrona(Long amountMinor, int legacyAmount, String field) {
    long valueMinor;
    try {
      valueMinor = amountMinor == null ? Math.multiplyExact((long) legacyAmount, 100L) : amountMinor;
    } catch (ArithmeticException exception) {
      throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
          "Bokföringsspåret innehåller ett belopp utanför stödd gräns i " + field + ". Åtgärden har stoppats.", exception);
    }
    if (valueMinor % 100L != 0L) {
      throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
          "Bokföringsspåret innehåller ören i " + field + " som den nuvarande kronrepresentationen inte kan representera. Åtgärden har stoppats.");
    }
    try {
      return Math.toIntExact(valueMinor / 100L);
    } catch (ArithmeticException exception) {
      throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
          "Bokföringsspåret innehåller ett belopp utanför stödd gräns i " + field + ". Åtgärden har stoppats.", exception);
    }
  }
}
