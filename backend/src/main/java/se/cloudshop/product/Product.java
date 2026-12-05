package se.cloudshop.product;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Column;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.math.BigDecimal;

@Entity
@Table(name = "products")
public class Product {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  private String name;
  private String description;
  @Column(precision = 19, scale = 2)
  private BigDecimal price = BigDecimal.ZERO.setScale(2);
  @Column(precision = 19, scale = 2)
  private BigDecimal discountPrice = BigDecimal.ZERO.setScale(2);
  @Column(name = "price_minor")
  private Long priceMinor;
  @Column(name = "discount_price_minor")
  private Long discountPriceMinor = 0L;
  @Column(name = "currency_code", nullable = false, length = 3)
  private String currencyCode = "SEK";
  @Column(nullable = false, columnDefinition = "integer default 25")
  private int vatPercent = 25;
  private String discountLabel;
  @Column(nullable = false, columnDefinition = "boolean default true")
  private boolean active = true;

  public Product() {
  }

  public Product(String name, String description, int price) {
    this.name = name;
    this.description = description;
    setPrice(price);
  }

  public static Product ofMinor(String name, String description, long priceMinor) {
    Product product = new Product();
    product.name = name;
    product.description = description;
    product.setPriceMinor(priceMinor);
    return product;
  }

  public Long getId() {
    return id;
  }

  public String getName() {
    return name;
  }

  public void setName(String name) {
    this.name = name;
  }

  public String getDescription() {
    return description;
  }

  public void setDescription(String description) {
    this.description = description;
  }

  public int getPrice() {
    return wholeKronaTruncated(price);
  }

  public void setPrice(int price) {
    setPriceMinor(toMinorUnits(price, "price"));
  }

  public int getDiscountPrice() {
    return wholeKronaTruncated(discountPrice);
  }

  public void setDiscountPrice(int discountPrice) {
    setDiscountPriceMinor(toMinorUnits(discountPrice, "discountPrice"));
  }

  public Long getPriceMinor() {
    return priceMinor;
  }

  public void setPriceMinor(Long priceMinor) {
    this.priceMinor = priceMinor;
    this.price = priceMinor == null ? BigDecimal.ZERO.setScale(2) : fromMinorUnits(priceMinor);
  }

  public Long getDiscountPriceMinor() {
    return discountPriceMinor;
  }

  public void setDiscountPriceMinor(Long discountPriceMinor) {
    long resolved = discountPriceMinor == null ? 0L : discountPriceMinor;
    this.discountPriceMinor = resolved;
    this.discountPrice = fromMinorUnits(resolved);
  }

  @JsonIgnore
  public long getPriceMinorValue() {
    return priceMinor == null ? toMinorUnits(price) : priceMinor;
  }

  @JsonIgnore
  public long getDiscountPriceMinorValue() {
    return discountPriceMinor == null ? toMinorUnits(discountPrice) : discountPriceMinor;
  }

  public String getCurrencyCode() {
    return currencyCode;
  }

  public int getVatPercent() {
    return vatPercent;
  }

  public void setVatPercent(int vatPercent) {
    this.vatPercent = vatPercent;
  }

  public String getDiscountLabel() {
    return discountLabel;
  }

  public void setDiscountLabel(String discountLabel) {
    this.discountLabel = discountLabel;
  }

  public int getEffectivePrice() {
    return Math.toIntExact(getEffectivePriceMinor() / 100L);
  }

  public long getEffectivePriceMinor() {
    long discount = getDiscountPriceMinorValue();
    return discount > 0L ? discount : getPriceMinorValue();
  }

  public boolean isActive() {
    return active;
  }

  public void setActive(boolean active) {
    this.active = active;
  }

  @PostLoad
  @PrePersist
  @PreUpdate
  void validateMoneyShadow() {
    if (!"SEK".equals(currencyCode)
        || !matchesMinor(price, priceMinor)
        || !matchesMinor(discountPrice, discountPriceMinor)) {
      throw new ProductMoneyIntegrityException();
    }
  }

  private static boolean matchesMinor(BigDecimal amount, Long minor) {
    if (amount == null || minor == null) {
      return false;
    }
    if (amount.stripTrailingZeros().scale() > 2) {
      return false;
    }
    return amount.compareTo(fromMinorUnits(minor)) == 0;
  }

  private static BigDecimal fromMinorUnits(long minor) {
    return BigDecimal.valueOf(minor, 2);
  }

  private static long toMinorUnits(BigDecimal amount) {
    if (amount == null) {
      return 0L;
    }
    return amount.movePointRight(2).longValueExact();
  }

  private static int wholeKronaTruncated(BigDecimal amount) {
    if (amount == null) {
      return 0;
    }
    return amount.divideToIntegralValue(BigDecimal.ONE).intValueExact();
  }

  private static long toMinorUnits(int amount, String field) {
    try {
      return Math.multiplyExact((long) amount, 100L);
    } catch (ArithmeticException exception) {
      throw new IllegalArgumentException("Product " + field + " is outside the supported money range.", exception);
    }
  }

}
