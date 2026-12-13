package com.bluemoon.backend;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
    "spring.datasource.url=jdbc:h2:mem:fee_queries;MODE=MySQL",
    "spring.datasource.username=sa", "spring.datasource.password=",
    "spring.datasource.driver-class-name=org.h2.Driver",
    "spring.jpa.hibernate.ddl-auto=create-drop", "spring.jpa.show-sql=false"
})
@Transactional
class FeeQueryIntegrationTest {
    private MockMvc mvc;

    @BeforeEach
    void setup(@Autowired WebApplicationContext context, @Autowired JdbcTemplate db) {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        db.update("""
            insert into khoan_thu (id_khoan_thu, ma_khoan_thu, ten_khoan_thu,
                loai_khoan_thu, cach_tinh, dang_hoat_dong) values
            (1,'B','Quỹ học','TU_NGUYEN','THEO_SO_TIEN_THUC_TE',true),
            (2,'A','Phí xe','BAT_BUOC','CO_DINH_MOI_HO',false),
            (3,'C','Quỹ học cũ','TU_NGUYEN','THEO_SO_TIEN_THUC_TE',false)
            """);
        db.update("""
            insert into ky_thu (id_ky_thu,id_khoan_thu,ma_ky_thu,ten_ky_thu,
                ngay_bat_dau,ngay_ket_thuc,han_dong,trang_thai) values
            (1,1,'K1','Một','2026-01-01','2026-01-31','2026-01-31','DA_KET_THUC'),
            (2,1,'K2','Hai','2026-02-01','2026-02-28','2026-02-28','DANG_THU'),
            (3,3,'K3','Ba','2026-03-01','2026-03-31','2026-03-31','DANG_THU')
            """);
    }

    @Test
    @WithMockUser(authorities = "PAYMENT_RECORD")
    void filtersFees() throws Exception {
        mvc.perform(get("/api/fees").param("keyword"," HỌC ").param("active","true").param("type","VOLUNTARY"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(1))
            .andExpect(jsonPath("$.items[0].calculationMethod").value("ACTUAL_AMOUNT"))
            .andExpect(jsonPath("$.page").value(0)).andExpect(jsonPath("$.size").value(20));
    }

    @Test
    @WithMockUser(authorities = "REPORT_VIEW")
    void pagesFees() throws Exception {
        mvc.perform(get("/api/fees?size=2")).andExpect(status().isOk())
            .andExpect(jsonPath("$.items[0].code").value("A")).andExpect(jsonPath("$.totalPages").value(2));
        mvc.perform(get("/api/fees?page=3&size=2")).andExpect(status().isOk())
            .andExpect(jsonPath("$.items").isEmpty()).andExpect(jsonPath("$.totalElements").value(3));
    }

    @Test
    @WithMockUser(authorities = "FEE_CONFIG")
    void listsOnlyPeriodsOfSelectedFee() throws Exception {
        mvc.perform(get("/api/fees/1/periods")).andExpect(status().isOk())
            .andExpect(jsonPath("$.items[0].code").value("K2"))
            .andExpect(jsonPath("$.items[0].unitPrice").value(org.hamcrest.Matchers.nullValue()))
            .andExpect(jsonPath("$.items[1].status").value("CLOSED")).andExpect(jsonPath("$.totalElements").value(2));
        mvc.perform(get("/api/fees/1/periods?keyword=k&status=OPEN")).andExpect(status().isOk())
            .andExpect(jsonPath("$.totalElements").value(1)).andExpect(jsonPath("$.items[0].feeId").value(1));
        mvc.perform(get("/api/fees/2/periods")).andExpect(status().isOk()).andExpect(jsonPath("$.items").isEmpty());
        mvc.perform(get("/api/fees/999/periods")).andExpect(status().isNotFound())
            .andExpect(jsonPath("$.code").value("FEE_NOT_FOUND"));
    }

    @Test
    @WithMockUser(authorities = "REPORT_VIEW")
    void rejectsInvalidFilters() throws Exception {
        for (String suffix : new String[]{"?size=101","?page=-1","?type=X","?active=1",
                "?keyword=" + "x".repeat(121),"/0/periods","/abc/periods","/1/periods?status=X"}) {
            mvc.perform(get("/api/fees" + suffix)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        }
    }

    @Test
    void requiresLogin() throws Exception {
        mvc.perform(get("/api/fees")).andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(authorities = "PAYMENT_CANCEL")
    void requiresReadPermission() throws Exception {
        mvc.perform(get("/api/fees/1/periods")).andExpect(status().isForbidden());
    }
}
