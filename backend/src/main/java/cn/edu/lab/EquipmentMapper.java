package cn.edu.lab;

import java.util.List;
import java.util.Map;
import org.apache.ibatis.annotations.*;

@Mapper
public interface EquipmentMapper {
    @Select(
        """
        SELECT e.id, e.code, e.name, e.lab_id AS labId, l.name AS labName,
               e.category_id AS categoryId, COALESCE(c.name, '未分类') AS categoryName,
               e.quantity, e.status, e.notes
        FROM equipment e JOIN labs l ON l.id = e.lab_id
        LEFT JOIN equipment_categories c ON c.id = e.category_id
        WHERE e.deleted = FALSE AND l.deleted = FALSE ORDER BY e.id
        """
    )
    List<Map<String, Object>> list();

    @Select("SELECT id, name FROM equipment_categories WHERE archived = FALSE ORDER BY name, id")
    List<Map<String, Object>> categories();

    @Select("SELECT id FROM equipment_categories WHERE id = #{id} AND archived = FALSE FOR UPDATE")
    Long lockCategory(long id);

    @Select("SELECT COUNT(*) FROM equipment WHERE category_id = #{id} AND deleted = FALSE")
    int categoryUsage(long id);

    @Insert("INSERT INTO equipment_categories (name) VALUES (#{name})")
    void addCategory(String name);

    @Update("UPDATE equipment_categories SET archived = FALSE WHERE name = #{name} AND archived = TRUE")
    int restoreCategory(String name);

    @Update("UPDATE equipment_categories SET name = #{name} WHERE id = #{id} AND archived = FALSE")
    int updateCategory(long id, String name);

    @Update("UPDATE equipment_categories SET archived = TRUE WHERE id = #{id}")
    int deleteCategory(long id);

    @Insert(
        """
        INSERT INTO equipment (code, name, lab_id, category_id, quantity, status, notes)
        VALUES (#{code}, #{name}, #{labId}, #{categoryId}, #{quantity}, #{status}, #{notes})
        """
    )
    void add(EquipmentController.EquipmentForm form);

    @Update(
        """
        UPDATE equipment SET code = #{form.code}, name = #{form.name}, lab_id = #{form.labId},
        category_id = COALESCE(#{form.categoryId,jdbcType=BIGINT}, category_id), quantity = #{form.quantity}, status = #{form.status}, notes = #{form.notes}
        WHERE id = #{id} AND deleted = FALSE
        """
    )
    int update(long id, EquipmentController.EquipmentForm form);

    @Update("UPDATE equipment SET deleted = TRUE WHERE id = #{id} AND deleted = FALSE")
    int delete(long id);
}
