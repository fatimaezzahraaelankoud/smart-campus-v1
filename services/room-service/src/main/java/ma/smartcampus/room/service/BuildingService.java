package ma.smartcampus.room.service;

import ma.smartcampus.common.error.ApiException;
import ma.smartcampus.room.api.BuildingRequest;
import ma.smartcampus.room.api.BuildingResponse;
import ma.smartcampus.room.domain.Building;
import ma.smartcampus.room.repository.BuildingRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
public class BuildingService {

    private final BuildingRepository buildings;

    public BuildingService(BuildingRepository buildings) {
        this.buildings = buildings;
    }

    @Transactional(readOnly = true)
    public List<BuildingResponse> list() {
        return buildings.findAllByOrderByNameAsc().stream().map(BuildingResponse::from).toList();
    }

    @Transactional
    public BuildingResponse create(BuildingRequest request) {
        String code = request.code().trim().toUpperCase(Locale.ROOT);
        if (buildings.existsByCode(code)) {
            throw ApiException.conflict("BUILDING_ALREADY_EXISTS", "Le code du bâtiment existe déjà");
        }
        try {
            return BuildingResponse.from(buildings.saveAndFlush(
                    new Building(code, request.name().trim(), request.address().trim())));
        } catch (DataIntegrityViolationException e) {
            throw ApiException.conflict("BUILDING_ALREADY_EXISTS", "Le code ou nom du bâtiment existe déjà");
        }
    }

    @Transactional(readOnly = true)
    public Building require(UUID id) {
        return buildings.findById(id)
                .filter(Building::isActive)
                .orElseThrow(() -> ApiException.notFound("BUILDING_NOT_FOUND", "Bâtiment introuvable ou inactif"));
    }
}
