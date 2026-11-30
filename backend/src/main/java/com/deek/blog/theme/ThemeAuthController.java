package com.deek.blog.theme;

import com.deek.blog.dto.AuthDtos.AuthResp;
import com.deek.blog.dto.AuthDtos.LoginReq;
import com.deek.blog.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;

/**
 * Halo 主题的登录页使用标准的表单 POST，而不是本站前端的 JSON API。
 * 这里把表单登录翻译成现有的 AuthService，并写回 JWT Cookie。
 */
@RestController
public class ThemeAuthController {

    private final AuthService authService;

    public ThemeAuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    public ResponseEntity<Void> login(@RequestParam(name = "username", required = false) String username,
                                      @RequestParam(name = "account", required = false) String account,
                                      @RequestParam(name = "password", required = false) String password,
                                      @RequestParam(name = "plainPassword", required = false) String plainPassword,
                                      @RequestParam(name = "redirect", required = false) String redirect,
                                      HttpServletRequest request, HttpServletResponse response) {
        try {
            String loginAccount = username == null || username.isBlank() ? account : username;
            String actualPassword = password == null || password.isBlank() ? plainPassword : password;
            AuthResp auth = authService.login(new LoginReq(loginAccount, actualPassword == null ? "" : actualPassword));
            ResponseCookie cookie = ResponseCookie.from("blog_token", auth.token())
                    .httpOnly(true)
                    .secure(request.isSecure())
                    .sameSite("Lax")
                    .path("/")
                    .maxAge(Duration.ofHours(24 * 7))
                    .build();
            response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
            return redirect(safeRedirect(redirect));
        } catch (Exception ignored) {
            return redirect("/login?error=invalid-credential");
        }
    }

    private ResponseEntity<Void> redirect(String location) {
        return ResponseEntity.status(302).header(HttpHeaders.LOCATION, location).build();
    }

    private String safeRedirect(String redirect) {
        if (redirect == null || redirect.isBlank()) return "/";
        if (redirect.startsWith("/") && !redirect.startsWith("//")) return redirect;
        return "/";
    }
}
