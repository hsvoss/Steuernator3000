package de.steuernator.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import de.steuernator.payroll.parameters.ParameterRepository;

/** Startet den vollständigen Kontext: Beans, Actuator, statische Spec, ein Rechenaufruf. */
@SpringBootTest
@AutoConfigureMockMvc
class SteuernatorApplicationSmokeTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ParameterRepository parameterRepository;

    @Test
    void contextStartsAndServesHealthSpecAndCalculation() throws Exception {
        org.assertj.core.api.Assertions.assertThat(parameterRepository.all()).hasSize(10);
        mvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
        mvc.perform(get("/openapi.yaml"))
                .andExpect(status().isOk())
                .andExpect(content().string(Matchers.containsString("operationId: calculateNetSalary")));
        mvc.perform(post("/api/v1/calculations/net-salary").contentType(MediaType.APPLICATION_JSON).content("""
                        {"year": 2026, "month": 5, "payPeriod": "MONTHLY", "grossCents": 450000, "taxClass": 1,
                         "federalState": "NW", "healthInsurance": {"type": "STATUTORY"}}
                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.netCents").value(287109));
    }
}
