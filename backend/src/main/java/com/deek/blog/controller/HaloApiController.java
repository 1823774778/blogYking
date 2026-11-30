package com.deek.blog.controller;

import com.deek.blog.entity.Comment;
import com.deek.blog.entity.GuestMessage;
import com.deek.blog.entity.Moment;
import com.deek.blog.entity.Photo;
import com.deek.blog.entity.Post;
import com.deek.blog.entity.SinglePage;
import com.deek.blog.entity.User;
import com.deek.blog.repository.CommentRepository;
import com.deek.blog.repository.GuestMessageRepository;
import com.deek.blog.repository.MomentRepository;
import com.deek.blog.repository.PhotoRepository;
import com.deek.blog.repository.PostRepository;
import com.deek.blog.repository.SinglePageRepository;
import com.deek.blog.repository.UserRepository;
import com.deek.blog.security.SecurityUtils;
import com.deek.blog.service.ExtensionService;
import com.deek.blog.service.PostService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Mochi 等 Halo 主题直接调用的最小只读/互动兼容层。
 * 仅覆盖主题实际请求的 content、comment、commentnext、photo、upvote、uc 接口。
 */
@RestController
@RequestMapping("/apis")
public class HaloApiController {

    private static final DateTimeFormatter ISO = DateTimeFormatter.ISO_LOCAL_DATE_TIME;

    private final PostRepository postRepository;
    private final SinglePageRepository pageRepository;
    private final CommentRepository commentRepository;
    private final GuestMessageRepository messageRepository;
    private final PhotoRepository photoRepository;
    private final MomentRepository momentRepository;
    private final UserRepository userRepository;
    private final ExtensionService extensions;

    public HaloApiController(PostRepository postRepository, SinglePageRepository pageRepository,
                             CommentRepository commentRepository, GuestMessageRepository messageRepository,
                             PhotoRepository photoRepository, MomentRepository momentRepository,
                             UserRepository userRepository, ExtensionService extensions) {
        this.postRepository = postRepository;
        this.pageRepository = pageRepository;
        this.commentRepository = commentRepository;
        this.messageRepository = messageRepository;
        this.photoRepository = photoRepository;
        this.momentRepository = momentRepository;
        this.userRepository = userRepository;
        this.extensions = extensions;
    }

    @GetMapping("/api.content.halo.run/v1alpha1/posts")
    public Map<String, Object> posts(@RequestParam(defaultValue = "1") int page,
                                     @RequestParam(defaultValue = "20") int size,
                                     @RequestParam(required = false) String keyword) {
        int p = Math.max(1, page);
        int s = Math.min(100, Math.max(1, size));
        Page<Post> result = postRepository.findAllByStatus("PUBLISHED",
                PageRequest.of(p - 1, s, Sort.by(Sort.Order.desc("createdAt"))));
        List<Map<String, Object>> items = result.getContent().stream().map(this::postMap).toList();
        if (keyword != null && !keyword.isBlank()) {
            String kw = keyword.trim().toLowerCase();
            items = items.stream().filter(item -> String.valueOf(item.get("spec")).toLowerCase().contains(kw)).toList();
        }
        return page(items, result.getTotalElements(), p, s);
    }

    @GetMapping("/api.content.halo.run/v1alpha1/singlepages")
    public Map<String, Object> singlePages(@RequestParam(defaultValue = "1") int page,
                                           @RequestParam(defaultValue = "20") int size) {
        int p = Math.max(1, page);
        int s = Math.min(100, Math.max(1, size));
        List<SinglePage> all = pageRepository.findByStatusOrderByCreatedAtDesc("PUBLISHED");
        int from = Math.min(all.size(), (p - 1) * s);
        int to = Math.min(all.size(), from + s);
        return page(all.subList(from, to).stream().map(this::pageMap).toList(), all.size(), p, s);
    }

    @GetMapping("/api.halo.run/v1alpha1/comments")
    public Map<String, Object> comments(@RequestParam(required = false) String name,
                                        @RequestParam(defaultValue = "1") int page,
                                        @RequestParam(defaultValue = "20") int size) {
        Long postId = parseId(name);
        List<Comment> comments = postId == null ? List.of()
                : commentRepository.findByPostIdAndStatusOrderByCreatedAtAsc(postId, "VISIBLE");
        List<Map<String, Object>> items = comments.stream().map(this::commentMap).toList();
        int p = Math.max(1, page);
        int s = Math.min(100, Math.max(1, size));
        int from = Math.min(items.size(), (p - 1) * s);
        int to = Math.min(items.size(), from + s);
        return page(items.subList(from, to), items.size(), p, s);
    }

