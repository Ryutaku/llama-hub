package com.llama.hub.mapper;

import com.llama.hub.model.ModelRoute;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface ModelRouteMapper {

    void insert(ModelRoute route);

    List<ModelRoute> findAll();

    ModelRoute findById(@Param("id") Long id);

    int count();

    int update(ModelRoute route);

    int deleteById(@Param("id") Long id);
}
