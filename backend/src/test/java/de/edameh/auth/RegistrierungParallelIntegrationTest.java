package de.edameh.auth;

import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;


@SpringBootTest
@AutoConfigureMockMvc
public class RegistrierungParallelIntegrationTest extends AbstractPostgresIntegrationTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void zweiGleichzeitigeRegistrierungenErzeugenNurEinenBenutzer() throws Exception {

        String email = "parallel-" + UUID.randomUUID() + "@example.com";

        String json = """
                {
                  "eMail": "%s",
                  "anzeigename": "ParallelTest",
                  "passwort": "TestPasswort123",
                  "passwortBestaetigung": "TestPasswort123"
                }
                """.formatted(email);

        Cookie csrfA = csrfCookieMaker();
        Cookie csrfB = csrfCookieMaker();

        ExecutorService executor = Executors.newFixedThreadPool(2);

        CountDownLatch bereit = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        try {

            Future<MvcResult> futureA = executor.submit(
                    registrierungsAnfrage(json, csrfA, bereit, start)
            );
                                                                   //یعنی هر Thread یک درخواست ثبت ‌نام آماده می‌کنه و منتظر فرمان شروع می‌مونه.
            Future<MvcResult> futureB = executor.submit(
                    registrierungsAnfrage(json, csrfB, bereit, start)
            );

            assertTrue(
                    bereit.await(10, TimeUnit.SECONDS),
                    "Beide Threads müssen bereit sein."
            );

            start.countDown();

            MvcResult antwortA = futureA.get(30, TimeUnit.SECONDS);//warten 30 sec auf beide rück antworten
            MvcResult antwortB = futureB.get(30, TimeUnit.SECONDS);//warten 30 sec auf beide rück antworten

            // بخش پنجم: بررسی می‌کنیم یکی 201 و دیگری 409 باشد
            List<Integer> statusCodes = Stream.of(
                    antwortA.getResponse().getStatus(),
                    antwortB.getResponse().getStatus()
            ).sorted().toList();

            assertEquals(
                    List.of(201, 409),
                    statusCodes,
                    "Genau eine Registrierung muss erfolgreich sein."
            );

            // پاسخ خطای ایمیل تکراری هم باید کد صحیح داشته باشد
            MvcResult konflikt = antwortA.getResponse().getStatus() == 409
                    ? antwortA
                    : antwortB;

            jsonPath("$.code")
                    .value("EMAIL_ALREADY_EXISTS")
                    .match(konflikt);

            // بخش ششم: تعداد واقعی Benutzerها در PostgreSQL را بررسی می‌کنیم
            Long benutzerAnzahl = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM benutzer WHERE lower(e_mail) = lower(?)",
                    Long.class,
                    email
            );

            assertEquals(1L, benutzerAnzahl);

            // هر Benutzer ثبت‌شده باید دقیقاً یک Profil داشته باشد
            Long profilAnzahl = jdbcTemplate.queryForObject(
                    """
                    SELECT COUNT(*)
                    FROM profile p
                    JOIN benutzer b ON b.id = p.benutzer_id
                    WHERE lower(b.e_mail) = lower(?)
                    """,
                    Long.class,
                    email
            );

            assertEquals(1L, profilAnzahl);

        } finally {
            // بخش آخر: Threadها را حتی در صورت شکست تست آزاد می‌کنیم
            start.countDown();
            executor.shutdownNow();
        }

    }

    private Callable<MvcResult> registrierungsAnfrage(
            String json,
            Cookie csrfCookie,
            CountDownLatch bereit,
            CountDownLatch start
    ) {

        return () -> {

            bereit.countDown(); // به تست اصلی خبر می‌دهیم این Thread آماده است و اینجا صبر میکنه


            if (!start.await(10, TimeUnit.SECONDS)) { // منتظر فرمان شروع می‌مانیم
                throw new IllegalStateException(
                        "Startsignal wurde nicht empfangen."
                );
            }

            // درخواست را با CSRF معتبر به Controller می‌فرستیم
            return mvc.perform(
                    post("/api/registrierung")
                            .cookie(csrfCookie)
                            .header("X-XSRF-TOKEN", csrfCookie.getValue())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(json)
            ).andReturn();
        };
    }

    private Cookie csrfCookieMaker() throws Exception {
        MvcResult mvcResult = mvc.perform(get("/api/csrf"))
                .andExpect(status().isOk())
                .andReturn();

        Cookie cookie = mvcResult.getResponse().getCookie("XSRF-TOKEN");
        assertNotNull(cookie);

        return cookie;

    }



}
