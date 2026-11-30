package com.deek.blog.service;

import com.deek.blog.common.BizException;
import com.deek.blog.dto.ExtensionDtos.CategoryReq;
import com.deek.blog.dto.ExtensionDtos.CategoryView;
import com.deek.blog.dto.ExtensionDtos.LinkApplyReq;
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
import com.deek.blog.entity.Category;
import com.deek.blog.entity.FriendLink;
import com.deek.blog.entity.GuestMessage;
import com.deek.blog.entity.Moment;
import com.deek.blog.entity.Photo;
import com.deek.blog.entity.Post;
import com.deek.blog.entity.SinglePage;
import com.deek.blog.repository.CategoryRepository;
import com.deek.blog.repository.FriendLinkRepository;
import com.deek.blog.repository.GuestMessageRepository;
import com.deek.blog.repository.MomentRepository;
import com.deek.blog.repository.PhotoRepository;
import com.deek.blog.repository.PostRepository;
import com.deek.blog.repository.SinglePageRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Service
public class ExtensionService {

    private final MomentRepository momentRepository;
    private final PhotoRepository photoRepository;
    private final FriendLinkRepository linkRepository;
    private final SinglePageRepository pageRepository;
    private final CategoryRepository categoryRepository;
    private final GuestMessageRepository messageRepository;
    private final PostRepository postRepository;
    private final CaptchaService captchaService;
    private final ObjectMapper objectMapper;

    public ExtensionService(MomentRepository momentRepository, PhotoRepository photoRepository,
                            FriendLinkRepository linkRepository, SinglePageRepository pageRepository,
                            CategoryRepository categoryRepository, GuestMessageRepository messageRepository,
                            PostRepository postRepository, CaptchaService captchaService,
                            ObjectMapper objectMapper) {
        this.momentRepository = momentRepository;
        this.photoRepository = photoRepository;
        this.linkRepository = linkRepository;
        this.pageRepository = pageRepository;
        this.categoryRepository = categoryRepository;
        this.messageRepository = messageRepository;
        this.postRepository = postRepository;
        this.captchaService = captchaService;
        this.objectMapper = objectMapper;
    }

    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void seedDefaults() {
        ensureCategories();
        if (pageRepository.count() == 0) {
            createSeedPage("home", "个人主页", "page_home.html",
                    "这是 Mochi 主题的个人主页。可在后台「扩展内容 → 独立页」中编辑标题、正文和模板。");
            createSeedPage("message", "留言板", "page_message.html",
                    "欢迎在这里留下想说的话。留言会公开显示，可在后台审核或删除。");
        }
    }

    private void createSeedPage(String slug, String title, String template, String content) {
        SinglePage page = new SinglePage();
        page.setTitle(title);
        page.setSlug(slug);
        page.setTemplate(template);
        page.setSummary(content);
        page.setContent(content);
        page.setStatus("PUBLISHED");
        pageRepository.save(page);
    }

    // ---------- moments ----------

    public PageResp<MomentView> moments(int page, int size, boolean admin) {
        Pageable pageable = PageRequest.of(Math.max(0, page - 1), clamp(size, 50),
                Sort.by(Sort.Order.desc("pinned"), Sort.Order.desc("createdAt")));
        Page<Moment> result = admin
                ? momentRepository.findAllByOrderByPinnedDescCreatedAtDesc(pageable)
                : momentRepository.findByVisibleTrueOrderByPinnedDescCreatedAtDesc(pageable);
        return new PageResp<>(result.getContent().stream().map(this::momentView).toList(),
                result.getTotalElements(), Math.max(1, page), clamp(size, 50));
    }

    @Transactional
    public MomentView saveMoment(Long id, MomentReq req) {
        if (req == null || blank(req.content())) throw new BizException("瞬间内容不能为空");
        Moment moment = id == null ? new Moment() : momentRepository.findById(id)
                .orElseThrow(() -> BizException.notFound("瞬间不存在"));
        moment.setContent(req.content().trim());
        moment.setMediaJson(normalizeMedia(req.mediaJson()));
        moment.setTags(trim(req.tags(), 256));
        moment.setVisible(req.visible() == null || req.visible());
        moment.setPinned(req.pinned() != null && req.pinned());
        if (id == null) {
            moment.setAuthorName(trim(req.authorName(), 64));
            moment.setAuthorAvatar(trim(req.authorAvatar(), 512));
        }
        moment.setUpdatedAt(LocalDateTime.now());
        momentRepository.save(moment);
        return momentView(moment);
    }

