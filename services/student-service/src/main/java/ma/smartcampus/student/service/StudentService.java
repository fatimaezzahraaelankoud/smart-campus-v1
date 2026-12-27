package ma.smartcampus.student.service;

import ma.smartcampus.common.error.ApiException;
import ma.smartcampus.common.security.Roles;
import ma.smartcampus.student.api.StudentResponse;
import ma.smartcampus.student.api.StudentUpdateRequest;
import ma.smartcampus.student.domain.Department;
import ma.smartcampus.student.domain.StudentProfile;
import ma.smartcampus.student.domain.StudentStatus;
import ma.smartcampus.student.repository.StudentProfileRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class StudentService {

    private final StudentProfileRepository students;
    private final DepartmentService departments;

    public StudentService(StudentProfileRepository students, DepartmentService departments) {
        this.students = students;
        this.departments = departments;
    }

    @Transactional(readOnly = true)
    public StudentResponse get(UUID id, UUID requesterId, String role) {
        requireOwnerOrAdmin(id, requesterId, role);
        return students.findById(id).map(StudentResponse::from)
                .orElseThrow(() -> ApiException.notFound("STUDENT_NOT_FOUND", "Profil étudiant introuvable"));
    }

    @Transactional(readOnly = true)
    public Page<StudentResponse> list(int page, int size, UUID departmentId, StudentStatus status, String query) {
        if (page < 0 || size < 1 || size > 100) {
            throw ApiException.badRequest("INVALID_PAGE", "La page doit être positive et la taille comprise entre 1 et 100");
        }
        String normalizedQuery = query == null || query.isBlank() ? "" : query.trim();
        PageRequest pageable = PageRequest.of(page, size, Sort.by("fullName").ascending());
        return students.search(departmentId, status, normalizedQuery, pageable).map(StudentResponse::from);
    }

    @Transactional
    public StudentResponse update(UUID id, StudentUpdateRequest request) {
        StudentProfile student = students.findById(id)
                .orElseThrow(() -> ApiException.notFound("STUDENT_NOT_FOUND", "Profil étudiant introuvable"));
        Department department = request.departmentId() == null ? null : departments.require(request.departmentId());
        student.update(request.fullName().trim(), department, request.yearOfStudy(), request.status());
        return StudentResponse.from(student);
    }

    private static void requireOwnerOrAdmin(UUID requestedId, UUID requesterId, String role) {
        if (!Roles.ADMIN.equals(role) && !requestedId.equals(requesterId)) {
            throw ApiException.forbidden("STUDENT_ACCESS_DENIED", "Vous ne pouvez consulter que votre propre profil");
        }
    }
}
