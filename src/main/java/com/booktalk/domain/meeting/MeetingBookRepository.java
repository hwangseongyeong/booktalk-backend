package com.booktalk.domain.meeting;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface MeetingBookRepository extends JpaRepository<MeetingBook, Long> {

	List<MeetingBook> findByMeetingOrderByStartedAtAscIdAsc(Meeting meeting);

	List<MeetingBook> findByMeetingAndEndedAtIsNull(Meeting meeting);
}
