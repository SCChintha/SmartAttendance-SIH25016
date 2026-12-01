package com.smartattend.timetable;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/timetable-slots")
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Admin Timetable")
public class TimetableController {

    private final TimetableService timetableService;

    public TimetableController(TimetableService timetableService) {
        this.timetableService = timetableService;
    }

    @GetMapping
    @Operation(summary = "List timetable slots")
    public Page<TimetableDtos.TimetableSlotResponse> list(@PageableDefault(size = 50, sort = "dayOfWeek") Pageable pageable) {
        return timetableService.listSlots(pageable);
    }

    @PostMapping
    @Operation(summary = "Create timetable slot with room/faculty/section overlap validation")
    public ResponseEntity<TimetableDtos.TimetableSlotResponse> create(@Valid @RequestBody TimetableDtos.TimetableSlotRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(timetableService.createSlot(req));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update timetable slot with overlap validation")
    public TimetableDtos.TimetableSlotResponse update(@PathVariable Long id,
                                                      @Valid @RequestBody TimetableDtos.TimetableSlotRequest req) {
        return timetableService.updateSlot(id, req);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Deactivate timetable slot")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        timetableService.deleteSlot(id);
        return ResponseEntity.noContent().build();
    }
}
