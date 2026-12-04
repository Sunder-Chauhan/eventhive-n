package com.eventhive.eventhive.repository;

import com.eventhive.eventhive.entity.Activity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ActivityRepository extends JpaRepository<Activity, Long> {

    List<Activity> findByEventIdAndDeletedFalseOrderByIdDesc(Long eventId);

    List<Activity> findByDeletedFalseOrderByIdDesc();
}
