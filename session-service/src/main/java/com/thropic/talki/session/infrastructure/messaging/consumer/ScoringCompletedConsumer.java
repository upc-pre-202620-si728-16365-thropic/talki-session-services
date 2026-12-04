package com.thropic.talki.session.infrastructure.messaging.consumer;

import com.thropic.talki.session.domain.event.ScoringCompletedEvent;
import com.thropic.talki.session.domain.model.entities.Session;
import com.thropic.talki.session.domain.model.valueobjects.SessionStatus;
import com.thropic.talki.session.infrastructure.messaging.config.RabbitMQConfig;
import com.thropic.talki.session.infrastructure.persistence.jpa.repositories.SessionRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

/**
 * Consumidor de {@code scoring.completed}: cuando el puntaje de una práctica está
 * listo, la sesión pasa de PROCESSING (o ANALYSIS_PENDING) a COMPLETED.
 *
 * <p>Hallazgo de la validación VAL-01: sin este consumidor la sesión se quedaba en
 * "Procesando" aunque el reporte ya se mostraba.
 *
 * <p>Idempotente: una entrega repetida sobre una sesión ya COMPLETED no cambia nada.
 * Un sessionId desconocido o no numérico se descarta sin reintentos.
 */
@Component
public class ScoringCompletedConsumer {

    private static final Logger log = LoggerFactory.getLogger(ScoringCompletedConsumer.class);

    private final SessionRepository sessionRepository;

    public ScoringCompletedConsumer(SessionRepository sessionRepository) {
        this.sessionRepository = sessionRepository;
    }

    @RabbitListener(queues = RabbitMQConfig.SCORING_COMPLETED_QUEUE)
    @Transactional
    public void handle(ScoringCompletedEvent event) {
        Optional<Long> sessionId = parseId(event.getSessionId());
        if (sessionId.isEmpty()) {
            log.warn("[session-service] scoring.completed con sessionId inválido '{}' — descartando",
                    event.getSessionId());
            return;
        }
        Optional<Session> found = sessionRepository.findById(sessionId.get());
        if (found.isEmpty()) {
            log.info("[session-service] scoring.completed para sesión desconocida {} — ignorado", sessionId.get());
            return;
        }
        Session session = found.get();
        Optional<Long> eventUserId = parseId(event.getUserId());
        if (eventUserId.isPresent() && !eventUserId.get().equals(session.getUser().getId())) {
            log.warn("[session-service] scoring.completed de userId={} no coincide con el dueño de la sesión {} — ignorado",
                    eventUserId.get(), sessionId.get());
            return;
        }
        SessionStatus status = session.getStatus();
        if (status != SessionStatus.PROCESSING && status != SessionStatus.ANALYSIS_PENDING) {
            log.info("[session-service] scoring.completed para sesión {} en estado {} — sin cambios",
                    sessionId.get(), status);
            return;
        }
        session.markAsCompleted();
        sessionRepository.save(session);
        log.info("[session-service] Sesión {} marcada COMPLETED tras scoring.completed (eventId={})",
                sessionId.get(), event.getEventId());
    }

    private static Optional<Long> parseId(String raw) {
        if (raw == null || raw.isBlank()) {
            return Optional.empty();
        }
        try {
            return Optional.of(Long.parseLong(raw.trim()));
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
    }
}
