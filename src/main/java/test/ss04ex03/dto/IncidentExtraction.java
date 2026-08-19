package test.ss04ex03.dto;

import java.time.LocalDateTime;

public record IncidentExtraction(
        String driverId,
        String incidentType,
        String location,
        String description,
        String severityLevel,
        LocalDateTime reportedTime
) {

    public IncidentExtraction {
        if (severityLevel == null || severityLevel.isBlank()) {
            severityLevel = "UNKNOWN";
        }
    }
}