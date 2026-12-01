package com.csl.infrastructure.dao;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.csl.infrastructure.dao.po.AdkEventPO;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * @description 针对表【adk_event(ADK 事件表)】的数据库操作Mapper
 */
public interface AdkEventMapper extends BaseMapper<AdkEventPO> {

    @Select("""
            select event_json
            from adk_event
            where app_name = #{appName} and user_id = #{userId}
              and session_id = #{sessionId} and event_id = #{eventId}
            """)
    String selectEventJsonByEventId(@Param("appName") String appName,
                                    @Param("userId") String userId,
                                    @Param("sessionId") String sessionId,
                                    @Param("eventId") String eventId);

    @Select("""
            select id, app_name, user_id, session_id, event_id, event_seq,
                   invocation_id, author, event_timestamp_ms, is_partial, create_time, event_json
            from adk_event
            where app_name = #{appName} and user_id = #{userId} and session_id = #{sessionId}
            order by event_timestamp_ms asc, event_seq asc
            """)
    List<AdkEventPO> selectAllAsc(@Param("appName") String appName,
                                  @Param("userId") String userId,
                                  @Param("sessionId") String sessionId);

    @Select("""
            select id, app_name, user_id, session_id, event_id, event_seq,
                   invocation_id, author, event_timestamp_ms, is_partial, create_time, event_json
            from adk_event
            where app_name = #{appName} and user_id = #{userId} and session_id = #{sessionId}
            order by event_timestamp_ms desc, event_seq desc
            """)
    List<AdkEventPO> selectRecent(@Param("appName") String appName,
                                  @Param("userId") String userId,
                                  @Param("sessionId") String sessionId);

    @Select("""
            select id, app_name, user_id, session_id, event_id, event_seq,
                   invocation_id, author, event_timestamp_ms, is_partial, create_time, event_json
            from adk_event
            where app_name = #{appName} and user_id = #{userId} and session_id = #{sessionId}
            order by event_timestamp_ms desc, event_seq desc
            limit #{limit}
            """)
    List<AdkEventPO> selectRecentWithLimit(@Param("appName") String appName,
                                           @Param("userId") String userId,
                                           @Param("sessionId") String sessionId,
                                           @Param("limit") int limit);

    @Select("""
            select id, app_name, user_id, session_id, event_id, event_seq,
                   invocation_id, author, event_timestamp_ms, is_partial, create_time, event_json
            from adk_event
            where app_name = #{appName} and user_id = #{userId} and session_id = #{sessionId}
              and event_timestamp_ms >= #{afterTimestampMs}
            order by event_timestamp_ms desc, event_seq desc
            """)
    List<AdkEventPO> selectRecentAfter(@Param("appName") String appName,
                                       @Param("userId") String userId,
                                       @Param("sessionId") String sessionId,
                                       @Param("afterTimestampMs") long afterTimestampMs);

    @Select("""
            select id, app_name, user_id, session_id, event_id, event_seq,
                   invocation_id, author, event_timestamp_ms, is_partial, create_time, event_json
            from adk_event
            where app_name = #{appName} and user_id = #{userId} and session_id = #{sessionId}
              and event_timestamp_ms >= #{afterTimestampMs}
            order by event_timestamp_ms desc, event_seq desc
            limit #{limit}
            """)
    List<AdkEventPO> selectRecentAfterWithLimit(@Param("appName") String appName,
                                                @Param("userId") String userId,
                                                @Param("sessionId") String sessionId,
                                                @Param("afterTimestampMs") long afterTimestampMs,
                                                @Param("limit") int limit);

    @Delete("""
            delete from adk_event
            where app_name = #{appName} and user_id = #{userId} and session_id = #{sessionId}
            """)
    int deleteBySession(@Param("appName") String appName,
                        @Param("userId") String userId,
                        @Param("sessionId") String sessionId);
}
