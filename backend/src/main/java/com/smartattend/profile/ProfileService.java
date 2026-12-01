package com.smartattend.profile;

import com.smartattend.audit.AuditService;
import com.smartattend.catalog.CourseOffering;
import com.smartattend.catalog.CourseOfferingRepository;
import com.smartattend.catalog.Department;
import com.smartattend.catalog.DepartmentRepository;
import com.smartattend.catalog.Section;
import com.smartattend.catalog.SectionRepository;
import com.smartattend.common.exception.ApiException;
import com.smartattend.user.Role;
import com.smartattend.user.User;
import com.smartattend.user.UserRepository;
import com.smartattend.user.UserStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

@Service
public class ProfileService {

    private final UserRepository userRepository;
    private final StudentProfileRepository studentProfileRepository;
    private final FacultyProfileRepository facultyProfileRepository;
    private final DepartmentRepository departmentRepository;
    private final SectionRepository sectionRepository;
    private final CourseOfferingRepository offeringRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final FacultyMappingRepository facultyMappingRepository;
    private final AuditService auditService;

    public ProfileService(UserRepository userRepository,
                          StudentProfileRepository studentProfileRepository,
                          FacultyProfileRepository facultyProfileRepository,
                          DepartmentRepository departmentRepository,
                          SectionRepository sectionRepository,
                          CourseOfferingRepository offeringRepository,
                          EnrollmentRepository enrollmentRepository,
                          FacultyMappingRepository facultyMappingRepository,
                          AuditService auditService) {
        this.userRepository = userRepository;
        this.studentProfileRepository = studentProfileRepository;
        this.facultyProfileRepository = facultyProfileRepository;
        this.departmentRepository = departmentRepository;
        this.sectionRepository = sectionRepository;
        this.offeringRepository = offeringRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.facultyMappingRepository = facultyMappingRepository;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public ProfileDtos.ProfileMeResponse getMyProfile(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> ApiException.notFound("USER_NOT_FOUND", "User not found"));

        ProfileDtos.StudentProfileInfo studentInfo = null;
        ProfileDtos.FacultyProfileInfo facultyInfo = null;

        if (user.getRole() == Role.STUDENT) {
            studentInfo = studentProfileRepository.findByUserId(userId)
                    .map(sp -> new ProfileDtos.StudentProfileInfo(
                            sp.getId(),
                            sp.getRollNumber(),
                            sp.getDepartment().getId(),
                            sp.getDepartment().getCode(),
                            sp.getDepartment().getName(),
                            sp.getSection().getId(),
                            sp.getSection().getName(),
                            sp.getYear(),
                            sp.getPhone()
                    ))
                    .orElse(null);
        } else if (user.getRole() == Role.FACULTY) {
            facultyInfo = facultyProfileRepository.findByUserId(userId)
                    .map(fp -> new ProfileDtos.FacultyProfileInfo(
                            fp.getId(),
                            fp.getEmployeeId(),
                            fp.getDepartment().getId(),
                            fp.getDepartment().getCode(),
                            fp.getDepartment().getName(),
                            fp.getDesignation(),
                            fp.getPhone()
                    ))
                    .orElse(null);
        }

        return new ProfileDtos.ProfileMeResponse(
                user.getId(),
                user.getEmail(),
                user.getFullName(),
                user.getRole(),
                user.getStatus(),
                studentInfo,
                facultyInfo
        );
    }

