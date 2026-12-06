package de.steuernator.api.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import de.steuernator.payroll.NetSalaryCalculator;
import de.steuernator.payroll.parameters.HardcodedParameterRepository;
import de.steuernator.payroll.parameters.ParameterRepository;
import de.steuernator.taxengine.LohnsteuerEngine;

/**
 * Fachliche Beans aus {@code tax-engine} und {@code payroll-core}. Alle sind zustandslos/unveränderlich und
 * threadsicher. Für die spätere Supabase-Anbindung wird nur die {@link ParameterRepository}-Bean ersetzt
 * (siehe {@code docs/architecture/supabase-migration.md}).
 */
@Configuration(proxyBeanMethods = false)
public class CoreConfiguration {

    @Bean
    public LohnsteuerEngine lohnsteuerEngine() {
        return new LohnsteuerEngine();
    }

    @Bean
    public ParameterRepository parameterRepository() {
        return new HardcodedParameterRepository();
    }

    @Bean
    public NetSalaryCalculator netSalaryCalculator(LohnsteuerEngine engine, ParameterRepository parameterRepository) {
        return new NetSalaryCalculator(engine, parameterRepository);
    }
}
