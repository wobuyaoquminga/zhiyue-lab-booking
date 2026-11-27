package cn.edu.lab;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.annotations.*;

@Mapper
public interface SchedulingMapper {
    @Select(
        """
        SELECT day_of_week AS dayOfWeek, TIME_FORMAT(opens_at, '%H:%i') AS opensAt,
               TIME_FORMAT(closes_at, '%H:%i') AS closesAt
        FROM schedule_days WHERE lab_id = #{labId} ORDER BY day_of_week
        """
    )
    List<Map<String, Object>> days(long labId);

    @Select(
        "SELECT day_of_week AS dayOfWeek, slot FROM schedule_slots WHERE lab_id = #{labId} ORDER BY day_of_week, slot"
    )
    List<Map<String, Object>> slots(long labId);

    @Select(
        "SELECT DATE_FORMAT(date, '%Y-%m-%d') FROM schedule_closures WHERE lab_id = #{labId} ORDER BY date"
    )
    List<String> closures(long labId);

    @Select(
        """
        SELECT DATE_FORMAT(date, '%Y-%m-%d') AS date, slot FROM bookings
        WHERE lab_id = #{labId} AND date >= #{today} AND active_slot IS NOT NULL
        """
    )
    List<Map<String, Object>> activeBookings(long labId, LocalDate today);

    @Delete("DELETE FROM schedule_slots WHERE lab_id = #{labId}")
    void deleteSlots(long labId);

    @Delete("DELETE FROM schedule_days WHERE lab_id = #{labId}")
    void deleteDays(long labId);

    @Delete("DELETE FROM schedule_closures WHERE lab_id = #{labId} AND date >= #{today}")
    void deleteFutureClosures(long labId, LocalDate today);

    @Insert(
        "INSERT INTO schedule_days (lab_id, day_of_week, opens_at, closes_at) VALUES (#{labId}, #{day}, #{opensAt,jdbcType=TIME}, #{closesAt,jdbcType=TIME})"
    )
    void insertDay(long labId, int day, String opensAt, String closesAt);

    @Insert("INSERT INTO schedule_slots (lab_id, day_of_week, slot) VALUES (#{labId}, #{day}, #{slot})")
    void insertSlot(long labId, int day, String slot);

    @Insert("INSERT INTO schedule_closures (lab_id, date) VALUES (#{labId}, #{date})")
    void insertClosure(long labId, LocalDate date);
}
