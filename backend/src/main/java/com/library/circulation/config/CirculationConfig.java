package com.library.circulation.config;

import com.library.circulation.gateway.DefaultLoanRules;
import com.library.circulation.gateway.FineGateway;
import com.library.circulation.gateway.LoanRules;
import com.library.circulation.gateway.ReservationGateway;
import com.library.circulation.gateway.StubFineGateway;
import com.library.circulation.gateway.StubReservationGateway;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class CirculationConfig {

    @Bean
    @ConditionalOnMissingBean(LoanRules.class)
    public LoanRules defaultLoanRules() {
        return new DefaultLoanRules();
    }

    @Bean
    @ConditionalOnMissingBean(ReservationGateway.class)
    public ReservationGateway stubReservationGateway() {
        return new StubReservationGateway();
    }

    @Bean
    @ConditionalOnMissingBean(FineGateway.class)
    public FineGateway stubFineGateway() {
        return new StubFineGateway();
    }
}
