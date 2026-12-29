package edu.scnu.campuswall.domain.assistant.model.valobj;

/**
 * 一轮完整问答，时间为回答完成时的毫秒时间戳。
 *
 * @author llg
 * @since 2026/12/16
 */
public record AssistantTurnVO(String question, String answer, Long time) {}
