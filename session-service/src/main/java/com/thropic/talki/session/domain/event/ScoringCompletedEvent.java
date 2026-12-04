package com.thropic.talki.session.domain.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Contrato local del evento {@code scoring.completed} emitido por scoring-service.
 * Solo se declaran los campos que este bounded context necesita para cerrar la
 * sesión; el resto del payload (puntajes, muletillas) se ignora.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public class ScoringCompletedEvent {

    private String eventId;
    private String sessionId;
    private String userId;

    public ScoringCompletedEvent() {
    }

    public ScoringCompletedEvent(String eventId, String sessionId, String userId) {
        this.eventId = eventId;
        this.sessionId = sessionId;
        this.userId = userId;
    }

    public String getEventId() { return eventId; }
    public void setEventId(String eventId) { this.eventId = eventId; }

    public String getSessionId() { return sessionId; }
    public void setSessionId(String sessionId) { this.sessionId = sessionId; }

    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }
}
