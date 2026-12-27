package ma.smartcampus.teacher.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "courses")
public class Course {

    @Id
    private UUID id;

    @Column(nullable = false, unique = true, length = 30)
    private String code;

    @Column(nullable = false, length = 160)
    private String title;

    @Column(nullable = false, length = 4000)
    private String description;

    @Column(name = "department_code", nullable = false, length = 30)
    private String departmentCode;

    @Column(name = "study_year", nullable = false)
    private int studyYear;

    @Column(name = "teacher_id", nullable = false)
    private UUID teacherId;

    @Column(name = "created_by", nullable = false)
    private UUID createdBy;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected Course() {
    }

    public Course(String code, String title, String description, String departmentCode,
                  int studyYear, UUID teacherId, UUID createdBy) {
        this.id = UUID.randomUUID();
        this.code = code;
        this.title = title;
        this.description = description;
        this.departmentCode = departmentCode;
        this.studyYear = studyYear;
        this.teacherId = teacherId;
        this.createdBy = createdBy;
    }

    @PrePersist
    void onCreate() {
        createdAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public String getCode() {
        return code;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public String getDepartmentCode() {
        return departmentCode;
    }

    public int getStudyYear() {
        return studyYear;
    }

    public UUID getTeacherId() {
        return teacherId;
    }

    public UUID getCreatedBy() {
        return createdBy;
    }
}
