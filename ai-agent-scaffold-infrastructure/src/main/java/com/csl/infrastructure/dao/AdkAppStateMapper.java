package com.csl.infrastructure.dao;

import com.csl.infrastructure.dao.po.AdkAppStatePO;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;

/**
 * @description 针对表【adk_app_state(ADK 应用级全局状态)】的数据库操作Mapper
 */
public interface AdkAppStateMapper {

    /**
     * 确保状态行存在。先 seed 再 FOR UPDATE，避免 MySQL 对缺失键加 gap lock。
     */
    @Insert("""
            insert into adk_app_state (app_name, state, version, create_time, update_time)
            values (#{appName}, '{}', 0, #{now}, #{now})
            on duplicate key update app_name = app_name
            """)
    int insertIfAbsent(@Param("appName") String appName,
                       @Param("now") LocalDateTime now);

    @Select("""
            select app_name, state, version, create_time, update_time
            from adk_app_state
            where app_name = #{appName}
            """)
    AdkAppStatePO selectByApp(@Param("appName") String appName);

    @Select("""
            select app_name, state, version, create_time, update_time
            from adk_app_state
            where app_name = #{appName}
            for update
            """)
    AdkAppStatePO selectByAppForUpdate(@Param("appName") String appName);

    @Update("""
            update adk_app_state
               set state = #{state},
                   version = version + 1,
                   update_time = #{now}
             where app_name = #{appName}
            """)
    int updateState(@Param("appName") String appName,
                    @Param("state") String state,
                    @Param("now") LocalDateTime now);
}