    @Transactional
    public void deleteMoment(Long id) {
        momentRepository.delete(momentRepository.findById(id)
                .orElseThrow(() -> BizException.notFound("瞬间不存在")));
    }

    // ---------- photos ----------

    public PageResp<PhotoView> photos(int page, int size, String group) {
        Pageable pageable = PageRequest.of(Math.max(0, page - 1), clamp(size, 100),
                Sort.by(Sort.Order.asc("sort"), Sort.Order.desc("createdAt")));
        Page<Photo> result = blank(group)
                ? photoRepository.findAll(pageable)
                : photoRepository.findByGroupNameOrderBySortAscCreatedAtDesc(group.trim()).stream()
                .collect(java.util.stream.Collectors.collectingAndThen(java.util.stream.Collectors.toList(),
                        list -> new org.springframework.data.domain.PageImpl<>(list, pageable, list.size())));
        return new PageResp<>(result.getContent().stream().map(this::photoView).toList(),
                result.getTotalElements(), Math.max(1, page), clamp(size, 100));
    }

    public List<String> photoGroups() {
        return photoRepository.findAllByOrderBySortAscCreatedAtDesc().stream()
                .map(Photo::getGroupName).filter(s -> !blank(s)).map(String::trim).distinct().toList();
    }

    @Transactional
    public PhotoView savePhoto(Long id, PhotoReq req) {
        if (req == null || blank(req.url())) throw new BizException("照片地址不能为空");
        Photo photo = id == null ? new Photo() : photoRepository.findById(id)
                .orElseThrow(() -> BizException.notFound("照片不存在"));
        photo.setTitle(blank(req.title()) ? "未命名照片" : req.title().trim());
        photo.setDescription(trim(req.description(), 512));
        photo.setUrl(req.url().trim());
        photo.setCover(trim(req.cover(), 512));
        photo.setGroupName(trim(req.groupName(), 128));
        photo.setSort(req.sort() == null ? 0 : req.sort());
        photoRepository.save(photo);
        return photoView(photo);
    }

    @Transactional
    public void deletePhoto(Long id) {
        photoRepository.delete(photoRepository.findById(id)
                .orElseThrow(() -> BizException.notFound("照片不存在")));
    }

    // ---------- friend links ----------

    public List<LinkView> links(boolean admin) {
        List<FriendLink> links = admin
                ? linkRepository.findAllByOrderBySortAscCreatedAtDesc()
                : linkRepository.findByStatusOrderBySortAscCreatedAtDesc("APPROVED");
        return links.stream().map(this::linkView).toList();
    }

    @Transactional
    public LinkView saveLink(Long id, LinkReq req, boolean admin) {
        if (req == null || blank(req.name()) || blank(req.url())) {
            throw new BizException("友链名称和地址不能为空");
        }
        FriendLink link = id == null ? new FriendLink() : linkRepository.findById(id)
                .orElseThrow(() -> BizException.notFound("友链不存在"));
        link.setName(req.name().trim());
        link.setUrl(req.url().trim());
        link.setLogo(trim(req.logo(), 512));
        link.setDescription(trim(req.description(), 512));
        link.setGroupName(trim(req.groupName(), 128));
        link.setEmail(trim(req.email(), 160));
        link.setBacklink(trim(req.backlink(), 512));
        link.setFeedUrls(trim(req.feedUrls(), 2000));
        if (admin) {
            link.setStatus(blank(req.status()) ? (id == null ? "APPROVED" : link.getStatus())
                    : normalizeLinkStatus(req.status()));
        } else if (id == null) {
            link.setStatus("PENDING");
        }
        link.setSort(req.sort() == null ? 0 : req.sort());
        link.setUpdatedAt(LocalDateTime.now());
        linkRepository.save(link);
        return linkView(link);
    }

