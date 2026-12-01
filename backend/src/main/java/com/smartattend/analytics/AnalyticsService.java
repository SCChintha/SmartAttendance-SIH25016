package com.smartattend.analytics;

import com.smartattend.attendance.AttendanceMath;
import com.smartattend.audit.SettingsService;
import com.smartattend.catalog.CourseOffering;
import com.smartattend.catalog.CourseOfferingRepository;
import com.smartattend.common.exception.ApiException;
import com.smartattend.profile.FacultyMapping;
import com.smartattend.profile.FacultyMappingRepository;
import com.smartattend.profile.FacultyMappingStatus;
import com.smartattend.profile.FacultyProfile;
import com.smartattend.profile.FacultyProfileRepository;
import com.smartattend.profile.StudentProfile;
import com.smartattend.profile.StudentProfileRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.sql.Date;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Service
public class AnalyticsService {

    @PersistenceContext
    private EntityManager em;

    private final StudentProfileRepository studentRepository;
    private final FacultyProfileRepository facultyRepository;
    private final FacultyMappingRepository mappingRepository;
    private final CourseOfferingRepository offeringRepository;
    private final SettingsService settingsService;

    public AnalyticsService(StudentProfileRepository studentRepository,
                            FacultyProfileRepository facultyRepository,
                            FacultyMappingRepository mappingRepository,
                            CourseOfferingRepository offeringRepository,
                            SettingsService settingsService) {
        this.studentRepository = studentRepository;
        this.facultyRepository = facultyRepository;
        this.mappingRepository = mappingRepository;
        this.offeringRepository = offeringRepository;
        this.settingsService = settingsService;
    }

    @Transactional(readOnly = true)
    @SuppressWarnings("unchecked")
    public AnalyticsDtos.StudentAnalyticsResponse getStudentAnalytics(Long userId) {
        StudentProfile student = studentRepository.findByUserId(userId)
                .orElseThrow(() -> ApiException.notFound("STUDENT_PROFILE_NOT_FOUND", "Student profile not found"));

        List<Object[]> rows = em.createNativeQuery("""
                SELECT DATE_FORMAT(s.session_date, '%Y-%m') AS ym,
                       SUM(CASE WHEN ar.status IN ('PRESENT', 'LATE') THEN 1 ELSE 0 END) AS attended,
                       SUM(CASE WHEN ar.status <> 'EXCUSED' THEN 1 ELSE 0 END) AS conducted
                FROM attendance_records ar
                JOIN attendance_sessions s ON s.id = ar.session_id
                WHERE ar.student_id = :studentId
                  AND s.status = 'CLOSED'
                GROUP BY DATE_FORMAT(s.session_date, '%Y-%m')
                ORDER BY ym ASC
                """)
                .setParameter("studentId", student.getId())
                .getResultList();

        long totalAttended = 0;
        long totalConducted = 0;
        List<AnalyticsDtos.MonthlyTrendPoint> trend = new ArrayList<>();
        for (Object[] r : rows) {
            String ym = String.valueOf(r[0]);
            long att = ((Number) r[1]).longValue();
            long cond = ((Number) r[2]).longValue();
            totalAttended += att;
            totalConducted += cond;
            trend.add(new AnalyticsDtos.MonthlyTrendPoint(ym, att, cond, AttendanceMath.calculatePercentage(att, cond)));
        }

        return new AnalyticsDtos.StudentAnalyticsResponse(
                AttendanceMath.calculatePercentage(totalAttended, totalConducted),
                trend
        );
    }

