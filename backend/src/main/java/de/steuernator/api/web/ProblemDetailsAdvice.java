package de.steuernator.api.web;

import java.net.URI;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.MessageSourceResolvable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.validation.ObjectError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import de.steuernator.payroll.InvalidInputException;
import de.steuernator.payroll.parameters.ParametersNotFoundException;
import de.steuernator.taxengine.PapNotAvailableException;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Path;

/**
 * Fehler als RFC 9457 Problem Details ({@code application/problem+json}) mit den Erweiterungen
 * {@code code} und {@code errors} laut {@code Problem}-Schema der Spec.
 *
 * <ul>
 *   <li>400 {@code VALIDATION_FAILED}: Schema-Validierung (Bean Validation, unlesbares JSON, falsche Typen) und
 *       fachliche Validierung ({@link InvalidInputException}).</li>
 *   <li>422 {@code PAP_NOT_AVAILABLE}: kein Programmablaufplan für den Zeitraum.</li>
 *   <li>404 {@code NOT_FOUND}: unbekannte Ressource bzw. keine Rechengrößen für den Monat.</li>
 * </ul>
 * Alle übrigen Spring-MVC-Standardfehler erhalten ebenfalls einen {@code code} (siehe
 * {@link #handleExceptionInternal}). Eingabewerte werden nicht geloggt (NFA-07).
 */
@RestControllerAdvice
public class ProblemDetailsAdvice extends ResponseEntityExceptionHandler {

    public static final String VALIDATION_FAILED = "VALIDATION_FAILED";
    public static final String PAP_NOT_AVAILABLE = "PAP_NOT_AVAILABLE";
    public static final String NOT_FOUND = "NOT_FOUND";
    public static final String INTERNAL_ERROR = "INTERNAL_ERROR";

    static final String TYPE_BASE = "https://steuernator3000.de/problems/";

    private static final Logger LOG = LoggerFactory.getLogger(ProblemDetailsAdvice.class);

    // ---- fachliche Fehler -----------------------------------------------------------------------------

    @ExceptionHandler(InvalidInputException.class)
    public ResponseEntity<ProblemDetail> handleInvalidInput(InvalidInputException ex) {
        List<Map<String, String>> errors = new ArrayList<>();
        for (InvalidInputException.FieldError e : ex.errors()) {
            errors.add(error(e.field(), e.message()));
        }
        return validationProblem("Die Eingabe ist fachlich ungültig.", errors);
    }