    @Transactional
    public LinkView moderateLink(Long id, String status) {
        FriendLink link = linkRepository.findById(id)
                .orElseThrow(() -> BizException.notFound("友链不存在"));
        link.setStatus(normalizeLinkStatus(status));
        link.setUpdatedAt(LocalDateTime.now());
        linkRepository.save(link);
        return linkView(link);
    }

    @Transactional
    public LinkView applyLink(LinkApplyReq req) {
        if (req == null || blank(req.displayName()) || blank(req.url())) {
            throw new BizException("请填写站点名称和地址");
        }
        if (blank(req.captchaId()) && blank(req.captchaCode())) {
            // 旧版主题没有独立 captchaId 字段时，允许直接提交；前端仍可先取验证码。
        } else {
            captchaService.verify(req.captchaId(), req.captchaCode());
        }
        FriendLink link = new FriendLink();
        link.setName(req.displayName().trim());
        link.setUrl(req.url().trim());
        link.setLogo(trim(req.logo(), 512));
        link.setDescription(trim(req.description(), 512));
        link.setEmail(trim(req.email(), 160));
        link.setBacklink(trim(req.backlink(), 512));
        link.setFeedUrls(trim(req.feedUrls(), 2000));
        link.setStatus("PENDING");
        linkRepository.save(link);
        return linkView(link);
    }

    public void deleteLink(Long id) {
        linkRepository.delete(linkRepository.findById(id)
                .orElseThrow(() -> BizException.notFound("友链不存在")));
    }

    // ---------- single pages ----------

    public PageResp<PageView> pages(int page, int size, boolean admin) {
        List<SinglePage> list = admin
                ? pageRepository.findAllByOrderByCreatedAtDesc()
                : pageRepository.findByStatusOrderByCreatedAtDesc("PUBLISHED");
        int p = Math.max(1, page);
        int s = clamp(size, 100);
        int from = Math.min(list.size(), (p - 1) * s);
        int to = Math.min(list.size(), from + s);
        return new PageResp<>(list.subList(from, to).stream().map(this::pageView).toList(),
                list.size(), p, s);
    }

    public PageView page(String slug) {
        SinglePage page = pageRepository.findFirstBySlugAndStatus(slug == null ? "" : slug.trim().toLowerCase(), "PUBLISHED")
                .orElseThrow(() -> BizException.notFound("页面不存在"));
        return pageView(page);
    }

    public SinglePage requirePage(String slug) {
        return pageRepository.findFirstBySlugAndStatus(slug == null ? "" : slug.trim().toLowerCase(), "PUBLISHED")
                .orElseThrow(() -> BizException.notFound("页面不存在"));
    }

    @Transactional
    public PageView savePage(Long id, PageReq req) {
        if (req == null || blank(req.title()) || blank(req.slug())) {
            throw new BizException("页面标题和 slug 不能为空");
        }
        String slug = normalizeSlug(req.slug());
        if (id == null ? pageRepository.existsBySlug(slug) : pageRepository.existsBySlugAndIdNot(slug, id)) {
            throw new BizException("页面 slug 已存在");
        }
        SinglePage page = id == null ? new SinglePage() : pageRepository.findById(id)
                .orElseThrow(() -> BizException.notFound("页面不存在"));
        page.setTitle(req.title().trim());
        page.setSlug(slug);
        page.setSummary(trim(req.summary(), 512));
        page.setContent(req.content() == null ? "" : req.content());
        page.setCover(trim(req.cover(), 512));
        page.setTemplate(normalizeTemplate(req.template()));
        page.setStatus("PUBLISHED".equalsIgnoreCase(req.status()) ? "PUBLISHED" : "DRAFT");
        page.setAllowComment(req.allowComment() == null || req.allowComment());
        page.setUpdatedAt(LocalDateTime.now());
        pageRepository.save(page);
        return pageView(page);
    }

    @Transactional
    public void deletePage(Long id) {
        pageRepository.delete(pageRepository.findById(id)
                .orElseThrow(() -> BizException.notFound("页面不存在")));
    }

    // ---------- categories ----------

