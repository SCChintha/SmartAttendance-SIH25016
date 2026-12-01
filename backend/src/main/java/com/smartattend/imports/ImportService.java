package com.smartattend.imports;

import com.opencsv.CSVReaderHeaderAware;
import com.smartattend.audit.AuditService;
import com.smartattend.catalog.AcademicTerm;
import com.smartattend.catalog.AcademicTermRepository;
import com.smartattend.catalog.CourseOffering;
import com.smartattend.catalog.CourseOfferingRepository;
import com.smartattend.catalog.Department;
import com.smartattend.catalog.DepartmentRepository;
import com.smartattend.catalog.Room;
import com.smartattend.catalog.RoomRepository;
import com.smartattend.catalog.Section;
import com.smartattend.catalog.SectionRepository;
import com.smartattend.common.exception.ApiException;
import com.smartattend.profile.Enrollment;
import com.smartattend.profile.EnrollmentRepository;
import com.smartattend.profile.EnrollmentStatus;
import com.smartattend.profile.FacultyProfile;
import com.smartattend.profile.FacultyProfileRepository;
import com.smartattend.profile.StudentProfile;
import com.smartattend.profile.StudentProfileRepository;
import com.smartattend.timetable.TimetableSlot;
import com.smartattend.timetable.TimetableSlotRepository;
import com.smartattend.user.Role;
import com.smartattend.user.User;
import com.smartattend.user.UserRepository;
import com.smartattend.user.UserStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class ImportService {

    private final UserRepository userRepository;
    private final StudentProfileRepository studentRepository;
    private final DepartmentRepository departmentRepository;
    private final AcademicTermRepository termRepository;
    private final SectionRepository sectionRepository;
    private final CourseOfferingRepository offeringRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final FacultyProfileRepository facultyRepository;
    private final RoomRepository roomRepository;
    private final TimetableSlotRepository slotRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditService auditService;

    public ImportService(UserRepository userRepository,
                         StudentProfileRepository studentRepository,
                         DepartmentRepository departmentRepository,
                         AcademicTermRepository termRepository,
                         SectionRepository sectionRepository,
                         CourseOfferingRepository offeringRepository,
                         EnrollmentRepository enrollmentRepository,
                         FacultyProfileRepository facultyRepository,
                         RoomRepository roomRepository,
                         TimetableSlotRepository slotRepository,
                         PasswordEncoder passwordEncoder,
                         AuditService auditService) {
        this.userRepository = userRepository;
        this.studentRepository = studentRepository;
        this.departmentRepository = departmentRepository;
        this.termRepository = termRepository;
        this.sectionRepository = sectionRepository;
        this.offeringRepository = offeringRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.facultyRepository = facultyRepository;
        this.roomRepository = roomRepository;
        this.slotRepository = slotRepository;
        this.passwordEncoder = passwordEncoder;
        this.auditService = auditService;
    }

    @Transactional
    public ImportDtos.CsvImportSummary importStudents(MultipartFile file, Long actorUserId, String ipAddress) {
        if (file == null || file.isEmpty()) {
            throw ApiException.badRequest("EMPTY_FILE", "CSV file is required");
        }
        AcademicTerm currentTerm = termRepository.findByCurrentTrue()
                .orElseThrow(() -> ApiException.badRequest("NO_CURRENT_TERM", "Configure a current academic term first"));

        int total = 0;
        int created = 0;
        int skipped = 0;
        List<String> errors = new ArrayList<>();

        try (CSVReaderHeaderAware reader = new CSVReaderHeaderAware(
                new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8))) {
            Map<String, String> row;
            while ((row = reader.readMap()) != null) {
                total++;
                try {
                    String email = require(row, "email").toLowerCase(Locale.ROOT);
                    String fullName = require(row, "fullName");
                    String password = require(row, "password");
                    String roll = require(row, "rollNumber").toUpperCase(Locale.ROOT);
                    String deptCode = require(row, "departmentCode").toUpperCase(Locale.ROOT);
                    String secName = require(row, "sectionName").toUpperCase(Locale.ROOT);
                    int year = Integer.parseInt(require(row, "year"));
                    String phone = require(row, "phone");

                    if (userRepository.existsByEmailIgnoreCase(email) || studentRepository.existsByRollNumberIgnoreCase(roll)) {
                        skipped++;
                        continue;
                    }

                    Department dept = departmentRepository.findByCodeIgnoreCase(deptCode)
                            .orElseThrow(() -> new IllegalArgumentException("Unknown department: " + deptCode));
                    Section section = sectionRepository
                            .findByDepartmentIdAndNameIgnoreCaseAndYearAndTermId(dept.getId(), secName, year, currentTerm.getId())
                            .orElseThrow(() -> new IllegalArgumentException("Unknown section: " + secName));

                    User user = new User();
                    user.setEmail(email);
                    user.setFullName(fullName);
                    user.setPasswordHash(passwordEncoder.encode(password));
                    user.setRole(Role.STUDENT);
                    user.setStatus(UserStatus.ACTIVE);
                    user = userRepository.save(user);

                    StudentProfile sp = new StudentProfile();
                    sp.setUser(user);
                    sp.setRollNumber(roll);
                    sp.setDepartment(dept);
                    sp.setSection(section);
                    sp.setYear(year);
                    sp.setPhone(phone);
                    sp = studentRepository.save(sp);

                    for (CourseOffering offering : offeringRepository.findBySectionId(section.getId())) {
                        Enrollment enr = new Enrollment();
                        enr.setStudent(sp);
                        enr.setOffering(offering);
                        enr.setStatus(EnrollmentStatus.ACTIVE);
                        enrollmentRepository.save(enr);
                    }
                    created++;
                } catch (Exception ex) {
                    skipped++;
                    errors.add("Row " + total + ": " + ex.getMessage());
                }
            }
        } catch (Exception e) {
            throw ApiException.badRequest("CSV_PARSE_ERROR", "Failed to parse CSV file: " + e.getMessage());
        }

        auditService.log(
                actorUserId,
                Role.ADMIN.name(),
                "CSV_IMPORT_STUDENTS",
                "STUDENT_PROFILE",
                "BULK",
                Map.of("totalRows", total, "createdCount", created, "skippedCount", skipped),
                ipAddress
        );

        return new ImportDtos.CsvImportSummary(total, created, skipped, errors);
    }

    @Transactional
    public ImportDtos.CsvImportSummary importTimetable(MultipartFile file, Long actorUserId, String ipAddress) {
        if (file == null || file.isEmpty()) {
            throw ApiException.badRequest("EMPTY_FILE", "CSV file is required");
        }

        int total = 0;
        int created = 0;
        int skipped = 0;
        List<String> errors = new ArrayList<>();

        try (CSVReaderHeaderAware reader = new CSVReaderHeaderAware(
                new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8))) {
            Map<String, String> row;
            while ((row = reader.readMap()) != null) {
                total++;
                try {
                    long offeringId = Long.parseLong(require(row, "offeringId"));
                    String empId = require(row, "facultyEmployeeId").toUpperCase(Locale.ROOT);
                    String roomName = require(row, "roomName");
                    int dow = Integer.parseInt(require(row, "dayOfWeek"));
                    LocalTime start = LocalTime.parse(require(row, "startTime"));
                    LocalTime end = LocalTime.parse(require(row, "endTime"));
                    LocalDate validFrom = LocalDate.parse(require(row, "validFrom"));
                    LocalDate validTo = LocalDate.parse(require(row, "validTo"));

                    if (!end.isAfter(start) || validTo.isBefore(validFrom)) {
                        throw new IllegalArgumentException("Invalid time or date range");
                    }

                    CourseOffering offering = offeringRepository.findById(offeringId)
                            .orElseThrow(() -> new IllegalArgumentException("Unknown offeringId: " + offeringId));
                    FacultyProfile faculty = facultyRepository.findByEmployeeIdIgnoreCase(empId)
                            .orElseThrow(() -> new IllegalArgumentException("Unknown facultyEmployeeId: " + empId));
                    Room room = roomRepository.findByNameIgnoreCase(roomName)
                            .orElseThrow(() -> new IllegalArgumentException("Unknown roomName: " + roomName));

                    List<TimetableSlot> overlaps = slotRepository.findOverlappingSlots(
                            null, dow, start, end, validFrom, validTo,
                            room.getId(), faculty.getId(), offering.getSection().getId());
                    if (!overlaps.isEmpty()) {
                        throw new IllegalArgumentException("Overlaps with existing timetable slot #" + overlaps.get(0).getId());
                    }

                    TimetableSlot slot = new TimetableSlot();
                    slot.setOffering(offering);
                    slot.setFaculty(faculty);
                    slot.setRoom(room);
                    slot.setDayOfWeek(dow);
                    slot.setStartTime(start);
                    slot.setEndTime(end);
                    slot.setValidFrom(validFrom);
                    slot.setValidTo(validTo);
                    slot.setActive(true);
                    slotRepository.save(slot);
                    created++;
                } catch (Exception ex) {
                    skipped++;
                    errors.add("Row " + total + ": " + ex.getMessage());
                }
            }
        } catch (Exception e) {
            throw ApiException.badRequest("CSV_PARSE_ERROR", "Failed to parse CSV file: " + e.getMessage());
        }

        auditService.log(
                actorUserId,
                Role.ADMIN.name(),
                "CSV_IMPORT_TIMETABLE",
                "TIMETABLE_SLOT",
                "BULK",
                Map.of("totalRows", total, "createdCount", created, "skippedCount", skipped),
                ipAddress
        );

        return new ImportDtos.CsvImportSummary(total, created, skipped, errors);
    }

    private String require(Map<String, String> row, String key) {
        String v = row.get(key);
        if (v == null || v.trim().isEmpty()) {
            throw new IllegalArgumentException("Missing column " + key);
        }
        return v.trim();
    }
}
