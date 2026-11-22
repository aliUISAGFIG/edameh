package de.edameh.kategorie;

import de.edameh.auth.AbstractPostgresIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;


@SpringBootTest
@AutoConfigureMockMvc
public class KategorieIntegrationTest extends AbstractPostgresIntegrationTest {

    @Autowired
    private MockMvc mvc;

    @Test
    void kategorienSindOeffentlichAbrufbar() throws Exception {

        // بدون Session و بدون Login درخواست می‌فرستیم.
        mvc.perform(get("/api/kategorien"))
                .andExpect(status().isOk())

                // Migration باید هفت دسته‌بندی اولیه ساخته باشد.
                .andExpect(jsonPath("$", hasSize(7)))

                // اولین دسته‌بندی بر اساس نام مرتب شده است.
                .andExpect(jsonPath("$[0].name").value("BACKEND"))
                .andExpect(jsonPath("$[0].id").isNumber());

    }




}
