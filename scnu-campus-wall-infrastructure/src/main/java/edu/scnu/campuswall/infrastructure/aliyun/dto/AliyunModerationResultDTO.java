package edu.scnu.campuswall.infrastructure.aliyun.dto;

import java.util.List;

/** 阿里云审核结果；不保留说明原文、命中词及其他远端响应。 */
public record AliyunModerationResultDTO(String suggestion, List<String> labels) {
    public AliyunModerationResultDTO { labels = List.copyOf(labels); }
}
