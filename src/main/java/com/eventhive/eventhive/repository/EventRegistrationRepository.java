package com.eventhive.eventhive.repository;

import com.eventhive.eventhive.entity.EventRegistration;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface EventRegistrationRepository extends JpaRepository<EventRegistration, Long> {

    List<EventRegistration> findByStudentIdOrderByRegisteredAtDesc(Long studentId);

    List<EventRegistration> findByEventIdInOrderByRegisteredAtDesc(List<Long> eventIds);

    List<EventRegistration> findAllByOrderByRegisteredAtDesc();

    Optional<EventRegistration> findByEventIdAndStudentId(Long eventId, Long studentId);

    long countByEventIdAndStatus(Long eventId, String status);

    long countByEventIdAndRegistrationTypeAndStatus(Long eventId, String registrationType, String status);

    long countByStatus(String status);

    long countByRegistrationTypeAndStatus(String registrationType, String status);

    long countByStudentIdAndStatus(Long studentId, String status);

    long countByStudentIdAndRegistrationTypeAndStatus(Long studentId, String registrationType, String status);
}
