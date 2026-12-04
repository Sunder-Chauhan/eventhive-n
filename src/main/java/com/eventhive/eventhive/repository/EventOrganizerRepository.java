package com.eventhive.eventhive.repository;

import com.eventhive.eventhive.entity.EventOrganizer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface EventOrganizerRepository extends JpaRepository<EventOrganizer, Long> {

    Optional<EventOrganizer> findByEventId(Long eventId);

    List<EventOrganizer> findByOrganizerId(Long organizerId);
}
