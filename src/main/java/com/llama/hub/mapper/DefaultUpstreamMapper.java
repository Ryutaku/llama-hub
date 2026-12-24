package com.llama.hub.mapper;

import com.llama.hub.model.DefaultUpstream;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface DefaultUpstreamMapper {

    DefaultUpstream findById(@Param("id") Long id);

    void insert(DefaultUpstream row);

    int update(DefaultUpstream row);
}
