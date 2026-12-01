package com.smartattend.imports;

import java.util.List;

public final class ImportDtos {

    private ImportDtos() {
    }

    public record CsvImportSummary(
            int totalRows,
            int createdCount,
            int skippedCount,
            List<String> errors
    ) {
    }
}
