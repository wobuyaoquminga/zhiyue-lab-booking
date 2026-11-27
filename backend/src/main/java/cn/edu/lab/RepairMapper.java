package cn.edu.lab;

import java.util.List;
import java.util.Map;
import org.apache.ibatis.annotations.*;

@Mapper
public interface RepairMapper {
    String TICKET_COLUMNS = """
        t.id, t.reporter_id AS reporterId, u.name AS reporterName,
        t.lab_id AS labId, l.name AS labName, t.equipment_id AS equipmentId,
        e.name AS equipmentName, e.code AS equipmentCode, t.fault_category AS faultCategory,
        t.title, t.description,
        t.status, t.result,
        DATE_FORMAT(t.created_at, '%Y-%m-%dT%H:%i:%s') AS createdAt,
        DATE_FORMAT(t.updated_at, '%Y-%m-%dT%H:%i:%s') AS updatedAt
        """;
    String TICKET_JOINS = """
        FROM repair_tickets t JOIN users u ON u.id = t.reporter_id
        LEFT JOIN labs l ON l.id = t.lab_id
        LEFT JOIN equipment e ON e.id = t.equipment_id
        """;

    @Select("SELECT " + TICKET_COLUMNS + TICKET_JOINS + " WHERE t.reporter_id = #{userId} ORDER BY t.created_at DESC, t.id DESC")
    List<Map<String, Object>> personal(long userId);

    @Select("SELECT " + TICKET_COLUMNS + TICKET_JOINS + " ORDER BY t.created_at DESC, t.id DESC")
    List<Map<String, Object>> all();

    @Select("SELECT " + TICKET_COLUMNS + TICKET_JOINS + " WHERE t.id = #{id} AND t.reporter_id = #{userId}")
    Map<String, Object> personalDetail(long id, long userId);

    @Select("SELECT " + TICKET_COLUMNS + TICKET_JOINS + " WHERE t.id = #{id}")
    Map<String, Object> adminDetail(long id);

    @Select("""
        SELECT ev.id, ev.actor_id AS actorId, u.name AS actorName, u.role AS actorRole,
               ev.from_status AS fromStatus, ev.to_status AS toStatus, ev.note,
               DATE_FORMAT(ev.created_at, '%Y-%m-%dT%H:%i:%s') AS createdAt
        FROM repair_events ev JOIN users u ON u.id = ev.actor_id
        WHERE ev.ticket_id = #{id} ORDER BY ev.id
        """)
    List<Map<String, Object>> events(long id);

    @Select("SELECT id, reporter_id AS reporterId, status FROM repair_tickets WHERE id = #{id} FOR UPDATE")
    Map<String, Object> lockTicket(long id);

    @Select("SELECT id, lab_id AS labId, status, deleted FROM equipment WHERE id = #{id} FOR UPDATE")
    Map<String, Object> lockEquipment(long id);

    @Select("SELECT id, status, deleted FROM labs WHERE id = #{id} FOR UPDATE")
    Map<String, Object> lockLab(long id);

    @Select("SELECT id FROM repair_tickets WHERE reporter_id = #{userId} AND client_key = #{clientKey}")
    Long byClientKey(long userId, String clientKey);

    @Insert("""
        INSERT INTO repair_tickets (reporter_id, lab_id, equipment_id, fault_category, title, description, client_key)
        VALUES (#{reporterId}, #{labId}, #{equipmentId}, #{faultCategory}, #{title}, #{description}, #{clientKey})
        """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    void create(Map<String, Object> row);

    @Update("""
        UPDATE repair_tickets SET lab_id = #{labId}, equipment_id = #{equipmentId},
        fault_category = #{faultCategory}, title = #{title}, description = #{description},
        updated_at = CURRENT_TIMESTAMP WHERE id = #{id} AND status = '待处理'
        """)
    int edit(Map<String, Object> row);

    @Update("UPDATE repair_tickets SET status = '已撤回', updated_at = CURRENT_TIMESTAMP WHERE id = #{id} AND status = '待处理'")
    int withdraw(long id);

    @Update("UPDATE repair_tickets SET status = #{status}, result = #{result}, updated_at = CURRENT_TIMESTAMP WHERE id = #{id}")
    int update(long id, String status, String result);

    @Insert("""
        INSERT INTO repair_events (ticket_id, actor_id, from_status, to_status, note)
        VALUES (#{ticketId}, #{actorId}, #{fromStatus}, #{toStatus}, #{note})
        """)
    void addEvent(long ticketId, long actorId, String fromStatus, String toStatus, String note);

    @Select("""
        SELECT e.id, e.code, e.name, e.lab_id AS labId, l.name AS labName
        FROM equipment e JOIN labs l ON l.id = e.lab_id
        WHERE e.deleted = FALSE AND e.status <> '停用' AND l.deleted = FALSE
        ORDER BY l.name, e.name, e.id
        """)
    List<Map<String, Object>> availableEquipment();

    @Select("SELECT id, name FROM labs WHERE deleted = FALSE ORDER BY name, id")
    List<Map<String, Object>> availableLabs();
}
