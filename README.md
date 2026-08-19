1. Giải thích: Tại sao Defensive Validation là bắt buộc dù đã dùng JSON Schema/Format Instructions?
   Mặc dù Format Instructions hay JSON Schema giúp định hình cấu trúc đầu ra của LLM, việc kiểm chứng dữ liệu thủ công (Defensive Validation) ở tầng ứng dụng vẫn là bắt buộc vì các lý do sau:

Tính chất Không định tính (Non-deterministic) của LLM: Mô hình ngôn ngữ lớn hoạt động dựa trên xác suất xác định từ tiếp theo, không phải một cỗ máy tuân thủ quy tắc tuyệt đối. Ngay cả khi được yêu cầu trả về định dạng JSON chuẩn, LLM vẫn có xác suất sinh ra giá trị null, bỏ sót trường, hoặc tạo ra thông tin bịa đặt (Hallucination).

Bảo vệ toàn vẹn dữ liệu Database (Data Integrity): Cơ sở dữ liệu có các ràng buộc nghiêm ngặt như NOT NULL, FOREIGN KEY, CHECK constraint. Nếu tin tưởng hoàn toàn vào LLM, dữ liệu hỏng/rác sẽ vượt qua tầng ứng dụng và gây ra lỗi runtime nghiêm trọng ở tầng Persistence (DataIntegrityViolationException), dẫn đến treo hoặc sập dịch vụ.

Đảm bảo quy tắc nghiệp vụ phức tạp (Business Rules): JSON Schema chỉ kiểm tra được kiểu dữ liệu cơ bản (như string, number). Nó không thể kiểm tra sâu các logic nghiệp vụ động hoặc các định dạng riêng biệt như: biển số xe Việt Nam, mã đơn hàng phải tồn tại trong kho, hay enum hợp lệ theo chuẩn nội bộ doanh nghiệp.

Chủ động kiểm soát ngoại lệ & Rollback: Thực hiện validation thủ công ở tầng Service giúp ứng dụng chủ động phát hiện lỗi sớm (Fail-Fast), ghi log rõ nguyên nhân context lỗi, và kích hoạt cơ chế @Transactional để rollback dữ liệu an toàn trước khi xảy ra sự cố với DB.

2. Log
   Trường hợp 1: Luồng xử lý thành công (Xử lý làm sạch Markdown + Validation thành công)

Plaintext
2026-08-19T09:10:00.100+07:00  INFO 18234 --- [main] c.e.demo.service.IncidentETLService     : [ETL START] Nhận tin nhắn sự cố thô: 'Xe 29C-8888 gặp sự cố nổ lốp tại Km 15, mã đơn hàng ORD-9921, mức độ rất khẩn cấp'
2026-08-19T09:10:01.450+07:00  INFO 18234 --- [main] c.e.demo.service.IncidentETLService     : [ETL AI RESPONSE] Nhận phản hồi thô từ AI: '```json
{
"orderCode": "ORD-9921",
"licensePlate": "29C-8888",
"incidentType": "PUNCTURE",
"urgency": "CRITICAL"
}
```'
2026-08-19T09:10:01.452+07:00 DEBUG 18234 --- [main] c.e.demo.service.IncidentETLService     : [ETL CLEANED JSON] JSON sau khi làm sạch: '{"orderCode": "ORD-9921", "licensePlate": "29C-8888", "incidentType": "PUNCTURE", "urgency": "CRITICAL"}'
2026-08-19T08:10:01.460+07:00  INFO 18234 --- [main] c.e.demo.service.IncidentETLService     : [ETL PARSED DTO] Parse JSON thành DTO thành công: IncidentExtraction[orderCode=ORD-9921, licensePlate=29C-8888, incidentType=PUNCTURE, urgency=CRITICAL]
2026-08-19T09:10:01.462+07:00 DEBUG 18234 --- [main] c.e.demo.service.IncidentETLService     : [ETL VALIDATION PASSED] DTO vượt qua toàn bộ các bước Defensive Validation.
2026-08-19T09:10:01.480+07:00  INFO 18234 --- [main] c.e.demo.service.IncidentETLService     : [ETL SUCCESS] Lưu báo cáo sự cố thành công vào DB với ID: 105
```


Trường hợp 2: Dữ liệu lỗi - Kích hoạt Defensive Validation & Transaction Rollback

Plaintext
2026-08-19T09:12:00.050+07:00  INFO 18234 --- [main] c.e.demo.service.IncidentETLService     : [ETL START] Nhận tin nhắn sự cố thô: 'Xe va quẹt nhẹ, không nhớ biển số'
2026-08-19T09:12:01.200+07:00  INFO 18234 --- [main] c.e.demo.service.IncidentETLService     : [ETL AI RESPONSE] Nhận phản hồi thô từ AI: '{"orderCode": null, "licensePlate": "UNKNOWN", "incidentType": "ACCIDENT", "urgency": "LOW"}'
2026-08-19T09:12:01.205+07:00  INFO 18234 --- [main] c.e.demo.service.IncidentETLService     : [ETL PARSED DTO] Parse JSON thành DTO thành công: IncidentExtraction[orderCode=null, licensePlate=UNKNOWN, incidentType=ACCIDENT, urgency=LOW]
2026-08-19T09:12:01.208+07:00 ERROR 18234 --- [main] c.e.demo.service.IncidentETLService     : [ETL FAILED] Lỗi trong quá trình xử lý ETL tin nhắn: 'Xe va quẹt nhẹ, không nhớ biển số'. Nguyên nhân: Trường bắt buộc 'orderCode' bị thiếu hoặc rỗng.
java.lang.IllegalArgumentException: Trường bắt buộc 'orderCode' bị thiếu hoặc rỗng.
	at com.example.demo.service.IncidentETLService.validateDTO(IncidentETLService.java:95)
	at com.example.demo.service.IncidentETLService.processReport(IncidentETLService.java:58)
2026-08-19T09:12:01.215+07:00  INFO 18234 --- [main] o.s.t.i.TransactionInterceptor          : Rolling back JPA transaction for [com.example.demo.service.IncidentETLSer


