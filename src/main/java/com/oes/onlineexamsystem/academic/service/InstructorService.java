package com.oes.onlineexamsystem.academic.service;

import com.oes.onlineexamsystem.academic.dto.InstructorDto;
import com.oes.onlineexamsystem.academic.entity.CourseOffering;
import com.oes.onlineexamsystem.academic.entity.Department;
import com.oes.onlineexamsystem.academic.entity.Instructor;
import com.oes.onlineexamsystem.academic.entity.Program;
import com.oes.onlineexamsystem.academic.repository.CourseOfferingRepository;
import com.oes.onlineexamsystem.academic.repository.DepartmentRepository;
import com.oes.onlineexamsystem.academic.repository.InstructorRepository;
import com.oes.onlineexamsystem.academic.repository.ProgramRepository;
import com.oes.onlineexamsystem.common.exception.DuplicateResourceException;
import com.oes.onlineexamsystem.common.exception.ResourceNotFoundException;
import com.oes.onlineexamsystem.user.entity.RoleName;
import com.oes.onlineexamsystem.user.entity.User;
import com.oes.onlineexamsystem.user.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class InstructorService {

    private final InstructorRepository instructorRepository;
    private final UserRepository userRepository;
    private final DepartmentRepository departmentRepository;
    private final ProgramRepository programRepository;
    private final CourseOfferingRepository courseOfferingRepository;

    public InstructorService(InstructorRepository instructorRepository,
                             UserRepository userRepository,
                             DepartmentRepository departmentRepository,
                             ProgramRepository programRepository,
                             CourseOfferingRepository courseOfferingRepository) {
        this.instructorRepository = instructorRepository;
        this.userRepository = userRepository;
        this.departmentRepository = departmentRepository;
        this.programRepository = programRepository;
        this.courseOfferingRepository = courseOfferingRepository;
    }

    @Transactional
    public List<InstructorDto> getAllInstructors() {
        syncInstructorsFromUsers();
        return instructorRepository.findAll().stream()
                .map(InstructorDto::fromEntity)
                .toList();
    }

    @Transactional
    public List<InstructorDto> getScopedInstructors(Long programId, Long departmentId, Long courseOfferingId) {
        syncInstructorsFromUsers();
        if (courseOfferingId != null) {
            CourseOffering offering = courseOfferingRepository.findById(courseOfferingId)
                    .orElseThrow(() -> new ResourceNotFoundException("Course Assignment", "id", courseOfferingId));
            return offering.getInstructor() != null
                    ? List.of(InstructorDto.fromEntity(offering.getInstructor()))
                    : List.of();
        }
        if (programId != null) {
            Program program = programRepository.findById(programId)
                    .orElseThrow(() -> new ResourceNotFoundException("Program", "id", programId));
            Map<Long, Instructor> scoped = new LinkedHashMap<>();
            instructorRepository.findByDepartmentId(program.getDepartment().getId())
                    .forEach(ins -> scoped.put(ins.getId(), ins));
            courseOfferingRepository.findScopedOfferings(programId, null).stream()
                    .map(CourseOffering::getInstructor)
                    .filter(ins -> ins != null)
                    .forEach(ins -> scoped.put(ins.getId(), ins));
            return scoped.values().stream()
                    .map(InstructorDto::fromEntity)
                    .toList();
        }
        if (departmentId != null) {
            return instructorRepository.findByDepartmentId(departmentId).stream()
                    .map(InstructorDto::fromEntity)
                    .toList();
        }
        return instructorRepository.findAll().stream()
                .map(InstructorDto::fromEntity)
                .toList();
    }

    @Transactional(readOnly = true)
    public InstructorDto getInstructorByUserId(Long userId) {
        Instructor instructor = instructorRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Instructor", "userId", userId));
        return InstructorDto.fromEntity(instructor);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void syncInstructorsFromUsers() {
        List<User> instructorUsers = userRepository.findAll().stream()
                .filter(u -> u.getRoles() != null && u.getRoles().stream()
                        .anyMatch(r -> r.getName() == RoleName.ROLE_INSTRUCTOR))
                .toList();

        List<Department> departments = departmentRepository.findAll();
        Department defaultDept = departments.isEmpty() ? null : departments.get(0);

        for (User u : instructorUsers) {
            if (!instructorRepository.existsByUserId(u.getId())) {
                if (defaultDept != null) {
                    String baseEmpId = "INS-" + String.format("%03d", u.getId());
                    String empId = baseEmpId;
                    if (instructorRepository.existsByEmployeeIdIgnoreCase(empId)) {
                        empId = "INS-" + u.getId() + "-" + (System.currentTimeMillis() % 1000);
                    }
                    Instructor instructor = Instructor.builder()
                            .user(u)
                            .department(defaultDept)
                            .employeeId(empId)
                            .specialization("General Faculty")
                            .build();
                    instructorRepository.save(instructor);
                }
            }
        }
    }

    @Transactional
    public InstructorDto createInstructor(InstructorDto dto) {
        if (instructorRepository.existsByEmployeeIdIgnoreCase(dto.getEmployeeId().trim())) {
            throw new DuplicateResourceException("Instructor", "employeeId", dto.getEmployeeId());
        }
        if (instructorRepository.existsByUserId(dto.getUserId())) {
            throw new DuplicateResourceException("Instructor profile", "userId", dto.getUserId());
        }

        User user = userRepository.findById(dto.getUserId())
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", dto.getUserId()));

        Department department = departmentRepository.findById(dto.getDepartmentId())
                .orElseThrow(() -> new ResourceNotFoundException("Department", "id", dto.getDepartmentId()));

        Instructor instructor = Instructor.builder()
                .user(user)
                .department(department)
                .employeeId(dto.getEmployeeId().trim().toUpperCase())
                .specialization(dto.getSpecialization())
                .build();

        return InstructorDto.fromEntity(instructorRepository.save(instructor));
    }
}
