package com.smartattend.imports;

import com.smartattend.common.IpUtils;
import com.smartattend.security.UserPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/admin/import")
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Admin CSV Imports")
public class ImportController {

    private final ImportService importService;

    public ImportController(ImportService importService) {
        this.importService = importService;
    }

    @PostMapping(value = "/students", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Bulk import students from CSV")
    public ImportDtos.CsvImportSummary importStudents(@RequestParam("file") MultipartFile file,
                                                      @AuthenticationPrincipal UserPrincipal principal,
                                                      HttpServletRequest request) {
        return importService.importStudents(file, principal.getId(), IpUtils.extractClientIp(request));
    }

    @PostMapping(value = "/timetable", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Bulk import timetable slots from CSV with overlap validation")
    public ImportDtos.CsvImportSummary importTimetable(@RequestParam("file") MultipartFile file,
                                                       @AuthenticationPrincipal UserPrincipal principal,
                                                       HttpServletRequest request) {
        return importService.importTimetable(file, principal.getId(), IpUtils.extractClientIp(request));
    }
}