    @Transactional
    public ProfileDtos.ProfileMeResponse saveStudentProfile(Long userId,
                                                            ProfileDtos.StudentProfileRequest req,
                                                            String ipAddress) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> ApiException.notFound("USER_NOT_FOUND", "User not found"));
        if (user.getRole() != Role.STUDENT) {
            throw ApiException.forbidden("ROLE_MISMATCH", "Only students can complete a student profile");
        }

        Department dept = departmentRepository.findById(req.departmentId())
                .orElseThrow(() -> ApiException.notFound("DEPARTMENT_NOT_FOUND", "Department not found"));
        Section section = sectionRepository.findById(req.sectionId())
                .orElseThrow(() -> ApiException.notFound("SECTION_NOT_FOUND", "Section not found"));
        if (!section.getDepartment().getId().equals(dept.getId())) {
            throw ApiException.badRequest("SECTION_DEPT_MISMATCH", "Section does not belong to selected department");
        }

        String normalizedRoll = req.rollNumber().trim().toUpperCase();
        StudentProfile profile = studentProfileRepository.findByUserId(userId).orElseGet(StudentProfile::new);
        if (profile.getId() == null || !normalizedRoll.equalsIgnoreCase(profile.getRollNumber())) {
            if (studentProfileRepository.existsByRollNumberIgnoreCase(normalizedRoll)) {
                throw ApiException.conflict("ROLL_NUMBER_EXISTS", "Roll number already registered");
            }
        }

        profile.setUser(user);
        profile.setRollNumber(normalizedRoll);
        profile.setDepartment(dept);
        profile.setSection(section);
        profile.setYear(req.year());
        profile.setPhone(req.phone().trim());
        profile = studentProfileRepository.save(profile);

        if (req.offeringIds() != null && !req.offeringIds().isEmpty()) {
            for (Long offeringId : req.offeringIds()) {
                CourseOffering offering = offeringRepository.findById(offeringId)
                        .orElseThrow(() -> ApiException.notFound("OFFERING_NOT_FOUND", "Course offering not found: " + offeringId));
                if (!offering.getSection().getId().equals(section.getId())) {
                    throw ApiException.badRequest("OFFERING_SECTION_MISMATCH", "Offering does not belong to student's section");
                }
                Enrollment enrollment = enrollmentRepository.findByStudentIdAndOfferingId(profile.getId(), offeringId)
                        .orElseGet(Enrollment::new);
                enrollment.setStudent(profile);
                enrollment.setOffering(offering);
                enrollment.setStatus(EnrollmentStatus.ACTIVE);
                enrollmentRepository.save(enrollment);
            }
        }

        if (user.getStatus() == UserStatus.PENDING_PROFILE) {
            user.setStatus(UserStatus.ACTIVE);
            userRepository.save(user);
        }

        auditService.log(
                user.getId(),
                user.getRole().name(),
                "PROFILE_COMPLETED",
                "STUDENT_PROFILE",
                String.valueOf(profile.getId()),
                Map.of("rollNumber", profile.getRollNumber(), "sectionId", section.getId()),
                ipAddress
        );

        return getMyProfile(userId);
    }

    @Transactional
    public ProfileDtos.ProfileMeResponse saveFacultyProfile(Long userId,
                                                            ProfileDtos.FacultyProfileRequest req,
                                                            String ipAddress) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> ApiException.notFound("USER_NOT_FOUND", "User not found"));
        if (user.getRole() != Role.FACULTY) {
            throw ApiException.forbidden("ROLE_MISMATCH", "Only faculty can complete a faculty profile");
        }

        Department dept = departmentRepository.findById(req.departmentId())
                .orElseThrow(() -> ApiException.notFound("DEPARTMENT_NOT_FOUND", "Department not found"));

        String normalizedEmpId = req.employeeId().trim().toUpperCase();
        FacultyProfile profile = facultyProfileRepository.findByUserId(userId).orElseGet(FacultyProfile::new);
        if (profile.getId() == null || !normalizedEmpId.equalsIgnoreCase(profile.getEmployeeId())) {
            if (facultyProfileRepository.existsByEmployeeIdIgnoreCase(normalizedEmpId)) {
                throw ApiException.conflict("EMPLOYEE_ID_EXISTS", "Employee ID already registered");
            }
        }

        profile.setUser(user);
        profile.setEmployeeId(normalizedEmpId);
        profile.setDepartment(dept);
        profile.setDesignation(req.designation().trim());
        profile.setPhone(req.phone().trim());
        profile = facultyProfileRepository.save(profile);

        if (req.offeringIds() != null && !req.offeringIds().isEmpty()) {
            for (Long offeringId : req.offeringIds()) {
                CourseOffering offering = offeringRepository.findById(offeringId)
                        .orElseThrow(() -> ApiException.notFound("OFFERING_NOT_FOUND", "Course offering not found: " + offeringId));
                if (facultyMappingRepository.findByFacultyIdAndOfferingId(profile.getId(), offeringId).isEmpty()) {
                    FacultyMapping mapping = new FacultyMapping();
                    mapping.setFaculty(profile);
                    mapping.setOffering(offering);
                    mapping.setStatus(FacultyMappingStatus.PENDING);
                    facultyMappingRepository.save(mapping);
                }
            }
        }

        if (user.getStatus() == UserStatus.PENDING_PROFILE) {
            user.setStatus(UserStatus.ACTIVE);
            userRepository.save(user);
        }

        auditService.log(
                user.getId(),
                user.getRole().name(),
                "PROFILE_COMPLETED",
                "FACULTY_PROFILE",
                String.valueOf(profile.getId()),
                Map.of("employeeId", profile.getEmployeeId(), "departmentId", dept.getId()),
                ipAddress
        );

        return getMyProfile(userId);
    }
}
