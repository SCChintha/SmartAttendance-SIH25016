package com.smartattend.catalog;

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
@RequestMapping("/api")
@Tag(name = "Academic Catalog")
public class CatalogController {

    private final CatalogService catalogService;

    public CatalogController(CatalogService catalogService) {
        this.catalogService = catalogService;
    }

    @GetMapping("/departments")
    @Operation(summary = "List departments")
    public Page<CatalogDtos.DepartmentResponse> listDepartments(@PageableDefault(size = 50, sort = "code") Pageable pageable) {
        return catalogService.listDepartments(pageable);
    }

    @PostMapping("/departments")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<CatalogDtos.DepartmentResponse> createDepartment(@Valid @RequestBody CatalogDtos.DepartmentRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(catalogService.createDepartment(req));
    }

    @PutMapping("/departments/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public CatalogDtos.DepartmentResponse updateDepartment(@PathVariable Long id,
                                                           @Valid @RequestBody CatalogDtos.DepartmentRequest req) {
        return catalogService.updateDepartment(id, req);
    }

    @DeleteMapping("/departments/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> deleteDepartment(@PathVariable Long id) {
        catalogService.deleteDepartment(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/terms")
    @Operation(summary = "List academic terms")
    public Page<CatalogDtos.TermResponse> listTerms(@PageableDefault(size = 50, sort = "startDate") Pageable pageable) {
        return catalogService.listTerms(pageable);
    }

    @PostMapping("/terms")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<CatalogDtos.TermResponse> createTerm(@Valid @RequestBody CatalogDtos.TermRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(catalogService.createTerm(req));
    }

    @PutMapping("/terms/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public CatalogDtos.TermResponse updateTerm(@PathVariable Long id,
                                               @Valid @RequestBody CatalogDtos.TermRequest req) {
        return catalogService.updateTerm(id, req);
    }

    @DeleteMapping("/terms/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> deleteTerm(@PathVariable Long id) {
        catalogService.deleteTerm(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/sections")
    @Operation(summary = "List sections")
    public Page<CatalogDtos.SectionResponse> listSections(@PageableDefault(size = 50, sort = "id") Pageable pageable) {
        return catalogService.listSections(pageable);
    }

    @PostMapping("/sections")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<CatalogDtos.SectionResponse> createSection(@Valid @RequestBody CatalogDtos.SectionRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(catalogService.createSection(req));
    }

    @PutMapping("/sections/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public CatalogDtos.SectionResponse updateSection(@PathVariable Long id,
                                                     @Valid @RequestBody CatalogDtos.SectionRequest req) {
        return catalogService.updateSection(id, req);
    }

    @DeleteMapping("/sections/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> deleteSection(@PathVariable Long id) {
        catalogService.deleteSection(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/subjects")
    @Operation(summary = "List subjects")
    public Page<CatalogDtos.SubjectResponse> listSubjects(@PageableDefault(size = 50, sort = "code") Pageable pageable) {
        return catalogService.listSubjects(pageable);
    }

    @PostMapping("/subjects")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<CatalogDtos.SubjectResponse> createSubject(@Valid @RequestBody CatalogDtos.SubjectRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(catalogService.createSubject(req));
    }

    @PutMapping("/subjects/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public CatalogDtos.SubjectResponse updateSubject(@PathVariable Long id,
                                                     @Valid @RequestBody CatalogDtos.SubjectRequest req) {
        return catalogService.updateSubject(id, req);
    }

    @DeleteMapping("/subjects/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> deleteSubject(@PathVariable Long id) {
        catalogService.deleteSubject(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/rooms")
    @Operation(summary = "List rooms")
    public Page<CatalogDtos.RoomResponse> listRooms(@PageableDefault(size = 50, sort = "name") Pageable pageable) {
        return catalogService.listRooms(pageable);
    }

    @PostMapping("/rooms")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<CatalogDtos.RoomResponse> createRoom(@Valid @RequestBody CatalogDtos.RoomRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(catalogService.createRoom(req));
    }

    @PutMapping("/rooms/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public CatalogDtos.RoomResponse updateRoom(@PathVariable Long id,
                                               @Valid @RequestBody CatalogDtos.RoomRequest req) {
        return catalogService.updateRoom(id, req);
    }

    @DeleteMapping("/rooms/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> deleteRoom(@PathVariable Long id) {
        catalogService.deleteRoom(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/offerings")
    @Operation(summary = "List course offerings")
    public Page<CatalogDtos.OfferingResponse> listOfferings(@PageableDefault(size = 50, sort = "id") Pageable pageable) {
        return catalogService.listOfferings(pageable);
    }

    @PostMapping("/offerings")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<CatalogDtos.OfferingResponse> createOffering(@Valid @RequestBody CatalogDtos.OfferingRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(catalogService.createOffering(req));
    }

    @DeleteMapping("/offerings/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> deleteOffering(@PathVariable Long id) {
        catalogService.deleteOffering(id);
        return ResponseEntity.noContent().build();
    }
}
