package cn.edu.lab;

import java.util.List;
import java.util.Map;
import org.apache.ibatis.annotations.*;

@Mapper
public interface ProjectMapper {
    @Select("SELECT id, name, archived FROM project_categories ORDER BY id")
    List<Map<String, Object>> categories();

    @Select("SELECT id FROM project_categories WHERE id = #{id} AND archived=FALSE FOR UPDATE")
    Long lockCategory(long id);

    @Insert("INSERT INTO project_categories (name) VALUES (#{name})")
    void addCategory(String name);

    @Update("UPDATE project_categories SET name = #{name} WHERE id = #{id} AND archived = FALSE")
    int updateCategory(long id, String name);

    @Delete("DELETE FROM project_categories WHERE id = #{id}")
    int deleteCategory(long id);

    @Select("SELECT id, account, name FROM users WHERE role = 'teacher' AND enabled = TRUE ORDER BY name, id")
    List<Map<String, Object>> teachers();

    @Select("SELECT id FROM users WHERE id = #{id} AND role='teacher' AND enabled=TRUE FOR UPDATE")
    Long lockTeacher(long id);

    @Select("SELECT id FROM labs WHERE id = #{id} AND deleted=FALSE FOR UPDATE")
    Long lockLab(long id);

    String COLUMNS =
        "p.id, p.code, p.name, p.category_id AS categoryId, c.name AS categoryName, " +
        "p.lab_id AS labId, l.name AS labName, p.teacher_id AS teacherId, u.name AS teacherName, " +
        "p.description, p.archived";

    @Select(
        "SELECT " +
            COLUMNS +
            " FROM projects p JOIN project_categories c ON c.id=p.category_id " +
            "JOIN labs l ON l.id=p.lab_id JOIN users u ON u.id=p.teacher_id ORDER BY p.id DESC"
    )
    List<Map<String, Object>> projects();

    @Select(
        "SELECT " +
            COLUMNS +
            " FROM projects p JOIN project_categories c ON c.id=p.category_id " +
            "JOIN labs l ON l.id=p.lab_id JOIN users u ON u.id=p.teacher_id " +
            "WHERE p.archived=FALSE AND c.archived=FALSE AND l.deleted=FALSE ORDER BY p.id DESC"
    )
    List<Map<String, Object>> activeProjects();

    @Insert(
        "INSERT INTO projects (code,name,category_id,lab_id,teacher_id,description) " +
            "VALUES (#{code},#{name},#{categoryId},#{labId},#{teacherId},#{description})"
    )
    void add(ProjectController.ProjectForm form);

    @Update(
        "UPDATE projects SET code=#{form.code},name=#{form.name},category_id=#{form.categoryId}," +
            "lab_id=#{form.labId},teacher_id=#{form.teacherId},description=#{form.description} " +
            "WHERE id=#{id} AND archived=FALSE"
    )
    int update(long id, ProjectController.ProjectForm form);

    @Delete("DELETE FROM projects WHERE id = #{id}")
    int delete(long id);
}
