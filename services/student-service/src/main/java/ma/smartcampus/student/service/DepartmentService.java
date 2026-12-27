package ma.smartcampus.student.service;

import ma.smartcampus.common.error.ApiException;
import ma.smartcampus.student.api.DepartmentRequest;
import ma.smartcampus.student.api.DepartmentResponse;
import ma.smartcampus.student.domain.Department;
import ma.smartcampus.student.repository.DepartmentRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
public class DepartmentService {

    private final DepartmentRepository departments;

    public DepartmentService(DepartmentRepository departments) {
        this.departments = departments;
    }

    @Transactional(readOnly = true)
    public List<DepartmentResponse> list() {
        return departments.findAllByOrderByNameAsc().stream().map(DepartmentResponse::from).toList();
    }

    @Transactional
    public DepartmentResponse create(DepartmentRequest request) {
        String code = normalizeCode(request.code());
        String name = request.name().trim();
        if (departments.existsByCode(code) || departments.existsByName(name)) {
            throw ApiException.conflict("DEPARTMENT_ALREADY_EXISTS", "Le code ou le nom de filière existe déjà");
        }
        try {
            return DepartmentResponse.from(departments.saveAndFlush(new Department(code, name, request.active())));
        } catch (DataIntegrityViolationException e) {
            throw ApiException.conflict("DEPARTMENT_ALREADY_EXISTS", "Le code ou le nom de filière existe déjà");
        }
    }

    @Transactional
    public DepartmentResponse update(UUID id, DepartmentRequest request) {
        Department department = departments.findById(id)
                .orElseThrow(() -> ApiException.notFound("DEPARTMENT_NOT_FOUND", "Filière introuvable"));
        String code = normalizeCode(request.code());
        String name = request.name().trim();
        if (departments.existsByCodeAndIdNot(code, id)
                || departments.existsByNameIgnoreCaseAndIdNot(name, id)) {
            throw ApiException.conflict("DEPARTMENT_ALREADY_EXISTS", "Le code ou le nom de filière existe déjà");
        }
        department.update(code, name, request.active());
        try {
            return DepartmentResponse.from(departments.saveAndFlush(department));
        } catch (DataIntegrityViolationException e) {
            throw ApiException.conflict("DEPARTMENT_ALREADY_EXISTS", "Le code ou le nom de filière existe déjà");
        }
    }

    @Transactional
    public void delete(UUID id) {
        Department department = departments.findById(id)
                .orElseThrow(() -> ApiException.notFound("DEPARTMENT_NOT_FOUND", "Filière introuvable"));
        try {
            departments.delete(department);
            departments.flush();
        } catch (DataIntegrityViolationException e) {
            throw ApiException.conflict("DEPARTMENT_IN_USE", "Une filière attribuée à des étudiants ne peut pas être supprimée");
        }
    }

    @Transactional(readOnly = true)
    public Department require(UUID id) {
        return departments.findById(id)
                .orElseThrow(() -> ApiException.badRequest("DEPARTMENT_NOT_FOUND", "Filière introuvable"));
    }

    private static String normalizeCode(String code) {
        return code.trim().toUpperCase(Locale.ROOT);
    }
}