    public List<CategoryView> categoriesTree() {
        ensureCategories();
        List<Category> all = categoryRepository.findAllByOrderBySortAscNameAsc();
        Map<Long, CategoryView> views = new LinkedHashMap<>();
        for (Category category : all) {
            views.put(category.getId(), new CategoryView(category.getId(), category.getName(),
                    category.getSlug(), category.getParentId(), category.getSort(), new ArrayList<>()));
        }
        List<CategoryView> roots = new ArrayList<>();
        for (Category category : all) {
            CategoryView view = views.get(category.getId());
            if (category.getParentId() != null && views.containsKey(category.getParentId())) {
                views.get(category.getParentId()).children().add(view);
            } else {
                roots.add(view);
            }
        }
        return roots;
    }

    public List<Category> categories() {
        ensureCategories();
        return categoryRepository.findAllByOrderBySortAscNameAsc();
    }

    @Transactional
    public CategoryView saveCategory(Long id, CategoryReq req) {
        if (req == null || blank(req.name())) throw new BizException("分类名称不能为空");
        String name = req.name().trim();
        if (id == null ? categoryRepository.existsByName(name) : categoryRepository.existsByNameAndIdNot(name, id)) {
            throw new BizException("分类名称已存在");
        }
        Category category = id == null ? new Category() : categoryRepository.findById(id)
                .orElseThrow(() -> BizException.notFound("分类不存在"));
        category.setName(name);
        category.setSlug(blank(req.slug()) ? slugify(name) : normalizeSlug(req.slug()));
        category.setParentId(req.parentId());
        category.setSort(req.sort() == null ? 0 : req.sort());
        categoryRepository.save(category);
        return new CategoryView(category.getId(), category.getName(), category.getSlug(),
                category.getParentId(), category.getSort(), List.of());
    }

    @Transactional
    public void deleteCategory(Long id) {
        categoryRepository.delete(categoryRepository.findById(id)
                .orElseThrow(() -> BizException.notFound("分类不存在")));
    }

    public void ensureCategories() {
        if (categoryRepository.count() > 0) return;
        for (Post post : postRepository.findAll()) {
            for (String name : splitCategories(post.getCategory())) {
                if (!categoryRepository.existsByName(name)) {
                    Category category = new Category();
                    category.setName(name);
                    category.setSlug(slugify(name));
                    categoryRepository.save(category);
                }
            }
        }
    }

    // ---------- guest messages ----------

    public PageResp<MessageView> messages(int page, int size, boolean admin) {
        Pageable pageable = PageRequest.of(Math.max(0, page - 1), clamp(size, 50),
                Sort.by(Sort.Order.desc("pinned"), Sort.Order.desc("createdAt")));
        Page<GuestMessage> result = admin
                ? messageRepository.findAllByOrderByPinnedDescCreatedAtDesc(pageable)
                : messageRepository.findByStatusOrderByPinnedDescCreatedAtDesc("VISIBLE", pageable);
        // 当前页只返回顶层；回复单独查询，避免分页错位。
        List<MessageView> views = result.getContent().stream()
                .filter(m -> m.getParentId() == null)
                .map(m -> messageView(m, messageRepository.findByParentIdOrderByCreatedAtAsc(m.getId())
                        .stream()
                        .filter(x -> "VISIBLE".equals(x.getStatus()))
                        .map(x -> messageView(x, List.of()))
                        .toList()))
                .toList();
        return new PageResp<>(views, result.getTotalElements(), Math.max(1, page), clamp(size, 50));
    }

    @Transactional
    public MessageView addMessage(MessageReq req) {
        if (req == null || blank(req.content())) throw new BizException("留言内容不能为空");
        String text = req.content().trim();
        if (text.length() > 1000) throw new BizException("留言最多 1000 个字符");
        GuestMessage message = new GuestMessage();
        message.setContent(text);
        message.setAuthorName(blank(req.authorName()) ? "访客" : req.authorName().trim());
        message.setParentId(req.parentId());
        message.setStatus("VISIBLE");
        messageRepository.save(message);
        return messageView(message, List.of());
    }

    @Transactional
    public void moderateMessage(Long id, String status) {
        GuestMessage message = messageRepository.findById(id)
                .orElseThrow(() -> BizException.notFound("留言不存在"));
        String normalized = status == null ? "" : status.trim().toUpperCase();
        if (!List.of("VISIBLE", "PENDING", "HIDDEN").contains(normalized)) {
            throw new BizException("留言状态不合法");
        }
        message.setStatus(normalized);
        messageRepository.save(message);
    }

