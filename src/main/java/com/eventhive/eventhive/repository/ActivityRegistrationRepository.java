package com.eventhive.eventhive.repository;

import com.eventhive.eventhive.entity.ActivityRegistration;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ActivityRegistrationRepository extends JpaRepository<ActivityRegistration, Long> {

    List<ActivityRegistration> findByActivityEventIdOrderByRegisteredAtDesc(Long eventId);

    List<ActivityRegistration> findByActivityEventIdInOrderByRegisteredAtDesc(List<Long> eventIds);

    List<ActivityRegistration> findByStudentIdOrderByRegisteredAtDesc(Long studentId);

    Optional<ActivityRegistration> findByActivityIdAndStudentId(Long activityId, Long studentId);

    long countByActivityIdAndStatus(Long activityId, String status);

    long countByActivityIdAndStatusIn(Long activityId, List<String> statuses);
}
