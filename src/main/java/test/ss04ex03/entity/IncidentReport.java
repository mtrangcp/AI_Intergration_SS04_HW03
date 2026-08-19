package test.ss04ex03.entity;

import jakarta.persistence.*;
import lombok.Data;

import java.time.LocalDateTime;

@Entity
@Table(name = "incident_reports")
@Data
public class IncidentReport {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String driverId;

    @Column(nullable = false)
    private String incidentType;

    private String location;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(nullable = false)
    private String severityLevel;

    private LocalDateTime reportedTime;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    // Hibernate bắt buộc No-Args Constructor
    public IncidentReport() {
    }

    // Constructor phục vụ mapping từ DTO
    public IncidentReport(String driverId, String incidentType, String location,
                          String description, String severityLevel, LocalDateTime reportedTime) {
        this.driverId = driverId;
        this.incidentType = incidentType;
        this.location = location;
        this.description = description;
        this.severityLevel = severityLevel;
        this.reportedTime = reportedTime != null ? reportedTime : LocalDateTime.now();
    }

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
    }

}