    public void deleteMessage(Long id) {
        messageRepository.delete(messageRepository.findById(id)
                .orElseThrow(() -> BizException.notFound("留言不存在")));
    }

    // ---------- conversions ----------

    private MomentView momentView(Moment moment) {
        return new MomentView(moment.getId(), moment.getContent(), media(moment.getMediaJson()),
                moment.getTags(), moment.isVisible(), moment.isPinned(), moment.getLikeCount(),
                moment.getCommentCount(), moment.getAuthorName(), moment.getAuthorAvatar(),
                moment.getCreatedAt(), moment.getUpdatedAt());
    }

    private PhotoView photoView(Photo photo) {
        return new PhotoView(photo.getId(), photo.getTitle(), photo.getDescription(), photo.getUrl(),
                photo.getCover(), photo.getGroupName(), photo.getSort(), photo.getCreatedAt());
    }

    private LinkView linkView(FriendLink link) {
        return new LinkView(link.getId(), link.getName(), link.getUrl(), link.getLogo(),
                link.getDescription(), link.getGroupName(), link.getEmail(), link.getBacklink(),
                link.getFeedUrls(), link.getStatus(), link.getSort(), link.getCreatedAt());
    }

    private PageView pageView(SinglePage page) {
        return new PageView(page.getId(), page.getTitle(), page.getSlug(), page.getSummary(),
                page.getContent(), page.getCover(), page.getTemplate(), page.getStatus(),
                page.isAllowComment(), page.getCreatedAt(), page.getUpdatedAt());
    }

    private MessageView messageView(GuestMessage message, List<MessageView> replies) {
        return new MessageView(message.getId(), message.getContent(), message.getAuthorName(),
                message.getAvatar(), message.getParentId(), message.isPinned(),
                message.getCreatedAt(), replies);
    }

    private List<Map<String, Object>> media(String json) {
        if (blank(json)) return List.of();
        try {
            return objectMapper.readValue(json, new TypeReference<List<Map<String, Object>>>() {});
        } catch (Exception e) {
            return List.of();
        }
    }

    private String normalizeMedia(String json) {
        if (blank(json)) return "[]";
        try {
            Object value = objectMapper.readValue(json, Object.class);
            return objectMapper.writeValueAsString(value);
        } catch (Exception e) {
            throw new BizException("媒体列表必须是合法 JSON");
        }
    }

    private String normalizeLinkStatus(String status) {
        String normalized = status == null ? "" : status.trim().toUpperCase();
        return List.of("PENDING", "APPROVED", "REJECTED").contains(normalized) ? normalized : "PENDING";
    }

    private String normalizeSlug(String slug) {
        String value = slug == null ? "" : slug.trim().toLowerCase();
        value = value.replaceAll("[^a-z0-9-]+", "-").replaceAll("-+", "-").replaceAll("^-|-$", "");
        if (value.isBlank()) throw new BizException("slug 只能包含小写字母、数字和短横线");
        return value;
    }

    private String normalizeTemplate(String template) {
        String value = blank(template) ? "page.html" : template.trim();
        if (!value.matches("[a-z0-9_-]+(\\.html)?")) throw new BizException("页面模板名称不合法");
        return value.endsWith(".html") ? value : value + ".html";
    }

    private String slugify(String name) {
        String value = name == null ? "" : name.trim().toLowerCase().replaceAll("[^a-z0-9-]+", "-")
                .replaceAll("-+", "-").replaceAll("^-|-$", "");
        if (value.isBlank()) value = "category-" + System.currentTimeMillis();
        return value;
    }

    private List<String> splitCategories(String value) {
        if (blank(value)) return List.of();
        return Arrays.stream(value.split(",")).map(String::trim).filter(s -> !s.isBlank()).toList();
    }

    private int clamp(int size, int max) {
        return Math.min(max, Math.max(1, size));
    }

    private boolean blank(String value) {
        return value == null || value.isBlank();
    }

    private String trim(String value, int max) {
        if (value == null) return null;
        String text = value.trim();
        return text.length() > max ? text.substring(0, max) : text;
    }
}
