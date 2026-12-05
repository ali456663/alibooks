package se.cloudshop.audit;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "audit_events")
public class AuditEvent {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  private String eventType;
  private String entityType;
  private String entityId;
  @Column(name = "event_action")
  private String action;
  private String reference;
  private String message;
  @Column(precision = 19, scale = 2)
  private BigDecimal amount = BigDecimal.ZERO.setScale(2);
  @Column(name = "amount_minor")
  private Long amountMinor;
  @Column(name = "currency_code", nullable = false, length = 3)
  private String currencyCode = "SEK";
  private String actorEmail;
  private Instant createdAt;

  public AuditEvent() {
  }

  public AuditEvent(String eventType, String entityType, String entityId, String action, String reference, String message, int amount, String actorEmail) {
    this(eventType, entityType, entityId, action, reference, message, Math.multiplyExact((long) amount, 100L), actorEmail, true);
  }

  private AuditEvent(String eventType, String entityType, String entityId, String action, String reference, String message, long amountMinor, String actorEmail, boolean minorUnits) {
    this.eventType = eventType;
    this.entityType = entityType;
    this.entityId = entityId;
    this.action = action;
    this.reference = reference;
    this.message = message;
    this.amountMinor = amountMinor;
    this.amount = BigDecimal.valueOf(amountMinor, 2);
    this.actorEmail = actorEmail;
    this.createdAt = Instant.now();
  }

  public static AuditEvent ofMinor(String eventType, String entityType, String entityId, String action, String reference, String message, long amountMinor, String actorEmail) {
    return new AuditEvent(eventType, entityType, entityId, action, reference, message, amountMinor, actorEmail, true);
  }

  @PostLoad
  @PrePersist
  @PreUpdate
  private void synchronizeMinorUnits() {
    if (amountMinor == null) {
      amountMinor = amount == null ? 0L : amount.movePointRight(2).longValueExact();
    }
    amount = BigDecimal.valueOf(amountMinor, 2);
  }

  public Long getId() {
    return id;
  }

  public String getEventType() {
    return eventType;
  }

  public String getEntityType() {
    return entityType;
  }

  public String getEntityId() {
    return entityId;
  }

  public String getAction() {
    return action;
  }

  public String getReference() {
    return reference;
  }

  public String getMessage() {
    return message;
  }

  public int getAmount() {
    return amount == null ? 0 : amount.divideToIntegralValue(BigDecimal.ONE).intValueExact();
  }

  public Long getAmountMinor() {
    return amountMinor;
  }

  public String getCurrencyCode() {
    return currencyCode;
  }

  public String getActorEmail() {
    return actorEmail;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }
}
