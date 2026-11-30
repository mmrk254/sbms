package com.sbms.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import com.sbms.service.TenantOwnershipService;
import com.sbms.service.MpesaService;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Enforces the business and employee scope carried by SBMS access tokens. */
public class BusinessScopeFilter extends OncePerRequestFilter {
    private static final Pattern BUSINESS_PATH = Pattern.compile("(?:^|/)business/(\\d+)(?:/|$)");
    private static final Pattern SALES_BUSINESS_PATH = Pattern.compile("^/api/sales/(\\d+)(?:/.*)?$");
    private static final Pattern EMPLOYEE_PATH = Pattern.compile("(?:^|/)employee/(\\d+)(?:/|$)");
    private final TenantOwnershipService ownershipService;
    private final MpesaService mpesaService;

    public BusinessScopeFilter(TenantOwnershipService ownershipService, MpesaService mpesaService) {
        this.ownershipService = ownershipService;
        this.mpesaService = mpesaService;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String path = request.getRequestURI().substring(request.getContextPath().length());
        if ("/payments/mpesa/stk-status".equals(path)
                && !(org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication()
                instanceof JwtAuthenticationToken)) {
            if (!mpesaService.isOrderCheckout(request.getParameter("checkoutRequestId"))) {
                response.sendError(HttpServletResponse.SC_FORBIDDEN, "Checkout request is not available");
                return;
            }
            chain.doFilter(request, response);
            return;
        }
        if (isPublicRoute(request)) {
            chain.doFilter(request, response);
            return;
        }

        if (!(org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication()
                instanceof JwtAuthenticationToken)) {
            chain.doFilter(request, response);
            return;
        }

        Jwt jwt = ((JwtAuthenticationToken) org.springframework.security.core.context.SecurityContextHolder
                .getContext().getAuthentication()).getToken();
        Long tokenBusinessId = asLong(jwt.getClaims().get("businessId"));
        Long actorId = asLong(jwt.getClaims().get("actorId"));
        String role = jwt.getClaimAsString("role");
        if (tokenBusinessId == null || !("OWNER".equals(role) || "SUBSHOP".equals(role))
                || !businessIdsMatch(request, path, tokenBusinessId)
                || !mpesaStatusMatches(request, path, tokenBusinessId)
                || !directResourceMatches(path, request.getMethod(), tokenBusinessId)
                || ("SUBSHOP".equals(role) && !isAllowedSubshopRequest(request, path, actorId))) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN, "Access is outside this SBMS session");
            return;
        }
        chain.doFilter(request, response);
    }

    private boolean mpesaStatusMatches(HttpServletRequest request, String path, Long tokenBusinessId) {
        if (!"/payments/mpesa/stk-status".equals(path)) return true;
        return mpesaService.checkoutBelongsToBusiness(request.getParameter("checkoutRequestId"), tokenBusinessId);
    }

    private boolean directResourceMatches(String path, String method, Long tokenBusinessId) {
        if (!ownershipService.isDirectResourcePath(path, method)) return true;
        return ownershipService.resolveBusinessId(path, method, tokenBusinessId)
                .filter(tokenBusinessId::equals)
                .isPresent();
    }

    private boolean businessIdsMatch(HttpServletRequest request, String path, Long tokenBusinessId) {
        String queryBusinessId = request.getParameter("businessId");
        if (queryBusinessId != null && !queryBusinessId.isBlank()
                && !tokenBusinessId.equals(asLong(queryBusinessId))) return false;

        Matcher businessMatcher = BUSINESS_PATH.matcher(path);
        while (businessMatcher.find()) {
            if (!tokenBusinessId.equals(asLong(businessMatcher.group(1)))) return false;
        }

        if ("GET".equalsIgnoreCase(request.getMethod())) {
            Matcher salesMatcher = SALES_BUSINESS_PATH.matcher(path);
            if (salesMatcher.matches() && !tokenBusinessId.equals(asLong(salesMatcher.group(1)))) return false;
        }
        return true;
    }

    private boolean isAllowedSubshopRequest(HttpServletRequest request, String path, Long actorId) {
        if (actorId == null) return false;
        String method = request.getMethod();
        if (path.matches("^/api/products/business/\\d+$") && "GET".equals(method)) return true;
        if (path.matches("^/api/products/\\d+/business/\\d+$") && "GET".equals(method)) return true;
        if (path.matches("^/api/products/business/\\d+/(?:low-stock|low-stock-count|categories|category/[^/]+)$")
                && "GET".equals(method)) return false;
        if (path.startsWith("/api/sales/")) {
            String employeeId = request.getParameter("employeeId");
            boolean employeeSalesRoute = path.matches("^/api/sales/\\d+(?:/today)?$");
            return employeeSalesRoute && "GET".equals(method) && actorId.equals(asLong(employeeId));
        }
        // These controller methods compare both body businessId and actor employeeId with the token.
        if (("/api/sales".equals(path) || "/api/messages".equals(path)
                || "/api/commissions/withdrawals".equals(path)) && "POST".equals(method)) return true;
        if (path.startsWith("/api/messages/")) {
            if ("/api/messages/upload".equals(path) && "POST".equals(method)) {
                return actorId.equals(asLong(request.getParameter("employeeId")));
            }
            Matcher employeeMatcher = EMPLOYEE_PATH.matcher(path);
            boolean employeeMatches = employeeMatcher.find() && actorId.equals(asLong(employeeMatcher.group(1)));
            boolean markEmployeeRead = path.matches("^/api/messages/business/\\d+/employee/\\d+/read-all$");
            return employeeMatches && ("GET".equals(method) || ("PUT".equals(method) && markEmployeeRead));
        }
        if (path.startsWith("/api/commissions/business/")) {
            Matcher employeeMatcher = EMPLOYEE_PATH.matcher(path);
            boolean employeeMatches = employeeMatcher.find() && actorId.equals(asLong(employeeMatcher.group(1)));
            return employeeMatches && "GET".equals(method);
        }
        return false;
    }

    private boolean isPublicRoute(HttpServletRequest request) {
        String path = request.getRequestURI().substring(request.getContextPath().length());
        if ("/order".equals(path) || "/shop".equals(path) || path.startsWith("/api/public/")) return true;
        if ("/api/auth/register".equals(path) || "/api/auth/login".equals(path)
                || "/api/auth/google".equals(path) || "/api/auth/google/register".equals(path)
                || "/api/auth/health".equals(path)
                || "/api/subshops/login".equals(path) || "/api/orders".equals(path)
                || "/api/orders/track".equals(path) || "/payments/mpesa/callback".equals(path)
                || "/payments/mpesa/stk-push".equals(path)) return true;
        return path.matches("^/api/orders/\\d+/customer/confirm-received$")
                || path.matches("^/api/orders/\\d+/feedback$");
    }

    private Long asLong(Object value) {
        if (value == null) return null;
        try { return Long.valueOf(String.valueOf(value)); }
        catch (NumberFormatException ignored) { return null; }
    }
}
