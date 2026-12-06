package de.steuernator.api.web;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

import de.steuernator.api.generated.api.CalculationApi;
import de.steuernator.api.generated.model.NetSalaryCurve;
import de.steuernator.api.generated.model.NetSalaryCurveRequest;
import de.steuernator.api.generated.model.NetSalaryRequest;
import de.steuernator.api.generated.model.NetSalaryResult;
import de.steuernator.api.mapping.NetSalaryMapper;
import de.steuernator.payroll.NetSalaryCalculator;

/**
 * Brutto-Netto-Berechnungen. Fachliche Fehler ({@code InvalidInputException}, {@code PapNotAvailableException})
 * werden in {@link ProblemDetailsAdvice} auf RFC-9457-Antworten abgebildet. Es werden keine Eingabewerte
 * geloggt (NFA-07).
 */
@RestController
public class CalculationController implements CalculationApi {

    private final NetSalaryCalculator calculator;
    private final NetSalaryMapper mapper;

    public CalculationController(NetSalaryCalculator calculator, NetSalaryMapper mapper) {
        this.calculator = calculator;
        this.mapper = mapper;
    }

    @Override
    public ResponseEntity<NetSalaryResult> calculateNetSalary(NetSalaryRequest netSalaryRequest) {
        return ResponseEntity.ok(mapper.toDto(calculator.calculate(mapper.toDomain(netSalaryRequest))));
    }

    @Override
    public ResponseEntity<NetSalaryCurve> calculateNetSalaryCurve(NetSalaryCurveRequest request) {
        var curve = calculator.curve(mapper.toDomain(request.getBaseRequest()), request.getFromYearlyGrossCents(),
                request.getToYearlyGrossCents(), request.getStepYearlyGrossCents());
        return ResponseEntity.ok(mapper.toDto(curve));
    }
}
