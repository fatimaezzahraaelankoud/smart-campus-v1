package ma.smartcampus.room.api;

import ma.smartcampus.room.domain.Building;

import java.util.UUID;

public record BuildingResponse(UUID id, String code, String name, String address, boolean active) {

    public static BuildingResponse from(Building building) {
        return new BuildingResponse(building.getId(), building.getCode(), building.getName(),
                building.getAddress(), building.isActive());
    }
}
