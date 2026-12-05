package org.onamhs.scrollfact.analysis;
import jakarta.persistence.*;
@Entity @Table(name="gemini_limits")
public class GeminiLimit {
    @Id String model;
    int rpm;
    long tpm;
    long updatedAt;
    protected GeminiLimit() {}
    GeminiLimit(String model, int rpm, long tpm) { this.model=model; this.rpm=rpm; this.tpm=tpm; this.updatedAt=System.currentTimeMillis(); }
}
