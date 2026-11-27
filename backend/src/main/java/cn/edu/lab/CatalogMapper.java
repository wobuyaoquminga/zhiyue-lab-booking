package cn.edu.lab;

import java.util.List;
import java.util.Map;
import org.apache.ibatis.annotations.*;

@Mapper
public interface CatalogMapper {
    String LAB_COLUMNS = "id, code, name, category, location, capacity, status, notes, hours";

    @Select(
        "SELECT " +
            LAB_COLUMNS +
            ", photo IS NOT NULL AS hasPhoto FROM labs WHERE deleted = FALSE ORDER BY id"
    )
    List<Map<String, Object>> labs();

    @Select("SELECT photo FROM labs WHERE id = #{id} AND deleted = FALSE")
    String labPhoto(long id);

    @Select("SELECT " + LAB_COLUMNS + ", photo FROM labs WHERE id = #{id} AND deleted = FALSE")
    Map<String, Object> lab(long id);

    @Select("SELECT " + LAB_COLUMNS + " FROM labs WHERE id = #{id} AND deleted = FALSE FOR UPDATE")
    Map<String, Object> lockLab(long id);

    @Select(
        """
        SELECT e.id, e.code, e.name, e.lab_id AS labId, l.name AS labName, e.quantity, e.status, e.notes
        FROM equipment e JOIN labs l ON l.id = e.lab_id
        WHERE l.deleted = FALSE ORDER BY e.id
        """
    )
    List<Map<String, Object>> equipment();

    @Select(
        "SELECT name, quantity FROM equipment WHERE lab_id = #{id} AND status <> '停用' AND deleted = FALSE ORDER BY id"
    )
    List<Map<String, Object>> labEquipment(long id);

    @Select(
        """
        SELECT n.id, n.title, n.body, n.summary, n.lab_id AS labId, DATE_FORMAT(n.published_at, '%Y-%m-%dT%H:%i:%s') AS publishedAt, u.name AS author
        FROM notices n JOIN users u ON u.id = n.author_id
        WHERE n.published_at IS NOT NULL ORDER BY n.published_at DESC, n.id DESC
        """
    )
    List<Map<String, Object>> publishedNotices();

    @Select(
        """
        SELECT n.id, n.title, n.body, DATE_FORMAT(n.published_at, '%Y-%m-%dT%H:%i:%s') AS publishedAt, u.name AS author,
               IF(n.published_at IS NULL, '草稿', '已发布') AS status
        FROM notices n JOIN users u ON u.id = n.author_id
        ORDER BY n.published_at DESC, n.id DESC
        """
    )
    List<Map<String, Object>> notices();

    @Insert(
        """
        INSERT INTO labs (code, name, category, location, capacity, status, photo, notes)
        VALUES (#{code}, #{name}, #{category}, #{location}, #{capacity}, #{status}, #{photo}, #{notes})
        """
    )
    void addLab(LabAdminController.LabForm form);

    @Update(
        """
        UPDATE labs SET code = #{form.code}, name = #{form.name}, category = #{form.category},
        location = #{form.location}, capacity = #{form.capacity}, status = #{form.status},
        photo = #{form.photo}, notes = #{form.notes} WHERE id = #{id} AND deleted = FALSE
        """
    )
    void updateLab(long id, LabAdminController.LabForm form);

    @Update("UPDATE labs SET deleted = TRUE WHERE id = #{id} AND deleted = FALSE")
    void deleteLab(long id);

    @Insert(
        """
        INSERT INTO equipment (code, name, lab_id, quantity, status, notes)
        VALUES (#{code}, #{name}, #{labId}, #{quantity}, #{status}, #{notes})
        """
    )
    void addEquipment(EquipmentController.EquipmentForm form);

    @Update(
        """
        UPDATE equipment SET code = #{form.code}, name = #{form.name}, lab_id = #{form.labId},
        quantity = #{form.quantity}, status = #{form.status}, notes = #{form.notes} WHERE id = #{id}
        """
    )
    int updateEquipment(long id, EquipmentController.EquipmentForm form);

    @Insert(
        """
        INSERT INTO notices (title, body, published_at, author_id)
        VALUES (#{form.title}, #{form.body}, #{publishedAt}, #{userId})
        """
    )
    void addNotice(NoticeController.NoticeForm form, java.time.LocalDateTime publishedAt, long userId);

    @Update(
        """
        UPDATE notices SET title = #{form.title}, body = #{form.body}, summary = NULL,
        published_at = IF(#{publishedAt} IS NULL, NULL, COALESCE(published_at, #{publishedAt})), author_id = #{userId}
        WHERE id = #{id}
        """
    )
    int updateNotice(
        long id,
        NoticeController.NoticeForm form,
        java.time.LocalDateTime publishedAt,
        long userId
    );

    @Update("UPDATE notices SET published_at = #{publishedAt}, author_id = #{userId} WHERE id = #{id}")
    int changeNoticeStatus(long id, java.time.LocalDateTime publishedAt, long userId);

    @Delete("DELETE FROM notices WHERE id = #{id}")
    int deleteNotice(long id);

    @Select("SELECT COUNT(*) FROM projects WHERE lab_id = #{id} AND archived = FALSE")
    int activeProjects(long id);
}
