package cn.edu.lab;

import java.util.List;
import org.apache.ibatis.annotations.*;

@Mapper
public interface UserMapper {
    record Account(long id, String name, String role, String passwordHash, boolean enabled, long version) {}

    record SessionUser(long id, String name, String role, boolean enabled, long version) {}

    record ManagedUser(long id, String account, String name, String college, String role, boolean enabled) {}

    @Select(
        """
        SELECT id, name, role, password_hash AS passwordHash, enabled, auth_version AS version
        FROM users WHERE account = #{account}
        """
    )
    Account findAccount(String account);

    @Select("SELECT id, name, role, enabled, auth_version AS version FROM users WHERE id = #{id}")
    SessionUser findSession(long id);

    @Select("SELECT id, account, name, college, role, enabled FROM users ORDER BY id DESC")
    List<ManagedUser> list();

    @Select("SELECT id, account, name, college, role, enabled FROM users WHERE id = #{id} FOR UPDATE")
    ManagedUser lockUser(long id);

    @Select("SELECT id FROM users WHERE role = 'admin' AND enabled = 1 ORDER BY id FOR UPDATE")
    List<Long> lockActiveAdmins();

    @Insert(
        """
        INSERT INTO users (account, name, college, role, password_hash)
        VALUES (#{account}, #{name}, #{college}, #{role}, #{password})
        """
    )
    void insert(String account, String name, String college, String role, String password);

    @Update(
        """
        UPDATE users
        SET name = #{name}, college = #{college}, auth_version = auth_version + (role <> #{role}), role = #{role}
        WHERE id = #{id}
        """
    )
    void update(long id, String name, String college, String role);

    @Update(
        """
        UPDATE users SET enabled = #{enabled}, auth_version = auth_version + 1
        WHERE id = #{id} AND enabled <> #{enabled}
        """
    )
    void setEnabled(long id, boolean enabled);

    @Delete("DELETE FROM users WHERE id = #{id}")
    void delete(long id);

    @Select("SELECT COUNT(*) FROM projects WHERE teacher_id = #{id} AND archived = FALSE")
    int activeProjects(long id);
}
