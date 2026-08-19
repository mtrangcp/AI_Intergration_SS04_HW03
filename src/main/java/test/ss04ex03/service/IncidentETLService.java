package test.ss04ex03.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.converter.BeanOutputConverter;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import test.ss04ex03.dto.IncidentExtraction;
import test.ss04ex03.entity.IncidentReport;
import test.ss04ex03.repository.IncidentRepository;

import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class IncidentETLService {

    private static final Logger log = LoggerFactory.getLogger(IncidentETLService.class);
    private static final Pattern MARKDOWN_JSON_PATTERN = Pattern.compile("```(?:json)?\\s*(.*?)\\s*```", Pattern.DOTALL);
    private static final Pattern LICENSE_PLATE_PATTERN = Pattern.compile("^[0-9]{2}[A-Z]{1,2}-[0-9]{4,5}$");
    private static final List<String> VALID_URGENCIES = Arrays.asList("LOW", "MEDIUM", "HIGH", "CRITICAL");

    private final ChatModel chatModel;
    private final IncidentRepository repository;

    @Autowired
    public IncidentETLService(ChatModel chatModel, IncidentRepository repository) {
        this.chatModel = chatModel;
        this.repository = repository;
    }

    @Transactional
    public IncidentReport processReport(String rawMessage) {
        log.info("[ETL START] Nhận tin nhắn sự cố thô: '{}'", rawMessage);

        if (!StringUtils.hasText(rawMessage)) {
            log.error("[ETL ERROR] Tin nhắn đầu vào rỗng hoặc null.");
            throw new IllegalArgumentException("Tin nhắn sự cố đầu vào không được để rỗng");
        }

        try {
            // 1. Tạo Converter bóc tách dữ liệu
            BeanOutputConverter<IncidentExtraction> converter = new BeanOutputConverter<>(IncidentExtraction.class);
            String formatInstructions = converter.getFormatInstructions();

            // 2. Tạo Prompt
            Prompt prompt = new Prompt("Phân tích tin nhắn sự cố sau: " + rawMessage + "\n" + formatInstructions);

            // 3. Gọi ChatModel đúng chuẩn Spring AI API
            log.debug("[ETL AI CALL] Gửi prompt tới ChatModel...");
            ChatResponse chatResponse = chatModel.call(prompt);
            String rawResponse = chatResponse.getResult().getOutput().getContent();
            log.info("[ETL AI RESPONSE] Phản hồi thô từ AI: '{}'", rawResponse);

            // 4. Làm sạch Markdown code block
            String cleanedJson = cleanMarkdownResponse(rawResponse);

            // 5. Convert JSON sang DTO
            IncidentExtraction dto = converter.convert(cleanedJson);
            log.info("[ETL PARSED DTO] Parse DTO thành công: {}", dto);

            // 6. Defensive Validation
            validateDTO(dto);

            // 7. Map DTO sang Entity và lưu DB
            IncidentReport entity = new IncidentReport();
            entity.setOrderCode(dto.orderCode());
            entity.setLicensePlate(dto.licensePlate());
            entity.setIncidentType(dto.incidentType());
            entity.setUrgency(dto.urgency().toUpperCase());

            IncidentReport savedEntity = repository.save(entity);
            log.info("[ETL SUCCESS] Lưu DB thành công với ID: {}", savedEntity.getId());
            return savedEntity;

        } catch (Exception e) {
            log.error("[ETL FAILED] Xử lý thất bại. Nguyên nhân: {}", e.getMessage(), e);
            throw new RuntimeException("Xử lý ETL sự cố thất bại: " + e.getMessage(), e);
        }
    }

    private String cleanMarkdownResponse(String response) {
        if (!StringUtils.hasText(response)) return "";
        Matcher matcher = MARKDOWN_JSON_PATTERN.matcher(response.trim());
        if (matcher.find()) {
            return matcher.group(1).trim();
        }
        return response.trim();
    }

    private void validateDTO(IncidentExtraction dto) {
        if (dto == null) {
            throw new IllegalArgumentException("Dữ liệu bóc tách DTO bị null.");
        }
        if (!StringUtils.hasText(dto.orderCode())) {
            throw new IllegalArgumentException("Trường bắt buộc 'orderCode' bị thiếu.");
        }
        if (!StringUtils.hasText(dto.licensePlate()) || !LICENSE_PLATE_PATTERN.matcher(dto.licensePlate().trim()).matches()) {
            throw new IllegalArgumentException("Biển số xe 'licensePlate' không hợp lệ: " + dto.licensePlate());
        }
        if (!StringUtils.hasText(dto.urgency()) || !VALID_URGENCIES.contains(dto.urgency().toUpperCase())) {
            throw new IllegalArgumentException("Mức độ khẩn cấp 'urgency' không hợp lệ: " + dto.urgency());
        }
    }
}