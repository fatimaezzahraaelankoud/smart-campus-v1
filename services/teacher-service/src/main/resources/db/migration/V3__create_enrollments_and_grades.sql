CREATE TABLE course_enrollments (
    id UUID PRIMARY KEY,
    course_id UUID NOT NULL REFERENCES courses(id),
    student_id UUID NOT NULL,
    status VARCHAR(20) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uq_course_enrollment UNIQUE (course_id, student_id),
    CONSTRAINT chk_course_enrollment_status CHECK (status IN ('REQUESTED', 'ENROLLED', 'REJECTED'))
);

CREATE INDEX idx_enrollment_student ON course_enrollments(student_id, created_at);
CREATE INDEX idx_enrollment_course_status ON course_enrollments(course_id, status);

CREATE TABLE course_grades (
    id UUID PRIMARY KEY,
    course_id UUID NOT NULL REFERENCES courses(id),
    student_id UUID NOT NULL,
    score NUMERIC(4, 2) NOT NULL,
    feedback VARCHAR(1000),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uq_course_grade UNIQUE (course_id, student_id),
    CONSTRAINT chk_course_grade_score CHECK (score >= 0 AND score <= 20)
);

CREATE INDEX idx_grade_student ON course_grades(student_id, updated_at);