    @GetMapping("/api.commentnext.xhhao.com/v1alpha1/comments")
    public Map<String, Object> commentNext(@RequestParam(defaultValue = "1") int page,
                                           @RequestParam(defaultValue = "20") int size,
                                           @RequestParam(required = false) String name) {
        int p = Math.max(1, page);
        int s = Math.min(100, Math.max(1, size));
        Page<GuestMessage> result = messageRepository.findByStatusOrderByPinnedDescCreatedAtDesc("VISIBLE",
                PageRequest.of(p - 1, s, Sort.by(Sort.Order.desc("pinned"), Sort.Order.desc("createdAt"))));
        Map<String, Object> body = page(result.getContent().stream().map(this::messageMap).toList(),
                result.getTotalElements(), p, s);
        body.put("pinnedItems", result.getContent().stream().filter(GuestMessage::isPinned)
                .map(this::messageMap).toList());
        body.put("name", name == null ? "" : name);
        return body;
    }

    @PostMapping("/api.commentnext.xhhao.com/v1alpha1/comments")
    public Map<String, Object> createCommentNext(@RequestBody Map<String, Object> body) {
        String raw = firstText(body, "raw", "content");
        if (raw == null || raw.isBlank()) throw new com.deek.blog.common.BizException("留言内容不能为空");
        String ownerName = "访客";
        Object owner = body.get("owner");
        if (owner instanceof Map<?, ?> ownerMap && ownerMap.get("displayName") != null) {
            ownerName = String.valueOf(ownerMap.get("displayName"));
        }
        GuestMessage message = new GuestMessage();
        message.setContent(raw.length() > 1000 ? raw.substring(0, 1000) : raw);
        message.setAuthorName(ownerName);
        message.setStatus("VISIBLE");
        messageRepository.save(message);
        return messageMap(message);
    }

    @PostMapping("/api.halo.run/v1alpha1/trackers/upvote")
    public Map<String, Object> upvote(@RequestBody Map<String, Object> body) {
        String plural = body.get("plural") == null ? "" : String.valueOf(body.get("plural"));
        Long id = parseId(body.get("name") == null ? null : String.valueOf(body.get("name")));
        if (id != null && plural.contains("post")) {
            postRepository.findById(id).ifPresent(post -> {
                post.setLikeCount(post.getLikeCount() + 1);
                postRepository.save(post);
            });
        } else if (id != null && plural.contains("moment")) {
            momentRepository.findById(id).ifPresent(moment -> {
                moment.setLikeCount(moment.getLikeCount() + 1);
                momentRepository.save(moment);
            });
        }
        return Map.of("code", 0, "message", "ok");
    }

    @GetMapping("/api.photo.halo.run/v1alpha1/photos")
    public Map<String, Object> photos(@RequestParam(defaultValue = "1") int page,
                                      @RequestParam(defaultValue = "40") int size,
                                      @RequestParam(required = false) String tag) {
        int p = Math.max(1, page);
        int s = Math.min(100, Math.max(1, size));
        List<Photo> all = tag == null || tag.isBlank()
                ? photoRepository.findAllByOrderBySortAscCreatedAtDesc()
                : photoRepository.findByGroupNameOrderBySortAscCreatedAtDesc(tag);
        int from = Math.min(all.size(), (p - 1) * s);
        int to = Math.min(all.size(), from + s);
        return page(all.subList(from, to).stream().map(this::photoMap).toList(), all.size(), p, s);
    }

    @GetMapping("/uc.api.halo.run/v1alpha1/users/-")
    public ResponseEntity<Map<String, Object>> currentUser() {
        Long id = SecurityUtils.currentUserId();
        if (id == null) return ResponseEntity.status(401).body(Map.of("message", "请先登录"));
        User user = userRepository.findById(id).orElse(null);
        if (user == null) return ResponseEntity.status(401).body(Map.of("message", "请先登录"));
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("metadata", Map.of("name", String.valueOf(user.getId())));
        body.put("spec", Map.of("displayName", PostService.displayName(user),
                "avatar", user.getAvatar() == null ? "" : user.getAvatar(),
                "email", user.getEmail() == null ? "" : user.getEmail()));
        body.put("status", Map.of("role", SecurityUtils.isAdmin() ? "admin" : "user"));
        // 主题账号菜单用它判断是否展示后台入口；只有管理员拿到 super-role。
        if (SecurityUtils.isAdmin()) {
            body.put("roles", List.of(Map.of("metadata", Map.of("name", "super-role"))));
        }
        return ResponseEntity.ok(body);
    }

