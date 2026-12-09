package com.llama.hub.mapper;

import com.llama.hub.model.CallLog;
import com.llama.hub.model.CallLogSyncRow;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface CallLogMapper {

    void insert(CallLog callLog);

    long findMaxId();

    /** 日志里出现过的模型名（去重、去空），供筛选下拉使用 */
    List<String> selectDistinctModels();

    List<CallLogSyncRow> selectSyncBatch(@Param("afterId") long afterId,
                                       @Param("untilId") long untilId,
                                       @Param("limit") int limit);

    List<CallLog> selectList(@Param("keyId") Long keyId,
                             @Param("model") String model,
                             @Param("startAt") LocalDateTime startAt,
                             @Param("endAt") LocalDateTime endAt);

    long count(@Param("keyId") Long keyId,
               @Param("model") String model,
               @Param("startAt") LocalDateTime startAt,
               @Param("endAt") LocalDateTime endAt);

    int deleteOlderThan(@Param("cutoff") LocalDateTime cutoff);

    int updateKeyName(@Param("keyId") Long keyId, @Param("name") String name);
}
