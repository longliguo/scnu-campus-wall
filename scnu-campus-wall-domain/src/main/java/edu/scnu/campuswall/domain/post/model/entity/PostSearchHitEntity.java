package edu.scnu.campuswall.domain.post.model.entity;

import edu.scnu.campuswall.types.paging.PagePositionVO;

/** 搜索命中的帖子及其 ES 排序位置。 */
public record PostSearchHitEntity(String id, PagePositionVO cursor) {
}
