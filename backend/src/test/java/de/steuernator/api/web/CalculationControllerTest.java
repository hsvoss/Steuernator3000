package de.steuernator.api.web;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import de.steuernator.api.config.CoreConfiguration;
import de.steuernator.api.config.CorsProperties;
import de.steuernator.api.config.WebConfiguration;
import de.steuernator.api.mapping.MetadataMapper;
import de.steuernator.api.mapping.NetSalaryMapper;

/** Controller-Slice mit echter Fachlogik (schnell und deterministisch, daher keine Mocks). */
@WebMvcTest(controllers = {CalculationController.class, MetadataController.class})
@Import({CoreConfiguration.class, NetSalaryMapper.class, MetadataMapper.class, ProblemDetailsAdvice.class,
        WebConfiguration.class})
@EnableConfigurationProperties(CorsProperties.class)
class CalculationControllerTest {

    private static final String NET_SALARY = "/api/v1/calculations/net-salary";
    private static final String CURVE = "/api/v1/calculations/net-salary/curve";

    private static final String VALID = """
            {"year": 2026, "month": 5, "payPeriod": "MONTHLY", "grossCents": 450000, "taxClass": 1,
             "federalState": "NW", "healthInsurance": {"type": "STATUTORY", "additionalContributionRatePercent": 2.9}}
            """;

    @Autowired
    private MockMvc mvc;

    private org.springframework.test.web.servlet.ResultActions postJson(String path, String body) throws Exception {
        return mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    @Test
    void calculatesNetSalary() throws Exception {
        postJson(NET_SALARY, VALID)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.papVersion").value("Lohnsteuer2026"))
                .andExpect(jsonPath("$.taxes.incomeTaxCents").value(65016))
                .andExpect(jsonPath("$.socialInsurance.totalCents").value(97875))
                .andExpect(jsonPath("$.netCents").value(287109))
                .andExpect(jsonPath("$.appliedRates.employmentType").value("REGULAR"))
                .andExpect(jsonPath("$.employer.totalCostCents").value(545175));
    }

    @Test
    void schemaViolationIs400WithFieldErrors() throws Exception {
        postJson(NET_SALARY, VALID.replace("\"taxClass\": 1", "\"taxClass\": 7"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.errors[*].field", hasItem("taxClass")));
    }

    @Test
    void missingRequiredFieldIs400() throws Exception {
        postJson(NET_SALARY, VALID.replace("\"federalState\": \"NW\",", ""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors[*].field", hasItem("federalState")));
    }

    @Test
    void unreadableJsonOrUnknownEnumIs400() throws Exception {
        postJson(NET_SALARY, VALID.replace("\"NW\"", "\"XX\""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        postJson(NET_SALARY, "{not json")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    @Test
    void businessValidationIs400() throws Exception {
        postJson(NET_SALARY, VALID.replace("\"taxClass\": 1", "\"taxClass\": 1, \"factor\": 0.9"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors[0].field").value("factor"));
        postJson(NET_SALARY, VALID.replace("{\"type\": \"STATUTORY\", \"additionalContributionRatePercent\": 2.9}",
                "{\"type\": \"PRIVATE\", \"privateMonthlyPremiumCents\": 78000}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("healthInsurance.privateMonthlyCarePremiumCents"));
    }

    @Test
    void missingPapIs422() throws Exception {
        postJson(NET_SALARY, VALID.replace("\"year\": 2026, \"month\": 5", "\"year\": 2024, \"month\": 3"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("PAP_NOT_AVAILABLE"))
                .andExpect(jsonPath("$.status").value(422));
    }

    @Test
    void curve() throws Exception {
        String body = "{\"baseRequest\": " + VALID + ", \"fromYearlyGrossCents\": 0,"
                + " \"toYearlyGrossCents\": 13000000, \"stepYearlyGrossCents\": 100000}";
        postJson(CURVE, body)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.points", hasSize(131)))
                .andExpect(jsonPath("$.points[54].monthly.netCents").value(287109));
    }

    @Test
    void curveWithTooManyPointsIs400AndWithoutPapIs422() throws Exception {
        String tooMany = "{\"baseRequest\": " + VALID + ", \"fromYearlyGrossCents\": 0,"
                + " \"toYearlyGrossCents\": 100000000, \"stepYearlyGrossCents\": 10000}";
        postJson(CURVE, tooMany)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("stepYearlyGrossCents"));
        String noPap = "{\"baseRequest\": " + VALID.replace("\"year\": 2026", "\"year\": 2027")
                + ", \"fromYearlyGrossCents\": 0, \"toYearlyGrossCents\": 100000, \"stepYearlyGrossCents\": 10000}";
        postJson(CURVE, noPap)
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("PAP_NOT_AVAILABLE"));
    }

    @Test
    void years() throws Exception {
        mvc.perform(get("/api/v1/years"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(8)))
                .andExpect(jsonPath("$[4].year").value(2024))
                .andExpect(jsonPath("$[4].status").value("UNAVAILABLE"))
                .andExpect(jsonPath("$[6].status").value("AVAILABLE"));
    }

    @Test
    void yearParameters() throws Exception {
        mvc.perform(get("/api/v1/years/2026/parameters").param("month", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contributionCeilingHealthCareMonthlyCents").value(581250))
                .andExpect(jsonPath("$.minijobLimitMonthlyCents").value(60300))
                .andExpect(jsonPath("$.validFrom").value("2026-01"));
        mvc.perform(get("/api/v1/years/2026/parameters"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.month").value(12));
    }

    @Test
    void invalidMonthIs400AndUnknownPathIs404() throws Exception {
        mvc.perform(get("/api/v1/years/2026/parameters").param("month", "13"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        mvc.perform(get("/api/v1/unknown"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    /** QA: Spec-Änderung – getYearParameters liefert 400 auch für ein Jahr außerhalb 2020–2027 bzw. kein Jahr. */
    @Test
    void yearOutsideRangeOrNotNumericIs400() throws Exception {
        for (String year : new String[] {"2019", "2028", "abc"}) {
            mvc.perform(get("/api/v1/years/" + year + "/parameters"))
                    .andExpect(status().isBadRequest())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                    .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        }
    }

    @Test
    void corsAllowsFrontendDevServer() throws Exception {
        mvc.perform(options(NET_SALARY)
                        .header("Origin", "http://localhost:3000")
                        .header("Access-Control-Request-Method", "POST"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:3000"));
    }
}
