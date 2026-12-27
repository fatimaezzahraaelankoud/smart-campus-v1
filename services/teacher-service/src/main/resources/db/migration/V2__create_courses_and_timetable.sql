CREATE TABLE courses (
    id UUID PRIMARY KEY,
    code VARCHAR(30) NOT NULL UNIQUE,
    title VARCHAR(160) NOT NULL,
    description VARCHAR(4000) NOT NULL,
    department_code VARCHAR(30) NOT NULL,
    study_year INTEGER NOT NULL,
    teacher_id UUID NOT NULL,
    created_by UUID NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT chk_course_study_year CHECK (study_year BETWEEN 1 AND 8)
);

CREATE INDEX idx_course_teacher ON courses(teacher_id);
CREATE INDEX idx_course_department_year ON courses(department_code, study_year);

CREATE TABLE course_sessions (
    id UUID PRIMARY KEY,
    course_id UUID NOT NULL REFERENCES courses(id),
    teacher_id UUID NOT NULL,
    room_id UUID,
    starts_at TIMESTAMP WITH TIME ZONE NOT NULL,
    ends_at TIMESTAMP WITH TIME ZONE NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT chk_course_session_time CHECK (ends_at > starts_at)
);

CREATE INDEX idx_course_session_time ON course_sessions(starts_at, ends_at);
CREATE INDEX idx_course_session_teacher ON course_sessions(teacher_id, starts_at, ends_at);
CREATE INDEX idx_course_session_room ON course_sessions(room_id, starts_at, ends_at);
