package com.thropic.talki.session.infrastructure.messaging.consumer;

import com.thropic.talki.session.domain.event.ScoringCompletedEvent;
import com.thropic.talki.session.domain.model.entities.AppUser;
import com.thropic.talki.session.domain.model.entities.Session;
import com.thropic.talki.session.domain.model.valueobjects.SessionStatus;
import com.thropic.talki.session.infrastructure.persistence.jpa.repositories.SessionRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** Hallazgo VAL-01: la sesión debe dejar "Procesando" cuando llega el puntaje. */
@ExtendWith(MockitoExtension.class)
class ScoringCompletedConsumerTest {

    @Mock
    private SessionRepository sessionRepository;

    @InjectMocks
    private ScoringCompletedConsumer consumer;

    private static Session sessionOf(Long ownerId, boolean finalized) {
        Session session = new Session("Práctica", "free", new AppUser(ownerId, "demo@upc.edu.pe", "demo", "ciclos_6_10"));
        session.start();
        if (finalized) {
            session.finalizeSession();
        }
        return session;
    }

    @Test
    void handle_whenSessionIsProcessing_shouldMarkItCompleted() {
        Session session = sessionOf(42L, true);
        when(sessionRepository.findById(7L)).thenReturn(Optional.of(session));

        consumer.handle(new ScoringCompletedEvent("e1", "7", "42"));

        assertThat(session.getStatus()).isEqualTo(SessionStatus.COMPLETED);
        verify(sessionRepository).save(session);
    }

    @Test
    void handle_whenDeliveredTwice_shouldStayCompleted_idempotent() {
        Session session = sessionOf(42L, true);
        when(sessionRepository.findById(7L)).thenReturn(Optional.of(session));

        consumer.handle(new ScoringCompletedEvent("e1", "7", "42"));
        consumer.handle(new ScoringCompletedEvent("e1", "7", "42"));

        assertThat(session.getStatus()).isEqualTo(SessionStatus.COMPLETED);
        verify(sessionRepository, times(1)).save(session);
    }

    @Test
    void handle_whenSessionIsStillRecording_shouldNotChangeIt() {
        Session session = sessionOf(42L, false);
        when(sessionRepository.findById(7L)).thenReturn(Optional.of(session));

        consumer.handle(new ScoringCompletedEvent("e1", "7", "42"));

        assertThat(session.getStatus()).isEqualTo(SessionStatus.RECORDING);
        verify(sessionRepository, never()).save(any());
    }

    @Test
    void handle_whenUserDoesNotOwnTheSession_shouldIgnoreIt() {
        Session session = sessionOf(42L, true);
        when(sessionRepository.findById(7L)).thenReturn(Optional.of(session));

        consumer.handle(new ScoringCompletedEvent("e1", "7", "99"));

        assertThat(session.getStatus()).isEqualTo(SessionStatus.PROCESSING);
        verify(sessionRepository, never()).save(any());
    }

    @Test
    void handle_whenSessionIdIsUnknownOrInvalid_shouldDiscardWithoutError() {
        when(sessionRepository.findById(8L)).thenReturn(Optional.empty());

        consumer.handle(new ScoringCompletedEvent("e1", "8", "42"));
        consumer.handle(new ScoringCompletedEvent("e2", "practica-abc", "42"));
        consumer.handle(new ScoringCompletedEvent("e3", null, "42"));

        verify(sessionRepository, never()).save(any());
        verify(sessionRepository, times(1)).findById(any());
    }
}
