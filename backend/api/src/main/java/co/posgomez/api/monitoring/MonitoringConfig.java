package co.posgomez.api.monitoring;

import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/** Request ids in the log and the count of unexpected errors (cloud and station). */
@Configuration
public class MonitoringConfig {

    @Bean
    ErrorLog errorLog(Clock clock) {
        return new ErrorLog(clock);
    }

    @Bean
    FilterRegistrationBean<RequestIdFilter> requestIdFilter() {
        RequestIdFilter filter = new RequestIdFilter();
        FilterRegistrationBean<RequestIdFilter> registration = new FilterRegistrationBean<>(filter);
        registration.setOrder(filter.getOrder());
        return registration;
    }
}
