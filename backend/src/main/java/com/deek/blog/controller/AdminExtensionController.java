package com.deek.blog.controller;

import com.deek.blog.common.ApiResponse;
import com.deek.blog.dto.ExtensionDtos.CategoryReq;
import com.deek.blog.dto.ExtensionDtos.CategoryView;
import com.deek.blog.dto.ExtensionDtos.LinkReq;
import com.deek.blog.dto.ExtensionDtos.LinkView;
import com.deek.blog.dto.ExtensionDtos.MessageReq;
import com.deek.blog.dto.ExtensionDtos.MessageView;
import com.deek.blog.dto.ExtensionDtos.MomentReq;
import com.deek.blog.dto.ExtensionDtos.MomentView;
import com.deek.blog.dto.ExtensionDtos.PageReq;
import com.deek.blog.dto.ExtensionDtos.PageView;
import com.deek.blog.dto.ExtensionDtos.PhotoReq;
import com.deek.blog.dto.ExtensionDtos.PhotoView;
import com.deek.blog.dto.PostDtos.PageResp;
import com.deek.blog.service.ExtensionService;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/admin/extensions")
public class AdminExtensionController {

    private final ExtensionService extensions;

    public AdminExtensionController(ExtensionService extensions) {
        this.extensions = extensions;
    }

    @GetMapping("/moments")
    public ApiResponse<PageResp<MomentView>> moments(@RequestParam(defaultValue = "1") int page,
                                                     @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(extensions.moments(page, size, true));
    }

    @PostMapping("/moments")
    public ApiResponse<MomentView> createMoment(@RequestBody MomentReq req) {
        return ApiResponse.ok(extensions.saveMoment(null, req));
    }

    @PutMapping("/moments/{id}")
    public ApiResponse<MomentView> updateMoment(@PathVariable Long id, @RequestBody MomentReq req) {
        return ApiResponse.ok(extensions.saveMoment(id, req));
    }

    @DeleteMapping("/moments/{id}")
    public ApiResponse<Void> deleteMoment(@PathVariable Long id) {
        extensions.deleteMoment(id);
        return ApiResponse.ok();
    }

    @GetMapping("/photos")
    public ApiResponse<PageResp<PhotoView>> photos(@RequestParam(defaultValue = "1") int page,
                                                   @RequestParam(defaultValue = "40") int size,
                                                   @RequestParam(required = false) String group) {
        return ApiResponse.ok(extensions.photos(page, size, group));
    }

    @GetMapping("/photos/groups")
    public ApiResponse<List<String>> photoGroups() {
        return ApiResponse.ok(extensions.photoGroups());
    }

    @PostMapping("/photos")
    public ApiResponse<PhotoView> createPhoto(@RequestBody PhotoReq req) {
        return ApiResponse.ok(extensions.savePhoto(null, req));
    }

    @PutMapping("/photos/{id}")
    public ApiResponse<PhotoView> updatePhoto(@PathVariable Long id, @RequestBody PhotoReq req) {
        return ApiResponse.ok(extensions.savePhoto(id, req));
    }

    @DeleteMapping("/photos/{id}")
    public ApiResponse<Void> deletePhoto(@PathVariable Long id) {
        extensions.deletePhoto(id);
        return ApiResponse.ok();
    }

    @GetMapping("/links")
    public ApiResponse<List<LinkView>> links(@RequestParam(defaultValue = "false") boolean pending) {
        List<LinkView> all = extensions.links(true);
        return ApiResponse.ok(pending ? all.stream().filter(l -> "PENDING".equals(l.status())).toList() : all);
    }

    @PostMapping("/links")
    public ApiResponse<LinkView> createLink(@RequestBody LinkReq req) {
        return ApiResponse.ok(extensions.saveLink(null, req, true));
    }

    @PutMapping("/links/{id}")
    public ApiResponse<LinkView> updateLink(@PathVariable Long id, @RequestBody LinkReq req) {
        return ApiResponse.ok(extensions.saveLink(id, req, true));
    }

    @PostMapping("/links/{id}/status")
    public ApiResponse<LinkView> linkStatus(@PathVariable Long id, @RequestParam String status) {
        return ApiResponse.ok(extensions.moderateLink(id, status));
    }

    @DeleteMapping("/links/{id}")
    public ApiResponse<Void> deleteLink(@PathVariable Long id) {
        extensions.deleteLink(id);
        return ApiResponse.ok();
    }

    @GetMapping("/pages")
    public ApiResponse<PageResp<PageView>> pages(@RequestParam(defaultValue = "1") int page,
                                                 @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(extensions.pages(page, size, true));
    }

    @PostMapping("/pages")
    public ApiResponse<PageView> createPage(@RequestBody PageReq req) {
        return ApiResponse.ok(extensions.savePage(null, req));
    }

    @PutMapping("/pages/{id}")
    public ApiResponse<PageView> updatePage(@PathVariable Long id, @RequestBody PageReq req) {
        return ApiResponse.ok(extensions.savePage(id, req));
    }

    @DeleteMapping("/pages/{id}")
    public ApiResponse<Void> deletePage(@PathVariable Long id) {
        extensions.deletePage(id);
        return ApiResponse.ok();
    }

    @GetMapping("/categories")
    public ApiResponse<List<CategoryView>> categories() {
        return ApiResponse.ok(extensions.categoriesTree());
    }

    @PostMapping("/categories")
    public ApiResponse<CategoryView> createCategory(@RequestBody CategoryReq req) {
        return ApiResponse.ok(extensions.saveCategory(null, req));
    }

    @PutMapping("/categories/{id}")
    public ApiResponse<CategoryView> updateCategory(@PathVariable Long id, @RequestBody CategoryReq req) {
        return ApiResponse.ok(extensions.saveCategory(id, req));
    }

    @DeleteMapping("/categories/{id}")
    public ApiResponse<Void> deleteCategory(@PathVariable Long id) {
        extensions.deleteCategory(id);
        return ApiResponse.ok();
    }

    @GetMapping("/messages")
    public ApiResponse<PageResp<MessageView>> messages(@RequestParam(defaultValue = "1") int page,
                                                       @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(extensions.messages(page, size, true));
    }

    @PostMapping("/messages")
    public ApiResponse<MessageView> createMessage(@RequestBody MessageReq req) {
        return ApiResponse.ok(extensions.addMessage(req));
    }

    @PostMapping("/messages/{id}/status")
    public ApiResponse<Void> messageStatus(@PathVariable Long id, @RequestParam String status) {
        extensions.moderateMessage(id, status);
        return ApiResponse.ok();
    }

    @DeleteMapping("/messages/{id}")
    public ApiResponse<Void> deleteMessage(@PathVariable Long id) {
        extensions.deleteMessage(id);
        return ApiResponse.ok();
    }
}
