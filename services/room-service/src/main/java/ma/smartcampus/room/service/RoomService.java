package ma.smartcampus.room.service;

import ma.smartcampus.common.error.ApiException;
import ma.smartcampus.room.api.RoomRequest;
import ma.smartcampus.room.api.RoomResponse;
import ma.smartcampus.room.domain.CampusRoom;
import ma.smartcampus.room.repository.RoomRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class RoomService {

    private final RoomRepository rooms;
    private final BuildingService buildings;

    public RoomService(RoomRepository rooms, BuildingService buildings) {
        this.rooms = rooms;
        this.buildings = buildings;
    }

    @Transactional(readOnly = true)
    public List<RoomResponse> list() {
        return rooms.findAllByOrderByBuilding_NameAscCodeAsc().stream().map(RoomResponse::from).toList();
    }

    @Transactional
    public RoomResponse create(RoomRequest request) {
        var building = buildings.require(request.buildingId());
        CampusRoom room = new CampusRoom(building, request.code().trim().toUpperCase(),
                request.name().trim(), request.capacity(), request.type());
        return RoomResponse.from(rooms.save(room));
    }
}
