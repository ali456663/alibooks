package se.cloudshop.money;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.RoundingMode;

/** Exact arithmetic in ore (minor units, 1 SEK = 100 ore). */
public final class OreMath {
  /**
   * Rounding used when an exact amount in ore must be declared in whole kronor, such as the
   * boxes of the VAT return. Kept in one place so that a different rule confirmed by the
   * accountant is a one-line change. See docs/ore-migrering-plan.md, step 3.
   */
  public static final RoundingMode DECLARATION_ROUNDING = RoundingMode.HALF_UP;

  private OreMath() {
  }

  /**
   * amountMinor * numerator / denominator, rounded once to whole ore. Ties round toward
   * positive infinity, the same tie rule as {@link WholeKronaMath#roundedRatio}.
   */
  public static long roundedRatio(long amountMinor, long numerator, long denominator) {
    if (numerator < 0 || denominator <= 0) {
      throw new IllegalArgumentException("Ratio requires a nonnegative numerator and positive denominator.");
    }
    // BigInteger: amount * numerator can pass the long range for large ore amounts.
    BigInteger product = BigInteger.valueOf(amountMinor).multiply(BigInteger.valueOf(numerator));
    BigInteger[] quotient = product.add(BigInteger.valueOf(denominator / 2L))
        .divideAndRemainder(BigInteger.valueOf(denominator));
    BigInteger floor = quotient[1].signum() < 0 ? quotient[0].subtract(BigInteger.ONE) : quotient[0];
    return floor.longValueExact();
  }

  /** An exact ore amount declared in whole kronor with {@link #DECLARATION_ROUNDING}. */
  public static long declaredKronor(long amountMinor) {
    return BigDecimal.valueOf(amountMinor, 2).setScale(0, DECLARATION_ROUNDING).longValueExact();
  }

  public static long kronorToMinor(int kronor) {
    return Math.multiplyExact((long) kronor, 100L);
  }

  /**
   * Converts an amount in kronor with at most two decimals to ore.
   *
   * @throws IllegalArgumentException when the amount has more than two decimals
   */
  public static long toMinor(BigDecimal kronor) {
    if (kronor == null) {
      throw new IllegalArgumentException("Amount is required.");
    }
    try {
      return kronor.movePointRight(2).setScale(0, RoundingMode.UNNECESSARY).longValueExact();
    } catch (ArithmeticException exception) {
      throw new IllegalArgumentException("Amount can have at most two decimals.", exception);
    }
  }
}
