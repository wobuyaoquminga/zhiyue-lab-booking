package cn.edu.lab;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.annotations.*;

@Mapper
public interface BookingMapper {
    String BOOKING_DETAILS = """
    SELECT b.id, b.lab_id AS labId, b.user_id AS userId, DATE_FORMAT(b.date, '%Y-%m-%d') AS date, b.slot, b.people, b.phone,
           b.purpose, b.status, b.reason, b.archived, DATE_FORMAT(b.created_at, '%Y-%m-%dT%H:%i:%s') AS createdAt, DATE_FORMAT(b.updated_at, '%Y-%m-%dT%H:%i:%s') AS updatedAt,
           CONCAT('R-', DATE_FORMAT(b.date, '%y%m%d'), '-', IF(b.id < 1000, LPAD(b.id, 3, '0'), b.id)) AS code,
           l.name AS labName, l.location, l.category, u.name AS applicant, u.role AS applicantRole
    FROM bookings b JOIN labs l ON b.lab_id = l.id JOIN users u ON b.user_id = u.id
    """;

    @Select(
        BOOKING_DETAILS +
            " WHERE b.user_id = #{userId} AND b.archived = FALSE ORDER BY IF(b.date >= #{today}, 0, 1), IF(b.date >= #{today}, b.date, NULL), b.date DESC, b.id DESC"
    )
    List<Map<String, Object>> personal(long userId, LocalDate today);

    @Select(BOOKING_DETAILS + " ORDER BY b.created_at DESC, b.id ASC")
    List<Map<String, Object>> all();

    @Select(BOOKING_DETAILS + " WHERE b.id = #{id}")
    Map<String, Object> find(long id);

    @Select(
        """
        SELECT lab_id AS labId, date, slot FROM bookings
        WHERE date BETWEEN #{start} AND #{end} AND active_slot IS NOT NULL
        """
    )
    List<OccupiedSlot> occupied(LocalDate start, LocalDate end);

    record OccupiedSlot(long labId, LocalDate date, String slot) {}

    @Insert(
        """
        INSERT INTO bookings (lab_id, user_id, date, slot, people, phone, purpose, created_at)
        VALUES (#{form.labId}, #{userId}, #{form.date}, #{form.slot}, #{form.people},
                #{form.phone}, #{form.purpose}, #{createdAt})
        """
    )
    void insert(BookingForm form, long userId, LocalDateTime createdAt);

    @Update(
        """
        UPDATE bookings SET status = '已取消', updated_at = #{now}
        WHERE id = #{id} AND user_id = #{userId} AND status IN ('待审核','已通过')
        """
    )
    int cancel(long id, long userId, LocalDateTime now);

    @Update(
        """
        UPDATE bookings SET status = #{status}, reason = #{reason}, updated_at = #{now}
        WHERE id = #{id} AND status = '待审核'
        """
    )
    int review(long id, String status, String reason, LocalDateTime now);

    @Select(
        """
        SELECT COUNT(*) FROM bookings WHERE lab_id = #{id}
        AND status IN ('待审核', '已通过') AND date >= #{today}
        """
    )
    int upcoming(long id, LocalDate today);

    @Select("SELECT COUNT(*) FROM bookings WHERE status = '待审核'")
    long pendingCount();

    @Select(BOOKING_DETAILS + " WHERE b.date BETWEEN #{start} AND #{end}")
    List<Map<String, Object>> between(LocalDate start, LocalDate end);

    record LockedBooking(
        long labId,
        long userId,
        LocalDate date,
        String slot,
        String status,
        int people,
        boolean archived
    ) {}

    @Select(
        """
        SELECT lab_id AS labId, user_id AS userId, date, slot, status, people, archived
        FROM bookings WHERE id = #{id} FOR UPDATE
        """
    )
    LockedBooking lockBooking(long id);

    @Update(
        """
        UPDATE bookings SET date = #{form.date}, slot = #{form.slot}, people = #{form.people},
                            phone = #{form.phone}, purpose = #{form.purpose}, updated_at = #{now}
        WHERE id = #{id}
        """
    )
    void edit(long id, BookingForm form, LocalDateTime now);

    @Update("UPDATE bookings SET archived = TRUE WHERE id = #{id}")
    void archive(long id);

    @Update("UPDATE bookings SET status = '待审核', reason = NULL, updated_at = #{now} WHERE id = #{id}")
    void reopen(long id, LocalDateTime now);

    @Insert(
        """
        INSERT INTO booking_reviews (booking_id, reviewer_id, from_status, to_status, reason, reviewed_at)
        VALUES (#{bookingId}, #{reviewerId}, #{fromStatus}, #{toStatus}, #{reason}, #{now})
        """
    )
    void logReview(
        long bookingId,
        long reviewerId,
        String fromStatus,
        String toStatus,
        String reason,
        LocalDateTime now
    );

    @Select(
        """
        SELECT r.id, u.name AS reviewer, r.from_status AS fromStatus, r.to_status AS toStatus, r.reason,
               DATE_FORMAT(r.reviewed_at, '%Y-%m-%dT%H:%i:%s') AS reviewedAt
        FROM booking_reviews r LEFT JOIN users u ON u.id = r.reviewer_id
        WHERE r.booking_id = #{bookingId} ORDER BY r.id DESC
        """
    )
    List<Map<String, Object>> reviewHistory(long bookingId);
}
