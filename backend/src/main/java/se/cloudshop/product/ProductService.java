package se.cloudshop.product;

import java.util.List;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ProductService {

  private final ProductRepository productRepository;

  public ProductService(ProductRepository productRepository) {
    this.productRepository = productRepository;
  }

  public List<Product> findAll() {
    return productRepository.findByActiveTrueOrderByIdAsc();
  }

  public List<Product> findAllForAdmin() {
    return productRepository.findAllByOrderByIdAsc();
  }

  public Optional<Product> findById(long id) {
    return productRepository.findById(id);
  }

  public Product create(Product request) {
    Product product = new Product();
    applyValues(product, request);
    return productRepository.save(product);
  }

  public Product update(long id, Product request) {
    Product product = productRepository.findById(id)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Service not found."));
    applyValues(product, request);
    return productRepository.save(product);
  }

  private void applyValues(Product product, Product request) {
    if (request == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Service data is required.");
    }

    String name = request.getName() == null ? "" : request.getName().trim();

    if (name.length() < 2) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Service name must contain at least 2 characters.");
    }

    long priceMinor = request.getPriceMinorValue();
    long discountPriceMinor = request.getDiscountPriceMinorValue();

    if (priceMinor <= 0L) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Price must be greater than 0.");
    }

    if (discountPriceMinor < 0L) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Discount price cannot be negative.");
    }

    if (discountPriceMinor > 0L && discountPriceMinor >= priceMinor) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Discount price must be lower than ordinary price.");
    }

    if (!VatRate.isSupported(request.getVatPercent())) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "VAT rate must be 6, 12, or 25 percent.");
    }

    product.setName(name);
    product.setDescription(cleanOptionalText(request.getDescription()));
    product.setPriceMinor(priceMinor);
    product.setDiscountPriceMinor(discountPriceMinor);
    product.setVatPercent(request.getVatPercent());
    product.setDiscountLabel(cleanOptionalText(request.getDiscountLabel()));
    product.setActive(request.isActive());
  }

  private String cleanOptionalText(String value) {
    if (value == null) {
      return null;
    }

    String trimmed = value.trim();
    return trimmed.isEmpty() ? null : trimmed;
  }
}
