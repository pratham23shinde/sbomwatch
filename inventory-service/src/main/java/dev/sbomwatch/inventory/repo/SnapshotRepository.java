package dev.sbomwatch.inventory.repo;

import dev.sbomwatch.inventory.domain.SnapshotEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface SnapshotRepository extends JpaRepository<SnapshotEntity, String> {

    List<SnapshotEntity> findByServiceIdOrderByIngestedAtDesc(String serviceId);

    @Query("select max(s.ingestedAt) from SnapshotEntity s")
    java.time.Instant latestIngestAt();

    @Modifying
    @Query("delete from SnapshotEntity s where s.serviceId = :serviceId")
    void deleteByServiceId(@Param("serviceId") String serviceId);
}
