package dev.sbomwatch.inventory.repo;

import dev.sbomwatch.inventory.domain.ComponentEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ComponentRepository extends JpaRepository<ComponentEntity, String> {

    @Query("select c from ComponentEntity c where c.snapshotId = :snapshotId and "
            + "(:needle = '' or lower(c.name) like lower(concat('%', :needle, '%')))")
    Page<ComponentEntity> search(@Param("snapshotId") String snapshotId, @Param("needle") String needle,
                                 Pageable pageable);

    java.util.List<ComponentEntity> findBySnapshotId(String snapshotId);

    @Modifying
    @Query("delete from ComponentEntity c where c.snapshotId in "
            + "(select s.id from SnapshotEntity s where s.serviceId = :serviceId)")
    void deleteByServiceId(@Param("serviceId") String serviceId);
}
