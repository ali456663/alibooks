package se.cloudshop.product;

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
  @Column(name = "price", precision = 19, scale = 2)
  private BigDecimal price;
  @Column(name = "discount_price", precision = 19, scale = 2)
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

  public BigDecimal getPrice() {
    return price;
  }

  public void setPrice(int price) {
    setPriceMinor(toMinorUnits(price, "price"));
  }

  /** Kronor with at most two decimals; more decimals are refused, never rounded. */
  @com.fasterxml.jackson.annotation.JsonSetter("price")
  public void setPrice(BigDecimal price) {
    setPriceMinor(price == null ? 0L : toMinorUnits(price, "price"));
  }

  private void setPriceMinor(long minor) {
    this.priceMinor = minor;
    this.price = BigDecimal.valueOf(minor, 2);
  }

  public BigDecimal getDiscountPrice() {
    return discountPrice;
  }

  public void setDiscountPrice(int discountPrice) {
    setDiscountPriceMinor(toMinorUnits(discountPrice, "discountPrice"));
  }

  @com.fasterxml.jackson.annotation.JsonSetter("discountPrice")
  public void setDiscountPrice(BigDecimal discountPrice) {
    setDiscountPriceMinor(discountPrice == null ? 0L : toMinorUnits(discountPrice, "discountPrice"));
  }

  private void setDiscountPriceMinor(long minor) {
    this.discountPriceMinor = minor;
    this.discountPrice = BigDecimal.valueOf(minor, 2);
  }

  @com.fasterxml.jackson.annotation.JsonIgnore
  public long getPriceMinorValue() {
    return priceMinor == null ? (price == null ? 0L : toMinorUnits(price, "price")) : priceMinor;
  }

  @com.fasterxml.jackson.annotation.JsonIgnore
  public long getDiscountPriceMinorValue() {
    return discountPriceMinor == null ? (discountPrice == null ? 0L : toMinorUnits(discountPrice, "discountPrice"))
        : discountPriceMinor;
  }

  /** The price an invoice uses, in ore: the discount price when one is set. */
  @com.fasterxml.jackson.annotation.JsonIgnore
  public long getEffectivePriceMinor() {
    return getDiscountPriceMinorValue() > 0 ? getDiscountPriceMinorValue() : getPriceMinorValue();
  }

  public Long getPriceMinor() {
    return priceMinor;
  }

  public Long getDiscountPriceMinor() {
    return discountPriceMinor;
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

  public BigDecimal getEffectivePrice() {
    return BigDecimal.valueOf(getEffectivePriceMinor(), 2);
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
        || price == null || discountPrice == null
        || priceMinor == null || priceMinor != toMinorUnits(price, "price")
        || discountPriceMinor == null || discountPriceMinor != toMinorUnits(discountPrice, "discountPrice")) {
      throw new ProductMoneyIntegrityException();
    }
  }

  private static long toMinorUnits(BigDecimal amount, String field) {
    try {
      return amount.movePointRight(2).longValueExact();
    } catch (ArithmeticException exception) {
      throw new IllegalArgumentException("Product " + field + " must have at most two decimals.", exception);
    }
  }

  private static long toMinorUnits(int amount, String field) {
    try {
      return Math.multiplyExact((long) amount, 100L);
    } catch (ArithmeticException exception) {
      throw new IllegalArgumentException("Product " + field + " is outside the supported money range.", exception);
    }
  }

}
