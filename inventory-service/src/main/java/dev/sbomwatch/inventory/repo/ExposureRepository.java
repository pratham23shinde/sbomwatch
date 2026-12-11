package dev.sbomwatch.inventory.repo;

import dev.sbomwatch.inventory.domain.ExposureEntity;
import dev.sbomwatch.inventory.domain.ExposureStatus;
import dev.sbomwatch.inventory.domain.Severity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ExposureRepository extends JpaRepository<ExposureEntity, String> {

    List<ExposureEntity> findByServiceId(String serviceId);

    List<ExposureEntity> findByAdvisoryIdOrderByServiceIdAsc(String advisoryId);

    List<ExposureEntity> findByStatusNot(ExposureStatus status);

    @Query("select e from ExposureEntity e where e.serviceId = :serviceId and "
            + "(:status is null or e.status = :status) and (:severity is null or e.severity = :severity)")
    Page<ExposureEntity> search(@Param("serviceId") String serviceId, @Param("status") ExposureStatus status,
                                @Param("severity") Severity severity, Pageable pageable);

    @Query("select e from ExposureEntity e where (:status is null or e.status = :status) and "
            + "(:severity is null or e.severity = :severity)")
    Page<ExposureEntity> searchAll(@Param("status") ExposureStatus status, @Param("severity") Severity severity,
                                   Pageable pageable);

    @Modifying
    @Query("delete from ExposureEntity e where e.serviceId = :serviceId")
    void deleteByServiceId(@Param("serviceId") String serviceId);

    long countByServiceIdAndStatusNot(String serviceId, ExposureStatus status);

}
