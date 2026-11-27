package cn.edu.lab.ai;

import cn.edu.lab.AuthController;
import cn.edu.lab.BookingForm;
import cn.edu.lab.BookingMapper;
import cn.edu.lab.BookingService;
import cn.edu.lab.CatalogController;
import jakarta.validation.Validator;
import java.time.Clock;
import java.time.LocalDate;
import java.util.*;
import java.util.function.Consumer;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

/**
 * AI 助手可调用的实验室工具。工具直接复用现有接口的业务方法，
 * 当前用户从 ToolContext 读取，模型无法替别人查询或预约。
 */
@Component
public class AiLabTools {

    static final String USER = "user";
    static final String NOTICE = "notice";

    private final CatalogController catalog;
    private final BookingService bookingService;
    private final BookingMapper bookings;
    private final Validator validator;
    private final Clock clock;

    public AiLabTools(
        CatalogController catalog,
        BookingService bookingService,
        BookingMapper bookings,
        Validator validator,
        Clock clock
    ) {
        this.catalog = catalog;
        this.bookingService = bookingService;
        this.bookings = bookings;
        this.validator = validator;
        this.clock = clock;
    }

    @Tool(
        description = "查询实验室列表及指定日期的空闲时段。可按分类或关键字筛选，返回编号、名称、分类、位置、容量、状态和当天可预约时段。"
    )
    public List<Map<String, Object>> searchLabs(
        @ToolParam(required = false, description = "日期，格式 yyyy-MM-dd，不填为今天") String date,
        @ToolParam(
            required = false,
            description = "分类，例如 计算机、化学、物理、生物、工程"
        ) String category,
        @ToolParam(required = false, description = "名称、编号或位置中的关键字") String keyword,
        ToolContext context
    ) {
        notice(context, "正在查询实验室和空闲时段");
        var day = parseDate(date);
        var result = new ArrayList<Map<String, Object>>();
        for (var lab : catalog.labsOn(day, null)) {
            String text = lab.get("name") + " " + lab.get("code") + " " + lab.get("location");
            if (
                category != null &&
                !category.isBlank() &&
                !String.valueOf(lab.get("category")).contains(category.trim())
            ) {
                continue;
            }
            if (keyword != null && !keyword.isBlank() && !text.contains(keyword.trim())) continue;
            var row = new LinkedHashMap<String, Object>();
            for (var key : List.of(
                "id",
                "code",
                "name",
                "category",
                "location",
                "capacity",
                "status",
                "hours"
            )) {
                row.put(key, lab.get(key));
            }
            row.put("date", day.toString());
            row.put("availableSlots", lab.get("availableSlots"));
            result.add(row);
        }
        return result;
    }

    @Tool(description = "查看一个实验室的详细信息，包括说明、设备和每周开放时段。")
    public Map<String, Object> labDetail(
        @ToolParam(description = "实验室 id") long labId,
        ToolContext context
    ) {
        notice(context, "正在查看实验室详情");
        var lab = catalog.labDetail(labId);
        lab.remove("photo");
        return lab;
    }

    @Tool(description = "查询一个实验室从某天开始若干天内每天的空闲时段。")
    public Map<LocalDate, List<String>> labAvailability(
        @ToolParam(description = "实验室 id") long labId,
        @ToolParam(required = false, description = "开始日期，格式 yyyy-MM-dd，不填为今天") String startDate,
        @ToolParam(required = false, description = "天数，1 到 14，默认 7") Integer days,
        ToolContext context
    ) {
        notice(context, "正在查询空闲时段");
        return catalog.availabilityOf(labId, parseDate(startDate), days == null ? 7 : days);
    }

