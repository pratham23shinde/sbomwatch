package dev.sbomwatch.inventory.repo;

import dev.sbomwatch.inventory.domain.Ecosystem;
import dev.sbomwatch.inventory.domain.ServiceEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ServiceRepository extends JpaRepository<ServiceEntity, String> {

    boolean existsByName(String name);

    /** Services whose active snapshot ships this package, in any version. */
    @Query("select count(c) from ComponentEntity c, ServiceEntity s where c.snapshotId = s.activeSnapshotId")
    long countActiveComponents();

    java.util.List<ServiceEntity> findAllByOrderByNameAsc();

    @Query("select distinct s.id from ServiceEntity s, ComponentEntity c "
            + "where c.snapshotId = s.activeSnapshotId and c.ecosystem = :ecosystem and c.name = :name")
    List<String> findIdsShipping(@Param("ecosystem") Ecosystem ecosystem, @Param("name") String name);
}
