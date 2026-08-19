package test.ss04ex03.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import test.ss04ex03.entity.IncidentReport;

import java.util.List;
import java.util.Optional;

@Repository
public interface IncidentRepository extends JpaRepository<IncidentReport, Long> {

    // Tìm kiếm sự cố theo mã đơn hàng
    Optional<IncidentReport> findByOrderCode(String orderCode);

    // Tìm danh sách sự cố theo biển số xe
    List<IncidentReport> findByLicensePlate(String licensePlate);

    // Tìm danh sách sự cố theo mức độ khẩn cấp
    List<IncidentReport> findByUrgency(String urgency);
}