    @Tool(description = "查询当前登录用户自己的预约记录，返回预约 id、编号、实验室、日期、时段、人数和状态。")
    public List<Map<String, Object>> myBookings(ToolContext context) {
        notice(context, "正在查询我的预约");
        var result = new ArrayList<Map<String, Object>>();
        for (var booking : bookings.personal(user(context).id(), LocalDate.now(clock))) {
            var row = new LinkedHashMap<String, Object>();
            for (var key : List.of(
                "id",
                "code",
                "labName",
                "location",
                "date",
                "slot",
                "people",
                "status",
                "reason"
            )) {
                row.put(key, booking.get(key));
            }
            result.add(row);
        }
        return result;
    }

    @Tool(
        description = "为当前登录用户提交实验室预约。只有在用户明确确认实验室、日期、时段、人数、联系电话和用途后才能调用。"
    )
    public Map<String, Object> createBooking(
        @ToolParam(description = "实验室 id") long labId,
        @ToolParam(description = "日期，格式 yyyy-MM-dd") String date,
        @ToolParam(description = "时段，使用空闲时段查询返回的原文，例如 08:00–10:00") String slot,
        @ToolParam(description = "使用人数") int people,
        @ToolParam(description = "联系电话") String phone,
        @ToolParam(description = "实验用途说明") String purpose,
        ToolContext context
    ) {
        var user = user(context);
        if ("admin".equals(user.role())) return Map.of("success", false, "message", "管理员账号不能提交预约");
        notice(context, "正在提交预约");
        try {
            var day = parseDate(date);
            var form = new BookingForm(labId, day, matchSlot(labId, day, slot), people, phone, purpose);
            if (!validator.validate(form).isEmpty()) {
                return Map.of(
                    "success",
                    false,
                    "message",
                    "请检查人数、电话（7-24 位数字）和用途（500 字以内）"
                );
            }
            bookingService.create(form, user.id());
            return Map.of("success", true, "message", "预约已提交，等待管理员审核", "slot", form.slot());
        } catch (ResponseStatusException error) {
            return Map.of("success", false, "message", String.valueOf(error.getReason()));
        }
    }

    @Tool(description = "取消当前登录用户自己的一条预约。只有在用户明确确认要取消哪条预约后才能调用。")
    public Map<String, Object> cancelBooking(
        @ToolParam(description = "预约 id") long bookingId,
        ToolContext context
    ) {
        var user = user(context);
        notice(context, "正在取消预约");
        try {
            bookingService.cancel(bookingId, user.id());
            var detail = bookingService.personalDetail(bookingId, user.id());
            return Map.of("success", true, "status", String.valueOf(detail.get("status")));
        } catch (ResponseStatusException error) {
            return Map.of("success", false, "message", String.valueOf(error.getReason()));
        }
    }

    private LocalDate parseDate(String date) {
        if (date == null || date.isBlank()) return LocalDate.now(clock);
        try {
            return LocalDate.parse(date.trim());
        } catch (RuntimeException error) {
            throw new ResponseStatusException(
                org.springframework.http.HttpStatus.BAD_REQUEST,
                "日期格式应为 yyyy-MM-dd"
            );
        }
    }

    // 模型可能把 08:00–10:00 写成 08:00-10:00 或 8:00，这里按开始时间对应到实验室的原始时段。
    private String matchSlot(long labId, LocalDate date, String slot) {
        var available = catalog.availabilityOf(labId, date, 1).getOrDefault(date, List.of());
        if (available.contains(slot)) return slot;
        String start = slot.trim().replaceAll("^(\\d):", "0$1:");
        start = start.length() >= 5 ? start.substring(0, 5) : start;
        for (var item : available) {
            if (item.startsWith(start)) return item;
        }
        return slot;
    }

    private static AuthController.User user(ToolContext context) {
        return (AuthController.User) context.getContext().get(USER);
    }

    @SuppressWarnings("unchecked")
    private static void notice(ToolContext context, String text) {
        var notice = context.getContext().get(NOTICE);
        if (notice instanceof Consumer<?> consumer) ((Consumer<String>) consumer).accept(text);
    }
}
