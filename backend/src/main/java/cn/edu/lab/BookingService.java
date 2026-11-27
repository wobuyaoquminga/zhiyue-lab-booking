package cn.edu.lab;

import java.time.*;
import java.util.*;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class BookingService {

    private final BookingMapper bookings;
    private final CatalogMapper catalog;
    private final SchedulingService scheduling;
    private final Clock clock;

    public BookingService(
        BookingMapper bookings,
        CatalogMapper catalog,
        SchedulingService scheduling,
        Clock clock
    ) {
        this.bookings = bookings;
        this.catalog = catalog;
        this.scheduling = scheduling;
        this.clock = clock;
    }

    static LocalDateTime slotStart(LocalDate date, String slot) {
        return date.atTime(LocalTime.parse(slot.substring(0, 5)));
    }

    private void validateSlot(
        long labId,
        LocalDate date,
        String slot,
        int people,
        Map<String, Object> lab,
        LocalDateTime now
    ) {
        if (lab == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "实验室不存在");
        if (!"开放中".equals(lab.get("status"))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "该实验室暂不可预约");
        }
        if (
            date.isAfter(now.toLocalDate().plusDays(90)) ||
            !scheduling.slotsFor(labId, date, (String) lab.get("hours")).contains(slot) ||
            !slotStart(date, slot).isAfter(now)
        ) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请选择未来 90 天内的有效时段");
        }
        if (people > ((Number) lab.get("capacity")).intValue()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "预约人数超过实验室容量");
        }
    }

    @Transactional
    public void create(BookingForm form, long userId) {
        var lab = catalog.lockLab(form.labId());
        var now = LocalDateTime.now(clock);
        validateSlot(form.labId(), form.date(), form.slot(), form.people(), lab, now);
        try {
            bookings.insert(form, userId, now);
        } catch (DuplicateKeyException error) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "该时段已被预约，请选择其他时段");
        }
    }

    @Transactional
    public void edit(long id, BookingForm form, long userId) {
        var lab = catalog.lockLab(form.labId());
        var booking = bookings.lockBooking(id);
        requireOwner(booking, userId);
        var now = LocalDateTime.now(clock);
        if (
            booking.labId() != form.labId() ||
            !"待审核".equals(booking.status()) ||
            !slotStart(booking.date(), booking.slot()).isAfter(now)
        ) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "只能修改尚未开始且待审核的预约");
        }
        validateSlot(form.labId(), form.date(), form.slot(), form.people(), lab, now);
        try {
            bookings.edit(id, form, now);
        } catch (DuplicateKeyException error) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "该时段已被预约，请选择其他时段");
        }
    }

    public Map<String, Object> personalDetail(long id, long userId) {
        var booking = bookings.find(id);
        if (
            booking == null ||
            Boolean.TRUE.equals(booking.get("archived")) ||
            ((Number) booking.get("userId")).longValue() != userId
        ) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "预约不存在");
        }
        return booking;
    }

    @Transactional
    public void cancel(long id, long userId) {
        var booking = bookings.lockBooking(id);
        requireOwner(booking, userId);
        var now = LocalDateTime.now(clock);
        if (
            !slotStart(booking.date(), booking.slot()).isAfter(now) || bookings.cancel(id, userId, now) == 0
        ) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "该预约当前无法取消");
        }
    }

    @Transactional
    public void archive(long id, long userId) {
        var booking = bookings.lockBooking(id);
        requireOwner(booking, userId);
        var now = LocalDateTime.now(clock);
        boolean ended = !booking
            .date()
            .atTime(LocalTime.parse(booking.slot().substring(6)))
            .isAfter(now);
        if (
            !List.of("已取消", "已驳回", "已完成").contains(booking.status()) &&
            !("已通过".equals(booking.status()) && ended)
        ) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "仅可移除已结束、已取消或已驳回的预约");
        }
        bookings.archive(id);
    }

    private void requireOwner(BookingMapper.LockedBooking booking, long userId) {
        if (booking == null || booking.userId() != userId || booking.archived()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "预约不存在");
        }
    }

    @Transactional
    public void reopen(long id, long reviewerId, String reason) {
        var snapshot = bookings.find(id);
        if (snapshot == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "预约不存在");
        long labId = ((Number) snapshot.get("labId")).longValue();
        var lab = catalog.lockLab(labId);
        var booking = bookings.lockBooking(id);
        if (
            booking == null || booking.archived() || !List.of("已通过", "已驳回").contains(booking.status())
        ) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "当前预约无法重新审核");
        }
        var now = LocalDateTime.now(clock);
        validateSlot(labId, booking.date(), booking.slot(), booking.people(), lab, now);
        try {
            bookings.reopen(id, now);
        } catch (DuplicateKeyException error) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "该时段已有其他预约，无法重新审核");
        }
        bookings.logReview(id, reviewerId, booking.status(), "待审核", reason, now);
    }
}
