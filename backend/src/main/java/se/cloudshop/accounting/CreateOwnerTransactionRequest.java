package se.cloudshop.accounting;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import java.math.BigDecimal;
import java.time.LocalDate;
import se.cloudshop.order.StrictAmountDeserializer;

/** amount is in kronor with at most two decimals (ore). */
public record CreateOwnerTransactionRequest(
    String type,
    LocalDate date,
    @JsonDeserialize(using = StrictAmountDeserializer.class) BigDecimal amount,
    String description,
    String reference
) {
}
