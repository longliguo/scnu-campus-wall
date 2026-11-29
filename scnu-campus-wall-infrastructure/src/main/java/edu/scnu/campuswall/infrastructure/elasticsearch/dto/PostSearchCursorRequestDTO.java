package edu.scnu.campuswall.infrastructure.elasticsearch.dto;

/** ES 稳定排序的四个游标值。 */
public record PostSearchCursorRequestDTO(Integer priority, Long rank, String time, String id) {}
