package com.bluemoon.backend.service;

import com.bluemoon.backend.config.BlueMoonUserPrincipal;
import com.bluemoon.backend.dto.MoveInRequest;
import com.bluemoon.backend.dto.MoveInResponse;
import com.bluemoon.backend.dto.MoveOutRequest;
import com.bluemoon.backend.dto.MoveOutResponse;
import com.bluemoon.backend.entity.Household;
import com.bluemoon.backend.entity.RelationshipToHead;
import com.bluemoon.backend.entity.ResidenceHistory;
import com.bluemoon.backend.entity.Resident;
import com.bluemoon.backend.entity.TemporaryRecordType;
import com.bluemoon.backend.exception.ApiException;
import com.bluemoon.backend.repository.HouseholdRepository;
import com.bluemoon.backend.repository.ResidenceHistoryRepository;
import com.bluemoon.backend.repository.ResidentRepository;
import com.bluemoon.backend.repository.TemporaryResidenceRepository;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ResidenceMovementService {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final DateTimeFormatter STRICT_DATE_FORMAT =
        DateTimeFormatter.ofPattern("uuuu-MM-dd").withResolverStyle(ResolverStyle.STRICT);
    private static final int MAX_NOTE_LENGTH = 255;

    private final ResidentRepository residentRepository;
    private final HouseholdRepository householdRepository;
    private final ResidenceHistoryRepository residenceHistoryRepository;
    private final TemporaryResidenceRepository temporaryResidenceRepository;
    private final AuditLogService auditLogService;

    public ResidenceMovementService(
        ResidentRepository residentRepository,
        HouseholdRepository householdRepository,
        ResidenceHistoryRepository residenceHistoryRepository,
        TemporaryResidenceRepository temporaryResidenceRepository,
        AuditLogService auditLogService
    ) {
        this.residentRepository = residentRepository;
        this.householdRepository = householdRepository;
        this.residenceHistoryRepository = residenceHistoryRepository;
        this.temporaryResidenceRepository = temporaryResidenceRepository;
        this.auditLogService = auditLogService;
    }

    @Transactional
    public MoveInResponse recordMoveIn(Long residentId, MoveInRequest request) {
        Map<String, String> fieldErrors = new LinkedHashMap<>();
        validatePositiveId(residentId, "residentId", "ID cư dân phải là số nguyên lớn hơn 0.", fieldErrors);

        if (request == null) {
            throw ApiException.validation("Dữ liệu ghi nhận chuyển đến không được để trống.", fieldErrors);
        }

        validatePositiveId(request.householdId(), "householdId", "ID hộ gia đình phải là số nguyên lớn hơn 0.", fieldErrors);
        LocalDate effectiveDate = parseAndValidateEffectiveDate(request.effectiveDate(), fieldErrors);
        RelationshipToHead relationship = parseRelationship(request.relationshipToHead(), fieldErrors);
        String normalizedNote = normalizeAndValidateNote(request.note(), fieldErrors);

        if (!fieldErrors.isEmpty()) {
            throw ApiException.validation("Dữ liệu ghi nhận biến động chưa hợp lệ.", fieldErrors);
        }

        BlueMoonUserPrincipal actor = requireAuthenticatedActor();

        // Khóa theo thứ tự cố định: cư dân -> hộ gia đình để tránh deadlock.
        Resident resident = residentRepository.findByIdForUpdate(residentId)
            .orElseThrow(() -> ApiException.notFound("RESIDENT_NOT_FOUND", "Không tìm thấy hồ sơ cư dân."));

        Household household = householdRepository.findByIdForUpdate(request.householdId())
            .orElseThrow(() -> ApiException.badRequest("INVALID_HOUSEHOLD_REFERENCE", "Hộ gia đình đích không tồn tại."));

        if (residenceHistoryRepository.findByResidentIdAndMoveOutDateIsNull(resident.getId()).isPresent()) {
            throw ApiException.conflict(
                "RESIDENT_ALREADY_ASSIGNED",
                "Cư dân đang thuộc một hộ gia đình. Vui lòng ghi nhận chuyển đi trước khi chuyển đến hộ mới."
            );
        }

        LocalDate latestEventDate = residenceHistoryRepository
            .findLatestEventDateByResidentId(resident.getId())
            .orElse(null);
        if (latestEventDate != null && effectiveDate.isBefore(latestEventDate)) {
            throw ApiException.conflict(
                "RESIDENCE_DATE_CONFLICT",
                "Ngày hiệu lực không được trước biến động cư trú gần nhất của cư dân (" + latestEventDate + ")."
            );
        }

        if (residenceHistoryRepository.existsByResidentIdAndMoveInDate(resident.getId(), effectiveDate)
            || residenceHistoryRepository.existsOverlappingOpenPeriodForResident(resident.getId(), effectiveDate)) {
            throw ApiException.conflict(
                "RESIDENCE_DATE_CONFLICT",
                "Ngày hiệu lực chuyển đến bị trùng hoặc chồng lấn với lịch sử cư trú hiện có."
            );
        }

        if (relationship == RelationshipToHead.CHU_HO
            && residenceHistoryRepository.existsOverlappingOpenHeadForHousehold(
                household.getId(),
                RelationshipToHead.CHU_HO,
                effectiveDate
            )) {
            throw ApiException.conflict(
                "HOUSEHOLD_HEAD_CONFLICT",
                "Hộ gia đình đã có chủ hộ trong khoảng thời gian này."
            );
        }

        ResidenceHistory history = new ResidenceHistory();
        history.setResidentId(resident.getId());
        history.setHouseholdId(household.getId());
        history.setRelationshipToHead(relationship);
        history.setMoveInDate(effectiveDate);
        history.setMoveOutDate(null);
        history.setMoveOutReason(null);
        history.setRecordedByUserId(actor.getUserId());

        ResidenceHistory saved;
        try {
            saved = residenceHistoryRepository.saveAndFlush(history);
        } catch (DataIntegrityViolationException ex) {
            throw ApiException.conflict(
                "RESIDENCE_DATE_CONFLICT",
                "Không thể ghi nhận chuyển đến do xung đột dữ liệu cư trú. Vui lòng tải lại và kiểm tra."
            );
        }

        Map<String, Object> details = new LinkedHashMap<>();
        details.put("eventType", "MOVE_IN");
        details.put("residentId", resident.getId());
        details.put("residentCode", resident.getResidentCode());
        details.put("householdId", household.getId());
        details.put("householdCode", household.getHouseholdCode());
        details.put("effectiveDate", effectiveDate.toString());
        details.put("relationshipToHead", relationship.name());
        if (normalizedNote != null) {
            details.put("note", normalizedNote);
        }

        auditLogService.record(
            "MOVE_IN",
            "RESIDENCE",
            String.valueOf(saved.getId()),
            "Ghi nhận cư dân " + resident.getResidentCode() + " chuyển đến hộ " + household.getHouseholdCode(),
            details
        );

        return new MoveInResponse(
            saved.getId(),
            "MOVE_IN",
            resident.getId(),
            household.getId(),
            effectiveDate.toString(),
            relationship.name(),
            normalizedNote
        );
    }

    @Transactional
    public MoveOutResponse recordMoveOut(Long residentId, MoveOutRequest request) {
        Map<String, String> fieldErrors = new LinkedHashMap<>();
        validatePositiveId(residentId, "residentId", "ID cư dân phải là số nguyên lớn hơn 0.", fieldErrors);

        if (request == null) {
            throw ApiException.validation("Dữ liệu ghi nhận chuyển đi không được để trống.", fieldErrors);
        }

        validatePositiveId(request.householdId(), "householdId", "ID hộ gia đình phải là số nguyên lớn hơn 0.", fieldErrors);
        LocalDate effectiveDate = parseAndValidateEffectiveDate(request.effectiveDate(), fieldErrors);
        String normalizedNote = normalizeAndValidateNote(request.note(), fieldErrors);

        if (!fieldErrors.isEmpty()) {
            throw ApiException.validation("Dữ liệu ghi nhận biến động chưa hợp lệ.", fieldErrors);
        }

        requireAuthenticatedActor();

        // Khóa theo thứ tự cố định: cư dân -> hộ gia đình để tránh deadlock.
        Resident resident = residentRepository.findByIdForUpdate(residentId)
            .orElseThrow(() -> ApiException.notFound("RESIDENT_NOT_FOUND", "Không tìm thấy hồ sơ cư dân."));

        ResidenceHistory current = residenceHistoryRepository
            .findByResidentIdAndMoveOutDateIsNull(resident.getId())
            .orElseThrow(() -> ApiException.conflict(
                "RESIDENT_NOT_ASSIGNED",
                "Cư dân hiện không thuộc hộ gia đình nào để ghi nhận chuyển đi."
            ));

        if (!current.getHouseholdId().equals(request.householdId())) {
            throw ApiException.conflict(
                "HOUSEHOLD_ASSIGNMENT_CHANGED",
                "Thông tin hộ hiện tại của cư dân đã thay đổi. Vui lòng tải lại hồ sơ trước khi tiếp tục."
            );
        }

        Household household = householdRepository.findByIdForUpdate(current.getHouseholdId())
            .orElseThrow(() -> ApiException.conflict(
                "HOUSEHOLD_ASSIGNMENT_CHANGED",
                "Không tìm thấy hộ gia đình hiện tại của cư dân. Vui lòng tải lại hồ sơ."
            ));

        if (!effectiveDate.isAfter(current.getMoveInDate())) {
            throw ApiException.conflict(
                "RESIDENCE_DATE_CONFLICT",
                "Ngày chuyển đi phải lớn hơn ngày chuyển đến của lượt cư trú hiện tại (" + current.getMoveInDate() + ")."
            );
        }

        if (residenceHistoryRepository.existsOverlappingClosedPeriodForResident(
            resident.getId(),
            current.getId(),
            current.getMoveInDate(),
            effectiveDate
        )) {
            throw ApiException.conflict(
                "RESIDENCE_DATE_CONFLICT",
                "Khoảng thời gian cư trú bị chồng lấn với lịch sử hiện có."
            );
        }

        if (current.getRelationshipToHead() == RelationshipToHead.CHU_HO) {
            throw ApiException.conflict(
                "HOUSEHOLD_HEAD_CHANGE_REQUIRED",
                "Cần xử lý thông tin chủ hộ trước khi ghi nhận chuyển đi."
            );
        }

        if (temporaryResidenceRepository.existsConflictingTemporaryAbsence(
            resident.getId(),
            household.getId(),
            TemporaryRecordType.TAM_VANG,
            effectiveDate
        )) {
            throw ApiException.conflict(
                "TEMPORARY_ABSENCE_CONFLICT",
                "Cư dân còn đăng ký tạm vắng gắn với hộ này. Vui lòng xử lý đăng ký trước khi chuyển đi."
            );
        }

        // Chỉ cập nhật ngày chuyển đi và lý do; giữ nguyên người ghi nhận và thời điểm tạo lượt cư trú.
        current.setMoveOutDate(effectiveDate);
        current.setMoveOutReason(normalizedNote);

        ResidenceHistory saved;
        try {
            saved = residenceHistoryRepository.saveAndFlush(current);
        } catch (DataIntegrityViolationException ex) {
            throw ApiException.conflict(
                "RESIDENCE_DATE_CONFLICT",
                "Không thể ghi nhận chuyển đi do xung đột dữ liệu cư trú. Vui lòng tải lại và kiểm tra."
            );
        }

        Map<String, Object> details = new LinkedHashMap<>();
        details.put("eventType", "MOVE_OUT");
        details.put("residentId", resident.getId());
        details.put("residentCode", resident.getResidentCode());
        details.put("householdId", household.getId());
        details.put("householdCode", household.getHouseholdCode());
        details.put("moveInDate", saved.getMoveInDate().toString());
        details.put("effectiveDate", effectiveDate.toString());
        if (normalizedNote != null) {
            details.put("note", normalizedNote);
        }

        auditLogService.record(
            "MOVE_OUT",
            "RESIDENCE",
            String.valueOf(saved.getId()),
            "Ghi nhận cư dân " + resident.getResidentCode() + " chuyển khỏi hộ " + household.getHouseholdCode(),
            normalizedNote,
            details
        );

        return new MoveOutResponse(
            saved.getId(),
            "MOVE_OUT",
            resident.getId(),
            household.getId(),
            effectiveDate.toString(),
            normalizedNote
        );
    }

    private void validatePositiveId(Long id, String field, String message, Map<String, String> fieldErrors) {
        if (id == null || id <= 0) {
            fieldErrors.put(field, message);
        }
    }

    private LocalDate parseAndValidateEffectiveDate(String rawDate, Map<String, String> fieldErrors) {
        if (rawDate == null || rawDate.isBlank()) {
            fieldErrors.put("effectiveDate", "Ngày hiệu lực không được để trống.");
            return null;
        }
        String trimmed = rawDate.trim();
        LocalDate parsed;
        try {
            parsed = LocalDate.parse(trimmed, STRICT_DATE_FORMAT);
        } catch (DateTimeParseException ex) {
            fieldErrors.put("effectiveDate", "Ngày hiệu lực phải đúng định dạng YYYY-MM-DD.");
            return null;
        }
        LocalDate today = LocalDate.now(BUSINESS_ZONE);
        if (parsed.isAfter(today)) {
            fieldErrors.put("effectiveDate", "Ngày hiệu lực không được ở tương lai.");
            return null;
        }
        return parsed;
    }

    private RelationshipToHead parseRelationship(String rawRelationship, Map<String, String> fieldErrors) {
        if (rawRelationship == null || rawRelationship.isBlank()) {
            fieldErrors.put("relationshipToHead", "Quan hệ với chủ hộ không được để trống.");
            return null;
        }
        String trimmed = rawRelationship.trim();
        try {
            return RelationshipToHead.valueOf(trimmed);
        } catch (IllegalArgumentException ex) {
            fieldErrors.put(
                "relationshipToHead",
                "Quan hệ với chủ hộ phải thuộc: CHU_HO, VO_CHONG, CON, CHA_ME, ANH_CHI_EM, KHAC."
            );
            return null;
        }
    }

    private String normalizeAndValidateNote(String rawNote, Map<String, String> fieldErrors) {
        if (rawNote == null) {
            return null;
        }
        String trimmed = rawNote.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        if (trimmed.length() > MAX_NOTE_LENGTH) {
            fieldErrors.put("note", "Ghi chú không được vượt quá 255 ký tự.");
            return null;
        }
        return trimmed;
    }

    private BlueMoonUserPrincipal requireAuthenticatedActor() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null
            || !authentication.isAuthenticated()
            || !(authentication.getPrincipal() instanceof BlueMoonUserPrincipal principal)) {
            throw ApiException.unauthorized("UNAUTHENTICATED", "Phiên đăng nhập không hợp lệ hoặc đã hết hạn.");
        }
        return principal;
    }
}
