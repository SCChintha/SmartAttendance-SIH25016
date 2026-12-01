package com.smartattend.config;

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
import com.smartattend.catalog.Subject;
import com.smartattend.catalog.SubjectRepository;
import com.smartattend.profile.Enrollment;
import com.smartattend.profile.EnrollmentRepository;
import com.smartattend.profile.EnrollmentStatus;
import com.smartattend.profile.FacultyMapping;
import com.smartattend.profile.FacultyMappingRepository;
import com.smartattend.profile.FacultyMappingStatus;
import com.smartattend.profile.FacultyProfile;
import com.smartattend.profile.FacultyProfileRepository;
import com.smartattend.profile.StudentProfile;
import com.smartattend.profile.StudentProfileRepository;
import com.smartattend.session.SessionService;
import com.smartattend.timetable.TimetableSlot;
import com.smartattend.timetable.TimetableSlotRepository;
import com.smartattend.user.Role;
import com.smartattend.user.User;
import com.smartattend.user.UserRepository;
import com.smartattend.user.UserStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

@Component
@Profile("dev")
@Order(2)
public class DevDataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DevDataSeeder.class);

    private final DepartmentRepository departmentRepository;
    private final AcademicTermRepository termRepository;
    private final SectionRepository sectionRepository;
    private final SubjectRepository subjectRepository;
    private final RoomRepository roomRepository;
    private final CourseOfferingRepository offeringRepository;
    private final UserRepository userRepository;
    private final FacultyProfileRepository facultyRepository;
    private final StudentProfileRepository studentRepository;
    private final FacultyMappingRepository mappingRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final TimetableSlotRepository slotRepository;
    private final SessionService sessionService;
    private final PasswordEncoder passwordEncoder;
    private final AppProperties properties;

    public DevDataSeeder(DepartmentRepository departmentRepository,
                         AcademicTermRepository termRepository,
                         SectionRepository sectionRepository,
                         SubjectRepository subjectRepository,
                         RoomRepository roomRepository,
                         CourseOfferingRepository offeringRepository,
                         UserRepository userRepository,
                         FacultyProfileRepository facultyRepository,
                         StudentProfileRepository studentRepository,
                         FacultyMappingRepository mappingRepository,
                         EnrollmentRepository enrollmentRepository,
                         TimetableSlotRepository slotRepository,
                         SessionService sessionService,
                         PasswordEncoder passwordEncoder,
                         AppProperties properties) {
        this.departmentRepository = departmentRepository;
        this.termRepository = termRepository;
        this.sectionRepository = sectionRepository;
        this.subjectRepository = subjectRepository;
        this.roomRepository = roomRepository;
        this.offeringRepository = offeringRepository;
        this.userRepository = userRepository;
        this.facultyRepository = facultyRepository;
        this.studentRepository = studentRepository;
        this.mappingRepository = mappingRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.slotRepository = slotRepository;
        this.sessionService = sessionService;
        this.passwordEncoder = passwordEncoder;
        this.properties = properties;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (!properties.getSeed().isDevEnabled() || departmentRepository.count() > 0) {
            return;
        }

        Department cse = saveDept("CSE", "Computer Science and Engineering");
        Department ece = saveDept("ECE", "Electronics and Communication Engineering");

        LocalDate today = LocalDate.now(properties.getZoneId());
        AcademicTerm term = new AcademicTerm();
        term.setName("2026-27 ODD");
        term.setStartDate(today.minusMonths(1));
        term.setEndDate(today.plusMonths(5));
        term.setCurrent(true);
        term = termRepository.save(term);

        Section cseA = saveSection(cse, "A", 3, term);
        Section eceA = saveSection(ece, "A", 3, term);

        Subject cs301 = saveSubject("CS301", "Data Structures & Algorithms", cse, 4);
        Subject cs302 = saveSubject("CS302", "Database Management Systems", cse, 4);
        Subject cs303 = saveSubject("CS303", "Operating Systems", cse, 3);
        Subject ec301 = saveSubject("EC301", "Digital Signal Processing", ece, 4);
        Subject ec302 = saveSubject("EC302", "Microcontrollers", ece, 3);

        Room r101 = saveRoom("Room-101", "Main Block", new BigDecimal("17.385044"), new BigDecimal("78.486671"), 120);
        Room r202 = saveRoom("Room-202", "ECE Block", new BigDecimal("17.385200"), new BigDecimal("78.486900"), 120);

        List<CourseOffering> cseOfferings = List.of(
                saveOffering(cs301, cseA, term),
                saveOffering(cs302, cseA, term),
                saveOffering(cs303, cseA, term)
        );
        List<CourseOffering> eceOfferings = List.of(
                saveOffering(ec301, eceA, term),
                saveOffering(ec302, eceA, term)
        );

        FacultyProfile fac1 = saveFaculty("faculty1@smartattend.edu", "Dr. Ananya Rao", "EMP1001", cse, "Associate Professor");
        FacultyProfile fac2 = saveFaculty("faculty2@smartattend.edu", "Prof. Vikram Mehta", "EMP1002", ece, "Assistant Professor");

        User adminUser = userRepository.findByEmailIgnoreCase(properties.getSecurity().getAdminEmail()).orElse(null);
        for (CourseOffering co : cseOfferings) {
            approveMapping(fac1, co, adminUser);
        }
        for (CourseOffering co : eceOfferings) {
            approveMapping(fac2, co, adminUser);
        }

        List<StudentProfile> students = new ArrayList<>();
        for (int i = 1; i <= 10; i++) {
            StudentProfile sp = saveStudent(
                    "student" + i + "@smartattend.edu",
                    "CSE Student " + i,
                    String.format("23CS%03d", i),
                    cse, cseA, 3
            );
            students.add(sp);
            for (CourseOffering co : cseOfferings) {
                enroll(sp, co);
            }
        }
        for (int i = 11; i <= 20; i++) {
            StudentProfile sp = saveStudent(
                    "student" + i + "@smartattend.edu",
                    "ECE Student " + i,
                    String.format("23EC%03d", i),
                    ece, eceA, 3
            );
            students.add(sp);
            for (CourseOffering co : eceOfferings) {
                enroll(sp, co);
            }
        }

        LocalDate validFrom = term.getStartDate();
        LocalDate validTo = term.getEndDate();
        for (int dow = 1; dow <= 7; dow++) {
            CourseOffering cseOff = cseOfferings.get((dow - 1) % cseOfferings.size());
            CourseOffering eceOff = eceOfferings.get((dow - 1) % eceOfferings.size());
            saveSlot(cseOff, fac1, r101, dow, LocalTime.of(9, 0), LocalTime.of(10, 0), validFrom, validTo);
            saveSlot(cseOff, fac1, r101, dow, LocalTime.of(11, 0), LocalTime.of(12, 0), validFrom, validTo);
            saveSlot(eceOff, fac2, r202, dow, LocalTime.of(10, 0), LocalTime.of(11, 0), validFrom, validTo);
        }

        sessionService.generateSessionsForDate(today);
        log.info("Seeded dev dataset: 2 departments, 2 sections, 5 subjects, 2 faculty, {} students", students.size());
    }

    private Department saveDept(String code, String name) {
        Department d = new Department();
        d.setCode(code);
        d.setName(name);
        return departmentRepository.save(d);
    }

    private Section saveSection(Department dept, String name, int year, AcademicTerm term) {
        Section s = new Section();
        s.setDepartment(dept);
        s.setName(name);
        s.setYear(year);
        s.setTerm(term);
        return sectionRepository.save(s);
    }

    private Subject saveSubject(String code, String name, Department dept, int credits) {
        Subject s = new Subject();
        s.setCode(code);
        s.setName(name);
        s.setDepartment(dept);
        s.setCredits(credits);
        return subjectRepository.save(s);
    }

    private Room saveRoom(String name, String building, BigDecimal lat, BigDecimal lon, int radius) {
        Room r = new Room();
        r.setName(name);
        r.setBuilding(building);
        r.setLatitude(lat);
        r.setLongitude(lon);
        r.setGeofenceRadiusM(radius);
        return roomRepository.save(r);
    }

    private CourseOffering saveOffering(Subject subj, Section sec, AcademicTerm term) {
        CourseOffering co = new CourseOffering();
        co.setSubject(subj);
        co.setSection(sec);
        co.setTerm(term);
        return offeringRepository.save(co);
    }

    private FacultyProfile saveFaculty(String email, String name, String empId, Department dept, String designation) {
        User u = new User();
        u.setEmail(email);
        u.setFullName(name);
        u.setPasswordHash(passwordEncoder.encode("Faculty@123"));
        u.setRole(Role.FACULTY);
        u.setStatus(UserStatus.ACTIVE);
        u = userRepository.save(u);

        FacultyProfile fp = new FacultyProfile();
        fp.setUser(u);
        fp.setEmployeeId(empId);
        fp.setDepartment(dept);
        fp.setDesignation(designation);
        fp.setPhone("9876543210");
        return facultyRepository.save(fp);
    }

    private StudentProfile saveStudent(String email, String name, String roll, Department dept, Section sec, int year) {
        User u = new User();
        u.setEmail(email);
        u.setFullName(name);
        u.setPasswordHash(passwordEncoder.encode("Student@123"));
        u.setRole(Role.STUDENT);
        u.setStatus(UserStatus.ACTIVE);
        u = userRepository.save(u);

        StudentProfile sp = new StudentProfile();
        sp.setUser(u);
        sp.setRollNumber(roll);
        sp.setDepartment(dept);
        sp.setSection(sec);
        sp.setYear(year);
        sp.setPhone("9876500000");
        return studentRepository.save(sp);
    }

    private void approveMapping(FacultyProfile fac, CourseOffering co, User reviewer) {
        FacultyMapping fm = new FacultyMapping();
        fm.setFaculty(fac);
        fm.setOffering(co);
        fm.setStatus(FacultyMappingStatus.APPROVED);
        fm.setReviewedBy(reviewer);
        fm.setReviewedAt(Instant.now());
        mappingRepository.save(fm);
    }

    private void enroll(StudentProfile sp, CourseOffering co) {
        Enrollment e = new Enrollment();
        e.setStudent(sp);
        e.setOffering(co);
        e.setStatus(EnrollmentStatus.ACTIVE);
        enrollmentRepository.save(e);
    }

    private void saveSlot(CourseOffering co, FacultyProfile fac, Room room, int dow,
                          LocalTime start, LocalTime end, LocalDate validFrom, LocalDate validTo) {
        TimetableSlot ts = new TimetableSlot();
        ts.setOffering(co);
        ts.setFaculty(fac);
        ts.setRoom(room);
        ts.setDayOfWeek(dow);
        ts.setStartTime(start);
        ts.setEndTime(end);
        ts.setValidFrom(validFrom);
        ts.setValidTo(validTo);
        ts.setActive(true);
        slotRepository.save(ts);
    }
}
