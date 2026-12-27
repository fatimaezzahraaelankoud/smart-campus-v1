package ma.smartcampus.room;

import com.fasterxml.jackson.databind.ObjectMapper;
import ma.smartcampus.room.domain.Building;
import ma.smartcampus.room.domain.CampusRoom;
import ma.smartcampus.room.domain.RoomType;
import ma.smartcampus.room.repository.BuildingRepository;
import ma.smartcampus.room.repository.RoomRepository;
import ma.smartcampus.room.repository.RoomReservationRepository;
import ma.smartcampus.room.api.ReservationRequest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class RoomServiceIntegrationTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    ObjectMapper objectMapper;

    @Autowired
    BuildingRepository buildings;

    @Autowired
    RoomRepository rooms;

    @Autowired
    RoomReservationRepository reservations;

    @Test
    void overlapping_reservations_are_rejected_but_adjacent_slots_are_allowed() throws Exception {
        CampusRoom room = createRoom();
        UUID teacherId = UUID.randomUUID();
        Instant start = Instant.now().plus(Duration.ofHours(2)).truncatedTo(java.time.temporal.ChronoUnit.SECONDS);
        Instant end = start.plus(Duration.ofHours(1));

        request(room.getId(), teacherId, start, end)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("REQUESTED"));

        request(room.getId(), teacherId, start.plus(Duration.ofMinutes(30)), end.plus(Duration.ofMinutes(30)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ROOM_ALREADY_BOOKED"));

        request(room.getId(), teacherId, end, end.plus(Duration.ofHours(1)))
                .andExpect(status().isCreated());

        assertThat(reservations.count()).isEqualTo(2);
    }

    @Test
    void students_can_request_a_room_reservation() throws Exception {
        CampusRoom room = createRoom();
        UUID studentId = UUID.randomUUID();
        Instant start = Instant.now().plus(Duration.ofHours(3));
        ReservationRequest request = new ReservationRequest(room.getId(), "Study group",
                start, start.plus(Duration.ofHours(1)));

        mockMvc.perform(post("/api/v1/reservations")
                        .with(jwt().jwt(token -> token.subject(studentId.toString()).claim("role", "ETUDIANT")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("REQUESTED"));

        assertThat(reservations.findAllByRequesterIdOrderByStartsAtDesc(studentId)).hasSize(1);
    }

    @Test
    void only_admins_can_list_all_reservations() throws Exception {
        mockMvc.perform(get("/api/v1/reservations/admin")
                        .with(jwt().jwt(token -> token.subject(UUID.randomUUID().toString()).claim("role", "ENSEIGNANT"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ADMIN_REQUIRED"));

        mockMvc.perform(get("/api/v1/reservations/admin")
                        .with(jwt().jwt(token -> token.subject(UUID.randomUUID().toString()).claim("role", "ADMIN"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray());
    }

    private org.springframework.test.web.servlet.ResultActions request(
            UUID roomId, UUID teacherId, Instant startsAt, Instant endsAt) throws Exception {
        ReservationRequest request = new ReservationRequest(roomId, "Course preparation", startsAt, endsAt);
        return mockMvc.perform(post("/api/v1/reservations")
                .with(jwt().jwt(token -> token.subject(teacherId.toString()).claim("role", "ENSEIGNANT")))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)));
    }

    private CampusRoom createRoom() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        Building building = buildings.saveAndFlush(new Building("BLD-" + suffix, "Building " + suffix, "Campus"));
        return rooms.saveAndFlush(new CampusRoom(building, "R-" + suffix, "Room " + suffix,
                40, RoomType.CLASSROOM));
    }
}
