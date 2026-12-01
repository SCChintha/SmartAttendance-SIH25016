package com.smartattend.catalog;

import com.smartattend.common.exception.ApiException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CatalogService {

    private final DepartmentRepository departmentRepository;
    private final AcademicTermRepository termRepository;
    private final SectionRepository sectionRepository;
    private final SubjectRepository subjectRepository;
    private final RoomRepository roomRepository;
    private final CourseOfferingRepository offeringRepository;

    public CatalogService(DepartmentRepository departmentRepository,
                          AcademicTermRepository termRepository,
                          SectionRepository sectionRepository,
                          SubjectRepository subjectRepository,
                          RoomRepository roomRepository,
                          CourseOfferingRepository offeringRepository) {
        this.departmentRepository = departmentRepository;
        this.termRepository = termRepository;
        this.sectionRepository = sectionRepository;
        this.subjectRepository = subjectRepository;
        this.roomRepository = roomRepository;
        this.offeringRepository = offeringRepository;
    }

    @Transactional(readOnly = true)
    public Page<CatalogDtos.DepartmentResponse> listDepartments(Pageable pageable) {
        return departmentRepository.findAll(pageable).map(this::toDeptDto);
    }

    @Transactional
    public CatalogDtos.DepartmentResponse createDepartment(CatalogDtos.DepartmentRequest req) {
        String code = req.code().trim().toUpperCase();
        String name = req.name().trim();
        if (departmentRepository.existsByCodeIgnoreCase(code) || departmentRepository.existsByNameIgnoreCase(name)) {
            throw ApiException.conflict("DEPARTMENT_EXISTS", "Department code or name already exists");
        }
        Department dept = new Department();
        dept.setCode(code);
        dept.setName(name);
        return toDeptDto(departmentRepository.save(dept));
    }

    @Transactional
    public CatalogDtos.DepartmentResponse updateDepartment(Long id, CatalogDtos.DepartmentRequest req) {
        Department dept = departmentRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("DEPARTMENT_NOT_FOUND", "Department not found"));
        dept.setCode(req.code().trim().toUpperCase());
        dept.setName(req.name().trim());
        return toDeptDto(departmentRepository.save(dept));
    }

    @Transactional
    public void deleteDepartment(Long id) {
        if (!departmentRepository.existsById(id)) {
            throw ApiException.notFound("DEPARTMENT_NOT_FOUND", "Department not found");
        }
        departmentRepository.deleteById(id);
    }

    @Transactional(readOnly = true)
    public Page<CatalogDtos.TermResponse> listTerms(Pageable pageable) {
        return termRepository.findAll(pageable).map(this::toTermDto);
    }

    @Transactional
    public CatalogDtos.TermResponse createTerm(CatalogDtos.TermRequest req) {
        if (req.endDate().isBefore(req.startDate())) {
            throw ApiException.badRequest("INVALID_TERM_DATES", "Term endDate must be on or after startDate");
        }
        String name = req.name().trim();
        if (termRepository.existsByNameIgnoreCase(name)) {
            throw ApiException.conflict("TERM_EXISTS", "Academic term already exists");
        }
        AcademicTerm term = new AcademicTerm();
        term.setName(name);
        term.setStartDate(req.startDate());
        term.setEndDate(req.endDate());
        term.setCurrent(req.current());
        term = termRepository.save(term);
        if (term.isCurrent()) {
            termRepository.clearOtherCurrentTerms(term.getId());
        }
        return toTermDto(term);
    }

    @Transactional
    public CatalogDtos.TermResponse updateTerm(Long id, CatalogDtos.TermRequest req) {
        if (req.endDate().isBefore(req.startDate())) {
            throw ApiException.badRequest("INVALID_TERM_DATES", "Term endDate must be on or after startDate");
        }
        AcademicTerm term = termRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("TERM_NOT_FOUND", "Academic term not found"));
        term.setName(req.name().trim());
        term.setStartDate(req.startDate());
        term.setEndDate(req.endDate());
        term.setCurrent(req.current());
        term = termRepository.save(term);
        if (term.isCurrent()) {
            termRepository.clearOtherCurrentTerms(term.getId());
        }
        return toTermDto(term);
    }

    @Transactional
    public void deleteTerm(Long id) {
        if (!termRepository.existsById(id)) {
            throw ApiException.notFound("TERM_NOT_FOUND", "Academic term not found");
        }
        termRepository.deleteById(id);
    }

    @Transactional(readOnly = true)
    public Page<CatalogDtos.SectionResponse> listSections(Pageable pageable) {
        return sectionRepository.findAll(pageable).map(this::toSectionDto);
    }

    @Transactional
    public CatalogDtos.SectionResponse createSection(CatalogDtos.SectionRequest req) {
        Department dept = departmentRepository.findById(req.departmentId())
                .orElseThrow(() -> ApiException.notFound("DEPARTMENT_NOT_FOUND", "Department not found"));
        AcademicTerm term = termRepository.findById(req.termId())
                .orElseThrow(() -> ApiException.notFound("TERM_NOT_FOUND", "Academic term not found"));
        String name = req.name().trim().toUpperCase();
        if (sectionRepository.existsByDepartmentIdAndNameIgnoreCaseAndYearAndTermId(
                dept.getId(), name, req.year(), term.getId())) {
            throw ApiException.conflict("SECTION_EXISTS", "Section already exists for department, year, and term");
        }
        Section section = new Section();
        section.setDepartment(dept);
        section.setName(name);
        section.setYear(req.year());
        section.setTerm(term);
        return toSectionDto(sectionRepository.save(section));
    }

    @Transactional
    public CatalogDtos.SectionResponse updateSection(Long id, CatalogDtos.SectionRequest req) {
        Section section = sectionRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("SECTION_NOT_FOUND", "Section not found"));
        Department dept = departmentRepository.findById(req.departmentId())
                .orElseThrow(() -> ApiException.notFound("DEPARTMENT_NOT_FOUND", "Department not found"));
        AcademicTerm term = termRepository.findById(req.termId())
                .orElseThrow(() -> ApiException.notFound("TERM_NOT_FOUND", "Academic term not found"));
        section.setDepartment(dept);
        section.setName(req.name().trim().toUpperCase());
        section.setYear(req.year());
        section.setTerm(term);
        return toSectionDto(sectionRepository.save(section));
    }

    @Transactional
    public void deleteSection(Long id) {
        if (!sectionRepository.existsById(id)) {
            throw ApiException.notFound("SECTION_NOT_FOUND", "Section not found");
        }
        sectionRepository.deleteById(id);
    }

    @Transactional(readOnly = true)
    public Page<CatalogDtos.SubjectResponse> listSubjects(Pageable pageable) {
        return subjectRepository.findAll(pageable).map(this::toSubjectDto);
    }

    @Transactional
    public CatalogDtos.SubjectResponse createSubject(CatalogDtos.SubjectRequest req) {
        String code = req.code().trim().toUpperCase();
        if (subjectRepository.existsByCodeIgnoreCase(code)) {
            throw ApiException.conflict("SUBJECT_EXISTS", "Subject code already exists");
        }
        Department dept = departmentRepository.findById(req.departmentId())
                .orElseThrow(() -> ApiException.notFound("DEPARTMENT_NOT_FOUND", "Department not found"));
        Subject subject = new Subject();
        subject.setCode(code);
        subject.setName(req.name().trim());
        subject.setDepartment(dept);
        subject.setCredits(req.credits());
        return toSubjectDto(subjectRepository.save(subject));
    }

    @Transactional
    public CatalogDtos.SubjectResponse updateSubject(Long id, CatalogDtos.SubjectRequest req) {
        Subject subject = subjectRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("SUBJECT_NOT_FOUND", "Subject not found"));
        Department dept = departmentRepository.findById(req.departmentId())
                .orElseThrow(() -> ApiException.notFound("DEPARTMENT_NOT_FOUND", "Department not found"));
        subject.setCode(req.code().trim().toUpperCase());
        subject.setName(req.name().trim());
        subject.setDepartment(dept);
        subject.setCredits(req.credits());
        return toSubjectDto(subjectRepository.save(subject));
    }

    @Transactional
    public void deleteSubject(Long id) {
        if (!subjectRepository.existsById(id)) {
            throw ApiException.notFound("SUBJECT_NOT_FOUND", "Subject not found");
        }
        subjectRepository.deleteById(id);
    }

    @Transactional(readOnly = true)
    public Page<CatalogDtos.RoomResponse> listRooms(Pageable pageable) {
        return roomRepository.findAll(pageable).map(this::toRoomDto);
    }

    @Transactional
    public CatalogDtos.RoomResponse createRoom(CatalogDtos.RoomRequest req) {
        String name = req.name().trim();
        if (roomRepository.existsByNameIgnoreCase(name)) {
            throw ApiException.conflict("ROOM_EXISTS", "Room name already exists");
        }
        Room room = new Room();
        room.setName(name);
        room.setBuilding(req.building().trim());
        room.setLatitude(req.latitude());
        room.setLongitude(req.longitude());
        room.setGeofenceRadiusM(req.geofenceRadiusM() != null ? req.geofenceRadiusM() : 100);
        return toRoomDto(roomRepository.save(room));
    }

    @Transactional
    public CatalogDtos.RoomResponse updateRoom(Long id, CatalogDtos.RoomRequest req) {
        Room room = roomRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("ROOM_NOT_FOUND", "Room not found"));
        room.setName(req.name().trim());
        room.setBuilding(req.building().trim());
        room.setLatitude(req.latitude());
        room.setLongitude(req.longitude());
        room.setGeofenceRadiusM(req.geofenceRadiusM() != null ? req.geofenceRadiusM() : 100);
        return toRoomDto(roomRepository.save(room));
    }

    @Transactional
    public void deleteRoom(Long id) {
        if (!roomRepository.existsById(id)) {
            throw ApiException.notFound("ROOM_NOT_FOUND", "Room not found");
        }
        roomRepository.deleteById(id);
    }

    @Transactional(readOnly = true)
    public Page<CatalogDtos.OfferingResponse> listOfferings(Pageable pageable) {
        return offeringRepository.findAll(pageable).map(this::toOfferingDto);
    }

    @Transactional
    public CatalogDtos.OfferingResponse createOffering(CatalogDtos.OfferingRequest req) {
        Subject subject = subjectRepository.findById(req.subjectId())
                .orElseThrow(() -> ApiException.notFound("SUBJECT_NOT_FOUND", "Subject not found"));
        Section section = sectionRepository.findById(req.sectionId())
                .orElseThrow(() -> ApiException.notFound("SECTION_NOT_FOUND", "Section not found"));
        AcademicTerm term = termRepository.findById(req.termId())
                .orElseThrow(() -> ApiException.notFound("TERM_NOT_FOUND", "Academic term not found"));
        if (offeringRepository.existsBySubjectIdAndSectionIdAndTermId(
                subject.getId(), section.getId(), term.getId())) {
            throw ApiException.conflict("OFFERING_EXISTS", "Course offering already exists");
        }
        CourseOffering offering = new CourseOffering();
        offering.setSubject(subject);
        offering.setSection(section);
        offering.setTerm(term);
        return toOfferingDto(offeringRepository.save(offering));
    }

    @Transactional
    public void deleteOffering(Long id) {
        if (!offeringRepository.existsById(id)) {
            throw ApiException.notFound("OFFERING_NOT_FOUND", "Course offering not found");
        }
        offeringRepository.deleteById(id);
    }

    public CatalogDtos.DepartmentResponse toDeptDto(Department d) {
        return new CatalogDtos.DepartmentResponse(d.getId(), d.getCode(), d.getName());
    }

    public CatalogDtos.TermResponse toTermDto(AcademicTerm t) {
        return new CatalogDtos.TermResponse(t.getId(), t.getName(), t.getStartDate(), t.getEndDate(), t.isCurrent());
    }

    public CatalogDtos.SectionResponse toSectionDto(Section s) {
        return new CatalogDtos.SectionResponse(
                s.getId(),
                s.getDepartment().getId(),
                s.getDepartment().getCode(),
                s.getName(),
                s.getYear(),
                s.getTerm().getId(),
                s.getTerm().getName()
        );
    }

    public CatalogDtos.SubjectResponse toSubjectDto(Subject s) {
        return new CatalogDtos.SubjectResponse(
                s.getId(),
                s.getCode(),
                s.getName(),
                s.getDepartment().getId(),
                s.getDepartment().getCode(),
                s.getCredits()
        );
    }

    public CatalogDtos.RoomResponse toRoomDto(Room r) {
        return new CatalogDtos.RoomResponse(
                r.getId(),
                r.getName(),
                r.getBuilding(),
                r.getLatitude(),
                r.getLongitude(),
                r.getGeofenceRadiusM()
        );
    }

    public CatalogDtos.OfferingResponse toOfferingDto(CourseOffering o) {
        return new CatalogDtos.OfferingResponse(
                o.getId(),
                o.getSubject().getId(),
                o.getSubject().getCode(),
                o.getSubject().getName(),
                o.getSubject().getCredits(),
                o.getSection().getId(),
                o.getSection().getName(),
                o.getSection().getYear(),
                o.getSection().getDepartment().getId(),
                o.getSection().getDepartment().getCode(),
                o.getTerm().getId(),
                o.getTerm().getName()
        );
    }
}
