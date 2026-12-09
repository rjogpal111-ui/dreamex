package com.rajpolymath.dreamex.safety;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface ReportRepository extends JpaRepository<Report, Long> {

    /** Open reports oldest first, so nothing waits forever; closed ones newest first. */
    List<Report> findByStatusOrderByCreatedAtAscIdAsc(Report.Status status, Pageable pageable);

    List<Report> findByStatusInOrderByResolvedAtDescIdDesc(Collection<Report.Status> statuses, Pageable pageable);

    long countByStatus(Report.Status status);

    @Query("select r from Report r where r.status = com.rajpolymath.dreamex.safety.Report.Status.OPEN "
            + "and r.videoId = :videoId")
    List<Report> openForVideo(@Param("videoId") Long videoId);

    /** Open reports about this person or any of their videos. */
    @Query("select r from Report r where r.status = com.rajpolymath.dreamex.safety.Report.Status.OPEN "
            + "and (r.userId = :userId or r.videoId in (select v.id from Video v where v.author.id = :userId))")
    List<Report> openForUser(@Param("userId") Long userId);

    /** How many reports (open or not) each video and each person has had, to spot repeat offenders. */
    @Query("select r.videoId, count(r) from Report r where r.videoId in :ids group by r.videoId")
    List<Object[]> countByVideoIds(@Param("ids") Collection<Long> ids);

    @Query("select r.userId, count(r) from Report r where r.userId in :ids group by r.userId")
    List<Object[]> countByUserIds(@Param("ids") Collection<Long> ids);
}
