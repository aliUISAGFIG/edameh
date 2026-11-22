package de.edameh.technologie;

import de.edameh.auth.AbstractPostgresIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class TechnologieIntegrationTest
        extends AbstractPostgresIntegrationTest {

    @Autowired
    private MockMvc mvc;

    @Test
    void technologienSindOeffentlichAbrufbar() throws Exception {

        // درخواست بدون Login و بررسی فهرست کامل
        mvc.perform(get("/api/technologien"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(15)))
                .andExpect(jsonPath("$[*].name", hasItem("Java")))
                .andExpect(jsonPath("$[*].name", hasItem("React")));
    }

    @Test
    void suchbegriffFiltertOhneGrossKleinschreibung() throws Exception {

        // با حروف بزرگ جست‌وجو می‌کنیم و Spring Boot را انتظار داریم.
        mvc.perform(
                        get("/api/technologien")
                                .param("suchbegriff", "SPRING")
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].name").value("Spring Boot"));
    }


    @Test
    void zuLangerSuchbegriffWirdAbgelehnt() throws Exception {

        // عبارت ۱۰۱ کاراکتری می‌سازیم تا محدودیت نقض شود.
        String suchbegriff = "a".repeat(110);

        mvc.perform(
                        get("/api/technologien")
                                .param("suchbegriff", suchbegriff)
                )
                .andExpect(status().isBadRequest());
    }
}
