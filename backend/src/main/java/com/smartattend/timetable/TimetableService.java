package com.smartattend.timetable;

import com.smartattend.catalog.CourseOffering;
import com.smartattend.catalog.CourseOfferingRepository;
import com.smartattend.catalog.Room;
import com.smartattend.catalog.RoomRepository;
import com.smartattend.common.exception.ApiException;
import com.smartattend.profile.FacultyProfile;
import com.smartattend.profile.FacultyProfileRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class TimetableService {

    private final TimetableSlotRepository slotRepository;
    private final CourseOfferingRepository offeringRepository;
    private final FacultyProfileRepository facultyRepository;
    private final RoomRepository roomRepository;

    public TimetableService(TimetableSlotRepository slotRepository,
                            CourseOfferingRepository offeringRepository,
                            FacultyProfileRepository facultyRepository,
                            RoomRepository roomRepository) {
        this.slotRepository = slotRepository;
        this.offeringRepository = offeringRepository;
        this.facultyRepository = facultyRepository;
        this.roomRepository = roomRepository;
    }

    @Transactional(readOnly = true)
    public Page<TimetableDtos.TimetableSlotResponse> listSlots(Pageable pageable) {
        return slotRepository.findAll(pageable).map(this::toDto);
    }

    @Transactional
    public TimetableDtos.TimetableSlotResponse createSlot(TimetableDtos.TimetableSlotRequest req) {
        return saveSlot(null, req);
    }

    @Transactional
    public TimetableDtos.TimetableSlotResponse updateSlot(Long id, TimetableDtos.TimetableSlotRequest req) {
        return saveSlot(id, req);
    }

    @Transactional
    public void deleteSlot(Long id) {
        TimetableSlot slot = slotRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("SLOT_NOT_FOUND", "Timetable slot not found"));
        slot.setActive(false);
        slotRepository.save(slot);
    }

    private TimetableDtos.TimetableSlotResponse saveSlot(Long existingId, TimetableDtos.TimetableSlotRequest req) {
        if (!req.endTime().isAfter(req.startTime())) {
            throw ApiException.badRequest("INVALID_TIME_RANGE", "endTime must be after startTime");
        }
        if (req.validTo().isBefore(req.validFrom())) {
            throw ApiException.badRequest("INVALID_DATE_RANGE", "validTo must be on or after validFrom");
        }

        CourseOffering offering = offeringRepository.findById(req.offeringId())
                .orElseThrow(() -> ApiException.notFound("OFFERING_NOT_FOUND", "Course offering not found"));
        FacultyProfile faculty = facultyRepository.findById(req.facultyId())
                .orElseThrow(() -> ApiException.notFound("FACULTY_NOT_FOUND", "Faculty profile not found"));
        Room room = roomRepository.findById(req.roomId())
                .orElseThrow(() -> ApiException.notFound("ROOM_NOT_FOUND", "Room not found"));

        boolean active = req.active() == null || req.active();
        if (active) {
            List<TimetableSlot> overlaps = slotRepository.findOverlappingSlots(
                    existingId,
                    req.dayOfWeek(),
                    req.startTime(),
                    req.endTime(),
                    req.validFrom(),
                    req.validTo(),
                    room.getId(),
                    faculty.getId(),
                    offering.getSection().getId()
            );
            if (!overlaps.isEmpty()) {
                TimetableSlot conflict = overlaps.get(0);
                if (conflict.getRoom().getId().equals(room.getId())) {
                    throw ApiException.conflict("ROOM_OVERLAP", "Room is already booked for an overlapping slot");
                }
                if (conflict.getFaculty().getId().equals(faculty.getId())) {
                    throw ApiException.conflict("FACULTY_OVERLAP", "Faculty already has an overlapping slot");
                }
                throw ApiException.conflict("SECTION_OVERLAP", "Section already has an overlapping slot");
            }
        }

        TimetableSlot slot = existingId != null
                ? slotRepository.findById(existingId)
                .orElseThrow(() -> ApiException.notFound("SLOT_NOT_FOUND", "Timetable slot not found"))
                : new TimetableSlot();

        slot.setOffering(offering);
        slot.setFaculty(faculty);
        slot.setRoom(room);
        slot.setDayOfWeek(req.dayOfWeek());
        slot.setStartTime(req.startTime());
        slot.setEndTime(req.endTime());
        slot.setValidFrom(req.validFrom());
        slot.setValidTo(req.validTo());
        slot.setActive(active);

        return toDto(slotRepository.save(slot));
    }

    public TimetableDtos.TimetableSlotResponse toDto(TimetableSlot ts) {
        return new TimetableDtos.TimetableSlotResponse(
                ts.getId(),
                ts.getOffering().getId(),
                ts.getOffering().getSubject().getCode(),
                ts.getOffering().getSubject().getName(),
                ts.getOffering().getSection().getId(),
                ts.getOffering().getSection().getName(),
                ts.getOffering().getSection().getDepartment().getCode(),
                ts.getFaculty().getId(),
                ts.getFaculty().getUser().getFullName(),
                ts.getRoom().getId(),
                ts.getRoom().getName(),
                ts.getRoom().getBuilding(),
                ts.getDayOfWeek(),
                ts.getStartTime(),
                ts.getEndTime(),
                ts.getValidFrom(),
                ts.getValidTo(),
                ts.isActive()
        );
    }
}
