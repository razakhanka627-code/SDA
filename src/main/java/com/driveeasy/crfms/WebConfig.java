package com.driveeasy.crfms;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** Role based access control + serving uploaded photos from the ./uploads folder. */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    private final UserRepo users;

    public WebConfig(UserRepo users) {
        this.users = users;
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/files/**").addResourceLocations("file:uploads/");
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new HandlerInterceptor() {
            @Override
            public boolean preHandle(HttpServletRequest req, HttpServletResponse res, Object handler) throws Exception {
                String path = req.getRequestURI();
                String need = null;
                boolean loginOnly = path.startsWith("/notifications") || path.equals("/dashboard");
                if (path.startsWith("/customer")) need = "CUSTOMER";
                else if (path.startsWith("/staff")) need = "STAFF";
                else if (path.startsWith("/driver")) need = "DRIVER";
                else if (path.startsWith("/manager")) need = "MANAGER,ADMIN";
                else if (path.startsWith("/admin")) need = "ADMIN";
                if (need == null && !loginOnly) return true;

                HttpSession s = req.getSession();
                Object uid = s.getAttribute("uid");
                AppUser u = uid == null ? null : users.findById((Long) uid).orElse(null);
                if (u == null || !u.active) {
                    s.invalidate();
                    res.sendRedirect("/login");
                    return false;
                }
                if (need != null && !java.util.Arrays.asList(need.split(",")).contains(u.role)) {
                    res.sendError(403, "You do not have access to this page.");
                    return false;
                }
                return true;
            }
        }).addPathPatterns("/**");
    }
}
