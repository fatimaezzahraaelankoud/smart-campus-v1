package ma.smartcampus.room.api;

import ma.smartcampus.room.domain.CampusRoom;
import ma.smartcampus.room.domain.RoomStatus;
import ma.smartcampus.room.domain.RoomType;

import java.util.UUID;

public record RoomResponse(
        UUID id,
        UUID buildingId,
        String buildingName,
        String code,
        String name,
        int capacity,
        RoomType type,
        RoomStatus status) {

    public static RoomResponse from(CampusRoom room) {
        return new RoomResponse(room.getId(), room.getBuilding().getId(), room.getBuilding().getName(),
                room.getCode(), room.getName(), room.getCapacity(), room.getType(), room.getStatus());
    }
}
