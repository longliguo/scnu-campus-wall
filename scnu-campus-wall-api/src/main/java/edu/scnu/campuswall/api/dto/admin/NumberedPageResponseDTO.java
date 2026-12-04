package edu.scnu.campuswall.api.dto.admin;

import java.util.List;

/** 管理端按页查询的当前页数据与总条数。 */
public record NumberedPageResponseDTO<T>(List<T> items, long total) {
    public NumberedPageResponseDTO { items = List.copyOf(items); }
}
