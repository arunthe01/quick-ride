package com.quickride.common.config;

import com.newrelic.api.agent.NewRelic;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Adds QuickRide-specific attributes to New Relic transactions for easier
 * filtering and bottleneck analysis in APM dashboards.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
@RequiredArgsConstructor
public class NewRelicRequestFilter extends OncePerRequestFilter {

    @Value("${quickride.region:us-east-1}")
    private String region;

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {
        try {
            NewRelic.addCustomParameter("quickride.region", region);
            NewRelic.addCustomParameter("quickride.http.method", request.getMethod());
            NewRelic.addCustomParameter("quickride.http.path", request.getRequestURI());
        } catch (Exception ignored) {
            // no-op when agent is not attached (local dev / tests)
        }
        filterChain.doFilter(request, response);
    }
}