    @ExceptionHandler(PapNotAvailableException.class)
    public ResponseEntity<ProblemDetail> handlePapNotAvailable(PapNotAvailableException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.UNPROCESSABLE_ENTITY,
                "Für den Zeitraum " + format(ex) + " ist kein Programmablaufplan (PAP) des BMF hinterlegt"
                        + (ex.papName() == null ? "" : " (benötigt: " + ex.papName() + ")")
                        + ". Es wird bewusst nicht geschätzt.");
        pd.setTitle("Programmablaufplan nicht verfügbar");
        pd.setType(URI.create(TYPE_BASE + "pap-not-available"));
        pd.setProperty("code", PAP_NOT_AVAILABLE);
        return problem(pd);
    }

    @ExceptionHandler(ParametersNotFoundException.class)
    public ResponseEntity<ProblemDetail> handleParametersNotFound(ParametersNotFoundException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
        pd.setTitle("Nicht gefunden");
        pd.setType(URI.create(TYPE_BASE + "not-found"));
        pd.setProperty("code", NOT_FOUND);
        return problem(pd);
    }

    /** Methodenvalidierung über den {@code @Validated}-Proxy der generierten Interfaces (Pfad-/Query-Parameter). */
    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ProblemDetail> handleConstraintViolation(ConstraintViolationException ex) {
        List<Map<String, String>> errors = new ArrayList<>();
        for (ConstraintViolation<?> v : ex.getConstraintViolations()) {
            errors.add(error(lastNode(v.getPropertyPath()), v.getMessage()));
        }
        return validationProblem("Die Eingabe entspricht nicht dem Schema.", errors);
    }

    // ---- Spring-MVC-Standardfehler --------------------------------------------------------------------

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        List<Map<String, String>> errors = new ArrayList<>();
        for (FieldError fe : ex.getBindingResult().getFieldErrors()) {
            errors.add(error(fe.getField(), fe.getDefaultMessage()));
        }
        for (ObjectError ge : ex.getBindingResult().getGlobalErrors()) {
            errors.add(error(ge.getObjectName(), ge.getDefaultMessage()));
        }
        return asObject(validationProblem("Die Eingabe entspricht nicht dem Schema.", errors));
    }

    @Override
    protected ResponseEntity<Object> handleHandlerMethodValidationException(HandlerMethodValidationException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        List<Map<String, String>> errors = new ArrayList<>();
        ex.getParameterValidationResults().forEach(result -> {
            String name = result.getMethodParameter().getParameterName();
            for (MessageSourceResolvable r : result.getResolvableErrors()) {
                errors.add(error(name == null ? "parameter" : name, r.getDefaultMessage()));
            }
        });
        return asObject(validationProblem("Die Eingabe entspricht nicht dem Schema.", errors));
    }

    /**
     * Ergänzt alle von {@link ResponseEntityExceptionHandler} erzeugten Problem Details um {@code code}
     * (z. B. unlesbares JSON, unbekannter Enum-Wert, Typfehler → 400 {@code VALIDATION_FAILED}; unbekannter Pfad
     * → 404 {@code NOT_FOUND}).
     */
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception ex, Object body, HttpHeaders headers,
            HttpStatusCode statusCode, WebRequest request) {
        if (body instanceof ProblemDetail pd && (pd.getProperties() == null || !pd.getProperties().containsKey("code"))) {
            pd.setProperty("code", codeFor(statusCode));
            if (statusCode.value() == HttpStatus.BAD_REQUEST.value()) {
                pd.setType(URI.create(TYPE_BASE + "validation-failed"));
                if (pd.getProperties() == null || !pd.getProperties().containsKey("errors")) {
                    pd.setProperty("errors", List.of());
                }
            }
        }
        return super.handleExceptionInternal(ex, body, headers, statusCode, request);
    }

    /** Unerwartete Fehler: 500 ohne Details (keine Eingabewerte, kein Stacktrace in der Antwort). */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ProblemDetail> handleUnexpected(Exception ex) {
        LOG.error("Unerwarteter Fehler: {}", ex.getClass().getName(), ex);
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR,
                "Interner Fehler bei der Berechnung.");
        pd.setTitle("Interner Fehler");
        pd.setProperty("code", INTERNAL_ERROR);
        return problem(pd);
    }

    // ---- Hilfen ---------------------------------------------------------------------------------------

    private static ResponseEntity<ProblemDetail> validationProblem(String detail, List<Map<String, String>> errors) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, detail);
        pd.setTitle("Ungültige Eingabe");
        pd.setType(URI.create(TYPE_BASE + "validation-failed"));
        pd.setProperty("code", VALIDATION_FAILED);
        pd.setProperty("errors", errors);
        return problem(pd);
    }

    private static ResponseEntity<ProblemDetail> problem(ProblemDetail pd) {
        return ResponseEntity.status(pd.getStatus()).body(pd);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static ResponseEntity<Object> asObject(ResponseEntity<ProblemDetail> e) {
        return (ResponseEntity) e;
    }

    private static Map<String, String> error(String field, String message) {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("field", field);
        m.put("message", message == null ? "ungültig" : message);
        return m;
    }

    private static String lastNode(Path path) {
        String name = null;
        for (Path.Node node : path) {
            name = node.getName();
        }
        return name == null ? path.toString() : name;
    }

    private static String codeFor(HttpStatusCode status) {
        if (status.value() == HttpStatus.BAD_REQUEST.value()) {
            return VALIDATION_FAILED;
        }
        if (status.value() == HttpStatus.NOT_FOUND.value()) {
            return NOT_FOUND;
        }
        return status.is5xxServerError() ? INTERNAL_ERROR : "HTTP_" + status.value();
    }

    private static String format(PapNotAvailableException ex) {
        return ex.period() == null ? "?" : String.format("%02d/%d", ex.period().getMonthValue(), ex.period().getYear());
    }
}
