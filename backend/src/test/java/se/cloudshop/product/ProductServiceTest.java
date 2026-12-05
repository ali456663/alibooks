package se.cloudshop.product;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.lang.reflect.Field;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

class ProductServiceTest {

  @Test
  void createsProductForDatabaseStorage() {
    Product product = new Product("Cloud Keyboard", "A compact keyboard for focused cloud work.", 799);

    assertThat(product.getName()).isEqualTo("Cloud Keyboard");
    assertThat(product.getPrice()).isEqualByComparingTo("799");
    assertThat(product.getPriceMinor()).isEqualTo(79_900L);
    assertThat(product.getCurrencyCode()).isEqualTo("SEK");
  }

  @Test
  void exposesExactMinorUnitContractAlongsideLegacyWholeKronaFields() throws Exception {
    Product product = new Product("Cloud Keyboard", "Test", 799);

    var json = new ObjectMapper().valueToTree(product);

    assertThat(json.path("price").asInt()).isEqualTo(799);
    assertThat(json.path("priceMinor").asLong()).isEqualTo(79_900L);
    assertThat(json.path("currencyCode").asText()).isEqualTo("SEK");
  }

  @Test
  void rejectsMissingOrContradictoryStoredPriceWithoutRepairingIt() throws Exception {
    Product product = new Product("PT Start", "Coaching", 1200);
    product.validateMoneyShadow();

    Field priceMinor = Product.class.getDeclaredField("priceMinor");
    priceMinor.setAccessible(true);
    priceMinor.set(product, 119_999L);
    assertThatThrownBy(product::validateMoneyShadow).isInstanceOf(ProductMoneyIntegrityException.class);
    assertThat(product.getPriceMinor()).isEqualTo(119_999L);

    priceMinor.set(product, null);
    assertThatThrownBy(product::validateMoneyShadow).isInstanceOf(ProductMoneyIntegrityException.class);
  }

  @Test
  void rejectsStoredDiscountOrCurrencyMismatch() throws Exception {
    Product product = new Product("PT Start", "Coaching", 1200);
    product.setDiscountPrice(900);

    Field discountMinor = Product.class.getDeclaredField("discountPriceMinor");
    discountMinor.setAccessible(true);
    discountMinor.set(product, 90_001L);
    assertThatThrownBy(product::validateMoneyShadow).isInstanceOf(ProductMoneyIntegrityException.class);

    discountMinor.set(product, 90_000L);
    Field currencyCode = Product.class.getDeclaredField("currencyCode");
    currencyCode.setAccessible(true);
    currencyCode.set(product, "USD");
    assertThatThrownBy(product::validateMoneyShadow).isInstanceOf(ProductMoneyIntegrityException.class);
  }

  @Test
  void createsServiceWithCleanedValues() {
    ProductRepository productRepository = mock(ProductRepository.class);
    ProductService productService = new ProductService(productRepository);
    Product request = new Product("  PT Start  ", "  Coaching package  ", 1200);
    request.setDiscountPrice(900);
    request.setDiscountLabel("  Intro  ");

    when(productRepository.save(any(Product.class)))
        .thenAnswer(invocation -> (Product) invocation.getArgument(0));

    Product saved = productService.create(request);

    assertThat(saved.getName()).isEqualTo("PT Start");
    assertThat(saved.getDescription()).isEqualTo("Coaching package");
    assertThat(saved.getPrice()).isEqualByComparingTo("1200");
    assertThat(saved.getDiscountPrice()).isEqualByComparingTo("900");
    assertThat(saved.getDiscountLabel()).isEqualTo("Intro");
  }

  @Test
  void persistsConfiguredSupportedVatRate() {
    ProductRepository productRepository = mock(ProductRepository.class);
    ProductService productService = new ProductService(productRepository);
    Product request = new Product("PT Start", "Coaching package", 1200);
    request.setVatPercent(6);
    when(productRepository.save(any(Product.class)))
        .thenAnswer(invocation -> (Product) invocation.getArgument(0));

    Product saved = productService.create(request);

    assertThat(saved.getVatPercent()).isEqualTo(6);
  }

  @Test
  void rejectsUnsupportedVatRateBeforeSaving() {
    ProductRepository productRepository = mock(ProductRepository.class);
    ProductService productService = new ProductService(productRepository);
    Product request = new Product("PT Start", "Coaching package", 1200);
    request.setVatPercent(17);

    assertThatThrownBy(() -> productService.create(request))
        .isInstanceOf(ResponseStatusException.class)
        .hasMessageContaining("VAT rate");
    verify(productRepository, never()).save(any(Product.class));
  }

  @Test
  void rejectsEmptyServiceNameBeforeSaving() {
    ProductRepository productRepository = mock(ProductRepository.class);
    ProductService productService = new ProductService(productRepository);

    assertThatThrownBy(() -> productService.create(new Product(" ", "Training", 1000)))
        .isInstanceOf(ResponseStatusException.class)
        .hasMessageContaining("Service name");

    verify(productRepository, never()).save(any(Product.class));
  }

  @Test
  void rejectsZeroPriceBeforeSaving() {
    ProductRepository productRepository = mock(ProductRepository.class);
    ProductService productService = new ProductService(productRepository);

    assertThatThrownBy(() -> productService.create(new Product("PT", "Training", 0)))
        .isInstanceOf(ResponseStatusException.class)
        .hasMessageContaining("greater than 0");

    verify(productRepository, never()).save(any(Product.class));
  }

  @Test
  void rejectsNegativeDiscountBeforeSaving() {
    ProductRepository productRepository = mock(ProductRepository.class);
    ProductService productService = new ProductService(productRepository);
    Product request = new Product("PT", "Training", 1000);
    request.setDiscountPrice(-1);

    assertThatThrownBy(() -> productService.create(request))
        .isInstanceOf(ResponseStatusException.class)
        .hasMessageContaining("Discount price cannot be negative");

    verify(productRepository, never()).save(any(Product.class));
  }

  @Test
  void rejectsDiscountThatIsNotLowerThanOrdinaryPriceBeforeSaving() {
    ProductRepository productRepository = mock(ProductRepository.class);
    ProductService productService = new ProductService(productRepository);
    Product request = new Product("PT", "Training", 1000);
    request.setDiscountPrice(1000);

    assertThatThrownBy(() -> productService.create(request))
        .isInstanceOf(ResponseStatusException.class)
        .hasMessageContaining("Discount price must be lower");

    verify(productRepository, never()).save(any(Product.class));
  }
}
