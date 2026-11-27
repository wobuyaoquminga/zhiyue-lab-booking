package cn.edu.lab;

import java.util.List;
import java.util.Map;
import org.apache.ibatis.annotations.*;

@Mapper
public interface ConsumableMapper {
    @Select("SELECT id, code, name, category, unit, stock, archived FROM consumables ORDER BY id DESC")
    List<Map<String, Object>> items();

    @Select(
        "SELECT id, code, name, category, unit, stock FROM consumables WHERE id=#{id} AND archived=FALSE FOR UPDATE"
    )
    Map<String, Object> lockItem(long id);

    @Select("SELECT id FROM consumables WHERE id = #{id} FOR UPDATE")
    Long lockForDelete(long id);

    @Delete("DELETE FROM consumable_ledger WHERE consumable_id = #{id}")
    void deleteHistory(long id);

    @Delete("DELETE FROM consumables WHERE id = #{id}")
    void deleteItem(long id);

    @Insert("INSERT INTO consumables (code,name,category,unit) VALUES (#{code},#{name},#{category},#{unit})")
    void add(ConsumableController.ItemForm form);

    @Update(
        "UPDATE consumables SET code=#{form.code},name=#{form.name},category=#{form.category},unit=#{form.unit} " +
            "WHERE id=#{id} AND archived=FALSE"
    )
    int update(long id, ConsumableController.ItemForm form);

    @Update("UPDATE consumables SET archived=TRUE WHERE id=#{id} AND archived=FALSE")
    int archive(long id);

    @Update("UPDATE consumables SET stock=#{stock} WHERE id=#{id} AND archived=FALSE")
    int setStock(long id, int stock);

    @Insert(
        "INSERT INTO consumable_ledger (request_id,consumable_id,direction,quantity,stock_after,purpose,actor_id) " +
            "VALUES (#{requestId},#{itemId},#{direction},#{quantity},#{stockAfter},#{purpose},#{actorId})"
    )
    void addMovement(
        String requestId,
        long itemId,
        String direction,
        int quantity,
        int stockAfter,
        String purpose,
        long actorId
    );

    @Select("SELECT COUNT(*) FROM consumable_ledger")
    long historyCount();

    @Select(
        "SELECT h.id, h.request_id AS requestId, h.consumable_id AS consumableId, " +
            "c.code AS code, c.name AS consumableName, c.unit AS unit, h.direction, h.quantity, " +
            "h.stock_after AS stockAfter, h.purpose, h.actor_id AS actorId, u.name AS actorName, " +
            "DATE_FORMAT(h.created_at,'%Y-%m-%d %H:%i:%s') AS createdAt " +
            "FROM consumable_ledger h JOIN consumables c ON c.id=h.consumable_id " +
            "JOIN users u ON u.id=h.actor_id ORDER BY h.id DESC LIMIT #{size} OFFSET #{offset}"
    )
    List<Map<String, Object>> history(int size, long offset);
}
