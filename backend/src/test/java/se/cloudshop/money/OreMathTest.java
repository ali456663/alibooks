package se.cloudshop.money;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class OreMathTest {
  @Test
  void roundedRatioRoundsOnceToWholeOre() {
    assertThat(OreMath.roundedRatio(25_000, 33_300, 125_000)).isEqualTo(6_660L);
    assertThat(OreMath.roundedRatio(100_100, 100, 125)).isEqualTo(80_080L);
    assertThat(OreMath.roundedRatio(5, 1, 2)).isEqualTo(3L);
    assertThat(OreMath.roundedRatio(-5, 1, 2)).isEqualTo(-2L);
  }

  @Test
  void roundedRatioDoesNotOverflowForLargeAmounts() {
    long large = Integer.MAX_VALUE * 100L;
    assertThat(OreMath.roundedRatio(large, large, large)).isEqualTo(large);
  }

  @Test
  void declaredKronorRoundsHalfUp() {
    assertThat(OreMath.declaredKronor(25_049)).isEqualTo(250L);
    assertThat(OreMath.declaredKronor(25_050)).isEqualTo(251L);
    assertThat(OreMath.declaredKronor(-25_050)).isEqualTo(-251L);
  }

  @Test
  void toMinorAcceptsAtMostTwoDecimals() {
    assertThat(OreMath.toMinor(new BigDecimal("1250.5"))).isEqualTo(125_050L);
    assertThat(OreMath.toMinor(new BigDecimal("1250.50"))).isEqualTo(125_050L);
    assertThat(OreMath.toMinor(new BigDecimal("1250.500"))).isEqualTo(125_050L);
    assertThatThrownBy(() -> OreMath.toMinor(new BigDecimal("1250.505"))).isInstanceOf(IllegalArgumentException.class);
  }
}