    @Transactional(readOnly = true)
    @SuppressWarnings("unchecked")
    public AnalyticsDtos.FacultyOverviewResponse getFacultyOverview(Long facultyUserId) {
        FacultyProfile faculty = facultyRepository.findByUserId(facultyUserId)
                .orElseThrow(() -> ApiException.notFound("FACULTY_PROFILE_NOT_FOUND", "Faculty profile not found"));

        List<Object[]> rows = em.createNativeQuery("""
                SELECT co.id,
                       subj.code,
                       subj.name,
                       sec.name,
                       COUNT(DISTINCT CASE WHEN s.status = 'CLOSED' THEN s.id END) AS closed_sessions,
                       COALESCE(SUM(CASE WHEN s.status = 'CLOSED' AND ar.status IN ('PRESENT', 'LATE') THEN 1 ELSE 0 END), 0) AS attended,
                       COALESCE(SUM(CASE WHEN s.status = 'CLOSED' AND ar.status <> 'EXCUSED' THEN 1 ELSE 0 END), 0) AS conducted
                FROM faculty_mappings fm
                JOIN course_offerings co ON co.id = fm.offering_id
                JOIN subjects subj ON subj.id = co.subject_id
                JOIN sections sec ON sec.id = co.section_id
                LEFT JOIN attendance_sessions s ON s.offering_id = co.id AND s.faculty_id = fm.faculty_id
                LEFT JOIN attendance_records ar ON ar.session_id = s.id
                WHERE fm.faculty_id = :facultyId
                  AND fm.status = 'APPROVED'
                GROUP BY co.id, subj.code, subj.name, sec.name
                ORDER BY subj.code ASC
                """)
                .setParameter("facultyId", faculty.getId())
                .getResultList();

        List<AnalyticsDtos.FacultyOfferingAverage> list = new ArrayList<>();
        for (Object[] r : rows) {
            long offeringId = ((Number) r[0]).longValue();
            String code = String.valueOf(r[1]);
            String name = String.valueOf(r[2]);
            String sec = String.valueOf(r[3]);
            long closed = ((Number) r[4]).longValue();
            long att = ((Number) r[5]).longValue();
            long cond = ((Number) r[6]).longValue();
            list.add(new AnalyticsDtos.FacultyOfferingAverage(
                    offeringId, code, name, sec, AttendanceMath.calculatePercentage(att, cond), closed));
        }

        return new AnalyticsDtos.FacultyOverviewResponse(list);
    }

