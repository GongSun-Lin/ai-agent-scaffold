package com.csl.infrastructure.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.csl.infrastructure.dao.po.AdkSessionPO;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

/**
 * @description 针对表【adk_session(ADK 会话表)】的数据库操作Mapper
 */
public interface AdkSessionMapper extends BaseMapper<AdkSessionPO> {

    String BASE_COLUMNS = "id, app_name, user_id, session_id, state, last_update_time_ms, "
            + "next_event_seq, version, create_time, update_time";

    @Select("""
            select id, app_name, user_id, session_id, state, last_update_time_ms,
                   next_event_seq, version, create_time, update_time
            from adk_session
            where app_name = #{appName} and user_id = #{userId} and session_id = #{sessionId}
            """)
    AdkSessionPO selectByBusinessKey(@Param("appName") String appName,
                                     @Param("userId") String userId,
                                     @Param("sessionId") String sessionId);

    /**
     * 在事务内锁定会话行；appendEvent 的 state 读改写、event_seq 分配都依赖这把行锁。
     */
    @Select("""
            select id, app_name, user_id, session_id, state, last_update_time_ms,
                   next_event_seq, version, create_time, update_time
            from adk_session
            where app_name = #{appName} and user_id = #{userId} and session_id = #{sessionId}
            for update
            """)
    AdkSessionPO selectByBusinessKeyForUpdate(@Param("appName") String appName,
                                              @Param("userId") String userId,
                                              @Param("sessionId") String sessionId);

    @Select("""
            select id, app_name, user_id, session_id, state, last_update_time_ms,
                   next_event_seq, version, create_time, update_time
            from adk_session
            where app_name = #{appName} and user_id = #{userId}
            order by last_update_time_ms asc, session_id asc
            """)
    List<AdkSessionPO> selectByUser(@Param("appName") String appName,
                                    @Param("userId") String userId);

    @Update("""
            update adk_session
               set state = #{state},
                   last_update_time_ms = #{lastUpdateTimeMs},
                   next_event_seq = #{nextEventSeq},
                   version = version + 1
             where id = #{id}
            """)
    int updateState(AdkSessionPO sessionPO);

    @Delete("delete from adk_session where id = #{id}")
    int deleteByPrimaryKey(@Param("id") Long id);
}
