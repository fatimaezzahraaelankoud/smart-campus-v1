package ma.smartcampus.teacher.api;

import ma.smartcampus.teacher.domain.Course;

import java.util.UUID;

public record CourseResponse(UUID id, String code, String title, String description,
                             String departmentCode, int studyYear, UUID teacherId, UUID createdBy) {

    public static CourseResponse from(Course course) {
        return new CourseResponse(course.getId(), course.getCode(), course.getTitle(),
                course.getDescription(), course.getDepartmentCode(), course.getStudyYear(),
                course.getTeacherId(), course.getCreatedBy());
    }
}
