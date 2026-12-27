package ma.smartcampus.teacher.service;

import ma.smartcampus.common.error.ApiException;
import ma.smartcampus.common.security.Roles;
import ma.smartcampus.teacher.api.TeacherResponse;
import ma.smartcampus.teacher.domain.TeacherProfile;
import ma.smartcampus.teacher.repository.TeacherProfileRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class TeacherService {

    private final TeacherProfileRepository teachers;

    public TeacherService(TeacherProfileRepository teachers) {
        this.teachers = teachers;
    }

    @Transactional(readOnly = true)
    public TeacherResponse getCurrent(UUID userId, String role) {
        if (!Roles.ENSEIGNANT.equals(role)) {
            throw ApiException.forbidden("TEACHER_ACCESS_DENIED", "Un compte enseignant est requis");
        }
        return teachers.findById(userId).map(TeacherResponse::from)
                .orElseThrow(() -> ApiException.notFound("TEACHER_NOT_FOUND", "Profil enseignant introuvable"));
    }

    @Transactional(readOnly = true)
    public Page<TeacherResponse> list(int page, int size, String query) {
        if (page < 0 || size < 1 || size > 100) {
            throw ApiException.badRequest("INVALID_PAGE", "La page doit être positive et la taille comprise entre 1 et 100");
        }
        String normalizedQuery = query == null || query.isBlank() ? "" : query.trim();
        return teachers.search(normalizedQuery, PageRequest.of(page, size, Sort.by("fullName").ascending()))
                .map(TeacherResponse::from);
    }

    @Transactional
    public void addProfile(UUID userId, String email, String fullName) {
        if (!teachers.existsById(userId)) {
            teachers.save(new TeacherProfile(userId, email, fullName));
        }
    }
}
