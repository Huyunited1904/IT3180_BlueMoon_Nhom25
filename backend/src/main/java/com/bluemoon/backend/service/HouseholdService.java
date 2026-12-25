package com.bluemoon.backend.service;

import com.bluemoon.backend.dto.CreateHouseholdRequest;
import com.bluemoon.backend.dto.HouseholdDetailResponse;
import com.bluemoon.backend.dto.HouseholdResponse;
import com.bluemoon.backend.dto.PageResponse;
import com.bluemoon.backend.dto.UpdateHouseholdRequest;
import com.bluemoon.backend.entity.Apartment;
import com.bluemoon.backend.entity.Household;
import com.bluemoon.backend.entity.RelationshipToHead;
import com.bluemoon.backend.entity.Resident;
import com.bluemoon.backend.exception.ApiException;
import com.bluemoon.backend.repository.ApartmentRepository;
import com.bluemoon.backend.repository.HouseholdRepository;
import com.bluemoon.backend.repository.ResidenceHistoryRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class HouseholdService {

    private static final ZoneId VIETNAM_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final String STATUS_ACTIVE = "DANG_HOAT_DONG";
    private static final String STATUS_INACTIVE = "NGUNG_HOAT_DONG";
    private static final Set<String> VALID_STATUSES = Set.of(STATUS_ACTIVE, STATUS_INACTIVE);

    private static final Pattern PHONE_PATTERN = Pattern.compile("^[0-9+()\\-\\s]{8,20}$");
    private static final Set<String> CREATE_ALLOWED_FIELDS = Set.of(
        "householdCode",
        "apartmentCode",
        "contactPhone",
        "area"
    );
    private static final Set<String> UPDATE_ALLOWED_FIELDS = Set.of(
        "apartmentCode",
        "contactPhone",
        "area"
    );

    private final HouseholdRepository householdRepository;
    private final ApartmentRepository apartmentRepository;
    private final ResidenceHistoryRepository residenceHistoryRepository;
    private final AuditLogService auditLogService;

    public HouseholdService(
        HouseholdRepository householdRepository,
        ApartmentRepository apartmentRepository,
        ResidenceHistoryRepository residenceHistoryRepository,
        AuditLogService auditLogService
    ) {
        this.householdRepository = householdRepository;
        this.apartmentRepository = apartmentRepository;
        this.residenceHistoryRepository = residenceHistoryRepository;
        this.auditLogService = auditLogService;
    }

    @Transactional(readOnly = true)
    public PageResponse<HouseholdResponse> listHouseholds(
        String keyword,
        String apartmentCode,
        String statusParam,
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

        String parsedStatus = null;
        if (statusParam != null && !statusParam.trim().isEmpty()) {
            String normalizedStatus = statusParam.trim().toUpperCase(Locale.ROOT);
            if (!VALID_STATUSES.contains(normalizedStatus)) {
                fieldErrors.put("status", "Trạng thái hộ chỉ chấp nhận DANG_HOAT_DONG hoặc NGUNG_HOAT_DONG.");
            } else {
                parsedStatus = normalizedStatus;
            }
        }

        if (!fieldErrors.isEmpty()) {
            throw ApiException.validation("Tham số tra cứu chưa hợp lệ. Vui lòng kiểm tra lại.", fieldErrors);
        }

        String normalizedKeyword = normalizeOptional(keyword);
        String normalizedApartmentCode = normalizeOptional(apartmentCode);

        Page<HouseholdResponse> result = householdRepository.searchHouseholds(
            normalizedKeyword,
            normalizedApartmentCode,
            parsedStatus,
            LocalDate.now(VIETNAM_ZONE),
            PageRequest.of(page, size)
        );
        return PageResponse.from(result);
    }

    @Transactional(readOnly = true)
    public HouseholdDetailResponse getHouseholdDetail(Long householdId) {
        if (householdId == null || householdId <= 0) {
            throw ApiException.validation(
                "Tham số tra cứu chưa hợp lệ. Vui lòng kiểm tra lại.",
                Map.of("householdId", "ID hộ gia đình phải là số nguyên lớn hơn 0.")
            );
        }

        Household household = householdRepository.findWithApartmentById(householdId)
            .orElseThrow(() -> ApiException.notFound("HOUSEHOLD_NOT_FOUND", "Không tìm thấy hồ sơ hộ gia đình."));

        List<Object[]> rawMembers = residenceHistoryRepository.findCurrentMembersWithRoleByHouseholdId(
            householdId,
            LocalDate.now(VIETNAM_ZONE)
        );

        String headName = null;
        List<HouseholdDetailResponse.MemberItem> memberItems = new ArrayList<>(rawMembers.size());
        for (Object[] row : rawMembers) {
            Resident res = (Resident) row[0];
            RelationshipToHead role = (RelationshipToHead) row[1];
            if (role == RelationshipToHead.CHU_HO && headName == null) {
                headName = res.getFullName();
            }
            memberItems.add(new HouseholdDetailResponse.MemberItem(
                res.getId(),
                res.getResidentCode(),
                res.getFullName(),
                role.name()
            ));
        }

        return new HouseholdDetailResponse(
            household.getId(),
            household.getCode(),
            household.getApartment().getCode(),
            headName,
            household.getContactPhone(),
            household.getApartment().getArea(),
            household.getStatus(),
            memberItems
        );
    }

    @Transactional
    public HouseholdResponse createHousehold(Map<String, Object> rawBody) {
        CreateHouseholdRequest req = parseCreateRequest(rawBody);

        if (householdRepository.existsByCode(req.householdCode())) {
            throw ApiException.conflict(
                "HOUSEHOLD_CODE_ALREADY_EXISTS",
                "Mã hộ đã được sử dụng.",
                Map.of("householdCode", "Vui lòng nhập mã hộ khác.")
            );
        }

        Apartment apartment = apartmentRepository.findByCodeForUpdate(req.apartmentCode())
            .orElse(null);

        if (apartment != null) {
            boolean hasActiveHousehold = householdRepository.existsByApartment_IdAndStatus(
                apartment.getId(),
                STATUS_ACTIVE
            );
            if (hasActiveHousehold) {
                throw ApiException.conflict(
                    "HOUSEHOLD_UPDATE_CONFLICT",
                    "Căn hộ này đang có một hộ gia đình hoạt động.",
                    Map.of("apartmentCode", "Mỗi căn hộ chỉ được có tối đa một hộ đang hoạt động.")
                );
            }
            apartment.setArea(req.area());
            apartment = apartmentRepository.saveAndFlush(apartment);
        } else {
            Apartment newApartment = new Apartment();
            newApartment.setCode(req.apartmentCode());
            newApartment.setArea(req.area());
            apartment = apartmentRepository.saveAndFlush(newApartment);
        }

        Household household = new Household();
        household.setCode(req.householdCode());
        household.setApartment(apartment);
        household.setContactPhone(req.contactPhone());
        household.setStatus(STATUS_ACTIVE);

        Household saved;
        try {
            saved = householdRepository.saveAndFlush(household);
        } catch (DataIntegrityViolationException ex) {
            throw ApiException.conflict(
                "HOUSEHOLD_CODE_ALREADY_EXISTS",
                "Mã hộ hoặc căn hộ hoạt động đã bị trùng.",
                Map.of("householdCode", "Vui lòng kiểm tra lại mã hộ và mã căn hộ.")
            );
        }

        Map<String, Object> auditDetails = new LinkedHashMap<>();
        auditDetails.put("householdCode", saved.getCode());
        auditDetails.put("apartmentCode", apartment.getCode());
        auditDetails.put("contactPhone", saved.getContactPhone());
        auditDetails.put("area", apartment.getArea());
        auditDetails.put("status", saved.getStatus());

        auditLogService.record(
            "CREATE_HOUSEHOLD",
            "HOUSEHOLD",
            String.valueOf(saved.getId()),
            "Tạo hồ sơ hộ gia đình: " + saved.getCode(),
            auditDetails
        );

        return new HouseholdResponse(
            saved.getId(),
            saved.getCode(),
            apartment.getCode(),
            null,
            saved.getContactPhone(),
            apartment.getArea(),
            saved.getStatus()
        );
    }

    @Transactional
    public HouseholdResponse updateHousehold(Long householdId, Map<String, Object> rawBody) {
        if (householdId == null || householdId <= 0) {
            throw ApiException.validation(
                "Vui lòng kiểm tra thông tin hồ sơ hộ.",
                Map.of("householdId", "ID hộ gia đình phải là số nguyên lớn hơn 0.")
            );
        }

        UpdateHouseholdRequest req = parseUpdateRequest(rawBody);

        Household household = householdRepository.findWithApartmentByIdForUpdate(householdId)
            .orElseThrow(() -> ApiException.notFound("HOUSEHOLD_NOT_FOUND", "Không tìm thấy hồ sơ hộ gia đình."));

        Apartment apartment = household.getApartment();
        if (!apartment.getCode().equals(req.apartmentCode())) {
            throw ApiException.conflict(
                "HOUSEHOLD_UPDATE_CONFLICT",
                "Không được đổi căn hộ của hồ sơ hộ đã lập.",
                Map.of("apartmentCode", "Hồ sơ hộ đang gắn cố định với căn hộ " + apartment.getCode() + ".")
            );
        }

        Map<String, Object> before = new LinkedHashMap<>();
        before.put("apartmentCode", apartment.getCode());
        before.put("contactPhone", household.getContactPhone());
        before.put("area", apartment.getArea());

        household.setContactPhone(req.contactPhone());
        apartment.setArea(req.area());

        try {
            apartmentRepository.saveAndFlush(apartment);
            householdRepository.saveAndFlush(household);
        } catch (DataAccessException ex) {
            throw ApiException.conflict(
                "HOUSEHOLD_UPDATE_CONFLICT",
                "Không thể cập nhật hồ sơ hộ do xung đột ràng buộc dữ liệu.",
                Map.of()
            );
        }

        String headName = residenceHistoryRepository.findCurrentMembersWithRoleByHouseholdId(
            householdId,
            LocalDate.now(VIETNAM_ZONE)
        ).stream()
            .filter(row -> row[1] == RelationshipToHead.CHU_HO)
            .map(row -> ((Resident) row[0]).getFullName())
            .findFirst()
            .orElse(null);

        Map<String, Object> after = new LinkedHashMap<>();
        after.put("apartmentCode", apartment.getCode());
        after.put("contactPhone", household.getContactPhone());
        after.put("area", apartment.getArea());

        Map<String, Object> auditDetails = new LinkedHashMap<>();
        auditDetails.put("householdCode", household.getCode());
        auditDetails.put("before", before);
        auditDetails.put("after", after);

        auditLogService.record(
            "UPDATE_HOUSEHOLD",
            "HOUSEHOLD",
            String.valueOf(household.getId()),
            "Cập nhật hồ sơ hộ gia đình: " + household.getCode(),
            auditDetails
        );

        return new HouseholdResponse(
            household.getId(),
            household.getCode(),
            apartment.getCode(),
            headName,
            household.getContactPhone(),
            apartment.getArea(),
            household.getStatus()
        );
    }

    private CreateHouseholdRequest parseCreateRequest(Map<String, Object> rawBody) {
        if (rawBody == null) {
            throw ApiException.validation("Vui lòng kiểm tra thông tin hồ sơ hộ.", Map.of("body", "Dữ liệu gửi lên không được để trống."));
        }

        Map<String, String> fieldErrors = new LinkedHashMap<>();
        for (String key : rawBody.keySet()) {
            if (!CREATE_ALLOWED_FIELDS.contains(key)) {
                fieldErrors.put(key, "Trường '" + key + "' không nằm trong hợp đồng tạo hồ sơ hộ.");
            }
        }

        String householdCode = readRequiredText(rawBody, "householdCode", 30, "Mã hộ", fieldErrors);
        String apartmentCode = readRequiredText(rawBody, "apartmentCode", 30, "Mã căn hộ", fieldErrors);
        String contactPhone = readRequiredPhone(rawBody, "contactPhone", fieldErrors);
        BigDecimal area = readRequiredPositiveArea(rawBody, "area", fieldErrors);

        if (!fieldErrors.isEmpty()) {
            throw ApiException.validation("Vui lòng kiểm tra thông tin hồ sơ hộ.", fieldErrors);
        }

        return new CreateHouseholdRequest(householdCode, apartmentCode, contactPhone, area);
    }

    private UpdateHouseholdRequest parseUpdateRequest(Map<String, Object> rawBody) {
        if (rawBody == null) {
            throw ApiException.validation("Vui lòng kiểm tra thông tin hồ sơ hộ.", Map.of("body", "Dữ liệu gửi lên không được để trống."));
        }

        Map<String, String> fieldErrors = new LinkedHashMap<>();
        for (String key : rawBody.keySet()) {
            if ("householdCode".equals(key)) {
                fieldErrors.put("householdCode", "Không được phép thay đổi mã hộ gia đình.");
            } else if ("id".equals(key)) {
                fieldErrors.put("id", "Không được phép thay đổi ID nội bộ của hộ gia đình.");
            } else if (!UPDATE_ALLOWED_FIELDS.contains(key)) {
                fieldErrors.put(key, "Trường '" + key + "' không được phép cập nhật.");
            }
        }

        String apartmentCode = readRequiredText(rawBody, "apartmentCode", 30, "Mã căn hộ", fieldErrors);
        String contactPhone = readRequiredPhone(rawBody, "contactPhone", fieldErrors);
        BigDecimal area = readRequiredPositiveArea(rawBody, "area", fieldErrors);

        if (!fieldErrors.isEmpty()) {
            throw ApiException.validation("Vui lòng kiểm tra thông tin hồ sơ hộ.", fieldErrors);
        }

        return new UpdateHouseholdRequest(apartmentCode, contactPhone, area);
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

    private String readRequiredPhone(
        Map<String, Object> rawBody,
        String field,
        Map<String, String> fieldErrors
    ) {
        String phone = readRequiredText(rawBody, field, 20, "Số điện thoại liên hệ", fieldErrors);
        if (phone != null && !PHONE_PATTERN.matcher(phone).matches()) {
            fieldErrors.put(field, "Số điện thoại liên hệ không đúng định dạng (8–20 ký tự số).");
            return null;
        }
        return phone;
    }

    private BigDecimal readRequiredPositiveArea(
        Map<String, Object> rawBody,
        String field,
        Map<String, String> fieldErrors
    ) {
        Object val = rawBody.get(field);
        if (val == null) {
            fieldErrors.put(field, "Diện tích không được để trống.");
            return null;
        }
        if (!(val instanceof Number)) {
            fieldErrors.put(field, "Diện tích phải là số hợp lệ.");
            return null;
        }
        BigDecimal bd;
        try {
            bd = new BigDecimal(val.toString());
        } catch (NumberFormatException ex) {
            fieldErrors.put(field, "Diện tích phải là số hợp lệ.");
            return null;
        }
        if (bd.compareTo(BigDecimal.ZERO) <= 0) {
            fieldErrors.put(field, "Diện tích phải lớn hơn 0 m².");
            return null;
        }
        if (bd.scale() > 2 || (bd.precision() - bd.scale()) > 7) {
            fieldErrors.put(field, "Diện tích tối đa 7 chữ số phần nguyên và 2 chữ số thập phân.");
            return null;
        }
        return bd;
    }

    private String normalizeOptional(String input) {
        if (input == null) {
            return null;
        }
        String trimmed = input.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}