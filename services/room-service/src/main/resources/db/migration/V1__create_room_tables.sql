CREATE TABLE buildings (
    id UUID PRIMARY KEY,
    code VARCHAR(20) NOT NULL UNIQUE,
    name VARCHAR(120) NOT NULL UNIQUE,
    address VARCHAR(240) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE TABLE rooms (
    id UUID PRIMARY KEY,
    building_id UUID NOT NULL REFERENCES buildings(id),
    code VARCHAR(20) NOT NULL,
    name VARCHAR(120) NOT NULL,
    capacity INTEGER NOT NULL,
    type VARCHAR(30) NOT NULL,
    status VARCHAR(30) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uq_room_building_code UNIQUE (building_id, code),
    CONSTRAINT chk_room_capacity CHECK (capacity > 0 AND capacity <= 1000)
);

CREATE INDEX idx_room_building ON rooms(building_id);

CREATE TABLE room_reservations (
    id UUID PRIMARY KEY,
    room_id UUID NOT NULL REFERENCES rooms(id),
    requester_id UUID NOT NULL,
    purpose VARCHAR(200) NOT NULL,
    starts_at TIMESTAMP WITH TIME ZONE NOT NULL,
    ends_at TIMESTAMP WITH TIME ZONE NOT NULL,
    status VARCHAR(20) NOT NULL,
    decision_note VARCHAR(500),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT chk_reservation_time CHECK (ends_at > starts_at)
);

CREATE INDEX idx_reservation_room_time ON room_reservations(room_id, starts_at, ends_at);
CREATE INDEX idx_reservation_requester ON room_reservations(requester_id, starts_at);
