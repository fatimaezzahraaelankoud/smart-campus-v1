package ma.smartcampus.room.repository;

import ma.smartcampus.room.domain.Building;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface BuildingRepository extends JpaRepository<Building, UUID> {

    List<Building> findAllByOrderByNameAsc();

    boolean existsByCode(String code);
}