    @Transactional(readOnly = true)
    @SuppressWarnings("unchecked")
    public AnalyticsDtos.FacultyOfferingAnalytics getFacultyOfferingAnalytics(Long facultyUserId, Long offeringId) {
        FacultyProfile faculty = facultyRepository.findByUserId(facultyUserId)
                .orElseThrow(() -> ApiException.notFound("FACULTY_PROFILE_NOT_FOUND", "Faculty profile not found"));

        FacultyMapping mapping = mappingRepository.findByFacultyIdAndOfferingId(faculty.getId(), offeringId)
                .orElseThrow(() -> ApiException.forbidden("FORBIDDEN", "You are not mapped to this offering"));
        if (mapping.getStatus() != FacultyMappingStatus.APPROVED) {
            throw ApiException.forbidden("MAPPING_NOT_APPROVED", "Your mapping for this offering is not approved");
        }

        CourseOffering offering = offeringRepository.findById(offeringId)
                .orElseThrow(() -> ApiException.notFound("OFFERING_NOT_FOUND", "Course offering not found"));

        int minPercent = settingsService.getMinAttendancePercent();

        List<Object[]> sessionRows = em.createNativeQuery("""
                SELECT s.id,
                       s.session_date,
                       COALESCE(SUM(CASE WHEN ar.status IN ('PRESENT', 'LATE') THEN 1 ELSE 0 END), 0) AS present_cnt,
                       COALESCE(SUM(CASE WHEN ar.status <> 'EXCUSED' THEN 1 ELSE 0 END), 0) AS total_cnt
                FROM attendance_sessions s
                LEFT JOIN attendance_records ar ON ar.session_id = s.id
                WHERE s.offering_id = :offeringId
                  AND s.status = 'CLOSED'
                GROUP BY s.id, s.session_date
                ORDER BY s.session_date ASC, s.id ASC
                """)
                .setParameter("offeringId", offeringId)
                .getResultList();

        long sumAtt = 0;
        long sumCond = 0;
        List<AnalyticsDtos.SessionTrendPoint> trend = new ArrayList<>();
        for (Object[] r : sessionRows) {
            long sid = ((Number) r[0]).longValue();
            LocalDate date = toLocalDate(r[1]);
            long present = ((Number) r[2]).longValue();
            long total = ((Number) r[3]).longValue();
            sumAtt += present;
            sumCond += total;
            trend.add(new AnalyticsDtos.SessionTrendPoint(sid, date, present, total, AttendanceMath.calculatePercentage(present, total)));
        }

        List<Object[]> studentRows = em.createNativeQuery("""
                SELECT sp.id,
                       sp.roll_number,
                       u.full_name,
                       COALESCE(SUM(CASE WHEN s.status = 'CLOSED' AND ar.status IN ('PRESENT', 'LATE') THEN 1 ELSE 0 END), 0) AS attended,
                       COALESCE(SUM(CASE WHEN s.status = 'CLOSED' AND ar.status <> 'EXCUSED' THEN 1 ELSE 0 END), 0) AS conducted,
                       COALESCE(SUM(CASE WHEN s.status = 'CLOSED' AND ar.status = 'ABSENT' THEN 1 ELSE 0 END), 0) AS absent_cnt
                FROM enrollments e
                JOIN student_profiles sp ON sp.id = e.student_id
                JOIN users u ON u.id = sp.user_id
                LEFT JOIN attendance_records ar ON ar.student_id = sp.id
                LEFT JOIN attendance_sessions s ON s.id = ar.session_id AND s.offering_id = :offeringId
                WHERE e.offering_id = :offeringId
                  AND e.status = 'ACTIVE'
                GROUP BY sp.id, sp.roll_number, u.full_name
                ORDER BY absent_cnt DESC, sp.roll_number ASC
                """)
                .setParameter("offeringId", offeringId)
                .getResultList();

        List<AnalyticsDtos.StudentThresholdRow> belowThreshold = new ArrayList<>();
        List<AnalyticsDtos.StudentThresholdRow> allStudents = new ArrayList<>();
        for (Object[] r : studentRows) {
            long sid = ((Number) r[0]).longValue();
            String roll = String.valueOf(r[1]);
            String name = String.valueOf(r[2]);
            long att = ((Number) r[3]).longValue();
            long cond = ((Number) r[4]).longValue();
            long abs = ((Number) r[5]).longValue();
            BigDecimal pct = AttendanceMath.calculatePercentage(att, cond);
            AnalyticsDtos.StudentThresholdRow row = new AnalyticsDtos.StudentThresholdRow(
                    sid, roll, name, att, cond, abs, pct);
            allStudents.add(row);
            if (pct != null && pct.compareTo(BigDecimal.valueOf(minPercent)) < 0) {
                belowThreshold.add(row);
            }
        }

        List<AnalyticsDtos.StudentThresholdRow> mostAbsent = allStudents.stream().limit(10).toList();

        return new AnalyticsDtos.FacultyOfferingAnalytics(
                offering.getId(),
                offering.getSubject().getCode(),
                offering.getSubject().getName(),
                offering.getSection().getName(),
                AttendanceMath.calculatePercentage(sumAtt, sumCond),
                sessionRows.size(),
                trend,
                belowThreshold,
                mostAbsent
        );
    }

