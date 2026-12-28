package com.llama.hub.mapper;

import com.llama.hub.model.GatewaySetting;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;

@Mapper
public interface SettingMapper {

    GatewaySetting findByName(@Param("name") String name);

    int insert(GatewaySetting setting);

    int updateValue(@Param("name") String name, @Param("value") String value,
                    @Param("updatedAt") LocalDateTime updatedAt);
}
