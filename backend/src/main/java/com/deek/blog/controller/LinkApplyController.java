package com.deek.blog.controller;

import com.deek.blog.dto.AuthDtos.CaptchaResp;
import com.deek.blog.dto.ExtensionDtos.LinkApplyReq;
import com.deek.blog.service.CaptchaService;
import com.deek.blog.service.ExtensionService;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.view.RedirectView;

import java.util.Base64;
import java.util.Map;

/** Mochi 主题的友链申请表单协议：验证码以图片返回，校验码放在短期 cookie。 */
@RestController
@RequestMapping("/links/apply")
public class LinkApplyController {

    private static final String CAPTCHA_COOKIE = "link_apply_captcha";

    private final CaptchaService captchaService;
    private final ExtensionService extensions;

    public LinkApplyController(CaptchaService captchaService, ExtensionService extensions) {
        this.captchaService = captchaService;
        this.extensions = extensions;
    }

    @GetMapping("/captcha")
    public ResponseEntity<byte[]> captcha(HttpServletResponse response) {
        CaptchaResp captcha = captchaService.create();
        Cookie cookie = new Cookie(CAPTCHA_COOKIE, captcha.id());
        cookie.setHttpOnly(true);
        cookie.setPath("/links/apply");
        cookie.setMaxAge(300);
        response.addCookie(cookie);
        String data = captcha.image();
        String base64 = data.substring(data.indexOf(',') + 1);
        byte[] svg = Base64.getDecoder().decode(base64);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("image/svg+xml;charset=UTF-8"))
                .header("Cache-Control", "no-store")
                .body(svg);
    }

    @PostMapping("/submit")
    public RedirectView submit(@RequestParam Map<String, String> form, HttpServletRequest request,
                               HttpServletResponse response) {
        String captchaId = cookie(request, CAPTCHA_COOKIE);
        try {
            extensions.applyLink(new LinkApplyReq(form.get("displayName"), form.get("url"),
                    form.get("logo"), form.get("description"), form.get("email"),
                    form.get("backlink"), form.get("feedUrls"), captchaId, form.get("captchaCode")));
            return redirect("/links/apply?applied=success");
        } catch (Exception e) {
            String message = e.getMessage() == null ? "提交失败" : e.getMessage();
            String field = message.contains("验证码") ? "captchaCode" : "";
            return redirect("/links/apply?applied=error&field=" + field + "&message="
                    + java.net.URLEncoder.encode(message, java.nio.charset.StandardCharsets.UTF_8));
        } finally {
            Cookie cookie = new Cookie(CAPTCHA_COOKIE, "");
            cookie.setPath("/links/apply");
            cookie.setMaxAge(0);
            response.addCookie(cookie);
        }
    }

    private String cookie(HttpServletRequest request, String name) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) return null;
        for (Cookie cookie : cookies) {
            if (name.equals(cookie.getName())) return cookie.getValue();
        }
        return null;
    }

    private RedirectView redirect(String url) {
        RedirectView view = new RedirectView(url);
        view.setExposeModelAttributes(false);
        return view;
    }
}
