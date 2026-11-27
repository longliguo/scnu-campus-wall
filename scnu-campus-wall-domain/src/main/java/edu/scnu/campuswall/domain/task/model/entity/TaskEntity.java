package edu.scnu.campuswall.domain.task.model.entity;

/** 独立业务任务；业务含义由任务类型决定。 */
public record TaskEntity(Long id, String businessId) {
}
