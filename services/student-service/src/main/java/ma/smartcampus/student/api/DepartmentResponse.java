package ma.smartcampus.student.api;

import ma.smartcampus.student.domain.Department;

import java.util.UUID;

public record DepartmentResponse(UUID id, String code, String name, boolean active) {

    public static DepartmentResponse from(Department department) {
        return new DepartmentResponse(department.getId(), department.getCode(),
                department.getName(), department.isActive());
    }
}
