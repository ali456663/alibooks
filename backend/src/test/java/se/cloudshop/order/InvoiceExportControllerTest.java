package se.cloudshop.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import se.cloudshop.audit.AuditService;
import se.cloudshop.auth.AuthHeader;
import se.cloudshop.auth.JwtService;
import se.cloudshop.product.Product;

class InvoiceExportControllerTest {

  @Test
  void exportsInvoiceWithOreExactly() {
    OrderRepository orderRepository = mock(OrderRepository.class);
    InvoiceExportController controller = new InvoiceExportController(
        orderRepository,
        new AuthHeader(new JwtService("test_secret")),
        mock(AuditService.class)
    );
    Order invoice = new Order("Customer", new Product("Consulting", "Service", 1000), Instant.now());
    invoice.setAmountsMinor(800_040L, 200_010L, 1_000_050L);
    when(orderRepository.findAll()).thenReturn(List.of(invoice));

    byte[] body = controller.exportInvoices("Bearer " + new JwtService("test_secret").createToken("test@example.invalid")).getBody();
    String csv = new String(body, java.nio.charset.StandardCharsets.UTF_8);
    assertThat(csv).contains("8000.40,2000.10,10000.50,800040,200010,1000050,");
  }
}
