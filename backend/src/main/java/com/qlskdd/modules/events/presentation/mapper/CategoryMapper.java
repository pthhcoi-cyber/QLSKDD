package com.qlskdd.modules.events.presentation.mapper;

import com.qlskdd.modules.events.domain.model.EventCategory;
import com.qlskdd.modules.events.presentation.dto.CategoryRes;
import org.springframework.stereotype.Component;

@Component
public class CategoryMapper {

    // eventCount tính riêng ở service (group by hoặc countByCategoryId), không nằm
    // sẵn trên entity nên phải truyền vào đây
    public CategoryRes toRes(EventCategory category, long eventCount) {
        return CategoryRes.builder()
                .id(category.getId())
                .name(category.getName())
                .description(category.getDescription())
                .eventCount(eventCount)
                .build();
    }
}