    @Transactional(readOnly = true)
    @SuppressWarnings("unchecked")
    public AnalyticsDtos.AdminAnalyticsOverview getAdminOverview() {
        int minPercent = settingsService.getMinAttendancePercent();

        Object[] totals = (Object[]) em.createNativeQuery("""
                SELECT COALESCE(SUM(CASE WHEN ar.status IN ('PRESENT', 'LATE') THEN 1 ELSE 0 END), 0),
                       COALESCE(SUM(CASE WHEN ar.status <> 'EXCUSED' THEN 1 ELSE 0 END), 0),
                       COUNT(DISTINCT s.id)
                FROM attendance_sessions s
                LEFT JOIN attendance_records ar ON ar.session_id = s.id
                WHERE s.status = 'CLOSED'
                """).getSingleResult();

        long overallAtt = ((Number) totals[0]).longValue();
        long overallCond = ((Number) totals[1]).longValue();
        long closedSessions = ((Number) totals[2]).longValue();

        long totalStudents = ((Number) em.createNativeQuery("SELECT COUNT(*) FROM student_profiles").getSingleResult()).longValue();
        long totalFaculty = ((Number) em.createNativeQuery("SELECT COUNT(*) FROM faculty_profiles").getSingleResult()).longValue();

        List<Object[]> secRows = em.createNativeQuery("""
                SELECT d.code,
                       sec.name,
                       COALESCE(SUM(CASE WHEN s.status = 'CLOSED' AND ar.status IN ('PRESENT', 'LATE') THEN 1 ELSE 0 END), 0) AS attended,
                       COALESCE(SUM(CASE WHEN s.status = 'CLOSED' AND ar.status <> 'EXCUSED' THEN 1 ELSE 0 END), 0) AS conducted,
                       (SELECT COUNT(*)
                        FROM (
                            SELECT sp2.id
                            FROM student_profiles sp2
                            JOIN enrollments e2 ON e2.student_id = sp2.id AND e2.status = 'ACTIVE'
                            JOIN attendance_records ar2 ON ar2.student_id = sp2.id
                            JOIN attendance_sessions s2 ON s2.id = ar2.session_id AND s2.offering_id = e2.offering_id AND s2.status = 'CLOSED'
                            WHERE sp2.section_id = sec.id
                            GROUP BY sp2.id, e2.offering_id
                            HAVING SUM(CASE WHEN ar2.status <> 'EXCUSED' THEN 1 ELSE 0 END) > 0
                               AND (SUM(CASE WHEN ar2.status IN ('PRESENT', 'LATE') THEN 1 ELSE 0 END) * 100.0
                                    / SUM(CASE WHEN ar2.status <> 'EXCUSED' THEN 1 ELSE 0 END)) < :minPct
                        ) sub_shortage) AS shortage_cnt
                FROM sections sec
                JOIN departments d ON d.id = sec.department_id
                LEFT JOIN course_offerings co ON co.section_id = sec.id
                LEFT JOIN attendance_sessions s ON s.offering_id = co.id
                LEFT JOIN attendance_records ar ON ar.session_id = s.id
                GROUP BY sec.id, d.code, sec.name
                ORDER BY d.code ASC, sec.name ASC
                """)
                .setParameter("minPct", minPercent)
                .getResultList();

        long totalShortage = 0;
        List<AnalyticsDtos.DepartmentSectionComparison> sectionComparisons = new ArrayList<>();
        for (Object[] r : secRows) {
            String dept = String.valueOf(r[0]);
            String sec = String.valueOf(r[1]);
            long att = ((Number) r[2]).longValue();
            long cond = ((Number) r[3]).longValue();
            long shortageCnt = ((Number) r[4]).longValue();
            totalShortage += shortageCnt;
            sectionComparisons.add(new AnalyticsDtos.DepartmentSectionComparison(
                    dept, sec, att, cond, AttendanceMath.calculatePercentage(att, cond), shortageCnt));
        }

        List<Object[]> dowRows = em.createNativeQuery("""
                SELECT ts.day_of_week,
                       COALESCE(SUM(CASE WHEN ar.status IN ('PRESENT', 'LATE') THEN 1 ELSE 0 END), 0) AS attended,
                       COALESCE(SUM(CASE WHEN ar.status <> 'EXCUSED' THEN 1 ELSE 0 END), 0) AS conducted
                FROM timetable_slots ts
                JOIN attendance_sessions s ON s.slot_id = ts.id AND s.status = 'CLOSED'
                JOIN attendance_records ar ON ar.session_id = s.id
                GROUP BY ts.day_of_week
                ORDER BY ts.day_of_week ASC
                """).getResultList();

        List<AnalyticsDtos.DayHeatmapPoint> heatmap = new ArrayList<>();
        for (Object[] r : dowRows) {
            int dow = ((Number) r[0]).intValue();
            long att = ((Number) r[1]).longValue();
            long cond = ((Number) r[2]).longValue();
            heatmap.add(new AnalyticsDtos.DayHeatmapPoint(
                    dow,
                    DayOfWeek.of(dow).name(),
                    att,
                    cond,
                    AttendanceMath.calculatePercentage(att, cond)
            ));
        }

        List<Object[]> dailyRows = em.createNativeQuery("""
                SELECT s.session_date,
                       COALESCE(SUM(CASE WHEN ar.status IN ('PRESENT', 'LATE') THEN 1 ELSE 0 END), 0) AS attended,
                       COALESCE(SUM(CASE WHEN ar.status <> 'EXCUSED' THEN 1 ELSE 0 END), 0) AS conducted
                FROM attendance_sessions s
                JOIN attendance_records ar ON ar.session_id = s.id
                WHERE s.status = 'CLOSED'
                GROUP BY s.session_date
                ORDER BY s.session_date DESC
                LIMIT 30
                """).getResultList();

        List<AnalyticsDtos.DailyTrendPoint> dailyTrend = new ArrayList<>();
        for (int i = dailyRows.size() - 1; i >= 0; i--) {
            Object[] r = dailyRows.get(i);
            LocalDate date = toLocalDate(r[0]);
            long att = ((Number) r[1]).longValue();
            long cond = ((Number) r[2]).longValue();
            dailyTrend.add(new AnalyticsDtos.DailyTrendPoint(
                    date, att, cond, AttendanceMath.calculatePercentage(att, cond)));
        }

        List<Object[]> flagRows = em.createNativeQuery("""
                SELECT al.sequence_no,
                       al.action,
                       al.actor_user_id,
                       u.email,
                       al.entity_id,
                       CAST(al.details_json AS CHAR),
                       al.ip_address,
                       DATE_FORMAT(al.occurred_at, '%Y-%m-%dT%H:%i:%sZ')
                FROM audit_logs al
                LEFT JOIN users u ON u.id = al.actor_user_id
                WHERE al.action IN ('DEVICE_FLAGGED', 'SUSPECTED_PROXY', 'GEO_FAIL')
                ORDER BY al.sequence_no DESC
                LIMIT 25
                """).getResultList();

        List<AnalyticsDtos.FlaggedAttemptItem> flags = new ArrayList<>();
        for (Object[] r : flagRows) {
            flags.add(new AnalyticsDtos.FlaggedAttemptItem(
                    ((Number) r[0]).longValue(),
                    String.valueOf(r[1]),
                    r[2] != null ? ((Number) r[2]).longValue() : null,
                    r[3] != null ? String.valueOf(r[3]) : null,
                    String.valueOf(r[4]),
                    String.valueOf(r[5]),
                    r[6] != null ? String.valueOf(r[6]) : null,
                    String.valueOf(r[7])
            ));
        }

        return new AnalyticsDtos.AdminAnalyticsOverview(
                AttendanceMath.calculatePercentage(overallAtt, overallCond),
                closedSessions,
                totalStudents,
                totalFaculty,
                totalShortage,
                sectionComparisons,
                heatmap,
                dailyTrend,
                flags
        );
    }

    private LocalDate toLocalDate(Object val) {
        if (val instanceof Date d) {
            return d.toLocalDate();
        }
        if (val instanceof java.time.LocalDate ld) {
            return ld;
        }
        return LocalDate.parse(String.valueOf(val));
    }
}