    private Map<String, Object> postMap(Post post) {
        List<Map<String, Object>> categories = new ArrayList<>();
        String category = post.getCategory();
        if (category != null && !category.isBlank()) {
            for (String name : category.split(",")) {
                if (!name.isBlank()) {
                    categories.add(Map.of("metadata", Map.of("name", name.trim()),
                            "spec", Map.of("displayName", name.trim())));
                }
            }
        }
        Map<String, Object> spec = new LinkedHashMap<>();
        spec.put("title", post.getTitle());
        spec.put("slug", post.getSlug());
        spec.put("publishTime", iso(post.getCreatedAt()));
        spec.put("visible", "PUBLIC");
        spec.put("allowComment", post.isAllowComment());
        spec.put("excerpt", Map.of("autoGenerate", false, "raw", post.getSummary() == null ? "" : post.getSummary()));
        spec.put("categories", categories);
        Map<String, Object> status = new LinkedHashMap<>();
        status.put("permalink", "/post/" + post.getId());
        status.put("hideFromList", false);
        status.put("excerpt", post.getSummary() == null ? "" : post.getSummary());
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("metadata", Map.of("name", "post-" + post.getId(), "creationTimestamp", iso(post.getCreatedAt())));
        item.put("spec", spec);
        item.put("status", status);
        item.put("stats", Map.of("visit", post.getViews(), "comment", post.getCommentCount(),
                "upvote", post.getLikeCount()));
        item.put("categories", categories);
        item.put("owner", Map.of("displayName", post.getAuthorName() == null ? "站长" : post.getAuthorName(),
                "avatar", post.getAuthorAvatar() == null ? "" : post.getAuthorAvatar()));
        return item;
    }

    private Map<String, Object> pageMap(SinglePage page) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("metadata", Map.of("name", "page-" + page.getId(), "creationTimestamp", iso(page.getCreatedAt())));
        item.put("spec", Map.of("title", page.getTitle(), "slug", page.getSlug(), "template", page.getTemplate(),
                "allowComment", page.isAllowComment(), "publishTime", iso(page.getCreatedAt()),
                "content", page.getContent() == null ? "" : page.getContent()));
        item.put("status", Map.of("permalink", "/pages/" + page.getSlug(), "excerpt",
                page.getSummary() == null ? "" : page.getSummary()));
        return item;
    }

    private Map<String, Object> commentMap(Comment comment) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("metadata", Map.of("name", "comment-" + comment.getId(),
                "creationTimestamp", iso(comment.getCreatedAt())));
        item.put("spec", Map.of("raw", comment.getContent(), "content", comment.getContent(),
                "creationTime", iso(comment.getCreatedAt()), "approved", true, "top", false,
                "subjectRef", Map.of("group", "content.halo.run", "version", "v1alpha1",
                        "kind", "Post", "name", "post-" + comment.getPostId())));
        item.put("owner", Map.of("displayName", comment.getNickname() == null ? "访客" : comment.getNickname(),
                "avatar", comment.getAvatar() == null ? "" : comment.getAvatar(), "role", "user"));
        return item;
    }

    private Map<String, Object> messageMap(GuestMessage message) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("metadata", Map.of("name", "message-" + message.getId(),
                "creationTimestamp", iso(message.getCreatedAt())));
        item.put("spec", Map.of("raw", message.getContent(), "content", message.getContent(),
                "creationTime", iso(message.getCreatedAt()), "approved", true, "top", message.isPinned(),
                "priority", 0, "subjectRef", Map.of("group", "content.halo.run", "version", "v1alpha1",
                        "kind", "SinglePage", "name", "page-2")));
        item.put("owner", Map.of("displayName", message.getAuthorName() == null ? "访客" : message.getAuthorName(),
                "avatar", message.getAvatar() == null ? "" : message.getAvatar(), "role", "user"));
        return item;
    }

    private Map<String, Object> photoMap(Photo photo) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("metadata", Map.of("name", "photo-" + photo.getId(), "creationTimestamp", iso(photo.getCreatedAt())));
        item.put("spec", Map.of("displayName", photo.getTitle(), "description",
                photo.getDescription() == null ? "" : photo.getDescription(), "url", photo.getUrl(),
                "cover", photo.getCover() == null ? photo.getUrl() : photo.getCover(),
                "tag", photo.getGroupName() == null ? "" : photo.getGroupName()));
        return item;
    }

    private Map<String, Object> page(List<Map<String, Object>> items, long total, int page, int size) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("items", items);
        body.put("total", total);
        body.put("page", page);
        body.put("size", size);
        body.put("hasNext", (long) page * size < total);
        body.put("hasPrevious", page > 1);
        body.put("totalPages", (int) Math.ceil(total / (double) size));
        return body;
    }

    private String firstText(Map<String, Object> body, String... keys) {
        for (String key : keys) {
            Object value = body.get(key);
            if (value != null) return String.valueOf(value);
        }
        return null;
    }

    private Long parseId(Object value) {
        if (value == null) return null;
        String text = String.valueOf(value).replaceAll("^[a-zA-Z]+-", "");
        try {
            return Long.parseLong(text);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private String iso(LocalDateTime time) {
        return time == null ? "" : time.format(ISO);
    }
}
