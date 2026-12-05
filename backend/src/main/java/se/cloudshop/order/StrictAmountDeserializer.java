package se.cloudshop.order;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonToken;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonDeserializer;
import java.io.IOException;
import java.math.BigDecimal;

/**
 * Accepts only JSON numbers for payment amounts, read exactly from their text (no binary floating point).
 * Strings, booleans and other tokens are rejected instead of coerced. Scale is checked by RequestMoney.minor.
 */
public class StrictAmountDeserializer extends JsonDeserializer<BigDecimal> {
  @Override
  public BigDecimal deserialize(JsonParser parser, DeserializationContext context) throws IOException {
    if (!parser.hasToken(JsonToken.VALUE_NUMBER_INT) && !parser.hasToken(JsonToken.VALUE_NUMBER_FLOAT)) {
      return (BigDecimal) context.handleUnexpectedToken(BigDecimal.class, parser);
    }
    return parser.getDecimalValue();
  }
}
