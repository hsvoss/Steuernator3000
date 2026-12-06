package de.steuernator.api.web;

import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

import de.steuernator.api.generated.api.MetadataApi;
import de.steuernator.api.generated.model.YearInfo;
import de.steuernator.api.generated.model.YearParameters;
import de.steuernator.api.mapping.MetadataMapper;
import de.steuernator.payroll.parameters.ParameterRepository;
import de.steuernator.taxengine.LohnsteuerEngine;

/** Unterstützte Jahre und Rechengrößen. */
@RestController
public class MetadataController implements MetadataApi {

    static final int FIRST_YEAR = 2020;
    static final int LAST_YEAR = 2027;
    static final int DEFAULT_MONTH = 12;

    private final LohnsteuerEngine engine;
    private final ParameterRepository parameters;
    private final MetadataMapper mapper;

    public MetadataController(LohnsteuerEngine engine, ParameterRepository parameters, MetadataMapper mapper) {
        this.engine = engine;
        this.parameters = parameters;
        this.mapper = mapper;
    }

    @Override
    public ResponseEntity<List<YearInfo>> listSupportedYears() {
        List<YearInfo> years = new ArrayList<>();
        for (int year = FIRST_YEAR; year <= LAST_YEAR; year++) {
            years.add(mapper.toYearInfo(year, engine.versions(), parameters.all()));
        }
        return ResponseEntity.ok(years);
    }

    /** {@code ParametersNotFoundException} (kein Satz für den Monat) → 404 über {@link ProblemDetailsAdvice}. */
    @Override
    public ResponseEntity<YearParameters> getYearParameters(Integer year, Integer month) {
        int m = month == null ? DEFAULT_MONTH : month;
        return ResponseEntity.ok(mapper.toYearParameters(year, m, parameters.forMonth(YearMonth.of(year, m))));
    }
}
