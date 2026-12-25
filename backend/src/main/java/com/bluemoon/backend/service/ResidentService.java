package com.bluemoon.backend.service;

import com.bluemoon.backend.config.BlueMoonUserPrincipal;
import com.bluemoon.backend.dto.CreateResidentRequest;
import com.bluemoon.backend.dto.PageResponse;
import com.bluemoon.backend.dto.ResidentDetailResponse;
import com.bluemoon.backend.dto.ResidentResponse;
import com.bluemoon.backend.dto.UpdateResidentRequest;
import com.bluemoon.backend.entity.Household;
import com.bluemoon.backend.entity.RelationshipToHead;
import com.bluemoon.backend.entity.ResidenceHistory;
import com.bluemoon.backend.entity.Resident;
import com.bluemoon.backend.exception.ApiException;
import com.bluemoon.backend.repository.HouseholdRepository;
import com.bluemoon.backend.repository.ResidenceHistoryRepository;
import com.bluemoon.backend.repository.ResidentRepository;
import jakarta.persistence.EntityManager;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ResidentService {

    private static final ZoneId VIETNAM_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final DateTimeFormatter STRICT_DATE_FORMAT =
        DateTimeFormatter.ofPattern("uuuu-MM-dd").withResolverStyle(ResolverStyle.STRICT);

    private static final Set<String> CREATE_ALLOWED_FIELDS = Set.of(
        "residentCode",
        "fullName",
        "householdId",
        "relationshipToHead",
        "moveInDate"
    );
    private static final Set<String> UPDATE_ALLOWED_FIELDS = Set.of(
        "fullName",
        "relationshipToHead"
    );

    private final ResidentRepository residentRepository;
    private final HouseholdRepository householdRepository;
    private final ResidenceHistoryRepository residenceHistoryRepository;
    private final AuditLogService auditLogService;
    private final EntityManager entityManager;

    public ResidentService(
        ResidentRepository residentRepository,
        HouseholdRepository householdRepository,
        ResidenceHistoryRepository residenceHistoryRepository,
        AuditLogService auditLogService,
        EntityManager entityManager
    ) {
        this.residentRepository = residentRepository;
        this.householdRepository = householdRepository;
        this.residenceHistoryRepository = residenceHistoryRepository;
        this.auditLogService = auditLogService;
        this.entityManager = entityManager;
    }

    @Transactional(readOnly = true)
    public PageResponse<ResidentResponse> listResidents(
        String keyword,
        Long householdId,
        int page,
        int size
    ) {
        Map<String, String> fieldErrors = new LinkedHashMap<>();
        if (page < 0) {
            fieldErrors.put("page", "Chỉ số trang phải lớn hơn hoặc bằng 0.");
        }
        if (size < 1 || size > 100) {
            fieldErrors.put("size", "Số bản ghi mỗi trang phải từ 1 đến 100.");
        }
        if (householdId != null && householdId <= 0) {
            fieldErrors.put("householdId", "ID hộ gia đình phải lớn hơn 0.");
        }

        if (!fieldErrors.isEmpty()) {
            throw ApiException.validation("Tham số tra cứu chưa hợp lệ. Vui lòng kiểm tra lại.", fieldErrors);
        }

        String normalizedKeyword = (keyword == null || keyword.trim().isEmpty()) ? null : keyword.trim();

        Page<ResidentResponse> result = residentRepository.searchResidents(
            normalizedKeyword,
            householdId,
            LocalDate.now(VIETNAM_ZONE),
            PageRequest.of(page, size)
        );
        return PageResponse.from(result);
    }

    @Transactional(readOnly = true)
    public ResidentDetailResponse getResidentDetail(Long residentId) {
        if (residentId == null || residentId <= 0) {
            throw ApiException.validation(
                "Tham số tra cứu chưa hợp lệ. Vui lòng kiểm tra lại.",
                Map.of("residentId", "ID cư dân phải là số nguyên lớn hơn 0.")
            );
        }

        Resident resident = residentRepository.findById(residentId)
            .orElseThrow(() -> ApiException.notFound("RESIDENT_NOT_FOUND", "Không tìm thấy hồ sơ cư dân."));

        ResidenceHistory currentRh = residenceHistoryRepository.findCurrentByResidentId(
            residentId,
            LocalDate.now(VIETNAM_ZONE)
        ).orElse(null);

        String relationship = null;
        ResidentDetailResponse.HouseholdSummary householdSummary = null;
        if (currentRh != null) {
            relationship = currentRh.getRelationshipToHead().name();
            Household hh = householdRepository.findWithApartmentById(currentRh.getHouseholdId())
                .orElse(null);
            if (hh != null) {
                householdSummary = new ResidentDetailResponse.HouseholdSummary(
                    hh.getId(),
                    hh.getCode(),
                    hh.getApartment().getCode()
                );
            }
        }

        return new ResidentDetailResponse(
            resident.getId(),
            resident.getResidentCode(),
            resident.getFullName(),
            relationship,
            householdSummary
        );
    }

    @Transactional
    public ResidentResponse createResident(Map<String, Object> rawBody, BlueMoonUserPrincipal actor) {
        if (actor == null) {
            throw ApiException.unauthorized("UNAUTHENTICATED", "Phiên đăng nhập không hợp lệ hoặc đã hết hạn.");
        }

        CreateResidentRequest req = parseCreateRequest(rawBody);

        if (residentRepository.existsByResidentCode(req.residentCode())) {
            throw ApiException.conflict(
                "RESIDENT_CODE_ALREADY_EXISTS",
                "Mã cư dân đã được sử dụng.",
                Map.of("residentCode", "Vui lòng nhập mã cư dân khác.")
            );
        }

        Household targetHousehold = null;
        if (req.householdId() != null) {
            targetHousehold = householdRepository.findWithApartmentByIdForUpdate(req.householdId())
                .orElseThrow(() -> ApiException.badRequest(
                    "INVALID_HOUSEHOLD_REFERENCE",
                    "Hộ gia đình được chọn không tồn tại."
                ));

            if (req.relationshipToHead() == RelationshipToHead.CHU_HO
                && residenceHistoryRepository.existsOverlappingOpenHeadForHousehold(
                    targetHousehold.getId(),
                    RelationshipToHead.CHU_HO,
                    req.moveInDate()
                )) {
                throw ApiException.conflict(
                    "HOUSEHOLD_HEAD_CONFLICT",
                    "Hộ gia đình đã có chủ hộ trong khoảng thời gian này.",
                    Map.of("relationshipToHead", "Mỗi hộ gia đình chỉ có một chủ hộ hiện tại.")
                );
            }
        }

        Resident resident = new Resident();
        resident.setResidentCode(req.residentCode());
        resident.setFullName(req.fullName());

        Resident savedResident;
        try {
            savedResident = residentRepository.saveAndFlush(resident);
        } catch (DataIntegrityViolationException ex) {
            throw ApiException.conflict(
                "RESIDENT_CODE_ALREADY_EXISTS",
                "Mã cư dân đã được sử dụng.",
                Map.of("residentCode", "Vui lòng nhập mã cư dân khác.")
            );
        }

        if (targetHousehold != null) {
            ResidenceHistory rh = new ResidenceHistory();
            rh.setResidentId(savedResident.getId());
            rh.setHouseholdId(targetHousehold.getId());
            rh.setRelationshipToHead(req.relationshipToHead());
            rh.setMoveInDate(req.moveInDate());
            rh.setRecordedByUserId(actor.getUserId());
            try {
                residenceHistoryRepository.saveAndFlush(rh);
            } catch (DataAccessException ex) {
                throw ApiException.conflict(
                    "HOUSEHOLD_HEAD_CONFLICT",
                    "Xung đột dữ liệu cư trú hoặc chủ hộ khi tạo liên kết hộ ban đầu.",
                    Map.of()
                );
            }
        }

        Map<String, Object> auditDetails = new LinkedHashMap<>();
        auditDetails.put("residentCode", savedResident.getResidentCode());
        auditDetails.put("fullName", savedResident.getFullName());
        auditDetails.put("householdId", targetHousehold == null ? null : targetHousehold.getId());
        auditDetails.put("householdCode", targetHousehold == null ? null : targetHousehold.getCode());
        auditDetails.put("relationshipToHead", req.relationshipToHead() == null ? null : req.relationshipToHead().name());
        auditDetails.put("moveInDate", req.moveInDate() == null ? null : req.moveInDate().toString());

        auditLogService.record(
            "CREATE_RESIDENT",
            "RESIDENT",
            String.valueOf(savedResident.getId()),
            "Tạo hồ sơ cư dân: " + savedResident.getResidentCode(),
            auditDetails
        );

        return new ResidentResponse(
            savedResident.getId(),
            savedResident.getResidentCode(),
            savedResident.getFullName(),
            targetHousehold == null ? null : targetHousehold.getId(),
            targetHousehold == null ? null : targetHousehold.getCode(),
            req.relationshipToHead()
        );
    }

    @Transactional
    public ResidentResponse updateResident(
        Long residentId,
        Map<String, Object> rawBody,
        BlueMoonUserPrincipal actor
    ) {
        if (actor == null) {
            throw ApiException.unauthorized("UNAUTHENTICATED", "Phiên đăng nhập không hợp lệ hoặc đã hết hạn.");
        }
        if (residentId == null || residentId <= 0) {
            throw ApiException.validation(
                "Vui lòng kiểm tra thông tin hồ sơ cư dân.",
                Map.of("residentId", "ID cư dân phải là số nguyên lớn hơn 0.")
            );
        }

        UpdateResidentRequest req = parseUpdateRequest(rawBody);

        Resident resident = residentRepository.findByIdForUpdate(residentId)
            .orElseThrow(() -> ApiException.notFound("RESIDENT_NOT_FOUND", "Không tìm thấy hồ sơ cư dân."));

        ResidenceHistory openRh = residenceHistoryRepository.findOpenByResidentIdForUpdate(residentId)
            .orElse(null);

        Household currentHousehold = null;
        if (openRh != null) {
            currentHousehold = householdRepository.findWithApartmentByIdForUpdate(openRh.getHouseholdId())
                .orElse(null);
        }

        if (openRh == null && req.relationshipToHead() != null) {
            throw ApiException.conflict(
                "RESIDENCE_CONTEXT_CONFLICT",
                "Cư dân hiện chưa có hộ cư trú chính nên không thể gán quan hệ với chủ hộ.",
                Map.of("relationshipToHead", "Phải để null khi cư dân chưa có hộ cư trú chính.")
            );
        }

        if (openRh != null && req.relationshipToHead() == null) {
            throw ApiException.validation(
                "Thông tin quan hệ với chủ hộ chưa hợp lệ.",
                Map.of("relationshipToHead", "Quan hệ với chủ hộ không được để trống khi cư dân đang thuộc một hộ.")
            );
        }

        String oldName = resident.getFullName();
        boolean nameChanged = !Objects.equals(oldName, req.fullName());

        RelationshipToHead oldRel = openRh == null ? null : openRh.getRelationshipToHead();
        RelationshipToHead newRel = req.relationshipToHead();
        boolean relationshipChanged = openRh != null && oldRel != newRel;

        if (relationshipChanged && (oldRel == RelationshipToHead.CHU_HO || newRel == RelationshipToHead.CHU_HO)) {
            throw ApiException.conflict(
                "HOUSEHOLD_HEAD_CONFLICT",
                "Không thể đổi vai trò chủ hộ qua API cập nhật cư dân thông thường. Vui lòng thực hiện đúng quy trình đổi chủ hộ.",
                Map.of("relationshipToHead", "Thao tác làm thay đổi chủ hộ hiện tại của hộ gia đình.")
            );
        }

        if (nameChanged) {
            resident.setFullName(req.fullName());
            residentRepository.saveAndFlush(resident);
        }

        if (relationshipChanged) {
            entityManager.createNativeQuery("SET @bluemoon_actor_id = :actorId")
                .setParameter("actorId", actor.getUserId())
                .executeUpdate();
            try {
                openRh.setRelationshipToHead(newRel);
                residenceHistoryRepository.saveAndFlush(openRh);
            } catch (DataAccessException ex) {
                throw ApiException.conflict(
                    "HOUSEHOLD_HEAD_CONFLICT",
                    "Không thể cập nhật quan hệ cư trú do xung đột ràng buộc dữ liệu.",
                    Map.of()
                );
            } finally {
                entityManager.createNativeQuery("SET @bluemoon_actor_id = NULL")
                    .executeUpdate();
            }
        }

        if (nameChanged || !relationshipChanged) {
            Map<String, Object> details = new LinkedHashMap<>();
            details.put("residentCode", resident.getResidentCode());
            details.put("beforeFullName", oldName);
            details.put("afterFullName", resident.getFullName());
            auditLogService.record(
                "UPDATE_RESIDENT",
                "RESIDENT",
                String.valueOf(resident.getId()),
                "Cập nhật hồ sơ cư dân: " + resident.getResidentCode(),
                details
            );
        }

        return new ResidentResponse(
            resident.getId(),
            resident.getResidentCode(),
            resident.getFullName(),
            currentHousehold == null ? null : currentHousehold.getId(),
            currentHousehold == null ? null : currentHousehold.getCode(),
            newRel
        );
    }

    private CreateResidentRequest parseCreateRequest(Map<String, Object> rawBody) {
        if (rawBody == null) {
            throw ApiException.validation("Vui lòng kiểm tra thông tin hồ sơ cư dân.", Map.of("body", "Dữ liệu gửi lên không được để trống."));
        }

        Map<String, String> fieldErrors = new LinkedHashMap<>();
        for (String key : rawBody.keySet()) {
            if (!CREATE_ALLOWED_FIELDS.contains(key)) {
                fieldErrors.put(key, "Trường '" + key + "' không nằm trong hợp đồng tạo cư dân.");
            }
        }

        String residentCode = readRequiredText(rawBody, "residentCode", 30, "Mã cư dân", fieldErrors);
        String fullName = readRequiredText(rawBody, "fullName", 120, "Họ và tên", fieldErrors);

        if (!rawBody.containsKey("householdId")) {
            fieldErrors.put("householdId", "Trường householdId bắt buộc phải có mặt (dùng null nếu chưa có hộ chính).");
        }
        if (!rawBody.containsKey("relationshipToHead")) {
            fieldErrors.put("relationshipToHead", "Trường relationshipToHead bắt buộc phải có mặt (dùng null nếu chưa có hộ chính).");
        }

        Long householdId = readNullablePositiveLong(rawBody.get("householdId"), "householdId", "ID hộ cư trú chính", fieldErrors);
        RelationshipToHead relationship = readNullableRelationship(rawBody.get("relationshipToHead"), fieldErrors);
        LocalDate moveInDate = readNullableDate(rawBody.get("moveInDate"), "moveInDate", fieldErrors);

        if (!fieldErrors.containsKey("householdId") && !fieldErrors.containsKey("relationshipToHead")) {
            if (householdId == null && relationship != null) {
                fieldErrors.put("relationshipToHead", "Không chọn quan hệ với chủ hộ khi chưa có hộ cư trú chính.");
            } else if (householdId != null && relationship == null) {
                fieldErrors.put("relationshipToHead", "Vui lòng chọn quan hệ với chủ hộ khi đã gắn hộ cư trú chính.");
            }
        }

        if (householdId == null && moveInDate != null) {
            fieldErrors.put("moveInDate", "Không nhập ngày bắt đầu cư trú khi cư dân chưa có hộ cư trú chính.");
        } else if (householdId != null && !fieldErrors.containsKey("moveInDate")) {
            if (moveInDate == null) {
                fieldErrors.put("moveInDate", "Vui lòng nhập ngày bắt đầu cư trú (YYYY-MM-DD) khi gắn hộ cư trú chính.");
            } else if (moveInDate.isAfter(LocalDate.now(VIETNAM_ZONE))) {
                fieldErrors.put("moveInDate", "Ngày bắt đầu cư trú không được ở tương lai.");
            }
        }

        if (!fieldErrors.isEmpty()) {
            throw ApiException.validation("Thông tin hồ sơ cư dân chưa hợp lệ.", fieldErrors);
        }

        return new CreateResidentRequest(residentCode, fullName, householdId, relationship, moveInDate);
    }

    private UpdateResidentRequest parseUpdateRequest(Map<String, Object> rawBody) {
        if (rawBody == null) {
            throw ApiException.validation("Vui lòng kiểm tra thông tin hồ sơ cư dân.", Map.of("body", "Dữ liệu gửi lên không được để trống."));
        }

        Map<String, String> fieldErrors = new LinkedHashMap<>();
        for (String key : rawBody.keySet()) {
            if ("residentCode".equals(key)) {
                fieldErrors.put("residentCode", "Không được phép thay đổi mã cư dân.");
            } else if ("householdId".equals(key)) {
                fieldErrors.put("householdId", "Không dùng API sửa cư dân để chuyển hộ. Vui lòng dùng API biến động cư trú.");
            } else if ("id".equals(key)) {
                fieldErrors.put("id", "Không được phép thay đổi ID cư dân.");
            } else if (!UPDATE_ALLOWED_FIELDS.contains(key)) {
                fieldErrors.put(key, "Trường '" + key + "' không được phép cập nhật qua API này.");
            }
        }

        if (!rawBody.containsKey("fullName")) {
            fieldErrors.put("fullName", "Họ và tên không được để trống.");
        }
        if (!rawBody.containsKey("relationshipToHead")) {
            fieldErrors.put("relationshipToHead", "Trường relationshipToHead bắt buộc phải có mặt (dùng null nếu chưa có hộ).");
        }

        String fullName = rawBody.containsKey("fullName")
            ? readRequiredText(rawBody, "fullName", 120, "Họ và tên", fieldErrors)
            : null;
        RelationshipToHead relationship = rawBody.containsKey("relationshipToHead")
            ? readNullableRelationship(rawBody.get("relationshipToHead"), fieldErrors)
            : null;

        if (!fieldErrors.isEmpty()) {
            throw ApiException.validation("Thông tin cập nhật cư dân chưa hợp lệ.", fieldErrors);
        }

        return new UpdateResidentRequest(fullName, relationship);
    }

    private String readRequiredText(
        Map<String, Object> rawBody,
        String field,
        int maxLength,
        String label,
        Map<String, String> fieldErrors
    ) {
        Object val = rawBody.get(field);
        if (val == null) {
            fieldErrors.put(field, label + " không được để trống.");
            return null;
        }
        if (!(val instanceof String strVal)) {
            fieldErrors.put(field, label + " phải là chuỗi ký tự.");
            return null;
        }
        String trimmed = strVal.trim();
        if (trimmed.isEmpty()) {
            fieldErrors.put(field, label + " không được để trống.");
            return null;
        }
        if (trimmed.length() > maxLength) {
            fieldErrors.put(field, label + " không được vượt quá " + maxLength + " ký tự.");
            return null;
        }
        return trimmed;
    }

    private Long readNullablePositiveLong(
        Object val,
        String field,
        String label,
        Map<String, String> fieldErrors
    ) {
        if (val == null) {
            return null;
        }
        if (!(val instanceof Number numVal)) {
            fieldErrors.put(field, label + " phải là số nguyên lớn hơn 0 hoặc null.");
            return null;
        }
        String str = val.toString();
        if (str.contains(".") || str.contains("e") || str.contains("E")) {
            fieldErrors.put(field, label + " phải là số nguyên.");
            return null;
        }
        long parsed = numVal.longValue();
        if (parsed <= 0) {
            fieldErrors.put(field, label + " phải lớn hơn 0 (dùng null nếu chưa có hộ chính).");
            return null;
        }
        return parsed;
    }

    private RelationshipToHead readNullableRelationship(Object val, Map<String, String> fieldErrors) {
        if (val == null) {
            return null;
        }
        if (!(val instanceof String strVal)) {
            fieldErrors.put("relationshipToHead", "Mã quan hệ với chủ hộ phải là chuỗi hợp lệ hoặc null.");
            return null;
        }
        String trimmed = strVal.trim();
        if (trimmed.isEmpty()) {
            fieldErrors.put("relationshipToHead", "Không dùng chuỗi rỗng cho quan hệ với chủ hộ; hãy dùng null hoặc mã hợp lệ.");
            return null;
        }
        try {
            return RelationshipToHead.valueOf(trimmed);
        } catch (IllegalArgumentException ex) {
            fieldErrors.put(
                "relationshipToHead",
                "Quan hệ không hợp lệ. Chấp nhận: CHU_HO, VO_CHONG, CON, CHA_ME, ANH_CHI_EM, KHAC."
            );
            return null;
        }
    }

    private LocalDate readNullableDate(Object val, String field, Map<String, String> fieldErrors) {
        if (val == null) {
            return null;
        }
        if (!(val instanceof String strVal) || strVal.trim().isEmpty()) {
            fieldErrors.put(field, "Ngày bắt đầu cư trú phải theo định dạng YYYY-MM-DD.");
            return null;
        }
        try {
            return LocalDate.parse(strVal.trim(), STRICT_DATE_FORMAT);
        } catch (DateTimeParseException ex) {
            fieldErrors.put(field, "Ngày bắt đầu cư trú không đúng định dạng hoặc ngày không hợp lệ (YYYY-MM-DD).");
            return null;
        }
    }
}