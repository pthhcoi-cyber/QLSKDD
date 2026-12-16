package com.qlskdd.modules.events.application.port;

import com.qlskdd.modules.events.presentation.dto.CategoryReq;
import com.qlskdd.modules.events.presentation.dto.CategoryRes;

import java.util.List;

public interface CategoryService {

    List<CategoryRes> getAll();

    CategoryRes getById(Long id);

    CategoryRes create(CategoryReq req);

    CategoryRes update(Long id, CategoryReq req);

    void delete(Long id);
}
