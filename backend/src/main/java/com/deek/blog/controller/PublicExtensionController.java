package com.deek.blog.controller;

import com.deek.blog.common.ApiResponse;
import com.deek.blog.dto.ExtensionDtos.LinkView;
import com.deek.blog.dto.ExtensionDtos.MessageReq;
import com.deek.blog.dto.ExtensionDtos.MessageView;
import com.deek.blog.dto.ExtensionDtos.MomentView;
import com.deek.blog.dto.ExtensionDtos.PageView;
import com.deek.blog.dto.ExtensionDtos.PhotoView;
import com.deek.blog.dto.PostDtos.PageResp;
import com.deek.blog.service.ExtensionService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/extensions")
public class PublicExtensionController {

    private final ExtensionService extensions;

    public PublicExtensionController(ExtensionService extensions) {
        this.extensions = extensions;
    }

    @GetMapping("/moments")
    public ApiResponse<PageResp<MomentView>> moments(@RequestParam(defaultValue = "1") int page,
                                                     @RequestParam(defaultValue = "10") int size) {
        return ApiResponse.ok(extensions.moments(page, size, false));
    }

    @GetMapping("/photos")
    public ApiResponse<PageResp<PhotoView>> photos(@RequestParam(defaultValue = "1") int page,
                                                   @RequestParam(defaultValue = "40") int size,
                                                   @RequestParam(required = false) String group) {
        return ApiResponse.ok(extensions.photos(page, size, group));
    }

    @GetMapping("/links")
    public ApiResponse<List<LinkView>> links() {
        return ApiResponse.ok(extensions.links(false));
    }

    @GetMapping("/pages")
    public ApiResponse<PageResp<PageView>> pages(@RequestParam(defaultValue = "1") int page,
                                                 @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(extensions.pages(page, size, false));
    }

    @GetMapping("/messages")
    public ApiResponse<PageResp<MessageView>> messages(@RequestParam(defaultValue = "1") int page,
                                                       @RequestParam(defaultValue = "10") int size) {
        return ApiResponse.ok(extensions.messages(page, size, false));
    }

    @PostMapping("/messages")
    public ApiResponse<MessageView> createMessage(@RequestBody MessageReq req) {
        return ApiResponse.ok(extensions.addMessage(req));
    }
}
